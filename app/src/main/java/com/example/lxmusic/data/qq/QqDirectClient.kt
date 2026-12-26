package com.example.lxmusic.data.qq

import android.content.Context
import android.net.Uri
import android.util.Base64
import android.util.Log
import com.example.lxmusic.model.SongInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.random.Random

class QqApiException(val code: Int, message: String) : Exception(message)

sealed interface QqQrPoll {
    data object Waiting : QqQrPoll
    data object Scanned : QqQrPoll
    data object Expired : QqQrPoll
    data object Cancelled : QqQrPoll
    data class Success(val result: QqLoginResult) : QqQrPoll
}

data class QqRadioScene(
    val id: String,
    val name: String,
    val poolId: String,
    val pic: String,
    val isMode: Boolean,
    val sort: Int,
)

/**
 * QQ 音乐官方协议直连核心（参考 CurrentMusicX 的协议结论，独立实现）。
 *
 * 覆盖：扫码/手机验证码登录、登录态、用户信息、私人漫游（radio-scenes / personal-fm）、
 * 取流（vkey / evkey 回退）。不使用项目服务器，各人登各人 QQ 号。
 */
object QqDirectClient {
    private const val TAG = "LxMusicQQ"
    private const val CGI = "https://u.y.qq.com/cgi-bin/musicu.fcg"
    private const val APP_VERSION = 7658
    private const val ANDROID_APP_VERSION = 14_090_008
    private const val FALLBACK_QIMEI36 = "6c9d3cd110abca9b16311cee10001e717614"
    private const val USER_AGENT = "QQMusic 2005000982(android 15) (Phone)"
    private const val ANDROID_USER_AGENT = "QQMusic 14090008(android 10)"
    private const val QAUTH_OAUTH_URL = "https://graph.qq.com/oauth2.0/authorize"
    private const val QQ_OAUTH_REDIRECT =
        "https://y.qq.com/portal/wx_redirect.html?login_type=1&surl=https://y.qq.com/"
    private const val STREAM_ORIGIN = "https://isure.stream.qqmusic.qq.com/"
    private const val VKEY_NO_RIGHTS = 104003
    private const val VKEY_SESSION_REJECTED = 104009

    private val JSON = "application/json; charset=utf-8".toMediaType()

    private val PTUI = Regex("""ptuiCB\((.*)\)\s*;?\s*$""", RegexOption.DOT_MATCHES_ALL)
    private val QUOTED = Regex("""'((?:\\.|[^'])*)'""")

    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    private class MemoryCookieJar : CookieJar {
        private val map = ConcurrentHashMap<String, Cookie>()
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            cookies.forEach { map["${it.name.lowercase()}|${it.domain}|${it.path}"] = it }
        }
        override fun loadForRequest(url: HttpUrl): List<Cookie> =
            map.values.filter { it.matches(url) }.ifEmpty { map.values.toList() }
        fun valueFor(name: String): String? =
            map.values.firstOrNull { it.name.equals(name, ignoreCase = true) }?.value
    }

    private class QrSession(
        val secret: String,
        val image: ByteArray,
        val jar: MemoryCookieJar,
        val client: OkHttpClient,
        val createdAt: Long = System.currentTimeMillis(),
    )

    private val qrSessions = ConcurrentHashMap<String, QrSession>()

    // ===== playback guid（同一安装保持不变，避免 QQ 把每次启动当新设备） =====
    @Volatile private var cachedGuid: String? = null

    private fun playbackGuid(): String {
        cachedGuid?.let { return it }
        val ctx = QqAuth.context()
        val file = ctx?.let { File(it.noBackupFilesDir, "qq_playback_guid") }
        file?.let { f ->
            runCatching { f.readText().trim() }.getOrNull()
                ?.takeIf { it.matches(Regex("[0-9a-f]{32}")) }
                ?.let { cachedGuid = it; return it }
        }
        val generated = buildString(32) { repeat(32) { append("0123456789abcdef"[Random.nextInt(16)]) } }
        runCatching {
            file?.parentFile?.mkdirs()
            file?.writeText(generated)
        }
        cachedGuid = generated
        return generated
    }

    // ==================== 通用 cgi ====================

    private fun JSONObject.putCredentialAuth(cred: QqCredential) {
        put("qq", cred.uin.ifBlank { cred.musicId.toString() })
        put("authst", cred.musicKey)
        put("tmeLoginType", cred.loginType)
        put("tmeLoginMethod", cred.effectiveLoginMethod.toString())
        if (cred.loginType == 1) {
            if (cred.openId.isNotBlank()) put("wxopenid", cred.openId)
            if (cred.refreshToken.isNotBlank()) put("wxrefresh_token", cred.refreshToken)
        } else if (cred.loginType == 2) {
            if (cred.accessToken.isNotBlank()) put("psrf_qqaccess_token", cred.accessToken)
            if (cred.openId.isNotBlank()) put("psrf_qqopenid", cred.openId)
            if (cred.expiredAt > 0) put("psrf_access_token_expiresAt", cred.expiredAt.toString())
        }
    }

    private fun commonComm(cred: QqCredential?, extra: JSONObject? = null): JSONObject {
        val comm = JSONObject()
        comm.put("ct", 11)
        comm.put("cv", APP_VERSION)
        comm.put("v", APP_VERSION)
        comm.put("QIMEI36", FALLBACK_QIMEI36)
        comm.put("tmeAppID", "qqmusic")
        comm.put("format", "json")
        comm.put("inCharset", "utf-8")
        comm.put("outCharset", "utf-8")
        comm.put("uid", cred?.uin?.ifBlank { cred.musicId.toString() } ?: "0")
        if (cred != null && cred.valid) {
            comm.putCredentialAuth(cred)
        }
        extra?.let { e ->
            val keys = e.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                comm.put(k, e.opt(k))
            }
        }
        return comm
    }

    private fun androidLoginComm(loginType: Int, loginMethod: String): JSONObject = JSONObject().apply {
        put("ct", 11)
        put("cv", ANDROID_APP_VERSION)
        put("v", ANDROID_APP_VERSION)
        put("chid", "10003505")
        put("tmeAppID", "qqmusic")
        put("QIMEI", "")
        put("QIMEI36", FALLBACK_QIMEI36)
        put("tmeLoginType", loginType)
        if (loginMethod.isNotBlank()) put("tmeLoginMethod", loginMethod)
    }

    private fun playbackComm(): JSONObject {
        val guid = playbackGuid()
        return JSONObject().apply {
            put("cv", 14_090_008)
            put("v", 14_090_008)
            put("chid", "10003505")
            put("QIMEI", "")
            put("OpenUDID", guid)
            put("udid", guid)
            put("OpenUDID2", guid)
            put("aid", guid.substring(0, 16))
            put("os_ver", "15")
            put("phonetype", "MI 6")
            put("devicelevel", "29")
            put("newdevicelevel", "29")
            put("rom", "xiaomi/iarim/sagit:10/eomam.200122.001/7654321:user/release-keys")
        }
    }

    private fun evkeyComm(cred: QqCredential?): JSONObject = JSONObject().apply {
        put("ct", 24)
        put("cv", 0)
        put("format", "json")
        put("inCharset", "utf-8")
        put("outCharset", "utf-8")
        put("notice", 0)
        put("platform", "yqq.json")
        put("needNewCode", 1)
        put("uin", cred?.uin?.ifBlank { "0" } ?: "0")
        put("OpenUDID", playbackGuid())
        put("udid", playbackGuid())
        if (cred != null && cred.valid) {
            put("qq", cred.uin.ifBlank { cred.musicId.toString() })
            put("authst", cred.musicKey)
            put("tmeLoginType", cred.loginType)
        }
    }

    private fun execute(request: Request, client: OkHttpClient = http): okhttp3.Response {
        return try {
            client.newCall(request).execute()
        } catch (e: Exception) {
            throw QqApiException(-1, "QQ 音乐网络异常：${e.message.orEmpty()}")
        }
    }

    private fun parseRoot(text: String): JSONObject =
        runCatching { JSONObject(text) }.getOrElse { throw QqApiException(-2, "QQ 音乐响应格式异常") }

    private fun errorText(obj: JSONObject?): String {
        if (obj == null) return ""
        return firstStr(obj, "msg", "message", "failureHint", "errMsg", "errtip").take(180)
    }

    /** 发送 musicu.fcg 请求，返回 (节点 code, 节点 data)。 */
    private fun cgiRawNode(
        module: String,
        method: String,
        param: JSONObject,
        cred: QqCredential?,
        extraComm: JSONObject? = null,
        commOverride: JSONObject? = null,
        userAgent: String = USER_AGENT,
        client: OkHttpClient = http,
    ): Pair<Int, JSONObject> {
        val key = "$module.$method"
        val root = JSONObject().apply {
            put("comm", commOverride ?: commonComm(cred, extraComm))
            put(key, JSONObject().apply {
                put("module", module)
                put("method", method)
                put("param", param)
            })
        }
        val builder = Request.Builder().url(CGI)
            .header("User-Agent", userAgent)
            .header("Referer", "https://y.qq.com/")
            .post(root.toString().toRequestBody(JSON))
        cred?.cookieHeader()?.let { builder.header("Cookie", it) }
        execute(builder.build(), client).use { resp ->
            val text = resp.body?.string().orEmpty()
            if (resp.code !in 200..299) {
                throw QqApiException(resp.code, "QQ 音乐请求失败（HTTP ${resp.code}）")
            }
            val json = parseRoot(text)
            val rootCode = json.optInt("code", json.optInt("ret", 0))
            if (rootCode != 0) {
                throw QqApiException(rootCode, errorText(json).ifBlank { "QQ 音乐请求失败（$rootCode）" })
            }
            val node = json.optJSONObject(key) ?: throw QqApiException(-3, "QQ 音乐响应缺少 $key")
            val nodeCode = node.optInt("code", node.optInt("ret", 0))
            val data = node.optJSONObject("data") ?: node
            return nodeCode to data
        }
    }

    private fun cgi(
        module: String,
        method: String,
        param: JSONObject,
        cred: QqCredential?,
        extraComm: JSONObject? = null,
        commOverride: JSONObject? = null,
        userAgent: String = USER_AGENT,
        client: OkHttpClient = http,
    ): JSONObject {
        val (code, data) = cgiRawNode(module, method, param, cred, extraComm, commOverride, userAgent, client)
        if (code != 0) {
            val msg = errorText(data)
            throw QqApiException(code, msg.ifBlank { "QQ 音乐请求失败（$code）" })
        }
        return data
    }

    // ==================== 登录：手机验证码 ====================

    suspend fun sendPhoneCode(phone: String, areaCode: String = "86"): Unit = withContext(Dispatchers.IO) {
        val cleanPhone = phone.trim().replace(Regex("[\\s-]+"), "")
        if (!cleanPhone.matches(Regex("\\d{6,15}"))) throw QqApiException(-2, "请输入有效的手机号")
        val (code, data) = cgiRawNode(
            "music.login.LoginServer",
            "SendPhoneAuthCode",
            JSONObject().apply {
                put("tmeAppid", "qqmusic")
                put("phoneNo", cleanPhone)
                put("areaCode", areaCode.trim().removePrefix("+").ifBlank { "86" })
            },
            cred = null,
            extraComm = androidLoginComm(0, "3"),
            userAgent = ANDROID_USER_AGENT,
        )
        if (code == 0) return@withContext
        val msg = data.optString("errMsg").ifBlank { data.optString("errmsg") }
        val securityUrl = data.optString("securityURL").ifBlank { data.optString("securityUrl") }
        val hint = when {
            securityUrl.isNotBlank() -> "触发 QQ 人机安全验证，请改用「QQ 扫码」登录"
            code == 10017 -> "验证码获取过于频繁，请稍后重试"
            code == 30003 -> "该手机号已绑定其他账号"
            else -> msg.ifBlank { "获取验证码失败（$code）" }
        }
        android.util.Log.w(TAG, "SendPhoneAuthCode failed code=$code msg=$msg")
        throw QqApiException(code, hint)
    }

    suspend fun loginWithPhone(phone: String, code: String): QqLoginResult = withContext(Dispatchers.IO) {
        val cleanPhone = phone.trim().replace(Regex("[\\s-]+"), "")
        if (!cleanPhone.matches(Regex("\\d{6,15}")) || code.isBlank()) {
            throw QqApiException(-2, "请输入手机号和验证码")
        }
        val (nodeCode, data) = cgiRawNode(
            "music.login.LoginServer",
            "Login",
            JSONObject().apply {
                put("code", code.trim())
                put("phoneNo", cleanPhone)
                put("loginMode", 1)
            },
            cred = null,
            extraComm = androidLoginComm(0, "3"),
            userAgent = ANDROID_USER_AGENT,
        )
        if (nodeCode != 0) {
            val msg = data.optString("errMsg").ifBlank { data.optString("msg") }
            val hint = when (nodeCode) {
                20261 -> "验证码已过期，请重新获取"
                20271 -> "验证码不正确，请重新输入"
                20274 -> "该手机号尚未绑定 QQ 或微信账号，请先在 QQ 音乐 App 绑定后再登录"
                20279 -> "账号登录设备数已达上限，请在 QQ 音乐 App 管理设备后重试"
                20450 -> "账号登录受限，请在 QQ 音乐 App 查看安全提示"
                104604 -> "验证码错误次数过多，请 1 小时后再试"
                else -> msg.ifBlank { "手机号登录失败（$nodeCode）" }
            }
            throw QqApiException(nodeCode, hint)
        }
        finishLogin(data, defaultLoginType = 2, defaultLoginMethod = 3)
    }

    // ==================== 登录：QQ 扫码（ptlogin2） ====================

    suspend fun createQr(): String = withContext(Dispatchers.IO) {
        // 清理过期会话
        val now = System.currentTimeMillis()
        qrSessions.entries.removeIf { now - it.value.createdAt > 180_000 }
        val jar = MemoryCookieJar()
        val client = http.newBuilder().cookieJar(jar).build()
        val url = "https://ssl.ptlogin2.qq.com/ptqrshow".toHttpUrl().newBuilder()
            .addQueryParameter("appid", "716027609")
            .addQueryParameter("e", "2")
            .addQueryParameter("l", "M")
            .addQueryParameter("s", "3")
            .addQueryParameter("d", "72")
            .addQueryParameter("v", "4")
            .addQueryParameter("t", Random.nextDouble().toString())
            .addQueryParameter("daid", "383")
            .addQueryParameter("pt_3rd_aid", "100497308")
            .build()
        val request = Request.Builder().url(url)
            .header("Referer", "https://xui.ptlogin2.qq.com/")
            .header("User-Agent", USER_AGENT)
            .get().build()
        execute(request, client).use { resp ->
            if (resp.code !in 200..299) throw QqApiException(resp.code, "获取 QQ 登录二维码失败")
            val secret = jar.valueFor("qrsig")
                ?: resp.headers("Set-Cookie").joinToString(";").let { header ->
                    Regex("""(?:^|;\s*)qrsig=([^;]+)""").find(header)?.groupValues?.getOrNull(1)
                }
            if (secret.isNullOrBlank()) throw QqApiException(-2, "QQ 登录二维码缺少 qrsig")
            val bytes = resp.body?.bytes() ?: throw QqApiException(-2, "QQ 登录二维码为空")
            val key = "q" + UUID.randomUUID().toString().replace("-", "")
            qrSessions[key] = QrSession(secret, bytes, jar, client)
            key
        }
    }

    fun qrImage(key: String): ByteArray? = qrSessions[key]?.image
    fun qrImageDataUri(key: String): String? {
        val bytes = qrImage(key) ?: return null
        return "data:image/png;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    suspend fun pollQr(key: String): QqQrPoll = withContext(Dispatchers.IO) {
        val session = qrSessions[key] ?: return@withContext QqQrPoll.Expired
        val url = "https://ssl.ptlogin2.qq.com/ptqrlogin".toHttpUrl().newBuilder()
            .addQueryParameter("u1", "https://graph.qq.com/oauth2.0/login_jump")
            .addQueryParameter("ptqrtoken", hash33(session.secret).toString())
            .addQueryParameter("ptredirect", "0")
            .addQueryParameter("h", "1")
            .addQueryParameter("t", "1")
            .addQueryParameter("g", "1")
            .addQueryParameter("from_ui", "1")
            .addQueryParameter("ptlang", "2052")
            .addQueryParameter("action", "0-0-${System.currentTimeMillis()}")
            .addQueryParameter("js_ver", "20102616")
            .addQueryParameter("js_type", "1")
            .addQueryParameter("pt_uistyle", "40")
            .addQueryParameter("aid", "716027609")
            .addQueryParameter("daid", "383")
            .addQueryParameter("pt_3rd_aid", "100497308")
            .addQueryParameter("has_onekey", "1")
            .build()
        val request = Request.Builder().url(url)
            .header("Referer", "https://xui.ptlogin2.qq.com/")
            .header("User-Agent", USER_AGENT)
            .header("Cookie", "qrsig=${session.secret}")
            .get().build()
        val text = execute(request).use { resp ->
            if (!resp.isSuccessful) throw QqApiException(resp.code, "查询 QQ 扫码状态失败")
            resp.body?.string().orEmpty()
        }
        val match = PTUI.find(text) ?: throw QqApiException(-2, "无法解析 QQ 扫码状态")
        val args = QUOTED.findAll(match.groupValues[1]).map { it.groupValues[1] }.toList()
        val qqCode = args.firstOrNull()?.toIntOrNull() ?: -2
        when (qqCode) {
            66 -> return@withContext QqQrPoll.Waiting
            67 -> return@withContext QqQrPoll.Scanned
            65 -> { qrSessions.remove(key); return@withContext QqQrPoll.Expired }
            68 -> { qrSessions.remove(key); return@withContext QqQrPoll.Cancelled }
            0 -> Unit
            else -> throw QqApiException(qqCode, "QQ 扫码授权失败（$qqCode）")
        }
        if (!qrSessions.remove(key, session)) return@withContext QqQrPoll.Expired
        val callback = args.getOrNull(2)?.toHttpUrlOrNull()
            ?: throw QqApiException(-2, "QQ 扫码结果缺少授权回调")
        val uin = callback.queryParameter("uin")?.takeIf { it.isNotBlank() }
            ?: throw QqApiException(-2, "QQ 扫码结果缺少 uin")
        val sigx = callback.queryParameter("ptsigx")?.takeIf { it.isNotBlank() }
            ?: throw QqApiException(-2, "QQ 扫码结果缺少 ptsigx")
        QqQrPoll.Success(authorizeQq(session, uin, sigx))
    }

    private suspend fun authorizeQq(session: QrSession, uin: String, sigx: String): QqLoginResult {
        val check = "https://ssl.ptlogin2.graph.qq.com/check_sig".toHttpUrl().newBuilder()
            .addQueryParameter("uin", uin)
            .addQueryParameter("pttype", "1")
            .addQueryParameter("service", "ptqrlogin")
            .addQueryParameter("nodirect", "0")
            .addQueryParameter("ptsigx", sigx)
            .addQueryParameter("s_url", "https://graph.qq.com/oauth2.0/login_jump")
            .addQueryParameter("ptlang", "2052")
            .addQueryParameter("ptredirect", "100")
            .addQueryParameter("aid", "716027609")
            .addQueryParameter("daid", "383")
            .addQueryParameter("j_later", "0")
            .addQueryParameter("low_login_hour", "0")
            .addQueryParameter("regmaster", "0")
            .addQueryParameter("pt_login_type", "3")
            .addQueryParameter("pt_aid", "0")
            .addQueryParameter("pt_aaid", "16")
            .addQueryParameter("pt_light", "0")
            .addQueryParameter("pt_3rd_aid", "100497308")
            .build()
        execute(Request.Builder().url(check)
            .header("Referer", "https://xui.ptlogin2.qq.com/")
            .header("User-Agent", USER_AGENT)
            .get().build(), session.client).use { resp ->
            if (!resp.isSuccessful && resp.code !in 300..399) {
                throw QqApiException(resp.code, "QQ 登录授权校验失败")
            }
        }
        val pSkey = session.jar.valueFor("p_skey")?.takeIf { it.isNotBlank() }
            ?: throw QqApiException(-2, "QQ 授权缺少 p_skey")
        val state = UUID.randomUUID().toString()
        val form = FormBody.Builder()
            .add("response_type", "code")
            .add("client_id", "100497308")
            .add("redirect_uri", QQ_OAUTH_REDIRECT)
            .add("scope", "get_user_info,get_app_friends")
            .add("state", state)
            .add("switch", "")
            .add("from_ptlogin", "1")
            .add("src", "1")
            .add("update_auth", "1")
            .add("openapi", "1010_1030")
            .add("g_tk", hash33(pSkey, 5381).toString())
            .add("auth_time", System.currentTimeMillis().toString())
            .add("ui", UUID.randomUUID().toString())
            .build()
        val authorizeUrl = QAUTH_OAUTH_URL.toHttpUrl()
        val redirect = execute(Request.Builder().url(authorizeUrl)
            .header("Origin", "https://graph.qq.com")
            .header("Referer", "https://graph.qq.com/")
            .header("User-Agent", USER_AGENT)
            .post(form)
            .build(), session.client).use { resp ->
            val location = resp.header("Location")
            if (resp.code in 300..399 && !location.isNullOrBlank()) authorizeUrl.resolve(location) else null
        }
        val code = redirect?.takeIf {
            it.host == "y.qq.com" && it.encodedPath == "/portal/wx_redirect.html" &&
                it.queryParameter("state") == state
        }?.queryParameter("code")?.takeIf { it.isNotBlank() }
            ?: throw QqApiException(-2, "QQ OAuth 未返回授权码")
        val data = cgi(
            "QQConnectLogin.LoginServer",
            "QQLogin",
            JSONObject().apply { put("code", code) },
            cred = null,
            extraComm = androidLoginComm(2, "2"),
        )
        return finishLogin(data, defaultLoginType = 2, defaultLoginMethod = 2)
    }

    // ==================== 登录结果解析 & 用户信息 ====================

    private suspend fun finishLogin(
        data: JSONObject,
        defaultLoginType: Int,
        defaultLoginMethod: Int,
    ): QqLoginResult {
        val nowSeconds = System.currentTimeMillis() / 1000
        val d = data.optJSONObject("data") ?: data
        val musicId = firstLong(d, "musicid", "musicId", "uin", "qq")
        val musicKey = firstStr(d, "musickey", "musicKey", "qqmusic_key", "authst")
        if (musicId <= 0L || musicKey.isBlank()) {
            throw QqApiException(-2, "QQ 音乐登录结果缺少账号凭证")
        }
        val loginType = firstLong(d, "loginType", "tmeLoginType").toInt().takeIf { it > 0 } ?: defaultLoginType
        val loginMethod = firstLong(d, "loginMethod", "tmeLoginMethod").toInt().takeIf { it > 0 } ?: defaultLoginMethod
        val cred = QqCredential(
            musicId = musicId,
            uin = firstStr(d, "str_musicid", "strMusicId", "uin", "qq").ifBlank { musicId.toString() },
            musicKey = musicKey,
            loginType = loginType,
            loginMethod = loginMethod,
            encryptUin = firstStr(d, "encryptUin", "encrypt_uin"),
            openId = firstStr(d, "openid", "openId"),
            refreshToken = firstStr(d, "refresh_token", "refreshToken"),
            accessToken = firstStr(d, "access_token", "accessToken"),
            expiredAt = firstLong(d, "expired_at", "expiredAt", "expired_in"),
            unionId = firstStr(d, "unionid", "unionId"),
            refreshKey = firstStr(d, "refresh_key", "refreshKey"),
            musickeyCreateTime = firstLong(d, "musickeyCreateTime", "musickey_create_time").takeIf { it > 0 } ?: nowSeconds,
            refreshedAt = nowSeconds,
        )
        var profile = parseProfile(d.optJSONObject("profile") ?: d.optJSONObject("user"))
        if (profile.nickname.isBlank()) {
            profile = runCatching { fetchProfile(cred) }.getOrNull()?.let { fetched ->
                QqProfile(
                    nickname = fetched.nickname.ifBlank { profile.nickname },
                    avatarUrl = fetched.avatarUrl.ifBlank { profile.avatarUrl },
                    uin = cred.uin,
                )
            } ?: profile.copy(uin = cred.uin)
        } else if (profile.uin.isBlank()) {
            profile = profile.copy(uin = cred.uin)
        }
        val result = QqLoginResult(cred, profile)
        QqAuth.context()?.let { QqAuth.save(it, result) }
        Log.d(TAG, "QQ 登录成功 uin=${cred.uin} nick=${profile.nickname}")
        return result
    }

    suspend fun fetchProfile(cred: QqCredential): QqProfile = withContext(Dispatchers.IO) {
        val data = runCatching {
            cgi("music.UserInfo.userInfoServer", "GetLoginUserInfo", JSONObject(), cred)
        }.getOrElse { throw it }
        parseProfile(data.optJSONObject("profile") ?: data).let {
            if (it.uin.isBlank()) it.copy(uin = cred.uin) else it
        }
    }

    suspend fun refreshProfile(): QqProfile? {
        val cred = QqAuth.current ?: return null
        val p = runCatching { fetchProfile(cred) }.getOrNull() ?: return null
        QqAuth.updateProfile(p)
        return p
    }

    private fun parseProfile(obj: JSONObject?): QqProfile {
        val raw = obj?.optJSONObject("profile")
            ?: obj?.optJSONObject("user")
            ?: obj?.optJSONObject("info")
            ?: obj?.optJSONObject("creator")
            ?: obj
            ?: return QqProfile()
        val nickname = firstStr(raw, "nickname", "nick", "name", "title", "nickName")
        val uin = firstStr(raw, "uin", "musicid", "musicId", "str_musicid")
        val avatar = listOf("avatar", "avatarUrl", "headurl", "headpic", "figureurl", "logo")
            .firstNotNullOfOrNull { k -> raw.optString(k).takeIf { it.startsWith("http") } }
            ?: findAvatar(raw, 0)
        return QqProfile(nickname = nickname, avatarUrl = avatar.replace("http://", "https://"), uin = uin)
    }

    private fun findAvatar(obj: JSONObject?, depth: Int): String {
        if (obj == null || depth > 5) return ""
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next().lowercase()
            val v = obj.opt(k)
            if (v is String && v.startsWith("http") &&
                k in setOf("avatar", "avatarurl", "headurl", "headpic", "figureurl", "logo", "pic")
            ) return v
        }
        val allKeys = obj.keys()
        while (allKeys.hasNext()) {
            val v = obj.opt(allKeys.next())
            when (v) {
                is JSONObject -> findAvatar(v, depth + 1).takeIf { it.isNotBlank() }?.let { return it }
                is JSONArray -> for (i in 0 until v.length()) {
                    findAvatar(v.optJSONObject(i), depth + 1).takeIf { it.isNotBlank() }?.let { return it }
                }
            }
        }
        return ""
    }

    // ==================== 私人漫游 ====================

    suspend fun radioScenes(cred: QqCredential): List<QqRadioScene> = withContext(Dispatchers.IO) {
        val data = cgi(
            "music.startup.RadioConfig",
            "GetRadioSceneConfigs",
            JSONObject().apply {
                put("Ext", JSONObject().apply { put("client_time", (System.currentTimeMillis() / 1000).toString()) })
            },
            cred,
        )
        fun parse(key: String, isMode: Boolean): List<QqRadioScene> {
            val arr = data.optJSONArray(key) ?: return emptyList()
            val result = mutableListOf<QqRadioScene>()
            for (i in 0 until arr.length()) {
                val row = arr.optJSONObject(i) ?: continue
                val id = firstStr(row, "Id", "id")
                val name = firstStr(row, "Name", "name")
                if (id.isBlank() || name.isBlank()) continue
                val ext = row.opt("Ext")
                val extObj = when (ext) {
                    is JSONObject -> ext
                    is String -> runCatching { JSONObject(ext) }.getOrNull()
                    else -> null
                }
                val poolId = extObj?.optString("pool_id").orEmpty().ifBlank { firstStr(row, "pool_id", "poolId") }
                result += QqRadioScene(
                    id = id,
                    name = name,
                    poolId = poolId,
                    pic = firstStr(row, "Pic", "pic"),
                    isMode = isMode,
                    sort = row.optInt("Sort", row.optInt("sort", 0)),
                )
            }
            return result.sortedBy { it.sort }
        }
        // 有些版本把两个列表再包一层 data
        val root = data.optJSONObject("data")?.takeIf {
            it.has("TopConfigList") || it.has("ConfigList")
        } ?: data
        val modes = parseFrom(root, "TopConfigList", true)
        val scenes = parseFrom(root, "ConfigList", false)
        modes + scenes
    }

    private fun parseFrom(root: JSONObject, key: String, isMode: Boolean): List<QqRadioScene> {
        val arr = root.optJSONArray(key) ?: return emptyList()
        val result = mutableListOf<QqRadioScene>()
        for (i in 0 until arr.length()) {
            val row = arr.optJSONObject(i) ?: continue
            val id = firstStr(row, "Id", "id")
            val name = firstStr(row, "Name", "name")
            if (id.isBlank() || name.isBlank()) continue
            val ext = row.opt("Ext")
            val extObj = when (ext) {
                is JSONObject -> ext
                is String -> runCatching { JSONObject(ext) }.getOrNull()
                else -> null
            }
            val poolId = extObj?.optString("pool_id").orEmpty().ifBlank { firstStr(row, "pool_id", "poolId") }
            result += QqRadioScene(
                id = id,
                name = name,
                poolId = poolId,
                pic = firstStr(row, "Pic", "pic"),
                isMode = isMode,
                sort = row.optInt("Sort", row.optInt("sort", 0)),
            )
        }
        return result.sortedBy { it.sort }
    }

    suspend fun personalFm(
        cred: QqCredential,
        poolId: String,
        sceneId: String,
        page: Int = 1,
    ): List<SongInfo> = withContext(Dispatchers.IO) {
        val safePage = page.coerceIn(1, 100)
        val param = JSONObject().apply {
            put("id", 99)
            put("num", 30)
            put("from", (safePage - 1) * 30)
            put("scene", 0)
            if (poolId.isNotBlank()) put("pool_id", poolId)
            if (sceneId.isNotBlank()) put("scene_id", sceneId)
            put("song_ids", JSONArray())
        }
        val data = cgi("music.radioProxy.MbTrackRadioSvr", "get_radio_track", param, cred)
        val rows = data.optJSONArray("tracks")
            ?: data.optJSONArray("songlist")
            ?: data.optJSONArray("songs")
            ?: data.optJSONArray("list")
            ?: JSONArray()
        parseSongArray(rows)
    }

    // ==================== 搜索（基础） ====================

    suspend fun searchSongs(keyword: String, limit: Int = 30): List<SongInfo> = withContext(Dispatchers.IO) {
        val kw = keyword.trim()
        if (kw.isBlank()) return@withContext emptyList()
        val searchId = buildString {
            val high = Random.nextLong(1, 21) * 18_014_398_509_481_984L
            val middle = Random.nextLong(0, 4_194_305) * 4_294_967_296L
            append(high + middle + System.currentTimeMillis() % 86_400_000L)
        }
        val param = JSONObject().apply {
            put("search_id", searchId)
            put("remoteplace", "search.android.keyboard")
            put("query", kw)
            put("search_type", 7)
            put("num_per_page", limit)
            put("page_num", 1)
            put("highlight", 0)
            put("nqc_flag", 0)
            put("page_id", 1)
            put("grp", 1)
        }
        // 轻量搜索接口（ct=11 旧网页协议），不走登录也能出结果
        val root = JSONObject().apply {
            put("comm", JSONObject().apply {
                put("ct", 11)
                put("cv", "1003006")
                put("v", "1003006")
                put("tmeAppID", "qqmusiclight")
                put("nettype", "NETWORK_WIFI")
                put("udid", "0")
                put("uid", "0")
            })
            put("music.search.SearchCgiService.DoSearchForQQMusicLite", JSONObject().apply {
                put("module", "music.search.SearchCgiService")
                put("method", "DoSearchForQQMusicLite")
                put("param", param)
            })
        }
        val request = Request.Builder().url(CGI)
            .header("User-Agent", "okhttp/3.14.9")
            .header("Cookie", "tmeLoginType=-1")
            .post(root.toString().toRequestBody(JSON))
            .build()
        execute(request).use { resp ->
            if (resp.code !in 200..299) return@withContext emptyList()
            val json = parseRoot(resp.body?.string().orEmpty())
            val node = json.optJSONObject("music.search.SearchCgiService.DoSearchForQQMusicLite")
                ?: return@withContext emptyList()
            val body = node.optJSONObject("data")?.optJSONObject("body")
                ?: node.optJSONObject("body")
                ?: return@withContext emptyList()
            val itemSong = body.optJSONObject("item_song")
            val rows = itemSong?.optJSONArray("items")
                ?: body.optJSONArray("item_song")
                ?: JSONArray()
            parseSongArray(rows)
        }
    }

    // ==================== 歌单 / 我喜欢 / 每日推荐 ====================

    data class QqPlaylistItem(
        val id: String,
        val dirId: String,
        val name: String,
        val cover: String,
        val songCount: Int,
        val owned: Boolean,
    )

    data class QqPlaylistSongs(
        val songs: List<SongInfo>,
        val total: Int,
        val hasMore: Boolean,
    )

    private val ownedDirs = ConcurrentHashMap<String, String>()

    suspend fun userPlaylists(cred: QqCredential): List<QqPlaylistItem> = withContext(Dispatchers.IO) {
        val created = runCatching {
            cgi(
                "music.musicasset.PlaylistBaseRead",
                "GetPlaylistByUin",
                JSONObject().apply { put("uin", cred.uin.ifBlank { cred.musicId.toString() }) },
                cred,
            )
        }.getOrNull()
        val favorites = runCatching {
            cgi(
                "music.musicasset.PlaylistFavRead",
                "CgiGetPlaylistFavInfo",
                JSONObject().apply {
                    put("uin", cred.encryptUin.ifBlank { cred.uin.ifBlank { cred.musicId.toString() } })
                    put("offset", 0)
                    put("size", 200)
                },
                cred,
            )
        }.getOrNull()
        val result = ArrayList<QqPlaylistItem>()

        fun rowsOf(obj: JSONObject?, vararg keys: String): JSONArray? {
            if (obj == null) return null
            for (k in keys) obj.optJSONArray(k)?.let { return it }
            return null
        }

        rowsOf(created, "v_playlist", "playlist", "playlists")?.let { arr ->
            for (i in 0 until arr.length()) {
                val row = arr.optJSONObject(i) ?: continue
                val id = firstStr(row, "tid", "dirId", "dirid", "id")
                val dirId = firstStr(row, "dirId", "dirid")
                // 先记录 tid -> dirId 映射，再过滤 UI 行；参考实现同样不依赖名称非空。
                if (id.isNotBlank() && dirId.isNotBlank()) ownedDirs[id] = dirId
                val name = firstStr(row, "dirName", "title", "name")
                if (id.isBlank() || name.isBlank()) continue
                result += QqPlaylistItem(
                    id = id,
                    dirId = dirId,
                    name = name,
                    cover = firstStr(row, "picUrl", "picurl", "cover", "logo").replace("http://", "https://"),
                    songCount = firstLong(row, "songNum", "songnum", "songnum", "count").toInt(),
                    owned = true,
                )
            }
        }
        rowsOf(favorites, "playlists", "playlist", "v_playlist")?.let { arr ->
            for (i in 0 until arr.length()) {
                val row = arr.optJSONObject(i) ?: continue
                val id = firstStr(row, "dissid", "tid", "id")
                val name = firstStr(row, "dissname", "title", "name")
                if (id.isBlank() || name.isBlank()) continue
                result += QqPlaylistItem(
                    id = id,
                    dirId = "",
                    name = name,
                    cover = firstStr(row, "logo", "picurl", "cover").replace("http://", "https://"),
                    songCount = firstLong(row, "songnum", "songNum", "count").toInt(),
                    owned = false,
                )
            }
        }
        result.distinctBy { it.id + "|" + it.owned }
    }

    suspend fun likedSongs(cred: QqCredential, offset: Int = 0, limit: Int = 100): QqPlaylistSongs =
        withContext(Dispatchers.IO) {
            if (cred.encryptUin.isBlank()) {
                throw QqApiException(401, "QQ 音乐凭证缺少加密账号标识，请重新登录")
            }
            val param = JSONObject().apply {
                put("disstid", 0)
                put("dirid", 201)
                put("tag", true)
                put("song_begin", offset)
                put("song_num", limit)
                put("userinfo", true)
                put("orderlist", true)
                put("onlysonglist", true)
                put("enc_host_uin", cred.encryptUin)
                put("new_format", 1)
                put("optype", 1)
                put("need_game_ad", 0)
                put("guid", playbackGuid())
                put("update_rtime", 0)
                put("is_mobile", 1)
                put("censor_status", 1)
                put("local_time", System.currentTimeMillis() / 1000)
                put("rec_flag", 1)
                put("dsb", 1)
            }
            val data = cgi("music.srfDissInfo.DissInfo", "CgiGetDiss", param, cred)
            val songs = parseSongArray(data.optJSONArray("songlist") ?: JSONArray())
            val total = firstLong(data, "total_song_num", "songlist_size").toInt()
                .takeIf { it > 0 } ?: songs.size
            val hasMore = if (data.has("hasmore")) data.optBoolean("hasmore", false)
            else offset + songs.size < total
            QqPlaylistSongs(songs, total, hasMore)
        }

    suspend fun playlistSongs(
        cred: QqCredential?,
        playlistId: String,
        offset: Int = 0,
        limit: Int = 100,
        dirId: Long? = null,
    ): QqPlaylistSongs = withContext(Dispatchers.IO) {
        val resolvedDir = dirId
            ?: ownedDirs[playlistId]?.toLongOrNull()
            ?: playlistId.toLongOrNull()
            ?: 0L
        val param = JSONObject().apply {
            put("disstid", playlistId.toLongOrNull() ?: playlistId)
            put("dirid", resolvedDir)
            put("tag", true)
            put("song_begin", offset)
            put("song_num", limit)
            put("userinfo", true)
            put("orderlist", true)
            put("onlysonglist", false)
            if (cred != null) {
                put("new_format", 1)
                put("enc_host_uin", cred.encryptUin.ifBlank { cred.uin.ifBlank { cred.musicId.toString() } })
                put("optype", 1)
                put("need_game_ad", 1)
                put("guid", playbackGuid())
                put("update_rtime", 0)
                put("is_mobile", 1)
                put("censor_status", 1)
                put("local_time", System.currentTimeMillis() / 1000)
                put("rec_flag", 1)
                put("dsb", 1)
            }
        }
        val data = cgi("music.srfDissInfo.DissInfo", "CgiGetDiss", param, cred)
        val songs = parseSongArray(data.optJSONArray("songlist") ?: JSONArray())
        val total = firstLong(data, "total_song_num", "songlist_size").toInt()
            .takeIf { it > 0 } ?: songs.size
        val hasMore = if (data.has("hasmore")) data.optBoolean("hasmore", false)
        else offset + songs.size < total
        QqPlaylistSongs(songs, total, hasMore)
    }

    /** 每日推荐：RecommendFeed 找到 subtype=510 的每日卡片，再拉该歌单歌曲。 */
    suspend fun dailySongs(cred: QqCredential): List<SongInfo> = withContext(Dispatchers.IO) {
        val feed = cgi(
            "music.recommend.RecommendFeed",
            "get_recommend_feed",
            JSONObject().apply {
                put("direction", 0)
                put("page", 1)
                put("v_cache", JSONArray())
                put("v_uniq", JSONArray())
                put("s_num", 0)
            },
            cred,
        )
        fun findNumericId(obj: JSONObject?, depth: Int = 0): String {
            if (obj == null || depth > 4) return ""
            for (k in listOf("id", "tid", "dissid")) {
                val v = obj.optString(k, "")
                if (v.matches(Regex("\\d{3,20}"))) return v
            }
            val keys = obj.keys()
            while (keys.hasNext()) {
                val v = obj.opt(keys.next())
                when (v) {
                    is JSONObject -> findNumericId(v, depth + 1).takeIf { it.isNotBlank() }?.let { return it }
                    is JSONArray -> for (i in 0 until v.length()) {
                        findNumericId(v.optJSONObject(i), depth + 1).takeIf { it.isNotBlank() }?.let { return it }
                    }
                }
            }
            return ""
        }
        var dailyId = ""
        val shelves = feed.optJSONArray("v_shelf")
        if (shelves != null) {
            outer@ for (i in 0 until shelves.length()) {
                val shelf = shelves.optJSONObject(i) ?: continue
                val niches = shelf.optJSONArray("v_niche") ?: continue
                for (j in 0 until niches.length()) {
                    val niche = niches.optJSONObject(j) ?: continue
                    val cards = niche.optJSONArray("v_card") ?: continue
                    for (k in 0 until cards.length()) {
                        val card = cards.optJSONObject(k) ?: continue
                        if (firstLong(card, "subtype") == 510L) {
                            dailyId = findNumericId(card)
                            if (dailyId.isNotBlank()) break@outer
                        }
                    }
                }
            }
        }
        if (dailyId.isBlank()) throw QqApiException(-2, "QQ 音乐今日推荐暂未生成，请稍后再试")
        val first = runCatching { playlistSongs(cred, dailyId, 0, 100, dailyId.toLongOrNull()) }.getOrNull()
        val songs = first?.songs.orEmpty()
        if (songs.isEmpty()) throw QqApiException(-2, "QQ 音乐今日推荐暂时为空")
        songs
    }

    // ==================== 取流（vkey / evkey） ====================

    private data class StreamCache(val url: String, val expireAt: Long)

    private val streamCache = ConcurrentHashMap<String, StreamCache>()

    private data class QualityCandidate(val prefix: String, val ext: String)

    private fun qualityCandidates(quality: String?): List<QualityCandidate> = when (quality?.lowercase()) {
        "flac", "lossless" -> listOf(
            QualityCandidate("F000", "flac"),
            QualityCandidate("M800", "mp3"),
            QualityCandidate("M500", "mp3"),
            QualityCandidate("C400", "m4a"),
        )
        "320", "high", "exhigh" -> listOf(
            QualityCandidate("M800", "mp3"),
            QualityCandidate("M500", "mp3"),
            QualityCandidate("C400", "m4a"),
        )
        else -> listOf(
            QualityCandidate("M500", "mp3"),
            QualityCandidate("C400", "m4a"),
        )
    }

    /**
     * 解析 tx:// 歌曲的播放地址。返回 null 表示无可用直链（由调用方回退插件音源）。
     * 支持 `tx://<songmid>` 以及带 `?mediaMid=...` 的路径。
     */
    suspend fun resolveStreamUrl(song: SongInfo, quality: String?): String? = withContext(Dispatchers.IO) {
        val uri = runCatching { Uri.parse(song.filePath) }.getOrNull() ?: return@withContext null
        val mid = uri.schemeSpecificPart.orEmpty().removePrefix("//").substringBefore('?')
        if (!mid.matches(Regex("[A-Za-z0-9]{1,64}"))) return@withContext null
        val mediaMid = runCatching { uri.getQueryParameter("mediaMid") }.getOrNull()
            ?.takeIf { it.matches(Regex("[A-Za-z0-9]{1,64}")) } ?: mid
        val cacheKey = "$mid|$mediaMid|${quality.orEmpty()}"
        streamCache[cacheKey]?.let { if (it.expireAt > System.currentTimeMillis()) return@withContext it.url }
        val cred = QqAuth.current
        var lastError: QqApiException? = null
        for (c in qualityCandidates(quality)) {
            val filename = "${c.prefix}$mid$mediaMid.${c.ext}"
            val purl = try {
                val vkey = vkeyUrl(filename, mid, cred)
                vkey.ifBlank { evkeyUrl(filename, mid, cred) }
            } catch (e: QqApiException) {
                lastError = e
                if (e.code == VKEY_SESSION_REJECTED || e.code == VKEY_NO_RIGHTS) {
                    // 会话被拒 / 无版权：会话被拒换编码也没用，无版权则继续尝试更低音质
                    if (e.code == VKEY_SESSION_REJECTED) break
                }
                ""
            }
            if (purl.isNotBlank()) {
                val url = if (purl.startsWith("http://") || purl.startsWith("https://")) {
                    purl
                } else {
                    STREAM_ORIGIN + purl.trimStart('/')
                }
                streamCache[cacheKey] = StreamCache(url, System.currentTimeMillis() + 20 * 60 * 1000L)
                return@withContext url
            }
        }
        if (lastError != null && lastError!!.code == VKEY_SESSION_REJECTED) {
            throw lastError!!
        }
        null
    }

    private fun vkeyUrl(filename: String, mid: String, cred: QqCredential?): String {
        val param = JSONObject().apply {
            put("uin", cred?.uin?.ifBlank { "0" } ?: "0")
            put("filename", JSONArray().put(filename))
            put("guid", playbackGuid())
            put("songmid", JSONArray().put(mid))
            put("songtype", JSONArray().put(0))
            put("ctx", 0)
        }
        val data = cgi(
            "music.vkey.GetVkey",
            "UrlGetVkey",
            param,
            cred,
            extraComm = playbackComm(),
            userAgent = "QQMusic 14090008(android 15)",
        )
        return extractPurl(data)
    }

    private fun evkeyUrl(filename: String, mid: String, cred: QqCredential?): String {
        val param = JSONObject().apply {
            put("filename", JSONArray().put(filename))
            put("guid", playbackGuid())
            put("songmid", JSONArray().put(mid))
            put("songtype", JSONArray().put(0))
            put("uin", cred?.uin?.ifBlank { "0" } ?: "0")
            put("loginflag", 1)
            put("platform", "20")
            put("xcdn", 1)
        }
        val data = cgi(
            "music.vkey.GetEVkey",
            "CgiGetEVkey",
            param,
            cred,
            commOverride = evkeyComm(cred),
        )
        return extractPurl(data)
    }

    private fun extractPurl(data: JSONObject): String {
        val info = data.optJSONArray("midurlinfo")?.optJSONObject(0)
        val result = info?.optInt("result", 0) ?: 0
        if (result == VKEY_SESSION_REJECTED) {
            throw QqApiException(result, "QQ 音乐拒绝了当前登录会话，请重新登录 QQ 音乐")
        }
        if (result == VKEY_NO_RIGHTS) return ""
        val purl = info?.optString("purl").orEmpty()
        if (purl.isNotBlank()) return purl
        val retcode = data.optInt("retcode", 0)
        if (retcode == VKEY_SESSION_REJECTED) {
            throw QqApiException(retcode, "QQ 音乐拒绝了当前登录会话，请重新登录 QQ 音乐")
        }
        return ""
    }

    // ==================== 官方喜欢 / 歌单写入 ====================

    /** 从 tx://<mid>?... 提取 songmid */
    fun midOfPath(path: String): String =
        path.removePrefix("tx://").substringBefore('?').substringBefore('#').trim()

    private val songNumericIdCache = ConcurrentHashMap<String, Long>()

    /** 用 songmid 查 QQ 数字 songId（官方写接口需要） */
    suspend fun resolveSongNumericId(cred: QqCredential?, mid: String): Long = withContext(Dispatchers.IO) {
        if (!mid.matches(Regex("[A-Za-z0-9]{1,64}"))) return@withContext 0L
        songNumericIdCache[mid]?.let { return@withContext it }
        try {
            val data = cgi(
                "music.trackInfo.UniformRuleCtrl",
                "CgiGetTrackInfo",
                JSONObject().apply {
                    put("ctx", 0)
                    put("client", 1)
                    put("mids", JSONArray().put(mid))
                    put("types", JSONArray().put(0))
                    put("modify_stamp", JSONArray().put(0))
                },
                cred
            )
            val rows = data.optJSONArray("tracks")
                ?: data.optJSONArray("track_info")
                ?: data.optJSONArray("songs")
                ?: data.optJSONArray("songlist")
                ?: data.optJSONArray("list")
            val track = rows?.optJSONObject(0) ?: data.optJSONObject("track")
            val id = track?.let { firstLong(it, "id", "songid", "songId") } ?: 0L
            if (id > 0L) songNumericIdCache[mid] = id
            id
        } catch (e: Exception) {
            Log.w(TAG, "resolveSongNumericId($mid) failed: ${e.message}")
            0L
        }
    }

    /** 查询一首歌当前是否在 QQ 喜欢里；查不到返回 null */
    suspend fun songFavoriteStatus(cred: QqCredential, mid: String): Boolean? = withContext(Dispatchers.IO) {
        if (mid.isBlank()) return@withContext null
        try {
            val data = cgi(
                "music.musicasset.SongFavRead",
                "IsSongFanByMid",
                JSONObject().apply { put("v_songMid", JSONArray().put(mid)) },
                cred
            )
            fun parseFlag(v: Any?): Boolean? = when (v) {
                null, JSONObject.NULL -> null
                is Boolean -> v
                is Number -> v.toInt() != 0
                is String -> when (v.trim().lowercase()) {
                    "1", "true" -> true
                    "0", "false" -> false
                    else -> null
                }
                is JSONObject -> parseFlag(v.opt("v_fan"))
                else -> null
            }
            val fans = data.optJSONObject("m_fan") ?: return@withContext null
            parseFlag(fans.opt(mid))
        } catch (_: Exception) {
            null
        }
    }

    private data class AndroidSession(val uid: String, val sid: String)

    private const val ANDROID_SESSION_TTL_MS = 6 * 60 * 60 * 1000L
    private val androidSessionLock = Any()
    @Volatile private var cachedAndroidSession: AndroidSession? = null
    @Volatile private var cachedAndroidSessionAt = 0L

    /** Android 客户端公共设备字段（不含登录态/session） */
    private fun androidDeviceComm(): JSONObject {
        val guid = playbackGuid()
        return JSONObject().apply {
            put("ct", 11)
            put("cv", ANDROID_APP_VERSION)
            put("v", ANDROID_APP_VERSION)
            put("chid", "10003505")
            put("tmeAppID", "qqmusic")
            put("QIMEI", "")
            put("QIMEI36", FALLBACK_QIMEI36)
            put("OpenUDID", guid)
            put("udid", guid)
            put("OpenUDID2", guid)
            put("aid", guid.substring(0, 16))
            put("os_ver", "15")
            put("phonetype", "MI 6")
            put("devicelevel", "29")
            put("newdevicelevel", "29")
            put("rom", "xiaomi/iarim/sagit:10/eomam.200122.001/7654321:user/release-keys")
        }
    }

    /** Android 客户端写接口 comm（ct=11 + 匿名 session uid/sid + authst/qq） */
    private fun androidWriteComm(cred: QqCredential, session: AndroidSession?): JSONObject =
        androidDeviceComm().apply {
            session?.uid?.takeIf { it.isNotBlank() }?.let { put("uid", it) }
            session?.sid?.takeIf { it.isNotBlank() }?.let { put("sid", it) }
            putCredentialAuth(cred)
        }

    /** 匿名获取 Android GetSession 的 uid/sid，成功缓存 6 小时；不发送任何登录 Cookie。 */
    private fun androidSession(): AndroidSession? {
        val now = System.currentTimeMillis()
        cachedAndroidSession?.takeIf { now - cachedAndroidSessionAt < ANDROID_SESSION_TTL_MS }?.let { return it }
        synchronized(androidSessionLock) {
            val cached = cachedAndroidSession
            if (cached != null && System.currentTimeMillis() - cachedAndroidSessionAt < ANDROID_SESSION_TTL_MS) {
                return cached
            }
            val comm = androidDeviceComm().apply {
                put("uin", "0")
                put("format", "json")
                put("platform", "yqq.json")
            }
            val data = try {
                musicuAndroid(
                    "music.getSession.session",
                    "GetSession",
                    JSONObject().apply {
                        put("uid", "")
                        put("vkey", 0)
                        put("caller", 0)
                    },
                    comm,
                    cookie = null,
                )
            } catch (e: Exception) {
                Log.w(TAG, "QQ 音乐 Android GetSession 不可用: ${e.message}")
                return null
            }
            val session = data.optJSONObject("session") ?: return null
            val uid = firstStr(session, "uid")
            val sid = firstStr(session, "sid")
            if (uid.isBlank() || sid.isBlank()) return null
            return AndroidSession(uid, sid).also {
                cachedAndroidSession = it
                cachedAndroidSessionAt = System.currentTimeMillis()
            }
        }
    }

    /** 参考实现的 Android 写 Cookie：仅 uin/qm_keyst，不带登录态附加 Cookie。 */
    private fun androidWriteCookie(cred: QqCredential): String {
        val uin = cred.uin.trim().ifBlank { cred.musicId.toString() }
        val key = cred.musicKey.trim()
        return "uin=$uin; qqmusic_uin=$uin; qm_keyst=$key; qqmusic_key=$key"
    }

    /** 发 Android musicu.fcg 请求（req_0 结构，失败抛 QqApiException，成功返回 req_0.data 或节点）。 */
    private fun musicuAndroid(
        module: String,
        method: String,
        param: JSONObject,
        comm: JSONObject,
        cookie: String?,
    ): JSONObject {
        val root = JSONObject().apply {
            put("comm", comm)
            put("req_0", JSONObject().apply {
                put("module", module)
                put("method", method)
                put("param", param)
            })
        }
        val url = "$CGI?format=json&g_tk=5381"
        val builder = Request.Builder().url(url)
            .header("User-Agent", ANDROID_USER_AGENT)
            .header("Referer", "https://y.qq.com/")
            .post(root.toString().toRequestBody(JSON))
        if (!cookie.isNullOrBlank()) builder.header("Cookie", cookie)
        execute(builder.build()).use { resp ->
            val text = resp.body?.string().orEmpty()
            if (resp.code !in 200..299) {
                throw QqApiException(resp.code, "QQ 音乐请求失败（HTTP ${resp.code}）")
            }
            val json = parseRoot(text)
            val rootCode = firstLong(json, "code", "ret").toInt()
            if (rootCode != 0) {
                throw QqApiException(rootCode, errorText(json).ifBlank { "QQ 音乐请求失败（$rootCode）" })
            }
            val node = json.optJSONObject("req_0") ?: throw QqApiException(-3, "QQ 音乐响应缺少 req_0")
            val nodeCode = firstLong(node, "code", "ret").toInt()
            val data = node.optJSONObject("data")
            if (nodeCode != 0) {
                val msg = errorText(data).ifBlank { errorText(node) }
                throw QqApiException(nodeCode, msg.ifBlank { "QQ 音乐请求失败（$nodeCode）" })
            }
            return data ?: node
        }
    }

    private fun androidCgiWrite(
        module: String,
        method: String,
        param: JSONObject,
        cred: QqCredential,
    ): JSONObject {
        val session = androidSession()
        val comm = androidWriteComm(cred, session)
        return musicuAndroid(module, method, param, comm, androidWriteCookie(cred))
    }

    /** 喜欢 / 取消喜欢（dirId=201），写后校验状态 */
    suspend fun changeSongLike(cred: QqCredential, song: SongInfo, liked: Boolean): Boolean =
        withContext(Dispatchers.IO) {
            val mid = midOfPath(song.filePath)
            if (mid.isBlank()) throw QqApiException(-2, "无法识别该 QQ 音乐歌曲")
            val current = songFavoriteStatus(cred, mid)
                ?: throw QqApiException(-3, "QQ 音乐未返回完整收藏状态，请重试")
            if (current == liked) return@withContext true
            val songId = song.mixsongid.takeIf { it > 0L } ?: resolveSongNumericId(cred, mid)
            if (songId <= 0L) throw QqApiException(-2, "无法识别该 QQ 音乐歌曲 ID")
            val data = androidCgiWrite(
                "music.musicasset.PlaylistDetailWrite",
                if (liked) "AddSonglist" else "DelSonglist",
                JSONObject().apply {
                    put("dirId", 201)
                    put("v_songInfo", JSONArray().put(JSONObject().apply {
                        put("songId", songId)
                        put("songType", 0)
                    }))
                },
                cred
            )
            val retCode = firstLong(data, "retCode", "code").toInt()
            if (retCode != 0 && retCode != 80092) {
                throw QqApiException(retCode, "QQ 音乐未确认收藏变更")
            }
            val still = songFavoriteStatus(cred, mid)
                ?: throw QqApiException(-3, "QQ 音乐未返回收藏变更结果")
            if (still != liked) {
                throw QqApiException(-3, "QQ 音乐收藏状态未同步，请刷新后重试")
            }
            true
        }

    private suspend fun resolveOwnedDirId(cred: QqCredential, playlistId: String): Long {
        ownedDirs[playlistId]?.toLongOrNull()?.takeIf { it > 0L }?.let { return it }
        runCatching { userPlaylists(cred) }
        ownedDirs[playlistId]?.toLongOrNull()?.takeIf { it > 0L }?.let { return it }
        // 参考实现的反向兜底：某些调用方传入的 id 本身就是目录 id。
        ownedDirs.values.firstOrNull { it == playlistId }?.toLongOrNull()?.takeIf { it > 0L }?.let { return it }
        throw QqApiException(-2, "找不到 QQ 音乐歌单目录，请刷新后重试")
    }

    /** 新建 QQ 歌单 */
    suspend fun createPlaylist(cred: QqCredential, name: String): QqPlaylistItem =
        withContext(Dispatchers.IO) {
            val clean = name.trim()
            if (clean.isBlank()) throw QqApiException(-2, "歌单名称不能为空")
            if (clean.codePointCount(0, clean.length) > 20) throw QqApiException(-2, "歌单名称无效")
            val data = cgi(
                "music.musicasset.PlaylistBaseWrite",
                "AddPlaylist",
                JSONObject().apply { put("dirName", clean) },
                cred
            )
            val candidates = listOfNotNull(data, data.optJSONObject("dirinfo"), data.optJSONObject("info"))
            fun pick(vararg keys: String): String {
                for (src in candidates) {
                    val v = firstStr(src, *keys)
                    if (v.isNotBlank() && v != "null") return v
                }
                return ""
            }
            val id = pick("tid", "dirId", "dirid", "id")
            if (id.isBlank()) throw QqApiException(-3, "QQ 音乐未返回新歌单 ID")
            val dirId = pick("dirId", "dirid")
            if (dirId.isNotBlank()) ownedDirs[id] = dirId
            if (dirId.isBlank()) runCatching { userPlaylists(cred) }
            QqPlaylistItem(
                id = id,
                dirId = ownedDirs[id].orEmpty(),
                name = clean,
                cover = "",
                songCount = 0,
                owned = true,
            )
        }

    /** 向自建歌单添加 / 删除歌曲（op = "add" / "del"） */
    suspend fun editPlaylistTracks(
        cred: QqCredential,
        playlistId: String,
        op: String,
        songs: List<SongInfo>,
    ): Unit = withContext(Dispatchers.IO) {
        if (songs.isEmpty()) return@withContext
        val dirId = resolveOwnedDirId(cred, playlistId)
        val infos = JSONArray()
        for (song in songs) {
            val mid = midOfPath(song.filePath)
            val songId = song.mixsongid.takeIf { it > 0L } ?: resolveSongNumericId(cred, mid)
            if (songId <= 0L) throw QqApiException(-2, "无法识别歌曲 ID：${song.title}")
            infos.put(JSONObject().apply {
                put("songId", songId)
                // 参考客户端/仓库对普通歌曲统一发送 songType=0。
                put("songType", 0)
            })
        }
        val data = androidCgiWrite(
            "music.musicasset.PlaylistDetailWrite",
            if (op == "add") "AddSonglist" else "DelSonglist",
            JSONObject().apply {
                put("dirId", dirId)
                put("v_songInfo", infos)
            },
            cred
        )
        val retCode = firstLong(data, "retCode", "code").toInt()
        if (retCode != 0 && retCode != 80092) {
            throw QqApiException(retCode, "QQ 音乐未确认歌单变更")
        }
    }

    /** 删除自建歌单 */
    suspend fun deletePlaylist(cred: QqCredential, playlistId: String): Unit = withContext(Dispatchers.IO) {
        val dirId = resolveOwnedDirId(cred, playlistId)
        val data = cgi(
            "music.musicasset.PlaylistBaseWrite",
            "DelPlaylist",
            JSONObject().apply { put("dirId", dirId) },
            cred
        )
        val code = firstLong(data, "code", "retCode").toInt()
        if (code != 0) throw QqApiException(code, "QQ 音乐未确认删除歌单")
    }

    private fun readPlaylistDirInfo(cred: QqCredential, dirId: Long): JSONObject {
        val data = cgi(
            "music.srfDissInfo.aiDissInfo",
            "uniform_get_Dissinfo",
            JSONObject().apply {
                put("dirid", dirId)
                put("optype", 3)
                put("tag", 1)
                put("userinfo", 0)
                put("pic_dpi", 300)
            },
            cred,
        )
        return data.optJSONObject("dirinfo") ?: data
    }

    private fun playlistTagIds(dirInfo: JSONObject): List<String> {
        val tags = dirInfo.optJSONArray("tag") ?: return emptyList()
        val ids = ArrayList<String>(tags.length())
        for (i in 0 until tags.length()) {
            val row = tags.optJSONObject(i) ?: continue
            val id = firstStr(row, "id")
            if (id.isNotBlank()) ids += id
        }
        return ids
    }

    /** 重命名自建歌单：mask=95 会同时提交描述/封面/标签/展示开关，需先读取并在写后校验。 */
    suspend fun renamePlaylist(cred: QqCredential, playlistId: String, name: String): Unit =
        withContext(Dispatchers.IO) {
            val clean = name.trim()
            if (clean.isBlank()) throw QqApiException(-2, "歌单名称不能为空")
            if (clean.codePointCount(0, clean.length) > 20) throw QqApiException(-2, "歌单名称无效")
            val dirId = resolveOwnedDirId(cred, playlistId)
            val before = readPlaylistDirInfo(cred, dirId)
            val tagIds = playlistTagIds(before)
            val dirShow = firstLong(before, "dir_show").toInt().takeIf { it in 1..2 } ?: 1
            val data = cgi(
                "music.musicasset.PlaylistBaseWrite",
                "EditPlaylist",
                JSONObject().apply {
                    put("dirId", dirId)
                    put("mask", 95)
                    put("dirNewName", clean)
                    put("dirNewDesc", firstStr(before, "desc"))
                    put("dirNewPicUrl", firstStr(before, "picurl"))
                    put("dirNewPicUrl2", firstStr(before, "picurl2"))
                    put("dirNewtaglist", tagIds.joinToString(","))
                    put("dirShow", dirShow)
                },
                cred
            )
            val code = firstLong(data, "code", "retCode").toInt()
            if (code != 0) throw QqApiException(code, "QQ 音乐未确认重命名结果")
            val after = readPlaylistDirInfo(cred, dirId)
            val afterTagIds = playlistTagIds(after)
            val verified = firstStr(after, "title", "name") == clean &&
                firstStr(after, "desc") == firstStr(before, "desc") &&
                firstStr(after, "picurl") == firstStr(before, "picurl") &&
                firstStr(after, "picurl2") == firstStr(before, "picurl2") &&
                afterTagIds == tagIds &&
                firstLong(after, "dir_show").toInt() == dirShow
            if (!verified) throw QqApiException(-3, "QQ 音乐未确认歌单重命名结果，请刷新后重试")
        }

    // ==================== 歌曲解析 ====================

    fun parseSongArray(rows: JSONArray): List<SongInfo> {
        val result = ArrayList<SongInfo>(rows.length())
        for (i in 0 until rows.length()) {
            val obj = rows.optJSONObject(i) ?: continue
            parseSong(obj)?.let { result += it }
        }
        return result
    }

    fun parseSong(obj: JSONObject): SongInfo? {
        // 有些接口把歌曲包在 track / songInfo 里
        val song = obj.optJSONObject("track") ?: obj.optJSONObject("songInfo") ?: obj
        val mid = firstStr(song, "mid", "songmid", "songMid", "song_mid")
            .ifBlank { firstStr(obj, "mid", "songmid", "songMid", "song_mid") }
        if (mid.isBlank()) return null
        val file = song.optJSONObject("file")
        val mediaMid = firstStr(song, "strMediaMid", "media_mid", "mediaMid")
            .ifBlank { file?.optString("media_mid").orEmpty() }
            .ifBlank { mid }
        val title = firstStr(song, "name", "title", "songname").ifBlank { "未知歌曲" }
        val artist = run {
            val singers = song.optJSONArray("singer")
            if (singers != null && singers.length() > 0) {
                val names = ArrayList<String>()
                for (i in 0 until singers.length()) {
                    val s = singers.optJSONObject(i) ?: continue
                    firstStr(s, "name", "title").takeIf { it.isNotBlank() }?.let { names += it }
                }
                if (names.isNotEmpty()) names.joinToString("/") else ""
            } else ""
        }.ifBlank {
            firstStr(song, "singername", "singerName", "author")
        }.ifBlank { "未知艺术家" }
        val albumObj = song.optJSONObject("album")
        val albumMid = albumObj?.optString("mid").orEmpty().ifBlank { firstStr(song, "albummid", "albumMid", "album_mid") }
        val albumName = albumObj?.optString("name").orEmpty()
        val albumId = albumObj?.optLong("id", 0L) ?: 0L
        val interval = song.optLong("interval", 0L)
        val duration = when {
            interval > 0 -> interval * 1000L
            else -> {
                val d = song.optLong("duration", song.optLong("timelen", 0L))
                if (d in 1..10000) d * 1000L else d
            }
        }
        val cover = when {
            albumMid.isNotBlank() -> "https://y.qq.com/music/photo_new/T002R300x300M000$albumMid.jpg"
            else -> firstStr(song, "cover", "pic", "imgurl").replace("http://", "https://")
        }
        val path = buildString {
            append("tx://").append(mid)
            val params = ArrayList<String>()
            if (albumMid.isNotBlank()) params += "albummid=$albumMid"
            if (mediaMid.isNotBlank() && mediaMid != mid) params += "mediaMid=$mediaMid"
            if (params.isNotEmpty()) append("?").append(params.joinToString("&"))
        }
        val numericId = firstLong(song, "id", "songid", "songId").takeIf { it > 0L }
            ?: firstLong(obj, "id", "songid", "songId")
        return SongInfo(
            title = title,
            artist = artist,
            filePath = path,
            albumArtUri = cover.takeIf { it.isNotBlank() },
            duration = duration,
            albumId = albumId,
            // QQ 官方写入（喜欢/歌单）需要数字 songId，暂存到 mixsongid（QQ 播放/歌词不用这个字段）
            mixsongid = numericId,
        )
    }

    // ==================== JSON 小工具 ====================

    private fun firstStr(obj: JSONObject, vararg keys: String): String {
        for (k in keys) {
            val v = obj.optString(k, "")
            if (v.isNotBlank() && v != "null") return v
        }
        return ""
    }

    private fun firstLong(obj: JSONObject, vararg keys: String): Long {
        for (k in keys) {
            if (!obj.has(k) || obj.isNull(k)) continue
            val s = obj.optString(k, "")
            val n = s.toLongOrNull()
            if (n != null) return n
            val l = obj.optLong(k, 0L)
            if (l != 0L) return l
        }
        return 0L
    }

    private fun hash33(value: String, seed: Int = 0): Int {
        var hash = seed
        value.forEach { c -> hash = (hash shl 5) + hash + c.code }
        return hash and Int.MAX_VALUE
    }
}
