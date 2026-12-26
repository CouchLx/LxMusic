package com.example.lxmusic.data

import android.content.Context
import android.util.Log
import android.util.LruCache
import com.example.lxmusic.KuGouApi
import com.example.lxmusic.NeteaseApi
import com.example.lxmusic.model.SongInfo
import com.example.lxmusic.ui.lyrics.isNeteaseYrc
import com.example.lxmusic.ui.lyrics.isTtmlLyrics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

/**
 * 歌词三级缓存与并发加载仓库（内存 LruCache + 磁盘本地持久化 + 并发多源拉取 + 预加载）
 * 解决播放器打开时“歌词正在加载”卡顿几秒的问题，实现毫秒级秒开与无缝升级。
 */
object LyricRepository {
    private const val TAG = "LyricRepository"

    // 内存 LruCache（保留最近 200 首歌的歌词，0ms 响应）
    private val memoryCache = LruCache<String, String>(200)

    // 翻译内存缓存（进程内；主歌词已持久化，翻译体积小走内存即可）
    private val translationMemory = LruCache<String, String>(200)

    // 缓存版本：歌词来源策略变更（2026-10-25 改为平台原生精确匹配）后，
    // 旧缓存里可能存着跨平台按歌名搜到的串版本歌词，用版本前缀强制失效一次
    private const val CACHE_VERSION = "v2_"

    fun getCacheKey(song: SongInfo): String {
        if (song.filePath.startsWith("lxsrc://")) {
            return "lx_" + song.filePath.removePrefix("lxsrc://")
        }
        if (song.filePath.startsWith("tx://") || song.filePath.startsWith("kw://") || song.filePath.startsWith("mg://")) {
            return CACHE_VERSION + "third_" + song.filePath
        }
        val isNetease = NeteaseApi.isNeteasePath(song.filePath)
        if (isNetease) {
            val id = NeteaseApi.neteaseSongIdOf(song.filePath) ?: 0L
            return CACHE_VERSION + "netease_$id"
        }
        val isLocal = song.filePath.startsWith("/")
        if (!isLocal) {
            val hash = song.filePath.split("|").firstOrNull()?.takeIf { it.isNotBlank() }
            if (!hash.isNullOrBlank()) {
                return CACHE_VERSION + "kugou_$hash"
            }
        }
        return "meta_${song.title.trim()}_${song.artist.trim()}"
    }

    // 本次进程内已确认"拿不到逐字"的歌曲（既无 AMLL TTML 也无 yrc）：
    // 这些歌（多为老歌）天生只有整行 LRC，每次播放/预加载都重打 AMLL 双镜像 + /lyric/new
    // 纯属浪费（一次播放 4-6 个请求）。标记后本次进程内直接走整行歌词，重启后再试一次。
    private val verbatimUnavailableKeys = java.util.Collections.newSetFromMap(
        java.util.concurrent.ConcurrentHashMap<String, Boolean>()
    )

    // ===== 「无逐字」结案证据 =====
    // 只有三个通道都**明确应答**「没有逐字」时，才允许写入 verbatimUnavailableKeys：
    // - 官方 /lyric/new 成功应答且无可用 yrc（yrcAbsentConfirmed）；
    // - AMLL 两个镜像都明确 404/不存在（amllMissConfirmed）；
    // - 酷狗跨源搜索无网络错误且无匹配（crossMissConfirmed）。
    // 网络超时/502/风控等瞬时失败不会入这些集合，下次播放仍会重试逐字。
    private val officialYrcKeys = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val yrcAbsentConfirmedKeys = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val amllMissConfirmedKeys = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val crossMissConfirmedKeys = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    private fun recordOfficialYrcPresent(key: String) {
        yrcAbsentConfirmedKeys.remove(key)
        officialYrcKeys.add(key)
        verbatimUnavailableKeys.remove(key)
    }

    private fun recordOfficialYrcAbsent(key: String) {
        officialYrcKeys.remove(key)
        yrcAbsentConfirmedKeys.add(key)
    }

    private fun recordOfficialYrcUnknown(key: String) {
        officialYrcKeys.remove(key)
        yrcAbsentConfirmedKeys.remove(key)
    }

    private fun recordAmllHit(key: String) {
        amllMissConfirmedKeys.remove(key)
        verbatimUnavailableKeys.remove(key)
    }

    private fun recordAmllMiss(key: String) {
        amllMissConfirmedKeys.add(key)
    }

    private fun recordAmllUnknown(key: String) {
        amllMissConfirmedKeys.remove(key)
    }

    /** 是否已是最高精度逐字歌词（AMLL TTML / 网易云 YRC / QQ QRC / 酷狗 KRC） */
    fun isVerbatimLyric(content: String?): Boolean {
        if (content.isNullOrBlank()) return false
        return isTtmlLyrics(content) ||
            isNeteaseYrc(content) ||
            com.example.lxmusic.ui.lyrics.isQrcLyrics(content) ||
            com.example.lxmusic.ui.lyrics.isKrcLyrics(content)
    }

    /** 本次进程内是否已确认这首歌没有逐字歌词（避免重复网络请求） */
    fun isVerbatimUnavailable(song: SongInfo): Boolean = verbatimUnavailableKeys.contains(getCacheKey(song))

    /** 标记：这首歌本次进程内已尝试过逐字升级但失败 */
    fun markVerbatimUnavailable(song: SongInfo) {
        val key = getCacheKey(song)
        if (NeteaseApi.isNeteasePath(song.filePath)) {
            // 网易云歌必须拿到三通道「明确无逐字」的证据才结案，
            // 否则网络失败/超时/风控/通道未走完会被误标成永久无逐字（本次进程内）。
            val confirmed = key in yrcAbsentConfirmedKeys &&
                key in amllMissConfirmedKeys &&
                key in crossMissConfirmedKeys
            if (!confirmed) {
                Log.d(TAG, "逐字缺失未确认（瞬时失败或通道未走完），本次不结案：${song.title} - ${song.artist}")
                return
            }
        }
        if (verbatimUnavailableKeys.add(key)) {
            Log.d(TAG, "逐字歌词不可用，本次进程内降级为整行歌词：${song.title} - ${song.artist}")
        }
    }

    /**
     * 同步读取内存缓存（0ms 极速响应，专供 Compose 首帧无闪烁渲染）
     */
    fun getMemoryCachedLyric(song: SongInfo): String? {
        val key = getCacheKey(song)
        return memoryCache.get(key)
    }

    /**
     * 读取翻译内存缓存（LRC 文本，供逐字歌词视图的 translatedLyrics 管线）
     */
    fun getTranslationMemory(song: SongInfo): String? {
        return translationMemory.get(getCacheKey(song))
    }

    private fun putTranslationMemory(song: SongInfo, text: String) {
        if (text.isNotBlank()) {
            translationMemory.put(getCacheKey(song), text)
        }
    }

    private fun getDiskFile(context: Context, key: String): File {
        val dir = File(context.cacheDir, "lyrics_cache").apply { if (!exists()) mkdirs() }
        val md5 = MessageDigest.getInstance("MD5").digest(key.toByteArray())
        val fileName = md5.joinToString("") { "%02x".format(it) } + ".lrc"
        return File(dir, fileName)
    }

    /**
     * 同步读取缓存：先查内存（0ms），再查磁盘（1-2ms）
     */
    fun getCachedLyric(context: Context, song: SongInfo): String? {
        val key = getCacheKey(song)
        // 1. 内存命中
        val mem = memoryCache.get(key)
        if (!mem.isNullOrBlank()) return mem

        // 2. 磁盘命中
        return try {
            val file = getDiskFile(context, key)
            if (file.exists() && file.length() > 0) {
                val content = file.readText()
                if (content.isNotBlank()) {
                    memoryCache.put(key, content)
                    content
                } else null
            } else null
        } catch (e: Exception) {
            Log.w(TAG, "Read disk lyric failed: ${e.message}")
            null
        }
    }

    /**
     * 写入缓存（内存 + 异步磁盘）。
     * 降级保护：已缓存逐字歌词（官方 YRC / TTML / QRC / KRC）时，不允许后到的整行 LRC 覆盖。
     * 主播放链路对同一首歌并发跑两条通路，逐字通路先完成、整行通路后完成时曾把缓存踩回 LRC。
     */
    suspend fun putCachedLyric(context: Context, song: SongInfo, lyric: String) = withContext(Dispatchers.IO) {
        if (lyric.isBlank()) return@withContext
        val key = getCacheKey(song)
        val existing = memoryCache.get(key) ?: try {
            val file = getDiskFile(context, key)
            if (file.exists() && file.length() > 0) file.readText() else null
        } catch (e: Exception) {
            null
        }
        if (!existing.isNullOrBlank() && isVerbatimLyric(existing) && !isVerbatimLyric(lyric)) {
            Log.d(TAG, "已有逐字歌词缓存，拒绝被整行歌词覆盖：${song.title} - ${song.artist}")
            return@withContext
        }
        memoryCache.put(key, lyric)
        try {
            val file = getDiskFile(context, key)
            file.writeText(lyric)
        } catch (e: Exception) {
            Log.w(TAG, "Write disk lyric failed: ${e.message}")
        }
    }

    /**
     * 极速拉取平台原生歌词（网易云或酷狗），通常 150ms-200ms 以内返回
     */
    suspend fun fetchNativeLyric(song: SongInfo): String? = withContext(Dispatchers.IO) {
        // 插件音源：直接问插件要歌词（LRC/逐字由插件决定）
        if (song.filePath.startsWith("lxsrc://")) {
            val ctx = com.example.lxmusic.data.plugin.PluginContext.get()
            if (ctx != null) {
                val result = runCatching {
                    com.example.lxmusic.data.plugin.PluginSourceProvider.getLyricLegacy(ctx, song.filePath)
                }.getOrNull()
                result?.second?.takeIf { it.isNotBlank() }?.let { putTranslationMemory(song, it) }
                result?.first?.takeIf { it.isNotBlank() }?.let { return@withContext it }
            }
            return@withContext null
        }
        // QQ/酷我/咪咕：内置链路的歌词接口已不可达（服务器内网化），只有插件能提供
        val thirdParty = when {
            song.filePath.startsWith("tx://") -> "tx"
            song.filePath.startsWith("kw://") -> "kw"
            song.filePath.startsWith("mg://") -> "mg"
            else -> null
        }
        if (thirdParty != null) {
            // QQ：先按 songmid 精确取 QQ 自己的 QRC/LRC（比按歌名搜索可靠，不会串版本）
            if (thirdParty == "tx") {
                val songmid = song.filePath.removePrefix("tx://").substringBefore('?')
                if (songmid.isNotBlank()) {
                    val direct = runCatching {
                        com.example.lxmusic.data.qq.QQMusicApi.fetchLyricBySongmid(
                            songmid = songmid,
                            title = song.title,
                            singer = song.artist,
                            intervalSec = (song.duration / 1000).coerceAtLeast(0)
                        )
                    }.getOrNull()
                    direct?.second?.takeIf { it.isNotBlank() }?.let { putTranslationMemory(song, it) }
                    direct?.first?.takeIf { it.isNotBlank() }?.let { return@withContext it }
                }
            }
            // QQ 直连失败 / 酷我 / 咪咕：走插件
            val ctx = com.example.lxmusic.data.plugin.PluginContext.get()
            if (ctx != null) {
                val rawId = song.filePath.substringAfter("://").substringBefore('?')
                val albumMid = runCatching {
                    android.net.Uri.parse(song.filePath).getQueryParameter("albummid")
                }.getOrNull()
                val metaKey = when (thirdParty) {
                    "tx" -> "txmeta|$rawId"
                    "kw" -> "kwmeta|$rawId"
                    "mg" -> "mgmeta|$rawId"
                    else -> null
                }
                val stored = metaKey?.let {
                    com.example.lxmusic.data.plugin.PluginSongStore.get(ctx, it)?.toString()
                }
                val musicInfo = stored ?: org.json.JSONObject().apply {
                    put("id", rawId)
                    put("songmid", rawId)
                    if (thirdParty == "kw") put("hash", rawId)
                    if (thirdParty == "tx" && !albumMid.isNullOrBlank()) put("albumMid", albumMid)
                    put("name", song.title)
                    put("singer", song.artist)
                    put("interval", (song.duration / 1000).toInt())
                }.toString()
                val fromPlugin = runCatching {
                    com.example.lxmusic.data.plugin.PluginSourceProvider.resolveLyric(
                        ctx, thirdParty, musicInfo
                    )
                }.getOrNull()
                fromPlugin?.second?.takeIf { it.isNotBlank() }?.let { putTranslationMemory(song, it) }
                fromPlugin?.first?.takeIf { it.isNotBlank() }?.let { return@withContext it }
            }
            return@withContext null
        }
        // 插件（落雪源）：默认服务器/内置歌词优先，插件只做兜底；
        // 开启「优先用插件」时才先问插件（且只有逐字歌词才立即采用，整行 LRC 不能截断内置链路）。
        var pluginFallback: String? = null
        val pluginCtx = com.example.lxmusic.data.plugin.PluginContext.get()
        val resolveFirst = pluginCtx != null &&
                com.example.lxmusic.data.plugin.PluginSourceProvider.isResolveFirst(pluginCtx)
        val pluginPlatform = when {
            NeteaseApi.isNeteasePath(song.filePath) -> "wy"
            !song.filePath.startsWith("/") -> "kg"
            else -> null
        }
        var pluginTried = false
        if (resolveFirst && pluginCtx != null && pluginPlatform != null) {
            pluginTried = true
            val pluginLyric = fetchLyricViaPlugin(song, pluginPlatform)
            if (pluginLyric != null) {
                if (isVerbatimLyric(pluginLyric)) return@withContext pluginLyric
                pluginFallback = pluginLyric
            }
        }
        try {
            if (NeteaseApi.isNeteasePath(song.filePath)) {
                val id = NeteaseApi.neteaseSongIdOf(song.filePath)
                if (id == null) {
                    pluginFallback?.let { return@withContext it }
                    return@withContext null
                }
                val key = getCacheKey(song)
                // 走 /lyric/new 拿逐字 YRC（/lyric 永远没有 yrc），缺失时回退标准 LRC
                val bundle = NeteaseLyricSource.fetch(id)
                val official = bundle.lyric?.takeIf { it.isNotBlank() }
                // 顺带缓存网易云翻译（tlyric/ytlrc），翻译通路 0 额外请求
                bundle.translation?.let { putTranslationMemory(song, it) }
                when {
                    official != null && bundle.isVerbatim -> {
                        recordOfficialYrcPresent(key)
                        return@withContext official
                    }
                    bundle.yrcChecked -> recordOfficialYrcAbsent(key)
                    else -> recordOfficialYrcUnknown(key)
                }
                // 官方没有 yrc：插件若给了逐字（TTML 等）优先于整行 LRC；
                // 否则用官方标准 LRC，插件 LRC 仅作兜底（官方接口失败时）。
                val pluginVerbatim = pluginFallback?.takeIf { isVerbatimLyric(it) }
                val chosen = pluginVerbatim ?: official ?: pluginFallback
                if (chosen != null) {
                    if (isVerbatimLyric(chosen)) verbatimUnavailableKeys.remove(key)
                    return@withContext chosen
                }
            } else if (!song.filePath.startsWith("/")) {
                val hash = song.filePath.split("|").firstOrNull()?.takeIf { it.isNotBlank() }
                if (!hash.isNullOrBlank()) {
                    val searchResp = KuGouApi.service.searchLyric(hash)
                    val candidate = searchResp.candidates?.firstOrNull()
                    if (candidate?.id != null && candidate.accesskey != null) {
                        // 1. 酷狗自己的逐字 KRC（按 hash 精确匹配，decodeContent 已解码）
                        val krc = runCatching {
                            KuGouApi.service.getLyric(
                                candidate.id,
                                candidate.accesskey,
                                fmt = "krc",
                                decode = "true"
                            )
                        }.getOrNull()
                        krc?.decodeContent?.takeIf { it.isNotBlank() }?.let { return@withContext it }
                        // 2. 普通 LRC 兜底
                        val lyricResp = runCatching {
                            KuGouApi.service.getLyric(candidate.id, candidate.accesskey, fmt = "lrc")
                        }.getOrNull()
                        val lrcText = lyricResp?.decodeContent?.takeIf { it.isNotBlank() }
                            ?: lyricResp?.content?.let { content ->
                                try {
                                    String(android.util.Base64.decode(content, android.util.Base64.DEFAULT))
                                } catch (_: Exception) {
                                    content
                                }
                            }
                        if (!lrcText.isNullOrBlank()) return@withContext lrcText
                    }
                }
                pluginFallback?.let { return@withContext it }
            } else {
                pluginFallback?.let { return@withContext it }
            }
        } catch (e: Exception) {
            Log.w(TAG, "fetchNativeLyric failed: ${e.message}")
        }
        if (pluginFallback != null) return@withContext pluginFallback
        // 内置链路没有拿到歌词时，再用插件兜底
        if (!resolveFirst && !pluginTried && pluginCtx != null && pluginPlatform != null) {
            val fallback = runCatching { fetchLyricViaPlugin(song, pluginPlatform) }.getOrNull()
            if (!fallback.isNullOrBlank()) return@withContext fallback
        }
        null
    }

    /** 通过落雪音源插件获取歌词（wy / kg 的 musicInfo 按平台约定补字段） */
    private suspend fun fetchLyricViaPlugin(song: SongInfo, platform: String): String? {
        val pluginCtx = com.example.lxmusic.data.plugin.PluginContext.get() ?: return null
        val musicInfo = org.json.JSONObject().apply {
            if (platform == "wy") {
                val id = NeteaseApi.neteaseSongIdOf(song.filePath) ?: 0L
                put("id", id)
                put("songmid", id.toString())
            } else {
                val hash = song.filePath.substringBefore('|')
                put("hash", hash)
                put("songmid", hash)
                put("albumAudioId", song.filePath.substringAfter('|', "0"))
            }
            put("name", song.title)
            put("singer", song.artist)
            put("interval", (song.duration / 1000).toInt())
        }.toString()
        val fromPlugin = runCatching {
            com.example.lxmusic.data.plugin.PluginSourceProvider.resolveLyric(
                pluginCtx, platform, musicInfo
            )
        }.getOrNull()
        fromPlugin?.second?.takeIf { it.isNotBlank() }?.let { putTranslationMemory(song, it) }
        return fromPlugin?.first?.takeIf { it.isNotBlank() }
    }

    /**
     * 平台对应的高精度逐字歌词（兜底通道）：
     * - 网易云：官方 YRC 已存在则返回 null（不覆盖官方逐字）；官方无 YRC 时才取 AMLL TTML
     * - 酷狗：逐字 KRC 已在 fetchNativeLyric 按 hash 精确取到，这里不再跨平台搜索
     * - QQ / 酷我 / 插件源：本平台直连或插件在 fetchNativeLyric 处理
     * - 本地文件：仍用 AMLL 按歌名+歌手+时长匹配
     */
    suspend fun fetchAmllLyric(song: SongInfo): String? = withContext(Dispatchers.IO) {
        try {
            when {
                NeteaseApi.isNeteasePath(song.filePath) -> {
                    val id = NeteaseApi.neteaseSongIdOf(song.filePath) ?: return@withContext null
                    val key = getCacheKey(song)
                    // 官方 YRC 优先：NeteaseLyricSource 内部有进程缓存 + 并发合并，
                    // 这里不会重复打 /lyric/new（Native 通路已拉过则直接命中缓存）。
                    // 若官方有逐字，AMLL TTML（第三方）不得覆盖官方逐字。
                    val official = NeteaseLyricSource.fetch(id)
                    when {
                        official.isVerbatim -> {
                            recordOfficialYrcPresent(key)
                            return@withContext null
                        }
                        official.yrcChecked -> recordOfficialYrcAbsent(key)
                        else -> recordOfficialYrcUnknown(key)
                    }
                    val amll = AmllLyricFetcher.fetchAMLLByNeteaseIdResult(id)
                    when (amll.status) {
                        AmllLyricFetcher.AmllFetchStatus.HIT -> {
                            recordAmllHit(key)
                            amll.ttml?.takeIf { it.isNotBlank() }
                        }
                        AmllLyricFetcher.AmllFetchStatus.NOT_FOUND -> {
                            recordAmllMiss(key)
                            null
                        }
                        AmllLyricFetcher.AmllFetchStatus.ERROR -> {
                            recordAmllUnknown(key)
                            null
                        }
                    }
                }
                song.filePath.startsWith("/") -> {
                    val result = AmllLyricFetcher.searchAndFetchAMLL(
                        title = song.title,
                        artist = song.artist,
                        durationMs = song.duration
                    )
                    if (!result.isNullOrBlank() && (isTtmlLyrics(result) || isNeteaseYrc(result))) result else null
                }
                // 在线歌曲：酷狗 KRC / QQ QRC / 酷我 / 插件均已在 fetchNativeLyric
                // 按本平台 id 精确匹配，这里返回 null，避免按歌名跨平台搜索导致歌词串版本
                else -> null
            }
        } catch (e: Exception) {
            Log.w(TAG, "fetchAmllLyric failed: ${e.message}")
            null
        }
    }

    /**
     * 翻译兜底通路：主歌词已缓存（逐字命中、A/B 通路被跳过）时补拉翻译。
     * 网易云走 tlyric；酷狗/本地走 QQ 搜索通路只取 trans。
     */
    suspend fun fetchTranslation(song: SongInfo): String? = withContext(Dispatchers.IO) {
        getTranslationMemory(song)?.let { return@withContext it }
        try {
            if (NeteaseApi.isNeteasePath(song.filePath)) {
                val id = NeteaseApi.neteaseSongIdOf(song.filePath) ?: return@withContext null
                val t = NeteaseLyricSource.fetch(id).translation
                if (!t.isNullOrBlank()) {
                    putTranslationMemory(song, t)
                    return@withContext t
                }
                null
            } else {
                val (_, trans) = com.example.lxmusic.data.qq.QQMusicApi.searchAndFetchLyricWithTranslation(
                    title = song.title,
                    artist = song.artist,
                    durationMs = song.duration
                )
                if (!trans.isNullOrBlank()) {
                    putTranslationMemory(song, trans)
                    trans
                } else null
            }
        } catch (e: Exception) {
            Log.w(TAG, "fetchTranslation failed: ${e.message}")
            null
        }
    }

    /**
     * 跨源逐字兜底适用的平台：目前仅网易云。
     * 酷狗原生就是 KRC、QQ/酷我/插件各自已有通路，再跨源只会重复请求。
     */
    fun supportsCrossSourceVerbatim(song: SongInfo): Boolean = NeteaseApi.isNeteasePath(song.filePath)

    /**
     * 跨源逐字兜底：按歌名+歌手去酷狗找 KRC，时长 ±2s + 文本重合率双校验才采用。
     * 仅当官方 YRC 和 AMLL TTML 都拿不到时调用（内部已做平台判断）。
     *
     * @param referenceLyric 该歌已有的整行歌词，用作文本校验基准（为空则直接放弃）
     */
    suspend fun fetchCrossSourceVerbatim(song: SongInfo, referenceLyric: String?): String? {
        if (!supportsCrossSourceVerbatim(song)) return null
        val key = getCacheKey(song)
        val result = runCatching {
            CrossSourceLyric.fetchKugouVerbatimDetailed(song, referenceLyric)
        }.getOrNull()
        if (result == null) {
            // 跨源通道异常：不算「确认无逐字」
            crossMissConfirmedKeys.remove(key)
            return null
        }
        if (!result.krc.isNullOrBlank()) {
            crossMissConfirmedKeys.remove(key)
            verbatimUnavailableKeys.remove(key)
            return result.krc
        }
        if (result.definitive) crossMissConfirmedKeys.add(key) else crossMissConfirmedKeys.remove(key)
        return null
    }

    /**
     * 后台静默预加载指定歌曲（预加载下一首或当前列表曲目）
     */
    suspend fun preload(context: Context, song: SongInfo?) = withContext(Dispatchers.IO) {
        if (song == null) return@withContext
        val existing = getCachedLyric(context, song)
        if (isVerbatimLyric(existing)) {
            return@withContext // 已经是最高精度逐字歌词，无需预加载
        }
        // 本进程已确认这首歌没有逐字歌词：已有整行歌词就不要再打网络了
        if (!existing.isNullOrBlank() && isVerbatimUnavailable(song)) {
            return@withContext
        }
        // 1. 极速先预加载 Native 确保保底命中（~150ms）；酷狗这里会拿到逐字 KRC，
        //    旧 LRC 缓存也顺带升级
        val native = fetchNativeLyric(song)
        if (!native.isNullOrBlank()) {
            if (existing.isNullOrBlank() || isVerbatimLyric(native)) {
                putCachedLyric(context, song, native)
            }
        }
        // 2. 后台获取高精度逐字歌词（网易云 AMLL；本地文件 AMLL 匹配）
        val advanced = fetchAmllLyric(song)
        if (!advanced.isNullOrBlank()) {
            putCachedLyric(context, song, advanced)
            return@withContext
        }
        // 3. 跨源逐字兜底：官方无 YRC + AMLL 未收录 → 借酷狗 KRC（时长/文本双校验）
        if (!isVerbatimLyric(native)) {
            val reference = native?.takeIf { it.isNotBlank() } ?: existing
            val cross = fetchCrossSourceVerbatim(song, reference)
            if (!cross.isNullOrBlank()) {
                putCachedLyric(context, song, cross)
                return@withContext
            }
        }
        // 4. 全部通道都没拿到逐字 → 本进程内结案，避免每次预加载都重试
        if (!native.isNullOrBlank() && !isVerbatimLyric(native)) {
            markVerbatimUnavailable(song)
        }
    }
}
