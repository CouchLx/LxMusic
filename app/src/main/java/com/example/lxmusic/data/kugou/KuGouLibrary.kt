package com.example.lxmusic.data.kugou

import android.content.Context
import com.example.lxmusic.KuGouApi
import com.example.lxmusic.UserPlaylistItem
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
 * 酷狗官方音乐库（我喜欢 / 官方歌单）的读写层，与网易云 [NeteaseLibrary] 同一套交互约定。
 *
 * - 点击红心：先乐观更新 [likedHashes]（界面立刻变红），再调官方接口；
 *   成功才落盘缓存，失败回滚并把错误交给调用方提示，不再静默假成功；
 * - [likedHashes] 是官方「喜欢」歌单的镜像缓存（按 hash 存），本地收藏仍归 Room 管；
 * - [pendingHashes] 用于显示同步中并防止重复点击；
 * - 最近成功喜欢/取消的歌记在内存里，供「我喜欢的」列表在官方读端同步前即时显示，
 *   失败会自动回滚，不会出现“假的已收藏”。
 */
object KuGouLibrary {
    private const val PREFS = "kugou_library"
    private const val KEY_LIKED_PREFIX = "liked_hashes_"
    private const val KEY_FETCHED_AT_PREFIX = "liked_fetched_at_"

    private const val REFRESH_INTERVAL_MS = 60_000L

    private val _likedHashes = MutableStateFlow<Set<String>>(emptySet())
    val likedHashes: StateFlow<Set<String>> = _likedHashes.asStateFlow()

    private val _pendingHashes = MutableStateFlow<Set<String>>(emptySet())
    val pendingHashes: StateFlow<Set<String>> = _pendingHashes.asStateFlow()

    private val writeMutex = Mutex()
    private val pendingDesired = ConcurrentHashMap<String, Boolean>()

    /** 成功写官方后最近喜欢/取消的歌，用于列表即时显示（按 hash 索引） */
    private val recentLikedSongs = ConcurrentHashMap<String, SongInfo>()
    private val recentRemovedHashes = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var primedUid: Long = 0L

    @Volatile
    private var fetchedAt: Long = 0L

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun normKey(path: String): String = KuGouApi.normalizedHash(path)

    /** 同步读取本地缓存（首帧即亮） */
    fun prime(context: Context, uid: Long) {
        if (uid <= 0L || uid == primedUid) return
        primedUid = uid
        val sp = prefs(context)
        val cached = sp.getStringSet(KEY_LIKED_PREFIX + uid, emptySet()).orEmpty().toSet()
        val pending = pendingDesired.entries.associate { it.key to it.value }
        _likedHashes.value = cached.toMutableSet().apply {
            pending.forEach { (h, liked) -> if (liked) add(h) else remove(h) }
        }
        fetchedAt = sp.getLong(KEY_FETCHED_AT_PREFIX + uid, 0L)
    }

    suspend fun ensureLoaded(context: Context, uid: Long, force: Boolean = false) {
        if (uid <= 0L) return
        prime(context, uid)
        val now = System.currentTimeMillis()
        if (!force && fetchedAt > 0L && now - fetchedAt < REFRESH_INTERVAL_MS) return
        refresh(context, uid)
    }

    /** 从官方「喜欢」歌单校准；失败保留当前缓存 */
    suspend fun refresh(context: Context, uid: Long): Boolean = withContext(Dispatchers.IO) {
        if (uid <= 0L) return@withContext false
        if (KuGouApi.token.isBlank() || KuGouApi.userid.isBlank()) return@withContext false
        writeMutex.withLock {
            try {
                val playlist = KuGouApi.resolveKugouLikePlaylist() ?: return@withLock false
                if (playlist.listid <= 0L) return@withLock false
                val remote = KuGouApi.kugouLikeHashes(refresh = true)
                val merged = remote.toMutableSet()
                pendingDesired.forEach { (h, liked) ->
                    if (liked) merged.add(h) else merged.remove(h)
                }
                // 官方列表已反映的临时记录先清掉，避免旧操作长期覆盖官方状态
                recentLikedSongs.keys.removeAll { it in remote }
                recentRemovedHashes.removeAll { it !in remote }
                // 酷狗读端同步有延迟：保留最近已确认写入的喜欢/取消，避免刷新把乐观结果冲掉
                recentLikedSongs.keys.forEach { merged.add(it) }
                recentRemovedHashes.forEach { merged.remove(it) }
                _likedHashes.value = merged
                fetchedAt = System.currentTimeMillis()
                saveCache(context, uid, merged)
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    /**
     * 喜欢 / 取消喜欢。立即更新 [likedHashes]，再同步官方；失败回滚并返回 failure。
     */
    suspend fun setLiked(
        context: Context,
        uid: Long,
        song: SongInfo,
        liked: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val hash = normKey(song.filePath)
        if (uid <= 0L || hash.isBlank()) {
            return@withContext Result.failure(IllegalStateException("未登录或歌曲无效"))
        }
        if (hash in _pendingHashes.value) {
            return@withContext Result.failure(IllegalStateException("正在同步，请稍候"))
        }
        val previous = hash in _likedHashes.value
        pendingDesired[hash] = liked
        _pendingHashes.update { it + hash }
        _likedHashes.update { if (liked) it + hash else it - hash }

        val result = writeMutex.withLock {
            try {
                val ok = if (liked) KuGouApi.addToKugouLike(song) else KuGouApi.removeFromKugouLike(song)
                if (ok) {
                    // 在持锁期间记录最近写入，refresh 合并时不会把这次结果冲掉
                    if (liked) {
                        recentLikedSongs[hash] = song
                        recentRemovedHashes.remove(hash)
                    } else {
                        recentLikedSongs.remove(hash)
                        recentRemovedHashes.add(hash)
                    }
                    Result.success(Unit)
                } else {
                    Result.failure(IllegalStateException("酷狗接口返回失败"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

        pendingDesired.remove(hash)
        _pendingHashes.update { it - hash }
        if (result.isSuccess) {
            saveCache(context, uid, _likedHashes.value)
        } else {
            _likedHashes.update { if (previous) it + hash else it - hash }
            saveCache(context, uid, _likedHashes.value, markFetched = false)
        }
        result
    }

    /**
     * 把官方读到的喜欢歌曲与最近成功写入合并：先滤掉已取消的，再补上刚喜欢但读端还没同步到的。
     * 一旦官方列表已包含/已移除，就清掉对应的临时记录。
     */
    fun applyRecentOps(serverSongs: List<SongInfo>): List<SongInfo> {
        val serverHashes = serverSongs.mapTo(HashSet()) { normKey(it.filePath) }
        recentRemovedHashes.iterator().let { it ->
            while (it.hasNext()) {
                if (it.next() !in serverHashes) it.remove()
            }
        }
        val filtered = serverSongs.filter { normKey(it.filePath) !in recentRemovedHashes }
        val existing = filtered.mapTo(HashSet()) { normKey(it.filePath) }
        val toPrepend = mutableListOf<SongInfo>()
        recentLikedSongs.forEach { (hash, song) ->
            if (hash in existing) {
                recentLikedSongs.remove(hash)
            } else {
                toPrepend.add(song)
            }
        }
        if (toPrepend.isEmpty()) return filtered
        return toPrepend.reversed() + filtered
    }

    /** 最近成功喜欢、但官方列表可能还没同步到的歌曲（供已打开的「我喜欢的」页即时追加） */
    fun recentLikedSongsSnapshot(): List<SongInfo> = recentLikedSongs.values.toList()

    /** 官方歌单列表（自己创建的 + 默认歌单） */
    suspend fun officialPlaylists(uid: Long): Result<List<UserPlaylistItem>> =
        withContext(Dispatchers.IO) {
            if (uid <= 0L) return@withContext Result.failure(IllegalStateException("未登录"))
            if (KuGouApi.token.isBlank()) return@withContext Result.failure(IllegalStateException("未登录"))
            try {
                val resp = KuGouApi.service.getUserPlaylist(KuGouApi.token, uid, 1, 100)
                val list = resp.data?.list.orEmpty()
                // 用官方数量初始化歌单计数，后续本地加歌 +1 才有正确基线
                list.forEach { KuGouApi.recordPlaylistRealCount(it.listid, it.songcount) }
                Result.success(list.filter { it.is_default == 1 || it.list_create_userid == uid })
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /** 新建官方歌单，返回新歌单 id */
    suspend fun createPlaylist(name: String): Result<Long> = withContext(Dispatchers.IO) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return@withContext Result.failure(IllegalStateException("歌单名不能为空"))
        val id = KuGouApi.createKugouPlaylist(trimmed)
        if (id != null && id > 0L) Result.success(id)
        else Result.failure(IllegalStateException("创建歌单失败"))
    }

    /** 添加歌曲到官方歌单（listVer 可传 0，加歌对版本号宽松） */
    suspend fun addSongToPlaylist(playlistId: Long, song: SongInfo, listVer: Long = 0L): Result<Unit> =
        withContext(Dispatchers.IO) {
            val ok = KuGouApi.addSongToKugouPlaylist(playlistId, song, listVer)
            if (ok) Result.success(Unit)
            else Result.failure(IllegalStateException("添加失败，请检查网络/登录"))
        }

    /** 退出/切号时清内存态（缓存按 uid 隔离） */
    fun reset() {
        pendingDesired.clear()
        _pendingHashes.value = emptySet()
        _likedHashes.value = emptySet()
        recentLikedSongs.clear()
        recentRemovedHashes.clear()
        primedUid = 0L
        fetchedAt = 0L
    }

    private fun saveCache(context: Context, uid: Long, hashes: Set<String>, markFetched: Boolean = true) {
        val editor = prefs(context).edit().putStringSet(KEY_LIKED_PREFIX + uid, hashes.toSet())
        if (markFetched) editor.putLong(KEY_FETCHED_AT_PREFIX + uid, System.currentTimeMillis())
        editor.apply()
    }
}
