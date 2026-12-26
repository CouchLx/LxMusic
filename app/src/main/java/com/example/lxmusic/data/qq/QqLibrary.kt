package com.example.lxmusic.data.qq

import android.content.Context
import com.example.lxmusic.model.SongInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * QQ 音乐官方音乐库（我喜欢 / 官方歌单）的读写层，与网易云/酷狗同一套交互约定：
 * - 点击红心先乐观更新 [likedMids]，再调官方写接口并校验，失败回滚并返回 failure；
 * - [likedMids] 是官方「我喜欢」的镜像缓存（按 songmid 存），本地收藏仍归 Room 管；
 * - 最近成功喜欢/取消的歌供「我喜欢」列表在官方读端同步前即时显示。
 */
object QqLibrary {
    private const val PREFS = "qq_library"
    private const val KEY_LIKED_PREFIX = "liked_mids_"

    private val _likedMids = MutableStateFlow<Set<String>>(emptySet())
    val likedMids: StateFlow<Set<String>> = _likedMids.asStateFlow()

    private val _pendingMids = MutableStateFlow<Set<String>>(emptySet())
    val pendingMids: StateFlow<Set<String>> = _pendingMids.asStateFlow()

    private val _opsVersion = MutableStateFlow(0L)
    val opsVersion: StateFlow<Long> = _opsVersion

    private val writeMutex = Mutex()
    private val pendingDesired = ConcurrentHashMap<String, Boolean>()
    private val recentLikedSongs = ConcurrentHashMap<String, SongInfo>()
    private val recentRemovedMids = ConcurrentHashMap.newKeySet<String>()

    // 官方歌单增删的本地乐观记录（按歌单 id 分组），官方读端延迟时合并进详情页
    private val recentAddedPlaylistSongs = ConcurrentHashMap<String, MutableMap<String, SongInfo>>()
    private val recentRemovedPlaylistMids = ConcurrentHashMap<String, MutableSet<String>>()
    private val playlistRealCounts = ConcurrentHashMap<String, Int>()

    fun recordPlaylistRealCount(playlistId: String, count: Int) {
        if (playlistId.isBlank() || count < 0) return
        val cur = playlistRealCounts[playlistId]
        if (cur == null || count > cur) playlistRealCounts[playlistId] = count
    }

    fun playlistRealCount(playlistId: String): Int? = playlistRealCounts[playlistId]

    @Volatile
    private var primedUid: String = ""

    @Volatile
    private var fetchedAt: Long = 0L

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun uidOf(cred: QqCredential): String =
        cred.uin.ifBlank { cred.musicId.toString() }

    private fun currentCred(context: Context): QqCredential? =
        QqAuth.current?.takeIf { it.valid } ?: QqAuth.load(context)?.takeIf { it.valid }

    fun currentUid(context: Context): String =
        currentCred(context)?.let { uidOf(it) }.orEmpty()

    fun prime(context: Context, uid: String) {
        if (uid.isBlank() || uid == primedUid) return
        primedUid = uid
        val cached = prefs(context).getStringSet(KEY_LIKED_PREFIX + uid, emptySet()).orEmpty().toSet()
        val pending = pendingDesired.entries.associate { it.key to it.value }
        _likedMids.value = cached.toMutableSet().apply {
            pending.forEach { (mid, liked) -> if (liked) add(mid) else remove(mid) }
        }
        fetchedAt = prefs(context).getLong("liked_fetched_at_$uid", 0L)
    }

    suspend fun ensureLoaded(context: Context, force: Boolean = false) {
        val cred = currentCred(context) ?: return
        val uid = uidOf(cred)
        prime(context, uid)
        val now = System.currentTimeMillis()
        if (!force && fetchedAt > 0L && now - fetchedAt < 60_000L) return
        refresh(context)
    }

    /** 从官方「我喜欢」列表拉取全部 songmid 校准 */
    suspend fun refresh(context: Context): Boolean = withContext(Dispatchers.IO) {
        val cred = currentCred(context) ?: return@withContext false
        val uid = uidOf(cred)
        writeMutex.withLock {
            try {
                val mids = LinkedHashSet<String>()
                var offset = 0
                var guard = 0
                while (guard < 200 && offset < 20_000) {
                    val page = QqDirectClient.likedSongs(cred, offset = offset, limit = 100)
                    if (page.songs.isEmpty()) break
                    page.songs.forEach { song ->
                        val mid = QqDirectClient.midOfPath(song.filePath)
                        if (mid.isNotBlank()) mids.add(mid)
                    }
                    offset += page.songs.size
                    guard++
                    if (!page.hasMore && offset >= page.total) break
                    if (page.songs.size < 100 && !page.hasMore) break
                }
                // 官方列表已反映的临时记录先清掉，避免旧操作长期覆盖官方状态
                recentLikedSongs.keys.removeAll { it in mids }
                recentRemovedMids.removeAll { it !in mids }
                val merged = mids.toMutableSet()
                pendingDesired.forEach { (mid, liked) -> if (liked) merged.add(mid) else merged.remove(mid) }
                recentLikedSongs.keys.forEach { merged.add(it) }
                recentRemovedMids.forEach { merged.remove(it) }
                _likedMids.value = merged
                fetchedAt = System.currentTimeMillis()
                saveCache(context, uid, merged)
                true
            } catch (e: Exception) {
                android.util.Log.w("LxMusicQQ", "刷新 QQ 我喜欢失败: ${e.message}")
                false
            }
        }
    }

    /**
     * 喜欢 / 取消喜欢。立即更新 [likedMids]，再同步官方；失败回滚并返回 failure。
     */
    suspend fun setLiked(
        context: Context,
        song: SongInfo,
        liked: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cred = currentCred(context)
            ?: return@withContext Result.failure(IllegalStateException("请先登录 QQ 音乐"))
        val uid = uidOf(cred)
        val mid = QqDirectClient.midOfPath(song.filePath)
        if (mid.isBlank()) {
            return@withContext Result.failure(IllegalStateException("无法识别该 QQ 音乐歌曲"))
        }
        if (mid in _pendingMids.value) {
            return@withContext Result.failure(IllegalStateException("正在同步，请稍候"))
        }
        prime(context, uid)
        val previous = mid in _likedMids.value
        pendingDesired[mid] = liked
        _pendingMids.update { it + mid }
        _likedMids.update { if (liked) it + mid else it - mid }

        val result = writeMutex.withLock {
            try {
                QqDirectClient.changeSongLike(cred, song, liked)
                if (liked) {
                    recentLikedSongs[mid] = song
                    recentRemovedMids.remove(mid)
                } else {
                    recentLikedSongs.remove(mid)
                    recentRemovedMids.add(mid)
                }
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

        pendingDesired.remove(mid)
        _pendingMids.update { it - mid }
        if (result.isSuccess) {
            _opsVersion.value = _opsVersion.value + 1L
            saveCache(context, uid, _likedMids.value)
        } else {
            _likedMids.update { if (previous) it + mid else it - mid }
            saveCache(context, uid, _likedMids.value, markFetched = false)
        }
        result
    }

    /** 官方读端延迟时把最近成功写入合并进「我喜欢」列表 */
    fun applyRecentOps(serverSongs: List<SongInfo>): List<SongInfo> {
        val serverMids = serverSongs.mapTo(HashSet()) { QqDirectClient.midOfPath(it.filePath) }
        recentRemovedMids.iterator().let { it ->
            while (it.hasNext()) {
                if (it.next() !in serverMids) it.remove()
            }
        }
        val filtered = serverSongs.filter { QqDirectClient.midOfPath(it.filePath) !in recentRemovedMids }
        val existing = filtered.mapTo(HashSet()) { QqDirectClient.midOfPath(it.filePath) }
        val toPrepend = mutableListOf<SongInfo>()
        recentLikedSongs.forEach { (mid, song) ->
            if (mid in existing) {
                recentLikedSongs.remove(mid)
            } else {
                toPrepend.add(song)
            }
        }
        if (toPrepend.isEmpty()) return filtered
        return toPrepend.reversed() + filtered
    }

    fun recentLikedSongsSnapshot(): List<SongInfo> = recentLikedSongs.values.toList()

    /**
     * 官方读端延迟时把最近成功写入合并进指定歌单的歌曲列表。
     * 与 [NeteaseLibrary.applyLocalOps] 同款：过滤掉本地已确认删除的，补回本地已确认添加的。
     */
    fun applyLocalOps(playlistId: String, serverSongs: List<SongInfo>): List<SongInfo> {
        if (playlistId.isBlank()) return serverSongs
        val removed = recentRemovedPlaylistMids[playlistId]
        val added = recentAddedPlaylistSongs[playlistId]
        if (removed.isNullOrEmpty() && added.isNullOrEmpty()) return serverSongs
        val serverMids = serverSongs.mapTo(HashSet()) { QqDirectClient.midOfPath(it.filePath) }
        removed?.let { rem ->
            val it = rem.iterator()
            while (it.hasNext()) {
                if (it.next() !in serverMids) it.remove()
            }
        }
        val filtered = if (removed.isNullOrEmpty()) serverSongs
        else serverSongs.filter { QqDirectClient.midOfPath(it.filePath) !in removed }
        if (added.isNullOrEmpty()) return filtered
        val existing = filtered.mapTo(HashSet()) { QqDirectClient.midOfPath(it.filePath) }
        val toPrepend = mutableListOf<SongInfo>()
        added.forEach { (mid, song) ->
            if (mid in existing) {
                added.remove(mid)
            } else {
                toPrepend.add(song)
            }
        }
        if (toPrepend.isEmpty()) return filtered
        return toPrepend.reversed() + filtered
    }

    private fun clearPlaylistOps(playlistId: String, clearCount: Boolean = false) {
        recentAddedPlaylistSongs.remove(playlistId)
        recentRemovedPlaylistMids.remove(playlistId)
        if (clearCount) playlistRealCounts.remove(playlistId)
    }

    /** 官方自建歌单（只返回自己创建的） */
    suspend fun officialPlaylists(context: Context): Result<List<QqDirectClient.QqPlaylistItem>> =
        withContext(Dispatchers.IO) {
            val cred = currentCred(context)
                ?: return@withContext Result.failure(IllegalStateException("请先登录 QQ 音乐"))
            try {
                val list = QqDirectClient.userPlaylists(cred).filter { it.owned }
                list.forEach { recordPlaylistRealCount(it.id, it.songCount) }
                Result.success(list)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun createPlaylist(context: Context, name: String): Result<QqDirectClient.QqPlaylistItem> =
        withContext(Dispatchers.IO) {
            val cred = currentCred(context)
                ?: return@withContext Result.failure(IllegalStateException("请先登录 QQ 音乐"))
            try {
                Result.success(QqDirectClient.createPlaylist(cred, name))
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun addSongToPlaylist(
        context: Context,
        playlistId: String,
        song: SongInfo,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cred = currentCred(context)
            ?: return@withContext Result.failure(IllegalStateException("请先登录 QQ 音乐"))
        try {
            QqDirectClient.editPlaylistTracks(cred, playlistId, "add", listOf(song))
            val mid = QqDirectClient.midOfPath(song.filePath)
            if (mid.isNotBlank()) {
                recentRemovedPlaylistMids[playlistId]?.remove(mid)
                recentAddedPlaylistSongs.getOrPut(playlistId) { ConcurrentHashMap() }[mid] = song
            }
            playlistRealCounts[playlistId]?.let { playlistRealCounts[playlistId] = it + 1 }
            _opsVersion.value = _opsVersion.value + 1L
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun removeSongFromPlaylist(
        context: Context,
        playlistId: String,
        song: SongInfo,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cred = currentCred(context)
            ?: return@withContext Result.failure(IllegalStateException("请先登录 QQ 音乐"))
        try {
            QqDirectClient.editPlaylistTracks(cred, playlistId, "del", listOf(song))
            val mid = QqDirectClient.midOfPath(song.filePath)
            if (mid.isNotBlank()) {
                recentAddedPlaylistSongs[playlistId]?.remove(mid)
                recentRemovedPlaylistMids.getOrPut(playlistId) { ConcurrentHashMap.newKeySet() }.add(mid)
            }
            playlistRealCounts[playlistId]?.let { if (it > 0) playlistRealCounts[playlistId] = it - 1 }
            _opsVersion.value = _opsVersion.value + 1L
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deletePlaylist(context: Context, playlistId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val cred = currentCred(context)
                ?: return@withContext Result.failure(IllegalStateException("请先登录 QQ 音乐"))
            try {
                QqDirectClient.deletePlaylist(cred, playlistId)
                clearPlaylistOps(playlistId, clearCount = true)
                _opsVersion.value = _opsVersion.value + 1L
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun renamePlaylist(context: Context, playlistId: String, name: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val cred = currentCred(context)
                ?: return@withContext Result.failure(IllegalStateException("请先登录 QQ 音乐"))
            try {
                QqDirectClient.renamePlaylist(cred, playlistId, name)
                clearPlaylistOps(playlistId)
                _opsVersion.value = _opsVersion.value + 1L
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun reset() {
        pendingDesired.clear()
        recentLikedSongs.clear()
        recentRemovedMids.clear()
        recentAddedPlaylistSongs.clear()
        recentRemovedPlaylistMids.clear()
        playlistRealCounts.clear()
        _pendingMids.value = emptySet()
        _likedMids.value = emptySet()
        primedUid = ""
        fetchedAt = 0L
    }

    private fun saveCache(context: Context, uid: String, mids: Set<String>, markFetched: Boolean = true) {
        val editor = prefs(context).edit().putStringSet(KEY_LIKED_PREFIX + uid, mids.toSet())
        if (markFetched) editor.putLong("liked_fetched_at_$uid", System.currentTimeMillis())
        editor.apply()
    }
}
