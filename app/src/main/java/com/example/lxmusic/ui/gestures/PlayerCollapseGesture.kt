package com.example.lxmusic.ui.gestures

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.Velocity

/**
 * 播放页「下拉收起」手势的唯一状态机。
 *
 * 两条输入路径共用它，避免两套检测器同时驱动同一个 morph 进度：
 *  1. 指针路径：封面页 / 固定顶栏 / 控制区等没有纵向滚动子节点的区域（方向锁定后直接跟手）；
 *  2. 嵌套滚动路径：歌词列表滚到最顶后继续下拉时，把消费剩下的纵向位移交给它（滚动优先）。
 *
 * 同一时刻只允许一个手势处于 active，结束/取消也只会回调一次。
 */
internal class PlayerCollapseGesture {
    /** 当前是否允许发起收起（例如漫游侧页打开时禁用，避免把播放器收走）。 */
    var canStart: () -> Boolean = { true }

    /** 开始拖动：接管 morph 进度（从当前值续接，不重置）。 */
    var onStart: () -> Unit = {}

    /** 纵向位移（px）：手指向下为正，驱动进度减少。 */
    var onDrag: (Float) -> Unit = {}

    /** 松手：传入纵向速度（px/s）。 */
    var onEnd: (Float) -> Unit = {}

    /** 手势被系统取消：回弹到展开态。 */
    var onCancel: () -> Unit = {}

    val velocityTracker = VelocityTracker()

    var active: Boolean = false
        private set

    fun start() {
        if (active) return
        active = true
        onStart()
    }

    fun drag(deltaY: Float) {
        if (!active) return
        onDrag(deltaY)
    }

    fun end() {
        if (!active) return
        active = false
        onEnd(velocityTracker.calculateVelocity().y)
    }

    fun cancel() {
        if (!active) return
        active = false
        onCancel()
    }

    fun resetVelocity(x: Float, y: Float, timeMillis: Long) {
        velocityTracker.resetTracking()
        velocityTracker.addPosition(timeMillis, Offset(x, y))
    }

    fun addVelocitySample(x: Float, y: Float, timeMillis: Long) {
        velocityTracker.addPosition(timeMillis, Offset(x, y))
    }
}

/**
 * 把可滚动内容（歌词列表）在顶部继续下拉的剩余位移接入收起手势。
 *
 * - 未处于收起手势时完全不拦截，滚动列表照常工作；
 * - 只有子节点消费完仍剩下的向下位移（也就是列表已经在最顶）才会开启收起；
 * - 收起一旦开始就由本连接接管纵向位移，中途反向拉回也能平稳回弹。
 */
internal class PlayerCollapseNestedScrollConnection(
    private val gesture: PlayerCollapseGesture
) : NestedScrollConnection {

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || !gesture.active) return Offset.Zero
        if (available.y == 0f) return Offset.Zero
        gesture.drag(available.y)
        return Offset(0f, available.y)
    }

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource
    ): Offset {
        if (source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
        if (!gesture.active) {
            if (!gesture.canStart()) return Offset.Zero
            gesture.start()
        }
        gesture.drag(available.y)
        return Offset(0f, available.y)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (!gesture.active) return Velocity.Zero
        // 收起手势期间吞掉纵向惯性，交给 morph 自己 settle
        return Velocity(0f, available.y)
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        if (!gesture.active) return Velocity.Zero
        gesture.end()
        return Velocity(available.x, available.y)
    }
}
