package com.ranjit.geminicustom.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.ranjit.geminicustom.ui.theme.LocalGcPalette
import kotlin.math.roundToInt

private data class SelectionMenuState(
    val rect: Rect,
    val onCopy: (() -> Unit)?,
    val onSelectAll: (() -> Unit)?,
)

/**
 * Wraps assistant reply text with a sleek `#1C1C1C` floating selection toolbar
 * that adds a one-tap **Listen** button beside **Copy** and **Select all**.
 * Tapping Listen captures the exact highlighted text without modifying the user's real clipboard.
 */
@Composable
fun ListenSelectionContainer(
    onListenSelectedText: (String) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val palette = LocalGcPalette.current
    val realClipboard = LocalClipboardManager.current
    var menuState by remember { mutableStateOf<SelectionMenuState?>(null) }
    var captureMode by remember { mutableStateOf(false) }

    val interceptingClipboard = remember(realClipboard, onListenSelectedText) {
        object : ClipboardManager {
            override fun setText(annotatedString: AnnotatedString) {
                if (captureMode) {
                    captureMode = false
                    val selected = annotatedString.text.trim()
                    if (selected.isNotEmpty()) {
                        onListenSelectedText(selected)
                    }
                } else {
                    realClipboard.setText(annotatedString)
                }
            }

            override fun getText(): AnnotatedString? = realClipboard.getText()
            override fun hasText(): Boolean = realClipboard.hasText()
        }
    }

    val customToolbar = remember {
        object : TextToolbar {
            override var status: TextToolbarStatus = TextToolbarStatus.Hidden
                private set

            override fun showMenu(
                rect: Rect,
                onCopyRequested: (() -> Unit)?,
                onPasteRequested: (() -> Unit)?,
                onCutRequested: (() -> Unit)?,
                onSelectAllRequested: (() -> Unit)?,
            ) {
                status = TextToolbarStatus.Shown
                menuState = SelectionMenuState(
                    rect = rect,
                    onCopy = onCopyRequested,
                    onSelectAll = onSelectAllRequested,
                )
            }

            override fun hide() {
                status = TextToolbarStatus.Hidden
                menuState = null
            }
        }
    }

    Box(modifier = modifier) {
        CompositionLocalProvider(
            LocalClipboardManager provides interceptingClipboard,
            LocalTextToolbar provides customToolbar,
        ) {
            SelectionContainer {
                content()
            }
        }

        val st = menuState
        if (st != null && st.onCopy != null) {
            Popup(
                alignment = Alignment.TopStart,
                offset = IntOffset(
                    x = st.rect.left.roundToInt().coerceAtLeast(16),
                    y = (st.rect.top.roundToInt() - 128).coerceAtLeast(16),
                ),
                onDismissRequest = { customToolbar.hide() },
                properties = PopupProperties(focusable = false),
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(22.dp))
                        .background(palette.surfaceCard)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(palette.brandBlue.copy(alpha = 0.20f))
                            .clickable {
                                captureMode = true
                                st.onCopy.invoke()
                                customToolbar.hide()
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "Listen to selection",
                            tint = palette.brandBlue,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            "Listen",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = palette.textPrimary,
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                captureMode = false
                                st.onCopy.invoke()
                                customToolbar.hide()
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.ContentCopy,
                            contentDescription = "Copy",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "Copy",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
                            color = palette.textPrimary,
                        )
                    }

                    if (st.onSelectAll != null) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { st.onSelectAll.invoke() }
                                .padding(horizontal = 9.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Rounded.SelectAll,
                                contentDescription = "Select all",
                                tint = Color(0xFF9B9B9B),
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
