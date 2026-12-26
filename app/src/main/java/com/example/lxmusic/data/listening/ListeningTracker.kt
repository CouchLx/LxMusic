package com.example.lxmusic.data.listening

import android.os.SystemClock
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** 听歌统计的可调参数（集中在这里，便于后续根据真实使用调参） */
object ListeningRules {
    const val MIN_LISTEN_FOR_COUNT_MS = 120_000L   // 规则 A：真实出声 ≥ 2 分钟
    const val RATIO_NUMERATOR = 2                  // 规则 B：媒体覆盖 ≥ 2/3 × duration
    const val RATIO_DENOMINATOR = 3
    const val COUNT_COOLDOWN_MS = 10 * 60_000L     // 同一首歌两次计次最小间隔（跨会话、跨进程）
    const val SEEK_BACK_TOLERANCE_MS = 500L        // 位置回退超过它 = seek
    const val SEEK_FWD_SLACK_MS = 1_000L           // 前跳超过 expected + max(1s, expected/2) = seek
    const val MAX_TRACKED_SPEED = 2.0f             // 与 MAX_SOUND_SPEED 一致
    const val MAX_SEGMENT_MS = 2_000L              // 单段墙钟上限（主线程冻结/时钟异常保护）
    const val POLL_INTERVAL_MS = 500L
    const val FLUSH_INTERVAL_MS = 15_000L          // 播放中周期落盘
    const val NATURAL_END_SEEK_GUARD_MS = 1_500L   // 结束前多久内有 seek → 不算自然播完
    const val NATURAL_END_TOLERANCE_MS = 1_500L    // 覆盖到 duration-1.5s 视为到结尾
    const val WRAP_TO_START_TOLERANCE_MS = 2_000L  // 从结尾回到 [0,2s] 视为重播开始
}

/** 服务侧从 MediaItem 提取的当前曲目元数据（不依赖 ViewModel 的 SongInfo） */
data class NowPlayingMeta(
    val filePath: String,
    val title: String,
    val artist: String,
    val albumArtUri: String?,
    val durationMs: Long
)

/**
 * 一次落盘增量。
 * dayStartMs 是该段时长归属的自然日本地零点；deltaCount 为本次新增计次（0 或 1）。
 * nowMs 用于写 lastPlayedAt；countedAtMs 仅在本次计次时非 0。
 */
data class ListeningDelta(
    val filePath: String,
    val title: String,
    val artist: String,
    val albumArtUri: String?,
    val durationMs: Long,
    val dayStartMs: Long,
    val deltaMs: Long,
    val deltaCount: Int,
    val nowMs: Long,
    val countedAtMs: Long
)

fun MediaItem?.toNowPlayingMeta(durationMs: Long): NowPlayingMeta? {
    val item = this ?: return null
    val path = item.mediaId.takeIf { it.isNotBlank() } ?: return null
    return NowPlayingMeta(
        filePath = path,
        title = item.mediaMetadata.title?.toString().orEmpty(),
        artist = item.mediaMetadata.artist?.toString().orEmpty(),
        albumArtUri = item.mediaMetadata.artworkUri?.toString(),
        durationMs = durationMs
    )
}

/**
 * 真实收听追踪状态机。所有方法必须在同一线程（主线程）调用。
 *
 * 会话（session）= 一次对同一 filePath 的连续播放：
 *  - 切歌 / 单曲循环 REPEAT / 播完重播 / 再次点同一首（PLAYLIST_CHANGED）→ 旧会话结束、开新会话；
 *  - 暂停再恢复、缓冲、被焦点/电话打断 → 同一会话（会话累计不清零）。
 *
 * 计次：会话满足 (sessionAudibleMs >= 120s) 或 (duration > 0 && sessionCoveredMs >= 2/3 * duration)
 *      且该会话尚未计次、且距上次计次 >= COUNT_COOLDOWN_MS。
 * 计次只由阈值触发，从不因「到达结尾」触发 —— 结构上排除 seek 到末尾刷次数。
 *
 * 时长用「真实出声的墙钟时间」（isPlaying 为真时的 elapsedRealtime 增量）累计，
 * 位置差只用于校验该段是否自然推进：seek 会抬升覆盖基线但不给覆盖加分。
 */
class ListeningTracker(
    private val elapsedNow: () -> Long = { SystemClock.elapsedRealtime() },
    private val wallNow: () -> Long = { System.currentTimeMillis() },
    private val dayStartOf: (Long) -> Long = { TimeBuckets.dayStartMs(it) },
    private val onNaturalCompletion: (NowPlayingMeta) -> Unit = {},
    private val sink: Sink
) {
    interface Sink {
        fun submit(deltas: List<ListeningDelta>)
        fun lookupLastCounted(filePath: String)
    }

    // ---- 会话 ----
    private var path: String? = null
    private var meta: NowPlayingMeta? = null
    private var sessionDurationMs: Long = 0
    private var sessionAudibleMs: Long = 0
    private var sessionCoveredMs: Long = 0
    private var maxReachedPosMs: Long = 0
    private var counted: Boolean = false

    // ---- 轮询状态（elapsedRealtime 基准）----
    private var playing: Boolean = false
    private var lastTickElapsed: Long = 0
    private var lastPosMs: Long = 0
    private var lastSpeed: Float = 1f
    private var lastSeekElapsed: Long = Long.MIN_VALUE

    // ---- 未落盘增量 ----
    private var pendingMs: Long = 0
    private var pendingCount: Int = 0
    private var pendingDayStartMs: Long = 0
    private var lastFlushElapsed: Long = 0

    // ---- 跨进程冷却缓存 / 异步查询去重 ----
    private val lastCountedCache = mutableMapOf<String, Long>()
    private val lookupRequested = mutableSetOf<String>()

    // ==================== 会话生命周期 ====================

    fun beginSession(mediaId: String, meta: NowPlayingMeta, positionMs: Long, durationMs: Long) {
        endSession()
        val now = elapsedNow()
        path = mediaId
        this.meta = meta.copy(durationMs = durationMs)
        sessionDurationMs = durationMs.coerceAtLeast(0)
        sessionAudibleMs = 0
        sessionCoveredMs = 0
        // 从中间位置起播（唱片架「继续播放」/恢复队列）：起点之前的内容不算「听过」
        maxReachedPosMs = positionMs.coerceAtLeast(0)
        lastPosMs = positionMs.coerceAtLeast(0)
        lastTickElapsed = now
        lastFlushElapsed = now
        playing = false
        counted = false
        lastSeekElapsed = Long.MIN_VALUE
        pendingMs = 0; pendingCount = 0; pendingDayStartMs = 0
        if (path !in lastCountedCache && lookupRequested.add(mediaId)) sink.lookupLastCounted(mediaId)
    }

    private fun endSession() {
        if (path != null) {
            evaluateCount()
            flush()
        }
        path = null
        meta = null
        sessionDurationMs = 0
        sessionAudibleMs = 0
        sessionCoveredMs = 0
        maxReachedPosMs = 0
        counted = false
        playing = false
        pendingMs = 0; pendingCount = 0; pendingDayStartMs = 0
        lastPosMs = 0
        lastSeekElapsed = Long.MIN_VALUE
        lastTickElapsed = elapsedNow()
    }

    /** 切歌过渡回调：先结算旧曲尾巴，再开新会话 */
    fun onTransition(
        mediaId: String?,
        meta: NowPlayingMeta?,
        positionMs: Long,
        durationMs: Long,
        reason: Int
    ) {
        val now = elapsedNow()
        if (path != null) {
            if (playing) {
                val tail = (now - lastTickElapsed).coerceIn(0, ListeningRules.MAX_SEGMENT_MS)
                if (tail > 0) accrue(tail, wallNow())
            }
            val natural = isNaturalCompletion(now, reason)
            val oldMeta = this.meta
            evaluateCount()
            flush()
            if (natural && oldMeta != null) onNaturalCompletion(oldMeta)
        }
        endSession()
        if (!mediaId.isNullOrBlank() && meta != null) {
            beginSession(mediaId, meta, positionMs.coerceAtLeast(0), durationMs.coerceAtLeast(0))
        }
    }

    /** 播放器 onIsPlayingChanged：精确切分出声段（暂停那一刻结算到 now） */
    fun onPlayingChanged(isPlaying: Boolean) {
        val now = elapsedNow()
        if (path == null) {
            playing = isPlaying
            lastTickElapsed = now
            return
        }
        when {
            playing && !isPlaying -> {
                val wall = (now - lastTickElapsed).coerceIn(0, ListeningRules.MAX_SEGMENT_MS)
                if (wall > 0) accrue(wall, wallNow())
                evaluateCount()
                playing = false
                lastTickElapsed = now
                flush()
            }
            !playing && isPlaying -> {
                playing = true
                lastTickElapsed = now
                // 故意不更新 lastPosMs：下一 tick 的位置差会校验「暂停期间是否 seek 过」
            }
        }
    }

    /** 播放器 onPlaybackStateChanged(STATE_ENDED)：只评估/落盘，绝不以「到结尾」直接计次 */
    fun onEnded() {
        val now = elapsedNow()
        if (path == null) return
        val natural = isNaturalCompletion(now, Player.MEDIA_ITEM_TRANSITION_REASON_AUTO, viaEnded = true)
        evaluateCount()
        flush()
        playing = false
        lastTickElapsed = now
        if (natural) meta?.let(onNaturalCompletion)
    }

    /** 来自 sessionPlayer 的 seekTo* 覆写：标记本 tick 段内含用户 seek */
    fun onSeekRequested() {
        lastSeekElapsed = elapsedNow()
    }

    fun onLastCountedLoaded(filePath: String, lastCountedAtMs: Long) {
        val old = lastCountedCache[filePath] ?: 0L
        lastCountedCache[filePath] = max(old, lastCountedAtMs)
    }

    // ==================== 500ms 轮询（唯一累计入口） ====================

    fun tick(
        mediaId: String?,
        meta: NowPlayingMeta?,
        isPlaying: Boolean,
        positionMs: Long,
        durationMs: Long,
        speed: Float
    ) {
        val now = elapsedNow()
        val pos = positionMs.coerceAtLeast(0)
        val dur = durationMs.coerceAtLeast(0)

        // 1) 轮询兜底：漏掉 transition 回调时的切歌
        if (!mediaId.isNullOrBlank() && mediaId != path) {
            onTransition(mediaId, meta, pos, dur, Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED)
            return
        }
        val cur = path ?: run {
            if (!mediaId.isNullOrBlank() && meta != null) {
                beginSession(mediaId, meta, pos, dur)
            }
            playing = isPlaying
            lastTickElapsed = now
            lastPosMs = pos
            lastSpeed = speed
            return
        }

        // 2) 生效时长迟到（在线曲 READY 后才有 duration）
        if (dur > 0 && dur != sessionDurationMs) {
            sessionDurationMs = dur
            meta?.let { this.meta = it.copy(durationMs = dur) }
        }

        // 3) 播放态在两次 tick 之间变化（回调缺失兜底）：本段不补记
        if (isPlaying != playing) {
            playing = isPlaying
            lastTickElapsed = now
            lastPosMs = pos
            lastSpeed = speed
            return
        }

        // 4) 暂停/缓冲/ENDED：位置若变化只可能是暂停期间 seek → 抬覆盖基线，不记时长
        if (!isPlaying) {
            if (abs(pos - lastPosMs) > 300L) {
                maxReachedPosMs = max(maxReachedPosMs, cappedPos(pos))
                lastSeekElapsed = now
            }
            lastPosMs = pos
            lastTickElapsed = now
            lastSpeed = speed
            return
        }

        // 5) 正在出声：先处理「播完从头重播」（队列结束后再点播放 / 漏掉的单曲循环回绕）
        val wrappedToStart = sessionDurationMs > 0 &&
            lastPosMs >= sessionDurationMs - ListeningRules.WRAP_TO_START_TOLERANCE_MS &&
            pos <= ListeningRules.WRAP_TO_START_TOLERANCE_MS
        if (wrappedToStart) {
            val oldPath = cur
            val oldMeta = this.meta
            val oldDur = sessionDurationMs
            evaluateCount()
            flush()
            endSession()
            if (oldMeta != null) beginSession(oldPath, oldMeta, pos, oldDur)
            playing = true
            lastTickElapsed = now
            lastPosMs = pos
            return
        }

        // 6) 一段结束：判断是否自然推进
        val wall = now - lastTickElapsed
        if (wall <= 0 || wall > ListeningRules.MAX_SEGMENT_MS) {
            lastTickElapsed = now
            lastPosMs = pos
            lastSpeed = speed
            return
        }
        val dPos = pos - lastPosMs
        val maxSpeed = max(max(lastSpeed, speed), 1f)
        val expected = (wall * maxSpeed).toLong()
        val forwardSlack = max(ListeningRules.SEEK_FWD_SLACK_MS, expected / 2)
        val backwardJump = dPos < -ListeningRules.SEEK_BACK_TOLERANCE_MS
        val forwardJump = dPos > expected + forwardSlack
        val seekFlagged = lastSeekElapsed != Long.MIN_VALUE && lastSeekElapsed >= lastTickElapsed

        if (seekFlagged || backwardJump || forwardJump) {
            // 明显跳变整段丢弃；小步 seek 只记真实墙钟、不记覆盖
            if (!(backwardJump || forwardJump)) accrue(wall, wallNow())
            maxReachedPosMs = max(maxReachedPosMs, cappedPos(pos))
            lastSeekElapsed = now
            lastPosMs = pos
            lastTickElapsed = now
            lastSpeed = speed
            evaluateCount()
            maybePeriodicFlush(now)
            return
        }

        // 7) 自然推进：真实出声墙钟累加
        accrue(wall, wallNow())
        // 媒体覆盖：只累计超过历史最大位置的部分（重复听同一段/回放不加覆盖）
        val reach = cappedPos(pos)
        if (reach > maxReachedPosMs) {
            sessionCoveredMs += reach - maxReachedPosMs
            maxReachedPosMs = reach
        }
        lastPosMs = pos
        lastTickElapsed = now
        lastSpeed = speed
        evaluateCount()
        maybePeriodicFlush(now)
    }

    // ==================== 内部：计次 / 落盘 ====================

    private fun cappedPos(pos: Long): Long =
        if (sessionDurationMs > 0) min(pos, sessionDurationMs) else pos

    private fun evaluateCount() {
        if (counted) return
        val p = path ?: return
        val dur = sessionDurationMs
        val byTime = sessionAudibleMs >= ListeningRules.MIN_LISTEN_FOR_COUNT_MS
        val byRatio = dur > 0 &&
            sessionCoveredMs * ListeningRules.RATIO_DENOMINATOR >= dur * ListeningRules.RATIO_NUMERATOR
        if (!byTime && !byRatio) return

        // 冷却时间还没从库里查回来：先等一拍（阈值已达到不会跑掉），下个 tick 再判
        val lastCounted = lastCountedCache[p]
        if (lastCounted == null) {
            if (lookupRequested.add(p)) sink.lookupLastCounted(p)
            return
        }
        val nowWall = wallNow()
        if (lastCounted > 0 && nowWall - lastCounted < ListeningRules.COUNT_COOLDOWN_MS) return

        counted = true
        pendingCount += 1
        lastCountedCache[p] = nowWall
        flush() // 计次低频（≤1 次/10 分钟/歌），拿到即落盘，避免进程被杀丢次数
    }

    private fun accrue(wallMs: Long, nowWall: Long) {
        if (wallMs <= 0) return
        val today = dayStartOf(nowWall)
        if (pendingDayStartMs == 0L) pendingDayStartMs = today
        if (today != pendingDayStartMs && pendingMs > 0) {
            // 跨天：先把前一天的量写进旧日桶，再切新桶
            flush()
            pendingDayStartMs = today
        }
        sessionAudibleMs += wallMs
        pendingMs += wallMs
    }

    private fun maybePeriodicFlush(nowElapsed: Long) {
        if (pendingMs > 0 && nowElapsed - lastFlushElapsed >= ListeningRules.FLUSH_INTERVAL_MS) flush()
    }

    /** 把当前曲目的未落盘增量交给 IO。切歌/暂停/计次/销毁/周期都会调用 */
    fun flush() {
        val p = path
        val m = meta
        if (p == null || m == null) {
            lastFlushElapsed = elapsedNow()
            return
        }
        val dMs = pendingMs
        val dCount = pendingCount
        if (dMs <= 0 && dCount <= 0) {
            lastFlushElapsed = elapsedNow()
            return
        }
        val nowWall = wallNow()
        val day = if (pendingDayStartMs != 0L) pendingDayStartMs else dayStartOf(nowWall)
        val countedAt = if (dCount > 0) (lastCountedCache[p] ?: nowWall) else 0L
        // 先清内存再提交，保证同一份增量不会被写两次
        pendingMs = 0
        pendingCount = 0
        lastFlushElapsed = elapsedNow()
        sink.submit(
            listOf(
                ListeningDelta(
                    filePath = p,
                    title = m.title,
                    artist = m.artist,
                    albumArtUri = m.albumArtUri,
                    durationMs = sessionDurationMs.takeIf { it > 0 } ?: m.durationMs,
                    dayStartMs = day,
                    deltaMs = dMs,
                    deltaCount = dCount,
                    nowMs = nowWall,
                    countedAtMs = countedAt
                )
            )
        )
    }

    // ==================== 自然播完判定 ====================

    /**
     * 自然播完 = 过渡原因本身是自然（AUTO/REPEAT/队列 ENDED）
     *         且最后 1.5s 内没有观测到 seek（区分「拖到结尾」）
     *         且自然覆盖已到 duration 末尾 1.5s 以内（duration 未知视为不可判定）。
     * 仅用于「完成」语义/回调/诊断；计次完全不依赖它。
     */
    fun isNaturalCompletion(nowElapsed: Long, reason: Int, viaEnded: Boolean = false): Boolean {
        val dur = sessionDurationMs
        if (path == null || dur <= 0) return false
        val naturalReason = viaEnded ||
            reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
            reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT
        val noRecentSeek = lastSeekElapsed == Long.MIN_VALUE ||
            nowElapsed - lastSeekElapsed >= ListeningRules.NATURAL_END_SEEK_GUARD_MS
        val nearEnd = maxReachedPosMs >= dur - ListeningRules.NATURAL_END_TOLERANCE_MS
        return naturalReason && noRecentSeek && nearEnd
    }
}
