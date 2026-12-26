package com.example.lxmusic.ui.theme
import com.example.lxmusic.ui.design.lxClickable

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * 外壳（chrome）模型 —— M1：把"两套皮肤"散落的分支收成一份数据
 *
 * 背景：项目原本有两个正交开关
 *   · theme_mode  = "modern" | "dynamic"   （现代化 / 原生）
 *   · floatingBottomBar = true | false     （悬浮胶囊 / 贴底）
 * 再加上 液态玻璃开关、是否有壁纸，一共 4 个开关的笛卡尔积，
 * 全靠各页面里的 if 拼出来，于是出现"只开悬浮底栏 → 二级页胶囊变毛玻璃"这类串味 bug。
 *
 * 本文件把它们归纳成三个**互相正交**的维度：
 *   · style    形态：Dock 贴底 / Float 悬浮         —— 只影响底栏 + 播放条的几何
 *   · material 材质：Solid / Paper / Frosted / Liquid —— 只影响表面（颜色、模糊、折射）
 *   · backdrop 背景：Flat / Album / Wallpaper        —— 只影响背景层与半透明基座
 *
 * M1 阶段：model 由旧开关**等价推导**（见 resolveLxChrome），全项目行为与之前完全一致，
 * 只是所有判断点改成读 model；`modernSkin` 是给旧分支用的兼容位，M4 删除。
 * M2 阶段：底栏/播放条合并成一套组件，由 style + material 驱动。
 * M3 阶段：material 与 backdrop 加降级规则（Liquid 需要非 Flat 背景，否则降 Frosted）。
 */

/** 皮肤套餐：两套完整的外观方案（各自带专属设置项与页面材质）。 */
enum class LxSkin {
    /** 现代化：白卡 + 大圆角 + 轻阴影 + 顶栏 haze + 悬浮胶囊 */
    Modern,

    /** 原生：主题色着色块 + 无阴影 + 贴底底栏（高度/透明度可调） */
    Native,
}

/** 底栏 + 播放条的布局形态。 */
enum class LxChromeStyle {
    /** 贴底全宽（原生观感） */
    Dock,

    /** 悬浮胶囊（现代化观感） */
    Float,
}

/** 表面材质。只描述"表面怎么处理"，不描述布局。 */
enum class LxMaterial {
    /** 实色，无模糊无折射 */
    Solid,

    /** 纸面：实色 + 轻微阴影/描边 */
    Paper,

    /** 毛玻璃：背后内容模糊 */
    Frosted,

    /** 液态玻璃：模糊 + 折射 + 高光 */
    Liquid,
}

/** 背景层。决定半透明基座与是否值得做玻璃。 */
enum class LxBackdrop {
    /** 纯主题色 */
    Flat,

    /** 播放器里的专辑封面取色 */
    Album,

    /** 用户壁纸 */
    Wallpaper,
}

/**
 * 外壳参数。
 *
 * 读取方式：`LocalLxChrome.current`。**不要在页面里再读 settingsRepository 判断皮肤**，
 * 需要新开关就在这个类里加字段，并在 MainActivity 的 resolveLxChrome 调用处接线。
 */
@Immutable
data class LxChrome(
    val skin: LxSkin = LxSkin.Modern,
    val style: LxChromeStyle = LxChromeStyle.Float,
    val material: LxMaterial = LxMaterial.Liquid,
    val backdrop: LxBackdrop = LxBackdrop.Flat,
    /**
     * 兼容位：等价于旧的 `theme_mode == "modern"`。
     * 首页卡片形状、我的页快捷卡、设置页分组卡片等仍在用它，M4 之后这些改为读
     * material/backdrop，本字段删除。
     */
    val modernSkin: Boolean = true,
    /** 底栏 / 播放条不透明度（0~1） */
    val barOpacity: Float = 1f,
    /** 底栏高度缩放（0.8~1.2） */
    val barHeightScale: Float = 1f,
    /** 是否给外壳加实时模糊/折射（底栏毛玻璃、顶栏 haze） */
    val blurEnabled: Boolean = false,
)

val LocalLxChrome = staticCompositionLocalOf { LxChrome() }

/**
 * 由现有设置推导外壳模型（M1 等价映射，行为与改造前逐位一致）。
 *
 * 等价性对照（改造前的实际行为）：
 * - 底栏二选一            ← floatingBottomBar
 * - 播放条 liquidGlass    ← liquidGlass && floatingBottomBar
 * - 播放条 frostedGlass   ← liquidGlass && !floatingBottomBar
 * - 顶栏 haze             ← themeMode == "modern" && backgroundImageUri != null
 */
fun resolveLxChrome(
    themeMode: String,
    floatingBottomBar: Boolean,
    liquidGlassEnabled: Boolean,
    blurNavBar: Boolean,
    hasWallpaper: Boolean,
    barOpacity: Float,
    barHeightScale: Float,
    hasAlbumCover: Boolean = false,
): LxChrome {
    val style = if (floatingBottomBar) LxChromeStyle.Float else LxChromeStyle.Dock
    // 与改造前 3485/3486 行两行 boolean 完全等价：
    //   悬浮布局 → 液态玻璃；贴底布局 → 毛玻璃（历史降级）；未开玻璃 → 纸面
    val material = when {
        !liquidGlassEnabled -> LxMaterial.Paper
        floatingBottomBar -> LxMaterial.Liquid
        else -> LxMaterial.Frosted
    }
    val backdrop = when {
        hasWallpaper -> LxBackdrop.Wallpaper
        hasAlbumCover -> LxBackdrop.Album
        else -> LxBackdrop.Flat
    }
    return LxChrome(
        skin = if (themeMode == "modern") LxSkin.Modern else LxSkin.Native,
        style = style,
        material = material,
        backdrop = backdrop,
        modernSkin = themeMode == "modern",
        barOpacity = barOpacity,
        barHeightScale = barHeightScale,
        blurEnabled = blurNavBar,
    )
}

// ---------------------------------------------------------------------------
// 页面材质 token：把"页面里的皮肤 if"收成一次取值
// ---------------------------------------------------------------------------

/**
 * 页面材质。**页面里不要再写 `if (modernSkin) 24.dp else 20.dp`**，
 * 统一用 `lxChromeTokens()` 取。
 *
 * 已核对：卡片(16dp)与元素(12dp)两档在两套皮肤下取值本来就相同
 * （`LxTheme.shapes.card/item` 在原生皮肤下 cornerScale=1，等于 16/12dp），
 * 所以那两处直接调 `LxTheme.shapes` 即可，不需要分支。
 * 真正有差异的只有下面 5 项。
 */
@Immutable
data class LxChromeTokens(
    /** 设置页分组卡片 / 我的页账号卡的外形 */
    val groupShape: Shape,
    /** 分组卡片底色 */
    val groupColor: Color,
    /** 分组卡片描边（null = 不画）；玻璃靠"边+影"和纸面区分，不再靠大面积透明 */
    val groupBorder: Color?,
    /** 分组卡片阴影 */
    val groupElevation: Dp,
    /** 二级页/设置项单块的底色（开关行、选择行） */
    val itemColor: Color,
    /** 二级页/设置项单块的外形 */
    val itemShape: Shape,
    /** 首页 hero 卡（专题卡片）外形 */
    val heroShape: Shape,
    /** 顶栏是否做磨砂采样（配合 backdrop == Wallpaper 使用） */
    val topBarHaze: Boolean,
)

@Composable
fun lxChromeTokens(): LxChromeTokens {
    val scheme = MaterialTheme.colorScheme
    // 现代化皮肤的卡片跟着主题包的材质档位走（用户要的"设置页底色跟随工坊材质"）。
    //
    // 第一版把卡片做成大面积半透明（0.82 / 0.72），结果壁纸直接透上来、文字发灰，
    // 而且一级设置页和二级页（各自画的渐变）观感不一样 —— 两处都被用户点了。
    // 现在：底色基本做实（玻璃 0.97），三档只靠「描边 + 投影」区分，视觉统一且可读。
    // 原生皮肤一律走原来的着色块，不看材质。
    //
    // 注意：现代分支的 group* 三项全部来自 `lxCardLook()` —— 与我的页共用同一份，
    // 这样"设置页的玻璃卡片"和"我的页的玻璃卡片"永远是同一个东西（用户点名要一致）。
    val packMaterial = com.example.lxmusic.ui.effect.LiquidGlassTokens.cardMaterial
    val skin = LocalLxChrome.current.skin
    val isDark = scheme.background.luminance() < 0.5f
    val look = lxCardLook(packMaterial)
    // 选项块也跟随材质：纸面用暖白，其余情况用纯白/深色表面
    val itemBase = if (skin == LxSkin.Modern) {
        when (packMaterial) {
            com.example.lxmusic.ui.design.PackMaterial.Paper ->
                if (isDark) Color(0xFF1A1917) else Color(0xFFFCFBF8)
            else -> if (isDark) scheme.surfaceContainerLow else Color.White
        }
    } else {
        scheme.surfaceContainerHigh
    }
    return if (skin == LxSkin.Modern) {
        LxChromeTokens(
            groupShape = com.example.lxmusic.ui.design.LxTheme.shapes.container,
            groupColor = look.fill,
            groupBorder = look.border,
            groupElevation = look.elevation,
            itemColor = itemBase,
            itemShape = com.example.lxmusic.ui.design.LxTheme.shapes.card,
            heroShape = RoundedCornerShape(20.dp),
            topBarHaze = true,
        )
    } else {
        // 原生皮肤也支持材质适配（玻璃 / 纸面 / 纯平），但保留 M3 圆角、
        // 着色块、贴底底栏与实心图标 —— 这是之前那套材质设计在原生下的位置。
        LxChromeTokens(
            groupShape = RoundedCornerShape(20.dp),
            groupColor = look.fill,
            groupBorder = look.border,
            groupElevation = look.elevation,
            itemColor = scheme.surfaceContainerHigh,
            itemShape = RoundedCornerShape(12.dp),
            heroShape = RoundedCornerShape(22.dp),
            topBarHaze = false,
        )
    }
}

// ---------------------------------------------------------------------------
// 卡片外观：我的页 / 设置页 / 工坊共用同一份「玻璃」画法
// ---------------------------------------------------------------------------

/**
 * 一张卡片的**表面三件套**：底色 / 描边 / 投影。
 *
 * 为什么要抽出来：
 * 用户反馈「我的页的玻璃卡片显示不纯净，和设置页长得不一样」。
 * 根因是两处各自写了一份数字（`mineCardLook()` 和 `lxChromeTokens()`），
 * 改了一处另一处没跟上，视觉就分叉了。现在只有一个来源：
 * **`lxCardLook()` 是唯一的卡片画法**，`LxGlassCard` 是唯一的卡片组件，
 * 设置页 / 我的页 / 工坊全都用它 —— 两边永远一致。
 *
 * 三档的差别只在「透不透 / 有没有边和影」，布局不变：
 *   · 玻璃  底色 97% 白（薄透一层）+ 30% 描边 + 8dp 投影
 *   · 纸面  全白 + 75% 描边 + 4dp 投影（一张压在内容上的卡纸）
 *   · 纯平  全白 + 无描边 + 无投影
 *   · 透明  完全不画底色也不画描边（内容直接浮在壁纸上）
 */
@Immutable
data class LxCardLook(
    /** 卡片底色（Color.Transparent = 全透明） */
    val fill: Color,
    /** 描边色（null = 不画描边） */
    val border: Color?,
    /** 投影高度（0dp = 无投影） */
    val elevation: Dp,
    /** 是否幽灵透明档：内容层据此给图标 / 文字做可读性补偿 */
    val ghost: Boolean = false,
)

/** 卡片外观档位：Standard = 跟随材质；Ghost = 透明但保留可读性保护。 */
enum class LxCardTone { Standard, Ghost }

/**
 * 卡片外观的唯一来源。
 *
 * @param material 材质档位；传 null 表示"无底"
 * @param tone Standard 跟随材质；Ghost 为透明档（卡片本身不着底，可读性由页面 wash + 内容层补偿）
 */
@Composable
fun lxCardLook(
    material: com.example.lxmusic.ui.design.PackMaterial?,
    tone: LxCardTone = LxCardTone.Standard,
): LxCardLook {
    val scheme = MaterialTheme.colorScheme
    val skin = LocalLxChrome.current.skin
    val isDark = scheme.background.luminance() < 0.5f
    // 现代化：固定白卡 / 深色卡；原生：保留 M3 着色表面作为材质底色
    val base = if (skin == LxSkin.Native) {
        scheme.surfaceContainerLow
    } else if (isDark) {
        scheme.surfaceContainerLow
    } else {
        Color.White
    }
    if (tone == LxCardTone.Ghost) {
        // 透明档：卡片本身完全不着底（不再给每块套一层白盒子，避免"盒中盒"）；
        // 可读性交给页面级浅 wash + 内容层图标 / 文字光晕
        return LxCardLook(
            fill = Color.Transparent,
            border = null,
            elevation = 0.dp,
            ghost = true,
        )
    }
    return when (material) {
        null -> LxCardLook(
            fill = Color.Transparent,
            border = null,
            elevation = 0.dp,
            ghost = true,
        )
        com.example.lxmusic.ui.design.PackMaterial.Glass -> LxCardLook(
            // 真正的玻璃：半透明 + 边光 + 投影，不再是三档都一样的白卡
            fill = base.copy(alpha = if (isDark) 0.78f else 0.88f),
            border = scheme.outline.copy(alpha = 0.45f),
            elevation = if (skin == LxSkin.Native) 6.dp else 10.dp,
        )
        com.example.lxmusic.ui.design.PackMaterial.Paper -> LxCardLook(
            // 纸面：暖白哑光 + 清晰细边 + 极轻阴影
            fill = if (skin == LxSkin.Native) base
            else if (isDark) Color(0xFF1A1917) else Color(0xFFFCFBF8),
            border = scheme.outline.copy(alpha = 0.85f),
            elevation = 2.dp,
        )
        com.example.lxmusic.ui.design.PackMaterial.Flat -> LxCardLook(
            fill = if (skin == LxSkin.Native) scheme.surfaceContainerHigh else base,
            border = null,
            elevation = 0.dp,
        )
    }
}

/**
 * **全站唯一的卡片组件**：设置页分组卡、外观页卡片、我的页账号卡/功能块、
 * 工坊分组卡全部走它。
 *
 * 为什么不用 Material3 的 `Surface`：
 * `Surface(shadowElevation = 8.dp)` 的投影是用 `graphicsLayer` 画的，
 * 配合 alpha < 1 的底色时，**投影会从半透明底色下面透出来**，
 * 卡片四角就糊成一圈灰边 —— 用户说的「玻璃卡片显示不纯净」就是这个。
 * 而且 `Surface` 的描边画在 shape 内侧，小圆角（12dp）+ 1dp 描边会把角吃掉。
 *
 * 这里改成手动画，顺序是「投影 → 底色 → 描边」：
 *   1. 投影单独一层（clip = false，shape 用同一份），不参与底色的 alpha 计算
 *   2. 底色画在不透明层上（玻璃档 0.97 只透一点点壁纸，不会脏）
 *   3. 描边画在最上层，1dp，贴着 shape 内沿 → 边缘清晰
 */
@Composable
fun LxGlassCard(
    shape: Shape,
    modifier: Modifier = Modifier,
    material: com.example.lxmusic.ui.design.PackMaterial? = null,
    tone: LxCardTone = LxCardTone.Standard,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val look = lxCardLook(material, tone)
    val clickable = if (onClick != null) Modifier.lxClickable(onClick = onClick) else Modifier
    Box(
        modifier = modifier
            .then(clickable)
            .shadow(
                elevation = look.elevation,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.10f),
                spotColor = Color.Black.copy(alpha = 0.10f),
            )
            .clip(shape)
            .background(look.fill)
            .then(
                // 玻璃档加一层极轻的顶光，让半透明卡面有「厚度」而不只是白块
                if (material == com.example.lxmusic.ui.design.PackMaterial.Glass) {
                    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                    Modifier.background(
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (dark) 0.05f else 0.22f),
                                Color.Transparent,
                            )
                        )
                    )
                } else {
                    Modifier
                }
            )
            .then(
                // 描边在最上层：小圆角也能保住一条干净的白边（玻璃的"边光"）
                look.border?.let { Modifier.border(1.dp, it, shape) } ?: Modifier
            ),
    ) {
        content()
    }
}
