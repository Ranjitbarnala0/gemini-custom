package com.ranjit.geminicustom.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ranjit.geminicustom.BuildConfig
import com.ranjit.geminicustom.data.ota.OtaPhase
import com.ranjit.geminicustom.ui.MainViewModel
import com.ranjit.geminicustom.ui.openChromeCustomTab
import com.ranjit.geminicustom.ui.theme.GeminiNotebookArchIcon
import com.ranjit.geminicustom.ui.theme.Haptics
import com.ranjit.geminicustom.ui.theme.LocalGcPalette
import com.ranjit.geminicustom.ui.theme.PdfIcons
import com.ranjit.geminicustom.ui.theme.PdfSpacing
import com.ranjit.geminicustom.ui.theme.SurfaceThemeMode

private enum class SettingsRoute(val title: String) {
    ROOT("Settings"),
    ACCOUNT("Manage account"),
    USAGE("Usage limits"),
    NOTIFICATIONS("Notifications"),
    PERSONAL_CONTEXT("Personal context"),
    AVATAR("Avatar"),
    VOICE("Voice"),
    MEDIA("Media"),
    DEVICE_CONTROLS("Device controls"),
    IMPORT_MEMORY("Import memory"),
    CONTACTS_VOCAB("Contact info"),
}

/**
 * Pixel-exact Screen 3 — Grouped-Card Settings on #000000 pure black canvas:
 * - #1C1C1C flat tonal cards, 24.dp corners, ZERO borders, ZERO shadows
 * - 56.dp rows, 24.dp thin icon boxes, 20.dp gap to 17.sp Regular label
 * - 1.dp #383838 dividers inset 16.dp
 * - 24.dp spacing above 15.sp #8C8C8C section labels
 * - All 12 rows fully wired to real sub-screens including Chrome Custom Tabs OAuth login
 *   and 1-click GitHub OTA APK auto-updates.
 */
@Composable
fun SettingsScreen(
    vm: MainViewModel,
    initialRoute: String? = null,
    onOpenNotebook: () -> Unit,
    onBack: () -> Unit,
) {
    val palette = LocalGcPalette.current
    val prefs by vm.prefs.collectAsState()
    val otaPhase by vm.otaPhase.collectAsState()
    var route by remember(initialRoute) {
        mutableStateOf(
            when (initialRoute) {
                "usage" -> SettingsRoute.USAGE
                "account" -> SettingsRoute.ACCOUNT
                "voice" -> SettingsRoute.VOICE
                else -> SettingsRoute.ROOT
            }
        )
    }

    LaunchedEffect(Unit) {
        vm.refreshAuthStatus()
        vm.refreshAudioCacheSize()
    }

    BackHandler {
        if (route == SettingsRoute.ROOT) onBack() else route = SettingsRoute.ROOT
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bgCanvas)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Top App Bar: thin ← + centered 18.sp Medium title
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 8.dp),
        ) {
            IconButton(
                onClick = { if (route == SettingsRoute.ROOT) onBack() else route = SettingsRoute.ROOT },
                modifier = Modifier.align(Alignment.CenterStart),
            ) {
                Icon(PdfIcons.ArrowBackThin, contentDescription = "Back", tint = palette.textPrimary)
            }
            Text(
                text = route.title,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.Medium),
                color = palette.textPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center),
            )
            if (route == SettingsRoute.ACCOUNT) {
                IconButton(
                    onClick = {
                        vm.refreshAuthStatus()
                        vm.refreshModels()
                    },
                    modifier = Modifier.align(Alignment.CenterEnd),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh status", tint = palette.textSecondary)
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PdfSpacing.ScreenHorizontal)
                .padding(bottom = 32.dp),
        ) {
            when (route) {
                SettingsRoute.ROOT -> {
                    val hasUpdate = otaPhase is OtaPhase.UpdateAvailable || otaPhase is OtaPhase.ReadyToInstall
                    val themeLabel = SurfaceThemeMode.fromId(prefs.themeMode).label

                    Spacer(Modifier.height(8.dp))
                    SettingsGroupCard {
                        SettingsRow(
                            icon = Icons.Rounded.PersonOutline,
                            label = "Manage account",
                            onClick = { route = SettingsRoute.ACCOUNT },
                        )
                        CardDivider()
                        SettingsRow(
                            icon = PdfIcons.UsageGauge,
                            label = "Usage limits",
                            onClick = { route = SettingsRoute.USAGE },
                        )
                    }

                    SectionLabel("Preferences")
                    SettingsGroupCard {
                        SettingsRow(
                            icon = PdfIcons.BellOutline,
                            label = "Notifications",
                            onClick = { route = SettingsRoute.NOTIFICATIONS },
                        )
                        CardDivider()
                        SettingsRow(
                            icon = PdfIcons.PersonSparkle,
                            label = "Personal context",
                            onClick = { route = SettingsRoute.PERSONAL_CONTEXT },
                        )
                        CardDivider()
                        SettingsRow(
                            icon = PdfIcons.AvatarSparkle,
                            label = "Avatar",
                            onClick = { route = SettingsRoute.AVATAR },
                        )
                        CardDivider()
                        // Inline Theme cycle matching Screenshot 3
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(PdfSpacing.CardRowHeight)
                                .clickable { vm.cycleThemeMode() }
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(PdfIcons.ThemeMode, null, tint = palette.textPrimary, modifier = Modifier.size(24.dp))
                            Spacer(Modifier.width(20.dp))
                            Text(
                                "Theme",
                                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
                                color = palette.textPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                themeLabel,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                                color = palette.textSecondary,
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(PdfIcons.SortArrows, null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                        }
                        CardDivider()
                        SettingsRow(
                            icon = PdfIcons.SpeakingHeadWave,
                            label = "Voice",
                            onClick = { route = SettingsRoute.VOICE },
                        )
                        CardDivider()
                        SettingsRow(
                            icon = PdfIcons.MediaOutline,
                            label = "Media",
                            onClick = { route = SettingsRoute.MEDIA },
                        )
                        CardDivider()
                        SettingsRow(
                            icon = PdfIcons.DeviceSparkle,
                            label = "Device controls",
                            showBlueDot = hasUpdate,
                            onClick = { route = SettingsRoute.DEVICE_CONTROLS },
                        )
                        CardDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(PdfSpacing.CardRowHeight)
                                .clickable { onOpenNotebook() }
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            GeminiNotebookArchIcon(size = 24.dp)
                            Spacer(Modifier.width(20.dp))
                            Text(
                                "Gemini Notebook",
                                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
                                color = palette.textPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = palette.textSecondary, modifier = Modifier.size(20.dp))
                        }
                    }

                    SectionLabel("Data and privacy")
                    SettingsGroupCard {
                        SettingsRow(
                            icon = PdfIcons.UploadTrayImport,
                            label = "Import memory",
                            onClick = { route = SettingsRoute.IMPORT_MEMORY },
                        )
                        CardDivider()
                        SettingsRow(
                            icon = PdfIcons.ContactInfo,
                            label = "Contact info from your devices",
                            onClick = { route = SettingsRoute.CONTACTS_VOCAB },
                        )
                    }
                }

                SettingsRoute.ACCOUNT -> ManageAccountSection(vm)
                SettingsRoute.USAGE -> UsageLimitsSection(vm)
                SettingsRoute.NOTIFICATIONS -> NotificationsSection(vm)
                SettingsRoute.PERSONAL_CONTEXT -> PersonalContextSection(vm)
                SettingsRoute.AVATAR -> AvatarSoulSection(vm)
                SettingsRoute.VOICE -> VoiceSection(vm)
                SettingsRoute.MEDIA -> MediaSection(vm)
                SettingsRoute.DEVICE_CONTROLS -> DeviceControlsAndOtaSection(vm)
                SettingsRoute.IMPORT_MEMORY -> ImportMemorySection(vm)
                SettingsRoute.CONTACTS_VOCAB -> ContactsVocabSection(vm)
            }
        }
    }
}

@Composable
private fun SettingsGroupCard(content: @Composable ColumnScope.() -> Unit) {
    val palette = LocalGcPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(PdfSpacing.CardRadius))
            .background(palette.surfaceCard),
        content = content,
    )
}

@Composable
private fun CardDivider() {
    val palette = LocalGcPalette.current
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = PdfSpacing.DividerInset),
        thickness = 1.dp,
        color = palette.hairline,
    )
}

@Composable
private fun SectionLabel(text: String) {
    val palette = LocalGcPalette.current
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
        color = palette.textSecondary,
        modifier = Modifier.padding(start = 6.dp, top = PdfSpacing.SectionTopSpacing, bottom = 10.dp),
    )
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    label: String,
    showBlueDot: Boolean = false,
    onClick: () -> Unit,
) {
    val palette = LocalGcPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(PdfSpacing.CardRowHeight)
            .clickable { onClick() }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(20.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (showBlueDot) {
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(palette.brandBlue),
            )
            Spacer(Modifier.width(10.dp))
        }
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.textSecondary,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun StatusPill(connected: Boolean, labelTrue: String = "Connected", labelFalse: String = "Not signed in") {
    val palette = LocalGcPalette.current
    val tint = if (connected) palette.accentSage else palette.textSecondary
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (connected) palette.accentSage.copy(alpha = 0.16f) else palette.surfaceBubble)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (connected) {
            Icon(Icons.Rounded.CheckCircle, null, tint = tint, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(
            if (connected) labelTrue else labelFalse,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
        )
    }
}

@Composable
private fun FlatTonalTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    singleLine: Boolean = true,
    isPassword: Boolean = false,
    minLines: Int = 1,
    monospace: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGcPalette.current
    val style = (if (monospace) MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace) else MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp))
        .copy(color = palette.textPrimary)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.surfaceBubble)
            .padding(horizontal = 14.dp, vertical = if (singleLine) 13.dp else 12.dp),
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            minLines = minLines,
            textStyle = style,
            cursorBrush = SolidColor(palette.brandBlue),
            visualTransformation = if (isPassword) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                if (value.isEmpty()) {
                    Text(placeholder, style = style.copy(color = palette.textSecondary))
                }
                inner()
            },
        )
    }
}

// ── 1. Manage Account (Real OAuth / Device-Auth / API Key Login Center) ──────

@Composable
private fun ManageAccountSection(vm: MainViewModel) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val palette = LocalGcPalette.current
    val status by vm.authStatus.collectAsState()
    val openAiDev by vm.openAiDeviceState.collectAsState()
    val googleAuth by vm.googleAuthState.collectAsState()
    val authMsg by vm.authMessage.collectAsState()
    val busy by vm.isAuthBusy.collectAsState()

    var googleCode by remember { mutableStateOf("") }
    var geminiKey by remember { mutableStateOf("") }
    var openAiKey by remember { mutableStateOf("") }
    var anthropicKey by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (!authMsg.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.surfaceCard)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(authMsg ?: "", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary, modifier = Modifier.weight(1f))
                IconButton(onClick = { vm.clearAuthMessage() }, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Rounded.Close, null, tint = palette.textSecondary, modifier = Modifier.size(16.dp))
                }
            }
        }

        // Google Gemini Direct API — Separate AI Studio Quota + Native Gemini 3.8 TTS Voices (Multi-Email Profiles)
        var newProfileEmail by remember { mutableStateOf("") }
        var newProfileKey by remember { mutableStateOf("") }
        var showAddProfile by remember { mutableStateOf(false) }
        SettingsGroupCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val gApi = status?.googleApi
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Gemini Direct API (AI Studio)", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    Text("Separate from laptop Antigravity + unlocks Gemini 3.8 TTS", style = MaterialTheme.typography.labelSmall, color = palette.accentGemini)
                    }
                    StatusPill(gApi?.authenticated == true, labelTrue = "Active", labelFalse = "Unset")
                }
                Text(
                    "Connect a Google AI Studio key per Gmail account. Runs standalone from your phone over 5G/Wi-Fi (zero laptop Antigravity dependency) and unlocks authentic Google Gemini 3.8 Flash TTS voices.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                )
                val profiles = gApi?.profiles.orEmpty()
                if (profiles.isNotEmpty()) {
                    profiles.forEach { prof ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (prof.active) palette.brandBlue.copy(alpha = 0.18f) else palette.surfaceBubble)
                                .clickable { if (!prof.active) vm.activateGeminiKeyProfile(prof.email) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(prof.email, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                                Text(prof.maskedKey, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                            }
                            if (prof.active) {
                                Icon(Icons.Rounded.CheckCircle, null, tint = palette.brandBlue, modifier = Modifier.size(18.dp))
                            } else {
                                Text("Use", style = MaterialTheme.typography.labelSmall, color = palette.brandBlue)
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { openChromeCustomTab(context, gApi?.keyUrl ?: "https://aistudio.google.com/app/apikey") },
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.weight(1f),
                    ) { Text("Get AI Studio Key ↗", maxLines = 1) }
                    Button(
                        onClick = { showAddProfile = !showAddProfile },
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.brandBlue, contentColor = Color.White),
                        modifier = Modifier.weight(1f),
                    ) { Text(if (showAddProfile) "Cancel" else "Add Email Key") }
                }
                if (showAddProfile) {
                    FlatTonalTextField(
                        value = newProfileEmail,
                        onValueChange = { newProfileEmail = it },
                        placeholder = "Gmail label (e.g. officialranjitbarnala@gmail.com)",
                    )
                    FlatTonalTextField(
                        value = newProfileKey,
                        onValueChange = { newProfileKey = it },
                        placeholder = "Paste Google AI Studio API key (AIza…)",
                        isPassword = true,
                    )
                    Button(
                        onClick = {
                            vm.addGeminiKeyProfile(newProfileEmail, newProfileKey)
                            newProfileEmail = ""
                            newProfileKey = ""
                            showAddProfile = false
                        },
                        enabled = newProfileEmail.contains("@") && newProfileKey.isNotBlank() && !busy,
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.brandBlue, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                    ) { Text("Save & Activate Email Key") }
                }
            }
        }

        // Gemini Browser Session & Official App (Detached from Laptop Antigravity)
        SettingsGroupCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Gemini App & Browser Session", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                Text(
                    "Detached from laptop Antigravity login. Open your signed-in Gemini web session or official Gemini app directly using your consumer Google AI Pro quota.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { openChromeCustomTab(context, "https://gemini.google.com/app") },
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.brandBlue, contentColor = Color.White),
                        modifier = Modifier.weight(1f).height(46.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Gemini Web", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { openChromeCustomTab(context, "https://gemini.google.com/usage") },
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.weight(1f).height(46.dp),
                    ) {
                        Text("Live Limits", color = palette.textPrimary, maxLines = 1)
                    }
                }
                OutlinedButton(
                    onClick = {
                        val launch = context.packageManager.getLaunchIntentForPackage("com.google.android.apps.bard")
                        if (launch != null) context.startActivity(launch) else openChromeCustomTab(context, "https://gemini.google.com/app")
                    },
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                ) {
                    Text("Open Official Gemini App", color = palette.textPrimary)
                }
            }
        }

        // OpenAI Plus / Pro Subscription Card
        var editingOpenAiLabel by remember { mutableStateOf(false) }
        var openAiLabelDraft by remember { mutableStateOf("") }
        SettingsGroupCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val oSub = status?.openaiSub
                val oEmail = oSub?.accountEmail?.ifBlank { "" } ?: ""
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("ChatGPT Plus / Pro", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        if (oEmail.isNotBlank()) {
                            Text(oEmail, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                        }
                    }
                    StatusPill(oSub?.authenticated == true, labelTrue = "Connected · OAuth")
                }
                if (oSub?.authenticated == true) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.surfaceBubble)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            "Plan: ${oSub.planType.ifBlank { "ChatGPT Plus / Pro Subscription (\$0 extra API billing)" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textPrimary,
                        )
                        if (oSub.activeModel.isNotBlank()) {
                            Text(
                                "Active model: ${oSub.activeModel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accentGemini,
                            )
                        }
                        if (oSub.quotaSummary.isNotBlank()) {
                            Text(oSub.quotaSummary, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        }
                    }
                    if (!editingOpenAiLabel) {
                        Text(
                            "Set ChatGPT email label for display",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.brandBlue,
                            modifier = Modifier
                                .clickable {
                                    openAiLabelDraft = if (oEmail.startsWith("ChatGPT OAuth")) "" else oEmail
                                    editingOpenAiLabel = true
                                }
                                .padding(vertical = 2.dp),
                        )
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FlatTonalTextField(
                                value = openAiLabelDraft,
                                onValueChange = { openAiLabelDraft = it },
                                placeholder = "e.g. name@gmail.com",
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = {
                                    vm.saveAccountLabel("openai_sub", openAiLabelDraft)
                                    editingOpenAiLabel = false
                                },
                                shape = RoundedCornerShape(18.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = palette.brandBlue, contentColor = Color.White),
                            ) { Text("Save") }
                        }
                    }
                } else {
                    Text(
                        oSub?.detail?.ifBlank { "Uses official codex login --device-auth flow with your ChatGPT Plus/Pro account." }
                            ?: "Sign in via official OpenAI Codex Device Authorization.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                    )
                }
                Button(
                    onClick = {
                        vm.startOpenAiDeviceLogin { url, code ->
                            if (code.isNotBlank()) clipboard.setText(AnnotatedString(code))
                            openChromeCustomTab(context, url)
                        }
                    },
                    enabled = !busy,
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.brandBlue, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text(
                        if (oSub?.authenticated == true) "Reconnect ChatGPT Plus/Pro" else "Sign in with ChatGPT Plus/Pro",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                    )
                }
                val dev = openAiDev
                if (dev != null && dev.userCode.isNotBlank()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.surfaceBubble)
                            .clickable { clipboard.setText(AnnotatedString(dev.userCode)) }
                            .padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text("One-time device code (tap to copy)", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                dev.userCode,
                                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Monospace, letterSpacing = 2.sp),
                                color = palette.textPrimary,
                            )
                            Spacer(Modifier.width(8.dp))
                            Icon(Icons.Rounded.ContentCopy, null, tint = palette.brandBlue, modifier = Modifier.size(18.dp))
                        }
                        if (dev.loginUrl.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Open OpenAI Verification Page ↗",
                                color = palette.brandBlue,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.clickable { openChromeCustomTab(context, dev.loginUrl) },
                            )
                        }
                    }
                }
            }
        }

        // Optional Direct API Keys Card
        SettingsGroupCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Direct API Keys (Optional)", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                ApiKeyRow(
                    label = "Google AI Studio (Gemini 4 / TTS / Embed)",
                    authenticated = status?.googleApi?.authenticated == true,
                    keyUrl = status?.googleApi?.keyUrl ?: "https://aistudio.google.com/app/apikey",
                    value = geminiKey,
                    onValueChange = { geminiKey = it },
                    onSave = { vm.saveProviderApiKey("google", geminiKey); geminiKey = "" },
                )
                CardDivider()
                ApiKeyRow(
                    label = "OpenAI API Platform",
                    authenticated = status?.openaiApi?.authenticated == true,
                    keyUrl = status?.openaiApi?.keyUrl ?: "https://platform.openai.com/api-keys",
                    value = openAiKey,
                    onValueChange = { openAiKey = it },
                    onSave = { vm.saveProviderApiKey("openai", openAiKey); openAiKey = "" },
                )
                CardDivider()
                ApiKeyRow(
                    label = "Anthropic Console",
                    authenticated = status?.anthropicApi?.authenticated == true,
                    keyUrl = status?.anthropicApi?.keyUrl ?: "https://console.anthropic.com/settings/keys",
                    value = anthropicKey,
                    onValueChange = { anthropicKey = it },
                    onSave = { vm.saveProviderApiKey("anthropic", anthropicKey); anthropicKey = "" },
                )
            }
        }

        // GitHub Sync Status
        val ghVersion by vm.githubSyncedVersion.collectAsState()
        SettingsGroupCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("GitHub Releases Sync", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary, modifier = Modifier.weight(1f))
                    StatusPill(
                        connected = ghVersion != null || status?.github?.authenticated == true,
                        labelTrue = if (ghVersion != null) "Synced · v$ghVersion" else "Synced",
                        labelFalse = "Checking…",
                    )
                }
                Text(
                    "${status?.github?.repo ?: "Ranjitbarnala0/gemini-custom"}" +
                        if (!status?.github?.account.isNullOrBlank()) " · @${status?.github?.account}" else " · Public Releases (5G & Wi-Fi)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                )
                OutlinedButton(
                    onClick = { openChromeCustomTab(context, "https://github.com/${status?.github?.repo ?: "Ranjitbarnala0/gemini-custom"}/releases") },
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open GitHub Releases")
                }
            }
        }

        Button(
            onClick = { vm.refreshModels() },
            enabled = !busy,
            shape = RoundedCornerShape(24.dp),
            colors = ButtonDefaults.buttonColors(containerColor = palette.surfaceCard, contentColor = palette.textPrimary),
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Refresh Live Models")
        }
    }
}

@Composable
private fun ApiKeyRow(
    label: String,
    authenticated: Boolean,
    keyUrl: String,
    value: String,
    onValueChange: (String) -> Unit,
    onSave: () -> Unit,
) {
    val context = LocalContext.current
    val palette = LocalGcPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary, modifier = Modifier.weight(1f))
            StatusPill(authenticated, labelTrue = "Active", labelFalse = "Unset")
        }
        FlatTonalTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = "Paste API key",
            isPassword = true,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { openChromeCustomTab(context, keyUrl) },
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text("Get Key ↗", maxLines = 1)
            }
            Button(
                onClick = onSave,
                enabled = value.isNotBlank(),
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.brandBlue, contentColor = Color.White),
                modifier = Modifier.weight(1f),
            ) {
                Text("Save Key")
            }
        }
    }
}

// ── 2. Usage Limits & Memory Density Presets ─────────────────────────────────

@Composable
private fun UsageLimitsSection(vm: MainViewModel) {
    val context = LocalContext.current
    val palette = LocalGcPalette.current
    val prefs by vm.prefs.collectAsState()
    val vaultFiles by vm.vaultFiles.collectAsState()
    val usage by vm.usageLimits.collectAsState()
    val status by vm.authStatus.collectAsState()
    val totalVaultTokens = vaultFiles.sumOf { it.tokenCount }

    LaunchedEffect(Unit) {
        vm.refreshUsageLimits(force = true)
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Official Consumer Gemini App Usage Card (Google AI Pro browser/app quota — detached from Antigravity)
        SettingsGroupCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Gemini App Limits", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                Text(
                    "Your Google AI Pro 5-hour & weekly allowance directly from gemini.google.com/usage. Completely detached from your laptop's Antigravity login.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = { openChromeCustomTab(context, "https://gemini.google.com/usage") },
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.brandBlue, contentColor = Color.White),
                        modifier = Modifier.weight(1f).height(46.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Check live limits", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { openChromeCustomTab(context, "https://gemini.google.com/app") },
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.height(46.dp),
                    ) {
                        Text("Gemini Web", color = palette.textPrimary, maxLines = 1)
                    }
                }
                OutlinedButton(
                    onClick = {
                        val launch = context.packageManager.getLaunchIntentForPackage("com.google.android.apps.bard")
                        if (launch != null) {
                            context.startActivity(launch)
                        } else {
                            openChromeCustomTab(context, "https://gemini.google.com/app")
                        }
                    },
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                ) {
                    Text("Open Official Gemini App", color = palette.textPrimary, maxLines = 1)
                }
            }
        }

        // Separate Quota Pools Status
        SettingsGroupCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Standalone Quota Pools", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                Text(
                    "Antigravity CLI is detached. Switching your laptop's Antigravity account will never affect this app.",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                )
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Google AI Studio API", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary, modifier = Modifier.weight(1f))
                    StatusPill(status?.googleApi?.authenticated == true || prefs.localGeminiKey.isNotBlank(), labelTrue = "Active (Standalone)", labelFalse = "Unset")
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("ChatGPT Plus / Pro (Codex)", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary, modifier = Modifier.weight(1f))
                    StatusPill(status?.openaiSub?.authenticated == true, labelTrue = "Active (Separate)", labelFalse = "Unset")
                }
            }
        }

        SettingsGroupCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Context Memory Density", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                Text(
                    "Feed maximum verbatim history and full Memory Vault dossiers instead of lossy bullet summaries.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                )
                listOf(
                    Triple("focused_64k", "Focused · 64K", "Fast lightweight queries"),
                    Triple("deep_256k", "Deep · 256K", "Strong multi-turn coding & daily planning"),
                    Triple("dense_600k", "Dense · 600K (Default)", "Full project dossiers + deep long-term memory"),
                    Triple("unleashed_1m", "Unleashed · 1M", "Maximum verbatim window for mega-threads"),
                ).forEach { (id, title, sub) ->
                    val selected = prefs.defaultDensityPreset == id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (selected) palette.brandBlue.copy(alpha = 0.18f) else palette.surfaceBubble)
                            .clickable {
                                vm.selectModelAndPreset(prefs.defaultProvider, prefs.defaultModel, prefs.defaultTemperament, id)
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(title, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                            Text(sub, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        }
                        if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = palette.brandBlue, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        SettingsGroupCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Living Memory Footprint", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                Text("${vaultFiles.size} dossiers indexed · $totalVaultTokens tokens total", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
            }
        }
    }
}

// ── 3. Notifications & HyperOS Battery Shield ────────────────────────────────

@Composable
private fun NotificationsSection(vm: MainViewModel) {
    val context = LocalContext.current
    val palette = LocalGcPalette.current
    val prefs by vm.prefs.collectAsState()

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SettingsGroupCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Active stream shield", style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
                    Text("Keeps HyperOS/MIUI from killing background replies", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                }
                Switch(
                    checked = prefs.notificationsEnabled,
                    onCheckedChange = { vm.updateNotifications(it) },
                    colors = SwitchDefaults.colors(checkedTrackColor = palette.brandBlue),
                )
            }
            CardDivider()
            SettingsRow(
                icon = PdfIcons.BellOutline,
                label = "System notification settings",
                onClick = {
                    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    }
                    runCatching { context.startActivity(intent) }
                },
            )
            CardDivider()
            SettingsRow(
                icon = PdfIcons.DeviceSparkle,
                label = "Disable battery restrictions",
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                            data = Uri.parse("package:${context.packageName}")
                        }
                        runCatching { context.startActivity(intent) }
                    }
                },
            )
        }
    }
}

// ── 4. Personal Context (Edit Zone 1 Identity Dossiers Directly) ─────────────

@Composable
private fun PersonalContextSection(vm: MainViewModel) {
    val palette = LocalGcPalette.current
    val editingPath by vm.editingVaultPath.collectAsState()
    val editingBody by vm.editingVaultBody.collectAsState()
    val importStatus by vm.importStatus.collectAsState()
    val targets = listOf(
        "00_CORE_IDENTITY.md" to "Identity",
        "01_COMPANION_BOND.md" to "Bond",
        "02_HABITS_AND_WORKFLOWS.md" to "Habits",
    )
    var tab by remember { mutableIntStateOf(0) }
    val cleanBody = remember(editingPath, editingBody) {
        com.ranjit.geminicustom.ui.memory.cleanDossierTextForDisplay(editingBody)
    }
    var draft by remember(editingPath, cleanBody) { mutableStateOf(cleanBody) }
    var showPasteBox by remember { mutableStateOf(false) }
    var pastedNotes by remember { mutableStateOf("") }

    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importMemoryUri(uri)
    }

    LaunchedEffect(tab) {
        vm.openVaultFile(targets[tab].first)
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Direct Upload & Auto-Organize Card
        SettingsGroupCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Upload & Auto-Organize Memory", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                Text(
                    "Drop files or paste notes about yourself. Gemini Custom strips clutter, deduplicates, and organizes everything cleanly into Identity, Bond, Habits, and Domain notebooks.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                )
                Button(
                    onClick = { docPicker.launch(arrayOf("application/zip", "application/json", "text/*", "*/*")) },
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.brandBlue, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Icon(PdfIcons.UploadTrayImport, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Upload File (.txt / .md / .json / .zip)")
                }
                OutlinedButton(
                    onClick = { showPasteBox = !showPasteBox },
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                ) {
                    Text(if (showPasteBox) "Hide Paste Box" else "Paste Notes to Organize", color = palette.textPrimary)
                }
                if (showPasteBox) {
                    FlatTonalTextField(
                        value = pastedNotes,
                        onValueChange = { pastedNotes = it },
                        placeholder = "Paste preferences, projects, habits, or exported memories…",
                        singleLine = false,
                        minLines = 5,
                        monospace = false,
                    )
                    Button(
                        onClick = {
                            vm.organizeRawMemoryText(pastedNotes)
                            pastedNotes = ""
                            showPasteBox = false
                        },
                        enabled = pastedNotes.isNotBlank(),
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.brandBlue, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                    ) { Text("Organize into Memory") }
                }
                if (!importStatus.isNullOrBlank()) {
                    Text(importStatus ?: "", style = MaterialTheme.typography.labelMedium, color = palette.accentSage)
                }
            }
        }

        // Clean Hashtag-Free Core Dossier Editor
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            targets.forEachIndexed { idx, (_, label) ->
                val sel = tab == idx
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (sel) Color.White else palette.textSecondary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (sel) palette.brandBlue else palette.surfaceCard)
                        .clickable { tab = idx }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
        SettingsGroupCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(targets[tab].second, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                FlatTonalTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = "Write naturally — no hashtags needed.",
                    singleLine = false,
                    minLines = 10,
                    monospace = false,
                )
                Button(
                    onClick = { vm.saveVaultFile(targets[tab].first, draft) },
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.brandBlue, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) { Text("Save to Memory Vault") }
            }
        }
    }
}

// ── 5. Avatar & 6-Axis Soul Forge ────────────────────────────────────────────

@Composable
private fun AvatarSoulSection(vm: MainViewModel) {
    val palette = LocalGcPalette.current
    val prefs by vm.prefs.collectAsState()
    val view = LocalView.current

    var candor by remember(prefs.soulCandor) { mutableFloatStateOf(prefs.soulCandor.toFloatOrNull() ?: 0.85f) }
    var stillness by remember(prefs.soulStillness) { mutableFloatStateOf(prefs.soulStillness.toFloatOrNull() ?: 0.45f) }
    var dryWit by remember(prefs.soulDryWit) { mutableFloatStateOf(prefs.soulDryWit.toFloatOrNull() ?: 0.62f) }
    var expansiveness by remember(prefs.soulExpansiveness) { mutableFloatStateOf(prefs.soulExpansiveness.toFloatOrNull() ?: 0.50f) }
    var pushback by remember(prefs.soulPushback) { mutableFloatStateOf(prefs.soulPushback.toFloatOrNull() ?: 0.80f) }
    var attunement by remember(prefs.soulAttunement) { mutableFloatStateOf(prefs.soulAttunement.toFloatOrNull() ?: 0.78f) }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SettingsGroupCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Companion Nature", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                listOf(
                    Triple("kindred", "Kindred Architect", "Grounded co-builder · dry understatement · loyal continuity"),
                    Triple("rain_cedar", "Rain & Cedar", "Unhurried stillness · reflective presence · zero noise"),
                    Triple("flint_iron", "Flint & Iron", "Principal sparring partner · razor direct · zero fluff"),
                    Triple("spark", "Mercurial Spark", "Lateral polymath · sharp banter · wild connections"),
                ).forEach { (id, title, sub) ->
                    val sel = prefs.defaultTemperament == id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (sel) palette.brandBlue.copy(alpha = 0.18f) else palette.surfaceBubble)
                            .clickable {
                                Haptics.segment(view)
                                vm.selectModelAndPreset(prefs.defaultProvider, prefs.defaultModel, id, prefs.defaultDensityPreset)
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(title, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                            Text(sub, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        }
                        if (sel) Icon(Icons.Rounded.CheckCircle, null, tint = palette.brandBlue, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        SettingsGroupCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Soul Forge (6-Axis Vector)", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                SoulAxisSlider("Candor ↔ Tact", candor) { candor = it }
                SoulAxisSlider("Stillness ↔ Energy", stillness) { stillness = it }
                SoulAxisSlider("Dry Wit & Edge", dryWit) { dryWit = it }
                SoulAxisSlider("Concise ↔ Expansive", expansiveness) { expansiveness = it }
                SoulAxisSlider("Intellectual Pushback", pushback) { pushback = it }
                SoulAxisSlider("Emotional Attunement", attunement) { attunement = it }
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = {
                        Haptics.confirm(view)
                        vm.saveSoulVector(candor, stillness, dryWit, expansiveness, pushback, attunement)
                    },
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.brandBlue, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) { Text("Apply Soul Vector") }
            }
        }
    }
}

@Composable
private fun SoulAxisSlider(label: String, value: Float, onChange: (Float) -> Unit) {
    val palette = LocalGcPalette.current
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textPrimary)
            Text(String.format("%.2f", value), style = MaterialTheme.typography.labelSmall, color = palette.brandBlue)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            colors = SliderDefaults.colors(thumbColor = palette.brandBlue, activeTrackColor = palette.brandBlue),
        )
    }
}

// ── 6. Voice ─────────────────────────────────────────────────────────────────

@Composable
private fun VoiceSection(vm: MainViewModel) {
    val palette = LocalGcPalette.current
    val prefs by vm.prefs.collectAsState()
    val voices by vm.voices.collectAsState()
    var speed by remember(prefs.voiceSpeed) { mutableFloatStateOf(prefs.voiceSpeed) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SettingsGroupCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Official Gemini & Antigravity Voices", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                val hasDirectKey = prefs.localGeminiKey.isNotBlank()
                Text(
                    if (hasDirectKey) {
                        "Native Google Gemini 3.8 Flash TTS is active (Puck, Kore, Fola, Aoede, Charon, Sulafat, Fenrir, Despina, Achird, Gacrux)."
                    } else {
                        "Using 24kHz neural voice bridge. Add a free Google AI Studio key in Manage account for 100% native Gemini 3.8 Flash TTS voices."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (hasDirectKey) palette.accentSage else palette.textSecondary,
                )
                voices.forEach { v ->
                    val sel = prefs.voiceId == v.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (sel) palette.brandBlue.copy(alpha = 0.18f) else palette.surfaceBubble)
                            .clickable {
                                vm.updateVoiceSettings(prefs.autoSpeakReplies, speed, v.id)
                            }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(v.label, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                            Text("${v.gender} · ${v.accent}", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        }
                        if (sel) Icon(Icons.Rounded.CheckCircle, null, tint = palette.brandBlue, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        SettingsGroupCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-speak replies", style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
                        Text("Read completed replies automatically", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    }
                    Switch(
                        checked = prefs.autoSpeakReplies,
                        onCheckedChange = { vm.updateVoiceSettings(it, speed, prefs.voiceId) },
                        colors = SwitchDefaults.colors(checkedTrackColor = palette.brandBlue),
                    )
                }
                CardDivider()
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Playback speed", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                        Text(String.format("%.2fx", speed), style = MaterialTheme.typography.labelSmall, color = palette.brandBlue)
                    }
                    Slider(
                        value = speed,
                        valueRange = 0.75f..2.0f,
                        onValueChange = { speed = it },
                        onValueChangeFinished = { vm.updateVoiceSettings(prefs.autoSpeakReplies, speed, prefs.voiceId) },
                        colors = SliderDefaults.colors(thumbColor = palette.brandBlue, activeTrackColor = palette.brandBlue),
                    )
                }
                Button(
                    onClick = { vm.testVoice(prefs.voiceId) },
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.voiceCircleBg, contentColor = palette.voiceCircleIcon),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Icon(PdfIcons.SpeakingHeadWave, null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Play Studio Voice Sample")
                }
            }
        }
    }
}

// ── 7. Media & Audio Cache ───────────────────────────────────────────────────

@Composable
private fun MediaSection(vm: MainViewModel) {
    val palette = LocalGcPalette.current
    val cacheBytes by vm.audioCacheBytes.collectAsState()
    val mbText = String.format("%.2f MB", cacheBytes / (1024.0 * 1024.0))

    SettingsGroupCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("In-App Media & TTS Cache", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            Text("Embedded MediaStore picker keeps HyperOS/MIUI from killing drafts when attaching photos.", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
            Text("Cached voice audio: $mbText", style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
            OutlinedButton(
                onClick = { vm.clearAudioCache() },
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Clear Audio Cache") }
        }
    }
}

// ── 8. Device Controls + 1-Click GitHub OTA Software Update Card ─────────────

@Composable
private fun DeviceControlsAndOtaSection(vm: MainViewModel) {
    val palette = LocalGcPalette.current
    val prefs by vm.prefs.collectAsState()
    val healthText by vm.healthText.collectAsState()
    val outboxCount by vm.pendingOutboxCount.collectAsState()
    val otaPhase by vm.otaPhase.collectAsState()

    var url by remember(prefs.gatewayUrl) { mutableStateOf(prefs.gatewayUrl) }
    var token by remember(prefs.bearerToken) { mutableStateOf(prefs.bearerToken) }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // 1-Click GitHub Software Update Card
        SettingsGroupCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Software Update · GitHub OTA", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                Text(
                    "Installed: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) · Ranjitbarnala0/gemini-custom",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                )

                when (val ph = otaPhase) {
                    is OtaPhase.Idle -> {
                        Button(
                            onClick = { vm.checkForUpdates() },
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.brandBlue, contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) { Text("Check for GitHub Updates") }
                    }
                    is OtaPhase.Checking -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = palette.brandBlue, strokeWidth = 2.dp)
                            Text("Checking GitHub Releases…", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                        }
                    }
                    is OtaPhase.UpToDate -> {
                        StatusPill(true, labelTrue = "Up to date (v${ph.currentVersion})")
                        OutlinedButton(
                            onClick = { vm.checkForUpdates() },
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Check Again") }
                    }
                    is OtaPhase.UpdateAvailable -> {
                        Text("New version v${ph.info.latestVersion} available", style = MaterialTheme.typography.bodyLarge, color = palette.brandBlue)
                        if (ph.info.releaseNotes.isNotBlank()) {
                            Text(ph.info.releaseNotes.take(400), style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                        }
                        Button(
                            onClick = { vm.downloadUpdate() },
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.brandBlue, contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) { Text("Download Update (1-Click)") }
                    }
                    is OtaPhase.Downloading -> {
                        Text("Downloading v${ph.info.latestVersion} · ${ph.progressPct}%", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                        LinearProgressIndicator(
                            progress = { ph.progressPct / 100f },
                            color = palette.brandBlue,
                            trackColor = palette.surfaceBubble,
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        )
                    }
                    is OtaPhase.ReadyToInstall -> {
                        StatusPill(true, labelTrue = "Ready · v${ph.info.latestVersion} downloaded")
                        Button(
                            onClick = { vm.installDownloadedApk() },
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.brandBlue, contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) { Text("Install Update Now") }
                    }
                    is OtaPhase.Error -> {
                        Text(ph.message, style = MaterialTheme.typography.bodyMedium, color = palette.accentDanger)
                        OutlinedButton(
                            onClick = { vm.checkForUpdates() },
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Retry Update Check") }
                    }
                }
            }
        }

        // Tailscale Gateway Pairing Card
        SettingsGroupCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Gateway & Tailscale Pairing", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                FlatTonalTextField(
                    value = url,
                    onValueChange = { url = it },
                    placeholder = "Gateway URL (auto-discovered on Wi-Fi)",
                )
                FlatTonalTextField(
                    value = token,
                    onValueChange = { token = it },
                    placeholder = "Bearer Token (auto-paired on LAN)",
                    isPassword = true,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { vm.autoDiscoverAndSync(silent = false) },
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.brandBlue, contentColor = Color.White),
                        modifier = Modifier.weight(1f).height(46.dp),
                    ) { Text("Auto-Sync Now") }
                    OutlinedButton(
                        onClick = { vm.saveConnectionAndPing(url, token) },
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.height(46.dp),
                    ) { Text("Save") }
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-download updates on Wi-Fi", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                        Text("Checks GitHub on launch and pre-downloads APK silently", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    }
                    Switch(
                        checked = prefs.autoDownloadUpdates,
                        onCheckedChange = { vm.updateAutoDownloadUpdates(it) },
                        colors = SwitchDefaults.colors(checkedTrackColor = palette.brandBlue),
                    )
                }
                CardDivider()
                val adbSt by vm.adbStatus.collectAsState()
                LaunchedEffect(Unit) { vm.refreshAdbStatus() }
                val firstDev = adbSt?.devices?.firstOrNull()
                if (firstDev != null) {
                    val usbMsg = when (firstDev.state) {
                        "device" -> "USB Auto-Install Armed · ${firstDev.model.ifBlank { firstDev.serial }} (ready)"
                        "unauthorized" -> "USB phone detected (${firstDev.serial}) — tap 'Allow USB debugging' on phone for direct auto-reinstall."
                        else -> "USB device ${firstDev.serial}: ${firstDev.state}"
                    }
                    Text(usbMsg, style = MaterialTheme.typography.labelSmall, color = if (firstDev.state == "device") palette.accentSage else palette.accentGemini)
                }
                Text(healthText, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                Text("Offline outbox queue: $outboxCount pending", style = MaterialTheme.typography.labelSmall, color = if (outboxCount > 0) palette.accentGemini else palette.textMuted)
            }
        }
    }
}

// ── 9. Import Memory ─────────────────────────────────────────────────────────

@Composable
private fun ImportMemorySection(vm: MainViewModel) {
    val palette = LocalGcPalette.current
    val importStatus by vm.importStatus.collectAsState()
    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importMemoryUri(uri)
    }

    SettingsGroupCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Import Memory Archive", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            Text(
                "Upload ChatGPT conversations.json exports, Gemini notes, Markdown dossiers, or plain text files. Mnemosyne converts them into Git-versioned dossiers inside vault/imported/.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
            )
            Button(
                onClick = { docPicker.launch(arrayOf("application/json", "text/*", "*/*")) },
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.brandBlue, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Icon(PdfIcons.UploadTrayImport, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Choose .json / .md / .txt Export")
            }
            if (!importStatus.isNullOrBlank()) {
                Text(importStatus ?: "", style = MaterialTheme.typography.labelMedium, color = palette.accentSage)
            }
        }
    }
}

// ── 10. Contact Info / Custom Vocabulary Glossary ────────────────────────────

@Composable
private fun ContactsVocabSection(vm: MainViewModel) {
    val palette = LocalGcPalette.current
    val terms by vm.vocabTerms.collectAsState()
    val status by vm.vocabStatus.collectAsState()
    var newTerm by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { vm.loadVocab() }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SettingsGroupCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Names & Custom Vocabulary", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                Text(
                    "Synced to 04_CUSTOM_VOCABULARY.json so voice dictation recognizes your people, projects, and acronyms accurately.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlatTonalTextField(
                        value = newTerm,
                        onValueChange = { newTerm = it },
                        placeholder = "Add name or term",
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = {
                            val t = newTerm.trim()
                            if (t.isNotEmpty()) {
                                vm.saveVocab(terms + t)
                                newTerm = ""
                            }
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(palette.brandBlue),
                    ) {
                        Icon(Icons.Rounded.Add, "Add", tint = Color.White)
                    }
                }
                if (!status.isNullOrBlank()) {
                    Text(status ?: "", style = MaterialTheme.typography.labelSmall, color = palette.accentSage)
                }
            }
        }

        if (terms.isNotEmpty()) {
            SettingsGroupCard {
                terms.forEachIndexed { idx, term ->
                    if (idx > 0) CardDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(term, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary, modifier = Modifier.weight(1f))
                        IconButton(onClick = { vm.saveVocab(terms.filterIndexed { i, _ -> i != idx }) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.Close, "Remove", tint = palette.textSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}
