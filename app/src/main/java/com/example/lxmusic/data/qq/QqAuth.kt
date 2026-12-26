package com.example.lxmusic.data.qq

import android.content.Context

/**
 * QQ 音乐登录凭证（对应 QQ 音乐客户端直连接口的 musickey 体系）。
 */
data class QqCredential(
    val musicId: Long,
    val uin: String,
    val musicKey: String,
    val loginType: Int = 2,
    val loginMethod: Int = 2,
    val encryptUin: String = "",
    val openId: String = "",
    val refreshToken: String = "",
    val accessToken: String = "",
    val expiredAt: Long = 0L,
    val unionId: String = "",
    val refreshKey: String = "",
    val musickeyCreateTime: Long = 0L,
    val refreshedAt: Long = 0L,
) {
    val valid: Boolean get() = musicId > 0 && musicKey.isNotBlank()
    val effectiveLoginMethod: Int get() = if (loginMethod > 0) loginMethod else if (loginType == 1) 1 else 2

    /** 请求 Cookie：QQ 音乐 musicu 接口用 uin / qm_keyst / qqmusic_key 等字段。 */
    fun cookieHeader(): String? {
        val safeUin = uin.trim().ifBlank { musicId.toString() }
        val key = musicKey.trim()
        if (safeUin.isBlank() || key.isBlank()) return null
        val cookies = linkedMapOf(
            "uin" to safeUin,
            "qqmusic_uin" to safeUin,
            "qm_keyst" to key,
            "qqmusic_key" to key,
            "tmeLoginType" to loginType.toString(),
        )
        if (loginType == 1) {
            cookies["login_type"] = "2"
            cookies["wxuin"] = "o" + safeUin.padStart(10, '0')
            openId.takeIf { it.isNotBlank() }?.let { cookies["wxopenid"] = it }
            unionId.takeIf { it.isNotBlank() }?.let { cookies["wxunionid"] = it }
            refreshToken.takeIf { it.isNotBlank() }?.let { cookies["wxrefresh_token"] = it }
        } else {
            cookies["login_type"] = "1"
            openId.takeIf { it.isNotBlank() }?.let { cookies["psrf_qqopenid"] = it }
            accessToken.takeIf { it.isNotBlank() }?.let { cookies["psrf_qqaccess_token"] = it }
            refreshToken.takeIf { it.isNotBlank() }?.let { cookies["psrf_qqrefresh_token"] = it }
        }
        return cookies.entries.joinToString("; ") { (k, v) -> "$k=$v" }
    }
}

data class QqProfile(
    val nickname: String = "",
    val avatarUrl: String = "",
    val uin: String = "",
)

data class QqLoginResult(
    val credential: QqCredential,
    val profile: QqProfile,
)

/**
 * QQ 音乐登录态持久化（SharedPreferences "qq_auth"）。
 *
 * 与酷狗 `auth`、网易云 `netease_auth` 各自独立，退出 QQ 不影响其它平台。
 */
object QqAuth {
    private const val PREFS = "qq_auth"

    @Volatile
    var current: QqCredential? = null
        private set

    @Volatile
    private var appContext: Context? = null

    @Volatile
    var profile: QqProfile = QqProfile()
        private set

    fun init(context: Context) {
        appContext = context.applicationContext
        load(context.applicationContext)
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(context: Context): QqCredential? {
        appContext = context.applicationContext
        val sp = prefs(context)
        val id = sp.getLong("music_id", 0L)
        val key = sp.getString("music_key", "").orEmpty()
        val cred = if (id > 0L && key.isNotBlank()) {
            QqCredential(
                musicId = id,
                uin = sp.getString("uin", "").orEmpty().ifBlank { id.toString() },
                musicKey = key,
                loginType = sp.getInt("login_type", 2),
                loginMethod = sp.getInt("login_method", 2),
                encryptUin = sp.getString("encrypt_uin", "").orEmpty(),
                openId = sp.getString("openid", "").orEmpty(),
                refreshToken = sp.getString("refresh_token", "").orEmpty(),
                accessToken = sp.getString("access_token", "").orEmpty(),
                expiredAt = sp.getLong("expired_at", 0L),
                unionId = sp.getString("unionid", "").orEmpty(),
                refreshKey = sp.getString("refresh_key", "").orEmpty(),
                musickeyCreateTime = sp.getLong("musickey_created", 0L),
                refreshedAt = sp.getLong("refreshed_at", 0L),
            )
        } else null
        current = cred
        profile = QqProfile(
            nickname = sp.getString("nickname", "").orEmpty(),
            avatarUrl = sp.getString("avatar", "").orEmpty().replace("http://", "https://"),
            uin = cred?.uin.orEmpty(),
        )
        return cred
    }

    fun save(context: Context, result: QqLoginResult) {
        val c = result.credential
        appContext = context.applicationContext
        prefs(context).edit()
            .putLong("music_id", c.musicId)
            .putString("uin", c.uin.ifBlank { c.musicId.toString() })
            .putString("music_key", c.musicKey)
            .putInt("login_type", c.loginType)
            .putInt("login_method", c.loginMethod)
            .putString("encrypt_uin", c.encryptUin)
            .putString("openid", c.openId)
            .putString("refresh_token", c.refreshToken)
            .putString("access_token", c.accessToken)
            .putLong("expired_at", c.expiredAt)
            .putString("unionid", c.unionId)
            .putString("refresh_key", c.refreshKey)
            .putLong("musickey_created", c.musickeyCreateTime)
            .putLong("refreshed_at", c.refreshedAt)
            .putString("nickname", result.profile.nickname)
            .putString("avatar", result.profile.avatarUrl)
            .apply()
        current = c
        profile = result.profile.copy(uin = c.uin.ifBlank { c.musicId.toString() })
    }

    fun updateProfile(p: QqProfile) {
        profile = p.copy(uin = p.uin.ifBlank { current?.uin.orEmpty() })
        val ctx = appContext ?: return
        prefs(ctx).edit()
            .putString("nickname", profile.nickname)
            .putString("avatar", profile.avatarUrl)
            .apply()
    }

    fun clear(context: Context? = null) {
        val ctx = context?.applicationContext ?: appContext ?: return
        prefs(ctx).edit().clear().apply()
        current = null
        profile = QqProfile()
        QqLibrary.reset()
    }

    fun isLoggedIn(context: Context): Boolean {
        val cached = current
        if (cached != null) return cached.valid
        return load(context)?.valid == true
    }

    fun context(): Context? = appContext
}
