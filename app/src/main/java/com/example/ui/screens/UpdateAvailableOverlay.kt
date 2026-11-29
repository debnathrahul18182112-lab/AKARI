package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.sources.RemoteConfigPayload
import com.example.ui.design.GlassCircleButton
import com.example.ui.design.GlassPillButton
import com.example.ui.design.aurisGlass
import com.example.ui.theme.AurisColors
import com.example.ui.theme.AurisType

@Composable
fun UpdateAvailableOverlay(
    payload: RemoteConfigPayload,
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    val context = LocalContext.current
    val downloadUrl = payload.downloadUrl.ifBlank {
        "https://github.com/${BuildConfig.GITHUB_REPO}/releases/latest"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AurisColors.Void.copy(alpha = 0.84f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .aurisGlass(RoundedCornerShape(28.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(AurisColors.Accent.copy(alpha = 0.20f))
                            .border(1.dp, AurisColors.Accent.copy(alpha = 0.60f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            tint = AurisColors.Accent,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column {
                        Text(
                            text = "NEW UPDATE AVAILABLE",
                            style = AurisType.MicroCaps.copy(color = AurisColors.Accent),
                        )
                        Text(
                            text = "AKARI v${payload.latestVersion}",
                            style = AurisType.SectionEditorial.copy(fontSize = 24.sp),
                        )
                    }
                }
                GlassCircleButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Close update dialog",
                    onClick = onDismiss,
                    size = 38.dp,
                    testTag = "update_dialog_close",
                )
            }

            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(AurisColors.SurfaceElevated.copy(alpha = 0.72f))
                    .border(0.75.dp, AurisColors.HairlineStrong, CircleShape)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "INSTALLED v${BuildConfig.VERSION_NAME}  →  LATEST v${payload.latestVersion}",
                    style = AurisType.MonoData.copy(color = AurisColors.Ink, fontSize = 10.sp),
                )
            }

            if (payload.releaseNotes.isNotBlank()) {
                Text(
                    text = payload.releaseNotes,
                    style = AurisType.EditorialBody,
                )
            }

            Text(
                text = "Tap below to open GitHub and download the new APK. It updates directly over your current AKARI app — no need to uninstall.",
                style = AurisType.TrackSubtitle,
            )

            Spacer(Modifier.height(2.dp))

            GlassPillButton(
                text = "Download Update on GitHub",
                leadingIcon = Icons.Rounded.OpenInNew,
                filled = true,
                onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(downloadUrl)))
                    }
                    onDismiss()
                },
                testTag = "update_dialog_download_button",
                modifier = Modifier.fillMaxWidth(),
            )

            GlassPillButton(
                text = "Remind Me Later",
                onClick = onDismiss,
                testTag = "update_dialog_later_button",
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
