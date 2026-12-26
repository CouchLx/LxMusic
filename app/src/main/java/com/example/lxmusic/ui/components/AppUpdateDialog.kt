package com.example.lxmusic.ui.components
import com.example.lxmusic.ui.design.LxTextButton
import com.example.lxmusic.ui.design.LxButton

import com.example.lxmusic.ui.icons.LxIcons

import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.lxmusic.BuildConfig
import com.example.lxmusic.UpdateChecker
import com.example.lxmusic.UpdateInfo
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Locale
import com.example.lxmusic.ui.theme.LxRadius
import com.example.lxmusic.ui.theme.LxSpacing
import com.example.lxmusic.ui.design.LxTheme

/**
 * 格式化字节大小（如 24.5 MB）
 */
private fun formatFileSize(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        kb >= 1.0 -> String.format(Locale.US, "%.1f KB", kb)
        else -> "$bytes B"
    }
}

/**
 * 发现新版本更新弹窗
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppUpdateDialog(
    updateInfo: UpdateInfo,
    onDismiss: () -> Unit,
    onIgnoreVersion: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = LxTheme.colors

    var isDownloading by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }
    var downloadedBytes by remember { mutableLongStateOf(0L) }
    var totalBytes by remember { mutableLongStateOf(updateInfo.assetSize) }
    var downloadError by remember { mutableStateOf<String?>(null) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }

    BasicAlertDialog(
        onDismissRequest = {
            if (!isDownloading) {
                onDismiss()
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = !isDownloading,
            dismissOnClickOutside = !isDownloading
        )
    ) {
        Surface(
            shape = LxRadius.xxl,
            color = colors.surface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(LxSpacing.xxl)
            ) {
                // 顶部标题栏
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(LxRadius.md)
                            .background(colors.accentSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = LxIcons.SystemUpdate,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "发现新版本",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Text(
                                text = "v${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                            Icon(
                                imageVector = LxIcons.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(12.dp)
                                    .padding(horizontal = 2.dp),
                                tint = colors.iconMuted
                            )
                            Text(
                                text = "v${updateInfo.versionName}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.accent
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(LxSpacing.l))

                // 版本更新标题（若有）
                if (updateInfo.title.isNotBlank() && updateInfo.title != "v${updateInfo.versionName}") {
                    Text(
                        text = updateInfo.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }

                // 更新说明 / Release 日志卡片
                Text(
                    text = "更新内容：",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(LxSpacing.xs))

                Surface(
                    shape = LxRadius.md,
                    color = colors.surfaceMuted,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 60.dp, max = 220.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp)
                    ) {
                        val changelog = updateInfo.desc.ifBlank { "包含多项体验优化与已知问题修复。" }
                        Text(
                            text = changelog,
                            style = MaterialTheme.typography.bodyMedium,
                            lineHeight = 20.sp,
                            color = colors.textPrimary
                        )
                    }
                }

                // 下载中进度条
                if (isDownloading) {
                    Spacer(modifier = Modifier.height(LxSpacing.l))
                    LinearProgressIndicator(
                        progress = { if (downloadProgress > 0f) downloadProgress else 0.05f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (downloadProgress > 0f) "正在下载 ${(downloadProgress * 100).toInt()}%" else "连接中...",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.accent
                        )
                        if (totalBytes > 0) {
                            Text(
                                text = "${formatFileSize(downloadedBytes)} / ${formatFileSize(totalBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }

                // 错误提示
                downloadError?.let { err ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(modifier = Modifier.height(LxSpacing.xl))

                // 底部固定操作按钮栏：左边【不再提示】，右边【稍后】+【立即更新】
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // 左侧：不再提示
                    LxTextButton(
                        onClick = {
                            onIgnoreVersion()
                            onDismiss()
                        },
                        enabled = !isDownloading,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            horizontal = 8.dp,
                            vertical = 8.dp
                        )
                    ) {
                        Text(
                            text = "不再提示",
                            color = colors.textSecondary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    // 右侧动作按钮组
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        LxTextButton(
                            onClick = {
                                if (isDownloading) {
                                    // 真取消：取消协程并中断底层网络请求
                                    downloadJob?.cancel()
                                    downloadJob = null
                                    isDownloading = false
                                }
                                onDismiss()
                            },
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                horizontal = 8.dp,
                                vertical = 8.dp
                            )
                        ) {
                            Text(
                                if (isDownloading) "取消" else "稍后",
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        LxButton(
                            onClick = {
                                // apkUrls 已按优先级排好：自有服务器 → 实测最快国内镜像 → GitHub 直链兜底
                                val urls = updateInfo.apkUrls.ifEmpty {
                                    listOfNotNull(updateInfo.apkUrl.takeIf { it.isNotBlank() })
                                }.filter { it.isNotBlank() }.distinct()
                                val preferredUrl = urls.firstOrNull() ?: updateInfo.apkUrl
                                val isDirectApk = preferredUrl.endsWith(".apk", ignoreCase = true) ||
                                        preferredUrl.contains(".apk?")
                                if (isDirectApk) {
                                    downloadJob = scope.launch {
                                        isDownloading = true
                                        downloadError = null
                                        val apkUri = UpdateChecker.downloadApk(
                                            context = context,
                                            urls = urls,
                                            expectedSize = updateInfo.assetSize,
                                            expectedSha256 = updateInfo.sha256,
                                            apkVersionName = updateInfo.versionName,
                                            onProgress = { downloaded, total ->
                                                downloadedBytes = downloaded
                                                if (total > 0) {
                                                    totalBytes = total
                                                    downloadProgress = (downloaded.toFloat() / total).coerceIn(0f, 1f)
                                                }
                                            }
                                        )
                                        isDownloading = false
                                        downloadJob = null
                                        if (apkUri != null) {
                                            // 安装前先把本地收藏静默备份到 下载/LxMusic，避免升级/重装丢数据
                                            val backupOutcome = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                                com.example.lxmusic.backup.AutoBackupRunner.run(
                                                    context,
                                                    com.example.lxmusic.backup.BackupReason.BEFORE_UPDATE,
                                                    notify = false
                                                )
                                            }
                                            val backupTip =
                                                if (backupOutcome is com.example.lxmusic.backup.BackupOutcome.Success) {
                                                    "，本地收藏已备份到 下载/LxMusic"
                                                } else {
                                                    ""
                                                }
                                            Toast.makeText(
                                                context,
                                                "下载完成，安装包已保存到手机 Download 文件夹$backupTip",
                                                Toast.LENGTH_LONG
                                            ).show()
                                            onDismiss()
                                            UpdateChecker.installApk(context, apkUri)
                                        } else {
                                            downloadError = "下载失败，请检查网络或在浏览器中下载"
                                        }
                                    }
                                } else {
                                    // 浏览器跳转下载
                                    try {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(updateInfo.releaseUrl))
                                        context.startActivity(intent)
                                        onDismiss()
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "无法打开浏览器", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            enabled = !isDownloading,
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                horizontal = 14.dp,
                                vertical = 10.dp
                            )
                        ) {
                            Icon(
                                imageVector = LxIcons.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "立即更新",
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}
