package com.example.lxmusic.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SettingsBrightness
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lxmusic.data.SettingsRepository
import com.example.lxmusic.ui.design.LxTheme
import com.example.lxmusic.ui.design.Oklch
import com.example.lxmusic.ui.design.PackMaterial
import com.example.lxmusic.ui.design.ThemePackStore
import com.example.lxmusic.ui.effect.LiquidGlassTokens
import com.example.lxmusic.ui.icons.LxIcons
import com.example.lxmusic.ui.theme.LxRadius
import com.example.lxmusic.ui.theme.LxSpacing
import kotlin.math.abs

/**
 * 「外观」页 —— 重新整理后的单一入口。
 *
 * 顺序按「用户最常改 → 最不常改」：
 *   1. 明暗（紧凑三选一，不再占三张预览图）
 *   2. 主题色（8 个克制主色 + 跟随封面 + 自定义）
 *   3. 背景壁纸（由外层通过 [wallpaperSection] 插槽传入）
 *   4. 桌面图标（4 套预设按系统遮罩预览 + 图片快捷方式）
 *   5. 界面风格（原生 / 现代化，紧凑两选一）
 *   6. 材质与底栏（折叠：卡片/底栏材质、底栏与播放页、颜色动画）
 *   7. 主题包与工坊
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
    paletteStyleLabel: String = "",
    onPaletteStyleClick: () -> Unit = {},
    skin: String = "modern",
    onSkinChange: (String) -> Unit = {},
    wallpaperSection: @Composable () -> Unit = {},
) {
    LxTheme(colorScheme = androidx.compose.material3.MaterialTheme.colorScheme) {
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
            paletteStyleLabel = paletteStyleLabel,
            onPaletteStyleClick = onPaletteStyleClick,
            skin = skin,
            onSkinChange = onSkinChange,
            wallpaperSection = wallpaperSection,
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
    paletteStyleLabel: String = "",
    onPaletteStyleClick: () -> Unit = {},
    skin: String = "modern",
    onSkinChange: (String) -> Unit = {},
    wallpaperSection: @Composable () -> Unit = {},
) {
    val colors = LxTheme.colors
    val isModern = skin == "modern"
    val ctx = LocalContext.current
    val repo = remember { SettingsRepository.get(ctx) }
    val activePack = remember(repo.themePackId, ThemePackStore.revision) {
        repo.themePackId?.let { id -> ThemePackStore.find(ctx, id) }
    }
    val activePackName = activePack?.name
    val cardOverride = repo.uiMaterial
    val chromeOverride = repo.chromeMaterial
    val packCardKey = activePack?.material?.key ?: PackMaterial.Glass.key
    val packChromeKey = (activePack?.chromeMaterial ?: activePack?.material)?.key ?: PackMaterial.Glass.key
    val effectiveCardKey = if (cardOverride.isNotBlank()) cardOverride else packCardKey
    val effectiveChromeKey = if (chromeOverride.isNotBlank()) chromeOverride else packChromeKey
    val isBuiltInPack = remember(activePack) {
        activePack != null && com.example.lxmusic.ui.design.LxThemePacks.all().any { it.id == activePack.id }
    }
    var studioRequest by remember { mutableStateOf(0) }
    var showShortcutSheet by remember { mutableStateOf(false) }
    var showLayoutSheet by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        // ---------------- 1. 明暗 ----------------
        ModernSectionLabel("明暗")
        ModernCard {
            SegmentedOptions(
                options = listOf(
                    Triple("light", "浅色", { LxIcons.LightMode }),
                    Triple("dark", "深色", { LxIcons.DarkMode }),
                    Triple("auto", "跟随系统", { Icons.Filled.SettingsBrightness }),
                ),
                selected = darkMode,
                onSelect = onDarkModeChange,
            )
            if (darkMode == "auto") {
                Spacer(Modifier.height(8.dp))
                val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
                Text(
                    text = "当前跟随系统 · 系统为${if (systemDark) "深色" else "浅色"}",
                    style = LxTheme.type.meta,
                    color = colors.textTertiary,
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        // ---------------- 2. 主题颜色 ----------------
        ModernSectionLabel("主题颜色")
        ModernCard {
            if (activePackName != null) {
                val packHint = if (isBuiltInPack) {
                    "当前主题包「$activePackName」· 修改颜色会另存为你的副本"
                } else {
                    "当前主题包「$activePackName」· 修改颜色会同步保存到该主题包"
                }
                Text(
                    text = packHint + if (followCover) " · 主色跟随封面" else "",
                    style = LxTheme.type.meta,
                    color = colors.textTertiary,
                )
                Spacer(Modifier.height(10.dp))
            }
            AccentPresetRow(seedHex = seedHex, onSeedChange = onSeedChange)
            Spacer(Modifier.height(10.dp))
            SectionDivider()

            SwitchRow(
                title = "跟随封面取色",
                subtitle = "用当前歌曲封面作为主色",
                checked = followCover,
                onCheckedChange = onFollowCoverChange,
                dotColor = colors.accent,
            )

            ModernValueRow(
                title = "自定义主色",
                value = "#" + seedHex.trimStart('#').uppercase(),
                onClick = onCustomClick,
            )

            SwitchRow(
                title = "颜色过渡动画",
                subtitle = "切换配色时平滑渐变",
                checked = animateColors,
                onCheckedChange = onAnimateColorsChange,
                dotColor = colors.textTertiary.copy(alpha = 0.5f),
            )
        }

        Spacer(Modifier.height(20.dp))

        // ---------------- 3. 背景与壁纸（外层插槽） ----------------
        ModernSectionLabel("背景与壁纸")
        wallpaperSection()

        Spacer(Modifier.height(20.dp))

        // ---------------- 4. 桌面图标 ----------------
        ModernSectionLabel("桌面图标")
        ModernCard {
            AppIconPicker(contentPadding = 2.dp)
            Spacer(Modifier.height(8.dp))
            SectionDivider()
            IconShortcutRow(onClick = { showShortcutSheet = true })
        }

        Spacer(Modifier.height(20.dp))

        // ---------------- 5. 页面布局（低频设备级设置收进底部面板） ----------------
        ModernSectionLabel("页面布局")
        ModernCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(LxRadius.md)
                    .clickable { showLayoutSheet = true }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "底栏与页面",
                        style = LxTheme.type.body,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "底栏形态、透明度、我的页样式",
                        style = LxTheme.type.meta,
                        color = colors.textTertiary,
                    )
                }
                Text(
                    text = (if (repo.floatingBottomBar) "悬浮胶囊" else "贴底导航") +
                        " · " + (if (repo.minePageStyle == "compact") "我的页横向" else "我的页居中"),
                    style = LxTheme.type.meta,
                    color = colors.textTertiary,
                    maxLines = 1,
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = LxIcons.ChevronRight,
                    contentDescription = null,
                    tint = colors.iconMuted,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        // ---------------- 6. 主题包与工坊 ----------------
        ModernSectionLabel("主题包与工坊")
        ModernCard {
            // ① 界面风格
            Text(
                text = "界面风格",
                style = LxTheme.type.body,
                color = colors.textPrimary,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(8.dp))
            SegmentedOptions(
                options = listOf(
                    Triple("dynamic", "原生", { LxIcons.Palette }),
                    Triple("modern", "现代化", { LxIcons.Window }),
                ),
                selected = if (isModern) "modern" else "dynamic",
                onSelect = onSkinChange,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "原生：M3 主题色块 + 贴底底栏；现代化：白卡 + 悬浮胶囊",
                style = LxTheme.type.meta,
                color = colors.textTertiary,
            )
            Text(
                text = "切换会同步套用该风格的底栏形态与毛玻璃默认值",
                style = LxTheme.type.meta,
                color = colors.textTertiary,
            )

            Spacer(Modifier.height(10.dp))
            SectionDivider()

            // ② 材质搭配（进入工坊材质组）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(LxRadius.md)
                    .clickable { studioRequest++ }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "材质搭配",
                        style = LxTheme.type.body,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = if (activePackName != null) {
                            "跟随主题包「$activePackName」· 修改会另存为你的主题包"
                        } else {
                            "未使用主题包 · 修改会创建主题包"
                        },
                        style = LxTheme.type.meta,
                        color = colors.textTertiary,
                    )
                    Text(
                        text = "卡片 ${PackMaterial.fromKey(effectiveCardKey).label} · 底栏 ${PackMaterial.fromKey(effectiveChromeKey).label}",
                        style = LxTheme.type.meta,
                        color = colors.textTertiary,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = LxIcons.ChevronRight,
                    contentDescription = null,
                    tint = colors.iconMuted,
                    modifier = Modifier.size(18.dp),
                )
            }
            SectionDivider()

            // ③ 主题包列表 + 打开工坊 / 导入
            ThemePackSection(
                openStudioRequest = studioRequest,
                openStudioGroupIndex = 1,
            )
        }
    }

    if (showShortcutSheet) {
        IconShortcutSheet(onDismiss = { showShortcutSheet = false })
    }
    if (showLayoutSheet) {
        AppearanceLayoutSheet(onDismiss = { showLayoutSheet = false })
    }
}

@Composable
private fun SectionDivider() {
    val colors = LxTheme.colors
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(colors.hairline.copy(alpha = colors.hairline.alpha * 0.7f)),
    )
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String = "",
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    dotColor: Color,
) {
    val colors = LxTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(LxRadius.md)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = LxTheme.type.body,
                color = colors.textPrimary,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = LxTheme.type.meta,
                    color = colors.textTertiary,
                )
            }
        }
        com.example.lxmusic.ui.design.LxSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

/**
 * 「标题 ——— 当前值 ›」一行：点整行触发，值用等宽感靠右显示。
 */
@Composable
private fun ModernValueRow(
    title: String,
    value: String,
    onClick: () -> Unit,
) {
    val colors = LxTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(LxRadius.md)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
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
            text = title,
            style = LxTheme.type.body,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = LxTheme.type.meta,
            color = colors.textTertiary,
            maxLines = 1,
        )
        Icon(
            imageVector = LxIcons.ChevronRight,
            contentDescription = null,
            tint = colors.iconMuted,
            modifier = Modifier.size(18.dp),
        )
    }
}

/**
 * 紧凑的分段选择（图标 + 文字，一排等宽）：
 * 取代原先占一大块的三张预览图，一屏内能看到更多设置区块。
 */
@Composable
private fun SegmentedOptions(
    options: List<Triple<String, String, @Composable () -> ImageVector>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    val colors = LxTheme.colors
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (id, label, icon) ->
            val isSelected = selected == id
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(shape)
                    .background(
                        if (isSelected) colors.accent.copy(alpha = 0.14f)
                        else colors.surfaceMuted
                    )
                    .border(
                        width = 1.dp,
                        color = if (isSelected) colors.accent else colors.hairline.copy(alpha = 0.6f),
                        shape = shape,
                    )
                    .clickable { onSelect(id) }
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = icon(),
                    contentDescription = null,
                    tint = if (isSelected) colors.accent else colors.textSecondary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = label,
                    style = LxTheme.type.label,
                    color = if (isSelected) colors.accent else colors.textSecondary,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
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
    val tokens = com.example.lxmusic.ui.theme.lxChromeTokens()
    com.example.lxmusic.ui.theme.LxGlassCard(
        shape = tokens.groupShape,
        modifier = Modifier.fillMaxWidth(),
        material = LiquidGlassTokens.cardMaterial,
    ) {
        Column(Modifier.padding(LxSpacing.l)) {
            content()
        }
    }
}

// ---------------------------------------------------------------------------
// 配色：一套克制的强调色预设（主界面唯一入口）
// ---------------------------------------------------------------------------

internal data class LxColorPreset(
    val name: String,
    val hue: Float,
    val chroma: Float,
    val lightness: Float = 0.52f,
)

/**
 * 8 个主色预设：全部是低-中彩度（≤0.105），在固定白灰背景上都能搭配。
 * 主题工坊的取色点也复用这张表，避免出现第二套预设。
 */
internal val lxColorPresets = listOf(
    LxColorPreset("雾蓝", 250f, 0.100f),
    LxColorPreset("靛青", 275f, 0.090f),
    LxColorPreset("松绿", 160f, 0.085f),
    LxColorPreset("森绿", 135f, 0.085f),
    LxColorPreset("琥珀", 75f, 0.085f, lightness = 0.54f),
    LxColorPreset("赤陶", 30f, 0.105f, lightness = 0.54f),
    LxColorPreset("莓红", 350f, 0.105f, lightness = 0.52f),
    LxColorPreset("石墨", 260f, 0.012f, lightness = 0.42f),
)

internal val chromaSteps = listOf(0.02f, 0.04f, 0.06f, 0.08f, 0.10f, 0.12f)

@Composable
private fun AccentPresetRow(
    seedHex: String,
    onSeedChange: (String) -> Unit,
) {
    val colors = LxTheme.colors
    val current = remember(seedHex) {
        runCatching { Oklch.fromHex(seedHex) }.getOrNull()
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        lxColorPresets.forEach { preset ->
            val matched = current != null &&
                abs(current.third - preset.hue) < 6f &&
                abs(current.second - preset.chroma) < 0.014f
            val color = Oklch.toColor(preset.lightness, preset.chroma, preset.hue)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(LxRadius.sm)
                    .clickable {
                        onSeedChange(Oklch.toHex(preset.lightness, preset.chroma, preset.hue))
                    },
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .then(
                            if (matched) Modifier.border(2.dp, colors.accent, CircleShape) else Modifier
                        )
                        .padding(if (matched) 5.dp else 4.dp)
                        .clip(CircleShape)
                        .background(color),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = preset.name,
                    style = LxTheme.type.label,
                    color = if (matched) colors.accent else colors.textTertiary,
                    maxLines = 1,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 色相滑杆（主题工坊复用）
// ---------------------------------------------------------------------------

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
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .pointerInput(thumbSize) {
                val thumbPx = with(density) { thumbSize.toPx() }
                fun update(x: Float) {
                    val usablePx = (size.width - thumbPx).coerceAtLeast(1f)
                    val clamped = (x - thumbPx / 2f).coerceIn(0f, usablePx)
                    onHueChange((clamped / usablePx * 360f).coerceIn(0f, 359.9f))
                }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var started = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                if (!started) {
                                    started = true
                                    update(down.position.x)
                                }
                                break
                            }
                            if (!started) {
                                if (change.isConsumed) break
                                val dx = abs(change.position.x - down.position.x)
                                val dy = abs(change.position.y - down.position.y)
                                val slop = viewConfiguration.touchSlop
                                if (dx > slop || dy > slop) {
                                    if (dx >= dy * 1.15f) {
                                        started = true
                                        change.consume()
                                        update(change.position.x)
                                    } else {
                                        break
                                    }
                                }
                            } else {
                                change.consume()
                                update(change.position.x)
                            }
                        }
                    } finally {
                    }
                }
            },
    ) {
        val usable = (maxWidth - thumbSize).coerceAtLeast(1.dp)
        val fraction = ((hue % 360f) + 360f).let { it % 360f } / 360f
        val currentColor = Oklch.toColor(baseLightness, baseChroma, hue)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .align(Alignment.CenterStart)
                .clip(com.example.lxmusic.ui.design.LxTheme.shapes.rounded(6.dp))
                .background(Brush.horizontalGradient(spectrum)),
        )

        Box(
            modifier = Modifier
                .size(8.dp)
                .align(Alignment.CenterStart)
                .offset(x = 6.dp)
                .clip(CircleShape)
                .background(currentColor),
        )

        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = usable * fraction)
                .size(thumbSize)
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
