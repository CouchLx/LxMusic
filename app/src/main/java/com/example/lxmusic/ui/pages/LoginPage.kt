package com.example.lxmusic.ui.pages
import com.example.lxmusic.ui.design.LxTextButton
import com.example.lxmusic.ui.design.LxButton

import com.example.lxmusic.ui.design.LxAlertDialog

import com.example.lxmusic.ui.icons.LxIcons

import android.content.Context
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lxmusic.ui.components.IOLoadingIndicator
import com.example.lxmusic.KuGouApi
import com.example.lxmusic.LoginTokenKeeper
import com.example.lxmusic.VipConfigManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.lxmusic.ui.theme.LxRadius
import com.example.lxmusic.ui.theme.LxSpacing

@Composable
fun LoginPage(onBack: () -> Unit, onLoginSuccess: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val authPrefs = remember { context.getSharedPreferences("auth", Context.MODE_PRIVATE) }

    var phone by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var codeSent by remember { mutableStateOf(false) }
    var countdown by remember { mutableIntStateOf(0) }

    // 扫码登录（收不到短信验证码时的备选；走酷狗二维码接口）
    var showQrDialog by remember { mutableStateOf(false) }
    var qrBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var qrStatus by remember { mutableStateOf("正在获取二维码…") }
    var qrExpired by remember { mutableStateOf(false) }
    var qrRefreshTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(showQrDialog, qrRefreshTick) {
        if (!showQrDialog) return@LaunchedEffect
        qrExpired = false
        qrBitmap = null
        qrStatus = "正在获取二维码…"
        val keyResp = runCatching { KuGouApi.service.getLoginQrKey() }.getOrNull()
        val key = keyResp?.data?.qrcode
        if (key.isNullOrBlank()) {
            qrStatus = "获取二维码失败，请点「刷新二维码」重试"
            return@LaunchedEffect
        }
        qrBitmap = decodeQrDataUri(keyResp?.data?.qrcode_img)
        qrStatus = "请使用酷狗音乐 App 扫码登录"
        while (true) {
            delay(2000)
            val resp = runCatching { KuGouApi.service.checkLoginQr(key) }.getOrNull() ?: continue
            when (resp.data?.status ?: 1) {
                0 -> {
                    qrStatus = "二维码已过期，请刷新"
                    qrExpired = true
                    break
                }
                2 -> qrStatus = "已扫码，请在手机上确认登录"
                4 -> {
                    val token = resp.data?.token
                    val userid = resp.data?.userid ?: 0L
                    if (!token.isNullOrBlank() && userid != 0L) {
                        persistLogin(
                            context = context,
                            authPrefs = authPrefs,
                            token = token,
                            userid = userid,
                            phone = "",
                            nicknameHint = resp.data?.nickname,
                            onLoginSuccess = onLoginSuccess
                        )
                        showQrDialog = false
                    } else {
                        qrStatus = "登录失败：服务器未返回凭证"
                    }
                    break
                }
                else -> qrStatus = "等待扫码…"
            }
        }
    }

    // 倒计时
    LaunchedEffect(codeSent, countdown) {
        if (codeSent && countdown > 0) {
            delay(1000)
            countdown--
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(80.dp))

        // Logo
        Surface(
            modifier = Modifier.size(100.dp),
            shape = LxRadius.xxl,
            color = com.example.lxmusic.ui.design.LxTheme.colors.accentSoft
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = LxIcons.MusicNote,
                    contentDescription = null,
                    modifier = Modifier.size(56.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        Spacer(modifier = Modifier.height(LxSpacing.l))

        Text(
            text = "Lx Music",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = "登录后享受更多功能",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(48.dp))

        // 手机号输入
        OutlinedTextField(
            value = phone,
            onValueChange = {
                if (it.length <= 11 && it.all { c -> c.isDigit() }) {
                    phone = it
                    errorMessage = null
                }
            },
            label = { Text("手机号") },
            placeholder = { Text("请输入手机号") },
            leadingIcon = {
                Icon(LxIcons.Person, contentDescription = null)
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = LxRadius.md
        )

        Spacer(modifier = Modifier.height(LxSpacing.l))

        // 验证码输入
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LxSpacing.m),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = code,
                onValueChange = {
                    if (it.length <= 6 && it.all { c -> c.isDigit() }) {
                        code = it
                        errorMessage = null
                    }
                },
                label = { Text("验证码") },
                placeholder = { Text("请输入验证码") },
                leadingIcon = {
                    Icon(LxIcons.Lock, contentDescription = null)
                },
                singleLine = true,
                modifier = Modifier.weight(1f),
                shape = LxRadius.md
            )

            LxButton(
                onClick = {
                    if (phone.length != 11) {
                        errorMessage = "请输入正确的手机号"
                        return@LxButton
                    }
                    scope.launch {
                        isLoading = true
                        errorMessage = null
                        try {
                            // 配置 BFF 后这条 Retrofit 请求会被拦截器改写为 BFF 的 /api/kg/captcha/sent，
                            // 且自动带设备 Cookie（验证码与设备会话绑定，不能走裸 OkHttp）
                            val response = KuGouApi.service.sendCaptcha(phone)
                            if (response.status == 1) {
                                codeSent = true
                                countdown = 60
                            } else {
                                errorMessage = response.data?.msg ?: "发送失败"
                            }
                        } catch (e: retrofit2.HttpException) {
                            val msg = parseKugouError(e)
                            Log.e("LxMusic", "发送验证码失败(HTTP ${e.code()}): $msg")
                            errorMessage = msg ?: "发送失败（HTTP ${e.code()}）"
                        } catch (e: Exception) {
                            errorMessage = "网络错误: ${e.message}"
                        } finally {
                            isLoading = false
                        }
                    }
                },
                enabled = !isLoading && (countdown == 0 || !codeSent),
                modifier = Modifier.height(56.dp),
                shape = LxRadius.md
            ) {
                Text(
                    text = if (countdown > 0) "${countdown}s" else if (codeSent) "重新发送" else "获取验证码"
                )
            }
        }

        // 错误信息
        if (errorMessage != null) {
            Spacer(modifier = Modifier.height(LxSpacing.s))
            Text(
                text = errorMessage!!,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }

        Spacer(modifier = Modifier.height(LxSpacing.xxxl))

        // 登录按钮
        LxButton(
            onClick = {
                if (phone.length != 11) {
                    errorMessage = "请输入正确的手机号"
                    return@LxButton
                }
                if (code.isBlank()) {
                    errorMessage = "请输入验证码"
                    return@LxButton
                }
                scope.launch {
                    isLoading = true
                    errorMessage = null
                    try {
                        val response = KuGouApi.service.loginWithPhone(phone, code)
                        Log.d("LxMusic", "登录响应: status=${response.status}, data=${response.data}")
                        if (response.status == 1 && response.data != null) {
                            val token = response.data.token
                            val userid = response.data.userid
                            Log.d("LxMusic", "登录成功: token=$token, userid=$userid")
                            // 保存基本登录信息
                            authPrefs.edit()
                                .putString("token", token)
                                .putString("nickname", response.data.nickname ?: "用户")
                                .putLong("userid", userid)
                                .putString("phone", phone)
                                .apply()
                            // 更新 API 认证信息
                            KuGouApi.token = token ?: ""
                            KuGouApi.userid = userid.toString()
                            // 登录即最新：记录续期时间，避免当天又触发 LoginTokenKeeper 保活刷新
                            LoginTokenKeeper.markFresh(context)
                            // 恢复本机的 VIP 借号凭据（ownerToken）：激活按设备绑定、与登录账号无关；
                            // 不恢复会导致"退出→登录其他账号"后取流退化为用当前账号 token（无会员则不能听）
                            VipConfigManager.applySavedVipToApi(context)
                            // 切换账号后清掉上一个账号的「喜欢」歌单缓存
                            KuGouApi.clearKugouLikeCache()
                            // 清除旧用户的个性化推荐缓存
                            val homePrefs = context.getSharedPreferences("home_cache", Context.MODE_PRIVATE)
                            homePrefs.edit()
                                .remove("daily_songs_json")
                                .remove("vip_songs_json")
                                .remove("history_songs_json")
                                .remove("style_songs_json")
                                .apply()
                            // 清除「我的」页歌单缓存（带账号标识），保证按当前登录账号重新拉取歌单
                            val minePrefs = context.getSharedPreferences("mine_state", Context.MODE_PRIVATE)
                            minePrefs.edit()
                                .remove("playlists_json")
                                .remove("playlists_json_uid")
                                .remove("last_load_auth")
                                .apply()
                            // 获取用户详情（头像等）
                            try {
                                val detailResp = KuGouApi.service.getUserDetail(token ?: "", userid)
                                Log.d("LxMusic", "用户详情响应: status=${detailResp.status}, pic=${detailResp.data?.pic}, nickname=${detailResp.data?.nickname}")
                                if (detailResp.status == 1 && detailResp.data != null) {
                                    authPrefs.edit()
                                        .putString("pic", detailResp.data.pic)
                                        .putString("nickname", detailResp.data.nickname ?: response.data.nickname ?: "用户")
                                        .apply()
                                }
                            } catch (e: Exception) {
                                Log.e("LxMusic", "获取用户详情失败", e)
                            }
                            onLoginSuccess(authPrefs.getString("nickname", "用户") ?: "用户")
                        } else {
                            Log.e("LxMusic", "登录失败: status=${response.status}, errcode=${response.errcode}")
                            errorMessage = "登录失败，请检查验证码"
                        }
                    } catch (e: retrofit2.HttpException) {
                        // 酷狗业务错误统一是 502 + JSON（如 {"status":0,"data":"验证码错误"}），把真实原因显示出来
                        val msg = parseKugouError(e)
                        Log.e("LxMusic", "登录失败(HTTP ${e.code()}): $msg")
                        errorMessage = msg ?: "登录失败（HTTP ${e.code()}）"
                    } catch (e: Exception) {
                        Log.e("LxMusic", "登录异常", e)
                        errorMessage = "网络错误: ${e.message}"
                    } finally {
                        isLoading = false
                    }
                }
            },
            enabled = !isLoading && phone.isNotBlank() && code.isNotBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = LxRadius.md
        ) {
            if (isLoading) {
                IOLoadingIndicator(
                    modifier = Modifier.size(24.dp),
                    color = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                Text("登录", fontSize = 16.sp)
            }
        }

        Spacer(modifier = Modifier.height(LxSpacing.s))

        // 收不到短信时的备选：扫码登录
        LxTextButton(onClick = { showQrDialog = true }) {
            Text("扫码登录（收不到验证码时使用）")
        }

        if (showQrDialog) {
            LxAlertDialog(
                onDismissRequest = { showQrDialog = false },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                title = { Text("扫码登录") },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val bmp = qrBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp,
                                contentDescription = "登录二维码",
                                modifier = Modifier.size(220.dp)
                            )
                        } else {
                            Box(
                                modifier = Modifier.size(220.dp),
                                contentAlignment = Alignment.Center
                            ) { IOLoadingIndicator(modifier = Modifier.size(32.dp)) }
                        }
                        Spacer(modifier = Modifier.height(LxSpacing.m))
                        Text(
                            text = qrStatus,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (qrExpired) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(LxSpacing.xs))
                        Text(
                            text = "用酷狗音乐 App 扫描二维码，并在手机上确认登录",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                confirmButton = {
                    if (qrExpired) {
                        LxTextButton(onClick = { qrRefreshTick++ }) { Text("刷新二维码") }
                    }
                },
                dismissButton = {
                    LxTextButton(onClick = { showQrDialog = false }) { Text("关闭") }
                }
            )
        }

        Spacer(modifier = Modifier.height(LxSpacing.xxl))

        // 返回按钮
        LxTextButton(onClick = onBack) {
            Text("返回")
        }

        val navBarHeight = remember {
            val resId = context.resources.getIdentifier("navigation_bar_height", "dimen", "android")
            if (resId > 0) context.resources.getDimensionPixelSize(resId) else 0
        }
        Spacer(modifier = Modifier.height(with(LocalDensity.current) { navBarHeight.toDp() }))
    }
}

/** 解析酷狗业务错误体（502 + {"status":0,"data":"验证码错误","error_code":20021}），返回可展示的原因 */
private fun parseKugouError(e: retrofit2.HttpException): String? = runCatching {
    val body = e.response()?.errorBody()?.string() ?: return@runCatching null
    val json = org.json.JSONObject(body)
    when (val data = json.opt("data")) {
        is String -> data.takeIf { it.isNotBlank() }
        is org.json.JSONObject -> data.optString("msg").takeIf { it.isNotBlank() }
            ?: data.optString("error").takeIf { it.isNotBlank() }
        else -> null
    } ?: json.optString("message").takeIf { it.isNotBlank() }
        ?: json.optString("errmsg").takeIf { it.isNotBlank() }
}.getOrNull()
/** 解码酷狗二维码（data:image/png;base64,...） */
private fun decodeQrDataUri(uri: String?): ImageBitmap? {
    return runCatching {
        val base64 = uri?.substringAfter("base64,", "") ?: return null
        if (base64.isBlank()) return null
        val bytes = android.util.Base64.decode(base64, android.util.Base64.DEFAULT)
        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }.getOrNull()
}

/** 登录成功后的统一落盘与刷新（手机号登录与扫码登录共用） */
private suspend fun persistLogin(
    context: Context,
    authPrefs: android.content.SharedPreferences,
    token: String,
    userid: Long,
    phone: String,
    nicknameHint: String?,
    onLoginSuccess: (String) -> Unit
) {
    authPrefs.edit()
        .putString("token", token)
        .putString("nickname", nicknameHint ?: "用户")
        .putLong("userid", userid)
        .apply()
    if (phone.isNotBlank()) authPrefs.edit().putString("phone", phone).apply()
    KuGouApi.token = token
    KuGouApi.userid = userid.toString()
    LoginTokenKeeper.markFresh(context)
    VipConfigManager.applySavedVipToApi(context)
    KuGouApi.clearKugouLikeCache()
    context.getSharedPreferences("home_cache", Context.MODE_PRIVATE).edit()
        .remove("daily_songs_json")
        .remove("vip_songs_json")
        .remove("history_songs_json")
        .remove("style_songs_json")
        .apply()
    context.getSharedPreferences("mine_state", Context.MODE_PRIVATE).edit()
        .remove("playlists_json")
        .remove("playlists_json_uid")
        .remove("last_load_auth")
        .apply()
    // 补用户详情（头像/昵称）；失败不阻断登录
    runCatching {
        val detail = KuGouApi.service.getUserDetail(token, userid)
        if (detail.status == 1 && detail.data != null) {
            authPrefs.edit()
                .putString("pic", detail.data.pic)
                .putString("nickname", detail.data.nickname ?: (nicknameHint ?: "用户"))
                .apply()
        }
    }
    onLoginSuccess(authPrefs.getString("nickname", "用户") ?: "用户")
}
