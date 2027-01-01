package com.ranjit.geminicustom.ui.memory

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ranjit.geminicustom.data.local.VaultFileEntity
import com.ranjit.geminicustom.data.remote.BeliefDto
import com.ranjit.geminicustom.data.remote.GitCommitDto
import com.ranjit.geminicustom.ui.theme.LocalGcPalette
import com.ranjit.geminicustom.ui.theme.PdfIcons
import com.ranjit.geminicustom.ui.theme.PdfSpacing

@Composable
fun MemoryStudioScreen(
    files: List<VaultFileEntity>,
    commits: List<GitCommitDto>,
    beliefs: List<BeliefDto>,
    statusBanner: String,
    importStatus: String? = null,
    activeEditPath: String?,
    activeEditBody: String,
    activeDiffText: String?,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onTriggerWeave: () -> Unit,
    onUploadMemoryUri: ((android.net.Uri) -> Unit)? = null,
    onOpenFile: (String) -> Unit,
    onSaveFile: (String, String) -> Unit,
    onCloseFile: () -> Unit,
    onViewDiff: (String) -> Unit,
    onCloseDiff: () -> Unit,
) {
    val palette = LocalGcPalette.current
    var tab by remember { mutableIntStateOf(0) }
    val cleanedInitial = remember(activeEditPath, activeEditBody) {
        cleanDossierTextForDisplay(activeEditBody)
    }
    var draftBody by remember(activeEditPath, cleanedInitial) { mutableStateOf(cleanedInitial) }

    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onUploadMemoryUri?.invoke(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bgCanvas)
            .padding(horizontal = PdfSpacing.ScreenHorizontal, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = {
                if (activeEditPath != null) onCloseFile()
                else if (activeDiffText != null) onCloseDiff()
                else onBack()
            }) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = palette.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Gemini Notebook", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                Text(statusBanner, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
            }
            if (onUploadMemoryUri != null && activeEditPath == null && activeDiffText == null) {
                IconButton(onClick = { docPicker.launch(arrayOf("application/zip", "application/json", "text/*", "*/*")) }) {
                    Icon(PdfIcons.UploadTrayImport, "Upload & Organize Memory", tint = palette.brandBlue, modifier = Modifier.size(22.dp))
                }
            }
            IconButton(onClick = onTriggerWeave) {
                Icon(Icons.Rounded.AutoFixHigh, "Weave Vault", tint = palette.brandBlue)
            }
        }

        if (!importStatus.isNullOrBlank() && activeEditPath == null) {
            Text(
                text = importStatus,
                style = MaterialTheme.typography.labelMedium,
                color = palette.accentSage,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.surfaceCard)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }

        if (activeEditPath != null) {
            Text(
                text = activeEditPath.substringAfterLast('/').replace('_', ' ').removeSuffix(".md"),
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            BasicTextField(
                value = draftBody,
                onValueChange = { draftBody = it },
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 16.sp,
                    lineHeight = 25.sp,
                    color = palette.textPrimary,
                ),
                cursorBrush = SolidColor(palette.brandBlue),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(palette.surfaceCard)
                    .padding(16.dp),
                decorationBox = { inner ->
                    if (draftBody.isEmpty()) {
                        Text(
                            "Write your notes naturally — no hashtags needed.",
                            style = MaterialTheme.typography.bodyLarge.copy(color = palette.textSecondary),
                        )
                    }
                    inner()
                },
            )
            Button(
                onClick = { onSaveFile(activeEditPath, draftBody) },
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.brandBlue, contentColor = Color.White),
            ) {
                Icon(Icons.Rounded.Save, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Save to Memory Vault")
            }
            return@Column
        }

        if (activeDiffText != null) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(palette.surfaceCode)
                    .padding(14.dp),
            ) {
                item {
                    Text(
                        activeDiffText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = palette.textPrimary,
                    )
                }
            }
            return@Column
        }

        // Tabs: Dossiers | History | Evolution
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Notebooks (${files.size})", "History", "Evolution").forEachIndexed { idx, label ->
                val sel = tab == idx
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (sel) Color.White else palette.textSecondary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (sel) palette.brandBlue else palette.surfaceCard)
                        .clickable { tab = idx; if (idx == 0) onRefresh() }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }

        when (tab) {
            0 -> LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(files, key = { it.relPath }) { f ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(palette.surfaceCard)
                            .clickable { onOpenFile(f.relPath) }
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(f.title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary, modifier = Modifier.weight(1f))
                            if (f.alwaysInclude) {
                                Text("CORE", style = MaterialTheme.typography.labelSmall, color = palette.brandBlue)
                            }
                        }
                        Text("${f.category.replaceFirstChar { it.uppercase() }} · ${f.tokenCount} tokens", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    }
                }
            }
            1 -> LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(commits, key = { it.sha }) { c ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(palette.surfaceCard)
                            .clickable { onViewDiff(c.sha) }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.History, null, tint = palette.accentGemini)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(c.message, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                            Text("${c.sha} · ${c.date.take(19)}", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                        }
                    }
                }
            }
            else -> LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(beliefs) { b ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(palette.surfaceCard)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(b.domain.uppercase(), style = MaterialTheme.typography.labelSmall, color = palette.brandBlue)
                        Text("Old: ${b.old}", style = MaterialTheme.typography.bodyMedium, color = palette.textMuted)
                        Text("New: ${b.new}", style = MaterialTheme.typography.bodyMedium, color = palette.accentSage)
                        Text("Why: ${b.reason}", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    }
                }
                if (beliefs.isEmpty()) {
                    item {
                        Spacer(Modifier.height(16.dp))
                        Text("Belief evolution shifts appear here automatically as Memory Weaver updates your notebooks.", color = palette.textSecondary)
                    }
                }
            }
        }
    }
}
