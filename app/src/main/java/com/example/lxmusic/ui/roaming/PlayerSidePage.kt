package com.example.lxmusic.ui.roaming
import com.example.lxmusic.ui.design.lxClickable

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

/**
 * 播放器「侧页」：**逐行移植自 CurrentMusicX PlayerSidePage.kt**（GPL-3.0-only）。
 *
 * 之前工程里这份代码被改过（行程 1.0、阈值 45%/60%、去掉前景缩放/圆角/投影、自己加手势补丁），
 * 手感与开源项目不一致。现在 1:1 还原参考实现：
 *  · 侧页行程 SIDE_TRAVEL = .92 屏宽；松手按位置（>= 40%）或甩手（600dp/s）决定开合；
 *  · 跟手时前景播放器缩小到 0.72、按方向加 12dp 圆角 + 12dp 投影，后景侧页从 0.86 放大进来并淡入；
 *  · 手势：嵌套滚动负责「Pager 吃到头后把剩余量交给侧页」，pointerInput 负责直接拖侧页，
 *    只在边缘往外滑才开，内部滑动归 Pager / 歌词滚动。
 */
internal val PlayerSideProgress = SemanticsPropertyKey<Float>("PlayerSideProgress")
internal const val SIDE_TRAVEL = .92f

/** 兼容旧名（内容页按 SIDE_TRAVEL 让出露边）。 */
const val PLAYER_SIDE_TRAVEL = SIDE_TRAVEL

class PlayerSidePageState(private val scope: CoroutineScope) {
    private val animation = Animatable(0f)
    private var dragged by mutableStateOf<Float?>(null)
    private var settling: Job? = null
    private var targetOpen = false
    var direction by mutableFloatStateOf(1f)
        private set
    var pagerDragging by mutableStateOf(false)
        private set
    val progress get() = dragged ?: animation.value
    val active by derivedStateOf { dragged != null || progress > .0001f }

    fun begin(openingDirection: Float = direction, fromPager: Boolean = false) {
        val current = progress
        if (!active) direction = openingDirection
        pagerDragging = fromPager
        settling?.cancel()
        dragged = current
        scope.launch(start = CoroutineStart.UNDISPATCHED) { animation.stop() }
    }

    fun drag(delta: Float, travel: Float) {
        dragged?.let { dragged = (it + delta * direction / travel.coerceAtLeast(1f)).coerceIn(0f, 1f) }
    }

    fun end(velocity: Float, flingThreshold: Float, cancelled: Boolean = false) {
        if (dragged == null) return
        pagerDragging = false
        settle(if (cancelled) targetOpen else if (abs(velocity) > flingThreshold) velocity * direction > 0 else progress >= .4f)
    }

    fun close() = settle(false)

    fun returnToPager() {
        settling?.cancel()
        targetOpen = false
        pagerDragging = false
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            animation.snapTo(0f)
            dragged = null
        }
    }

    private fun settle(open: Boolean) {
        val current = progress
        settling?.cancel()
        pagerDragging = false
        targetOpen = open
        settling = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            animation.snapTo(current)
            dragged = null
            animation.animateTo(
                if (open) 1f else 0f,
                tween(
                    (320 * abs((if (open) 1f else 0f) - current)).toInt().coerceAtLeast(120),
                    easing = CubicBezierEasing(.2f, 0f, .2f, 1f)
                )
            )
        }
    }
}

/**
 * 两页都按整屏测量；拖动只改绘制层（scale / translationX / shape / shadow），布局不动。
 *
 * @param openingDirection 允许开侧页的方向：+1 = 向右滑（封面页→私人漫游），-1 = 向左滑（歌词页→歌曲介绍），0 = 该页不允许。
 * @param pagerScrolling 播放器 Pager 是否正在横滑（正在滑 Pager 时不允许从边界再拉侧页）。
 */
@Composable
fun PlayerSidePageLayout(
    state: PlayerSidePageState,
    enabled: Boolean,
    openingDirection: () -> Float,
    excludedArea: () -> LayoutCoordinates?,
    side: @Composable () -> Unit,
    pagerScrolling: () -> Boolean = { false },
    content: @Composable () -> Unit,
) {
    val gesturesEnabled by rememberUpdatedState(enabled)
    val allowedDirection by rememberUpdatedState(openingDirection)
    val scrolling by rememberUpdatedState(pagerScrolling)
    val excluded by rememberUpdatedState(excludedArea)
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val fling = with(LocalDensity.current) { 600.dp.toPx() }
    val flingThreshold by rememberUpdatedState(fling)
    // 本次手势按下那一刻允许的方向（+1/-1/0），手势结束清零。
    // 解决两个问题：
    //  1) 从封面页一次左滑到歌词页时，剩余位移不会在歌词页继续触发「歌曲详情」侧页（滑过头）；
    //  2) Pager 自身的 isScrollInProgress 在边界拖动时也可能变 true，不能再用手势中途的实时值打断侧页拖动。
    val gestureStartDirection = remember { floatArrayOf(0f) }
    val edgeScroll = remember(state) {
        object : NestedScrollConnection {
            // 先让 pager 消费滑动，到边界后剩下的距离接着驱动侧页（同一次手势不断开）
            private fun drag(delta: Float): Offset {
                val travel = (coordinates?.size?.width ?: 1) * SIDE_TRAVEL
                val before = state.progress
                state.drag(delta, travel)
                val consumed = (state.progress - before) * travel * state.direction
                if (state.progress == 0f) state.returnToPager()
                return Offset(consumed, 0f)
            }

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
                if (source == NestedScrollSource.UserInput && state.pagerDragging) drag(available.x) else Offset.Zero

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || !gesturesEnabled ||
                    state.active && !state.pagerDragging
                ) return Offset.Zero
                // 用「按下瞬间」的方向判断，而不是实时 allowedDirection：
                // 否则从封面页滑到歌词页的手势末尾会被当成歌词页左滑，直接滑出歌曲详情侧页。
                val direction = gestureStartDirection[0]
                if (direction == 0f || available.x * direction <= 0f) return Offset.Zero
                if (!state.pagerDragging) state.begin(direction, fromPager = true)
                return drag(available.x)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (!state.pagerDragging) return Velocity.Zero
                state.end(available.x, flingThreshold)
                return Velocity(available.x, 0f)
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (state.pagerDragging) state.end(available.x, flingThreshold)
                return Velocity.Zero
            }
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .semantics { this[PlayerSideProgress] = state.progress }
            .onGloballyPositioned { coordinates = it }
            .nestedScroll(edgeScroll)
            .pointerInput(state) {
                val velocity = VelocityTracker()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val initiallyOpen = state.active
                    val gestureDirection = when {
                        // 侧页已打开：沿当前方向反向拖回，不再依赖当前页码
                        initiallyOpen -> state.direction
                        scrolling() -> 0f
                        else -> allowedDirection()
                    }
                    val root = coordinates
                    val excludedAtDown = !initiallyOpen && root != null &&
                        excluded()?.takeIf { it.isAttached }?.let { area ->
                            val point = area.localPositionOf(root, down.position)
                            point.x in 0f..area.size.width.toFloat() &&
                                point.y in 0f..area.size.height.toFloat()
                        } == true
                    // 立即写入本次手势的起始方向，供 nestedScroll 路径使用；
                    // 底部进度条/控制区排除后不再从嵌套滚动里偷偷开侧页。
                    val allowGesture = gesturesEnabled && root != null &&
                        (initiallyOpen || (gestureDirection != 0f && !excludedAtDown))
                    gestureStartDirection[0] = if (allowGesture) gestureDirection else 0f
                    try {
                        if (!allowGesture) return@awaitEachGesture
                        velocity.resetTracking()
                        velocity.addPosition(down.uptimeMillis, down.position)
                        var moved = Offset.Zero
                        var started = false
                        try {
                            while (true) {
                                val change = awaitPointerEvent(PointerEventPass.Initial)
                                    .changes.firstOrNull { it.id == down.id } ?: break
                                velocity.addPosition(change.uptimeMillis, change.position)
                                if (change.isConsumed) break
                                if (!change.pressed) {
                                    if (started) {
                                        state.end(velocity.calculateVelocity().x, flingThreshold)
                                        started = false
                                        change.consume()
                                    }
                                    break
                                }
                                val delta = change.positionChange()
                                if (!started) {
                                    moved += delta
                                    val absX = abs(moved.x)
                                    val absY = abs(moved.y)
                                    val slop = viewConfiguration.touchSlop
                                    if (absX <= slop && absY <= slop) continue
                                    // 纵向优先：先达到纵向 touchSlop 直接放行给播放器下拉收起/歌词滚动
                                    if (absY > slop && absY >= absX) break
                                    if (absX <= slop) continue
                                    // 斜向（水平还不够明显压过垂直）继续观察，避免把竖滑起手误认成侧页
                                    if (absX < absY * 1.15f) continue
                                    // 只有边缘往外滑才开侧页，往内滑属于 Pager。
                                    // 注意这里只按「按下瞬间」判定的方向/是否正在滚 Pager，不在拖动中途再用
                                    // Pager.isScrollInProgress 打断自己（拖边缘时 Pager 也会把自己标记成滚动中）。
                                    if (!initiallyOpen && (moved.x * gestureDirection <= 0f ||
                                            allowedDirection() != gestureDirection)
                                    ) break
                                    state.begin(gestureDirection)
                                    started = true
                                    state.drag(moved.x - sign(moved.x) * slop, size.width * SIDE_TRAVEL)
                                } else state.drag(delta.x, size.width * SIDE_TRAVEL)
                                change.consume()
                            }
                        } finally {
                            if (started) state.end(0f, flingThreshold, cancelled = true)
                        }
                    } finally {
                        gestureStartDirection[0] = 0f
                    }
                }
            }
    ) {
        // 侧页底：参考项目在自己的玻璃 backdrop 上采样；这里用深色纯底（页面内容自重）
        Box(Modifier.matchParentSize().background(Color(0xFF19191B)))
        if (state.active) {
            Box(Modifier.fillMaxSize().graphicsLayer {
                val p = state.progress
                scaleX = .86f + .14f * p
                scaleY = scaleX
                translationX = -state.direction * size.width * .04f * (1f - p)
                alpha = .65f + .35f * p
            }) { side() }
        }
        // 前景播放器：按方向缩放 + 位移 + 圆角 + 投影；松手后落位
        Box(Modifier.fillMaxSize().graphicsLayer {
            val p = state.progress
            transformOrigin = TransformOrigin(if (state.direction > 0f) 0f else 1f, .5f)
            scaleX = 1f - .28f * p
            scaleY = scaleX
            translationX = state.direction * size.width * SIDE_TRAVEL * p
            shape = RoundedCornerShape((12f * p).dp)
            clip = p > 0f
            shadowElevation = 12.dp.toPx() * p
        }) {
            Box(Modifier.fillMaxSize().then(if (state.active) Modifier.clearAndSetSemantics {} else Modifier)) {
                content()
            }
            // 侧页打开后点前景任意处收回（只盖在缩小的播放器前景上）
            if (state.active) {
                Box(
                    Modifier
                        .matchParentSize()
                        .lxClickable(enabled = enabled, role = Role.Button, onClick = state::close)
                        .semantics { contentDescription = "返回播放页" }
                )
            }
        }
    }
}
