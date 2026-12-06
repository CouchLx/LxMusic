package com.example.lxmusic.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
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
    return when (LocalLxChrome.current.skin) {
        LxSkin.Modern -> LxChromeTokens(
            groupShape = RoundedCornerShape(24.dp),
            groupColor = if (scheme.background.luminance() < 0.5f) {
                scheme.surfaceContainerLow
            } else {
                Color.White
            },
            groupElevation = 2.dp,
            itemColor = if (scheme.background.luminance() < 0.5f) {
                scheme.surfaceContainerLow
            } else {
                Color.White
            },
            itemShape = RoundedCornerShape(16.dp),
            heroShape = com.example.lxmusic.ui.design.LxTheme.shapes.container,
            topBarHaze = true,
        )

        LxSkin.Native -> LxChromeTokens(
            groupShape = RoundedCornerShape(20.dp),
            groupColor = scheme.surfaceContainerHigh,
            groupElevation = 0.dp,
            itemColor = scheme.surfaceContainerHigh,
            itemShape = RoundedCornerShape(12.dp),
            heroShape = RoundedCornerShape(22.dp),
            topBarHaze = false,
        )
    }
}
