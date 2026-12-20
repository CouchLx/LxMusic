package com.example.lxmusic.ui.design

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * 主题包：一套可命名、可切换、可分享的「配色 + 形状 + 材质」。
 *
 * 当前版本只承载三样东西（够跑通整条链路）：
 *   · 色相/彩度  → LxPalette 推出整套 ColorScheme
 *   · cornerScale → LxShapes 推出整套圆角
 *   · material    → 质感档位（后续接 LiquidGlassTokens）
 *
 * 后续加字段（背景图、字体、组件形态）都往这个数据类上加，不动调用方。
 */
@Immutable
data class ThemePack(
    val id: String,
    val name: String,
    val description: String,
    /** 主色种子，用于 LxPalette 推导整套配色 */
    val seedHex: String,
    /** 圆角系数：1.0 = 设计默认 */
    val cornerScale: Float = 1f,
    /** 卡片材质（设置页/我的页/工坊卡片表面） */
    val material: PackMaterial = PackMaterial.Glass,
    /** 外壳材质（底栏/播放条）；null = 跟随 [material] */
    val chromeMaterial: PackMaterial? = null,
    /** 播放页封面形状；Default = 跟随用户自己的开关 */
    val coverStyle: LxCoverStyle = LxCoverStyle.Default,
    /** 推荐标签样式；Default = 现有样式 */
    val tagStyle: LxTagStyle = LxTagStyle.Default,
    /**
     * 皮肤套餐：Follow = 不改用户当前选择；Modern/Native = 启用该包时一并切换皮肤。
     *
     * 为什么放在包里：圆角 / 材质 / 组件形态这三项**只在现代化皮肤下生效**，
     * 之前包不带皮肤信息，用户在原生皮肤下改工坊完全看不到变化。
     * （配色是例外：种子色两套皮肤都下发，原生下走 materialkolor。）
     */
    val skin: PackSkin = PackSkin.Follow,
)

/** 主题包自带的皮肤选择。 */
enum class PackSkin(val label: String) {
    /** 跟随用户当前的皮肤设置 */
    Follow("跟随当前"),
    /** 现代化：白卡 + 悬浮胶囊 + 顶栏磨砂 */
    Modern("现代化"),
    /**
     * 原生：着色块 + 贴底底栏。
     *
     * 注意：**配色（seedHex）在原生皮肤下仍然生效**（用 materialkolor 从种子色推整套配色，
     * 见 MainActivity 里 seedColorHex 不分皮肤下发）；不生效的只有圆角系数、材质档位、
     * 封面/标签组件形态 —— 这三项走 isModernThemeActive 门禁。
     */
    Native("原生"),
}

/**
 * 外壳材质档位。
 *
 * 三档的差别只在**表面怎么画**，不改布局；而且只有「现代化皮肤 + 悬浮底栏 + 毛玻璃开」
 * 这条玻璃渲染链路才会画出来（纸面 / 纯平会把表面画成不透明实色，所以观感差别在
 * 描边与阴影，而不是"透明度不同"）。
 *
 * @param label 主题包列表 chip 用的短标签
 * @param title 工坊里选项的标题
 * @param desc  一句话说明，给用户判断用
 */
enum class PackMaterial(
    val key: String,
    val label: String,
    val title: String,
    val desc: String,
) {
    Glass(
        key = "glass",
        label = "玻璃",
        title = "透光玻璃",
        desc = "半透明卡面 + 边光 + 轻投影：能透出背后的壁纸与背景；外壳需搭配毛玻璃。",
    ),
    Paper(
        key = "paper",
        label = "纸面",
        title = "哑光纸面",
        desc = "暖白不透明 + 细描边：像一张压在页面上的卡纸，没有折射。",
    ),
    Flat(
        key = "flat",
        label = "纯平",
        title = "纯色平面",
        desc = "纯白实心：没有描边、没有阴影、没有高光，最干净。",
    ),
    ;

    companion object {
        fun fromKey(value: String?): PackMaterial =
            entries.firstOrNull { it.key == value } ?: Glass
    }
}

object LxThemePacks {

    const val DEFAULT_ID = "default"

    /**
     * 五套默认主题包：色相拉开（蓝 / 粉 / 青绿 / 石墨 / 暖棕），
     * 材质、圆角、封面与标签形态也各自错开，切换时能一眼看出区别。
     */
    val builtIns: List<ThemePack> = listOf(
        ThemePack(
            id = DEFAULT_ID,
            name = "晨雾玻璃",
            description = "雾蓝、透光玻璃与标准圆角",
            seedHex = "4A7BA6",
            cornerScale = 1f,
            material = PackMaterial.Glass,
        ),
        ThemePack(
            id = "sakura-note",
            name = "樱色手账",
            description = "樱粉、纸面手账感、圆润卡片与文字标签",
            seedHex = "C97B93",
            cornerScale = 1.25f,
            material = PackMaterial.Paper,
            coverStyle = LxCoverStyle.Rounded,
            tagStyle = LxTagStyle.Text,
        ),
        ThemePack(
            id = "celadon",
            name = "竹韵青瓷",
            description = "低饱和青绿、柔和圆角、圆形封面与胶囊标签",
            seedHex = "4E8A78",
            cornerScale = 1.1f,
            material = PackMaterial.Glass,
            coverStyle = LxCoverStyle.Circle,
            tagStyle = LxTagStyle.Pill,
        ),
        ThemePack(
            id = "graphite",
            name = "极夜石墨",
            description = "近黑中性色、方正硬朗、纯平材质与角标标签",
            seedHex = "2E3440",
            cornerScale = 0.7f,
            material = PackMaterial.Flat,
            coverStyle = LxCoverStyle.Rounded,
            tagStyle = LxTagStyle.Badge,
        ),
        ThemePack(
            id = "amber-cafe",
            name = "琥珀咖啡馆",
            description = "暖棕、纸面质感、黑胶封面与胶囊标签",
            seedHex = "B07A45",
            cornerScale = 1.0f,
            material = PackMaterial.Paper,
            coverStyle = LxCoverStyle.Vinyl,
            tagStyle = LxTagStyle.Pill,
        ),
    )

    fun byId(id: String?): ThemePack? =
        if (id == null || id == DEFAULT_ID) null else builtIns.firstOrNull { it.id == id }

    /** 列表用：默认包排第一 */
    fun all(): List<ThemePack> = builtIns

    /** 缩略图底：按材质给一点区分（玻璃中性灰 / 纸面暖白 / 纯平纯白），主色仍由圆点表达 */
    fun thumbnailBackground(pack: ThemePack, dark: Boolean): Color = when (pack.material) {
        PackMaterial.Paper -> if (dark) Color(0xFF1A1917) else Color(0xFFFCFBF8)
        PackMaterial.Flat -> if (dark) Color(0xFF111214) else Color(0xFFFFFFFF)
        PackMaterial.Glass -> if (dark) Color(0xFF17181A) else Color(0xFFF6F6F7)
    }

    fun accentOf(pack: ThemePack): Color = Color(android.graphics.Color.parseColor("#${pack.seedHex.removePrefix("#")}"))
}
