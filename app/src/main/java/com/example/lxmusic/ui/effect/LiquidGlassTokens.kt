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

    /** 当前材质档位 */
    var material: PackMaterial by mutableStateOf(PackMaterial.Glass)
        private set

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
    private var shadowScale: Float by mutableStateOf(1f)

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
        Color.Black.copy(alpha = (if (isDark) 0.14f else 0.07f) * shadowScale)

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
                shadowScale = 1f
            }
            // 纸面：几乎不透明，没有折射，只留一圈细边
            PackMaterial.Paper -> {
                SurfaceAlpha = 0.92f
                SurfaceBlur = 0.dp
                ControlBlur = 0.dp
                ShellLensHeight = 0.dp
                ShellLensAmount = 0.dp
                ControlLensHeight = 0.dp
                ControlLensAmount = 0.dp
                highlightScale = 0.28f
                innerShadowScale = 0.18f
                shadowScale = 0.7f
            }
            // 纯平：完全不透明，没有边光没有暗边，只有一层很轻的投影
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
                shadowScale = 0.45f
            }
        }
    }
}
