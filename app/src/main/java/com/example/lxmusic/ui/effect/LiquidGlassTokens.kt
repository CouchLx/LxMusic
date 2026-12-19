package com.example.lxmusic.ui.effect

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.lxmusic.ui.design.PackMaterial

/**
 * 材质参数（唯一来源），由主题包的 [PackMaterial] 档位驱动。
 *
 * 标定来源：NPatch（7723mod/NPatch）的同款实现——表面 0.40 + 模糊 4dp + lens(24/24) + vibrancy，
 * 实机观感就是"透但读不清字、边缘有折射和亮边"。
 *
 * 2026-11-28 实机走过的弯路：
 * - 0.40 + 8dp：模糊过头，背景被抹成均匀色块，整条像实心灰板；
 * - 0.10 + 2dp：表面太清，底下标题清晰可读，只剩一圈白边；
 * 结论：可读性交给表面色，质感交给轻模糊 + 边缘折射，两者不要互相顶替。
 *
 * 顺序必须是 colorFilter → blur → lens（vibrancy() → blur() → lens()）。
 *
 * 现在这些值是 Compose 状态：主题包切换时（玻璃 / 纸面 / 纯平）改一次，
 * 底栏、播放条、顶栏会自动重组，不需要重启。
 */
object LiquidGlassTokens {

    /** 当前外壳材质档位（底栏 / 播放条） */
    var material: PackMaterial by mutableStateOf(PackMaterial.Glass)
        private set

    /** 当前卡片材质档位（设置页 / 我的页 / 工坊的卡片表面），与外壳材质独立 */
    var cardMaterial: PackMaterial by mutableStateOf(PackMaterial.Glass)
        private set

    fun applyCardMaterial(next: PackMaterial) {
        cardMaterial = next
    }

    /** 大块玻璃（底栏 / 播放条 / 胶囊）的表面色 alpha */
    var SurfaceAlpha: Float by mutableStateOf(0.40f)
        private set

    /** 大块玻璃的模糊半径：超过 ~6dp 背景形状就开始消失 */
    var SurfaceBlur: Dp by mutableStateOf(4.dp)
        private set

    /** 小控件（顶栏圆钮）的模糊半径 */
    var ControlBlur: Dp by mutableStateOf(3.dp)
        private set

    /** 外壳透镜：height = 边缘折射带宽度（必须 ≤ 角半径），amount = 放大强度 */
    var ShellLensHeight: Dp by mutableStateOf(24.dp)
        private set
    var ShellLensAmount: Dp by mutableStateOf(24.dp)
        private set

    /** 顶栏圆钮：角半径 21dp，height 必须 ≤ 21dp */
    var ControlLensHeight: Dp by mutableStateOf(18.dp)
        private set
    var ControlLensAmount: Dp by mutableStateOf(18.dp)
        private set

    /** 移动指示器（水滴）：对齐官方 LiquidBottomTabs */
    val IndicatorLensHeight: Dp = 10.dp
    val IndicatorLensAmount: Dp = 14.dp

    /** 指示器按下时的果冻形变缩放（官方 pressedScale = 78/56） */
    const val IndicatorPressedScale = 78f / 56f

    /** 边缘高光宽度 */
    val HighlightWidth: Dp = 0.6.dp

    /** 边光 / 内侧暗边 / 投影的强度倍率：纸面与纯平要收敛，否则像塑料片 */
    private var highlightScale: Float by mutableStateOf(1f)
    private var innerShadowScale: Float by mutableStateOf(1f)
    private var shadowStrength: Float by mutableStateOf(1f)

    /** 描边强度（0 = 不画描边）：毛玻璃关闭后的回退路径也要靠它区分纸面 / 纯平 */
    val BorderScale: Float get() = highlightScale

    /** 投影强度（0 = 不画投影） */
    val ShadowScale: Float get() = shadowStrength

    /** 表面不透明度（1 = 完全不透明）：毛玻璃关闭时没有模糊，仍要保留"透不透"的差别 */
    val SurfaceOpacity: Float get() = SurfaceAlpha

    /** 玻璃表面色：保留主题色相；[opacity] 承接「底栏/播放条不透明度」滑杆 */
    fun surfaceColor(base: Color, isDark: Boolean, opacity: Float = 1f): Color {
        val alpha = SurfaceAlpha * opacity.coerceIn(0f, 1f)
        return base.copy(alpha = alpha.coerceIn(0f, 1f))
    }

    /** 边缘高光强度（玻璃的"边光"）：细而亮才对，宽了会变成一圈白漆 */
    fun highlightAlpha(isDark: Boolean): Float =
        (if (isDark) 0.75f else 0.90f) * highlightScale

    /** 内侧暗边：玻璃"厚度"的来源，缺了会像贴纸 */
    val InnerShadowRadius: Dp = 10.dp

    fun innerShadowAlpha(isDark: Boolean): Float =
        (if (isDark) 0.22f else 0.12f) * innerShadowScale

    /** 投影：玻璃浮在内容之上要有一点点坠落感，但不能重 */
    fun shadowColor(isDark: Boolean): Color =
        Color.Black.copy(alpha = (if (isDark) 0.14f else 0.07f) * shadowStrength)

    /** 玻璃表面上的主题微光，保持一点点品牌色但不改玻璃观感 */
    fun tintWash(primary: Color, isDark: Boolean): Color =
        primary.copy(alpha = if (isDark) 0.06f else 0.05f)

    /** 换档：主题包切换时调用 */
    fun applyPreset(next: PackMaterial) {
        material = next
        when (next) {
            PackMaterial.Glass -> {
                SurfaceAlpha = 0.40f
                SurfaceBlur = 4.dp
                ControlBlur = 3.dp
                ShellLensHeight = 24.dp
                ShellLensAmount = 24.dp
                ControlLensHeight = 18.dp
                ControlLensAmount = 18.dp
                highlightScale = 1f
                innerShadowScale = 1f
                shadowStrength = 1f
            }
            // 纸面：完全不透明（之前 0.92 会透出底图，和"纯平"几乎分不出来），
            // 差别改由「细边 + 内侧暗边 + 轻阴影」承担 —— 观感是一张压在内容上的卡纸。
            PackMaterial.Paper -> {
                SurfaceAlpha = 1f
                SurfaceBlur = 0.dp
                ControlBlur = 0.dp
                ShellLensHeight = 0.dp
                ShellLensAmount = 0.dp
                ControlLensHeight = 0.dp
                ControlLensAmount = 0.dp
                highlightScale = 0.38f
                innerShadowScale = 0.26f
                shadowStrength = 0.9f
            }
            // 纯平：完全不透明 + 无描边无阴影，和纸面的区别就是"没有任何边缘装饰"
            PackMaterial.Flat -> {
                SurfaceAlpha = 1f
                SurfaceBlur = 0.dp
                ControlBlur = 0.dp
                ShellLensHeight = 0.dp
                ShellLensAmount = 0.dp
                ControlLensHeight = 0.dp
                ControlLensAmount = 0.dp
                highlightScale = 0f
                innerShadowScale = 0f
                shadowStrength = 0f
            }
        }
    }
}
