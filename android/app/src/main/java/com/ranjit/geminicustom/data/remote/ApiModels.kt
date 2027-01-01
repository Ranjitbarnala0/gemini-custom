package com.ranjit.geminicustom.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class HealthResponse(
    val status: String = "unknown",
    val version: String = "",
    @SerialName("vault_files") val vaultFiles: Int = 0,
    @SerialName("vault_git_head") val vaultGitHead: String = "",
    val providers: Map<String, Boolean> = emptyMap(),
)

@Serializable
data class ProviderStatusDto(
    val provider: String,
    val label: String,
    val available: Boolean,
    @SerialName("setup_hint") val setupHint: String = "",
)

@Serializable
data class ProvidersStatusResponse(
    val providers: List<ProviderStatusDto> = emptyList(),
)

@Serializable
data class ModelEntryDto(
    val provider: String,
    val model: String,
    val label: String,
    val tier: String,
    val context: String,
    val available: Boolean = false,
    @SerialName("supports_effort") val supportsEffort: List<String> = listOf("none", "low", "medium", "high"),
)

@Serializable
data class ModelsResponse(
    val models: List<ModelEntryDto> = emptyList(),
)

// ── Auth & Subscription Center DTOs (Shared Contract) ───────────────────────

@Serializable
data class SubAuthInfoDto(
    val installed: Boolean = false,
    val authenticated: Boolean = false,
    val label: String = "",
    val detail: String = "",
    @SerialName("account_email") val accountEmail: String = "",
    @SerialName("plan_type") val planType: String = "",
    @SerialName("active_model") val activeModel: String = "",
    @SerialName("quota_summary") val quotaSummary: String = "",
    @SerialName("known_emails") val knownEmails: List<String> = emptyList(),
)

@Serializable
data class GeminiKeyProfileDto(
    val email: String = "",
    @SerialName("masked_key") val maskedKey: String = "",
    val active: Boolean = false,
)

@Serializable
data class GeminiProfileAddRequest(
    val email: String,
    @SerialName("api_key") val apiKey: String,
)

@Serializable
data class GeminiProfileActivateRequest(
    val email: String,
)

@Serializable
data class GeminiProfileResponse(
    val saved: Boolean = false,
    val activated: Boolean = false,
    val email: String = "",
    val profiles: List<GeminiKeyProfileDto> = emptyList(),
)

@Serializable
data class GoogleSwitchRequest(
    @SerialName("open_on_host") val openOnHost: Boolean = false,
    @SerialName("target_email") val targetEmail: String = "",
)

@Serializable
data class UsageBucketDto(
    val id: String = "",
    val name: String = "",
    val window: String = "",
    @SerialName("remaining_pct") val remainingPct: Int = 0,
    @SerialName("reset_time") val resetTime: String = "",
    val description: String = "",
)

@Serializable
data class UsageGroupDto(
    val name: String = "",
    @SerialName("models_text") val modelsText: String = "",
    val buckets: List<UsageBucketDto> = emptyList(),
)

@Serializable
data class UsageLimitsResponse(
    @SerialName("account_email") val accountEmail: String = "",
    @SerialName("plan_label") val planLabel: String = "",
    val authenticated: Boolean = false,
    @SerialName("known_emails") val knownEmails: List<String> = emptyList(),
    @SerialName("separate_pools_note") val separatePoolsNote: String = "",
    @SerialName("google_api_configured") val googleApiConfigured: Boolean = false,
    val groups: List<UsageGroupDto> = emptyList(),
)

@Serializable
data class AdbDeviceInfoDto(
    val serial: String = "",
    val state: String = "",
    val model: String = "",
    @SerialName("installed_version_code") val installedVersionCode: Int? = null,
    @SerialName("last_install_status") val lastInstallStatus: String = "",
    @SerialName("last_install_message") val lastInstallMessage: String = "",
)

@Serializable
data class AdbStatusResponse(
    @SerialName("latest_version") val latestVersion: String = "",
    @SerialName("latest_version_code") val latestVersionCode: Int = 0,
    @SerialName("apk_exists") val apkExists: Boolean = false,
    val devices: List<AdbDeviceInfoDto> = emptyList(),
)

@Serializable
data class AccountLabelRequest(
    val provider: String,
    @SerialName("account_label") val accountLabel: String,
)

@Serializable
data class AccountLabelResponse(
    val saved: Boolean = false,
    val provider: String = "",
    @SerialName("account_label") val accountLabel: String = "",
)

@Serializable
data class VoiceOptionDto(
    val id: String = "puck",
    @SerialName("edge_voice") val edgeVoice: String = "",
    @SerialName("gemini_voice") val geminiVoice: String = "Puck",
    @SerialName("live_voice") val liveVoice: String = "Puck",
    val label: String = "Puck · Upbeat & Natural",
    val gender: String = "",
    val accent: String = "",
)

@Serializable
data class VoicesListResponse(
    val voices: List<VoiceOptionDto> = emptyList(),
)

@Serializable
data class ApiKeyAuthInfoDto(
    val authenticated: Boolean = false,
    @SerialName("key_url") val keyUrl: String = "",
    val profiles: List<GeminiKeyProfileDto> = emptyList(),
)

@Serializable
data class GithubAuthInfoDto(
    val authenticated: Boolean = false,
    val account: String = "",
    val repo: String = "Ranjitbarnala0/gemini-custom",
)

@Serializable
data class LocalAuthInfoDto(
    val reachable: Boolean = false,
    val models: List<String> = emptyList(),
)

@Serializable
data class AuthStatusResponse(
    @SerialName("google_sub") val googleSub: SubAuthInfoDto = SubAuthInfoDto(label = "Google / Gemini Subscription"),
    @SerialName("openai_sub") val openaiSub: SubAuthInfoDto = SubAuthInfoDto(label = "OpenAI Plus / Pro (Codex)"),
    @SerialName("google_api") val googleApi: ApiKeyAuthInfoDto = ApiKeyAuthInfoDto(keyUrl = "https://aistudio.google.com/app/apikey"),
    @SerialName("openai_api") val openaiApi: ApiKeyAuthInfoDto = ApiKeyAuthInfoDto(keyUrl = "https://platform.openai.com/api-keys"),
    @SerialName("anthropic_api") val anthropicApi: ApiKeyAuthInfoDto = ApiKeyAuthInfoDto(keyUrl = "https://console.anthropic.com/settings/keys"),
    val github: GithubAuthInfoDto = GithubAuthInfoDto(),
    val local: LocalAuthInfoDto = LocalAuthInfoDto(),
)

@Serializable
data class OpenAiDeviceStartResponse(
    @SerialName("session_id") val sessionId: String = "",
    @SerialName("login_url") val loginUrl: String = "https://auth.openai.com/codex/device",
    @SerialName("user_code") val userCode: String = "",
    val status: String = "pending",
    @SerialName("raw_hint") val rawHint: String = "",
)

@Serializable
data class GoogleAuthStartRequest(
    @SerialName("open_on_host") val openOnHost: Boolean = false,
)

@Serializable
data class GoogleAuthStartResponse(
    @SerialName("session_id") val sessionId: String = "",
    @SerialName("login_url") val loginUrl: String = "",
    val instructions: String = "",
    val status: String = "pending",
    @SerialName("can_open_on_host") val canOpenOnHost: Boolean = false,
)

@Serializable
data class GoogleAuthCodeRequest(
    @SerialName("session_id") val sessionId: String,
    val code: String,
)

@Serializable
data class GoogleAuthCodeResponse(
    val ok: Boolean = false,
    val status: String = "",
)

@Serializable
data class AuthSessionResponse(
    @SerialName("session_id") val sessionId: String = "",
    val provider: String = "",
    val status: String = "",
    val message: String = "",
)

@Serializable
data class ApiKeySaveRequest(
    val provider: String,
    @SerialName("api_key") val apiKey: String,
)

@Serializable
data class ApiKeySaveResponse(
    val saved: Boolean = false,
    val provider: String = "",
    val authenticated: Boolean = false,
)

// ── OTA Auto-Updater DTOs ───────────────────────────────────────────────────

@Serializable
data class OtaLatestResponse(
    @SerialName("latest_version") val latestVersion: String = "",
    @SerialName("version_code") val versionCode: Int = 0,
    @SerialName("release_notes") val releaseNotes: String = "",
    @SerialName("download_url") val downloadUrl: String = "",
    @SerialName("github_repo") val githubRepo: String = "Ranjitbarnala0/gemini-custom",
    @SerialName("asset_name") val assetName: String = "",
    @SerialName("size_bytes") val sizeBytes: Long = 0L,
    val source: String = "",
)

@Serializable
data class GitHubReleaseAssetDto(
    val name: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    val size: Long = 0L,
)

@Serializable
data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    val assets: List<GitHubReleaseAssetDto> = emptyList(),
)

// ── Chat, Memory, Vocab & Semantic Search DTOs ──────────────────────────────

@Serializable
data class ChatStreamRequestDto(
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("conversation_title") val conversationTitle: String = "New Conversation",
    @SerialName("user_node_id") val userNodeId: String,
    @SerialName("assistant_node_id") val assistantNodeId: String,
    @SerialName("parent_node_id") val parentNodeId: String? = null,
    val prompt: String,
    val provider: String = "google-sub",
    val model: String = "gemini-sub-default",
    @SerialName("temperament_id") val temperamentId: String = "kindred",
    @SerialName("density_preset") val densityPreset: String = "dense_600k",
    @SerialName("project_slug") val projectSlug: String? = null,
    @SerialName("pinned_vault_files") val pinnedVaultFiles: List<String> = emptyList(),
    @SerialName("custom_soul_vector") val customSoulVector: Map<String, JsonElement>? = null,
    @SerialName("is_genesis") val isGenesis: Boolean = false,
    @SerialName("is_pinned") val isPinned: Boolean = false,
    @SerialName("reasoning_effort") val reasoningEffort: String = "high",
)

@Serializable
data class VaultFileSummaryDto(
    @SerialName("file_id") val fileId: String,
    @SerialName("rel_path") val relPath: String,
    val category: String,
    val title: String,
    @SerialName("always_include") val alwaysInclude: Boolean = false,
    @SerialName("project_slug") val projectSlug: String = "",
    @SerialName("token_count") val tokenCount: Int = 0,
    @SerialName("updated_at") val updatedAt: String = "",
)

@Serializable
data class VaultListResponse(
    val files: List<VaultFileSummaryDto> = emptyList(),
    @SerialName("git_head") val gitHead: String = "",
    @SerialName("total_tokens") val totalTokens: Int = 0,
)

@Serializable
data class VaultFileDetailDto(
    @SerialName("rel_path") val relPath: String,
    val title: String,
    val category: String,
    @SerialName("token_count") val tokenCount: Int = 0,
    @SerialName("content_md") val contentMd: String = "",
)

@Serializable
data class VaultWriteDto(
    val path: String,
    @SerialName("content_md") val contentMd: String,
    @SerialName("commit_message") val commitMessage: String? = null,
)

@Serializable
data class GitCommitDto(
    val sha: String,
    val date: String,
    val message: String,
)

@Serializable
data class GitHistoryResponse(
    val commits: List<GitCommitDto> = emptyList(),
)

@Serializable
data class GitDiffResponse(
    val sha: String,
    val diff: String,
)

@Serializable
data class BeliefDto(
    val ts: String = "",
    val domain: String = "",
    val old: String = "",
    val new: String = "",
    val reason: String = "",
)

@Serializable
data class BeliefsResponse(
    val beliefs: List<BeliefDto> = emptyList(),
)

@Serializable
data class MemoryImportResponse(
    @SerialName("imported_files") val importedFiles: List<String> = emptyList(),
    @SerialName("organized_dossiers") val organizedDossiers: List<String> = emptyList(),
    @SerialName("facts_woven") val factsWoven: Int = 0,
    val count: Int = 0,
)

@Serializable
data class MemoryOrganizeRequestDto(
    val text: String,
    @SerialName("source_label") val sourceLabel: String = "Direct Memory Paste",
)

@Serializable
data class MemoryOrganizeResponse(
    @SerialName("organized_dossiers") val organizedDossiers: List<String> = emptyList(),
    @SerialName("facts_woven") val factsWoven: Int = 0,
    @SerialName("source_label") val sourceLabel: String = "",
)

@Serializable
data class VocabResponse(
    val terms: List<String> = emptyList(),
)

@Serializable
data class SemanticSearchRequest(
    val query: String,
    val mode: String = "hybrid", // "semantic" | "hybrid" | "exact" | "regex"
)

@Serializable
data class SemanticSearchMatchDto(
    @SerialName("node_id") val nodeId: String = "",
    val score: Double = 0.0,
    val snippet: String = "",
)

@Serializable
data class SemanticSearchResponse(
    val matches: List<SemanticSearchMatchDto> = emptyList(),
)

sealed interface SseEvent {
    data class Opened(val seq: Int, val streamId: String) : SseEvent
    data class Manifest(val seq: Int, val json: String) : SseEvent
    data class TextDelta(val seq: Int, val delta: String) : SseEvent
    data class ThoughtDelta(val seq: Int, val text: String) : SseEvent
    data class ToolEvent(val seq: Int, val rawJson: String) : SseEvent
    data class Error(val seq: Int, val message: String) : SseEvent
    data class Completed(val seq: Int, val status: String) : SseEvent
}
