package com.example.lxmusic.data.search

import com.example.lxmusic.model.SongInfo

/**
 * 歌单详情内存缓存（公开歌单 / 网易云 / QQ / 酷狗官方歌单共用）：
 * 首次进入某歌单时把已加载的歌曲缓存起来；再次点进同一个歌单先立即显示缓存内容，
 * 不再每次都转圈重新拉取。缓存过期（默认 60 秒）时再静默刷新首屏。
 */
object PlaylistDetailCache {
    data class Entry(
        val songs: List<SongInfo>,
        val total: Int,
        val page: Int,
        val noMore: Boolean,
        val timestamp: Long,
    )

    private const val MAX_ENTRIES = 16

    private val map = object : LinkedHashMap<String, Entry>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>?): Boolean =
            size > MAX_ENTRIES
    }

    private fun key(platform: String, id: String) = "$platform:$id"

    @Synchronized
    fun get(platform: String, id: String): Entry? = map[key(platform, id)]

    @Synchronized
    fun put(platform: String, id: String, entry: Entry) {
        map[key(platform, id)] = entry
    }

    @Synchronized
    fun remove(platform: String, id: String) {
        map.remove(key(platform, id))
    }

    fun isStale(entry: Entry, maxAgeMs: Long = 60_000L): Boolean =
        System.currentTimeMillis() - entry.timestamp > maxAgeMs
}
