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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import com.example.lxmusic.ui.design.LxSlider
import com.example.lxmusic.ui.design.LxSwitch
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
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
import com.example.lxmusic.ui.design.LxThemePacks
import com.example.lxmusic.ui.design.ThemePackJson
import com.example.lxmusic.ui.design.ThemePackStore
import kotlinx.coroutines.launch
import com.example.lxmusic.ui.theme.LxRadius
import com.example.lxmusic.ui.theme.LxSpacing

/**
 * 主题工坊创作器：顶部固定（标题 + 实时预览 + 分组跳转），下面按分组滚动。
 *
 * 布局对齐 dsh-Go 的主题工坊：顶部固定（标题 + 极简三屏预览 + 分组跳转），
 * 下面按分组滚动；字段用带浮动标签的输入框。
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
    // 工坊是 Dialog 窗口：Activity 里的 isAppearanceLightStatusBars 作用不到这个窗口，
    // 于是浅色页面配了白色状态栏图标（用户反馈"通知栏字是白色的"）。这里单独给这个窗口设一次。
    val studioView = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.SideEffect {
        val window = (studioView.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
        if (window != null) {
            androidx.core.view.WindowCompat.getInsetsController(window, studioView).apply {
                isAppearanceLightStatusBars = !colors.isDark
                isAppearanceLightNavigationBars = !colors.isDark
            }
        }
    }
    val repo = remember { com.example.lxmusic.data.SettingsRepository.get(context) }
    // 打开时以"当前生效的主题包"为起点，方便在别人的包上改；没有就从中性默认值建
    val initialOklch = remember(initial?.seedHex) {
        initial?.seedHex?.let { runCatching { Oklch.fromHex(it) }.getOrNull() }
    }
    var name by remember { mutableStateOf(initial?.name ?: "我的主题") }
    var description by remember { mutableStateOf(initial?.description ?: "在主题工坊里创建") }
    var hue by remember { mutableFloatStateOf(initialOklch?.third ?: 266f) }
    var chroma by remember { mutableFloatStateOf(initialOklch?.second ?: 0.105f) }
    var lightness by remember { mutableFloatStateOf(initialOklch?.first ?: 0.52f) }
    // 圆角不再由用户调（工坊里已去掉「形状」分组）：编辑别人的包时沿用它的半径，新建用设计默认。
    val cornerScale = remember { initial?.cornerScale ?: 1f }
    var material by remember { mutableStateOf(initial?.material ?: PackMaterial.Glass) }
    var chromeMaterial by remember { mutableStateOf(initial?.chromeMaterial) }
    var coverStyle by remember { mutableStateOf(initial?.coverStyle ?: LxCoverStyle.Rounded) }
    var tagStyle by remember { mutableStateOf(initial?.tagStyle ?: LxTagStyle.Pill) }
    var packSkin by remember { mutableStateOf(initial?.skin ?: com.example.lxmusic.ui.design.PackSkin.Follow) }
    var previewDark by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var selectedGroup by remember { mutableIntStateOf(0) }

    val seedHex = remember(hue, chroma, lightness) {
        Oklch.toHex(lightness, chroma, hue).removePrefix("#")
    }
    val accent = remember(seedHex) { Oklch.toColor(0.52f, chroma, hue) }

    // 用户包编辑必须沿用原 id；内置包另存、新建包使用一次性随机 id，
    // 避免所有中文名称都落成 studio-theme 互相覆盖。
    val initialUserId = remember(initial?.id) {
        initial?.id?.takeUnless { id -> LxThemePacks.all().any { it.id == id } }
    }
    val draftId = remember(initialUserId) {
        initialUserId ?: "studio-${java.util.UUID.randomUUID().toString().replace("-", "").take(10)}"
    }
    val draft = ThemePack(
        id = draftId,
        name = name.trim().ifBlank { "我的主题" },
        description = description.trim(),
        seedHex = seedHex,
        cornerScale = cornerScale,
        material = material,
        chromeMaterial = chromeMaterial,
        coverStyle = coverStyle,
        tagStyle = tagStyle,
        skin = packSkin,
    )

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val isNativePack = packSkin == com.example.lxmusic.ui.design.PackSkin.Native
    // 材质已改为全局设置（两套皮肤都生效）；组件形态（封面 / 标签）恢复可编辑，
    // 避免之前弄好的外观设计没有入口。皮肤套餐仍不放在包里（避免偷偷切皮肤）。
    val materialIrrelevant = false
    val packGroups = buildList {
        add("颜色")
        if (!materialIrrelevant) add("材质")
        add("组件")
        add("基本信息")
    }
    // 全局项（不随包走）：跟在包属性后面，视觉上单独隔开
    val globalGroups = listOf("我的页卡片")
    val groups = packGroups + globalGroups
    // chip 下标 ↔ LazyColumn item 下标。
    // 有材质时 item: 0=颜色 1=材质 2=组件 3=基本信息 4=隔断 5=我的页卡片
    // 无材质时 item: 0=颜色 1=组件 2=基本信息 3=隔断 4=我的页卡片
    val materialGroupPresent = !materialIrrelevant
    val packItemCount = packGroups.size
    fun groupItemIndex(groupIndex: Int): Int =
        if (groupIndex < packItemCount) groupIndex else packItemCount + 1
    fun chipIndexOfItem(itemIndex: Int): Int =
        if (itemIndex < packItemCount) itemIndex else groups.lastIndex
    // 滚动时让 chip 跟着高亮当前分组（和 dsh-Go 一致）
    LaunchedEffect(listState.firstVisibleItemIndex) {
        val chip = chipIndexOfItem(listState.firstVisibleItemIndex)
        selectedGroup = chip.coerceIn(0, groups.lastIndex)
    }

    // 工坊是 Dialog 全屏铺的，没有 Activity 的 inset 兜底：必须自己给状态栏留位置，
    // 否则标题直接顶进状态栏（用户反馈"顶部太靠上"）。
    Box(Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp),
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

        Spacer(Modifier.height(8.dp))

        // ---------- 预览区（极简三屏，占地小） ----------
        // 对齐「外观与个性化」里「明暗 / 主题风格」的迷你屏：只画色块和横条，
        // 三页（列表 / 播放页 / 我的页）并排全部可见，不再需要「预览哪一页」。
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("预览", style = LxTheme.type.meta, color = colors.textTertiary)
            Spacer(Modifier.weight(1f))
            listOf("浅色" to false, "深色" to true).forEach { (label, isDark) ->
                val selected = previewDark == isDark
                Box(
                    modifier = Modifier
                        .padding(start = 6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) accent.copy(alpha = 0.16f) else colors.surfaceElevated)
                        .clickable { previewDark = isDark }
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = label,
                        style = LxTheme.type.label,
                        color = if (selected) accent else colors.textSecondary,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        StudioPreviewRow(
            draft = draft,
            accent = accent,
            dark = previewDark,
        )

        Spacer(Modifier.height(12.dp))

        // ---------- 分组跳转 ----------
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(LxSpacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            groups.forEachIndexed { index, label ->
                // 包属性和全局设置之间插一根竖线，视觉上分开两段
                if (index == packGroups.size) {
                    Box(
                        Modifier
                            .padding(horizontal = 2.dp)
                            .width(1.dp)
                            .height(18.dp)
                            .background(colors.hairline.copy(alpha = 0.7f)),
                    )
                }
                val selected = index == selectedGroup
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) accent.copy(alpha = 0.16f) else colors.surfaceElevated)
                        .clickable {
                            selectedGroup = index
                            scope.launch { listState.animateScrollToItem(groupItemIndex(index)) }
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
            contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 6.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // ---- 顺序与 chip 行一致：颜色 → 材质 → 组件 → 基本信息 →（隔断）我的页卡片 ----
            item {
                ColorGroup(
                    hue = hue,
                    chroma = chroma,
                    lightness = lightness,
                    accent = accent,
                    onHue = { hue = it },
                    onChroma = { chroma = it },
                    onLightness = { lightness = it },
                )
            }
            // 材质档位只在现代化皮肤下参与渲染（原生下 MainActivity 强制 Glass），
            // 所以原生/跟随原生时整组不出现，免得留一个"存得进包但没效果"的选项。
            if (!materialIrrelevant) {
                item {
                    SectionGroup("材质") {
                        Column {
                            Text(
                                "上面选卡片材质，下面选底栏 / 播放条材质；两者可以自由混搭（比如纸面底栏 + 玻璃卡片）。",
                                style = LxTheme.type.meta,
                                color = colors.textTertiary,
                            )
                            Spacer(Modifier.height(10.dp))
                            MaterialPicker(
                                selected = material,
                                accent = accent,
                                onChange = { material = it },
                            )
                            Spacer(Modifier.height(14.dp))
                            Text(
                                "外壳材质（底栏 / 播放条）",
                                style = LxTheme.type.meta,
                                color = colors.textTertiary,
                            )
                            Spacer(Modifier.height(6.dp))
                            SegmentedRow(
                                options = listOf(
                                    "跟随卡片" to "follow",
                                    "玻璃" to "glass",
                                    "纸面" to "paper",
                                    "纯平" to "flat",
                                ),
                                selected = chromeMaterial?.key ?: "follow",
                                accent = accent,
                            ) { key ->
                                chromeMaterial = if (key == "follow") null else PackMaterial.fromKey(key)
                            }
                        }
                    }
                }
            }
            item {
                SectionGroup("组件") {
                    Column {
                        Text(
                            "改完点底部「保存并启用」才会应用到 App；上面的预览三屏会实时反映封面 / 标签形状。",
                            style = LxTheme.type.meta,
                            color = colors.textTertiary,
                        )
                        Spacer(Modifier.height(8.dp))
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
            item { BasicsGroup(name, description, { name = it }, { description = it }, draft.id) }
            // ---- 全局设置区：不属于主题包，单独隔开放在最后 ----
            item {
                Column {
                    Spacer(Modifier.height(2.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(colors.hairline.copy(alpha = 0.6f)),
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "全局设置 · 不随主题包走",
                        style = LxTheme.type.meta,
                        color = colors.textTertiary,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
            // 我的页卡片：只作用在「我的」页面，只给两档：跟随材质 / 全透明。
            item {
                SectionGroup("我的页卡片") {
                    Column {
                        Text(
                            "只影响「我的」页的账号卡和四个功能块。" +
                                "「跟随」= 跟着上面的主题包材质走；" +
                                "「透明」= 去掉卡片底色和描边，内容直接浮在壁纸上。" +
                                "这是全局设置，切换主题包不会带走它。",
                            style = LxTheme.type.meta,
                            color = colors.textTertiary,
                        )
                        Spacer(Modifier.height(8.dp))
                        SegmentedRow(
                            options = listOf("跟随" to "follow", "透明" to "transparent"),
                            selected = if (repo.cardStyle == "transparent") "transparent" else "follow",
                            accent = accent,
                        ) { repo.cardStyle = it }
                    }
                }
            }
            // 「设备观感」（悬浮底栏/底栏高度/不透明度/毛玻璃/明暗）从工坊移除：
            // 这些全是全局设置，设置页里本来就有入口，塞在"主题包创作器"里只会让人以为它们属于包。
            item { Spacer(Modifier.height(8.dp)) }
        }

        if (error != null) {
            Text(error!!, style = LxTheme.type.meta, color = colors.accent)
            Spacer(Modifier.height(6.dp))
        }
    }

    // ---------- 底部：保存（整宽浮层） ----------
    // 原来是内容列的最后一行，跟滚动内容贴在一起、背景说断就断（用户反馈"有点割裂"）。
    // 改成贴在屏幕底部的整宽条：与页面同色 + 顶部一条细线 + 导航栏内边距。
    Column(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .background(if (studioIsModern()) MaterialTheme.colorScheme.background else colors.canvas)
            .navigationBarsPadding()
            .padding(top = 8.dp, bottom = 10.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.hairline.copy(alpha = 0.6f)),
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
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
    lightness: Float,
    accent: Color,
    onHue: (Float) -> Unit,
    onChroma: (Float) -> Unit,
    onLightness: (Float) -> Unit,
) {
    SectionGroup("颜色") {
        Column {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(LxSpacing.s),
            ) {
                lxColorPresets.forEach { preset ->
                    ColorDot(
                        color = Oklch.toColor(preset.lightness, preset.chroma, preset.hue),
                        selected = kotlin.math.abs(hue - preset.hue) < 4f &&
                            kotlin.math.abs(chroma - preset.chroma) < 0.01f,
                        accent = accent,
                        size = 38.dp,
                    ) {
                        onHue(preset.hue)
                        onChroma(preset.chroma)
                        onLightness(preset.lightness)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "#${Oklch.toHex(lightness, chroma, hue).removePrefix("#").uppercase()} · 色相 ${hue.toInt()}° · 强度 ${(chroma * 100).toInt()}% · 亮度 ${(lightness * 100).toInt()}%",
                style = LxTheme.type.meta,
                color = LxTheme.colors.textSecondary,
            )
            Spacer(Modifier.height(6.dp))
            HueSlider(
                hue = hue,
                baseChroma = chroma,
                baseLightness = lightness,
                onHueChange = onHue,
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("亮度", style = LxTheme.type.meta, color = LxTheme.colors.textTertiary, modifier = Modifier.width(48.dp))
                LxSlider(
                    value = lightness,
                    onValueChange = onLightness,
                    valueRange = 0.28f..0.78f,
                    colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(LxSpacing.s),
            ) {
                chromaSteps.forEach { c ->
                    ColorDot(
                        color = Oklch.toColor(lightness, c, hue),
                        selected = kotlin.math.abs(chroma - c) < 0.012f,
                        accent = accent,
                        size = 32.dp,
                    ) { onChroma(c) }
                }
            }
        }
    }
}

/**
 * 原生皮肤专属调校。
 *
 * 这些旋钮**直接写 SettingsRepository（全局设置，不进主题包）**，不点保存也立刻生效；
 * MainActivity 里对每个字段都做了「仓库 → 本地快照」的反向同步，否则这里拖完滑块界面不会动。
 *
 * 为什么不能跟包走：贴底/悬浮、底栏高度、模糊这些都是**设备级观感**（跟屏幕尺寸、性能相关），
 * 写进主题包分享给别人反而会把对方调乱。
 */
@Composable
private fun NativeTuningGroup(
    repo: com.example.lxmusic.data.SettingsRepository,
    accent: Color,
    context: android.content.Context,
) {
    val colors = LxTheme.colors
    // 现代化皮肤下，播放页封面形状由主题包的「组件 → 播放页封面」决定（包优先），
    // 这里的旧开关会被静默覆盖，所以只在原生皮肤下显示，避免两个控件抢同一个值。
    val modernSkinNow =
        com.example.lxmusic.ui.theme.LocalLxChrome.current.skin ==
            com.example.lxmusic.ui.theme.LxSkin.Modern
    CollapsibleSectionGroup(
        title = "设备观感",
        summary = "全局设置，不进主题包、不随导出。点开可调底栏形态 / 模糊 / 明暗。",
    ) {
        Column {

            // —— 结构：贴底 / 悬浮 ——
            TuningSwitch(
                label = "悬浮底栏（胶囊）",
                checked = repo.floatingBottomBar,
                accent = accent,
                onChange = { repo.floatingBottomBar = it },
            )
            // 底栏高度只作用于「贴底」那条 M3 底栏：悬浮胶囊尺寸固定，
            // 悬浮时显示这条滑杆等于让用户去调一个不存在的东西。
            if (!repo.floatingBottomBar) {
                TuningSlider(
                    label = "底栏高度",
                    value = repo.bottomBarHeightScale,
                    range = com.example.lxmusic.ui.theme.ScreenAdapter.MIN_BOTTOM_BAR_HEIGHT_SCALE..
                        com.example.lxmusic.ui.theme.ScreenAdapter.MAX_BOTTOM_BAR_HEIGHT_SCALE,
                    accent = accent,
                    valueText = "${(repo.bottomBarHeightScale * 100).toInt()}%",
                    onChange = { repo.bottomBarHeightScale = it },
                )
            }

            Spacer(Modifier.height(8.dp))
            Text("不透明度", style = LxTheme.type.meta, color = colors.textTertiary)
            Spacer(Modifier.height(2.dp))
            // 两套底栏形态各有一份不透明度，按当前形态显示对应那条（避免"拖了没反应"）
            if (repo.floatingBottomBar) {
                TuningSlider(
                    label = "悬浮底栏",
                    value = repo.floatingBarOpacity,
                    range = 0.1f..1f,
                    accent = accent,
                    valueText = "${(repo.floatingBarOpacity * 100).toInt()}%",
                    onChange = { repo.floatingBarOpacity = it },
                )
                Text(
                    "作用在悬浮底栏和右侧播放胶囊上。玻璃档表面本身只有 40% 不透明度，" +
                        "滑杆是在 40% 的基础上再乘一次（拖到 100% 也不等于完全不透明）。",
                    style = LxTheme.type.meta,
                    color = colors.textTertiary,
                )
            } else {
                TuningSlider(
                    label = "贴底底栏",
                    value = repo.navBarOpacity,
                    range = 0.1f..1f,
                    accent = accent,
                    valueText = "${(repo.navBarOpacity * 100).toInt()}%",
                    onChange = { repo.navBarOpacity = it },
                )
                Text(
                    "只在「悬浮底栏」关闭时生效，作用在贴底那条 M3 底栏上。",
                    style = LxTheme.type.meta,
                    color = colors.textTertiary,
                )
            }
            // 播放条这两个旋钮只作用在贴底迷你条；悬浮模式下播放条是右侧胶囊，
            // 跟随「悬浮底栏」那一栏，再显示它们就是让人去调一个不存在的项。
            if (!repo.floatingBottomBar) {
                TuningSlider(
                    label = "播放条",
                    value = repo.playerBarOpacity,
                    range = 0.1f..1f,
                    accent = accent,
                    valueText = "${(repo.playerBarOpacity * 100).toInt()}%",
                    onChange = { repo.playerBarOpacity = it },
                )
                TuningSlider(
                    label = "播放条白混",
                    value = repo.playerBarWhiteBlend,
                    range = 0f..1f,
                    accent = accent,
                    valueText = "${(repo.playerBarWhiteBlend * 100).toInt()}%",
                    onChange = { repo.playerBarWhiteBlend = it },
                )
            } else {
                Text(
                    "悬浮模式下播放条是右侧胶囊，不透明度跟随上面的「悬浮底栏」，这两个旋钮暂时用不上。",
                    style = LxTheme.type.meta,
                    color = colors.textTertiary,
                )
            }

            Spacer(Modifier.height(4.dp))
            // 实时模糊只作用于贴底那条底栏（顶栏磨砂由「现代化 + 有壁纸」自动决定，不归这个开关管），
            // 悬浮胶囊的模糊/折射由下面的「毛玻璃」控制。
            if (!repo.floatingBottomBar) {
                TuningSwitch(
                    label = "贴底底栏实时模糊",
                    checked = repo.blurNavBar,
                    accent = accent,
                    onChange = { repo.blurNavBar = it },
                )
            }
            TuningSwitch(
                label = "毛玻璃（悬浮形态的模糊与折射）",
                checked = repo.liquidGlass,
                accent = accent,
                onChange = { enabled ->
                    repo.liquidGlass = enabled
                    // 实时状态另有一份 prefs，一起写才会立刻生效
                    com.example.lxmusic.data.LiquidGlassSettings(context).saveEnabled(enabled)
                },
            )

            Spacer(Modifier.height(10.dp))
            // 界面缩放已经挪回「通用设置」里那一项，工坊不再重复一份（两处可调容易对不上）。
            // —— 全局观感：明暗 / 播放页封面 ——
            Text("明暗", style = LxTheme.type.meta, color = colors.textTertiary)
            Spacer(Modifier.height(6.dp))
            SegmentedRow(
                options = listOf("浅色" to "light", "深色" to "dark", "跟随系统" to "auto"),
                selected = repo.themeDarkMode,
                accent = accent,
            ) { repo.themeDarkMode = it }
            Spacer(Modifier.height(10.dp))
            if (modernSkinNow) {
                Text(
                    "播放页封面形状由主题包的「组件 → 播放页封面」决定（包优先，切到原生皮肤才由这个开关管）。",
                    style = LxTheme.type.meta,
                    color = colors.textTertiary,
                )
            } else {
                TuningSwitch(
                    label = "播放页圆角封面",
                    checked = repo.playerRoundAlbum,
                    accent = accent,
                    onChange = { repo.playerRoundAlbum = it },
                )
            }
        }
    }
}

@Composable
private fun TuningSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    valueText: String,
    onChange: (Float) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = LxTheme.type.meta,
            color = LxTheme.colors.textSecondary,
            modifier = Modifier.width(104.dp),
        )
        LxSlider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
            modifier = Modifier.weight(1f),
        )
        Text(
            valueText,
            style = LxTheme.type.meta,
            color = LxTheme.colors.textTertiary,
            modifier = Modifier.width(48.dp),
        )
    }
}

@Composable
private fun TuningSwitch(
    label: String,
    checked: Boolean,
    accent: Color,
    onChange: (Boolean) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = LxTheme.type.meta,
            color = LxTheme.colors.textSecondary,
            modifier = Modifier.weight(1f),
        )
        LxSwitch(
            checked = checked,
            onCheckedChange = onChange,
        )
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

/**
 * 工坊分组外壳。
 *
 * 现代化皮肤：跟「外观与个性化」同款卡片（白底 / 24dp 圆角 / 2dp 投影），标题放在卡内 ——
 * 之前是"裸标题 + 描边小方块"，一整页看着不像设置页，用户点名要统一。
 * 原生皮肤：完全保持工坊原来的样子，什么都不包。
 */
@Composable
private fun StudioGroupCard(content: @Composable () -> Unit) {
    if (!studioIsModern()) {
        content()
        return
    }
    val tokens = com.example.lxmusic.ui.theme.lxChromeTokens()
    // 跟设置页 / 我的页用**同一个卡片组件**，工坊里的卡和 App 里的卡长得一样。
    com.example.lxmusic.ui.theme.LxGlassCard(
        shape = tokens.groupShape,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        material = com.example.lxmusic.ui.effect.LiquidGlassTokens.cardMaterial,
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            content()
        }
    }
}

@Composable
private fun SectionGroup(title: String, content: @Composable () -> Unit) {
    val colors = LxTheme.colors
    StudioGroupCard {
        Column(Modifier.fillMaxWidth()) {
            Text(title, style = LxTheme.type.headline, color = colors.textPrimary)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

/** 当前渲染的皮肤是不是「现代化」：工坊卡片风格按它二选一。 */
@Composable
private fun studioIsModern(): Boolean =
    com.example.lxmusic.ui.theme.LocalLxChrome.current.skin ==
        com.example.lxmusic.ui.theme.LxSkin.Modern

/**
 * 可折叠分组：默认收起（用户反馈「设备观感」一直摊开、关不掉）。
 * 收起时只留一行摘要，点标题栏展开。
 */
@Composable
private fun CollapsibleSectionGroup(
    title: String,
    summary: String,
    content: @Composable () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val colors = LxTheme.colors
    StudioGroupCard {
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = LxTheme.type.headline, color = colors.textPrimary)
            Spacer(Modifier.weight(1f))
            Text(
                if (expanded) "收起" else "展开",
                style = LxTheme.type.meta,
                color = colors.textSecondary,
            )
        }
        Spacer(Modifier.height(6.dp))
        if (expanded) {
            content()
        } else {
            Text(summary, style = LxTheme.type.meta, color = colors.textTertiary)
        }
    }
    }
}

/**
 * 原生皮肤下的提示：选项会照常存进主题包，只是原生皮肤暂时不消费（先补齐界面，生效后续接）。
 */
@Composable
private fun NativeNotEffectiveNotice() {
    Text(
        "原生皮肤暂不生效：选项照样保存进主题包，切到「现代化」皮肤即可看到效果。",
        style = LxTheme.type.meta,
        color = LxTheme.colors.textTertiary,
    )
    Spacer(Modifier.height(8.dp))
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

/**
 * 工坊预览（极简版，对齐「外观与个性化」的迷你屏画法）：
 * 只画色块和横条，不画假文字、假头像、假图标；
 * 三张迷你屏（列表 / 播放页 / 我的页）并排全部可见，不用再选「预览哪一页」。
 *
 * 背景铺主题色渐变当壁纸，卡片与底栏按草稿材质画：
 *   · 玻璃  半透明 + 亮边 + 投影（能透出壁纸）
 *   · 纸面  不透明 + 细描边 + 投影
 *   · 纯平  不透明 + 无描边 + 无投影
 * 「我的页」卡片另跟随全局「我的页卡片」设置（跟随材质 / 透明）。
 */
@Composable
private fun StudioPreviewRow(
    draft: ThemePack,
    accent: Color,
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    val cardStyleNow = com.example.lxmusic.data.SettingsRepository.get(
        androidx.compose.ui.platform.LocalContext.current
    ).cardStyle
    val mineTransparent = cardStyleNow == "transparent"
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PreviewMiniScreen(0, "列表", draft, accent, dark, mineTransparent, Modifier.weight(1f))
        PreviewMiniScreen(1, "播放页", draft, accent, dark, mineTransparent, Modifier.weight(1f))
        PreviewMiniScreen(2, "我的页", draft, accent, dark, mineTransparent, Modifier.weight(1f))
    }
}

/**
 * 预览里卡片的表面三件套（底色 / 描边 / 投影），跟真实材质同一套语义。
 * 玻璃档压低了不透明度（比 MaterialSwatch 的 0.40 还透一点）并给顶部加一道高光，
 * 这样三张迷你屏的壁纸渐变能明显透出来；投影由 [previewGlassShadow] 单独画在形状外侧，
 * 不再用 Compose 的 elevation shadow（阴影会从半透明底色下面透出来发脏）。
 */
private data class PreviewLook(
    val fill: Color,
    val border: Color?,
    val elevation: Dp,
    val glass: Boolean = false,
    val sheen: Color = Color.Transparent,
    val glassShadowAlpha: Float = 0f,
)

private fun previewLook(material: PackMaterial?, dark: Boolean, fg: Color): PreviewLook {
    val base = if (dark) Color(0xFF17181A) else Color.White
    return when (material) {
        PackMaterial.Glass -> PreviewLook(
            fill = base.copy(alpha = 0.97f),
            border = fg.copy(alpha = 0.14f),
            elevation = 0.dp,
            glass = true,
            sheen = Color.White.copy(alpha = if (dark) 0.06f else 0.18f),
            glassShadowAlpha = if (dark) 0.16f else 0.08f,
        )
        PackMaterial.Paper -> PreviewLook(
            fill = base,
            border = fg.copy(alpha = 0.24f),
            elevation = 0.dp,
        )
        PackMaterial.Flat -> PreviewLook(fill = base, border = null, elevation = 0.dp)
        null -> PreviewLook(fill = Color.Transparent, border = null, elevation = 0.dp)
    }
}

/** 玻璃档专用：只在形状外侧画几层极轻的底部投影，保持浮起感又不污染半透明卡底。 */
private fun Modifier.previewGlassShadow(shape: Shape, baseAlpha: Float): Modifier = drawBehind {
    val outline = shape.createOutline(size, layoutDirection, this)
    val shadowPath = Path().apply { addOutline(outline) }
    val step = 0.7.dp.toPx()
    clipPath(shadowPath, ClipOp.Difference) {
        for (i in 1..3) {
            translate(top = step * i) {
                drawPath(shadowPath, Color.Black.copy(alpha = baseAlpha / (i + 1.5f)))
            }
        }
    }
}

@Composable
private fun PreviewSurface(
    look: PreviewLook,
    shape: Shape,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val surfaceModifier = if (look.glass) {
        modifier.previewGlassShadow(shape, look.glassShadowAlpha)
    } else {
        modifier.shadow(look.elevation, shape, clip = false)
    }
    Box(
        modifier = surfaceModifier
            .clip(shape)
            .background(look.fill)
            .then(
                if (look.glass) {
                    Modifier.background(Brush.linearGradient(listOf(look.sheen, Color.Transparent)))
                } else {
                    Modifier
                }
            )
            .then(look.border?.let { Modifier.border(1.dp, it, shape) } ?: Modifier),
    ) { content() }
}

@Composable
private fun PreviewMiniScreen(
    page: Int,
    label: String,
    draft: ThemePack,
    accent: Color,
    dark: Boolean,
    mineTransparent: Boolean,
    modifier: Modifier = Modifier,
) {
    val native = draft.skin == com.example.lxmusic.ui.design.PackSkin.Native
    val bg = if (dark) Color(0xFF0E0F10) else Color(0xFFF6F6F7)
    val fg = if (dark) Color(0xFFF2F2F3) else Color(0xFF17181A)
    val line = if (dark) Color.White.copy(alpha = 0.26f) else Color.Black.copy(alpha = 0.16f)
    val lineSoft = if (dark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.09f)
    val cardMaterial = draft.material
    val cardLook = previewLook(cardMaterial, dark, fg)
    val barLook = previewLook(draft.chromeMaterial ?: draft.material, dark, fg)
    val mineLook = previewLook(
        when {
            mineTransparent -> null
            else -> draft.material
        },
        dark, fg,
    )
    val cardShape = RoundedCornerShape((12f * draft.cornerScale).coerceIn(4f, 20f).dp)
    val itemShape = RoundedCornerShape((9f * draft.cornerScale).coerceIn(4f, 16f).dp)
    val coverShape = when (draft.coverStyle) {
        LxCoverStyle.Circle, LxCoverStyle.Vinyl -> CircleShape
        LxCoverStyle.Rounded -> RoundedCornerShape((11f * draft.cornerScale).coerceIn(4f, 18f).dp)
        LxCoverStyle.Default -> RoundedCornerShape((7f * draft.cornerScale).coerceIn(3f, 14f).dp)
    }
    val coverBrush = Brush.linearGradient(listOf(accent, accent.copy(alpha = 0.50f)))

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
                .clip(com.example.lxmusic.ui.design.LxTheme.shapes.rounded(14.dp))
                .background(bg)
                .background(
                    Brush.linearGradient(
                        listOf(
                            accent.copy(alpha = if (dark) 0.62f else 0.52f),
                            accent.copy(alpha = if (dark) 0.24f else 0.17f),
                            accent.copy(alpha = if (dark) 0.44f else 0.34f),
                        )
                    )
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 7.dp, vertical = 6.dp),
            ) {
                // 顶栏占位
                Box(
                    Modifier
                        .height(4.dp)
                        .width(26.dp)
                        .clip(RoundedCornerShape(50))
                        .background(lineSoft),
                )
                Spacer(Modifier.height(6.dp))

                if (page == 0) {
                    // ---------- 列表 ----------
                    PreviewSurface(cardLook, cardShape, Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            repeat(2) { index ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        Modifier
                                            .size(17.dp)
                                            .clip(
                                                if (index == 0) coverShape else itemShape
                                            )
                                            .background(coverBrush),
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Box(
                                            Modifier
                                                .height(4.dp)
                                                .fillMaxWidth(if (index == 0) 0.74f else 0.56f)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(line),
                                        )
                                        Box(
                                            Modifier
                                                .height(4.dp)
                                                .fillMaxWidth(if (index == 0) 0.42f else 0.32f)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(lineSoft),
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else if (page == 1) {
                    // ---------- 播放页 ----------
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(coverShape)
                                .then(
                                    if (draft.coverStyle == LxCoverStyle.Vinyl) {
                                        Modifier.background(Color(0xFF151312))
                                    } else {
                                        Modifier.background(coverBrush)
                                    }
                                )
                                .then(
                                    if (draft.coverStyle == LxCoverStyle.Vinyl) {
                                        Modifier.border(3.dp, fg.copy(alpha = 0.55f), coverShape)
                                    } else Modifier
                                ),
                        )
                        Spacer(Modifier.height(6.dp))
                        Box(
                            Modifier
                                .height(5.dp)
                                .width(40.dp)
                                .clip(RoundedCornerShape(50))
                                .background(line),
                        )
                        Spacer(Modifier.height(3.dp))
                        Box(
                            Modifier
                                .height(4.dp)
                                .width(24.dp)
                                .clip(RoundedCornerShape(50))
                                .background(lineSoft),
                        )
                        Spacer(Modifier.height(6.dp))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(50))
                                .background(lineSoft),
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(0.42f)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(accent),
                            )
                        }
                    }
                } else {
                    // ---------- 我的页 ----------
                    PreviewSurface(mineLook, cardShape, Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier
                                    .size(17.dp)
                                    .clip(itemShape)
                                    .background(accent.copy(alpha = 0.35f)),
                            )
                            Spacer(Modifier.width(5.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Box(
                                    Modifier
                                        .height(4.dp)
                                        .fillMaxWidth(0.55f)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(line),
                                )
                                Box(
                                    Modifier
                                        .height(4.dp)
                                        .fillMaxWidth(0.38f)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(lineSoft),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        repeat(4) {
                            PreviewSurface(mineLook, itemShape, Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(19.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        Modifier
                                            .height(4.dp)
                                            .fillMaxWidth(0.45f)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(line),
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.weight(1f))

                // ---------- 底栏 ----------
                if (native) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(13.dp)
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                            .background(if (dark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f)),
                    )
                } else {
                    PreviewSurface(barLook, RoundedCornerShape(50), Modifier.fillMaxWidth().height(15.dp)) {}
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = label,
            style = LxTheme.type.label,
            color = LxTheme.colors.textTertiary,
        )
    }
}

// ---------------------------------------------------------------------------
// 材质选择：三档各带一张「真实画法」的小样例，避免只看名字猜不出来
// ---------------------------------------------------------------------------

/**
 * 材质选择器：每档一行，左边是按该档位真实参数画出来的小底栏样例，
 * 右边是标题 + 一句话说明。样例故意铺在彩色渐变（模拟壁纸/封面）上，
 * 这样「玻璃能透背景 / 纸面有不透明细边 / 纯平什么都没有」一眼能看出来。
 */
@Composable
private fun MaterialPicker(
    selected: PackMaterial,
    accent: Color,
    onChange: (PackMaterial) -> Unit,
) {
    val colors = LxTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PackMaterial.entries.forEach { option ->
            val isSelected = option == selected
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(com.example.lxmusic.ui.design.LxTheme.shapes.rounded(14.dp))
                    .background(if (isSelected) accent.copy(alpha = 0.08f) else Color.Transparent)
                    .border(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) accent.copy(alpha = 0.55f) else colors.hairline.copy(alpha = 0.45f),
                        shape = com.example.lxmusic.ui.design.LxTheme.shapes.rounded(14.dp),
                    )
                    .clickable { onChange(option) }
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MaterialSwatch(material = option, accent = accent)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = option.title,
                            style = LxTheme.type.body,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) accent else colors.textPrimary,
                        )
                        if (isSelected) {
                            Spacer(Modifier.width(6.dp))
                            Box(Modifier.size(6.dp).clip(CircleShape).background(accent))
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = option.desc,
                        style = LxTheme.type.meta,
                        color = colors.textTertiary,
                    )
                }
            }
        }
    }
}

/** 按档位真实参数画的 72×46dp 小样例（渐变底 = 假壁纸，底部条 = 外壳） */
@Composable
private fun MaterialSwatch(material: PackMaterial, accent: Color) {
    val surface = MaterialTheme.colorScheme.surfaceContainer
    val borderColor = MaterialTheme.colorScheme.outline
    Box(
        modifier = Modifier
            .size(72.dp, 46.dp)
            .clip(com.example.lxmusic.ui.design.LxTheme.shapes.rounded(10.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        accent.copy(alpha = 0.90f),
                        accent.copy(alpha = 0.35f),
                        accent.copy(alpha = 0.55f),
                    )
                )
            ),
    ) {
        val barShape = com.example.lxmusic.ui.design.LxTheme.shapes.rounded(9.dp)
        val barModifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(horizontal = 6.dp)
            .padding(bottom = 6.dp)
            .fillMaxWidth()
            .height(18.dp)
            .then(
                when (material) {
                    PackMaterial.Glass -> Modifier
                        .shadow(3.dp, barShape)
                        .clip(barShape)
                        .background(surface.copy(alpha = 0.40f))
                        .border(1.dp, Color.White.copy(alpha = 0.62f), barShape)
                    PackMaterial.Paper -> Modifier
                        .shadow(4.dp, barShape)
                        .clip(barShape)
                        .background(surface)
                        .border(1.5.dp, borderColor.copy(alpha = 0.8f), barShape)
                    PackMaterial.Flat -> Modifier
                        .clip(barShape)
                        .background(surface)
                }
            )
        Box(barModifier)
    }
}