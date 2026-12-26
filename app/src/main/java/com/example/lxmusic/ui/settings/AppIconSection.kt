package com.example.lxmusic.ui.settings

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.times
import com.example.lxmusic.R
import com.example.lxmusic.appicon.AppIconState
import com.example.lxmusic.appicon.LauncherIconManager
import com.example.lxmusic.appicon.LauncherIcons
import com.example.lxmusic.appicon.appIconOptions
import com.example.lxmusic.ui.design.LxTheme
import com.example.lxmusic.ui.icons.LxIcons
import com.example.lxmusic.ui.theme.LxRadius
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.min

/**
 * 桌面图标选择器（对齐 dsh-go 的 AppIconPicker）：
 * 一排 4 个图标，按这台手机桌面的真实遮罩裁剪（系统 iconMask 轮廓），
 * 选中的那个沿自身形状描一圈强调色，点击切换 activity-alias。
 */
@Composable
internal fun AppIconPicker(
    modifier: Modifier = Modifier,
    contentPadding: Dp = 0.dp,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = LxTheme.colors
    var state by remember { mutableStateOf(AppIconState(LauncherIcons.DEFAULT, null)) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        state = withContext(Dispatchers.IO) { LauncherIconManager.state(context) }
    }

    val select: (String) -> Unit = { id ->
        if (!busy && id != state.current) {
            busy = true
            val previous = state.current
            // 先乐观显示，再以真实结果收尾（对齐 dsh-go 的 AppIconController.select）
            state = state.copy(current = id)
            scope.launch {
                val now = withContext(Dispatchers.IO) { LauncherIconManager.select(context, id) }
                val real = now ?: withContext(Dispatchers.IO) {
                    runCatching { LauncherIconManager.current(context) }.getOrDefault(previous)
                }
                state = state.copy(current = real)
                busy = false
                Toast.makeText(
                    context,
                    if (real == id) "桌面图标已选择，回到桌面后更新" else "没能更换，稍后再试",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth().padding(contentPadding)) {
        val gap = 12.dp
        val ring = 2.dp
        val ringGap = 3.dp
        val column = (maxWidth - gap * (appIconOptions.size - 1)) / appIconOptions.size
        val iconSize = min(56.dp, column - 2 * (ring + ringGap))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.Top,
        ) {
            appIconOptions.forEach { option ->
                val selected = state.current == option.id
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(LxRadius.md)
                        .clickable { select(option.id) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier.size(iconSize + 2 * (ring + ringGap)),
                        contentAlignment = Alignment.Center,
                    ) {
                        AppIconPreview(
                            id = option.id,
                            size = iconSize,
                            mask = state.mask,
                        )
                        if (selected) {
                            Canvas(modifier = Modifier.matchParentSize()) {
                                val extent = size.minDimension
                                val ringSide = iconSize.toPx() + 2 * ringGap.toPx() + ring.toPx()
                                val inset = (extent - ringSide) / 2f
                                val path = launcherMaskPath(state.mask, ringSide)
                                translate(left = inset, top = inset) {
                                    drawPath(
                                        path = path,
                                        color = colors.accent,
                                        style = Stroke(width = ring.toPx()),
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = option.label,
                        style = LxTheme.type.label,
                        color = if (selected) colors.accent else colors.textSecondary,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** 单个图标预览：按系统遮罩裁剪，绘制真实的图标图层（108dp 图层放到可见 72dp 的方框里）。 */
@Composable
private fun AppIconPreview(
    id: String,
    size: Dp,
    mask: FloatArray?,
) {
    val shape = remember(mask) { MaskShape(mask) }
    val fallback = when (id) {
        LauncherIcons.DEEP -> Brush.linearGradient(listOf(Color(0xFF2C3D6C), Color(0xFF0C122D)))
        LauncherIcons.FROST -> Brush.linearGradient(listOf(Color(0xFFFCFDFF), Color(0xFFDDE5F8)))
        LauncherIcons.INK -> Brush.linearGradient(listOf(Color(0xFF2C2E34), Color(0xFF0D0E11)))
        else -> Brush.linearGradient(listOf(Color.White, Color.White))
    }
    val fgRes = when (id) {
        LauncherIcons.DEEP -> R.mipmap.ic_launcher_deep_foreground
        LauncherIcons.FROST -> R.mipmap.ic_launcher_frost_foreground
        LauncherIcons.INK -> R.mipmap.ic_launcher_ink_foreground
        else -> R.mipmap.ic_launcher_foreground
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(fallback),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(fgRes),
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.requiredSize(size * 1.5f),
        )
    }
}

/** 系统自适应图标遮罩的矢量形状：有轮廓用轮廓，没有就退回圆角方形。 */
internal class MaskShape(private val mask: FloatArray?) : Shape {
    override fun createOutline(size: androidx.compose.ui.geometry.Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val side = size.minDimension
        val path = launcherMaskPath(mask, side)
        // 非正方形时把路径居中
        val dx = (size.width - side) / 2f
        val dy = (size.height - side) / 2f
        if (dx != 0f || dy != 0f) {
            val matrix = androidx.compose.ui.graphics.Matrix()
            matrix.translate(dx, dy)
            path.transform(matrix)
        }
        return Outline.Generic(path)
    }
}

/** 把 0..1 的遮罩轮廓点映射到 [side] 见方的 Path；没有轮廓时用圆角方形（约 32% 圆角）。 */
internal fun launcherMaskPath(mask: FloatArray?, side: Float): Path {
    if (mask == null || mask.size < 6) {
        val radius = side * 0.32f
        return Path().apply {
            addRoundRect(
                RoundRect(
                    Rect(0f, 0f, side, side),
                    CornerRadius(radius, radius),
                )
            )
        }
    }
    val path = Path()
    path.moveTo(mask[0] * side, mask[1] * side)
    var i = 2
    while (i + 1 < mask.size) {
        path.lineTo(mask[i] * side, mask[i + 1] * side)
        i += 2
    }
    path.close()
    return path
}

/** 外观页里的一行「图片快捷方式」入口。 */
@Composable
internal fun IconShortcutRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LxTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(LxRadius.md)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = LxIcons.Image,
            contentDescription = null,
            tint = colors.iconMuted,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = "图片快捷方式",
                style = LxTheme.type.body,
                color = colors.textPrimary,
            )
            Text(
                text = "用自己的图片在桌面放一个入口",
                style = LxTheme.type.meta,
                color = colors.textTertiary,
            )
        }
        Icon(
            imageVector = LxIcons.ChevronRight,
            contentDescription = null,
            tint = colors.iconMuted,
            modifier = Modifier.size(18.dp),
        )
    }
}
