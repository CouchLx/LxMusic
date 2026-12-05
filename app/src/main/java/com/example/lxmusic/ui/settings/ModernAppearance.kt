package com.example.lxmusic.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lxmusic.ui.design.LxTheme
import com.example.lxmusic.ui.design.Oklch
import com.example.lxmusic.ui.design.PackMaterial
import com.example.lxmusic.ui.effect.LiquidGlassTokens
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import com.example.lxmusic.ui.theme.LxRadius
import com.example.lxmusic.ui.theme.LxSpacing

/**
 * 「现代化主题」专用的外观设置区（原生主题不受影响）。
 *
 * 结构对齐 dsh-Go 的外观页：
 *   预览（整块小程序示意）
 *   明暗（浅色 / 深色 / 跟随系统 三张迷你屏）
 *   配色（六色预设 + 自定义 + 色相滑杆 + 彩度档 + 跟随封面）
 *
 * 配色思路与 dsh-Go 一致：所有颜色由 OKLCH 生成，改色只改色相与彩度、不动明度，
 * 因此任何一套配色下的对比度与层次都一致。
 */
@Composable
internal fun ModernAppearanceSections(
    darkMode: String,
    onDarkModeChange: (String) -> Unit,
    seedHex: String,
    onSeedChange: (String) -> Unit,
    followCover: Boolean,
    onFollowCoverChange: (Boolean) -> Unit,
    onCustomClick: () -> Unit,
    modifier: Modifier = Modifier,
    animateColors: Boolean = true,
    onAnimateColorsChange: (Boolean) -> Unit = {},
) {
    LxTheme(colorScheme = MaterialTheme.colorScheme) {
        ModernAppearanceBody(
            darkMode = darkMode,
            onDarkModeChange = onDarkModeChange,
            seedHex = seedHex,
            onSeedChange = onSeedChange,
            followCover = followCover,
            onFollowCoverChange = onFollowCoverChange,
            onCustomClick = onCustomClick,
            modifier = modifier,
            animateColors = animateColors,
            onAnimateColorsChange = onAnimateColorsChange,
        )
    }
}

@Composable
private fun ModernAppearanceBody(
    darkMode: String,
    onDarkModeChange: (String) -> Unit,
    seedHex: String,
    onSeedChange: (String) -> Unit,
    followCover: Boolean,
    onFollowCoverChange: (Boolean) -> Unit,
    onCustomClick: () -> Unit,
    modifier: Modifier = Modifier,
    animateColors: Boolean = true,
    onAnimateColorsChange: (Boolean) -> Unit = {},
) {
    val colors = LxTheme.colors
    // 当前是否由主题包接管配色：选包后色盘收起，避免"包名和颜色对不上"
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val repo = remember { com.example.lxmusic.data.SettingsRepository.get(ctx) }
    val activePackName = remember(repo.themePackId, com.example.lxmusic.ui.design.ThemePackStore.revision) {
        repo.themePackId?.let { id ->
            com.example.lxmusic.ui.design.ThemePackStore.find(ctx, id)?.name
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // ---------------- 预览 ----------------
        ModernSectionLabel("预览")
        ModernCard {
            ThemePreview(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
            )
        }

        Spacer(Modifier.height(24.dp))

        // ---------------- 明暗 ----------------
        ModernSectionLabel("明暗")
        ModernCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DarkModeOption("light", "浅色", darkMode, onDarkModeChange, Modifier.weight(1f))
                DarkModeOption("dark", "深色", darkMode, onDarkModeChange, Modifier.weight(1f))
                DarkModeOption("auto", "跟随系统", darkMode, onDarkModeChange, Modifier.weight(1f))
            }
        }

        Spacer(Modifier.height(24.dp))

        // ---------------- 配色 ----------------
        ModernSectionLabel("配色")
        ModernCard {
            if (activePackName != null) {
                Text(
                    text = "当前配色来自主题包「${activePackName}」",
                    style = LxTheme.type.meta,
                    color = colors.textTertiary,
                )
                Spacer(Modifier.height(10.dp))
            }
            PalettePicker(
                seedHex = seedHex,
                onSeedChange = onSeedChange,
                onCustomClick = onCustomClick,
                packActive = activePackName != null,
            )

            Spacer(Modifier.height(14.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colors.hairline.copy(alpha = colors.hairline.alpha * 0.7f)),
            )
            Spacer(Modifier.height(6.dp))

            // 跟随封面
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(LxRadius.md)
                    .clickable { onFollowCoverChange(!followCover) }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(colors.accent),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "跟随封面取色",
                    style = LxTheme.type.body,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = followCover,
                    onCheckedChange = onFollowCoverChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = colors.accent,
                    ),
                )
            }

            // 颜色过渡动画（保留原有能力，只是换成同一套视觉）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(LxRadius.md)
                    .clickable { onAnimateColorsChange(!animateColors) }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(colors.textTertiary.copy(alpha = 0.5f)),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "颜色过渡动画",
                    style = LxTheme.type.body,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = animateColors,
                    onCheckedChange = onAnimateColorsChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = colors.accent,
                    ),
                )
            }
        }

        Spacer(Modifier.height(24.dp))
        ModernSectionLabel("主题包")
        ModernCard { ThemePackSection() }
    }
}

// ---------------------------------------------------------------------------
// 外壳
// ---------------------------------------------------------------------------

@Composable
private fun ModernSectionLabel(text: String) {
    Text(
        text = text,
        style = LxTheme.type.body.copy(fontSize = 15.sp),
        color = LxTheme.colors.textSecondary,
        modifier = Modifier.padding(start = 6.dp, bottom = 10.dp),
    )
}

@Composable
private fun ModernCard(content: @Composable () -> Unit) {
    val colors = LxTheme.colors
    val material = LiquidGlassTokens.material
    // 圆角跟随主题包的 cornerScale，材质决定"玻璃透视 / 纸面实心 / 纯平无影"
    val shape = LxTheme.shapes.container
    val base = if (colors.isDark) colors.surface else Color.White
    val fill: Brush = when (material) {
        PackMaterial.Glass -> Brush.verticalGradient(
            listOf(base.copy(alpha = 0.82f), base.copy(alpha = 0.58f))
        )
        PackMaterial.Paper -> Brush.verticalGradient(
            listOf(base.copy(alpha = 0.99f), base.copy(alpha = 0.96f))
        )
        PackMaterial.Flat -> Brush.verticalGradient(listOf(base, base))
    }
    val elevation = when (material) {
        PackMaterial.Glass -> 8.dp
        PackMaterial.Paper -> 3.dp
        PackMaterial.Flat -> 0.dp
    }
    val showBorder = material != PackMaterial.Flat
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (material == PackMaterial.Glass) 0.10f else 0.05f),
                spotColor = Color.Black.copy(alpha = if (material == PackMaterial.Glass) 0.10f else 0.05f),
            )
            .clip(shape)
            .background(fill)
            .then(
                if (showBorder) Modifier.border(
                    width = 1.dp,
                    color = colors.hairline.copy(alpha = if (material == PackMaterial.Glass) 0.45f else 0.9f),
                    shape = shape,
                ) else Modifier
            )
            .padding(LxSpacing.l),
    ) {
        content()
    }
}

// ---------------------------------------------------------------------------
// 预览：一块"小程序"，把主题色铺到标题、封面、列表、胶囊上
// ---------------------------------------------------------------------------

@Composable
private fun ThemePreview(modifier: Modifier = Modifier) {
    val c = LxTheme.colors
    val muted = c.textTertiary.copy(alpha = 0.35f)
    val faint = c.textTertiary.copy(alpha = 0.18f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (c.isDark) c.surfaceElevated else c.canvas)
            .border(1.dp, c.hairline.copy(alpha = c.hairline.alpha * 0.7f), RoundedCornerShape(18.dp))
            .padding(14.dp),
    ) {
        Column {
            // 顶栏
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .height(9.dp)
                        .width(64.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(muted),
                )
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(faint),
                )
                Spacer(Modifier.width(6.dp))
                Box(
                    Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(faint),
                )
            }

            Spacer(Modifier.height(12.dp))

            // 主打卡：封面 + 底部渐变 + 播放键
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(78.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                c.accent.copy(alpha = 0.85f),
                                c.accent.copy(alpha = 0.45f),
                            ),
                        ),
                    ),
            ) {
                Column(Modifier.align(Alignment.BottomStart).padding(10.dp)) {
                    Box(
                        Modifier
                            .height(7.dp)
                            .width(70.dp)
                            .clip(LxRadius.xs)
                            .background(Color.White.copy(alpha = 0.92f)),
                    )
                    Spacer(Modifier.height(5.dp))
                    Box(
                        Modifier
                            .height(6.dp)
                            .width(46.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color.White.copy(alpha = 0.62f)),
                    )
                }
                Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 10.dp)
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(0.dp)
                            .clip(CircleShape),
                    )
                    Text("▶", color = Color.White, fontSize = 11.sp)
                }
            }

            Spacer(Modifier.height(12.dp))

            // 列表两行
            repeat(2) { index ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(vertical = 5.dp),
                ) {
                    Box(
                        Modifier
                            .size(28.dp)
                            .clip(LxRadius.sm)
                            .background(if (index == 0) c.accent.copy(alpha = 0.28f) else faint),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Box(
                            Modifier
                                .height(8.dp)
                                .fillMaxWidth(if (index == 0) 0.55f else 0.42f)
                                .clip(LxRadius.xs)
                                .background(muted),
                        )
                        Spacer(Modifier.height(5.dp))
                        Box(
                            Modifier
                                .height(6.dp)
                                .fillMaxWidth(0.25f)
                                .clip(RoundedCornerShape(3.dp))
                                .background(faint),
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // 底部胶囊：选中项用主题色
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .clip(RoundedCornerShape(17.dp))
                    .background(if (c.isDark) c.surface else Color.White)
                    .border(
                        0.5.dp,
                        c.hairline.copy(alpha = c.hairline.alpha * 0.6f),
                        RoundedCornerShape(17.dp),
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(faint),
                )
                Box(
                    Modifier
                        .height(8.dp)
                        .width(28.dp)
                        .clip(LxRadius.xs)
                        .background(c.accent.copy(alpha = 0.85f)),
                )
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(faint),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 明暗三张迷你屏
// ---------------------------------------------------------------------------

@Composable
private fun DarkModeOption(
    value: String,
    label: String,
    current: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LxTheme.colors.accent
    val selected = current == value

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable { onChange(value) }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .border(
                    width = if (selected) 2.dp else 0.dp,
                    color = if (selected) accent else Color.Transparent,
                    shape = LxRadius.lg,
                )
                .padding(3.dp),
        ) {
            MiniScreen(mode = value)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = label,
            style = LxTheme.type.meta,
            color = if (selected) accent else LxTheme.colors.textSecondary,
        )
    }
}

@Composable
private fun MiniScreen(mode: String) {
    val lightBg = Color(0xFFFBF8F6)
    val darkBg = Color(0xFF241F1E)
    val isDark = mode == "dark"

    Box(
        modifier = Modifier
            .width(88.dp)
            .height(118.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (isDark) darkBg else lightBg),
    ) {
        if (mode == "auto") {
            Box(
                Modifier
                    .fillMaxWidth(0.55f)
                    .fillMaxHeight()
                    .align(Alignment.CenterEnd)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, darkBg, darkBg),
                        ),
                    ),
            )
        }
        MiniScreenContent(isDark = isDark, followSystem = mode == "auto")
    }
}

private fun Modifier.fillMaxHeight(): Modifier = this.then(Modifier.fillMaxHeight())

@Composable
private fun MiniScreenContent(isDark: Boolean, followSystem: Boolean) {
    val line = if (isDark) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.14f)
    val lineSoft = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f)
    val accent = LxTheme.colors.accent

    Column(modifier = Modifier.padding(10.dp)) {
        Box(
            Modifier
                .height(5.dp)
                .width(26.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(lineSoft),
        )
        Spacer(Modifier.height(9.dp))
        Box(
            Modifier
                .height(6.dp)
                .fillMaxWidth(0.62f)
                .clip(RoundedCornerShape(3.dp))
                .background(line),
        )
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .height(6.dp)
                .fillMaxWidth(0.48f)
                .clip(RoundedCornerShape(3.dp))
                .background(lineSoft),
        )
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .height(6.dp)
                .fillMaxWidth(0.55f)
                .clip(RoundedCornerShape(3.dp))
                .background(lineSoft),
        )

        Spacer(Modifier.weight(1f))

        Row(
            Modifier
                .fillMaxWidth()
                .height(18.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.width(6.dp))
            Box(
                Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = if (followSystem) 0.9f else 1f)),
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 配色
// ---------------------------------------------------------------------------

internal data class LxColorPreset(
    val name: String,
    val hue: Float,
    val chroma: Float,
    val lightness: Float = 0.52f,
)

internal val lxColorPresets = listOf(
    LxColorPreset("雾蓝", 266f, 0.105f),
    LxColorPreset("黛青", 238f, 0.088f),
    LxColorPreset("暮紫", 295f, 0.082f),
    LxColorPreset("松石", 190f, 0.068f),
    LxColorPreset("琥珀", 75f, 0.078f),
    LxColorPreset("石墨", 262f, 0.020f, lightness = 0.30f),
)

internal val chromaSteps = listOf(0.03f, 0.055f, 0.08f, 0.105f, 0.13f, 0.16f)

@Composable
private fun PalettePicker(
    seedHex: String,
    onSeedChange: (String) -> Unit,
    onCustomClick: () -> Unit,
    packActive: Boolean = false,
) {
    val current = remember(seedHex) {
        runCatching { Oklch.fromHex(seedHex) }.getOrNull()
    }

    val matchedPreset = lxColorPresets.firstOrNull { preset ->
        current != null &&
            kotlin.math.abs(current.third - preset.hue) < 6f &&
            kotlin.math.abs(current.second - preset.chroma) < 0.014f
    }

    // 选中预设色或由主题包接管时收起"自定义"，只有点自定义（或拖动滑杆后）才展开
    var customOpen by remember(seedHex, packActive) { mutableStateOf(!packActive && matchedPreset == null) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        lxColorPresets.forEach { preset ->
            val color = Oklch.toColor(preset.lightness, preset.chroma, preset.hue)
            PresetDot(color = color, selected = matchedPreset == preset) {
                onSeedChange(Oklch.toHex(preset.lightness, preset.chroma, preset.hue))
            }
        }
        CustomDot(selected = customOpen, onClick = { customOpen = true })
    }

    if (customOpen) {
        Spacer(Modifier.height(16.dp))

        val hue = current?.third ?: 266f
        HueSlider(
            hue = hue,
            baseChroma = (current?.second ?: 0.105f).coerceIn(0.03f, 0.16f),
            baseLightness = if (current == null) 0.52f else current.first,
            onHueChange = { newHue ->
                onSeedChange(Oklch.toHex(0.52f, (current?.second ?: 0.105f).coerceIn(0.03f, 0.16f), newHue))
            },
        )

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val currentChroma = current?.second ?: 0.105f
            chromaSteps.forEach { c ->
                val selected = kotlin.math.abs(currentChroma - c) < 0.012f
                val color = Oklch.toColor(0.52f, c, hue)
                ChromaDot(color = color, selected = selected) {
                    onSeedChange(Oklch.toHex(0.52f, c, hue))
                }
            }
        }
    }
}

@Composable
private fun PresetDot(color: Color, selected: Boolean, onClick: () -> Unit) {
    val accent = LxTheme.colors.accent
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .then(
                if (selected) {
                    Modifier.border(2.dp, accent, CircleShape)
                } else {
                    Modifier
                },
            )
            .padding(if (selected) 4.dp else 1.dp)
            .clip(CircleShape)
            .background(color)
            .clickable(onClick = onClick),
    )
}

@Composable
private fun CustomDot(selected: Boolean, onClick: () -> Unit) {
    val colors = LxTheme.colors
    val spectrum = remember {
        (0..12).map { i -> Oklch.toColor(0.58f, 0.14f, i * 30f) }
    }
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .then(if (selected) Modifier.border(2.dp, colors.accent, CircleShape) else Modifier)
            .clickable(onClick = onClick),
    ) {
        Canvas(modifier = Modifier.size(38.dp)) {
            drawCircle(
                brush = Brush.sweepGradient(spectrum),
                radius = size.minDimension / 2f - 2.dp.toPx(),
                style = Stroke(width = 4.dp.toPx()),
            )
            drawCircle(
                color = colors.surface,
                radius = size.minDimension / 2f - 7.dp.toPx(),
            )
        }
    }
}

@Composable
private fun ChromaDot(color: Color, selected: Boolean, onClick: () -> Unit) {
    val accent = LxTheme.colors.accent
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .then(
                if (selected) Modifier.border(2.dp, accent, CircleShape) else Modifier,
            )
            .padding(if (selected) 4.dp else 1.dp)
            .clip(CircleShape)
            .background(color)
            .clickable(onClick = onClick),
    )
}

@Composable
internal fun HueSlider(
    hue: Float,
    baseChroma: Float,
    baseLightness: Float,
    onHueChange: (Float) -> Unit,
    ) {
    val spectrum = remember {
        (0..24).map { i -> Oklch.toColor(0.55f, 0.13f, i * 15f) }
    }
    val thumbSize = 26.dp

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp),
    ) {
        val usable = (maxWidth - thumbSize).coerceAtLeast(1.dp)
        val fraction = ((hue % 360f) + 360f).let { it % 360f } / 360f
        val currentColor = Oklch.toColor(baseLightness, baseChroma, hue)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .align(Alignment.CenterStart)
                .clip(RoundedCornerShape(6.dp))
                .background(Brush.horizontalGradient(spectrum))
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        if (size.width > 0) {
                            onHueChange((offset.x / size.width * 360f).coerceIn(0f, 359.9f))
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, _ ->
                        if (size.width > 0) {
                            onHueChange((change.position.x / size.width * 360f).coerceIn(0f, 359.9f))
                        }
                    }
                },
        )

        // 左端的当前色小点
        Box(
            modifier = Modifier
                .size(8.dp)
                .align(Alignment.CenterStart)
                .offset(x = 6.dp)
                .clip(CircleShape)
                .background(currentColor),
        )

        // 滑块
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = usable * fraction)
                .size(thumbSize)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(currentColor),
            )
        }
    }
}

// ---------------------------------------------------------------------------