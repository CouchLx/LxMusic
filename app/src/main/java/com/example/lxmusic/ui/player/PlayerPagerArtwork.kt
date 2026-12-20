package com.example.lxmusic.ui.player

import coil.compose.AsyncImagePainter
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text
import coil.compose.rememberAsyncImagePainter
import kotlin.math.roundToInt

/**
 * 播放器「封面页 ↔ 歌词页」共享飞行动画 —— 移植自 CurrentMusicX 的 `PlayerPagerArtwork.kt`。
 *
 * 参考项目在横滑 Pager 的两页之间只画一个浮层：大封面 / 歌名 / 歌手
 * 沿同一条二次贝塞尔弧线（`playerElementArc`，控制点在下方 20dp）从封面页位置
 * 连续飞到歌词页顶部的小封面 + 歌名/歌手位置，文字用两端缓存的 TextLayoutResult
 * 交错混合（`drawPlayerSharedText`，BlendMode.Plus 避免交叉淡化发灰），逐帧只改
 * 绘制变换、不重新排版，所以跟手且丝滑。
 *
 * 我们这版为了不动现有功能（黑胶唱片样式、切歌滑动动画、横屏等），做成「混合端点」：
 *   · 只在 Pager 处于两页之间（0 < progress < 1）时叠一层浮层；
 *   · 两端的原生封面 / 文字在飞行期间临时透明，停稳后由原生组件显示；
 *   · 两端矩形都相对各自的页面坐标测量（不受 Pager 滑动影响，和参考一致）。
 */

enum class PlayerPagerRole { COVER, LYRICS }

enum class PlayerFlightPiece { COVER, TITLE, SUBTITLE }

/** 端点文字的排版快照（捕获一次真实排版，飞行时只做缩放/混合，不重新 layout）。 */
class PlayerSharedTextSnapshot(var text: String) {
    var layout: TextLayoutResult? by mutableStateOf(null)
    val ready get() = layout?.layoutInput?.text?.text == text
}

/**
 * 记录两端（封面页 / 歌词页头部）的封面矩形与标题/歌手排版。
 * 坐标全部相对各自页面（用 `page.localPositionOf(child, ...)`），因此与 Pager 滑动无关。
 */
class PlayerPagerArtworkState {
    var enabled: Boolean = true

    private val nodeCoords = mutableStateMapOf<Pair<PlayerPagerRole, PlayerFlightPiece>, LayoutCoordinates>()
    // 两套参考坐标系：
    //  · 封面页端点：相对「封面页自己的坐标」(page0.localPositionOf)，页面随 Pager 滑动也不影响；
    //  · 歌词页端点（在顶部固定栏里）：相对 Pager 外层 Box (referenceRoot)，静止不动。
    // 两者在停稳时与浮层绘制坐标（Pager 外层 Box）完全一致。
    private var referenceRoot: LayoutCoordinates? = null
    private var coverPageCoords: LayoutCoordinates? = null
    private val lastRects = mutableMapOf<Pair<PlayerPagerRole, PlayerFlightPiece>, Rect>()

    var coverStart by mutableStateOf<Rect?>(null)
    var coverEnd by mutableStateOf<Rect?>(null)
    var titleStart by mutableStateOf<Rect?>(null)
    var titleEnd by mutableStateOf<Rect?>(null)
    var subtitleStart by mutableStateOf<Rect?>(null)
    var subtitleEnd by mutableStateOf<Rect?>(null)

    internal val titleSnapshots = mutableStateMapOf<PlayerPagerRole, PlayerSharedTextSnapshot>()
    internal val subtitleSnapshots = mutableStateMapOf<PlayerPagerRole, PlayerSharedTextSnapshot>()

    val ready: Boolean
        get() = enabled && coverStart != null && coverEnd != null

    internal fun setReferenceRoot(coordinates: LayoutCoordinates) {
        if (coordinates.isAttached) {
            referenceRoot = coordinates
            recomputeRects()
        }
    }

    internal fun setCoverPage(coordinates: LayoutCoordinates) {
        if (coordinates.isAttached) {
            coverPageCoords = coordinates
            recomputeRects()
        }
    }

    internal fun recordRect(role: PlayerPagerRole, piece: PlayerFlightPiece, child: LayoutCoordinates) {
        if (!enabled) return
        nodeCoords[role to piece] = child
        recomputeRects()
    }

    /** 节点/页面坐标谁先回调不确定：先存起来，任一更新就整体重算一遍。 */
    private fun recomputeRects() {
        fun rect(role: PlayerPagerRole, piece: PlayerFlightPiece): Rect? {
            val base = (if (role == PlayerPagerRole.COVER) coverPageCoords else referenceRoot)
                ?.takeIf { it.isAttached } ?: return lastRects[role to piece]
            val child = nodeCoords[role to piece]?.takeIf { it.isAttached } ?: return lastRects[role to piece]
            val pos = base.localPositionOf(child, Offset.Zero)
            val r = Rect(pos, Size(child.size.width.toFloat(), child.size.height.toFloat()))
            lastRects[role to piece] = r
            return r
        }
        rect(PlayerPagerRole.COVER, PlayerFlightPiece.COVER)?.let { coverStart = it }
        rect(PlayerPagerRole.LYRICS, PlayerFlightPiece.COVER)?.let { coverEnd = it }
        rect(PlayerPagerRole.COVER, PlayerFlightPiece.TITLE)?.let { titleStart = it }
        rect(PlayerPagerRole.LYRICS, PlayerFlightPiece.TITLE)?.let { titleEnd = it }
        rect(PlayerPagerRole.COVER, PlayerFlightPiece.SUBTITLE)?.let { subtitleStart = it }
        rect(PlayerPagerRole.LYRICS, PlayerFlightPiece.SUBTITLE)?.let { subtitleEnd = it }
    }

    internal fun recordLayout(role: PlayerPagerRole, subtitle: Boolean, text: String, layout: TextLayoutResult) {
        val map = if (subtitle) subtitleSnapshots else titleSnapshots
        val snap = map.getOrPut(role) { PlayerSharedTextSnapshot(text) }
        snap.text = text
        snap.layout = layout
    }
}

/** 封面/文字端点记录（覆盖页封面用）。 */
fun Modifier.playerFlightEndpoint(
    state: PlayerPagerArtworkState,
    role: PlayerPagerRole,
    piece: PlayerFlightPiece,
): Modifier = onGloballyPositioned { state.recordRect(role, piece, it) }

/**
 * 参与共享飞行的原生文字：正常排版/无障碍由原生 Text 负责；
 * 飞行期间隐藏（alpha=0），由浮层按两端快照混合绘制。
 */
@Composable
fun PlayerFlightText(
    text: String,
    state: PlayerPagerArtworkState,
    role: PlayerPagerRole,
    piece: PlayerFlightPiece,
    hidden: () -> Boolean,
    color: Color,
    fontSize: TextUnit,
    fontWeight: FontWeight,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
    textAlign: TextAlign = TextAlign.Unspecified,
    overflow: TextOverflow = TextOverflow.Ellipsis,
) {
    val subtitle = piece == PlayerFlightPiece.SUBTITLE
    val snapshot = remember(role, subtitle) { PlayerSharedTextSnapshot(text) }
    SideEffect {
        snapshot.text = text
        val map = if (subtitle) state.subtitleSnapshots else state.titleSnapshots
        map[role] = snapshot
    }
    DisposableEffect(state, role, subtitle, snapshot) {
        onDispose {
            val map = if (subtitle) state.subtitleSnapshots else state.titleSnapshots
            if (map[role] === snapshot) map.remove(role)
        }
    }
    Text(
        text = text,
        modifier = modifier
            .playerFlightEndpoint(state, role, piece)
            .graphicsLayer { alpha = if (hidden()) 0f else 1f },
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight,
        maxLines = maxLines,
        overflow = overflow,
        textAlign = textAlign,
        onTextLayout = { snapshot.layout = it },
    )
}

/** 同一套二次弧线：控制点在 (end.x, start.y) 与 (start.x, end.y) 之间弯出去（同参考 playerElementArc）。 */
internal fun playerElementArc(start: Rect, end: Rect, progress: Float, bend: Float): Rect {
    val p = progress.coerceIn(0f, 1f)
    val arc = 4 * p * (1 - p) * bend
    val center = start.center * (1 - p) + end.center * p + Offset(arc * .5f, -arc)
    val size = Size(start.width * (1 - p) + end.width * p, start.height * (1 - p) + end.height * p)
    return Rect(center - Offset(size.width / 2, size.height / 2), size)
}

internal data class PlayerTextDrawMetrics(val layouts: List<TextLayoutResult?>, val advances: List<Float>?)

/** 两端文字字号不同 → 先归一化字形步进，再按权重混合，避免跳字/叠影（同参考）。 */
internal fun playerTextDrawMetrics(layouts: List<TextLayoutResult?>): PlayerTextDrawMetrics {
    val present = layouts.filterNotNull()
    var end = present.minOfOrNull { it.getLineEnd(0, visibleEnd = true) } ?: 0
    val reference = present.firstOrNull()?.layoutInput?.text?.text.orEmpty()
    for (index in 0 until end) {
        if (present.any { it.layoutInput.text.text[index] != reference[index] }) {
            end = index; break
        }
    }
    if (end < 2 || present.any { it.getHorizontalPosition(0, true) != 0f }) return PlayerTextDrawMetrics(layouts, null)
    val advances = layouts.map { layout ->
        if (layout == null) 0f else layout.getBoundingBox(end - 1).right - layout.getBoundingBox(0).left
    }
    return PlayerTextDrawMetrics(
        layouts,
        advances.takeIf { widths -> layouts.indices.all { layouts[it] == null || widths[it] > 0f } }
    )
}

/** 在给定矩形内按权重混合绘制两端文字（BlendMode.Plus 取最大覆盖，不叠灰）。 */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPlayerSharedText(
    rect: Rect,
    metrics: PlayerTextDrawMetrics,
    opacity: List<Float>,
    paint: Paint,
    alpha: Float = 1f,
    color: Color = Color.Unspecified,
) {
    val (layouts, advances) = metrics
    val font = layouts.indices.sumOf { index ->
        ((layouts[index]?.layoutInput?.style?.fontSize?.value ?: 0f) * opacity[index]).toDouble()
    }.toFloat()
    if (font <= 0f) return
    val advance = advances?.let { widths ->
        layouts.indices.sumOf { index ->
            (widths[index] * font / (layouts[index]?.layoutInput?.style?.fontSize?.value ?: 1f) * opacity[index]).toDouble()
        }.toFloat()
    }
    val baseline = layouts.indices.sumOf { index ->
        ((layouts[index]?.firstBaseline ?: 0f) * opacity[index]).toDouble()
    }.toFloat()
    drawContext.canvas.saveLayer(rect, paint)
    clipRect(rect.left, rect.top, rect.right, rect.bottom) {
        layouts.forEachIndexed { index, layout ->
            if (layout != null && opacity[index] > 0f) {
                val scale = font / layout.layoutInput.style.fontSize.value
                val top = rect.top + baseline - layout.firstBaseline * scale
                val horizontalScale = if (advance != null && advances != null) advance / advances[index] else scale
                withTransform({ translate(rect.left, top); scale(horizontalScale, scale, Offset.Zero) }) {
                    drawText(layout, color = color, alpha = opacity[index] * alpha, blendMode = BlendMode.Plus)
                }
            }
        }
    }
    drawContext.canvas.restore()
}

/**
 * 共享封面 / 歌名 / 歌手的浮层：只在 Pager 两页之间（0<progress<1）渲染。
 * 绘制在 Pager 同尺寸的 Box 里，坐标系与页面坐标一致。
 */
@Composable
fun PlayerPagerArtworkOverlay(
    state: PlayerPagerArtworkState,
    painter: AsyncImagePainter,
    progress: () -> Float,
    rotationDegrees: () -> Float,
    startCorner: Dp,
    endCorner: Dp,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val bend = with(density) { 20.dp.toPx() }
    val startCornerPx = with(density) { startCorner.toPx() }
    val endCornerPx = with(density) { endCorner.toPx() }
    // ⚠️ 必须始终组合 Canvas，并把进度/端点/旋转全部放到绘制阶段读取：
    // 否则滑动起止时真实封面已经在 graphicsLayer（绘制阶段）隐藏，而浮层要等下一帧重组
    // 才出现/消失，中间会空一帧 → 肉眼就是「闪一下」。
    Canvas(modifier.fillMaxSize()) {
        if (!state.enabled) return@Canvas
        val p = progress().coerceIn(0f, 1f)
        if (p <= 0.0005f || p >= 0.9995f) return@Canvas
        val coverStart = state.coverStart ?: return@Canvas
        val coverEnd = state.coverEnd ?: return@Canvas
        val coverRect = playerElementArc(coverStart, coverEnd, p, bend)
        val cornerPx = startCornerPx * (1f - p) + endCornerPx * p
        val coverPath = Path().apply {
            addRoundRect(RoundRect(coverRect, CornerRadius(cornerPx, cornerPx)))
        }
        val rot = rotationDegrees()
        rotate(rot, pivot = coverRect.center) {
            // 封面：按当前弧线矩形 + 插值圆角裁切；封面页旋转时保持连续旋转
            // （黑胶样式页内翻页也只飞圆形封面，不把黑胶大圆盘带到歌词页小封面上）
            clipPath(coverPath) {
                translate(left = coverRect.left, top = coverRect.top) {
                    with(painter) {
                        draw(
                            size = Size(
                                coverRect.width.coerceAtLeast(1f),
                                coverRect.height.coerceAtLeast(1f)
                            )
                        )
                    }
                }
            }
        }
    }
}
