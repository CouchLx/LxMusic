package com.example.lxmusic.ui.design

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxColors
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonColors
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.lxmusic.ui.icons.LxIcons
import com.example.lxmusic.ui.theme.LxSkin
import com.example.lxmusic.ui.theme.LocalLxChrome
import kotlin.math.abs
import kotlin.math.round

/**
 * 皮肤感知开关。
 *
 * 原生：Material3 默认 Switch（实心轨道、官方尺寸与动效）。
 * 现代化：细药丸轨道 + 白色圆点滑块，关闭态是中性浅灰 + 发丝描边；
 * 不带 M3 默认的大面积主题色，和 ChatGPT / Claude 设置页的开关语言一致。
 *
 * 页面里统一用 `LxSwitch`，不要直接写 `Switch`，否则两套皮肤又会共用同一个控件。
 */
@Composable
fun LxSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    if (LocalLxChrome.current.skin == LxSkin.Native) {
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            enabled = enabled,
        )
        return
    }

    val scheme = MaterialTheme.colorScheme
    val trackColor by animateColorAsState(
        targetValue = when {
            !enabled -> scheme.surfaceVariant.copy(alpha = 0.5f)
            checked -> scheme.primary
            else -> scheme.surfaceVariant
        },
        label = "lx-switch-track",
    )
    val thumbX by animateDpAsState(
        targetValue = if (checked) 20.dp else 2.dp,
        animationSpec = spring(
            dampingRatio = 0.82f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "lx-switch-thumb",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            checked -> Color.Transparent
            else -> scheme.outlineVariant
        },
        label = "lx-switch-border",
    )

    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = { onCheckedChange?.invoke(it) },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(44.dp)
                .height(26.dp)
                .clip(RoundedCornerShape(percent = 50))
                .background(trackColor)
                .border(1.dp, borderColor, RoundedCornerShape(percent = 50)),
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbX, y = 2.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (enabled) Color.White else Color.White.copy(alpha = 0.7f)),
            )
        }
    }
}

/**
 * 皮肤感知滑杆（与 M3 Slider 常用参数兼容，可直接替换调用点）。
 *
 * 原生：Material3 默认 Slider。
 * 现代化：4dp 细轨道 + 16dp 白底描边圆点，去除 M3 的粗轨道与大型水波纹。
 */
@Composable
fun LxSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: SliderColors = SliderDefaults.colors(),
) {
    if (LocalLxChrome.current.skin == LxSkin.Native) {
        Slider(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            enabled = enabled,
            valueRange = valueRange,
            steps = steps,
            onValueChangeFinished = onValueChangeFinished,
            colors = colors,
        )
        return
    }

    val scheme = MaterialTheme.colorScheme
    val activeColor = scheme.primary
    val inactiveColor = scheme.outlineVariant
    val rangeSpan = (valueRange.endInclusive - valueRange.start).takeIf { it != 0f } ?: 1f
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnFinished by rememberUpdatedState(onValueChangeFinished)

    fun valueAt(fraction: Float): Float {
        val f = fraction.coerceIn(0f, 1f)
        val snapped = if (steps > 0) {
            val divisions = steps + 1
            round(f * divisions) / divisions
        } else {
            f
        }
        return valueRange.start + rangeSpan * snapped
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .alpha(if (enabled) 1f else 0.4f)
            // 单一方向锁定手势：水平占优才拖滑条，纵向优先放行给外层滚动；
            // 合并点击/拖动检测，避免两个 pointerInput 与滚动容器互相抢手。
            .pointerInput(enabled, valueRange, steps) {
                if (!enabled) return@pointerInput
                val w = size.width.toFloat().coerceAtLeast(1f)
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var started = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                if (!started) {
                                    started = true
                                    latestOnValueChange(valueAt(down.position.x / w))
                                }
                                break
                            }
                            if (!started) {
                                if (change.isConsumed) break
                                val dx = abs(change.position.x - down.position.x)
                                val dy = abs(change.position.y - down.position.y)
                                val slop = viewConfiguration.touchSlop
                                if (dx > slop || dy > slop) {
                                    if (dx >= dy * 1.15f) {
                                        started = true
                                        change.consume()
                                        latestOnValueChange(valueAt(change.position.x / w))
                                    } else {
                                        // 纵向手势放行给滚动容器
                                        break
                                    }
                                }
                            } else {
                                change.consume()
                                latestOnValueChange(valueAt(change.position.x / w))
                            }
                        }
                    } finally {
                        if (started) latestOnFinished?.invoke()
                    }
                }
            },
    ) {
        val trackHeight = 4.dp.toPx()
        val thumbRadius = 7.dp.toPx()
        val centerY = size.height / 2f
        val startX = thumbRadius + 2.dp.toPx()
        val endX = size.width - thumbRadius - 2.dp.toPx()
        val fraction = ((value - valueRange.start) / rangeSpan).coerceIn(0f, 1f)
        val thumbX = startX + (endX - startX) * fraction

        drawLine(
            color = inactiveColor,
            start = Offset(startX, centerY),
            end = Offset(endX, centerY),
            strokeWidth = trackHeight,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = activeColor,
            start = Offset(startX, centerY),
            end = Offset(thumbX, centerY),
            strokeWidth = trackHeight,
            cap = StrokeCap.Round,
        )
        drawCircle(color = Color.White, radius = thumbRadius, center = Offset(thumbX, centerY))
        drawCircle(
            color = activeColor,
            radius = thumbRadius,
            center = Offset(thumbX, centerY),
            style = Stroke(width = 2.dp.toPx()),
        )
    }
}

/**
 * 皮肤感知复选框。
 * 原生：Material3 Checkbox。现代化：6dp 小圆角方框，选中填强调色 + 对勾。
 */
@Composable
fun LxCheckbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: CheckboxColors = CheckboxDefaults.colors(),
) {
    if (LocalLxChrome.current.skin == LxSkin.Native) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            enabled = enabled,
            colors = colors,
        )
        return
    }

    val scheme = MaterialTheme.colorScheme
    val boxShape = RoundedCornerShape(6.dp)
    val background by animateColorAsState(
        targetValue = if (checked) scheme.primary else Color.Transparent,
        label = "lx-checkbox-bg",
    )
    Box(
        modifier = modifier
            .size(20.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(boxShape)
            .background(background)
            .border(1.5.dp, if (checked) scheme.primary else scheme.outline, boxShape)
            .then(
                if (onCheckedChange != null) {
                    Modifier.toggleable(
                        value = checked,
                        enabled = enabled,
                        role = Role.Checkbox,
                        onValueChange = { onCheckedChange(it) },
                    )
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            Icon(
                imageVector = LxIcons.Check,
                contentDescription = null,
                tint = scheme.onPrimary,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

/**
 * 皮肤感知单选框。
 * 原生：Material3 RadioButton。现代化：细描边圆环 + 选中实心圆点。
 */
@Composable
fun LxRadioButton(
    selected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: RadioButtonColors = RadioButtonDefaults.colors(),
) {
    if (LocalLxChrome.current.skin == LxSkin.Native) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            colors = colors,
        )
        return
    }

    val scheme = MaterialTheme.colorScheme
    val ringColor = if (selected) scheme.primary else scheme.outline
    Box(
        modifier = modifier
            .size(20.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(CircleShape)
            .then(
                if (onClick != null) {
                    Modifier.selectable(
                        selected = selected,
                        enabled = enabled,
                        role = Role.RadioButton,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(20.dp)) {
            val stroke = 1.6.dp.toPx()
            drawCircle(
                color = ringColor,
                radius = size.minDimension / 2f - stroke / 2f,
                style = Stroke(width = stroke),
            )
            if (selected) {
                drawCircle(color = scheme.primary, radius = size.minDimension * 0.26f)
            }
        }
    }
}

/**
 * 皮肤感知筛选胶囊。
 * 原生：Material3 FilterChip（沿用调用方配色）。
 * 现代化：全圆胶囊；未选中中性浅灰底，选中强调色底。
 */
@Composable
fun LxFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    shape: Shape = FilterChipDefaults.shape,
    colors: SelectableChipColors = FilterChipDefaults.filterChipColors(),
) {
    val interactionSource = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interactionSource, 0.94f, enabled)
    val pressModifier = modifier.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
    if (LocalLxChrome.current.skin == LxSkin.Native) {
        FilterChip(
            selected = selected,
            onClick = onClick,
            label = label,
            modifier = pressModifier,
            enabled = enabled,
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            shape = shape,
            colors = colors,
            interactionSource = interactionSource,
        )
        return
    }

    val scheme = MaterialTheme.colorScheme
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = label,
        modifier = pressModifier,
        enabled = enabled,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(percent = 50),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = scheme.surfaceVariant,
            labelColor = scheme.onSurfaceVariant,
            iconColor = scheme.onSurfaceVariant,
            disabledContainerColor = scheme.surfaceVariant.copy(alpha = 0.5f),
            disabledLabelColor = scheme.onSurfaceVariant.copy(alpha = 0.38f),
            selectedContainerColor = scheme.primary,
            selectedLabelColor = scheme.onPrimary,
            selectedLeadingIconColor = scheme.onPrimary,
            selectedTrailingIconColor = scheme.onPrimary,
            disabledSelectedContainerColor = scheme.onSurface.copy(alpha = 0.12f),
        ),
    )
}

/**
 * 皮肤感知对话框。
 * 原生：原封不动走 Material3 AlertDialog。
 * 现代化：纯白底 + 24dp 圆角 + 无 tonal 染色，标题/正文为中性色。
 */
@Composable
fun LxAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    dismissButton: (@Composable () -> Unit)? = null,
    containerColor: Color = AlertDialogDefaults.containerColor,
    titleContentColor: Color = AlertDialogDefaults.titleContentColor,
    textContentColor: Color = AlertDialogDefaults.textContentColor,
) {
    if (LocalLxChrome.current.skin == LxSkin.Native) {
        AlertDialog(
            onDismissRequest = onDismissRequest,
            confirmButton = confirmButton,
            dismissButton = dismissButton,
            title = title,
            text = text,
            containerColor = containerColor,
            titleContentColor = titleContentColor,
            textContentColor = textContentColor,
        )
        return
    }

    val scheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        dismissButton = dismissButton,
        title = title,
        text = text,
        containerColor = scheme.surface,
        iconContentColor = scheme.primary,
        titleContentColor = scheme.onSurface,
        textContentColor = scheme.onSurfaceVariant,
        tonalElevation = 0.dp,
    )
}
