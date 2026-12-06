package com.example.lxmusic.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lxmusic.ui.design.LxCoverStyle
import com.example.lxmusic.ui.design.LxTagStyle
import com.example.lxmusic.ui.design.LxTheme
import com.example.lxmusic.ui.design.Oklch
import com.example.lxmusic.ui.design.PackMaterial
import com.example.lxmusic.ui.design.ThemePack
import com.example.lxmusic.ui.design.ThemePackJson
import com.example.lxmusic.ui.design.ThemePackStore
import kotlinx.coroutines.launch
import com.example.lxmusic.ui.theme.LxRadius
import com.example.lxmusic.ui.theme.LxSpacing

/**
 * 主题工坊创作器：顶部固定（标题 + 实时预览 + 分组跳转），下面按分组滚动。
 *
 * 布局对齐 dsh-Go 的主题工坊：预览停靠区在左上、右侧是"预览哪一页 / 明暗"，
 * 下面一排分组 chip 用来跳转，字段用带浮动标签的输入框。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ThemePackStudio(
    context: android.content.Context,
    onSaved: (ThemePack) -> Unit,
    onOpenJson: (String) -> Unit,
    onCancel: () -> Unit,
    initial: ThemePack? = null,
) {
    val colors = LxTheme.colors
    // 打开时以"当前生效的主题包"为起点，方便在别人的包上改；没有就从中性默认值建
    val initialOklch = remember(initial?.seedHex) {
        initial?.seedHex?.let { runCatching { Oklch.fromHex(it) }.getOrNull() }
    }
    var name by remember { mutableStateOf(initial?.name ?: "我的主题") }
    var description by remember { mutableStateOf(initial?.description ?: "在主题工坊里创建") }
    var hue by remember { mutableFloatStateOf(initialOklch?.third ?: 266f) }
    var chroma by remember { mutableFloatStateOf(initialOklch?.second ?: 0.105f) }
    var cornerScale by remember { mutableFloatStateOf(initial?.cornerScale ?: 1f) }
    var material by remember { mutableStateOf(initial?.material ?: PackMaterial.Glass) }
    var coverStyle by remember { mutableStateOf(initial?.coverStyle ?: LxCoverStyle.Rounded) }
    var tagStyle by remember { mutableStateOf(initial?.tagStyle ?: LxTagStyle.Pill) }
    var packSkin by remember { mutableStateOf(initial?.skin ?: com.example.lxmusic.ui.design.PackSkin.Follow) }
    var previewPage by remember { mutableIntStateOf(0) }
    var previewDark by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var selectedGroup by remember { mutableIntStateOf(0) }

    val seedHex = remember(hue, chroma) { Oklch.toHex(0.52f, chroma, hue).removePrefix("#") }
    val accent = remember(seedHex) { Oklch.toColor(0.52f, chroma, hue) }

    val draft = ThemePack(
        id = remember(name) {
            val slug = name.trim().lowercase()
                .replace(Regex("[^a-z0-9]+"), "-")
                .trim('-')
                .ifBlank { "theme" }
                .take(28)
            "studio-$slug"
        },
        name = name.trim().ifBlank { "我的主题" },
        description = description.trim(),
        seedHex = seedHex,
        cornerScale = cornerScale,
        material = material,
        coverStyle = coverStyle,
        tagStyle = tagStyle,
        skin = packSkin,
    )

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val groups = listOf("基本信息", "皮肤", "颜色", "材质", "形状", "组件")
    // 滚动时让 chip 跟着高亮当前分组（和 dsh-Go 一致）
    LaunchedEffect(listState.firstVisibleItemIndex) {
        selectedGroup = listState.firstVisibleItemIndex.coerceIn(0, groups.lastIndex)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .padding(top = 34.dp),
    ) {
        // ---------- 顶部：标题 ----------
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("主题工坊创作器", style = LxTheme.type.title, color = colors.textPrimary)
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceElevated)
                    .clickable { onOpenJson(ThemePackJson.toJson(draft)) },
                contentAlignment = Alignment.Center,
            ) {
                Text("</>", style = LxTheme.type.meta, color = colors.textSecondary)
            }
        }

        Spacer(Modifier.height(14.dp))

        // ---------- 预览停靠区 ----------
        Row(verticalAlignment = Alignment.Top) {
            // 把草稿的圆角系数灌进预览子树：拖「形状」滑杆时，预览里的
            // 卡片 / 封面 / 标签全部跟着变，而不是只有 30dp 小封面挪一点点。
            androidx.compose.runtime.CompositionLocalProvider(
                com.example.lxmusic.ui.design.LocalLxShapes provides
                    com.example.lxmusic.ui.design.LxShapes(cornerScale = draft.cornerScale),
            ) {
                StudioPreview(
                    draft = draft,
                    accent = accent,
                    dark = previewDark,
                    page = previewPage,
                    modifier = Modifier
                        .width(196.dp)
                        .height(232.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column {
                PreviewLabel("预览哪一页")
                MiniSegmented(
                    options = listOf("列表", "播放页"),
                    selected = previewPage,
                    accent = accent,
                ) { previewPage = it }
                Spacer(Modifier.height(12.dp))
                PreviewLabel("明暗")
                MiniSegmented(
                    options = listOf("浅色", "深色"),
                    selected = if (previewDark) 1 else 0,
                    accent = accent,
                ) { previewDark = it == 1 }
            }
        }

        Spacer(Modifier.height(14.dp))

        // ---------- 分组跳转 ----------
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(LxSpacing.s),
        ) {
            groups.forEachIndexed { index, label ->
                val selected = index == selectedGroup
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) accent.copy(alpha = 0.16f) else colors.surfaceElevated)
                        .clickable {
                            selectedGroup = index
                            scope.launch { listState.animateScrollToItem(index) }
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(
                        label,
                        style = LxTheme.type.meta,
                        color = if (selected) accent else colors.textSecondary,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // ---------- 分组内容 ----------
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            // 顶部留白：否则滚到分组时，标题会被上面的分页 chip 行"咬掉"半行
            contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 6.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item { BasicsGroup(name, description, { name = it }, { description = it }, draft.id) }
            item {
                SectionGroup("皮肤套餐") {
                    Column {
                        SegmentedRow(
                            options = listOf(
                                "跟随当前" to com.example.lxmusic.ui.design.PackSkin.Follow,
                                "现代化" to com.example.lxmusic.ui.design.PackSkin.Modern,
                                "原生" to com.example.lxmusic.ui.design.PackSkin.Native,
                            ),
                            selected = packSkin,
                            accent = accent,
                        ) { packSkin = it }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = when (packSkin) {
                                com.example.lxmusic.ui.design.PackSkin.Modern ->
                                    "启用后：白卡 + 悬浮胶囊 + 顶栏磨砂。配色 / 圆角 / 材质 / 组件形态都会生效。"
                                com.example.lxmusic.ui.design.PackSkin.Native ->
                                    "启用后：贴底底栏 + 主题色块。原生皮肤用系统配色，下面的配色 / 圆角 / 材质 / 组件形态不会生效。"
                                com.example.lxmusic.ui.design.PackSkin.Follow ->
                                    "不改你当前的皮肤选择。注意：配色 / 圆角 / 材质只在现代化皮肤下生效。"
                            },
                            style = LxTheme.type.meta,
                            color = colors.textTertiary,
                        )
                    }
                }
            }
            item { ColorGroup(hue, chroma, accent, { hue = it }, { c -> chroma = c }) }
            item {
                SectionGroup("材质") {
                    SegmentedRow(
                        options = listOf("玻璃" to PackMaterial.Glass, "纸面" to PackMaterial.Paper, "纯平" to PackMaterial.Flat),
                        selected = material,
                        accent = accent,
                    ) { material = it }
                }
            }
            item {
                SectionGroup("形状") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "圆角 ${"%.2f".format(cornerScale)}×",
                            style = LxTheme.type.meta,
                            color = colors.textTertiary,
                            modifier = Modifier.width(96.dp),
                        )
                        Slider(
                            value = cornerScale,
                            onValueChange = { cornerScale = it },
                            valueRange = 0.5f..1.5f,
                            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        // 把系数翻译成实际圆角，避免"调了不知道调到了多少"
                        "卡片 ${(16f * cornerScale).toInt()}dp · 封面 ${(12f * cornerScale).toInt()}dp · 大容器 ${(20f * cornerScale).toInt()}dp" +
                            "（1.00× = 设计默认）",
                        style = LxTheme.type.meta,
                        color = colors.textTertiary,
                    )
                }
            }
            item {
                SectionGroup("组件") {
                    Column {
                        Text("播放页封面", style = LxTheme.type.meta, color = colors.textTertiary)
                        Spacer(Modifier.height(6.dp))
                        SegmentedRow(
                            options = listOf(
                                "默认" to LxCoverStyle.Default,
                                "圆角" to LxCoverStyle.Rounded,
                                "圆形" to LxCoverStyle.Circle,
                                "黑胶" to LxCoverStyle.Vinyl,
                            ),
                            selected = coverStyle,
                            accent = accent,
                        ) { coverStyle = it }
                        Spacer(Modifier.height(14.dp))
                        Text("推荐标签", style = LxTheme.type.meta, color = colors.textTertiary)
                        Spacer(Modifier.height(6.dp))
                        SegmentedRow(
                            options = listOf(
                                "默认" to LxTagStyle.Default,
                                "文字" to LxTagStyle.Text,
                                "胶囊" to LxTagStyle.Pill,
                                "角标" to LxTagStyle.Badge,
                            ),
                            selected = tagStyle,
                            accent = accent,
                        ) { tagStyle = it }
                    }
                }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }

        if (error != null) {
            Text(error!!, style = LxTheme.type.meta, color = colors.accent)
            Spacer(Modifier.height(6.dp))
        }

        // ---------- 底部：保存 ----------
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(LxRadius.xxl)
                    .background(accent)
                    .clickable {
                        runCatching {
                            val json = ThemePackJson.toJson(draft)
                            ThemePackStore.install(context, json.toByteArray(), null)
                            onSaved(draft)
                        }.onFailure { error = it.message ?: "保存失败" }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text("保存并启用", style = LxTheme.type.headline, color = Color.White)
            }
            Spacer(Modifier.width(12.dp))
            TextButton(onClick = onCancel) {
                Text("取消", color = colors.textSecondary)
            }
        }
    }
}

// ---------------------------------------------------------------------------

@Composable
private fun BasicsGroup(
    name: String,
    description: String,
    onName: (String) -> Unit,
    onDescription: (String) -> Unit,
    id: String,
) {
    val colors = LxTheme.colors
    SectionGroup("基本信息") {
        Column {
            OutlinedTextField(
                value = name,
                onValueChange = { onName(it.take(24)) },
                label = { Text("主题名称") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = LxRadius.md,
                colors = fieldColors(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None),
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = id,
                onValueChange = {},
                readOnly = true,
                label = { Text("主题 ID（自动生成）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = LxRadius.md,
                colors = fieldColors(),
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = description,
                onValueChange = { onDescription(it.take(60)) },
                label = { Text("一句话简介") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = LxRadius.md,
                colors = fieldColors(),
            )
        }
    }
}

@Composable
private fun ColorGroup(
    hue: Float,
    chroma: Float,
    accent: Color,
    onHue: (Float) -> Unit,
    onChroma: (Float) -> Unit,
) {
    SectionGroup("颜色") {
        Column {
            Row(horizontalArrangement = Arrangement.spacedBy(LxSpacing.s)) {
                lxColorPresets.forEach { preset ->
                    ColorDot(
                        color = Oklch.toColor(preset.lightness, preset.chroma, preset.hue),
                        selected = kotlin.math.abs(hue - preset.hue) < 4f &&
                            kotlin.math.abs(chroma - preset.chroma) < 0.01f,
                        accent = accent,
                        size = 30.dp,
                    ) {
                        onHue(preset.hue)
                        onChroma(preset.chroma)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            HueSlider(
                hue = hue,
                baseChroma = chroma,
                baseLightness = 0.52f,
                onHueChange = onHue,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(LxSpacing.s)) {
                chromaSteps.forEach { c ->
                    ColorDot(
                        color = Oklch.toColor(0.52f, c, hue),
                        selected = kotlin.math.abs(chroma - c) < 0.012f,
                        accent = accent,
                        size = 26.dp,
                    ) { onChroma(c) }
                }
            }
        }
    }
}

/**
 * 取色圆点。
 *
 * 选中态 = 2dp 主色描边环 + 4dp 留白 + 内圈实色。
 * 之前是「clip(CircleShape) → padding → background」，padding 之后没有再 clip，
 * 于是选中项的内圈被画成方块（工坊里那个"选中的变正方形"）。
 */
@Composable
private fun ColorDot(
    color: Color,
    selected: Boolean,
    accent: Color,
    size: Dp = 26.dp,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(size)
            .then(if (selected) Modifier.border(2.dp, accent, CircleShape) else Modifier)
            .padding(if (selected) 4.dp else 0.dp)
            .clip(CircleShape)
            .background(color)
            .clickable(onClick = onClick),
    )
}

@Composable
private fun SectionGroup(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(title, style = LxTheme.type.headline, color = LxTheme.colors.textPrimary)
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun PreviewLabel(text: String) {
    Text(
        text = text,
        style = LxTheme.type.meta,
        color = LxTheme.colors.textTertiary,
        modifier = Modifier.padding(bottom = 6.dp),
    )
}

@Composable
private fun MiniSegmented(
    options: List<String>,
    selected: Int,
    accent: Color,
    onSelect: (Int) -> Unit,
) {
    val colors = LxTheme.colors
    Column {
        for ((index, label) in options.withIndex()) {
            val isSelected = index == selected
            Box(
                modifier = Modifier
                    .padding(bottom = 6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (isSelected) accent.copy(alpha = 0.16f) else colors.surfaceElevated)
                    .clickable { onSelect(index) }
                    .padding(horizontal = 16.dp, vertical = 7.dp),
            ) {
                Text(
                    label,
                    style = LxTheme.type.meta,
                    color = if (isSelected) accent else colors.textSecondary,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
private fun <T> SegmentedRow(
    options: List<Pair<String, T>>,
    selected: T,
    accent: Color,
    onSelect: (T) -> Unit,
) {
    val colors = LxTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(LxSpacing.s)) {
        options.forEach { (label, value) ->
            val isSelected = value == selected
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (isSelected) accent.copy(alpha = 0.16f) else colors.surfaceElevated)
                    .clickable { onSelect(value) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text(
                    text = label,
                    style = LxTheme.type.meta,
                    color = if (isSelected) accent else colors.textSecondary,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = LxTheme.colors.accent,
    unfocusedBorderColor = LxTheme.colors.hairline.copy(alpha = 0.8f),
    focusedLabelColor = LxTheme.colors.accent,
    unfocusedLabelColor = LxTheme.colors.textTertiary,
)

// ---------------------------------------------------------------------------

@Composable
private fun StudioPreview(
    draft: ThemePack,
    accent: Color,
    dark: Boolean,
    page: Int,
    modifier: Modifier = Modifier,
) {
    val colors = LxTheme.colors
    val bg = if (dark) Color(0xFF1D1B1A) else Color(0xFFFBF7F4)
    val fg = if (dark) Color(0xFFEDE7E2) else Color(0xFF2A2521)
    val sub = if (dark) Color(0xFF9A938C) else Color(0xFF9C948C)

    Box(
        modifier = modifier
            .clip(LxTheme.shapes.container)
            .background(bg)
            .padding(LxSpacing.m),
    ) {
        Column {
            // 顶栏
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .height(8.dp)
                        .width(52.dp)
                        .clip(LxRadius.xs)
                        .background(fg.copy(alpha = 0.35f)),
                )
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(10.dp).clip(CircleShape).background(fg.copy(alpha = 0.18f)))
            }
            Spacer(Modifier.height(12.dp))

            if (page == 1) {
                // 播放页：大封面
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(96.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(86.dp)
                            .clip(
                                if (draft.coverStyle == LxCoverStyle.Circle) CircleShape
                                else RoundedCornerShape((14f * draft.cornerScale).dp),
                            )
                            .background(accent),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier
                        .fillMaxWidth(0.6f)
                        .height(8.dp)
                        .clip(LxRadius.xs)
                        .background(fg.copy(alpha = 0.55f)),
                )
            } else {
                // 列表：两行（外面套一张卡片，圆角系数在这里最容易看出来）
                repeat(2) { index ->
                    Row(
                        modifier = Modifier
                            .padding(bottom = 10.dp)
                            .fillMaxWidth()
                            .clip(LxTheme.shapes.card)
                            .background(if (index == 0) accent.copy(alpha = 0.06f) else Color.Transparent)
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape((8f * draft.cornerScale).dp))
                                .background(if (index == 0) accent else accent.copy(alpha = 0.35f)),
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Box(
                                Modifier
                                    .fillMaxWidth(0.7f)
                                    .height(7.dp)
                                    .clip(LxRadius.xs)
                                    .background(fg.copy(alpha = 0.5f)),
                            )
                            Spacer(Modifier.height(5.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier
                                        .height(6.dp)
                                        .width(30.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(sub.copy(alpha = 0.5f)),
                                )
                                Spacer(Modifier.width(5.dp))
                                when (draft.tagStyle) {
                                    LxTagStyle.Text -> Text("标签", fontSize = 7.sp, color = accent)
                                    LxTagStyle.Pill -> Box(
                                        Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(accent.copy(alpha = 0.18f))
                                            .padding(horizontal = 5.dp, vertical = 1.dp),
                                    ) { Text("标签", fontSize = 6.sp, color = accent) }
                                    else -> Box(
                                        Modifier
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(accent.copy(alpha = 0.18f))
                                            .padding(horizontal = 3.dp),
                                    ) { Text("标签", fontSize = 6.sp, color = accent) }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.weight(1f))
            // 底栏
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(30.dp)
                    .clip(
                        if (draft.material == PackMaterial.Glass) RoundedCornerShape(15.dp)
                        else RoundedCornerShape((6f * draft.cornerScale).dp),
                    )
                    .background(
                        when (draft.material) {
                            PackMaterial.Flat -> bg
                            PackMaterial.Paper -> fg.copy(alpha = 0.06f)
                            PackMaterial.Glass -> accent.copy(alpha = 0.18f)
                        },
                    ),
            )
        }
    }
    @Suppress("UNUSED_EXPRESSION")
    colors
}