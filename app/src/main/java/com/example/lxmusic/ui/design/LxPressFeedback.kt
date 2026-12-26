package com.example.lxmusic.ui.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Indication
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material.ripple.RippleAlpha

/**
 * 按压缩放反馈（替代 Material 灰色水波）。
 *
 * 设计目标：
 * - 默认全局关闭 ripple（见 [LxMusicTheme] 里的 LocalRippleConfiguration / LocalIndication）；
 * - 真正可点的卡片、按钮、图标统一用「按下轻微收缩 + 松手回弹」反馈；
 * - 设置页这种一条一条的选项列表保留原生水波（由 [LxDefaultRippleProvider] 恢复）。
 *
 * 缩放档位：卡片/表面 0.97、文字按钮 0.94、图标按钮 0.90。
 */
private const val CARD_PRESS_SCALE = 0.97f
private const val TEXT_BUTTON_PRESS_SCALE = 0.94f
private const val ICON_BUTTON_PRESS_SCALE = 0.90f

/** 无动画 Indication：给主题层覆盖 LocalIndication，彻底去掉普通 clickable 的水波 */
internal object LxNoIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        object : Modifier.Node() {}

    override fun hashCode(): Int = -0x4C584E4F // 固定常量，避免哈希变化

    override fun equals(other: Any?): Boolean = other === this
}

/**
 * 恢复 Material3 默认水波（给设置页选项列表用）。
 * 全局主题关闭了 ripple，这里只把设置页子树恢复成原生按压水波。
 */
@Composable
fun LxDefaultRippleProvider(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalIndication provides ripple(),
        androidx.compose.material3.LocalRippleConfiguration provides RippleConfiguration(),
        content = content,
    )
}

/** 根据 InteractionSource 的按压态返回缩放系数（按钮/卡片共用） */
@Composable
internal fun rememberPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = CARD_PRESS_SCALE,
    enabled: Boolean = true,
): Float {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 800f),
        label = "lxPressScale",
    )
    return scale
}

/**
 * 按压缩放 + 无水波的 clickable。
 * 与 `Modifier.clickable` 常用参数兼容；`indication` 参数仅为替换旧调用时保留，统一忽略。
 */
@Composable
fun Modifier.lxClickable(
    enabled: Boolean = true,
    onClickLabel: String? = null,
    role: Role? = null,
    interactionSource: MutableInteractionSource? = null,
    indication: Indication? = null,
    pressedScale: Float = CARD_PRESS_SCALE,
    onClick: () -> Unit,
): Modifier {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val scale = rememberPressScale(source, pressedScale, enabled)
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = source,
            indication = null,
            enabled = enabled,
            onClickLabel = onClickLabel,
            role = role,
            onClick = onClick,
        )
}

/** 按压缩放 + 无水波的 combinedClickable（长按条目用） */
@Composable
fun Modifier.lxCombinedClickable(
    enabled: Boolean = true,
    onClickLabel: String? = null,
    role: Role? = null,
    onLongClickLabel: String? = null,
    interactionSource: MutableInteractionSource? = null,
    indication: Indication? = null,
    pressedScale: Float = CARD_PRESS_SCALE,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
): Modifier {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val scale = rememberPressScale(source, pressedScale, enabled)
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .combinedClickable(
            interactionSource = source,
            indication = null,
            enabled = enabled,
            onClickLabel = onClickLabel,
            role = role,
            onLongClickLabel = onLongClickLabel,
            onClick = onClick,
            onLongClick = onLongClick,
        )
}

/** 按压缩放 + 无水波的 selectable（单选列表/场景格） */
@Composable
fun Modifier.lxSelectable(
    selected: Boolean,
    enabled: Boolean = true,
    role: Role? = null,
    interactionSource: MutableInteractionSource? = null,
    pressedScale: Float = CARD_PRESS_SCALE,
    onClick: () -> Unit,
): Modifier {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val scale = rememberPressScale(source, pressedScale, enabled)
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .selectable(
            selected = selected,
            interactionSource = source,
            indication = null,
            enabled = enabled,
            role = role,
            onClick = onClick,
        )
}

/** 带按压缩放的 DropdownMenuItem */
@Composable
fun LxDropdownMenuItem(
    text: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interactionSource, 0.98f, enabled)
    DropdownMenuItem(
        text = text,
        onClick = onClick,
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        enabled = enabled,
        interactionSource = interactionSource,
    )
}

/** 带按压缩放的 Material3 圆形图标按钮（替代 85 处 IconButton 默认水波） */
@Composable
fun LxIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: IconButtonColors? = null,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interactionSource, ICON_BUTTON_PRESS_SCALE, enabled)
    IconButton(
        onClick = onClick,
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        enabled = enabled,
        colors = colors ?: IconButtonDefaults.iconButtonColors(),
        interactionSource = interactionSource,
        content = content,
    )
}

/** 带按压缩放的 Material3 FilledTonalIconButton（网易云/QQ 首页漫游播放键等） */
@Composable
fun LxFilledTonalIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape? = null,
    colors: IconButtonColors? = null,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interactionSource, ICON_BUTTON_PRESS_SCALE, enabled)
    FilledTonalIconButton(
        onClick = onClick,
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        enabled = enabled,
        shape = shape ?: CircleShape,
        colors = colors ?: IconButtonDefaults.filledTonalIconButtonColors(),
        interactionSource = interactionSource,
        content = content,
    )
}

/** 带按压缩放的 Material3 SmallFloatingActionButton（回到顶部等） */
@Composable
fun LxSmallFloatingActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = androidx.compose.material3.contentColorFor(containerColor),
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interactionSource, ICON_BUTTON_PRESS_SCALE, true)
    SmallFloatingActionButton(
        onClick = onClick,
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        shape = CircleShape,
        containerColor = containerColor,
        contentColor = contentColor,
        interactionSource = interactionSource,
        content = content,
    )
}

/** 带按压缩放的 Material3 TextButton */
@Composable
fun LxTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues? = null,
    colors: ButtonColors? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interactionSource, TEXT_BUTTON_PRESS_SCALE, enabled)
    TextButton(
        onClick = onClick,
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        enabled = enabled,
        shape = ButtonDefaults.textShape,
        colors = colors ?: ButtonDefaults.textButtonColors(),
        contentPadding = contentPadding ?: ButtonDefaults.TextButtonContentPadding,
        interactionSource = interactionSource,
        content = content,
    )
}

/** 带按压缩放的 Material3 Button */
@Composable
fun LxButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors? = null,
    contentPadding: PaddingValues? = null,
    shape: Shape? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interactionSource, TEXT_BUTTON_PRESS_SCALE, enabled)
    Button(
        onClick = onClick,
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        enabled = enabled,
        shape = shape ?: ButtonDefaults.shape,
        colors = colors ?: ButtonDefaults.buttonColors(),
        contentPadding = contentPadding ?: ButtonDefaults.ContentPadding,
        interactionSource = interactionSource,
        content = content,
    )
}

/** 带按压缩放的 Material3 OutlinedButton */
@Composable
fun LxOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors? = null,
    shape: Shape? = null,
    contentPadding: PaddingValues? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interactionSource, TEXT_BUTTON_PRESS_SCALE, enabled)
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        enabled = enabled,
        shape = shape ?: ButtonDefaults.outlinedShape,
        colors = colors ?: ButtonDefaults.outlinedButtonColors(),
        contentPadding = contentPadding ?: ButtonDefaults.ContentPadding,
        interactionSource = interactionSource,
        content = content,
    )
}

/** 带按压缩放的 Material3 Surface(onClick)（卡片/列表项整块收缩） */
@Composable
fun LxPressSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape? = null,
    color: Color? = null,
    contentColor: Color? = null,
    tonalElevation: Dp = 0.dp,
    shadowElevation: Dp = 0.dp,
    border: BorderStroke? = null,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interactionSource, CARD_PRESS_SCALE, enabled)
    val resolvedColor = color ?: MaterialTheme.colorScheme.surface
    val resolvedContentColor = contentColor ?: contentColorFor(resolvedColor)
    Surface(
        onClick = onClick,
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        enabled = enabled,
        shape = shape ?: RectangleShape,
        color = resolvedColor,
        contentColor = resolvedContentColor,
        tonalElevation = tonalElevation,
        shadowElevation = shadowElevation,
        border = border,
        interactionSource = interactionSource,
        content = content,
    )
}
