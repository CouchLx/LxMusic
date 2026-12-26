package com.example.lxmusic.data.lxmc

import android.content.Context
import com.example.lxmusic.CollectionDao
import com.example.lxmusic.PlaylistSongCrossRef
import com.example.lxmusic.UserPlaylistEntity
import com.example.lxmusic.data.plugin.PluginContext
import com.example.lxmusic.data.plugin.PluginSongStore
import com.example.lxmusic.data.search.platformDisplayName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/** 落雪歌单导入结果统计，用于预览/结果 Toast */
data class LxmcImportSummary(
    val playlistId: Long,
    val playlistName: String,
    val addedCount: Int,
    val skippedCount: Int,
    val merged: Boolean,
    val platformCounts: Map<String, Int>,
    val remappedCount: Int = 0
) {
    val platformSummary: String
        get() = platformCounts.entries.joinToString(" · ") { (source, count) ->
            "${platformDisplayName(source)} $count"
        }

    val summary: String
        get() = buildString {
            append(if (merged) "已合并到歌单「" else "已新建歌单「").append(playlistName).append("」：")
            append("新增 ").append(addedCount).append(" 首")
            if (skippedCount > 0) append("，跳过重复 ").append(skippedCount).append(" 首")
            if (remappedCount > 0) append("，其中 ").append(remappedCount).append(" 首已匹配服务器音源")
            if (platformCounts.isNotEmpty()) append("（").append(platformSummary).append("）")
        }
}

/**
 * 把解析后的落雪歌单写入本地收藏：
 * 1. 酷我/咪咕等服务器暂不支持的平台，先按歌名+歌手+时长匹配到服务器支持的网易云/酷狗；
 * 2. 本地「自建歌单」里新建（或合并到同名）歌单；
 * 3. 写入歌单歌曲关联（保留平台播放路径与封面/时长）；
 * 4. 把每首歌的完整 musicInfo 缓存到 PluginSongStore，仅在服务器链路失败时兜底给落雪音源插件。
 */
object LxmcPlaylistImporter {

    suspend fun importIntoLocal(
        context: Context,
        dao: CollectionDao,
        playlist: LxmcPlaylist,
        targetName: String = playlist.name
    ): LxmcImportSummary = withContext(Dispatchers.IO) {
        val name = targetName.trim().ifBlank { playlist.name.trim().ifBlank { "导入歌单" } }

        // 服务器不支持的平台先尝试匹配到网易云/酷狗（并发限流，避免导入卡太久）
        val resolvedSongs = resolveToServerSources(playlist.songs)
        val remappedCount = playlist.songs.indices.count { resolvedSongs[it].source != playlist.songs[it].source }

        val existing = dao.getAllUserPlaylists().firstOrNull { it.name.trim() == name }
        val merged = existing != null
        val playlistId = existing?.id ?: dao.createPlaylist(
            UserPlaylistEntity(
                name = name,
                coverUrl = resolvedSongs.firstOrNull { it.coverUrl.isNotBlank() }?.coverUrl,
                createdAt = System.currentTimeMillis()
            )
        )

        val pluginCtx = PluginContext.get() ?: context.applicationContext
        // 先缓存插件解析所需的完整 musicInfo（重复歌曲也补齐，避免之前缺元数据无法取流）
        resolvedSongs.forEach { song ->
            val key = song.pluginMetaKey() ?: return@forEach
            runCatching { PluginSongStore.put(pluginCtx, key, song.musicInfoJson()) }
        }

        val existingPaths = dao.getPlaylistSongs(playlistId).mapTo(HashSet()) { it.songFilePath }
        val newRefs = ArrayList<PlaylistSongCrossRef>()
        val platformCounts = LinkedHashMap<String, Int>()
        var skipped = 0
        resolvedSongs.forEach { song ->
            platformCounts[song.source] = (platformCounts[song.source] ?: 0) + 1
            val ref = song.toPlaylistCrossRef(playlistId)
            if (existingPaths.add(ref.songFilePath)) {
                newRefs += ref
            } else {
                skipped++
            }
        }
        if (newRefs.isNotEmpty()) dao.addSongsToPlaylist(newRefs)

        LxmcImportSummary(
            playlistId = playlistId,
            playlistName = name,
            addedCount = newRefs.size,
            skippedCount = skipped,
            merged = merged,
            platformCounts = platformCounts,
            remappedCount = remappedCount
        )
    }

    private suspend fun resolveToServerSources(songs: List<LxmcSong>): List<LxmcSong> = coroutineScope {
        val semaphore = Semaphore(6)
        songs.map { song ->
            async {
                if (LxmcSourceMatcher.isServerSupported(song.source)) {
                    song
                } else {
                    semaphore.withPermit {
                        runCatching { LxmcSourceMatcher.matchOnServer(song) }.getOrNull() ?: song
                    }
                }
            }
        }.awaitAll()
    }
}
