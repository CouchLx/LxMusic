package com.example.lxmusic.ui.design

/*
 * Lxmusic 设计系统 —— 组件层
 *
 * 依赖：LxDesignSystem.kt（同目录）+ coil-compose（项目已有）
 * 这些组件刻意做成"参数少、规格死"：外面改不了圆角、字号、行高，
 * 只能在三处传值：内容、点击、尾部动作。这是让 4 套行规格收敛成 1 套的唯一办法。
 */

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

// ---------------------------------------------------------------------------
// 交互底座：按下缩放 + 高亮，替代 ripple
// ---------------------------------------------------------------------------

/**
 * 统一的按下反馈：缩放到 0.985 + 一层 accentSoft。
 * 玻璃/渐变背景上 ripple 会"脏"，所以这里不用 ripple。
 */
@Composable
fun LxPressable(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = LxTheme.shapes.item,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = LxMotion.settle(),
        label = "lx-press-scale",
    )
    val highlight by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = tween(LxMotion.fast, easing = LxMotion.enter),
        label = "lx-press-highlight",
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .background(LxTheme.colors.accentSoft.copy(alpha = LxTheme.colors.accentSoft.alpha * highlight)),
    ) {
        content()
    }
}

// ---------------------------------------------------------------------------
// 封面占位：没有图片时用 accent 生成的低饱和渐变 + 首字。
// 比灰块更像"内容"，也不会引入新颜色。
// ---------------------------------------------------------------------------

@Composable
fun LxCoverPlaceholder(
    text: String,
    modifier: Modifier = Modifier,
    textStyle: androidx.compose.ui.text.TextStyle? = null,
    alpha: Float = 1f,
) {
    val accent = LxTheme.colors.accent
    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                listOf(
                    accent.copy(alpha = 0.26f * alpha),
                    accent.copy(alpha = 0.06f * alpha),
                ),
            ),
        ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text.take(1),
            style = textStyle ?: LxTheme.type.headline,
            color = accent.copy(alpha = 0.85f),
        )
    }
}

// ---------------------------------------------------------------------------
// 分区标题
// ---------------------------------------------------------------------------

@Composable
fun LxSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = LxTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = LxSpace.xl, bottom = LxSpace.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = LxTheme.type.title,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (action != null && onAction != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(LxTheme.shapes.pill)
                    .clickable(onClick = onAction)
                    .padding(horizontal = LxSpace.xs, vertical = LxSpace.xxs),
            ) {
                Text(text = action, style = LxTheme.type.meta, color = colors.textTertiary)
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = colors.textTertiary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 媒体行：全项目唯一的一套"一首歌/一个歌单"长相
// ---------------------------------------------------------------------------

@Composable
fun LxMediaRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    cover: Any? = null,
    isPlaying: Boolean = false,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = LxTheme.colors

    LxPressable(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = LxTheme.shapes.card,
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = LxSpace.row)
                .padding(horizontal = LxSpace.md, vertical = LxSpace.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(LxTheme.shapes.item)
                    .background(colors.surfaceElevated),
            ) {
                if (cover != null) {
                    AsyncImage(
                        model = cover,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    LxCoverPlaceholder(text = title, modifier = Modifier.fillMaxSize())
                }
                if (isPlaying) {
                    LxPlayingBars(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp),
                    )
                }
            }

            Spacer(Modifier.width(LxSpace.sm))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = LxTheme.type.headline,
                    color = if (isPlaying) colors.accent else colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = LxTheme.type.meta,
                        color = colors.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (trailing != null) {
                Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    trailing()
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 小件
// ---------------------------------------------------------------------------

@Composable
fun LxIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LxTheme.colors
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(LxTheme.shapes.pill)
            .background(colors.surface)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = colors.textSecondary,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
fun LxChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LxTheme.colors
    Box(
        modifier = modifier
            .clip(LxTheme.shapes.pill)
            .background(if (selected) colors.accentSoft else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            text = text,
            style = LxTheme.type.label,
            color = if (selected) colors.accent else colors.textSecondary,
            maxLines = 1,
        )
    }
}

@Composable
fun LxChipRow(
    items: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = LxSpace.pageH),
        horizontalArrangement = Arrangement.spacedBy(LxSpace.xs),
    ) {
        items(items) { item ->
            LxChip(text = item, selected = item == selected, onClick = { onSelect(item) })
        }
    }
}

/** 2×2 磁贴里的一个格子 */
@Composable
fun LxTile(
    icon: ImageVector,
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LxTheme.colors
    LxPressable(
        onClick = onClick,
        modifier = modifier,
        shape = LxTheme.shapes.card,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp)
                .background(colors.surface)
                .padding(LxSpace.md),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(LxSpace.xs))
                Text(text = label, style = LxTheme.type.meta, color = colors.textSecondary)
            }
            Text(text = value, style = LxTheme.type.title, color = colors.textPrimary)
        }
    }
}

/** 账号块：无卡片，靠留白 */
@Composable
fun LxAccountBlock(
    avatar: Any?,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LxTheme.colors
    LxPressable(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = LxTheme.shapes.card) {
        Row(
            modifier = Modifier.padding(vertical = LxSpace.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(LxTheme.shapes.pill)
                    .background(colors.accentSoft),
                contentAlignment = Alignment.Center,
            ) {
                if (avatar != null) {
                    AsyncImage(
                        model = avatar,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    LxCoverPlaceholder(
                        text = title,
                        modifier = Modifier.fillMaxSize(),
                        textStyle = LxTheme.type.title,
                    )
                }
            }
            Spacer(Modifier.width(LxSpace.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = LxTheme.type.headline, color = colors.textPrimary, maxLines = 1)
                Spacer(Modifier.height(2.dp))
                Text(text = subtitle, style = LxTheme.type.meta, color = colors.textTertiary, maxLines = 1)
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.textTertiary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 主打卡
// ---------------------------------------------------------------------------

@Composable
fun LxHeroCard(
    eyebrow: String,
    title: String,
    subtitle: String,
    cover: Any?,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = onPlay,
) {
    val colors = LxTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(200.dp)
            .clip(LxTheme.shapes.container)
            .clickable(onClick = onClick),
    ) {
        if (cover != null) {
            AsyncImage(
                model = cover,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            LxCoverPlaceholder(
                text = title,
                modifier = Modifier.fillMaxSize(),
                textStyle = LxTheme.type.title,
                alpha = 1.6f,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.15f to Color.Transparent,
                        0.60f to colors.coverScrim.copy(alpha = colors.coverScrim.alpha * 0.55f),
                        1f to colors.coverScrim,
                    ),
                ),
        )
        Column(modifier = Modifier.align(Alignment.BottomStart).padding(LxSpace.md)) {
            Text(text = eyebrow, style = LxTheme.type.label, color = Color.White.copy(alpha = 0.70f))
            Spacer(Modifier.height(LxSpace.xxs))
            Text(text = title, style = LxTheme.type.title, color = Color.White, maxLines = 1)
            Text(
                text = subtitle,
                style = LxTheme.type.meta,
                color = Color.White.copy(alpha = 0.78f),
                maxLines = 1,
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(LxSpace.md)
                .size(44.dp)
                .clip(LxTheme.shapes.pill)
                .background(Color.White.copy(alpha = 0.18f))
                .clickable(onClick = onPlay),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = "▶", style = LxTheme.type.headline, color = Color.White)
        }
    }
}

/** 横滑小卡 */
@Composable
fun LxCoverTile(
    title: String,
    subtitle: String?,
    cover: Any?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LxTheme.colors
    Column(
        modifier = modifier
            .width(120.dp)
            .clip(LxTheme.shapes.card)
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .size(120.dp)
                .clip(LxTheme.shapes.item)
                .background(colors.surfaceElevated),
        ) {
            if (cover != null) {
                AsyncImage(
                    model = cover,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                LxCoverPlaceholder(
                    text = title,
                    modifier = Modifier.fillMaxSize(),
                    textStyle = LxTheme.type.title,
                )
            }
        }
        Spacer(Modifier.height(LxSpace.xs))
        Text(
            text = title,
            style = LxTheme.type.body,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = LxTheme.type.meta,
                color = colors.textTertiary,
                maxLines = 1,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 顶栏：全项目唯一高度 56dp
// ---------------------------------------------------------------------------

@Composable
fun LxTopBar(
    title: String,
    modifier: Modifier = Modifier,
    scrolled: Boolean = false,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    val colors = LxTheme.colors
    val bg by animateFloatAsState(
        targetValue = if (scrolled) 1f else 0f,
        animationSpec = tween(LxMotion.standard, easing = LxMotion.enter),
        label = "lx-topbar-bg",
    )
    Column(modifier = modifier.fillMaxWidth().statusBarsPadding()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(colors.canvas.copy(alpha = bg))
                .padding(horizontal = LxSpace.pageH),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = if (scrolled) LxTheme.type.headline else LxTheme.type.title,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            actions?.invoke(this)
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.hairline.copy(alpha = colors.hairline.alpha * bg)),
        )
    }
}

// ---------------------------------------------------------------------------
// 播放中指示器（3 根跳动条，颜色来自 accent）
// ---------------------------------------------------------------------------

@Composable
fun LxPlayingBars(modifier: Modifier = Modifier) {
    val color = LxTheme.colors.accent
    val transition = rememberInfiniteTransition(label = "lx-eq")
    val h1 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
        label = "eq1",
    )
    val h2 by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.4f,
        animationSpec = infiniteRepeatable(tween(360), RepeatMode.Reverse),
        label = "eq2",
    )
    val h3 by transition.animateFloat(
        initialValue = 0.5f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(500), RepeatMode.Reverse),
        label = "eq3",
    )
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        listOf(h1, h2, h3).forEach { h ->
            Box(
                Modifier
                    .width(2.dp)
                    .height((12 * h).dp)
                    .clip(LxTheme.shapes.small)
                    .background(color),
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 页面脚手架：把"底部留白"这件事收进一个地方
// ---------------------------------------------------------------------------

/**
 * 用法：
 *   LxPage {
 *       item { LxTopBar(...) }        // 或 stickyHeader
 *       item { LxHeroCard(...) }
 *       item { LxSectionHeader("为你推荐") }
 *       items(songs) { LxMediaRow(...) }
 *   }
 *
 * bottomInset 由这里统一计算，页面不要再写 120/160/180。
 */
@Composable
fun LxPage(
    modifier: Modifier = Modifier,
    bottomBarHeight: Dp = 64.dp,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(LxTheme.colors.canvas),
        contentPadding = PaddingValues(
            bottom = bottomBarHeight + LxSpace.xl,
        ),
        content = content,
    )
}
// ---------------------------------------------------------------------------
// 歌曲推荐标签：三种形态由主题包的 tagStyle 决定
// ---------------------------------------------------------------------------

@Composable
fun LxSongTag(text: String, modifier: Modifier = Modifier) {
    val colors = LxTheme.colors
    when (LocalLxComponents.current.tagStyle) {
        LxTagStyle.Text -> Text(
            text = text,
            style = LxTheme.type.meta,
            color = colors.accent,
            maxLines = 1,
            modifier = modifier,
        )

        LxTagStyle.Pill -> Box(
            modifier = modifier
                .clip(LxTheme.shapes.pill)
                .background(colors.accentSoft)
                .padding(horizontal = 10.dp, vertical = 3.dp),
        ) {
            Text(text = text, style = LxTheme.type.label, color = colors.accent, maxLines = 1)
        }

        LxTagStyle.Badge, LxTagStyle.Default -> Box(
            modifier = modifier
                .clip(RoundedCornerShape(4.dp))
                .background(colors.accentSoft)
                .padding(horizontal = 5.dp, vertical = 2.dp),
        ) {
            Text(text = text, style = LxTheme.type.label, color = colors.accent, maxLines = 1)
        }
    }
}