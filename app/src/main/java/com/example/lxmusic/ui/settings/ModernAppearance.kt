package com.example.lxmusic.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import com.example.lxmusic.ui.design.LxSwitch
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

/**
 * 「外观」页 —— 简化后的单一入口。
 *
 * 改造前这里同时存在：11 个 OKLCH 预设 + 16 个种子色预设 + 9 种 MaterialKolor 算法 +
 * 色相/亮度/强度三根滑杆 + 跟随封面 + 颜色动画 + 5 个内置主题包 + 工坊 + JSON 编辑 + 导入，
 * 用户根本不知道哪个在生效。
 *
 * 现在主界面只有四块：
 *   1. 主题风格（原生 / 现代化）
 *   2. 明暗
 *   3. 主题色（8 个克制的主色 + 跟随封面 + 自定义）
 *   4. 高级（折叠：颜色动画、原生取色算法、主题包 / 工坊 / 导入）
 *
 * 配色引擎在现代化皮肤下走「三原色」：固定中性白灰背景 + 唯一强调色 + 中性图标文字。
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
            paletteStyleLabel = paletteStyleLabel,
            onPaletteStyleClick = onPaletteStyleClick,
            skin = skin,
            onSkinChange = onSkinChange,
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
    var advancedOpen by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        // ---------------- 1. 主题风格 ----------------
        ModernSectionLabel("主题风格")
        ModernCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SkinOption(
                    modern = false,
                    title = "原生主题",
                    subtitle = "M3 着色块 · 贴底底栏",
                    selected = !isModern,
                    modifier = Modifier.weight(1f),
                    onClick = { onSkinChange("dynamic") },
                )
                SkinOption(
                    modern = true,
                    title = "现代化主题",
                    subtitle = "纯白卡片 · 线性图标 · 胶囊",
                    selected = isModern,
                    modifier = Modifier.weight(1f),
                    onClick = { onSkinChange("modern") },
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (isModern) {
                    "白灰中性背景 + 单一强调色 + 线性图标；图标、圆角、卡片与原生完全不同。"
                } else {
                    "保持 Material3 原生观感：着色块、实心图标、贴底底栏。"
                },
                style = LxTheme.type.meta,
                color = colors.textTertiary,
            )
        }

        Spacer(Modifier.height(24.dp))

        // ---------------- 2. 明暗 ----------------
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

        // ---------------- 3. 材质（之前弄了半天的玻璃 / 纸面 / 纯平） ----------------
        ModernSectionLabel("材质")
        ModernCard {
            Text(
                text = "卡片与外壳分开选，可以自由搭配，比如「纸面底栏 + 玻璃卡片」。",
                style = LxTheme.type.meta,
                color = colors.textTertiary,
            )
            Spacer(Modifier.height(12.dp))
            MaterialChoiceBlock(
                title = "卡片材质",
                subtitle = "设置页 / 我的页 / 外观页 / 工坊的卡片与选项块",
                effectiveKey = effectiveCardKey,
                overrideKey = cardOverride,
                packName = activePackName,
                onPick = { key -> repo.uiMaterial = key ?: "" },
            )
            Spacer(Modifier.height(14.dp))
            SectionDivider()
            Spacer(Modifier.height(12.dp))
            MaterialChoiceBlock(
                title = "底栏与播放条材质",
                subtitle = if (isModern) {
                    "悬浮底栏与播放胶囊；玻璃会自动开启毛玻璃"
                } else {
                    "原生底栏固定 M3 纯色，这里只影响播放条（玻璃 = 毛玻璃，不含液态折射）"
                },
                effectiveKey = effectiveChromeKey,
                overrideKey = chromeOverride,
                packName = activePackName,
                onPick = { key ->
                    repo.chromeMaterial = key ?: ""
                    val effective = key ?: packChromeKey
                    val needGlass = effective == PackMaterial.Glass.key
                    repo.liquidGlass = needGlass
                    com.example.lxmusic.data.LiquidGlassSettings(ctx).saveEnabled(needGlass)
                },
            )
        }

        Spacer(Modifier.height(24.dp))

        // ---------------- 4. 主题色（唯一配色入口） ----------------
        ModernSectionLabel("主题色")
        ModernCard {
            if (activePackName != null) {
                Text(
                    text = "当前主色来自主题包「${activePackName}」",
                    style = LxTheme.type.meta,
                    color = colors.textTertiary,
                )
                Spacer(Modifier.height(10.dp))
            }
            AccentPresetRow(seedHex = seedHex, onSeedChange = onSeedChange)
            Spacer(Modifier.height(12.dp))
            SectionDivider()

            SwitchRow(
                title = "跟随封面取色",
                subtitle = "用当前歌曲封面的主色替换主题色",
                checked = followCover,
                onCheckedChange = onFollowCoverChange,
                dotColor = colors.accent,
            )

            ModernValueRow(
                title = "自定义主色",
                value = "#" + seedHex.trimStart('#').uppercase(),
                onClick = onCustomClick,
            )
            if (!isModern && paletteStyleLabel.isNotBlank()) {
                ModernValueRow(
                    title = "原生取色算法",
                    value = paletteStyleLabel,
                    onClick = onPaletteStyleClick,
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        // ---------------- 4. 高级（折叠） ----------------
        ModernCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(LxRadius.md)
                    .clickable { advancedOpen = !advancedOpen }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "高级选项",
                        style = LxTheme.type.body,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "颜色动画 · 主题包 · 导入 / 工坊",
                        style = LxTheme.type.meta,
                        color = colors.textTertiary,
                    )
                }
                Icon(
                    imageVector = if (advancedOpen) LxIcons.ExpandLess else LxIcons.ExpandMore,
                    contentDescription = if (advancedOpen) "收起" else "展开",
                    tint = colors.iconMuted,
                    modifier = Modifier.size(22.dp),
                )
            }

            if (advancedOpen) {
                Spacer(Modifier.height(8.dp))
                SectionDivider()
                SwitchRow(
                    title = "颜色过渡动画",
                    subtitle = "切换主题 / 主色时平滑过渡",
                    checked = animateColors,
                    onCheckedChange = onAnimateColorsChange,
                    dotColor = colors.textTertiary.copy(alpha = 0.5f),
                )
                if (isModern) {
                    Text(
                        text = "现代化主题由 OKLCH 自动推导整套三原色，不使用 MaterialKolor 算法；切到原生主题后可在上面选择。",
                        style = LxTheme.type.meta,
                        color = colors.textTertiary,
                    )
                }
                Spacer(Modifier.height(8.dp))
                SectionDivider()
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "主题包",
                    style = LxTheme.type.meta,
                    color = colors.textTertiary,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
                ThemePackSection()
            }
        }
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
        LxSwitch(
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

// ---------------------------------------------------------------------------
// 外壳
// ---------------------------------------------------------------------------

@Composable
private fun MaterialChoiceBlock(
    title: String,
    subtitle: String,
    effectiveKey: String,
    overrideKey: String,
    packName: String?,
    onPick: (String?) -> Unit,
) {
    val colors = LxTheme.colors
    val isFollowing = overrideKey.isBlank()
    val effectiveLabel = PackMaterial.fromKey(effectiveKey).label
    Column {
        Text(
            text = title,
            style = LxTheme.type.body,
            color = colors.textPrimary,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = subtitle,
            style = LxTheme.type.meta,
            color = colors.textTertiary,
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            listOf(PackMaterial.Glass, PackMaterial.Paper, PackMaterial.Flat).forEach { mat ->
                val selected = overrideKey == mat.key || (isFollowing && effectiveKey == mat.key)
                MaterialOption(
                    material = mat,
                    selected = selected,
                    modifier = Modifier.weight(1f),
                    onClick = { onPick(mat.key) },
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(LxRadius.sm)
                .clickable { onPick(null) }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (isFollowing) {
                    "已跟随主题包" + (packName?.let { "「$it」" } ?: "") + " · $effectiveLabel"
                } else {
                    "跟随主题包（恢复与工坊同步）"
                },
                style = LxTheme.type.meta,
                color = if (isFollowing) colors.accent else colors.textTertiary,
                modifier = Modifier.weight(1f),
            )
            if (!isFollowing) {
                Text(
                    text = "点击跟随",
                    style = LxTheme.type.label,
                    color = colors.accent,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = PackMaterial.fromKey(effectiveKey).desc,
            style = LxTheme.type.meta,
            color = colors.textTertiary,
        )
    }
}

@Composable
private fun MaterialOption(
    material: PackMaterial,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LxTheme.colors
    val scheme = MaterialTheme.colorScheme
    val shape = com.example.lxmusic.ui.design.LxTheme.shapes.rounded(12.dp)
    val barShape = com.example.lxmusic.ui.design.LxTheme.shapes.rounded(8.dp)
    val dark = colors.isDark
    Column(
        modifier = modifier
            .clip(com.example.lxmusic.ui.design.LxTheme.shapes.rounded(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 演示图：中性色微微渐变当“桌面”，底部只放一条小胶囊展示材质；
        // 不再在中间放整块白色方块（之前那样很丑）。
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        listOf(
                            colors.accent.copy(alpha = 0.18f),
                            scheme.surfaceVariant,
                            scheme.surface,
                        )
                    )
                )
                .then(if (selected) Modifier.border(2.dp, colors.accent, shape) else Modifier),
        ) {
            val barModifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 7.dp)
                .padding(bottom = 7.dp)
                .fillMaxWidth()
                .height(15.dp)
                .then(
                    when (material) {
                        PackMaterial.Glass -> Modifier
                            .shadow(3.dp, barShape, clip = false)
                            .clip(barShape)
                            .background((if (dark) Color(0xFF2A2B2E) else Color.White).copy(alpha = 0.42f))
                            .border(1.dp, Color.White.copy(alpha = 0.62f), barShape)
                        PackMaterial.Paper -> Modifier
                            .shadow(1.dp, barShape, clip = false)
                            .clip(barShape)
                            .background(if (dark) Color(0xFF1A1917) else Color(0xFFFCFBF8))
                            .border(1.dp, scheme.outline.copy(alpha = 0.85f), barShape)
                        PackMaterial.Flat -> Modifier
                            .clip(barShape)
                            .background(if (dark) scheme.surfaceContainerHigh else Color.White)
                    }
                )
            Box(barModifier)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = material.label,
            style = LxTheme.type.meta,
            color = if (selected) colors.accent else colors.textSecondary,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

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
    // 两套皮肤都走统一材质卡片（玻璃 / 纸面 / 纯平）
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
            .clip(LxTheme.shapes.rounded(18.dp))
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
private fun SkinOption(
    modern: Boolean,
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LxTheme.colors
    val accent = colors.accent

    Column(
        modifier = modifier
            .clip(LxTheme.shapes.rounded(18.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) accent else colors.hairline,
                    shape = LxTheme.shapes.rounded(18.dp),
                )
                .padding(4.dp),
        ) {
            SkinMiniScreen(modern = modern, accent = accent, selected = selected)
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = LxTheme.type.meta,
                color = if (selected) accent else colors.textSecondary,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            )
            if (selected) {
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "当前",
                    style = LxTheme.type.label,
                    color = accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(accent.copy(alpha = 0.14f))
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = LxTheme.type.label,
            color = colors.textTertiary,
            maxLines = 1,
        )
    }
}

@Composable
private fun SkinMiniScreen(modern: Boolean, accent: Color, selected: Boolean) {
    val colors = LxTheme.colors
    val bg = if (colors.isDark) Color(0xFF0E0F10) else Color(0xFFF6F6F7)
    val block = if (colors.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.07f)
    val blockStrong = if (colors.isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.12f)
    val card = if (colors.isDark) Color(0xFF17181A) else Color.White

    Box(
        modifier = Modifier
            .width(92.dp)
            .height(104.dp)
            .clip(LxTheme.shapes.rounded(14.dp))
            .background(bg),
    ) {
        if (modern) {
            // 现代化：磨砂顶栏胶囊 + 纯白卡片 + 线框/胶囊底栏
            Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 7.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .height(9.dp)
                            .width(44.dp)
                            .clip(RoundedCornerShape(50))
                            .background(card)
                            .border(1.dp, accent.copy(alpha = 0.18f), RoundedCornerShape(50)),
                    )
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .border(1.dp, accent.copy(alpha = 0.45f), CircleShape),
                    )
                }
                Spacer(Modifier.height(7.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(card)
                        .border(1.dp, accent.copy(alpha = 0.10f), RoundedCornerShape(14.dp)),
                ) {
                    Column(Modifier.padding(7.dp)) {
                        Box(
                            Modifier
                                .height(4.dp)
                                .fillMaxWidth(0.7f)
                                .clip(RoundedCornerShape(2.dp))
                                .background(blockStrong),
                        )
                        Spacer(Modifier.height(4.dp))
                        Box(
                            Modifier
                                .height(4.dp)
                                .fillMaxWidth(0.45f)
                                .clip(RoundedCornerShape(2.dp))
                                .background(block),
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(50))
                        .background(card)
                        .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(50)),
                )
            }
        } else {
            // 原生：贴底不透明底栏 + M3 实心色块
            Column(Modifier.fillMaxWidth()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .background(blockStrong.copy(alpha = 0.55f)),
                )
                Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(20.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(accent.copy(alpha = 0.14f)),
                    )
                    Spacer(Modifier.height(5.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(20.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(block),
                    )
                }
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(16.dp)
                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                        .background(blockStrong.copy(alpha = 0.75f)),
                )
            }
        }
        if (selected) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
        }
    }
}

@Composable
private fun MiniScreen(mode: String) {
    val lightBg = Color(0xFFF6F6F7)
    val darkBg = Color(0xFF0E0F10)
    val isDark = mode == "dark"

    Box(
        modifier = Modifier
            .width(88.dp)
            .height(118.dp)
            .clip(LxTheme.shapes.rounded(14.dp))
            .background(if (isDark) darkBg else lightBg),
    ) {
        if (mode == "auto") {
            Box(
                Modifier
                    .fillMaxWidth(0.55f)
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
                .clip(LxTheme.shapes.rounded(9.dp))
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
                kotlin.math.abs(current.third - preset.hue) < 6f &&
                kotlin.math.abs(current.second - preset.chroma) < 0.014f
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
                        .size(34.dp)
                        .clip(CircleShape)
                        .then(
                            if (matched) Modifier.border(2.dp, colors.accent, CircleShape) else Modifier
                        )
                        .padding(if (matched) 4.dp else 1.dp)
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
// 色相滑杆（主题工坊复用；主外观页已不再直接展示滑杆）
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
                detectTapGestures { offset ->
                    val thumbPx = with(density) { thumbSize.toPx() }
                    val usablePx = (size.width - thumbPx).coerceAtLeast(1f)
                    val x = (offset.x - thumbPx / 2f).coerceIn(0f, usablePx)
                    onHueChange((x / usablePx * 360f).coerceIn(0f, 359.9f))
                }
            }
            .pointerInput(thumbSize) {
                detectHorizontalDragGestures { change, _ ->
                    val thumbPx = with(density) { thumbSize.toPx() }
                    val usablePx = (size.width - thumbPx).coerceAtLeast(1f)
                    val x = (change.position.x - thumbPx / 2f).coerceIn(0f, usablePx)
                    onHueChange((x / usablePx * 360f).coerceIn(0f, 359.9f))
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
                .clip(LxTheme.shapes.rounded(6.dp))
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
