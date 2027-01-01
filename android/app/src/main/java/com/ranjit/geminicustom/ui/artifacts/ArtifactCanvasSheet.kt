package com.ranjit.geminicustom.ui.artifacts

import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.ranjit.geminicustom.ui.theme.LocalGcPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtifactCanvasSheet(
    language: String,
    code: String,
    onSaveToVault: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalGcPalette.current
    val clipboard = LocalClipboardManager.current
    val canPreview = language.lowercase() in setOf("html", "svg", "htm")
    var previewMode by remember { mutableStateOf(canPreview) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = palette.surfaceBase) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Artifact Canvas · ${language.uppercase()}", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary, modifier = Modifier.weight(1f))
                if (canPreview) {
                    Text(
                        text = if (previewMode) "Code" else "Preview",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.bgCanvas,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.accentGemini)
                            .clickable { previewMode = !previewMode }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                }
                IconButton(onClick = { onSaveToVault(language, code) }) {
                    Icon(Icons.Rounded.BookmarkAdd, "Save to Vault", tint = palette.accentKindred)
                }
                IconButton(onClick = { clipboard.setText(AnnotatedString(code)) }) {
                    Icon(Icons.Rounded.ContentCopy, "Copy", tint = palette.textSecondary)
                }
            }

            if (previewMode && canPreview) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            loadDataWithBaseURL(null, code, "text/html", "UTF-8", null)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, palette.hairline, RoundedCornerShape(14.dp)),
                )
            } else {
                Text(
                    text = code,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.5.sp,
                        lineHeight = 19.sp,
                    ),
                    color = Color(0xFFDCE2ED),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.surfaceCode)
                        .border(1.dp, palette.hairline, RoundedCornerShape(14.dp))
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp),
                )
            }
        }
    }
}
