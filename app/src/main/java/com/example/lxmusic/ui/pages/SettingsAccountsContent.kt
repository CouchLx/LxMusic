package com.example.lxmusic.ui.pages

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.lxmusic.KuGouApi
import com.example.lxmusic.MusicDatabase
import com.example.lxmusic.NeteaseApi
import com.example.lxmusic.NeteaseAuth
import com.example.lxmusic.data.qq.QqAuth
import com.example.lxmusic.ui.components.ACCOUNT_PLATFORM_KUGOU
import com.example.lxmusic.ui.components.ACCOUNT_PLATFORM_NETEASE
import com.example.lxmusic.ui.components.ACCOUNT_PLATFORM_QQ
import com.example.lxmusic.ui.components.AccountPlatform
import com.example.lxmusic.ui.components.AccountPlatforms
import com.example.lxmusic.ui.components.isDarkTheme
import com.example.lxmusic.ui.components.platformAccent
import com.example.lxmusic.ui.design.LxAlertDialog
import com.example.lxmusic.ui.design.LxTheme
import com.example.lxmusic.ui.icons.LxIcons
import com.example.lxmusic.ui.theme.LxSpacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private data class PlatformAccountStatus(
    val loggedIn: Boolean = false,
    val nickname: String = "",
    val accountId: String = "",
    val avatarUrl: String = "",
)

@Composable
private fun rememberPlatformAccountStatus(
    platformId: String,
    loginVersion: Int,
    neteaseVersion: Int,
    qqVersion: Int = 0,
): PlatformAccountStatus {
    val context = LocalContext.current
    return when (platformId) {
        ACCOUNT_PLATFORM_KUGOU -> remember(loginVersion) {
            val prefs = context.getSharedPreferences("auth", android.content.Context.MODE_PRIVATE)
            val loggedIn = prefs.getString("token", null) != null
            PlatformAccountStatus(
                loggedIn = loggedIn,
                nickname = prefs.getString("nickname", "").orEmpty(),
                accountId = prefs.getLong("userid", 0L).takeIf { it != 0L }?.toString().orEmpty(),
                avatarUrl = prefs.getString("pic", null)?.replace("http://", "https://").orEmpty(),
            )
        }
        ACCOUNT_PLATFORM_NETEASE -> remember(neteaseVersion) {
            val a = NeteaseAuth.load(context)
            PlatformAccountStatus(
                loggedIn = a.loggedIn,
                nickname = a.nickname,
                accountId = a.uid.takeIf { it != 0L }?.toString().orEmpty(),
                avatarUrl = a.avatarUrl.replace("http://", "https://"),
            )
        }
        ACCOUNT_PLATFORM_QQ -> remember(qqVersion) {
            val cred = QqAuth.load(context)
            val p = QqAuth.profile
            PlatformAccountStatus(
                loggedIn = cred?.valid == true,
                nickname = p.nickname,
                accountId = cred?.uin.orEmpty(),
                avatarUrl = p.avatarUrl,
            )
        }
        else -> PlatformAccountStatus()
    }
}

/**
 * 平台账号管理：列出酷狗 / 网易云 / QQ 音乐，点击进入各自的登录与账号页。
 * 登录后的平台会出现在「我的」页切换胶囊里；未登录的平台不显示。
 */
@Composable
internal fun SettingsAccountsContent(
    loginVersion: Int,
    neteaseVersion: Int,
    qqVersion: Int = 0,
    onOpenPlatformDetail: (String) -> Unit,
) {
    val platforms = AccountPlatforms.all
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "平台账号管理",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "登录或退出各平台；已登录平台会显示在「我的」页切换胶囊。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(LxSpacing.l))

        SettingsGroupCard {
            platforms.forEachIndexed { index, platform ->
                val status = rememberPlatformAccountStatus(
                    platformId = platform.id,
                    loginVersion = loginVersion,
                    neteaseVersion = neteaseVersion,
                    qqVersion = qqVersion,
                )
                PlatformAccountRow(
                    platform = platform,
                    status = status,
                    onClick = { onOpenPlatformDetail(platform.id) },
                    showDivider = index != platforms.lastIndex,
                )
            }
        }

        Spacer(Modifier.height(LxSpacing.l))
        Text(
            text = "退出只影响当前平台，不影响其它账号。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PlatformAccountRow(
    platform: AccountPlatform,
    status: PlatformAccountStatus,
    onClick: () -> Unit,
    showDivider: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(platform.brandIconRes),
                    contentDescription = null,
                    modifier = Modifier.size(38.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = platform.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = when {
                        !platform.loginEnabled -> "即将支持 · 敬请期待"
                        status.loggedIn -> status.nickname.ifBlank { "已登录" }
                        else -> "未登录 · 点击登录"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (status.loggedIn) colors.primary else colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                shape = com.example.lxmusic.ui.theme.LxRadius.sm,
                color = if (status.loggedIn) colors.primary.copy(alpha = 0.12f)
                else colors.onSurface.copy(alpha = 0.06f)
            ) {
                Text(
                    text = when {
                        !platform.loginEnabled -> "即将支持"
                        status.loggedIn -> "已登录"
                        else -> "未登录"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (status.loggedIn) colors.primary else colors.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
            Spacer(Modifier.width(6.dp))
            androidx.compose.material3.Icon(
                imageVector = LxIcons.KeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = colors.onSurfaceVariant.copy(alpha = 0.6f),
            )
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 70.dp, end = 16.dp),
                thickness = 0.6.dp,
                color = colors.outlineVariant.copy(alpha = 0.35f),
            )
        }
    }
}

/**
 * 单个平台的账号页：展示登录态/账号信息，提供登录/切换账号/退出登录。
 * 页面跟随当前主题 + 材质（走 SettingsGroupCard / LxGlassCard）。
 */
@Composable
internal fun SettingsPlatformAccountContent(
    platformId: String,
    loginVersion: Int,
    neteaseVersion: Int,
    qqVersion: Int = 0,
    onOpenLogin: () -> Unit,
    onAuthChanged: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val platform = AccountPlatforms.byId(platformId)
    val status = rememberPlatformAccountStatus(platform.id, loginVersion, neteaseVersion, qqVersion)
    val dark = isDarkTheme()
    val accent = platformAccent(platform, dark)
    var showLogoutDialog by remember { mutableStateOf(false) }

    fun clearKugouAccount() {
        val authPrefs = context.getSharedPreferences("auth", android.content.Context.MODE_PRIVATE)
        authPrefs.edit().clear().apply()
        KuGouApi.token = ""
        KuGouApi.userid = ""
        // 清掉旧账号的会话 Cookie（t1/vip_type 等），防止与下一个账号凭据混搭；设备类 Cookie 保留
        KuGouApi.clearAuthCookies()
        // 不要清 ownerToken/ownerUserid（VIP 借号凭据）：激活按设备绑定，与登录哪个账号无关
        context.getSharedPreferences("home_cache", android.content.Context.MODE_PRIVATE)
            .edit()
            .remove("daily_songs_json")
            .remove("vip_songs_json")
            .remove("history_songs_json")
            .remove("style_songs_json")
            .apply()
        context.getSharedPreferences("mine_state", android.content.Context.MODE_PRIVATE)
            .edit()
            .remove("playlists_json")
            .remove("playlists_json_uid")
            .remove("last_load_auth")
            .apply()
        KuGouApi.clearKugouLikeCache()
        scope.launch(Dispatchers.IO) {
            runCatching {
                val db = MusicDatabase.getDatabase(context)
                // 只清酷狗账号镜像（喜欢/收藏歌单）；本地「我的收藏」与自建歌单保留
                db.collectionDao().clearKugouAccountData()
            }
        }
    }

    fun performLogout() {
        when (platform.id) {
            ACCOUNT_PLATFORM_KUGOU -> clearKugouAccount()
            ACCOUNT_PLATFORM_QQ -> {
                QqAuth.clear(context)
                context.getSharedPreferences("roaming_qq", android.content.Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean("active", false)
                    .apply()
            }
            ACCOUNT_PLATFORM_NETEASE -> {
                // 本地先清，界面即时更新；服务端尽力注销，失败不影响本地退出
                NeteaseAuth.clear(context)
                context.getSharedPreferences("mine_state", android.content.Context.MODE_PRIVATE)
                    .edit()
                    .remove("netease_playlists_json")
                    .remove("netease_playlists_json_uid")
                    .apply()
                scope.launch {
                    withTimeoutOrNull(4000) {
                        withContext(Dispatchers.IO) {
                            runCatching { NeteaseApi.service.logout(System.currentTimeMillis()) }
                        }
                    }
                }
            }
            else -> Unit
        }
        Toast.makeText(context, "已退出${platform.displayName}", Toast.LENGTH_SHORT).show()
        onAuthChanged(platform.id)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(8.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(platform.brandIconRes),
                    contentDescription = null,
                    modifier = Modifier.size(68.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = platform.displayName,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = when {
                    !platform.loginEnabled -> "即将支持"
                    status.loggedIn -> "已登录"
                    else -> "未登录"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (status.loggedIn) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(LxSpacing.l))

        if (status.loggedIn) {
            SettingsGroupCard {
                AccountInfoRow("昵称", status.nickname.ifBlank { "—" })
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 18.dp),
                    thickness = 0.6.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                )
                AccountInfoRow(
                    label = when (platform.id) {
                        ACCOUNT_PLATFORM_QQ -> "QQ / UIN"
                        else -> "UID"
                    },
                    value = status.accountId.ifBlank { "—" },
                )
            }
            Spacer(Modifier.height(LxSpacing.l))
        }

        Text(
            text = when (platform.id) {
                ACCOUNT_PLATFORM_KUGOU -> "登录后同步歌单、收藏与听歌排行"
                ACCOUNT_PLATFORM_NETEASE -> "登录后同步歌单与每日推荐"
                else -> "QQ 音乐登录即将支持"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(LxSpacing.m))

        if (!platform.loginEnabled) {
            SettingsGroupCard {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "即将支持 ${platform.displayName} 登录",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            SettingsGroupCard {
                if (status.loggedIn) {
                    AccountActionRow(
                        text = "切换账号 / 重新登录",
                        color = MaterialTheme.colorScheme.primary,
                        onClick = onOpenLogin,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 18.dp),
                        thickness = 0.6.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                    )
                    AccountActionRow(
                        text = "退出登录",
                        color = MaterialTheme.colorScheme.error,
                        onClick = { showLogoutDialog = true },
                    )
                } else {
                    AccountActionRow(
                        text = "登录${platform.displayName}",
                        color = MaterialTheme.colorScheme.primary,
                        onClick = onOpenLogin,
                    )
                }
            }
        }
    }

    if (showLogoutDialog) {
        LxAlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("退出${platform.displayName}？") },
            text = {
                Text(
                    when (platform.id) {
                        ACCOUNT_PLATFORM_KUGOU ->
                            "退出后将清除酷狗账号的收藏歌单与喜欢记录；本地收藏和自建歌单会保留，其它平台账号不受影响。"
                        ACCOUNT_PLATFORM_NETEASE ->
                            "退出后将清除网易云音乐登录态与歌单缓存；其它平台账号不受影响。"
                        else ->
                            "退出后将清除本机保存的 QQ 音乐登录凭证；其它平台账号不受影响。"
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showLogoutDialog = false
                    performLogout()
                }) { Text("退出", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun AccountInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AccountActionRow(text: String, color: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 15.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = color,
        )
    }
}
