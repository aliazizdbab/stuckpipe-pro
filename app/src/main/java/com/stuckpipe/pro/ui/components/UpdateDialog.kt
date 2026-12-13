package com.stuckpipe.pro.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.stuckpipe.pro.core.i18n.AppLanguage
import com.stuckpipe.pro.core.i18n.AppStrings
import com.stuckpipe.pro.core.updater.AppUpdateInfo

@Composable
fun GitHubUpdateDialog(
    language: AppLanguage,
    info: AppUpdateInfo,
    isDownloading: Boolean,
    downloadProgress: Float,
    onDownloadAndInstall: () -> Unit,
    onOpenGitHub: () -> Unit,
    onDismiss: () -> Unit
) {
    val sizeMb = if (info.apkSizeBytes > 0L) {
        String.format(java.util.Locale.US, " (%.1f MB)", info.apkSizeBytes / (1024.0 * 1024.0))
    } else ""

    AlertDialog(
        onDismissRequest = { if (!isDownloading) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Default.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = AppStrings.t(
                    language,
                    "تحديث جديد متاح على GitHub!",
                    "New Update Available on GitHub!"
                ),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = AppStrings.t(
                        language,
                        "الإصدار الحالي: v${info.currentVersion}  ←  الإصدار الجديد: v${info.latestVersion}$sizeMb",
                        "Current: v${info.currentVersion}  →  Latest: v${info.latestVersion}$sizeMb"
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = AppStrings.t(language, "ملاحظات الإصدار:", "Release Notes:"),
                    style = MaterialTheme.typography.labelLarge
                )
                Text(
                    text = info.releaseNotes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (isDownloading) {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = AppStrings.t(language, "جاري تحميل التحديث...", "Downloading APK..."),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${(downloadProgress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    LinearProgressIndicator(
                        progress = { downloadProgress },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            if (info.apkDownloadUrl != null) {
                Button(
                    onClick = onDownloadAndInstall,
                    enabled = !isDownloading
                ) {
                    Text(
                        AppStrings.t(
                            language,
                            if (isDownloading) "جاري التحميل..." else "تحميل وتثبيت APK",
                            if (isDownloading) "Downloading..." else "Download & Install"
                        )
                    )
                }
            } else {
                Button(onClick = onOpenGitHub) {
                    Text(AppStrings.t(language, "فتح صفحة GitHub", "Open GitHub Release"))
                }
            }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (info.apkDownloadUrl != null && !isDownloading) {
                    OutlinedButton(onClick = onOpenGitHub) {
                        Text("GitHub")
                    }
                    Spacer(Modifier.width(6.dp))
                }
                TextButton(onClick = onDismiss, enabled = !isDownloading) {
                    Text(AppStrings.t(language, "لاحقاً", "Later"))
                }
            }
        }
    )
}
