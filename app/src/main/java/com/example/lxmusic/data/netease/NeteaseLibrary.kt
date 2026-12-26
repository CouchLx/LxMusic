package com.example.lxmusic.data.netease

import android.content.Context
import com.example.lxmusic.NeteaseApi
import com.example.lxmusic.NeteasePlaylist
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
 * 网易云官方音乐库（我喜欢 / 官方歌单）的读写层。
 *
 * 设计目标：点击红心「立刻显示」，但状态以官方为准。
 * - [likedIds] 是官方「我喜欢」的内存镜像：先读本地缓存秒亮，再后台拉 /likelist 校准；
 * - [setLiked] 先乐观更新 [likedIds]（界面立刻变化），再调官方 /like；
 *   成功才落盘缓存，失败回滚到原状态并把错误交给调用方提示；
 * - 同步中的歌曲记在 [pendingLikes]，界面据此显示进度并避免重复点击；
 * - 这里缓存的是「官方状态」，不是本地收藏；本地收藏仍由 Room 的 CollectedSongEntity 管理。
 */
object NeteaseLibrary {
    private const val PREFS = "netease_library"
    private const val KEY_LIKED_PREFIX = "liked_ids_"
    private const val KEY_FETCHED_AT_PREFIX = "liked_fetched_at_"

    /** 校准节流：同一账号 60 秒内不重复拉 /likelist（手动 force 除外） */
    private const val REFRESH_INTERVAL_MS = 60_000L

    private val _likedIds = MutableStateFlow<Set<Long>>(emptySet())
    val likedIds: StateFlow<Set<Long>> = _likedIds.asStateFlow()

    private val _pendingLikes = MutableStateFlow<Set<Long>>(emptySet())
    val pendingLikes: StateFlow<Set<Long>> = _pendingLikes.asStateFlow()

    /** 歌单增删成功后的版本号：详情页监听它即时刷新 */
    private val _opsVersion = MutableStateFlow(0L)
    val opsVersion: StateFlow<Long> = _opsVersion

    private val playlistRealCounts = ConcurrentHashMap<Long, Int>()
    private val recentAddedSongs = ConcurrentHashMap<Long, MutableMap<Long, SongInfo>>()
    private val recentRemovedSongIds = ConcurrentHashMap<Long, MutableSet<Long>>()

    fun recordPlaylistRealCount(playlistId: Long, count: Int) {
        if (playlistId <= 0L || count < 0) return
        val cur = playlistRealCounts[playlistId]
        if (cur == null || count > cur) playlistRealCounts[playlistId] = count
    }

    fun playlistRealCount(playlistId: Long): Int? = playlistRealCounts[playlistId]

    /** 官方读端延迟时把最近成功写入合并进歌单列表 */
    fun applyLocalOps(playlistId: Long, serverSongs: List<SongInfo>): List<SongInfo> {
        val removed = recentRemovedSongIds[playlistId]
        val added = recentAddedSongs[playlistId]
        if (removed.isNullOrEmpty() && added.isNullOrEmpty()) return serverSongs
        val serverIds = serverSongs.mapNotNullTo(HashSet()) { NeteaseApi.neteaseSongIdOf(it.filePath) }
        removed?.let { rem ->
            val it = rem.iterator()
            while (it.hasNext()) {
                val id = it.next()
                if (id in serverIds) {
                    // 官方读端还没删掉，继续过滤
                } else {
                    it.remove()
                }
            }
        }
        val filtered = if (removed.isNullOrEmpty()) serverSongs
        else serverSongs.filter { song ->
            val id = NeteaseApi.neteaseSongIdOf(song.filePath)
            id == null || id !in removed
        }
        if (added.isNullOrEmpty()) return filtered
        val existing = filtered.mapNotNullTo(HashSet()) { NeteaseApi.neteaseSongIdOf(it.filePath) }
        val toPrepend = mutableListOf<SongInfo>()
        added.forEach { (id, song) ->
            if (id in existing) {
                added.remove(id)
            } else {
                toPrepend.add(song)
            }
        }
        if (toPrepend.isEmpty()) return filtered
        return toPrepend.reversed() + filtered
    }

    /** 串行化官方写操作，避免同一账号并发请求互相覆盖 */
    private val writeMutex = Mutex()

    /** 正在同步中的目标状态（refresh 合并时保留乐观值，避免闪烁） */
    private val pendingDesired = ConcurrentHashMap<Long, Boolean>()

    /** 最近已确认写入的喜欢/取消（官方读端延迟时覆盖旧数据） */
    private val recentLikedIds = ConcurrentHashMap.newKeySet<Long>()
    private val recentRemovedIds = ConcurrentHashMap.newKeySet<Long>()

    @Volatile
    private var primedUid: Long = 0L

    @Volatile
    private var fetchedAt: Long = 0L

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** 同步读取本地缓存（首帧即亮），不发起网络请求 */
    fun prime(context: Context, uid: Long) {
        if (uid <= 0L || uid == primedUid) return
        primedUid = uid
        val sp = prefs(context)
        val cached = sp.getStringSet(KEY_LIKED_PREFIX + uid, emptySet()).orEmpty()
            .mapNotNull { it.toLongOrNull() }
            .toSet()
        // 换号 / 首次加载：保留当前 pending 项的乐观值
        val pending = pendingDesired.entries.associate { it.key to it.value }
        _likedIds.value = cached.toMutableSet().apply {
            pending.forEach { (id, liked) -> if (liked) add(id) else remove(id) }
        }
        fetchedAt = sp.getLong(KEY_FETCHED_AT_PREFIX + uid, 0L)
    }

    /** 确保已加载：先读缓存，超过节流间隔再后台校准 */
    suspend fun ensureLoaded(context: Context, uid: Long, force: Boolean = false) {
        if (uid <= 0L) return
        prime(context, uid)
        val now = System.currentTimeMillis()
        if (!force && fetchedAt > 0L && now - fetchedAt < REFRESH_INTERVAL_MS) return
        refresh(context, uid)
    }

    /** 从官方 /likelist 校准；失败保留当前缓存 */
    suspend fun refresh(context: Context, uid: Long): Boolean = withContext(Dispatchers.IO) {
        if (uid <= 0L) return@withContext false
        writeMutex.withLock {
            try {
                val resp = NeteaseApi.service.likelist(uid, System.currentTimeMillis())
                if (resp.code == 200 && resp.ids != null) {
                    val merged = resp.ids.toMutableSet()
                    pendingDesired.forEach { (id, liked) ->
                        if (liked) merged.add(id) else merged.remove(id)
                    }
                    // 读端可能滞后：保留最近已确认写入的结果
                    merged.addAll(recentLikedIds)
                    merged.removeAll(recentRemovedIds)
                    recentLikedIds.removeAll { it in resp.ids.toSet() }
                    recentRemovedIds.removeAll { it !in resp.ids.toSet() }
                    _likedIds.value = merged
                    fetchedAt = System.currentTimeMillis()
                    saveCache(context, uid, merged)
                    true
                } else {
                    false
                }
            } catch (_: Exception) {
                false
            }
        }
    }

    /**
     * 喜欢 / 取消喜欢。
     *
     * 立即更新 [likedIds]，再同步官方；失败回滚并返回 failure。
     * 调用方负责 toast 提示；界面状态无需再手动维护。
     */
    suspend fun setLiked(
        context: Context,
        uid: Long,
        songId: Long,
        liked: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (uid <= 0L || songId <= 0L) {
            return@withContext Result.failure(IllegalStateException("未登录或歌曲无效"))
        }
        if (songId in _pendingLikes.value) {
            return@withContext Result.failure(IllegalStateException("正在同步，请稍候"))
        }
        val previous = songId in _likedIds.value
        pendingDesired[songId] = liked
        _pendingLikes.update { it + songId }
        _likedIds.update { if (liked) it + songId else it - songId }

        val result = writeMutex.withLock {
            try {
                val resp = NeteaseApi.service.like(songId, liked, System.currentTimeMillis())
                if (resp.ok) {
                    // 持锁记录最近写入，避免紧随其后的 refresh 用旧列表覆盖
                    if (liked) {
                        recentLikedIds.add(songId)
                        recentRemovedIds.remove(songId)
                    } else {
                        recentLikedIds.remove(songId)
                        recentRemovedIds.add(songId)
                    }
                    Result.success(Unit)
                } else {
                    Result.failure(IllegalStateException(resp.reason ?: "code=${resp.code}"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

        pendingDesired.remove(songId)
        _pendingLikes.update { it - songId }
        if (result.isSuccess) {
            saveCache(context, uid, _likedIds.value)
        } else {
            // 回滚到点击前的状态，并保持缓存与内存一致
            _likedIds.update { if (previous) it + songId else it - songId }
            saveCache(context, uid, _likedIds.value)
        }
        result
    }

    /** 拉取官方歌单列表 */
    suspend fun officialPlaylists(uid: Long): Result<List<NeteasePlaylist>> =
        withContext(Dispatchers.IO) {
            if (uid <= 0L) return@withContext Result.failure(IllegalStateException("未登录"))
            try {
                val resp = NeteaseApi.service.userPlaylists(
                    uid = uid,
                    limit = 100,
                    offset = 0,
                    timestamp = System.currentTimeMillis()
                )
                if (resp.code == 200) {
                    val list = resp.playlist.orEmpty()
                    list.forEach { recordPlaylistRealCount(it.id, it.trackCount) }
                    Result.success(list)
                } else {
                    Result.failure(IllegalStateException(resp.message ?: "code=${resp.code}"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /** 新建官方歌单 */
    suspend fun createPlaylist(uid: Long, name: String): Result<NeteasePlaylist> =
        withContext(Dispatchers.IO) {
            if (uid <= 0L) return@withContext Result.failure(IllegalStateException("未登录"))
            val trimmed = name.trim()
            if (trimmed.isEmpty()) return@withContext Result.failure(IllegalStateException("歌单名不能为空"))
            try {
                val resp = NeteaseApi.service.createPlaylist(trimmed, System.currentTimeMillis())
                val id = resp.playlistId
                if (resp.code == 200 && id > 0L) {
                    Result.success(resp.playlist ?: NeteasePlaylist(id = id, name = trimmed))
                } else {
                    Result.failure(IllegalStateException(resp.reason ?: "code=${resp.code}"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /** 重命名官方歌单（/playlist/update） */
    suspend fun renamePlaylist(playlistId: Long, name: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (playlistId <= 0L) return@withContext Result.failure(IllegalStateException("歌单无效"))
            val trimmed = name.trim()
            if (trimmed.isEmpty()) return@withContext Result.failure(IllegalStateException("歌单名不能为空"))
            try {
                val resp = NeteaseApi.service.updatePlaylist(
                    id = playlistId,
                    name = trimmed,
                    timestamp = System.currentTimeMillis()
                )
                if (resp.code == 200) {
                    clearPlaylistOps(playlistId)
                    _opsVersion.value = _opsVersion.value + 1L
                    Result.success(Unit)
                } else {
                    Result.failure(IllegalStateException(resp.reason ?: "code=${resp.code}"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /** 删除官方歌单（/playlist/delete） */
    suspend fun deletePlaylist(playlistId: Long): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (playlistId <= 0L) return@withContext Result.failure(IllegalStateException("歌单无效"))
            try {
                val resp = NeteaseApi.service.deletePlaylist(
                    id = playlistId.toString(),
                    timestamp = System.currentTimeMillis()
                )
                if (resp.code == 200) {
                    clearPlaylistOps(playlistId)
                    _opsVersion.value = _opsVersion.value + 1L
                    Result.success(Unit)
                } else {
                    Result.failure(IllegalStateException(resp.reason ?: "code=${resp.code}"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /** 清掉某个歌单的本地乐观缓存（改名 / 删除 / 退出登录时） */
    private fun clearPlaylistOps(playlistId: Long) {
        playlistRealCounts.remove(playlistId)
        recentAddedSongs.remove(playlistId)
        recentRemovedSongIds.remove(playlistId)
    }

    /** 添加歌曲到官方歌单 */
    suspend fun addSongToPlaylist(playlistId: Long, songId: Long, song: SongInfo? = null): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (playlistId <= 0L || songId <= 0L) {
                return@withContext Result.failure(IllegalStateException("歌单或歌曲无效"))
            }
            try {
                val resp = NeteaseApi.service.editPlaylistTracks(
                    op = "add",
                    pid = playlistId,
                    tracks = songId.toString(),
                    timestamp = System.currentTimeMillis()
                )
                if (resp.ok) {
                    recentRemovedSongIds[playlistId]?.remove(songId)
                    if (song != null) {
                        recentAddedSongs.getOrPut(playlistId) { ConcurrentHashMap() }[songId] = song
                    }
                    val cur = playlistRealCounts[playlistId]
                    if (cur != null) playlistRealCounts[playlistId] = cur + 1
                    _opsVersion.value = _opsVersion.value + 1L
                    Result.success(Unit)
                } else {
                    Result.failure(IllegalStateException(resp.reason ?: "code=${resp.code}"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /** 从官方歌单删除歌曲 */
    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (playlistId <= 0L || songId <= 0L) {
                return@withContext Result.failure(IllegalStateException("歌单或歌曲无效"))
            }
            try {
                val resp = NeteaseApi.service.editPlaylistTracks(
                    op = "del",
                    pid = playlistId,
                    tracks = songId.toString(),
                    timestamp = System.currentTimeMillis()
                )
                if (resp.ok) {
                    recentAddedSongs[playlistId]?.remove(songId)
                    recentRemovedSongIds.getOrPut(playlistId) { ConcurrentHashMap.newKeySet() }.add(songId)
                    val cur = playlistRealCounts[playlistId]
                    if (cur != null && cur > 0) playlistRealCounts[playlistId] = cur - 1
                    _opsVersion.value = _opsVersion.value + 1L
                    Result.success(Unit)
                } else {
                    Result.failure(IllegalStateException(resp.reason ?: "code=${resp.code}"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /** 退出登录时清掉内存态（本地缓存按 uid 隔离，无需删除） */
    fun reset() {
        pendingDesired.clear()
        recentLikedIds.clear()
        recentRemovedIds.clear()
        playlistRealCounts.clear()
        recentAddedSongs.clear()
        recentRemovedSongIds.clear()
        _pendingLikes.value = emptySet()
        _likedIds.value = emptySet()
        primedUid = 0L
        fetchedAt = 0L
    }

    private fun saveCache(context: Context, uid: Long, ids: Set<Long>) {
        prefs(context).edit()
            .putStringSet(KEY_LIKED_PREFIX + uid, ids.map { it.toString() }.toSet())
            .putLong(KEY_FETCHED_AT_PREFIX + uid, System.currentTimeMillis())
            .apply()
    }
}
