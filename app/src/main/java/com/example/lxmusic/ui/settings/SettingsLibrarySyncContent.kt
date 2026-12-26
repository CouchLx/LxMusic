package com.example.lxmusic.ui.settings

import android.content.SharedPreferences
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.lxmusic.ui.icons.LxIcons
import com.example.lxmusic.ui.pages.SettingsSwitchItem
import com.example.lxmusic.ui.theme.LxSpacing

/**
 * 设置 →「音乐库与同步」：
 * 统一管理三个平台的官方收藏开关，以及官方收藏是否同步到本地收藏。
 */
@Composable
internal fun SettingsLibrarySyncContent(
    settingsPrefs: SharedPreferences,
    favoriteToKugou: Boolean,
    onFavoriteToKugouChange: (Boolean) -> Unit,
    favoriteToNetease: Boolean,
    onFavoriteToNeteaseChange: (Boolean) -> Unit,
    favoriteToQq: Boolean,
    onFavoriteToQqChange: (Boolean) -> Unit,
    favoriteSyncLocal: Boolean,
    onFavoriteSyncLocalChange: (Boolean) -> Unit,
) {
    Column {
        Text(
            text = "音乐库与同步",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(LxSpacing.xs))
        Text(
            text = "平台在线歌曲点「喜欢」时写入对应平台的官方「我喜欢」；本地文件、未登录或关闭开关时只保存在本机「本地收藏」。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = LxSpacing.m)
        )

        SettingsSwitchItem(
            icon = LxIcons.Favorite,
            title = "酷狗音乐：收藏到官方「我喜欢」",
            description = "开启后酷狗歌曲的喜欢写入酷狗账号，点击立即显示并后台同步；关闭则只保存在本机",
            checked = favoriteToKugou,
            onCheckedChange = { enabled ->
                settingsPrefs.edit().putBoolean("favorite_to_kugou", enabled).apply()
                onFavoriteToKugouChange(enabled)
            }
        )

        Spacer(Modifier.height(LxSpacing.m))

        SettingsSwitchItem(
            icon = LxIcons.Favorite,
            title = "网易云音乐：收藏到官方「我喜欢」",
            description = "开启后网易云歌曲的喜欢写入网易云账号，点击立即显示并后台同步；关闭则只保存在本机",
            checked = favoriteToNetease,
            onCheckedChange = { enabled ->
                settingsPrefs.edit().putBoolean("favorite_to_netease", enabled).apply()
                onFavoriteToNeteaseChange(enabled)
            }
        )

        Spacer(Modifier.height(LxSpacing.m))

        SettingsSwitchItem(
            icon = LxIcons.Favorite,
            title = "QQ 音乐：收藏到官方「我喜欢」",
            description = "开启后 QQ 音乐歌曲的喜欢写入 QQ 音乐账号，点击立即显示并后台同步；关闭则只保存在本机",
            checked = favoriteToQq,
            onCheckedChange = { enabled ->
                settingsPrefs.edit().putBoolean("favorite_to_qq", enabled).apply()
                onFavoriteToQqChange(enabled)
            }
        )

        Spacer(Modifier.height(LxSpacing.m))

        val anyOfficial = favoriteToKugou || favoriteToNetease || favoriteToQq
        SettingsSwitchItem(
            icon = LxIcons.FavoriteBorder,
            title = "官方收藏同时加入本地收藏",
            description = "开启后，官方「喜欢」成功的歌曲会额外复制一份到本机「本地收藏」；默认关闭",
            checked = favoriteSyncLocal,
            onCheckedChange = { enabled ->
                settingsPrefs.edit().putBoolean("favorite_sync_local", enabled).apply()
                onFavoriteSyncLocalChange(enabled)
            },
            enabled = anyOfficial
        )

        Spacer(Modifier.height(LxSpacing.l))
        Text(
            text = "说明：本地「本地收藏」和「本地歌单」只存在这台设备上；平台官方「我喜欢」和官方歌单存在平台服务器，跨设备同步。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
