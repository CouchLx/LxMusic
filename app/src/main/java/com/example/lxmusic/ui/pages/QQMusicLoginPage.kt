package com.example.lxmusic.ui.pages
import com.example.lxmusic.ui.design.LxTextButton
import com.example.lxmusic.ui.design.LxButton

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.lxmusic.R
import com.example.lxmusic.data.qq.QqApiException
import com.example.lxmusic.data.qq.QqAuth
import com.example.lxmusic.data.qq.QqDirectClient
import com.example.lxmusic.data.qq.QqQrPoll
import com.example.lxmusic.ui.icons.LxIcons
import com.example.lxmusic.ui.theme.LxRadius
import com.example.lxmusic.ui.theme.LxSpacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val QqBrandGreen = Color(0xFF2ECB7B)

/**
 * QQ 音乐登录页（全屏覆盖层）：QQ 扫码为主，手机验证码兜底。
 * 登录态落在 QqAuth（prefs "qq_auth"），后续直连请求自动带 musickey。
 */
@Composable
fun QQMusicLoginPage(onBack: () -> Unit, onLoginSuccess: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    var qrBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var qrStatus by remember { mutableStateOf("正在获取二维码…") }
    var qrExpired by remember { mutableStateOf(false) }
    var qrRefreshTick by remember { mutableIntStateOf(0) }

    var showPhoneForm by remember { mutableStateOf(false) }
    var phone by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var codeSent by remember { mutableStateOf(false) }
    var countdown by remember { mutableIntStateOf(0) }

    fun onLoginDone(nickname: String) {
        val name = nickname.ifBlank { "QQ 音乐用户" }
        onLoginSuccess(name)
    }

    // 扫码登录流程：取二维码 → 轮询扫码状态
    LaunchedEffect(qrRefreshTick) {
        QqAuth.init(context)
        qrBitmap = null
        qrExpired = false
        qrStatus = "正在获取二维码…"
        errorMessage = null
        val key = runCatching { QqDirectClient.createQr() }
            .onFailure { android.util.Log.w("LxMusicQQ", "createQr failed: ${it.message}", it) }
            .getOrNull()
        if (key.isNullOrBlank()) {
            qrStatus = "获取二维码失败，请点「刷新二维码」重试"
            qrExpired = true
            return@LaunchedEffect
        }
        val bytes = QqDirectClient.qrImage(key)
        val bitmap = bytes?.let { runCatching { BitmapFactory.decodeByteArray(it, 0, it.size) }.getOrNull() }
            ?.asImageBitmap()
        if (bitmap == null) {
            qrStatus = "二维码生成失败，请刷新重试"
            qrExpired = true
            return@LaunchedEffect
        }
        qrBitmap = bitmap
        qrStatus = "请使用手机 QQ 扫一扫，扫描二维码并确认登录"
        while (true) {
            delay(2000)
            val poll = runCatching { QqDirectClient.pollQr(key) }
                .onFailure { android.util.Log.w("LxMusicQQ", "pollQr failed: ${it.message}", it) }
                .getOrNull() ?: continue
            when (poll) {
                QqQrPoll.Waiting -> qrStatus = "等待扫码…（请使用手机 QQ 扫一扫）"
                QqQrPoll.Scanned -> qrStatus = "已扫码，请在手机上确认登录"
                QqQrPoll.Expired -> {
                    qrStatus = "二维码已过期，请刷新"
                    qrExpired = true
                    break
                }
                QqQrPoll.Cancelled -> {
                    qrStatus = "已取消登录，请刷新二维码"
                    qrExpired = true
                    break
                }
                is QqQrPoll.Success -> {
                    qrStatus = "登录成功"
                    onLoginDone(poll.result.profile.nickname)
                    break
                }
            }
        }
    }

    LaunchedEffect(codeSent, countdown) {
        if (codeSent && countdown > 0) {
            delay(1000)
            countdown--
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(60.dp))

        Surface(
            modifier = Modifier.size(96.dp),
            shape = LxRadius.xxl,
            color = QqBrandGreen.copy(alpha = 0.14f)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Image(
                    painter = painterResource(R.drawable.ic_brand_qqmusic),
                    contentDescription = "QQ 音乐",
                    modifier = Modifier.size(56.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(LxSpacing.l))
        Text(
            text = "QQ 音乐",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(LxSpacing.xs))
        Text(
            text = "登录后使用私人漫游、歌单与每日推荐",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(28.dp))

        Surface(
            modifier = Modifier.size(220.dp),
            shape = LxRadius.lg,
            color = Color.White
        ) {
            Box(contentAlignment = Alignment.Center) {
                val bitmap = qrBitmap
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = "QQ 登录二维码",
                        modifier = Modifier.fillMaxSize().padding(10.dp),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
                }
            }
        }

        Spacer(modifier = Modifier.height(LxSpacing.m))
        Text(
            text = qrStatus,
            style = MaterialTheme.typography.bodyMedium,
            color = if (qrExpired) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
        )
        if (qrExpired) {
            LxTextButton(onClick = { qrRefreshTick++ }) {
                Icon(LxIcons.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("刷新二维码")
            }
        }

        Spacer(modifier = Modifier.height(LxSpacing.xl))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            HorizontalDivider(modifier = Modifier.weight(1f))
            Text(
                text = "或",
                modifier = Modifier.padding(horizontal = 12.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            HorizontalDivider(modifier = Modifier.weight(1f))
        }

        LxTextButton(onClick = { showPhoneForm = !showPhoneForm }) {
            Text(if (showPhoneForm) "收起验证码登录" else "使用手机验证码登录")
        }

        if (showPhoneForm) {
            Spacer(modifier = Modifier.height(LxSpacing.s))
            OutlinedTextField(
                value = phone,
                onValueChange = {
                    if (it.length <= 11 && it.all { c -> c.isDigit() }) {
                        phone = it
                        errorMessage = null
                    }
                },
                label = { Text("手机号") },
                placeholder = { Text("请输入 QQ 音乐绑定的手机号") },
                leadingIcon = { Icon(LxIcons.Person, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = LxRadius.md
            )
            Spacer(modifier = Modifier.height(LxSpacing.l))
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
                    leadingIcon = { Icon(LxIcons.Lock, contentDescription = null) },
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
                            val result = runCatching { QqDirectClient.sendPhoneCode(phone) }
                            isLoading = false
                            result.onSuccess {
                                codeSent = true
                                countdown = 60
                            }.onFailure { e ->
                                errorMessage = (e as? QqApiException)?.message ?: e.message ?: "发送验证码失败"
                            }
                        }
                    },
                    enabled = !isLoading && countdown == 0,
                    shape = LxRadius.md
                ) {
                    Text(if (countdown > 0) "${countdown}s" else "获取验证码")
                }
            }
        }

        errorMessage?.let {
            Spacer(modifier = Modifier.height(LxSpacing.m))
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Spacer(modifier = Modifier.height(LxSpacing.xxl))

        if (showPhoneForm) {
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
                        val result = runCatching { QqDirectClient.loginWithPhone(phone, code) }
                        isLoading = false
                        result.onSuccess { r ->
                            onLoginDone(r.profile.nickname)
                        }.onFailure { e ->
                            errorMessage = (e as? QqApiException)?.message ?: e.message ?: "登录失败"
                        }
                    }
                },
                enabled = !isLoading,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = LxRadius.pill
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text("登录")
            }
        }

        Spacer(modifier = Modifier.height(LxSpacing.xl))
        LxTextButton(onClick = onBack) { Text("返回") }
        Spacer(modifier = Modifier.height(40.dp))
    }
}
