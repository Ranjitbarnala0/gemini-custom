package com.ranjit.geminicustom.ui.memory

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.ranjit.geminicustom.ui.theme.LocalGcPalette
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private data class ZoneBar(val label: String, val tokens: Int, val color: Color)
private data class ManifestFileRow(val path: String, val title: String, val zone: Int, val tokens: Int, val reason: String)

/**
 * Glass-Box Context X-Ray Inspector:
 * Shows exact Zone 0–5 token breakdown, cache hit %, Turn #1 Genesis Lock, and every active Vault dossier.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContextXRaySheet(
    manifestJson: String?,
    onDismiss: () -> Unit,
) {
    val palette = LocalGcPalette.current
    val parsed = remember(manifestJson) {
        runCatching {
            if (manifestJson.isNullOrBlank()) null else Json.parseToJsonElement(manifestJson).jsonObject
        }.getOrNull()
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = palette.surfaceBase) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Memory, null, tint = palette.accentGemini)
                Spacer(Modifier.width(8.dp))
                Text("Context X-Ray · Glass Box", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            }

            if (parsed == null) {
                Text(
                    "Send a message through your Gateway to inspect exact Zone 0–5 token allocation, prefix cache ratio, and recalled Vault dossiers.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                )
            } else {
                val total = parsed["total_tokens"]?.jsonPrimitive?.intOrNull ?: 0
                val presetCap = parsed["preset_cap"]?.jsonPrimitive?.intOrNull ?: 600_000
                val cachePct = parsed["cache_hit_pct"]?.jsonPrimitive?.doubleOrNull ?: 0.0
                val recallMs = parsed["recall_latency_ms"]?.jsonPrimitive?.intOrNull ?: 0
                val archived = parsed["archived_turns"]?.jsonPrimitive?.intOrNull ?: 0
                val genesisLocked = parsed["genesis_locked"]?.jsonPrimitive?.booleanOrNull ?: false
                val register = parsed["register"]?.jsonPrimitive?.content ?: "HYBRID"
                val zonesObj = parsed["zones"]?.jsonObject

                val bars = listOf(
                    ZoneBar("Z0 Soul", zonesObj?.get("z0_soul")?.jsonPrimitive?.intOrNull ?: 0, palette.accentKindred),
                    ZoneBar("Z1 Identity", zonesObj?.get("z1_identity")?.jsonPrimitive?.intOrNull ?: 0, palette.accentSage),
                    ZoneBar("Z2 Projects", zonesObj?.get("z2_projects")?.jsonPrimitive?.intOrNull ?: 0, palette.accentGemini),
                    ZoneBar("Z3 Genesis", zonesObj?.get("z3_genesis")?.jsonPrimitive?.intOrNull ?: 0, palette.genesisGold),
                    ZoneBar("Z4 History", zonesObj?.get("z4_history")?.jsonPrimitive?.intOrNull ?: 0, Color(0xFF8B9DC3)),
                    ZoneBar("Z5 Recall", zonesObj?.get("z5_recall")?.jsonPrimitive?.intOrNull ?: 0, Color(0xFFC89BFF)),
                )
                val sumBars = bars.sumOf { it.tokens }.coerceAtLeast(1)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("${formatK(total)} / ${formatK(presetCap)} tok", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    Text("${cachePct}% cached · ${recallMs}ms scout", style = MaterialTheme.typography.labelSmall, color = palette.accentSage)
                }

                // Stacked proportional bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(palette.surfaceElevated),
                ) {
                    bars.filter { it.tokens > 0 }.forEach { b ->
                        Box(
                            modifier = Modifier
                                .weight((b.tokens.toFloat() / sumBars).coerceAtLeast(0.03f))
                                .height(14.dp)
                                .background(b.color),
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.surfaceElevated)
                        .border(1.dp, palette.hairline, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.Lock, null, tint = if (genesisLocked) palette.genesisGold else palette.textMuted, modifier = Modifier.size(16.dp))
                    Text(
                        text = if (genesisLocked) "Turn #1 Genesis Locked in Zone 3 · Register: $register · Archived: $archived" else "New Thread · Register: $register",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textPrimary,
                    )
                }

                // Zone Legend
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    bars.chunked(2).forEach { pair ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            pair.forEach { b ->
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(b.color))
                                    Spacer(Modifier.width(6.dp))
                                    Text("${b.label}: ${formatK(b.tokens)}", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                }
                            }
                        }
                    }
                }

                val files = parsed["vault_files"]?.jsonArray?.mapNotNull { el ->
                    val o = el.jsonObject
                    ManifestFileRow(
                        path = o["path"]?.jsonPrimitive?.content ?: return@mapNotNull null,
                        title = o["title"]?.jsonPrimitive?.content ?: "",
                        zone = o["zone"]?.jsonPrimitive?.intOrNull ?: 0,
                        tokens = o["tokens"]?.jsonPrimitive?.intOrNull ?: 0,
                        reason = o["reason"]?.jsonPrimitive?.content ?: "",
                    )
                } ?: emptyList()

                if (files.isNotEmpty()) {
                    Text("Loaded Vault Dossiers (${files.size})", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(files, key = { "${it.zone}:${it.path}" }) { f ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.surfaceElevated)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Z${f.zone}", style = MaterialTheme.typography.labelSmall, color = palette.accentGemini, modifier = Modifier.width(26.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(f.title.ifBlank { f.path }, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                                    Text("${f.path} · ${f.reason}", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                                }
                                Text("${f.tokens}t", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatK(v: Int): String = if (v >= 1000) String.format("%.1fK", v / 1000.0) else "$v"
