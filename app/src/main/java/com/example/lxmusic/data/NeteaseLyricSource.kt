package com.example.lxmusic.data

import com.example.lxmusic.NeteaseApi
import com.example.lxmusic.ui.lyrics.isNeteaseYrc
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * 网易云歌词取词策略（逐字优先）。
 *
 * 关键事实（网易云api.txt `/lyric/new` 章节 + 内网 NCM 实测）：
 *
 * 1. `/lyric`：只返回 `lrc` / `tlyric` / `romalrc`，**从不返回 `yrc`**。
 * 2. `/lyric/new`：返回 `yrc`（逐字，逐字歌词有无取决于歌曲本身）、`ytlrc`（逐字翻译）。
 *    yrc 行格式为 `[行开始毫秒,行时长毫秒](字开始毫秒,字时长毫秒,0)文字…`。
 * 3. 逐字版本由 `yv` / `ytv` / `yrv` 控制，官方客户端与主流实现传 `1`；传 `-1`
 *    在部分服务端实现里拿不到 yrc（曾导致「大量歌曲没有官方逐字」）。
 *
 * 另一个坑：`/lyric/new` 在**有逐字版本**的歌曲上会把 `lrc` 字段换成
 * `{"t":0,"c":[{"tx":"作词: "}...]}` 这种 JSON 元数据（不是标准 LRC 文本），
 * 所以 yrc 缺失时不能直接用它兜底，必须回退老接口 `/lyric` 取标准 LRC。
 */
data class NeteaseLyricBundle(
    /** 主歌词：优先逐字 YRC，其次标准 LRC；都没有则 null */
    val lyric: String? = null,
    /** 翻译：ytlrc（逐字翻译）优先，其次 tlyric（整行翻译） */
    val translation: String? = null,
    /**
     * `/lyric/new` 是否**成功应答**（用于区分「官方确实没有 yrc」与「网络失败/超时」）。
     * false 表示本次没问到官方结果，调用方不得据此标记「该曲无逐字」。
     */
    val yrcChecked: Boolean = false
) {
    /** 是否拿到真正的逐字歌词 */
    val isVerbatim: Boolean
        get() = !lyric.isNullOrBlank() && isNeteaseYrc(lyric)
}

object NeteaseLyricSource {

    /**
     * 进程内缓存：仅缓存「/lyric/new 成功应答」的结果（含官方确认无 yrc 的情况），
     * 网络失败不缓存，下次仍会重试。这样 Native 通道与 AMLL 通道、翻译通道
     * 对同一首歌不会重复打 `/lyric/new`。
     */
    private const val CACHE_LIMIT = 64
    private val cache = object : LinkedHashMap<Long, NeteaseLyricBundle>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, NeteaseLyricBundle>?): Boolean =
            size > CACHE_LIMIT
    }

    /** 并发合并：A/B 两条通道同时要同一首歌的歌词时只发一次请求 */
    private val inFlight = ConcurrentHashMap<Long, CompletableDeferred<NeteaseLyricBundle>>()

    /**
     * 拉取一首网易云歌曲的歌词（一次网络往返优先命中逐字）。
     *
     * 顺序：
     * 1. `/lyric/new` → yrc 命中就直接返回（顺带拿到 ytlrc/tlyric 翻译）
     * 2. yrc 缺失 → `/lyric` 取标准 LRC（`/lyric/new` 的 lrc 此时是 JSON 元数据）
     * 3. `/lyric` 异常 → 用 `/lyric/new` 的 lrc，但前提是它确实是 LRC 文本
     */
    suspend fun fetch(songId: Long): NeteaseLyricBundle {
        if (songId <= 0L) return NeteaseLyricBundle()
        synchronized(cache) { cache[songId]?.let { return it } }

        val deferred = CompletableDeferred<NeteaseLyricBundle>()
        val existing = inFlight.putIfAbsent(songId, deferred)
        if (existing != null) return existing.await()

        return try {
            val result = withContext(Dispatchers.IO) { fetchFromNetwork(songId) }
            if (result.yrcChecked) {
                synchronized(cache) { cache[songId] = result }
            }
            deferred.complete(result)
            result
        } catch (t: Throwable) {
            deferred.completeExceptionally(t)
            throw t
        } finally {
            inFlight.remove(songId, deferred)
        }
    }

    /** 供测试/账号切换时清理进程内缓存 */
    fun clearCache() {
        synchronized(cache) { cache.clear() }
    }

    private suspend fun fetchFromNetwork(songId: Long): NeteaseLyricBundle = withContext(Dispatchers.IO) {
        // 1. 逐字通道
        val advanced = runCatching { NeteaseApi.service.getLyricNew(songId) }.getOrNull()
        // code 非 200（如 -460 风控 / 301 需要登录）不算「官方确认无 yrc」
        val advancedOk = advanced != null && (advanced.code == 200 || advanced.code == 0)
        val advancedTranslation = advanced?.ytlrc?.lyric?.takeIf { it.isNotBlank() }
            ?: advanced?.tlyric?.lyric?.takeIf { it.isNotBlank() }
        val yrc = advanced?.yrc?.lyric?.takeIf { it.isNotBlank() && isNeteaseYrc(it) }
        if (yrc != null) {
            return@withContext NeteaseLyricBundle(
                lyric = yrc,
                translation = advancedTranslation,
                yrcChecked = advancedOk
            )
        }

        // 2. 整行通道（标准 LRC + tlyric）
        val plain = runCatching { NeteaseApi.service.getLyric(songId) }.getOrNull()
        val plainLrc = plain?.lrc?.lyric?.takeIf { it.isNotBlank() && !isJsonMetadataOnly(it) }
        val translation = plain?.tlyric?.lyric?.takeIf { it.isNotBlank() } ?: advancedTranslation
        val lyric = plainLrc
            ?: advanced?.lrc?.lyric?.takeIf { it.isNotBlank() && !isJsonMetadataOnly(it) }

        NeteaseLyricBundle(lyric = lyric, translation = translation, yrcChecked = advancedOk)
    }

    /** `/lyric/new` 在有逐字版本时把 lrc 换成 JSON 元数据行，这种内容不是歌词 */
    private fun isJsonMetadataOnly(text: String): Boolean {
        val firstLine = text.lineSequence().firstOrNull { it.isNotBlank() } ?: return true
        return firstLine.trimStart().startsWith("{")
    }
}
