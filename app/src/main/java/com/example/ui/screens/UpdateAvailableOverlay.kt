package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.ui.theme.AurisColors
import com.example.update.InAppUpdateState
import com.example.update.UpdateDownloadPhase
import org.json.JSONArray
import java.util.Locale

@Composable
fun UpdateAvailableOverlay(
    state: InAppUpdateState,
    onUpdateNow: () -> Unit,
    onDismiss: () -> Unit,
) {
    val info = state.availableUpdate ?: return

    val isDownloading = state.phase == UpdateDownloadPhase.DOWNLOADING
    val isVerifying = state.phase == UpdateDownloadPhase.VERIFYING
    val isBusy = isDownloading || isVerifying

    val animatedProgress by animateFloatAsState(
        targetValue = state.progressFraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 180),
        label = "apk_download_progress",
    )

    val bulletLines = remember(info.releaseNotes) {
        parseBulletedReleaseNotes(info.releaseNotes)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = !isBusy,
        ),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .widthIn(max = 380.dp)
                .testTag("update_floating_dialog"),
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFF0E162B),
            contentColor = AurisColors.TextPrimary,
            border = BorderStroke(1.dp, Color(0xFF7DD3FC).copy(alpha = 0.28f)),
            shadowElevation = 24.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0E162B))
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF15203D),
                        border = BorderStroke(1.dp, Color(0xFF7DD3FC).copy(alpha = 0.24f)),
                        modifier = Modifier.size(46.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = when (state.phase) {
                                    UpdateDownloadPhase.ERROR -> Icons.Rounded.WarningAmber
                                    UpdateDownloadPhase.VERIFYING -> Icons.Rounded.Security
                                    UpdateDownloadPhase.READY_TO_INSTALL -> Icons.Rounded.CheckCircle
                                    else -> Icons.Rounded.SystemUpdate
                                },
                                contentDescription = null,
                                tint = if (state.phase == UpdateDownloadPhase.ERROR) {
                                    AurisColors.WarningAmber
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Alya Beat Update Ready",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = AurisColors.TextPrimary,
                        )
                        Spacer(Modifier.height(5.dp))
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF15203D),
                            border = BorderStroke(1.dp, Color(0xFF7DD3FC).copy(alpha = 0.24f)),
                        ) {
                            Text(
                                text = "v${BuildConfig.VERSION_NAME}  →  v${info.latestVersion}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = AurisColors.AlyaFrostBlue,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp),
                            )
                        }
                    }
                }

                if (bulletLines.isNotEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFF0A1224),
                        border = BorderStroke(1.dp, Color(0xFF7DD3FC).copy(alpha = 0.18f)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 170.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "What's New",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = AurisColors.TextPrimary,
                            )
                            bulletLines.forEach { line ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "•",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AurisColors.AlyaFrostBlue,
                                    )
                                    Text(
                                        text = line,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AurisColors.TextSecondary,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }

                if (isBusy || state.downloadedBytes > 0L) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF0A1224),
                        border = BorderStroke(1.dp, Color(0xFF7DD3FC).copy(alpha = 0.20f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = state.statusMessage ?: if (isVerifying) "Verifying certificate…" else "Downloading update…",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AurisColors.TextPrimary,
                                )
                                Text(
                                    text = formatProgressMb(state.downloadedBytes, state.totalBytes),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AurisColors.AlyaFrostBlue,
                                )
                            }

                            if (isVerifying || (isDownloading && state.totalBytes <= 0L)) {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = Color(0xFF15203D),
                                )
                            } else {
                                LinearProgressIndicator(
                                    progress = { animatedProgress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = Color(0xFF15203D),
                                    strokeCap = StrokeCap.Round,
                                )
                            }
                        }
                    }
                }

                val warningText = state.errorMessage ?: if (state.phase == UpdateDownloadPhase.PERMISSION_REQUIRED) {
                    state.statusMessage
                } else null

                if (!warningText.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = AurisColors.WarningContainer,
                        border = BorderStroke(1.dp, AurisColors.WarningAmber.copy(alpha = 0.45f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = AurisColors.WarningAmber,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = warningText,
                                style = MaterialTheme.typography.bodySmall,
                                color = AurisColors.WarningAmber,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, Color(0xFF7DD3FC).copy(alpha = 0.24f)),
                        modifier = Modifier
                            .weight(0.85f)
                            .height(46.dp)
                            .testTag("update_dialog_later_button"),
                    ) {
                        Text(
                            text = if (isBusy) "Hide" else "Later",
                            color = AurisColors.TextSecondary,
                            fontWeight = FontWeight.Medium,
                        )
                    }

                    Button(
                        onClick = onUpdateNow,
                        enabled = !isBusy,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            disabledContainerColor = Color(0xFF15203D),
                            disabledContentColor = AurisColors.TextSecondary,
                        ),
                        modifier = Modifier
                            .weight(1.25f)
                            .height(46.dp)
                            .testTag("update_dialog_download_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = when (state.phase) {
                                UpdateDownloadPhase.DOWNLOADING -> "Downloading…"
                                UpdateDownloadPhase.VERIFYING -> "Verifying…"
                                UpdateDownloadPhase.READY_TO_INSTALL,
                                UpdateDownloadPhase.PERMISSION_REQUIRED -> "Install Now"
                                UpdateDownloadPhase.ERROR -> "Retry Update"
                                else -> "Update Now"
                            },
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

private fun parseBulletedReleaseNotes(raw: String): List<String> {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return emptyList()
    if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
        val parsed = runCatching { JSONArray(trimmed) }.getOrNull()
        if (parsed != null) {
            return (0 until parsed.length())
                .mapNotNull { idx ->
                    parsed.optString(idx, "").trim()
                        .removePrefix("•").removePrefix("-").removePrefix("*").trim()
                        .takeIf { it.isNotBlank() }
                }
        }
    }
    val byNewline = trimmed.lines()
        .map { it.trim().removePrefix("•").removePrefix("-").removePrefix("*").trim() }
        .filter { it.isNotBlank() }
    if (byNewline.size > 1) return byNewline
    return trimmed.split(". ")
        .map { it.trim().trimEnd('.') }
        .filter { it.isNotBlank() }
        .take(5)
}

private fun formatProgressMb(downloaded: Long, total: Long): String {
    val downMb = downloaded.toDouble() / (1024.0 * 1024.0)
    return if (total > 0L) {
        val totalMb = total.toDouble() / (1024.0 * 1024.0)
        String.format(Locale.US, "%.1f MB / %.1f MB", downMb, totalMb)
    } else {
        String.format(Locale.US, "%.1f MB", downMb)
    }
}
