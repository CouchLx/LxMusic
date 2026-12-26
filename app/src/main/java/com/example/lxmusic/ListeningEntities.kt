package com.example.lxmusic

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 听歌排行：每首歌的累计收听统计。
 * filePath 与 SongInfo.filePath 完全一致：本地绝对路径 / "hash|audioId" / "netease://<id>"。
 * 只由 PlayerService 的 ListeningTracker 写入（单写者）。
 */
@Entity(
    tableName = "listening_songs",
    indices = [
        Index("totalMs"),
        Index("playCount"),
        Index("lastPlayedAt")
    ]
)
data class ListeningSongEntity(
    @PrimaryKey
    val filePath: String,
    val title: String,
    val artist: String,
    val albumArtUri: String? = null,
    val duration: Long = 0,        // 最近已知时长（ms），0 = 未知
    val totalMs: Long = 0,         // 累计真实收听毫秒（墙钟口径）
    val playCount: Int = 0,        // 有效计次（≥2 分钟 或 覆盖整首 2/3）
    val firstPlayedAt: Long = 0,   // 首次真实收听时间戳（wall ms）
    val lastPlayedAt: Long = 0,    // 最近真实收听时间戳（wall ms）
    val lastCountedAt: Long = 0    // 最近一次计次时间戳（wall ms），冷却用
)

/** 分日聚合：dayStartMs = 该自然日本地零点 epoch 毫秒，(dayStartMs, filePath) 复合主键 */
@Entity(
    tableName = "listening_daily",
    primaryKeys = ["dayStartMs", "filePath"],
    indices = [Index("filePath")]
)
data class ListeningDailyEntity(
    val dayStartMs: Long,
    val filePath: String,
    val totalMs: Long = 0,
    val playCount: Int = 0
)
