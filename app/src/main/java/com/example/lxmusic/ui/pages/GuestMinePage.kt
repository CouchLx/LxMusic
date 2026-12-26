package com.example.lxmusic.ui.pages
import com.example.lxmusic.ui.design.LxPressSurface

import com.example.lxmusic.ui.icons.LxIcons

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import com.example.lxmusic.ui.theme.LxRadius
import com.example.lxmusic.ui.theme.LxSpacing

/**
 * 未激活「我的」：只有收藏、本地音乐两个入口。
 * 设置（激活码 / 在线服务 / 插件导入）由顶栏右上角齿轮进入，不在页面内重复放入口。
 */
@Composable
fun GuestMinePage(
    onFavoritesClick: () -> Unit,
    onLocalClick: () -> Unit,
    modifier: Modifier = Modifier,
    // 现代主题顶栏悬浮时的顶部内容内边距（与首页一致：首屏在胶囊下方）
    topContentPadding: Dp = 0.dp
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .padding(top = 28.dp + topContentPadding)
    ) {
        Text(
            text = "Lx Music",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "本地与音源插件模式 · 无需激活即可使用",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(LxSpacing.xxl))
        Row(horizontalArrangement = Arrangement.spacedBy(LxSpacing.m)) {
            GuestEntryCard(
                icon = LxIcons.Favorite,
                title = "收藏",
                subtitle = "我收藏的歌曲",
                onClick = onFavoritesClick,
                modifier = Modifier.weight(1f)
            )
            GuestEntryCard(
                icon = LxIcons.LibraryMusic,
                title = "本地音乐",
                subtitle = "扫描本机歌曲",
                onClick = onLocalClick,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(LxSpacing.xxl))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = LxRadius.lg,
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f)
        ) {
            Column(modifier = Modifier.padding(LxSpacing.l)) {
                Text(
                    text = "关于在线歌曲",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(LxSpacing.s))
                Text(
                    text = "公开平台搜索到的歌曲需要导入支持对应平台的音源插件才能播放，可在右上角设置 →「音乐源插件」中导入；激活后可使用首页推荐、乐库等完整功能。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun GuestEntryCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    LxPressSurface(
        onClick = onClick,
        modifier = modifier.height(132.dp),
        shape = LxRadius.xl,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(LxSpacing.l),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.Start
        ) {
            Surface(
                shape = LxRadius.md,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
            ) {
                Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(LxSpacing.m))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(LxSpacing.xxs))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
