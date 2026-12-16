package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SpotifyLinkedEntry
import com.example.ui.SpotifyBridgeState
import com.example.ui.design.GlassCircleButton
import com.example.ui.design.GlassPillButton
import com.example.ui.design.aurisGlass
import com.example.ui.theme.AurisColors
import com.example.ui.theme.AurisType

@Composable
fun SpotifyBridgeOverlay(
    state: SpotifyBridgeState,
    linkedEntries: List<SpotifyLinkedEntry>,
    onDismiss: () -> Unit,
    onImportLink: (String) -> Unit,
    onOpenLinkedPlaylist: (SpotifyLinkedEntry) -> Unit,
    onRemoveLinked: (String) -> Unit,
) {
    BackHandler(onBack = onDismiss)
    val clipboard = LocalClipboardManager.current
    var urlInput by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AurisColors.Void.copy(alpha = 0.88f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { if (!state.isImporting) onDismiss() },
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 14.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(AurisColors.SurfaceElevated.copy(alpha = 1f), RoundedCornerShape(28.dp))
                .border(1.dp, AurisColors.HairlineStrong, RoundedCornerShape(28.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "MULTI-PLATFORM BRIDGE · FREE", style = AurisType.MicroCaps.copy(color = AurisColors.Accent))
                    Text(
                        text = "Connect Music",
                        style = AurisType.SectionEditorial.copy(fontSize = 26.sp),
                    )
                }
                GlassCircleButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Close",
                    onClick = onDismiss,
                    size = 40.dp,
                    testTag = "spotify_bridge_close",
                )
            }

            Text(
                text = "Paste or share links from Spotify, YouTube Music, JioSaavn, Amazon Music, or Gaana — directly from Brave or any app. AKARI matches every original track free with zero ads.",
                style = AurisType.EditorialBody,
            )

            // Link input + Paste button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0x16FFFFFF))
                    .border(0.75.dp, AurisColors.HairlineStrong, RoundedCornerShape(16.dp))
                    .padding(start = 14.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Link,
                    contentDescription = null,
                    tint = AurisColors.InkSecondary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (urlInput.isEmpty()) {
                        Text(
                            text = "Spotify, YT Music, JioSaavn, Amazon, Gaana link…",
                            style = AurisType.TrackSubtitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        singleLine = true,
                        enabled = !state.isImporting,
                        textStyle = AurisType.TrackTitle,
                        cursorBrush = SolidColor(AurisColors.Ink),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("spotify_link_input"),
                    )
                }
                IconButton(
                    onClick = {
                        val pasted = clipboard.getText()?.text?.trim().orEmpty()
                        if (pasted.isNotBlank()) urlInput = pasted
                    },
                    enabled = !state.isImporting,
                    modifier = Modifier.testTag("spotify_paste_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentPaste,
                        contentDescription = "Paste link",
                        tint = AurisColors.Ink,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            if (state.isImporting) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 1.8.dp,
                            color = AurisColors.Accent,
                        )
                        Text(
                            text = state.statusText.ifBlank { "Syncing music link…" },
                            style = AurisType.MonoData.copy(color = AurisColors.Ink),
                        )
                    }
                    if (state.totalCount > 0) {
                        val progress = (state.matchedCount.toFloat() / state.totalCount.toFloat()).coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(CircleShape),
                            color = AurisColors.Accent,
                            trackColor = AurisColors.Hairline,
                        )
                    }
                }
            } else {
                GlassPillButton(
                    text = "Import & Play Free",
                    leadingIcon = Icons.Rounded.Sync,
                    filled = true,
                    onClick = { onImportLink(urlInput) },
                    testTag = "spotify_import_button",
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (!state.error.isNullOrBlank()) {
                Text(
                    text = state.error,
                    style = AurisType.TrackSubtitle.copy(color = AurisColors.NeedleRed),
                )
            }

            // Linked Spotify playlists for 1-tap re-sync
            if (linkedEntries.isNotEmpty()) {
                HorizontalDivider(color = AurisColors.Hairline)
                Text(text = "CONNECTED PLAYLISTS", style = AurisType.MicroCaps)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height((linkedEntries.size * 58).coerceAtMost(180).dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(linkedEntries, key = { it.playlistId }) { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0x10FFFFFF))
                                .clickable { onOpenLinkedPlaylist(entry) }
                                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.title,
                                    style = AurisType.TrackTitle,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = entry.url.removePrefix("https://"),
                                    style = AurisType.MonoData.copy(fontSize = 10.sp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = { onImportLink(entry.url) },
                                enabled = !state.isImporting,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Sync,
                                    contentDescription = "Re-sync playlist",
                                    tint = AurisColors.Ink,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            IconButton(
                                onClick = { onRemoveLinked(entry.playlistId) },
                                enabled = !state.isImporting,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Unlink playlist",
                                    tint = AurisColors.InkTertiary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
