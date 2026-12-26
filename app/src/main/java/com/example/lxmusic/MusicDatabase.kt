package com.example.lxmusic

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [SongEntity::class, CollectedSongEntity::class, UserPlaylistEntity::class, PlaylistSongCrossRef::class, LikedSongEntity::class, LikedPlaylistEntity::class, ListeningSongEntity::class, ListeningDailyEntity::class],
    version = 10,
    exportSchema = true
)
abstract class MusicDatabase : RoomDatabase() {

    abstract fun songDao(): SongDao
    abstract fun collectionDao(): CollectionDao
    abstract fun listeningDao(): ListeningDao

    companion object {
        @Volatile
        private var INSTANCE: MusicDatabase? = null

        // v5 → v6：新增「喜欢镜像」两张表（官方收藏模式本地先写），不丢任何老数据
        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `liked_songs` (`filePath` TEXT NOT NULL, `title` TEXT NOT NULL, `artist` TEXT NOT NULL, `albumArtUri` TEXT, `duration` INTEGER NOT NULL, `hash` TEXT NOT NULL, `audioId` INTEGER NOT NULL, `albumId` INTEGER NOT NULL, `mixsongid` INTEGER NOT NULL, `likedAt` INTEGER NOT NULL, PRIMARY KEY(`filePath`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `liked_playlists` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `gid` TEXT NOT NULL, `coverUrl` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)"
                )
            }
        }

        // v6 → v7：liked_playlists 记录原歌单真实歌曲数（卡片显示"X 首歌曲"而非"已收藏"）
        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `liked_playlists` ADD COLUMN `songcount` INTEGER NOT NULL DEFAULT 0")
            }
        }

        // v7 → v8：playlist_songs 增加 lyrics 列（本地歌曲歌词离线可用）
        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `playlist_songs` ADD COLUMN `lyrics` TEXT")
            }
        }

        // v8 → v9：user_playlists 增加 coverUrl 列（支持自定义歌单封面）
        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `user_playlists` ADD COLUMN `coverUrl` TEXT")
            }
        }

        // v9 → v10：听歌排行新增累计表 + 分日聚合表，不丢任何老数据
        // DDL 必须与 Room 由 Entity 生成的建表/索引语句逐字一致，否则启动时 schema 校验失败
        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `listening_songs` (" +
                        "`filePath` TEXT NOT NULL, `title` TEXT NOT NULL, `artist` TEXT NOT NULL, " +
                        "`albumArtUri` TEXT, `duration` INTEGER NOT NULL, `totalMs` INTEGER NOT NULL, " +
                        "`playCount` INTEGER NOT NULL, `firstPlayedAt` INTEGER NOT NULL, " +
                        "`lastPlayedAt` INTEGER NOT NULL, `lastCountedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`filePath`))"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_listening_songs_totalMs` ON `listening_songs` (`totalMs`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_listening_songs_playCount` ON `listening_songs` (`playCount`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_listening_songs_lastPlayedAt` ON `listening_songs` (`lastPlayedAt`)")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `listening_daily` (" +
                        "`dayStartMs` INTEGER NOT NULL, `filePath` TEXT NOT NULL, " +
                        "`totalMs` INTEGER NOT NULL, `playCount` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`dayStartMs`, `filePath`))"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_listening_daily_filePath` ON `listening_daily` (`filePath`)")
            }
        }

        fun getDatabase(context: Context): MusicDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    MusicDatabase::class.java,
                    "lx_music_database"
                )
                    .addMigrations(MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10)
                    // 公开版本（v3.7.56 起）数据库版本始终 >= 5，这里只对从未公开发布的 v1~v4
                    // 允许重建；5→N 的正常升级必须走显式 Migration，缺失时直接报错暴露问题，
                    // 绝不再静默清空用户收藏。降级安装旧版本时允许重建（无法避免）。
                    .fallbackToDestructiveMigrationFrom(false, 1, 2, 3, 4)
                    .fallbackToDestructiveMigrationOnDowngrade(false)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}