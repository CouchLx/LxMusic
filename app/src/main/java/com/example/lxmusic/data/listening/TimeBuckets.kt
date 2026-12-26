package com.example.lxmusic.data.listening

import java.util.Calendar
import java.util.TimeZone

/** 排行页时间范围（今日 / 本周（周一起）/ 本月 / 全部） */
enum class ListeningRange { TODAY, WEEK, MONTH, ALL }

/**
 * 把时间范围映射为 [startMs, endMs) 的本地日零点区间；ALL 返回 null（直接查 listening_songs）。
 * minSdk 24 且未启用 desugaring，不能用 java.time；统一用 Calendar + 默认时区。
 */
object TimeBuckets {

    fun dayStartMs(nowMs: Long, tz: TimeZone = TimeZone.getDefault()): Long {
        val c = Calendar.getInstance(tz).apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return c.timeInMillis
    }

    // Calendar.DAY_OF_WEEK: SUNDAY=1, MONDAY=2, ... SATURDAY=7 → 周一偏移 0..6
    private fun mondayOffset(c: Calendar): Int = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7

    fun rangeMs(
        nowMs: Long,
        range: ListeningRange,
        tz: TimeZone = TimeZone.getDefault()
    ): Pair<Long, Long>? {
        if (range == ListeningRange.ALL) return null
        val start = Calendar.getInstance(tz).apply {
            timeInMillis = dayStartMs(nowMs, tz)
            when (range) {
                ListeningRange.TODAY -> Unit
                ListeningRange.WEEK -> add(Calendar.DAY_OF_YEAR, -mondayOffset(this))
                ListeningRange.MONTH -> set(Calendar.DAY_OF_MONTH, 1)
                ListeningRange.ALL -> Unit
            }
        }
        val end = (start.clone() as Calendar).apply {
            when (range) {
                ListeningRange.TODAY -> add(Calendar.DAY_OF_YEAR, 1)
                ListeningRange.WEEK -> add(Calendar.DAY_OF_YEAR, 7)
                ListeningRange.MONTH -> add(Calendar.MONTH, 1)
                ListeningRange.ALL -> Unit
            }
        }
        return start.timeInMillis to end.timeInMillis
    }
}
