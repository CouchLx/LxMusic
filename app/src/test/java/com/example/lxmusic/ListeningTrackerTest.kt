package com.example.lxmusic

import com.example.lxmusic.data.listening.ListeningDelta
import com.example.lxmusic.data.listening.ListeningTracker
import com.example.lxmusic.data.listening.NowPlayingMeta
import com.example.lxmusic.data.listening.TimeBuckets
import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 听歌排行追踪器回归测试：验证「真实听歌时长」与「计次规则」不能被拖动进度条刷。
 */
class ListeningTrackerTest {

    private companion object {
        const val DAY_MS = 86_400_000L
    }

    private class FakeSink : ListeningTracker.Sink {
        var tracker: ListeningTracker? = null
        val deltas = mutableListOf<ListeningDelta>()
        val lookups = mutableListOf<String>()
        var lastCountedInDb: Long = 0L
        var autoReply = true

        override fun submit(deltas: List<ListeningDelta>) {
            this.deltas += deltas
        }

        override fun lookupLastCounted(filePath: String) {
            lookups += filePath
            if (autoReply) tracker?.onLastCountedLoaded(filePath, lastCountedInDb)
        }

        val totalMs: Long get() = deltas.sumOf { it.deltaMs }
        val totalCount: Int get() = deltas.sumOf { it.deltaCount }
        val lastDelta: ListeningDelta? get() = deltas.lastOrNull()
    }

    private class Harness(
        val dur: Long = 180_000L,
        startWall: Long = 1_700_006_400_000L
    ) {
        var elapsed = 0L
        var wall = startWall
        var pos = 0L
        var playing = true
        var speed = 1f
        var path = "song1"
        var duration = dur
        val sink = FakeSink()
        val tracker: ListeningTracker = ListeningTracker(
            elapsedNow = { elapsed },
            wallNow = { wall },
            dayStartOf = { (it / DAY_MS) * DAY_MS },
            sink = sink
        ).also { sink.tracker = it }

        fun meta(): NowPlayingMeta =
            NowPlayingMeta(path, "title-$path", "artist", null, duration)

        /** 推进一个 500ms tick；播放中位置按 speed 自然推进 */
        fun tick(stepMs: Long = 500L) {
            elapsed += stepMs
            wall += stepMs
            if (playing) pos = (pos + stepMs * speed).toLong()
            tracker.tick(
                mediaId = path,
                meta = meta(),
                isPlaying = playing,
                positionMs = pos,
                durationMs = duration,
                speed = speed
            )
        }

        fun play(ms: Long) {
            val n = (ms / 500L).toInt()
            repeat(n) { tick(500L) }
            tracker.flush()
        }

        fun pause(ms: Long) {
            playing = false
            val n = (ms / 500L).toInt()
            repeat(n) { tick(500L) }
            playing = true
        }

        fun seekTo(targetPos: Long) {
            pos = targetPos
            tracker.onSeekRequested()
        }
    }

    @Test
    fun `连续自然播放满 2 分钟计 1 次`() {
        val h = Harness(dur = 180_000L)
        h.play(121_000L) // 242 ticks
        assertEquals(1, h.sink.totalCount)
        assertTrue("total=${h.sink.totalMs}", h.sink.totalMs >= 120_000L)
        assertTrue(h.sink.totalMs <= 121_500L)
        assertEquals(1, h.sink.deltas.sumOf { it.deltaCount })
        assertTrue(h.sink.deltas.any { it.countedAtMs > 0 })
    }

    @Test
    fun `不足 2 分钟不计次`() {
        val h = Harness(dur = 180_000L)
        h.play(119_000L)
        assertEquals(0, h.sink.totalCount)
        assertTrue("total=${h.sink.totalMs}", h.sink.totalMs >= 118_000L)
    }

    @Test
    fun `60 秒短歌播满 2 3 计 1 次`() {
        val h = Harness(dur = 60_000L)
        h.play(40_500L) // 覆盖 40.5s >= 40s
        assertEquals(1, h.sink.totalCount)
    }

    @Test
    fun `拖动进度条到末尾不算听完不计次`() {
        val h = Harness(dur = 180_000L)
        h.play(5_000L)
        // 拖到结尾前 500ms
        h.seekTo(179_500L)
        h.tick(500L)
        h.tracker.onEnded()
        assertEquals(0, h.sink.totalCount)
        assertTrue("拖动不能刷时长: ${h.sink.totalMs}", h.sink.totalMs <= 5_500L)
    }

    @Test
    fun `反复来回拖动进度条不能刷次数也不能虚增时长`() {
        val h = Harness(dur = 180_000L)
        h.play(1_000L)
        repeat(60) { i ->
            h.seekTo(if (i % 2 == 0) 100_000L else 30_000L)
            h.tick(500L)
        }
        assertEquals(0, h.sink.totalCount)
        assertTrue("seek 跳变段不记时长: ${h.sink.totalMs}", h.sink.totalMs <= 1_500L)
    }

    @Test
    fun `前跳跳过内容后播完剩余部分 缺口不算覆盖且计次不足`() {
        val h = Harness(dur = 180_000L)
        h.play(2_000L)
        h.seekTo(100_000L)
        h.tick(500L)
        // 从 100s 自然播到 180s（80s < 120s 且覆盖 80s < 2/3）
        h.play(80_000L)
        h.tracker.onEnded()
        assertEquals(0, h.sink.totalCount)
        // 真实时长 ≈ 2s + 80s（seek 那一 tick 不记）≈ 82s
        assertTrue("真实时长应约 82s: ${h.sink.totalMs}", h.sink.totalMs in 80_000L..83_000L)
        assertFalse(
            "seek 到结尾不应判定自然播完",
            h.tracker.isNaturalCompletion(h.elapsed, Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)
        )
    }

    @Test
    fun `单曲循环 10 分钟冷却内最多计 1 次`() {
        val h = Harness(dur = 60_000L)
        // 第 1 遍：自然播完 60s → 计次（覆盖 2/3）
        h.play(60_000L)
        h.tracker.onTransition(h.path, h.meta(), 0L, h.duration, Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT)
        h.pos = 0L
        // 第 2 遍：紧接着重播
        h.play(60_000L)
        h.tracker.onTransition(h.path, h.meta(), 0L, h.duration, Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT)
        h.pos = 0L
        assertEquals(1, h.sink.totalCount)
        // 走过冷却时间（10 分钟）后第 3 遍
        h.pause(9 * 60_000L)
        h.play(60_000L)
        assertEquals(2, h.sink.totalCount)
    }

    @Test
    fun `暂停期间不计时且不丢会话累计`() {
        val h = Harness(dur = 180_000L)
        h.play(60_000L)
        h.tracker.onPlayingChanged(false)
        h.pause(30_000L)
        h.tracker.onPlayingChanged(true)
        h.play(61_000L)
        assertEquals(1, h.sink.totalCount)
        assertTrue("暂停 30s 不应计入: ${h.sink.totalMs}", h.sink.totalMs in 120_000L..123_000L)
    }

    @Test
    fun `未知时长的歌只按 2 分钟规则计次`() {
        val h = Harness(dur = 0L)
        h.play(119_000L)
        assertEquals(0, h.sink.totalCount)
        h.play(2_000L)
        assertEquals(1, h.sink.totalCount)
    }

    @Test
    fun `2 倍速不误判 seek 且覆盖按 2 3 计次`() {
        val h = Harness(dur = 180_000L)
        h.speed = 2f
        h.play(61_000L) // 位置推进 122s > 2/3*180s → 计次，真实墙钟 ~61s
        assertEquals(1, h.sink.totalCount)
        assertTrue("时长按真实墙钟: ${h.sink.totalMs}", h.sink.totalMs in 60_000L..62_500L)
    }

    @Test
    fun `缓冲不播放不计时`() {
        val h = Harness(dur = 180_000L)
        h.playing = false
        h.play(30_000L)
        assertEquals(0L, h.sink.totalMs)
        assertEquals(0, h.sink.totalCount)
    }

    @Test
    fun `跨午夜播放的时长分到两个自然日桶`() {
        val dayStart = 1_700_006_400_000L / DAY_MS * DAY_MS
        val h = Harness(dur = 180_000L, startWall = dayStart + DAY_MS - 10_000L)
        h.play(20_000L)
        h.tracker.onPlayingChanged(false)
        val days = h.sink.deltas.map { it.dayStartMs }.toSet()
        assertEquals(2, days.size)
        assertTrue(days.contains(dayStart))
        assertTrue(days.contains(dayStart + DAY_MS))
        assertTrue(h.sink.totalMs in 19_000L..21_000L)
    }

    @Test
    fun `自然播完判定需要无 seek 且覆盖到结尾`() {
        val h = Harness(dur = 60_000L)
        h.play(60_000L)
        assertTrue(
            h.tracker.isNaturalCompletion(h.elapsed, Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)
        )
        // 有 seek 记录后不算自然播完
        h.tracker.onSeekRequested()
        assertFalse(
            h.tracker.isNaturalCompletion(h.elapsed, Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)
        )
    }

    @Test
    fun `单日区间与周一为一周起点`() {
        // 2026-12-20 是周日（UTC 12:00 便于不跨日）
        val tz = java.util.TimeZone.getTimeZone("Asia/Shanghai")
        val cal = java.util.Calendar.getInstance(tz).apply {
            set(2026, java.util.Calendar.DECEMBER, 20, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val now = cal.timeInMillis

        val today = TimeBuckets.rangeMs(now, com.example.lxmusic.data.listening.ListeningRange.TODAY, tz)!!
        assertEquals(24 * 3600_000L, today.second - today.first)

        val week = TimeBuckets.rangeMs(now, com.example.lxmusic.data.listening.ListeningRange.WEEK, tz)!!
        assertEquals(7 * 24 * 3600_000L, week.second - week.first)
        // 周一起点：周一 00:00（2026-12-14）
        val startCal = java.util.Calendar.getInstance(tz).apply { timeInMillis = week.first }
        assertEquals(java.util.Calendar.MONDAY, startCal.get(java.util.Calendar.DAY_OF_WEEK))
        assertEquals(0, startCal.get(java.util.Calendar.HOUR_OF_DAY))

        val month = TimeBuckets.rangeMs(now, com.example.lxmusic.data.listening.ListeningRange.MONTH, tz)!!
        val monthStart = java.util.Calendar.getInstance(tz).apply { timeInMillis = month.first }
        assertEquals(java.util.Calendar.DECEMBER, monthStart.get(java.util.Calendar.MONTH))
        assertEquals(1, monthStart.get(java.util.Calendar.DAY_OF_MONTH))
    }
}
