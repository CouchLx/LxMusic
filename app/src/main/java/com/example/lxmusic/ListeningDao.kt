package com.example.lxmusic

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.lxmusic.data.listening.ListeningDelta

/** 排行列表行：range* 为所选时间范围内的聚合，totalMs/playCount 为全时段累计 */
data class ListeningRankRow(
    val filePath: String,
    val title: String,
    val artist: String,
    val albumArtUri: String?,
    val duration: Long,
    val rangeMs: Long,
    val rangePlayCount: Int,
    val lastPlayedAt: Long,
    val totalMs: Long,
    val playCount: Int
)

/** 汇总统计（今日/本周/本月/全部通用） */
data class ListeningSummary(
    val totalMs: Long,
    val totalCount: Int,
    val songCount: Int
)

@Dao
interface ListeningDao {

    // ==================== 写入（单写者：PlayerService → IO 单线程） ====================

    @Query("SELECT lastCountedAt FROM listening_songs WHERE filePath = :filePath LIMIT 1")
    suspend fun getLastCountedAt(filePath: String): Long?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSongIfAbsent(song: ListeningSongEntity): Long

    @Query(
        """
        UPDATE listening_songs SET
            totalMs = totalMs + :deltaMs,
            playCount = playCount + :deltaCount,
            title = CASE WHEN :title != '' THEN :title ELSE title END,
            artist = CASE WHEN :artist != '' THEN :artist ELSE artist END,
            albumArtUri = COALESCE(:albumArtUri, albumArtUri),
            duration = CASE WHEN :duration > 0 THEN :duration ELSE duration END,
            firstPlayedAt = CASE WHEN firstPlayedAt = 0 THEN :nowMs ELSE firstPlayedAt END,
            lastPlayedAt = CASE WHEN :nowMs > lastPlayedAt THEN :nowMs ELSE lastPlayedAt END,
            lastCountedAt = CASE WHEN :countedAtMs > lastCountedAt THEN :countedAtMs ELSE lastCountedAt END
        WHERE filePath = :filePath
        """
    )
    suspend fun updateSong(
        filePath: String, deltaMs: Long, deltaCount: Int,
        title: String, artist: String, albumArtUri: String?, duration: Long,
        nowMs: Long, countedAtMs: Long
    ): Int

    @Query(
        """
        UPDATE listening_daily SET
            totalMs = totalMs + :deltaMs,
            playCount = playCount + :deltaCount
        WHERE dayStartMs = :dayStartMs AND filePath = :filePath
        """
    )
    suspend fun updateDaily(dayStartMs: Long, filePath: String, deltaMs: Long, deltaCount: Int): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDailyIfAbsent(row: ListeningDailyEntity): Long

    /** 一次 flush 的原子落盘：累计表 + 分日表；先 INSERT OR IGNORE 再 UPDATE，避免 REPLACE 抹掉累计 */
    @Transaction
    suspend fun applyDelta(delta: ListeningDelta) {
        insertSongIfAbsent(
            ListeningSongEntity(
                filePath = delta.filePath,
                title = delta.title,
                artist = delta.artist,
                albumArtUri = delta.albumArtUri,
                duration = delta.durationMs,
                totalMs = 0, playCount = 0,
                firstPlayedAt = 0, lastPlayedAt = 0, lastCountedAt = 0
            )
        )
        updateSong(
            filePath = delta.filePath,
            deltaMs = delta.deltaMs,
            deltaCount = delta.deltaCount,
            title = delta.title,
            artist = delta.artist,
            albumArtUri = delta.albumArtUri,
            duration = delta.durationMs,
            nowMs = delta.nowMs,
            countedAtMs = delta.countedAtMs
        )
        insertDailyIfAbsent(
            ListeningDailyEntity(dayStartMs = delta.dayStartMs, filePath = delta.filePath, totalMs = 0, playCount = 0)
        )
        updateDaily(delta.dayStartMs, delta.filePath, delta.deltaMs, delta.deltaCount)
    }

    // ==================== 排行查询：区间（今日/本周/本月） ====================

    @Query(
        """
        SELECT s.filePath AS filePath, s.title AS title, s.artist AS artist,
               s.albumArtUri AS albumArtUri, s.duration AS duration,
               SUM(d.totalMs) AS rangeMs, SUM(d.playCount) AS rangePlayCount,
               s.lastPlayedAt AS lastPlayedAt, s.totalMs AS totalMs, s.playCount AS playCount
        FROM listening_daily d
        INNER JOIN listening_songs s ON s.filePath = d.filePath
        WHERE d.dayStartMs >= :startMs AND d.dayStartMs < :endMs
        GROUP BY d.filePath
        HAVING SUM(d.totalMs) > 0 OR SUM(d.playCount) > 0
        ORDER BY rangeMs DESC, rangePlayCount DESC, s.lastPlayedAt DESC
        LIMIT :limit
        """
    )
    suspend fun rankRangeByDuration(startMs: Long, endMs: Long, limit: Int): List<ListeningRankRow>

    @Query(
        """
        SELECT s.filePath AS filePath, s.title AS title, s.artist AS artist,
               s.albumArtUri AS albumArtUri, s.duration AS duration,
               SUM(d.totalMs) AS rangeMs, SUM(d.playCount) AS rangePlayCount,
               s.lastPlayedAt AS lastPlayedAt, s.totalMs AS totalMs, s.playCount AS playCount
        FROM listening_daily d
        INNER JOIN listening_songs s ON s.filePath = d.filePath
        WHERE d.dayStartMs >= :startMs AND d.dayStartMs < :endMs
        GROUP BY d.filePath
        HAVING SUM(d.totalMs) > 0 OR SUM(d.playCount) > 0
        ORDER BY rangePlayCount DESC, rangeMs DESC, s.lastPlayedAt DESC
        LIMIT :limit
        """
    )
    suspend fun rankRangeByCount(startMs: Long, endMs: Long, limit: Int): List<ListeningRankRow>

    @Query(
        """
        SELECT COALESCE(SUM(totalMs), 0) AS totalMs,
               COALESCE(SUM(playCount), 0) AS totalCount,
               COUNT(DISTINCT filePath) AS songCount
        FROM listening_daily
        WHERE dayStartMs >= :startMs AND dayStartMs < :endMs
        """
    )
    suspend fun summaryRange(startMs: Long, endMs: Long): ListeningSummary

    // ==================== 排行查询：全部 ====================

    @Query(
        """
        SELECT filePath, title, artist, albumArtUri, duration,
               totalMs AS rangeMs, playCount AS rangePlayCount,
               lastPlayedAt, totalMs, playCount
        FROM listening_songs
        WHERE totalMs > 0 OR playCount > 0
        ORDER BY totalMs DESC, playCount DESC, lastPlayedAt DESC
        LIMIT :limit
        """
    )
    suspend fun rankAllByDuration(limit: Int): List<ListeningRankRow>

    @Query(
        """
        SELECT filePath, title, artist, albumArtUri, duration,
               totalMs AS rangeMs, playCount AS rangePlayCount,
               lastPlayedAt, totalMs, playCount
        FROM listening_songs
        WHERE totalMs > 0 OR playCount > 0
        ORDER BY playCount DESC, totalMs DESC, lastPlayedAt DESC
        LIMIT :limit
        """
    )
    suspend fun rankAllByCount(limit: Int): List<ListeningRankRow>

    @Query(
        """
        SELECT COALESCE(SUM(totalMs), 0) AS totalMs,
               COALESCE(SUM(playCount), 0) AS totalCount,
               COUNT(*) AS songCount
        FROM listening_songs
        WHERE totalMs > 0 OR playCount > 0
        """
    )
    suspend fun summaryAll(): ListeningSummary

    // ==================== 辅助 ====================

    @Query("SELECT * FROM listening_songs WHERE filePath = :filePath LIMIT 1")
    suspend fun getSong(filePath: String): ListeningSongEntity?

    @Query("DELETE FROM listening_daily WHERE filePath = :filePath")
    suspend fun deleteSongDaily(filePath: String)

    @Query("DELETE FROM listening_songs WHERE filePath = :filePath")
    suspend fun deleteSong(filePath: String)

    /** 清空全部听歌统计（供后续设置项使用） */
    @Query("DELETE FROM listening_daily")
    suspend fun clearDaily()

    @Query("DELETE FROM listening_songs")
    suspend fun clearSongs()

    @Transaction
    suspend fun clearAllListening() {
        clearDaily()
        clearSongs()
    }
}
