package com.ranjit.geminicustom.ui.memory

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.ranjit.geminicustom.data.local.VaultFileEntity
import com.ranjit.geminicustom.data.remote.BeliefDto
import com.ranjit.geminicustom.data.remote.GitCommitDto
import com.ranjit.geminicustom.ui.theme.LocalGcPalette

@Composable
fun MemoryStudioScreen(
    files: List<VaultFileEntity>,
    commits: List<GitCommitDto>,
    beliefs: List<BeliefDto>,
    statusBanner: String,
    activeEditPath: String?,
    activeEditBody: String,
    activeDiffText: String?,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onTriggerWeave: () -> Unit,
    onOpenFile: (String) -> Unit,
    onSaveFile: (String, String) -> Unit,
    onCloseFile: () -> Unit,
    onViewDiff: (String) -> Unit,
    onCloseDiff: () -> Unit,
) {
    val palette = LocalGcPalette.current
    var tab by remember { mutableIntStateOf(0) }
    var draftBody by remember(activeEditPath, activeEditBody) { mutableStateOf(activeEditBody) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bgCanvas)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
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
                Text("Memory Studio · Mnemosyne", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                Text(statusBanner, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
            }
            IconButton(onClick = onTriggerWeave) {
                Icon(Icons.Rounded.AutoFixHigh, "Weave Vault", tint = palette.accentKindred)
            }
        }

        if (activeEditPath != null) {
            Text(activeEditPath, style = MaterialTheme.typography.labelSmall, color = palette.accentGemini)
            OutlinedTextField(
                value = draftBody,
                onValueChange = { draftBody = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace, color = palette.textPrimary),
            )
            Button(
                onClick = { onSaveFile(activeEditPath, draftBody) },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = palette.accentKindred, contentColor = palette.bgCanvas),
            ) {
                Icon(Icons.Rounded.Save, null)
                Spacer(Modifier.width(6.dp))
                Text("Commit to Git Vault")
            }
            return@Column
        }

        if (activeDiffText != null) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.surfaceCode)
                    .border(1.dp, palette.hairline, RoundedCornerShape(12.dp))
                    .padding(12.dp),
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

        // Tabs: Dossiers | Git History | Belief Evolution
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Dossiers (${files.size})", "Git Log", "Evolution").forEachIndexed { idx, label ->
                val sel = tab == idx
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (sel) palette.bgCanvas else palette.textSecondary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (sel) palette.accentKindred else palette.surfaceElevated)
                        .clickable { tab = idx; if (idx == 0) onRefresh() }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }

        when (tab) {
            0 -> LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(files, key = { it.relPath }) { f ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.surfaceBase)
                            .border(1.dp, palette.hairline, RoundedCornerShape(14.dp))
                            .clickable { onOpenFile(f.relPath) }
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(f.title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary, modifier = Modifier.weight(1f))
                            if (f.alwaysInclude) {
                                Text("ZONE 1", style = MaterialTheme.typography.labelSmall, color = palette.genesisGold)
                            }
                        }
                        Text("${f.relPath} · ${f.tokenCount} tok · ${f.category}", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    }
                }
            }
            1 -> LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(commits, key = { it.sha }) { c ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.surfaceBase)
                            .border(1.dp, palette.hairline, RoundedCornerShape(12.dp))
                            .clickable { onViewDiff(c.sha) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.History, null, tint = palette.accentGemini)
                        Spacer(Modifier.width(10.dp))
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
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.surfaceBase)
                            .border(1.dp, palette.hairline, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(b.domain.uppercase(), style = MaterialTheme.typography.labelSmall, color = palette.accentKindred)
                        Text("Old: ${b.old}", style = MaterialTheme.typography.bodyMedium, color = palette.textMuted)
                        Text("New: ${b.new}", style = MaterialTheme.typography.bodyMedium, color = palette.accentSage)
                        Text("Why: ${b.reason}", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    }
                }
                if (beliefs.isEmpty()) {
                    item {
                        Spacer(Modifier.height(16.dp))
                        Text("Belief evolution shifts appear here automatically as Memory Weaver rebuilds your dossiers.", color = palette.textSecondary)
                    }
                }
            }
        }
    }
}
