package com.example.lxmusic.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.lxmusic.ui.design.LxTheme

/*
 * LXMusic 设计 token —— 唯一来源
 *
 * 2026-12-06 UI 整治第 1 步：项目里原先有 4 套"设计系统"（ui/theme、LxDesignSystem、
 * LxComponents、CommonComponents），其中后两套从未被调用。本文件是**圆角与间距**的
 * 唯一取值表，新代码一律用这里的 token，不要再写 LxRadius.md 这种字面量。
 *
 * 为什么是这些数值：来源于全项目实测的最高频取值
 *   RoundedCornerShape：12(95) 8(47) 16(36) 24(26) 20(14) 4(15)
 *   间距 dp：16(379) 12(330) 8(325) 4(219) 20(203) 24(169) 32(31)
 * 所以 scale 直接对齐这组值，迁移时**视觉零变化**；10/14/18 这类离群值先保留，
 * 等设计评审统一后再动（改动会有像素级差异，不能机械替换）。
 *
 * 字号：不要新建一套，直接用 MaterialTheme.typography（见 Theme.kt），
 * 需要微调时优先 copy(fontWeight=…) 而不是 copy(fontSize=…)。
 */

/**
 * 圆角梯度（Shape，可直接给 shape= / clip() / 卡片）。
 *
 * 全部从当前主题的 `LxTheme.shapes` 取：现代化皮肤下随主题包 `cornerScale` 统一缩放，
 * 原生皮肤 cornerScale 恒为 1 → 与固定值完全一致。
 * 新增代码建议直接用 `LxTheme.shapes.xxx`（container/card/item/small/xxl/pill），
 * 老的 `LxRadius.*` 保留为兼容别名。
 */
object LxRadius {
    /** 徽标、进度条、小点 */
    val xs: Shape @Composable get() = LxTheme.shapes.xs
    /** 列表行、封面、输入框 */
    val sm: Shape @Composable get() = LxTheme.shapes.small
    /** 卡片、弹窗内容块（全项目最高频） */
    val md: Shape @Composable get() = LxTheme.shapes.item
    /** 浮起卡片、sheet 内的分区容器 */
    val lg: Shape @Composable get() = LxTheme.shapes.card
    /** 大容器、hero 卡、磁贴 */
    val xl: Shape @Composable get() = LxTheme.shapes.container
    /** 整片浮层、底部 sheet 顶盖 */
    val xxl: Shape @Composable get() = LxTheme.shapes.xxl
    /** 胶囊 */
    val pill: Shape = RoundedCornerShape(percent = 50)
}

/** 间距梯度（4pt 网格）。用于 padding / spacedBy / Spacer。 */
object LxSpacing {
    val xxs: Dp = 2.dp
    val xs: Dp = 4.dp
    val s: Dp = 8.dp
    val m: Dp = 12.dp
    val l: Dp = 16.dp
    val xl: Dp = 20.dp
    val xxl: Dp = 24.dp
    val xxxl: Dp = 32.dp

    /** 页面左右统一边距 */
    val pageHorizontal: Dp = 16.dp
}

/** 常用尺寸（组件级，不是间距）。避免 .size(40.dp) 到处写。 */
object LxSize {
    val iconXs: Dp = 16.dp
    val iconS: Dp = 18.dp
    val iconM: Dp = 20.dp
    val iconL: Dp = 24.dp
    val coverS: Dp = 40.dp
    val coverM: Dp = 48.dp
    val coverL: Dp = 52.dp
    val touchTarget: Dp = 44.dp
}
