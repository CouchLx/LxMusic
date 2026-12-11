package com.example.lxmusic

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * 激活状态的 UI 可观察版本：MainActivity 用它决定「未激活精简界面 / 激活完整界面」。
 * 由 VipConfigManager 在启动恢复、激活成功、解绑时更新。
 */
object ActivationState {
    var canUseVip by mutableStateOf(false)
        private set

    private val mainHandler = Handler(Looper.getMainLooper())

    fun update(value: Boolean) {
        // activate / refreshToken 在 IO 线程完成，Compose 状态必须在主线程写入
        if (Looper.myLooper() == Looper.getMainLooper()) {
            canUseVip = value
        } else {
            mainHandler.post { canUseVip = value }
        }
    }
}

/**
 * VIP 配置管理器
 *
 * 功能：
 * 1. 激活码验证与设备绑定
 * 2. 自动从服务器拉取最新 VIP token
 * 3. 防止二次传播（设备绑定）
 */
object VipConfigManager {

    private const val PREFS_NAME = "vip_config"
    private const val KEY_ACTIVATED = "vip_activated"
    private const val KEY_ACTIVATE_CODE = "activate_code"
    private const val KEY_DEVICE_ID = "bound_device_id"
    private const val KEY_VIP_TOKEN = "vip_token"
    private const val KEY_VIP_USERID = "vip_userid"
    private const val KEY_LAST_REFRESH = "last_refresh_time"
    private const val KEY_REFRESH_INTERVAL = "refresh_interval_ms"
    private const val KEY_AUTO_UPDATE_ENABLED = "auto_update_enabled"

    // 设备身份单独放一个 prefs：clearActivation() 清的是 vip_config，
    // 身份不能跟着被清，否则「解绑 → 重新激活」会被服务端当成换机。
    private const val PREFS_IDENTITY = "vip_device_identity"
    private const val KEY_IDENTITY_ACTIVE = "active_device_id"
    private const val KEY_IDENTITY_STABLE = "stable_device_id"
    private const val KEY_IDENTITY_FALLBACK_UUID = "fallback_uuid"

    private const val TAG = "LxMusic"
    private const val DEVICE_ID_LENGTH = 32
    private const val MAX_ACTIVATE_ATTEMPTS = 3
    private const val RATE_LIMIT_BACKOFF_MS = 60_000L

    // 默认刷新间隔：1天
    private const val DEFAULT_REFRESH_INTERVAL = 24 * 60 * 60 * 1000L

    // getDeviceId 首次会写 prefs，多线程同时调用要串行化
    private val deviceIdLock = Any()

    // 激活状态
    data class VipStatus(
        val isActivated: Boolean,
        val isDeviceBound: Boolean,
        val canUseVip: Boolean,
        val lastRefreshTime: Long,
        val activateCode: String?,
        val message: String = ""
    )

    /**
     * 获取设备唯一标识（用于绑定）
     *
     * 取值优先级（核心目标：老用户升级/重装都不能变号）：
     * 1. 已绑定号 —— 上次激活成功时服务端登记的就是它，老用户永远走这条；
     * 2. 上次解析出来的号 —— 解绑（clearActivation 会清 vip_config）之后仍然保持不变；
     * 3. 全新安装 —— `SHA-256(ANDROID_ID + "|" + 包名)` 前 32 位，算完立刻落盘。
     *
     * ANDROID_ID 拿不到、或是旧设备缺陷值 9774d56d682e549c 时，回退到本地持久化的随机 UUID。
     */
    fun getDeviceId(context: Context): String = synchronized(deviceIdLock) {
        val identity = identityPrefs(context)

        // 1) 服务端登记过的绑定号最权威
        val bound = getPrefs(context).getString(KEY_DEVICE_ID, null)
        if (!bound.isNullOrBlank()) {
            if (identity.getString(KEY_IDENTITY_ACTIVE, null) != bound) {
                identity.edit().putString(KEY_IDENTITY_ACTIVE, bound).apply()
            }
            return bound
        }

        // 2) 解绑后沿用上次解析结果，避免被当成换机
        identity.getString(KEY_IDENTITY_ACTIVE, null)?.takeIf { it.isNotBlank() }?.let { return it }

        // 3) 全新安装：算新算法并落盘（KEY_IDENTITY_STABLE 留作未来恢复用）
        val generated = computeStableDeviceId(context, identity)
        identity.edit()
            .putString(KEY_IDENTITY_ACTIVE, generated)
            .putString(KEY_IDENTITY_STABLE, generated)
            .apply()
        Log.i(TAG, "已生成稳定设备号: $generated")
        return generated
    }

    /** 新算法：SHA-256(ANDROID_ID + "|" + packageName).substring(0, 32)，重装/升级都不变 */
    private fun computeStableDeviceId(context: Context, identity: SharedPreferences): String {
        val androidId = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull()

        val idPart = if (isReliableAndroidId(androidId)) {
            androidId!!
        } else {
            Log.w(TAG, "ANDROID_ID 不可用（${androidId ?: "null"}），回退到本地持久化 UUID")
            persistedFallbackUuid(identity)
        }
        return buildStableDeviceId(idPart, context.packageName)
    }

    /** 纯函数版本，抽出来便于单元测试：SHA-256(标识 + "|" + 包名) 前 32 位 */
    internal fun buildStableDeviceId(idPart: String, packageName: String): String =
        sha256Hex("$idPart|$packageName").take(DEVICE_ID_LENGTH)

    /** 部分旧设备/模拟器会返回空值或固定缺陷值，这类值不能当设备标识 */
    private fun isReliableAndroidId(value: String?): Boolean =
        !value.isNullOrBlank() && value != "9774d56d682e549c" && value != "unknown"

    private fun persistedFallbackUuid(identity: SharedPreferences): String {
        identity.getString(KEY_IDENTITY_FALLBACK_UUID, null)?.takeIf { it.isNotBlank() }?.let { return it }
        val created = java.util.UUID.randomUUID().toString()
        identity.edit().putString(KEY_IDENTITY_FALLBACK_UUID, created).apply()
        return created
    }

    private fun sha256Hex(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun identityPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_IDENTITY, Context.MODE_PRIVATE)
    }

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    /**
     * 激活接口地址：配置了 BFF 时走 BFF 代理（api/vip 前缀），
     * 这样 3000 端口可以彻底收回内网，客户端只暴露 BFF 一个入口。
     */
    private fun vipEndpoint(path: String): String {
        val bff = KuGouApi.bffUrl.trim()
        return if (bff.isNotEmpty()) {
            bff.trimEnd('/') + "/api/" + path
        } else {
            KuGouApi.baseUrl.trimEnd('/') + "/" + path
        }
    }

    private fun enc(value: String): String = java.net.URLEncoder.encode(value, "UTF-8")

    /** 同步激活凭证到 BFF 客户端（api 请求头校验用），并更新在线访问开关 */
    private fun syncBffCredential(code: String?, deviceId: String?) {
        BffApi.vipCode = code ?: ""
        BffApi.vipDevice = deviceId ?: ""
        BffApi.onlineAllowed = !code.isNullOrBlank()
    }

    /**
     * 获取当前 VIP 状态
     */
    fun getStatus(context: Context): VipStatus {
        val prefs = getPrefs(context)
        val isActivated = prefs.getBoolean(KEY_ACTIVATED, false)
        val boundDeviceId = prefs.getString(KEY_DEVICE_ID, null)
        val currentDeviceId = getDeviceId(context)
        val isDeviceBound = boundDeviceId == currentDeviceId
        val lastRefresh = prefs.getLong(KEY_LAST_REFRESH, 0)
        val code = prefs.getString(KEY_ACTIVATE_CODE, null)

        val canUse = isActivated && isDeviceBound
        val message = when {
            !isActivated -> "未激活，请输入激活码"
            !isDeviceBound -> "设备未授权，请在原设备上使用或联系管理员"
            else -> "VIP 服务正常"
        }

        return VipStatus(isActivated, isDeviceBound, canUse, lastRefresh, code, message)
    }

    /**
     * 使用激活码激活 VIP
     * @return 成功返回 true，失败返回 false 并可通过 getStatus 查看原因
     */
    suspend fun activate(context: Context, code: String): Result<String> = withContext(Dispatchers.IO) {
        val deviceId = getDeviceId(context)
        var attempt = 0
        var transientRetries = 2
        var rateLimitRetries = 1
        var lastMessage = "激活失败，请检查激活码"

        while (attempt < MAX_ACTIVATE_ATTEMPTS) {
            attempt++
            val outcome = requestActivate(deviceId, code)

            if (outcome.success) {
                // 保存激活信息
                getPrefs(context).edit().apply {
                    putBoolean(KEY_ACTIVATED, true)
                    putString(KEY_ACTIVATE_CODE, code)
                    putString(KEY_DEVICE_ID, deviceId)
                    putString(KEY_VIP_TOKEN, outcome.token)
                    putString(KEY_VIP_USERID, outcome.userid)
                    putLong(KEY_LAST_REFRESH, System.currentTimeMillis())
                    putLong(KEY_REFRESH_INTERVAL, outcome.refreshInterval)
                    putBoolean(KEY_AUTO_UPDATE_ENABLED, true)
                    apply()
                }

                // 立即应用到 KuGouApi
                applyVipToApi(outcome.token, outcome.userid)
                syncBffCredential(code, deviceId)
                ActivationState.update(true)
                if (outcome.message.isNotBlank() && outcome.message != "激活成功") {
                    Log.i(TAG, "激活成功，服务端提示：${outcome.message}")
                }
                return@withContext Result.success(outcome.message.ifBlank { "激活成功" })
            }

            lastMessage = outcome.message
            when (outcome.kind) {
                ActivateFailureKind.LIMIT -> {
                    // 30 天内换机次数用尽：重试不会成功，直接给可执行的提示
                    Log.w(TAG, "换机次数已用尽：$lastMessage")
                    return@withContext Result.failure(Exception("换机次数已用完，请联系客服"))
                }

                ActivateFailureKind.RATE_LIMIT -> {
                    if (rateLimitRetries <= 0 || attempt >= MAX_ACTIVATE_ATTEMPTS) {
                        return@withContext Result.failure(Exception("操作过于频繁，请稍后再试"))
                    }
                    rateLimitRetries--
                    Log.w(TAG, "激活被限流，${RATE_LIMIT_BACKOFF_MS / 1000} 秒后重试一次")
                    delay(RATE_LIMIT_BACKOFF_MS)
                }

                ActivateFailureKind.TRANSIENT -> {
                    if (transientRetries <= 0 || attempt >= MAX_ACTIVATE_ATTEMPTS) {
                        return@withContext Result.failure(Exception(lastMessage))
                    }
                    transientRetries--
                    delay(1_500L * attempt)
                }

                ActivateFailureKind.REJECTED, null -> {
                    // 激活码无效 / 已禁用 / 已绑其他设备：重试也不会变，不再循环
                    return@withContext Result.failure(Exception(lastMessage))
                }
            }
        }

        Result.failure(Exception(lastMessage))
    }

    /** 一次激活请求；不抛异常，失败都折成 ActivateOutcome，方便上层决定要不要重试 */
    private fun requestActivate(deviceId: String, code: String): ActivateOutcome {
        return try {
            val client = OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .build()

            val request = Request.Builder()
                .url(vipEndpoint("vip/activate") + "?code=${enc(code)}&device_id=$deviceId")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: ""
                Log.d(TAG, "activate response(${response.code}): $body")

                if (!response.isSuccessful) {
                    val kind = if (response.code >= 500 || response.code == 429) {
                        ActivateFailureKind.TRANSIENT
                    } else {
                        ActivateFailureKind.REJECTED
                    }
                    return ActivateOutcome(false, "服务器错误: ${response.code}", kind = kind)
                }

                val json = JSONObject(body)
                if (!json.optBoolean("success", false)) {
                    val message = json.optString("message", "未知错误")
                    return ActivateOutcome(false, message, kind = classifyActivateFailure(message))
                }

                // 服务端新增的换机字段：能读就读，缺字段也不影响老流程
                val migrated = json.optBoolean("migrated", false)
                val remaining = json.optInt("remaining_migrations", -1)
                if (migrated || remaining >= 0) {
                    Log.i(TAG, "激活结果含换机信息：migrated=$migrated, remaining=$remaining")
                }

                ActivateOutcome(
                    success = true,
                    message = json.optString("message", "激活成功"),
                    token = json.optString("token", ""),
                    userid = json.optString("userid", ""),
                    refreshInterval = json.optLong("refresh_interval", DEFAULT_REFRESH_INTERVAL)
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "激活请求异常", e)
            ActivateOutcome(false, "网络错误: ${e.message}", kind = ActivateFailureKind.TRANSIENT)
        }
    }

    /**
     * 失败分类：
     * - LIMIT：换机次数用尽（不重试）
     * - RATE_LIMIT：被限流（退避 60 秒重试一次）
     * - TRANSIENT：网络/5xx（最多重试 2 次）
     * - REJECTED：激活码本身不可用（不重试）
     */
    private fun classifyActivateFailure(message: String): ActivateFailureKind = when {
        message.contains("换机次数") || message.contains("上限") -> ActivateFailureKind.LIMIT
        message.contains("频繁") || message.contains("稍后再试") -> ActivateFailureKind.RATE_LIMIT
        else -> ActivateFailureKind.REJECTED
    }

    private enum class ActivateFailureKind { LIMIT, RATE_LIMIT, TRANSIENT, REJECTED }

    private data class ActivateOutcome(
        val success: Boolean,
        val message: String,
        val token: String = "",
        val userid: String = "",
        val refreshInterval: Long = DEFAULT_REFRESH_INTERVAL,
        val kind: ActivateFailureKind? = null
    )

    /**
     * 从服务器刷新 VIP token
     * @return 成功返回 true
     */
    suspend fun refreshToken(context: Context): Result<String> = withContext(Dispatchers.IO) {
        try {
            val prefs = getPrefs(context)
            val code = prefs.getString(KEY_ACTIVATE_CODE, null)
                ?: return@withContext Result.failure(Exception("未激活"))
            val deviceId = getDeviceId(context)

            val client = OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .build()

            val request = Request.Builder()
                .url(vipEndpoint("vip/config") + "?code=${enc(code)}&device_id=$deviceId")
                .get()
                .build()

            val response = client.newCall(request).execute()
            val body = response.body?.string() ?: ""
            Log.d("LxMusic", "refreshToken response: $body")

            if (!response.isSuccessful) {
                return@withContext Result.failure(Exception("服务器错误: ${response.code}"))
            }

            val json = JSONObject(body)
            val success = json.optBoolean("success", false)

            if (success) {
                val token = json.optString("token", "")
                val userid = json.optString("userid", "")

                if (token.isNotBlank() && userid.isNotBlank()) {
                    prefs.edit().apply {
                        putString(KEY_VIP_TOKEN, token)
                        putString(KEY_VIP_USERID, userid)
                        putLong(KEY_LAST_REFRESH, System.currentTimeMillis())
                        apply()
                    }
                    applyVipToApi(token, userid)
                    syncBffCredential(code, deviceId)
                    Result.success("Token 已更新")
                } else {
                    Result.failure(Exception("服务器返回数据无效"))
                }
            } else {
                val message = json.optString("message", "刷新失败")
                // 如果是设备不匹配，清除激活状态
                if (message.contains("设备") || message.contains("device")) {
                    clearActivation(context)
                }
                Result.failure(Exception(message))
            }
        } catch (e: Exception) {
            Log.e("LxMusic", "刷新 token 失败", e)
            Result.failure(Exception("网络错误: ${e.message}"))
        }
    }

    /**
     * 检查是否需要自动刷新
     */
    fun shouldAutoRefresh(context: Context): Boolean {
        val prefs = getPrefs(context)
        val isActivated = prefs.getBoolean(KEY_ACTIVATED, false)
        val autoUpdate = prefs.getBoolean(KEY_AUTO_UPDATE_ENABLED, true)
        if (!isActivated || !autoUpdate) return false

        val lastRefresh = prefs.getLong(KEY_LAST_REFRESH, 0)
        val interval = prefs.getLong(KEY_REFRESH_INTERVAL, DEFAULT_REFRESH_INTERVAL)
        return System.currentTimeMillis() - lastRefresh > interval
    }

    /**
     * 将保存的 VIP 配置应用到 KuGouApi
     */
    fun applySavedVipToApi(context: Context) {
        val prefs = getPrefs(context)
        val status = getStatus(context)
        ActivationState.update(status.canUseVip)
        if (!status.canUseVip) {
            // 未激活/设备不匹配：不携带任何激活凭证（BFF 会按 401 处理）
            syncBffCredential(null, null)
            return
        }

        val token = prefs.getString(KEY_VIP_TOKEN, "") ?: ""
        val userid = prefs.getString(KEY_VIP_USERID, "") ?: ""
        applyVipToApi(token, userid)
        syncBffCredential(prefs.getString(KEY_ACTIVATE_CODE, ""), prefs.getString(KEY_DEVICE_ID, ""))
    }

    private fun applyVipToApi(token: String, userid: String) {
        if (token.isNotBlank() && userid.isNotBlank()) {
            KuGouApi.ownerToken = token
            KuGouApi.ownerUserid = userid
            Log.d("LxMusic", "VIP token 已应用: userid=$userid")
        }
    }

    /**
     * 清除激活状态（退出/解绑）
     */
    fun clearActivation(context: Context) {
        getPrefs(context).edit().clear().apply()
        KuGouApi.ownerToken = ""
        KuGouApi.ownerUserid = ""
        syncBffCredential(null, null)
        // 解绑后清理在线缓存，避免首页/排行榜继续显示旧数据并反复“刷新失败”
        com.example.lxmusic.data.OnlineCacheCleaner.clearOnlineCaches(context)
        // 解绑后重新弹出「使用方式」选择（本地音乐 / 激活）
        context.getSharedPreferences("settings", Context.MODE_PRIVATE)
            .edit().remove("activation_prompt_version").apply()
        ActivationState.update(false)
        Log.d("LxMusic", "VIP 激活状态已清除")
    }

    /**
     * 设置是否启用自动更新
     */
    fun setAutoUpdateEnabled(context: Context, enabled: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_AUTO_UPDATE_ENABLED, enabled).apply()
    }

    /**
     * 获取是否启用自动更新
     */
    fun isAutoUpdateEnabled(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_AUTO_UPDATE_ENABLED, true)
    }
}
