package com.ranjit.geminicustom.data.ota

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.ranjit.geminicustom.BuildConfig
import com.ranjit.geminicustom.data.remote.GatewayApiClient
import com.ranjit.geminicustom.data.remote.OtaLatestResponse
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

sealed interface OtaPhase {
    data object Idle : OtaPhase
    data object Checking : OtaPhase
    data class UpToDate(val currentVersion: String) : OtaPhase
    data class UpdateAvailable(val info: OtaLatestResponse) : OtaPhase
    data class Downloading(val info: OtaLatestResponse, val progressPct: Int) : OtaPhase
    data class ReadyToInstall(val info: OtaLatestResponse, val apkFile: File) : OtaPhase
    data class Error(val message: String) : OtaPhase
}

/**
 * 1-Click GitHub OTA APK Auto-Updater:
 * 1. Checks Gateway `/v1/ota/latest` first (works cleanly over Tailscale even without GitHub API rate limits)
 * 2. Falls back to `https://api.github.com/repos/Ranjitbarnala0/gemini-custom/releases/latest`
 * 3. Downloads `.apk` into `cacheDir/ota/GeminiCustom-update.apk` with live progress 0..100%
 * 4. Installs via FileProvider + ACTION_VIEW (`application/vnd.android.package-archive`)
 */
class OtaUpdateManager(
    private val context: Context,
    private val api: GatewayApiClient,
) {
    private val _phase = MutableStateFlow<OtaPhase>(OtaPhase.Idle)
    val phase: StateFlow<OtaPhase> = _phase.asStateFlow()

    val currentVersion: String = BuildConfig.VERSION_NAME
    val currentVersionCode: Int = BuildConfig.VERSION_CODE

    private val otaDir: File
        get() = File(context.cacheDir, "ota").apply { mkdirs() }

    private val targetApkFile: File
        get() = File(otaDir, "GeminiCustom-update.apk")

    suspend fun checkForUpdates(
        gatewayUrl: String,
        bearerToken: String,
        githubRepo: String = "Ranjitbarnala0/gemini-custom",
        silent: Boolean = false,
    ) {
        if (!silent) _phase.value = OtaPhase.Checking

        // 1. Try Gateway first
        val gatewayInfo = if (gatewayUrl.isNotBlank()) {
            api.getOtaLatestFromGateway(gatewayUrl, bearerToken).getOrNull()
        } else {
            null
        }

        if (gatewayInfo != null && gatewayInfo.latestVersion.isNotBlank()) {
            val isNewer = isNewerVersion(
                remoteVersion = gatewayInfo.latestVersion,
                remoteCode = gatewayInfo.versionCode,
            )
            if (isNewer && gatewayInfo.downloadUrl.isNotBlank()) {
                val resolvedUrl = if (gatewayInfo.downloadUrl.startsWith("/")) {
                    "${gatewayUrl.trim().trimEnd('/')}${gatewayInfo.downloadUrl}"
                } else {
                    gatewayInfo.downloadUrl
                }
                _phase.value = OtaPhase.UpdateAvailable(gatewayInfo.copy(downloadUrl = resolvedUrl))
            } else {
                _phase.value = OtaPhase.UpToDate(currentVersion)
            }
            return
        }

        // 2. Fall back directly to GitHub Releases API
        api.getLatestGitHubRelease(githubRepo).onSuccess { rel ->
            val cleanVersion = rel.tagName.trimStart('v', 'V')
            val apkAsset = rel.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
            if (cleanVersion.isBlank() || apkAsset == null) {
                _phase.value = OtaPhase.UpToDate(currentVersion)
                return@onSuccess
            }
            val isNewer = isNewerVersion(cleanVersion, 0)
            if (isNewer) {
                _phase.value = OtaPhase.UpdateAvailable(
                    OtaLatestResponse(
                        latestVersion = cleanVersion,
                        versionCode = parseVersionCode(cleanVersion),
                        releaseNotes = rel.body,
                        downloadUrl = apkAsset.browserDownloadUrl,
                        githubRepo = githubRepo,
                        assetName = apkAsset.name,
                        sizeBytes = apkAsset.size,
                        source = "github",
                    )
                )
            } else {
                _phase.value = OtaPhase.UpToDate(currentVersion)
            }
        }.onFailure { err ->
            _phase.value = OtaPhase.Error(err.localizedMessage ?: "Could not check for updates.")
        }
    }

    suspend fun downloadUpdate(info: OtaLatestResponse, bearerToken: String, autoInstall: Boolean = false) {
        _phase.value = OtaPhase.Downloading(info, 0)
        api.downloadFileWithProgress(
            downloadUrl = info.downloadUrl,
            token = bearerToken,
            destFile = targetApkFile,
            expectedSizeBytes = info.sizeBytes,
            onProgress = { pct ->
                _phase.value = OtaPhase.Downloading(info, pct)
            },
        ).onSuccess { apk ->
            _phase.value = OtaPhase.ReadyToInstall(info, apk)
            if (autoInstall) {
                installApk(apk)
            }
        }.onFailure { err ->
            _phase.value = OtaPhase.Error("Download failed: ${err.localizedMessage ?: "network error"}")
        }
    }

    suspend fun downloadAndInstall(info: OtaLatestResponse, bearerToken: String) {
        downloadUpdate(info, bearerToken, autoInstall = true)
    }

    fun installApk(apkFile: File): Boolean {
        if (!apkFile.exists()) {
            _phase.value = OtaPhase.Error("Update APK not found in cache.")
            return false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(permIntent) }
            _phase.value = OtaPhase.Error("Allow 'Install unknown apps' for Gemini Custom, then tap Install again.")
            return false
        }
        return runCatching {
            val authority = "${context.packageName}.fileprovider"
            val apkUri = FileProvider.getUriForFile(context, authority, apkFile)
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            true
        }.onFailure { err ->
            _phase.value = OtaPhase.Error("Installer launch failed: ${err.localizedMessage ?: "unknown"}")
        }.getOrDefault(false)
    }

    fun reset() {
        _phase.value = OtaPhase.Idle
    }

    private fun isNewerVersion(remoteVersion: String, remoteCode: Int): Boolean {
        if (remoteCode > 0 && remoteCode > currentVersionCode) return true
        val remoteParts = remoteVersion.trimStart('v', 'V').split('.').mapNotNull { it.takeWhile(Char::isDigit).toIntOrNull() }
        val localParts = currentVersion.trimStart('v', 'V').split('.').mapNotNull { it.takeWhile(Char::isDigit).toIntOrNull() }
        val maxLen = maxOf(remoteParts.size, localParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val l = localParts.getOrElse(i) { 0 }
            if (r != l) return r > l
        }
        return false
    }

    private fun parseVersionCode(version: String): Int {
        val parts = version.split('.').mapNotNull { it.takeWhile(Char::isDigit).toIntOrNull() }
        if (parts.isEmpty()) return 0
        val major = parts.getOrElse(0) { 0 }
        val minor = parts.getOrElse(1) { 0 }
        val patch = parts.getOrElse(2) { 0 }
        return major * 100 + minor * 10 + patch
    }
}
