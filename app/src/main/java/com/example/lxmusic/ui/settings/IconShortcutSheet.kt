package com.example.lxmusic.ui.settings

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.RectF
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.lxmusic.R
import com.example.lxmusic.appicon.LauncherIconManager
import com.example.lxmusic.appicon.PictureShortcutManager
import com.example.lxmusic.appicon.PinRequest
import com.example.lxmusic.ui.design.LxTheme
import com.example.lxmusic.ui.icons.LxIcons
import com.example.lxmusic.ui.theme.LxRadius
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

/**
 * 图片快捷方式面板（对齐 dsh-go 的 IconShortcutSheet）：
 * 选一张图片 → 在系统图标形状的裁剪井里拖动/双指缩放 → 起名 → 添加到桌面（系统弹窗确认）。
 *
 * 系统不允许把桌面图标换成任意图片（桌面图标只能是固定资源），这里固定一个打开应用的
 * 桌面快捷方式作为替代；部分桌面会在快捷方式角上加一个小标。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun IconShortcutSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val colors = LxTheme.colors
    val density = LocalDensity.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val defaultName = stringResource(R.string.app_name)

    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var fill by remember { mutableIntStateOf(Color.White.toArgb()) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    var name by remember { mutableStateOf(defaultName) }
    var busy by remember { mutableStateOf(false) }
    var asked by remember { mutableStateOf(false) }
    var wellPx by remember { mutableFloatStateOf(0f) }
    var mask by remember { mutableStateOf<FloatArray?>(null) }

    LaunchedEffect(Unit) {
        mask = withContext(Dispatchers.IO) { runCatching { LauncherIconManager.state(context).mask }.getOrNull() }
    }

    // 桌面固定成功（部分桌面会发这个广播）
    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                Toast.makeText(appContext, "已添加到桌面", Toast.LENGTH_SHORT).show()
                onDismiss()
            }
        }
        val filter = IntentFilter(PictureShortcutManager.ACTION_PINNED)
        runCatching {
            if (Build.VERSION.SDK_INT >= 33) {
                appContext.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                appContext.registerReceiver(receiver, filter)
            }
        }
        onDispose { runCatching { appContext.unregisterReceiver(receiver) } }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                busy = true
                val bmp = withContext(Dispatchers.IO) {
                    com.example.lxmusic.ui.components.wallpaper.decodeBitmapWithRotation(
                        appContext, uri, PictureShortcutManager.DECODE_MAX_SIDE,
                    )
                }
                busy = false
                if (bmp == null) {
                    Toast.makeText(appContext, "无法识别这张图片", Toast.LENGTH_SHORT).show()
                } else {
                    // 旧 bitmap 交给 GC，不立即 recycle（Compose 可能仍在绘制上一帧）
                    bitmap = bmp
                    fill = PictureShortcutManager.edgeFillColor(bmp)
                    zoom = 1f
                    offset = androidx.compose.ui.geometry.Offset.Zero
                    asked = false
                }
            }
        }
    }

    val pick: () -> Unit = {
        if (!busy) {
            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
    }

    val add: () -> Unit = add@{
        val bmp = bitmap ?: return@add
        if (busy) return@add
        busy = true
        asked = false
        scope.launch {
            val png = withContext(Dispatchers.Default) {
                val well = if (wellPx > 0f) wellPx else 1f
                val bw = bmp.width.toFloat()
                val bh = bmp.height.toFloat()
                val s0 = max(well / bw, well / bh)
                val unit = 1f / s0
                val cropSide = (well / zoom) * unit
                val left = bw / 2f + (-well / 2f - offset.x) / zoom * unit
                val top = bh / 2f + (-well / 2f - offset.y) / zoom * unit
                val crop = RectF(left, top, left + cropSide, top + cropSide)
                PictureShortcutManager.buildShortcutBitmap(bmp, crop, fill)
            }
            val label = PictureShortcutManager.cleanLabel(name, defaultName)
            val result = withContext(Dispatchers.IO) { PictureShortcutManager.pin(appContext, label, png) }
            busy = false
            when (result) {
                PinRequest.ASKED -> asked = true
                PinRequest.UNSUPPORTED ->
                    Toast.makeText(appContext, "这个桌面不支持添加快捷方式", Toast.LENGTH_SHORT).show()
                PinRequest.FAILED ->
                    Toast.makeText(appContext, "没能添加，稍后再试", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val noteStyle = LxTheme.type.meta

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.canvas,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            // 标题栏
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "图片快捷方式",
                    style = LxTheme.type.body.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = LxIcons.Close,
                    contentDescription = "关闭",
                    tint = colors.iconMuted,
                    modifier = Modifier.size(22.dp),
                )
            }

            Spacer(Modifier.height(8.dp))

            // 裁剪井：按系统图标形状裁剪
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val wellDp = androidx.compose.ui.unit.min(216.dp, maxWidth)
                val wellSide = with(density) { wellDp.toPx() }
                Box(
                    modifier = Modifier
                        .size(wellDp)
                        .align(Alignment.Center)
                        .clip(MaskShape(mask))
                        .background(Color(fill))
                        .onSizeChanged { wellPx = it.width.toFloat() }
                        .pointerInput(bitmap, wellPx) {
                            val bmp = bitmap ?: return@pointerInput
                            detectTransformGestures { _, pan, zoomChange, _ ->
                                val bw = bmp.width.toFloat()
                                val bh = bmp.height.toFloat()
                                val s0 = max(wellSide / bw, wellSide / bh)
                                val dispW = bw * s0
                                val dispH = bh * s0
                                val newZoom = (zoom * zoomChange).coerceIn(1f, 6f)
                                val maxX = ((dispW * newZoom - wellSide) / 2f).coerceAtLeast(0f)
                                val maxY = ((dispH * newZoom - wellSide) / 2f).coerceAtLeast(0f)
                                zoom = newZoom
                                offset = androidx.compose.ui.geometry.Offset(
                                    (offset.x + pan.x).coerceIn(-maxX, maxX),
                                    (offset.y + pan.y).coerceIn(-maxY, maxY),
                                )
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    val bmp = bitmap
                    if (bmp == null) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            TextButton(onClick = pick, enabled = !busy) {
                                Icon(
                                    imageVector = LxIcons.Image,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("选择图片")
                            }
                        }
                    } else {
                        val bw = bmp.width.toFloat()
                        val bh = bmp.height.toFloat()
                        val s0 = max(wellSide / bw, wellSide / bh)
                        val dispWdp = with(density) { (bw * s0).toDp() }
                        val dispHdp = with(density) { (bh * s0).toDp() }
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "裁剪预览",
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier
                                .requiredSize(dispWdp, dispHdp)
                                .graphicsLayer {
                                    scaleX = zoom
                                    scaleY = zoom
                                    translationX = offset.x
                                    translationY = offset.y
                                },
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // 提示 / 换一张
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 36.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (bitmap != null) {
                    Text("拖动或双指缩放", style = noteStyle, color = colors.textTertiary)
                    Spacer(Modifier.width(4.dp))
                    TextButton(onClick = pick, enabled = !busy) { Text("换一张") }
                }
            }

            Spacer(Modifier.height(4.dp))

            OutlinedTextField(
                value = name,
                onValueChange = { value ->
                    name = if (value.codePointCount(0, value.length) <= 24) value
                    else value.substring(0, value.offsetByCodePoints(0, 24))
                },
                label = { Text("名称") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(12.dp))

            Text(
                text = "系统不允许把桌面图标换成任意图片，这里会另放一个打开 $defaultName 的快捷方式；部分桌面会在它的角上加一个小标",
                style = noteStyle,
                color = colors.textTertiary,
            )

            if (asked) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "在弹出的窗口里确认",
                    style = LxTheme.type.body,
                    color = colors.textPrimary,
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "没有弹窗？在系统设置里允许 $defaultName 创建桌面快捷方式",
                        style = noteStyle,
                        color = colors.textTertiary,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { PictureShortcutManager.openShortcutSettings(appContext) }) {
                        Text("去设置")
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = { add() },
                enabled = bitmap != null && !busy,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = LxRadius.md,
            ) {
                Text(if (busy) "处理中…" else "添加到桌面", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
