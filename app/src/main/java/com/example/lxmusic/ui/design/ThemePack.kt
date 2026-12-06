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
    val material: PackMaterial = PackMaterial.Glass,
    /** 播放页封面形状；Default = 跟随用户自己的开关 */
    val coverStyle: LxCoverStyle = LxCoverStyle.Default,
    /** 推荐标签样式；Default = 现有样式 */
    val tagStyle: LxTagStyle = LxTagStyle.Default,
    /**
     * 皮肤套餐：Follow = 不改用户当前选择；Modern/Native = 启用该包时一并切换皮肤。
     *
     * 为什么放在包里：配色/圆角/材质这三项**只在现代化皮肤下生效**，
     * 之前包不带皮肤信息，用户在原生皮肤下改工坊完全看不到变化。
     */
    val skin: PackSkin = PackSkin.Follow,
)

/** 主题包自带的皮肤选择。 */
enum class PackSkin(val label: String) {
    /** 跟随用户当前的皮肤设置 */
    Follow("跟随当前"),
    /** 现代化：白卡 + 悬浮胶囊 + 顶栏磨砂 */
    Modern("现代化"),
    /** 原生：着色块 + 贴底底栏（包里的配色/圆角/材质不生效） */
    Native("原生"),
}

enum class PackMaterial(val label: String) {
    Glass("玻璃"),
    Paper("纸面"),
    Flat("纯平"),
}

object LxThemePacks {

    const val DEFAULT_ID = "default"

    val builtIns: List<ThemePack> = listOf(
        ThemePack(
            id = DEFAULT_ID,
            name = "晨雾玻璃",
            description = "默认的雾蓝、玻璃与标准圆角",
            seedHex = "0061A4",
            cornerScale = 1f,
            material = PackMaterial.Glass,
        ),
        ThemePack(
            id = "sakura-note",
            name = "樱色手账",
            description = "樱粉、纸面质感与更圆的卡片",
            seedHex = "C45C7A",
            cornerScale = 1.25f,
            material = PackMaterial.Paper,
        ),
        ThemePack(
            id = "celadon",
            name = "竹韵青瓷",
            description = "低饱和青绿、柔和圆角、圆形封面",
            seedHex = "3E7C6A",
            cornerScale = 1.1f,
            material = PackMaterial.Glass,
            // 演示用：这套包把播放页封面改成圆形、推荐标签改成胶囊
            coverStyle = LxCoverStyle.Circle,
            tagStyle = LxTagStyle.Pill,
        ),
        ThemePack(
            id = "graphite",
            name = "极夜石墨",
            description = "近黑中性色、方正硬朗",
            seedHex = "282E38",
            cornerScale = 0.7f,
            material = PackMaterial.Flat,
        ),
        ThemePack(
            id = "amber-cafe",
            name = "琥珀咖啡馆",
            description = "暖棕、纸面与中等圆角",
            seedHex = "8B6324",
            cornerScale = 1.0f,
            material = PackMaterial.Paper,
        ),
    )

    fun byId(id: String?): ThemePack? =
        if (id == null || id == DEFAULT_ID) null else builtIns.firstOrNull { it.id == id }

    /** 列表用：默认包排第一 */
    fun all(): List<ThemePack> = builtIns

    /** 缩略图用：由种子色推一个浅底，避免每个包都要配图 */
    fun thumbnailBackground(pack: ThemePack, dark: Boolean): Color {
        val (_, _, hue) = Oklch.fromHex(pack.seedHex)
        return if (dark) {
            Oklch.toColor(0.22f, 0.02f, hue)
        } else {
            Oklch.toColor(0.965f, 0.018f, hue)
        }
    }

    fun accentOf(pack: ThemePack): Color = Color(android.graphics.Color.parseColor("#${pack.seedHex.removePrefix("#")}"))
}
