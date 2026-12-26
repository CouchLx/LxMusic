package com.example.lxmusic.ui.components

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.lxmusic.R

/** 账号平台 id（与 mine_state/account_card_selected 存的字符串一致） */
const val ACCOUNT_PLATFORM_KUGOU = "kugou"
const val ACCOUNT_PLATFORM_NETEASE = "netease"
const val ACCOUNT_PLATFORM_QQ = "qq"

/**
 * 账号平台描述：以后接更多平台只加一条注册项 + 一张品牌图标，
 * 切换器/账号管理页自动跟随。
 */
@Immutable
data class AccountPlatform(
    val id: String,
    val displayName: String,
    val shortName: String,
    val brandColor: Color,
    val brandIconRes: Int,
    /** 酷狗跟随主题强调色；网易云 / QQ 用固定品牌色 */
    val followsThemeAccent: Boolean = false,
    /** 该平台是否已接入「我的歌单」同步（QQ 暂未接入，仅展示账号） */
    val supportsPlaylists: Boolean = false,
    /** 是否已接入登录（QQ 登录放到后续任务，先展示占位） */
    val loginEnabled: Boolean = true,
)

object AccountPlatforms {
    val all: List<AccountPlatform> = listOf(
        AccountPlatform(
            id = ACCOUNT_PLATFORM_KUGOU,
            displayName = "酷狗音乐",
            shortName = "酷狗",
            brandColor = Color(0xFF008AD4),
            brandIconRes = R.drawable.ic_brand_kugou,
            followsThemeAccent = true,
            supportsPlaylists = true,
        ),
        AccountPlatform(
            id = ACCOUNT_PLATFORM_NETEASE,
            displayName = "网易云音乐",
            shortName = "网易云",
            brandColor = Color(0xFFE20000),
            brandIconRes = R.drawable.ic_brand_netease,
            supportsPlaylists = true,
        ),
        AccountPlatform(
            id = ACCOUNT_PLATFORM_QQ,
            displayName = "QQ 音乐",
            shortName = "QQ",
            brandColor = Color(0xFF0DAF52),
            brandIconRes = R.drawable.ic_brand_qqmusic,
            supportsPlaylists = false,
            loginEnabled = true,
        ),
    )

    /** 未知 / 脏 id 回退到第一个平台，避免升级后读到旧值时崩 */
    fun byId(id: String?): AccountPlatform =
        all.firstOrNull { it.id == id } ?: all.first()
}

/** 当前账号平台 → 搜索页默认音源 key（酷狗 kugou / 网易云 netease / QQ 音乐 tx） */
fun activePlatformToSearchSource(platformId: String?): String = when (platformId) {
    ACCOUNT_PLATFORM_NETEASE -> "netease"
    ACCOUNT_PLATFORM_QQ -> "tx"
    else -> "kugou"
}

/** 当前账号平台 → 发现页平台 key（kg / wy / tx） */
fun activePlatformToDiscoverKey(platformId: String?): String = when (platformId) {
    ACCOUNT_PLATFORM_NETEASE -> "wy"
    ACCOUNT_PLATFORM_QQ -> "tx"
    else -> "kg"
}
