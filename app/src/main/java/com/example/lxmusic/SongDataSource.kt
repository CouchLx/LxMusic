package com.example.lxmusic

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultHttpDataSource
import com.example.lxmusic.data.lxmc.LxmcSong
import com.example.lxmusic.data.lxmc.LxmcSourceMatcher
import com.example.lxmusic.data.plugin.PluginContext
import com.example.lxmusic.data.plugin.PluginPlayback
import com.example.lxmusic.data.plugin.PluginSongStore
import com.example.lxmusic.data.plugin.PluginSourceProvider
import kotlinx.coroutines.runBlocking
import org.json.JSONObject

/**
 * 自定义 DataSource：接收 song://hash|album_audio_id 格式的 URI，
 * 自动从 API 获取真实播放 URL，然后用 DefaultHttpDataSource 播放。
 */
@OptIn(UnstableApi::class)
class SongDataSource : DataSource {

    private var inner: DataSource? = null

    companion object {
        // 存储最近获取的歌曲时长（毫秒），供外部读取
        var lastTimeLength: Long = 0
            private set
    }

    override fun addTransferListener(transferListener: androidx.media3.datasource.TransferListener) {}

    /** 插件解析预算：未激活时插件是唯一出路，给足时间；已激活时快速失败回退内置 */
    private fun pluginBudgetMs(): Long = if (BffApi.onlineAllowed) 5_000L else 12_000L

    private fun notifyPluginFailure(context: android.content.Context, label: String) {
        if (BffApi.onlineAllowed) return
        val reason = com.example.lxmusic.data.plugin.PluginSourceProvider.lastResolveError
            ?: "未返回播放地址"
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            android.widget.Toast.makeText(
                context, "$label 音源解析失败：$reason", android.widget.Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun openWithUrl(dataSpec: DataSpec, url: String): Long {
        val innerSource = androidx.media3.datasource.DefaultHttpDataSource.Factory()
            .setConnectTimeoutMs(15000)
            .setReadTimeoutMs(15000)
            .setAllowCrossProtocolRedirects(true)
            .createDataSource()
        val innerSpec = DataSpec.Builder()
            .setUri(url)
            .setPosition(dataSpec.position)
            .setLength(dataSpec.length)
            .setKey(dataSpec.key)
            .build()
        inner = innerSource
        return innerSource.open(innerSpec)
    }

    // ==================== 网易云：内置/服务器链路 & 插件兜底 ====================

    private fun resolveNeteaseViaPlugin(context: android.content.Context, songId: Long): String? {
        val current = PluginPlayback.currentSong
        val storedInfo = PluginSongStore.get(context, "wymeta|$songId")?.toString()
        val infoJson = storedInfo ?: JSONObject().apply {
            put("id", songId)
            put("songmid", songId.toString())
            if (current != null && current.filePath == "netease://$songId") {
                put("name", current.title)
                put("singer", current.artist)
                put("albumName", "")
                put("interval", (current.duration / 1000).toInt())
            }
        }.toString()
        val url = runBlocking {
            PluginSourceProvider.resolveMusicUrl(
                context, "wy", infoJson, KuGouApi.audioQuality ?: "flac", pluginBudgetMs()
            )
        }
        if (!url.isNullOrBlank()) {
            android.util.Log.d("LxMusic", "SongDataSource: 插件直链(网易云) id=$songId")
            KuGouApi.lastBitRate = 320000
            KuGouApi.lastExtName = url.substringBefore('?').substringAfterLast('.', "")
            lastTimeLength = 0
        }
        return url?.takeIf { it.isNotBlank() }
    }

    private fun resolveNeteaseBuiltIn(songId: Long): String? = runBlocking {
        var resultUrl: String? = null
        try {
            for ((idx, level) in NeteaseApi.qualityLevels().withIndex()) {
                val resp = NeteaseApi.service.getSongUrl(songId, level)
                val data = resp.data?.firstOrNull()
                val url = data?.url
                if (!url.isNullOrBlank()) {
                    if (data.isTrial) {
                        android.util.Log.w("LxMusic", "SongDataSource: 网易云歌曲为试听片段 id=$songId level=$level")
                    }
                    // 复用酷狗音质徽章字段（PlayerStage 读取），按 level 估算码率
                    KuGouApi.lastBitRate = NeteaseApi.bitrateOf(level)
                    KuGouApi.lastExtName = data.type
                    lastTimeLength = 0
                    android.util.Log.d("LxMusic", "SongDataSource: 网易云 id=$songId, level=$level, type=${data.type}")
                    resultUrl = url
                    break
                }
                android.util.Log.d("LxMusic", "SongDataSource: 网易云 id=$songId level=$level 不可用, 尝试下一档")
            }
        } catch (e: Exception) {
            android.util.Log.e("LxMusic", "SongDataSource: 网易云获取URL失败", e)
        }
        resultUrl
    }

    // ==================== 酷狗：内置/服务器链路 & 插件兜底 ====================

    private fun resolveKugouViaPlugin(context: android.content.Context, hash: String, albumAudioId: Long): String? {
        val current = PluginPlayback.currentSong
        // 搜索结果里保存过完整 musicInfo（含真实 albumId），优先使用
        val storedInfo = PluginSongStore.get(context, "kgmeta|$hash|$albumAudioId")?.toString()
        val infoJson = storedInfo ?: JSONObject().apply {
            put("hash", hash)
            put("songmid", hash)
            put("albumId", albumAudioId)
            put("albumAudioId", albumAudioId)
            if (current != null && current.filePath.substringBefore('|').equals(hash, true)) {
                put("name", current.title)
                put("singer", current.artist)
                put("interval", (current.duration / 1000).toInt())
            }
        }.toString()
        val url = runBlocking {
            PluginSourceProvider.resolveMusicUrl(
                context, "kg", infoJson, KuGouApi.audioQuality ?: "flac", pluginBudgetMs()
            )
        }
        if (!url.isNullOrBlank()) {
            android.util.Log.d("LxMusic", "SongDataSource: 插件直链(酷狗) hash=$hash")
            KuGouApi.lastBitRate = 320000
            KuGouApi.lastExtName = url.substringBefore('?').substringAfterLast('.', "")
            lastTimeLength = 0
        }
        return url?.takeIf { it.isNotBlank() }
    }

    private fun resolveKugouBuiltIn(hash: String, albumAudioId: Long): String? = runBlocking {
        // 音质降级链：从用户选择的音质开始，逐级降到最低
        // 明确音质(320/flac)优先于模糊音质(high)，避免 "high" 返回低码率就停止
        val explicitQualities = listOf("flac", "320", "128")
        val qualityChain = buildList {
            val q = KuGouApi.audioQuality
            if (q != null) add(q)
            for (fallback in explicitQualities) {
                if (fallback != q) add(fallback)
            }
            if (q != "high") add("high")
            add("") // 最后用默认
        }.distinct()

        var resultUrl: String? = null
        lastTimeLength = 0
        try {
            // BFF 优先：设置里配置了 bff_url 时走 Java 聚合后端（失败自动回退原链路）
            if (BffApi.isEnabled) {
                val bff = BffApi.play("kg:$hash:$albumAudioId", KuGouApi.audioQuality ?: "flac")
                if (bff?.ok == true && !bff.url.isNullOrBlank()) {
                    KuGouApi.lastBitRate = if ((bff.bitRate ?: 0) > 0) bff.bitRate!! else 320000
                    KuGouApi.lastExtName = bff.extName
                    lastTimeLength = bff.durationMs ?: 0L
                    android.util.Log.d("LxMusic", "SongDataSource: BFF 直链 hash=$hash, ext=${bff.extName}")
                    return@runBlocking bff.url!!
                }
                android.util.Log.w("LxMusic", "SongDataSource: BFF 取流不可用(${bff?.message})，回退原链路")
            }
            // 借号取流：走独立的 ownerService（Cookie 上下文与普通请求隔离，
            // 已激活时固定用 owner 账号身份，未激活回退当前用户），不再用全局开关
            val authMethod = when {
                KuGouApi.ownerToken.isNotBlank() -> "ownerToken"
                else -> "userToken"
            }
            android.util.Log.d("LxMusic", "SongDataSource: 解析 hash=$hash, auth=$authMethod")
            val lastIndex = qualityChain.size - 1
            for ((idx, quality) in qualityChain.withIndex()) {
                val qParam = quality.ifBlank { null }
                val resp = KuGouApi.ownerService.getSongUrl(hash, albumAudioId, qParam)
                val url = resp.play_url
                val isLast = idx == lastIndex
                // 成功条件：status=1、有URL、bitRate>0
                // 非最后一项时要求 bitRate>=128，避免 "high" 返回低码率就停止尝试
                val accepted = resp.status == 1 && !url.isNullOrBlank() && resp.bitRate > 0
                        && (isLast || resp.bitRate >= 128)
                if (accepted) {
                    KuGouApi.lastBitRate = resp.bitRate
                    KuGouApi.lastExtName = resp.extName
                    lastTimeLength = resp.timeLength.toLong() * 1000 // 转为毫秒
                    android.util.Log.d("LxMusic", "SongDataSource: hash=$hash, quality=$qParam, bitRate=${resp.bitRate}, extName=${resp.extName}, timeLength=${resp.timeLength}")
                    resultUrl = url
                    break
                }
                val reason = when {
                    resp.status != 1 -> "status=${resp.status}"
                    url.isNullOrBlank() -> "URL为空"
                    resp.bitRate == 0 -> "bitRate=0"
                    resp.bitRate < 128 -> "bitRate=${resp.bitRate}<128"
                    else -> "未知"
                }
                android.util.Log.d("LxMusic", "SongDataSource: hash=$hash, quality=$qParam 不可用($reason), 尝试下一音质")
            }
        } catch (e: Exception) {
            KuGouApi.lastBitRate = 0
            KuGouApi.lastExtName = null
            android.util.Log.e("LxMusic", "SongDataSource: 获取URL失败", e)
        }
        resultUrl
    }

    /** 酷我/咪咕/QQ 兜底匹配用的歌曲元数据（当前播放歌曲或导入时缓存的 meta） */
    private fun currentSongForMatch(platform: String, rawId: String): LxmcSong? {
        val current = PluginPlayback.currentSong
        if (current != null && current.title.isNotBlank()) {
            return LxmcSong(
                source = platform,
                platformId = rawId,
                title = current.title,
                artist = current.artist,
                durationMs = current.duration
            )
        }
        val ctx = PluginContext.get() ?: return null
        val metaKey = when (platform) {
            "kw" -> "kwmeta|$rawId"
            "mg" -> "mgmeta|$rawId"
            "tx" -> "txmeta|$rawId"
            else -> null
        }
        val stored = metaKey?.let { PluginSongStore.get(ctx, it) } ?: return null
        val title = stored.optString("name")
        if (title.isBlank()) return null
        return LxmcSong(
            source = platform,
            platformId = rawId,
            title = title,
            artist = stored.optString("singer"),
            durationMs = stored.optLong("interval", 0L) * 1000L
        )
    }

    /**
     * 服务器平台兜底：把酷我/咪咕/QQ 歌曲按歌名+歌手+时长匹配到网易云/酷狗，
     * 再用内置/服务器链路取流；匹配不到或服务器链路不可用时返回 null，由插件兜底。
     */
    private fun resolveViaServerMatch(context: android.content.Context, platform: String, rawId: String): String? {
        // 未激活时服务器/内置链路不可用，直接交给插件兜底
        if (!BffApi.onlineAllowed) return null
        val song = currentSongForMatch(platform, rawId) ?: return null
        val matched = runBlocking {
            runCatching { LxmcSourceMatcher.matchOnServer(song) }.getOrNull()
        } ?: return null
        // 缓存匹配到的平台元数据，供后续歌词/重试使用
        runCatching {
            matched.pluginMetaKey()?.let { PluginSongStore.put(context, it, matched.musicInfoJson()) }
        }
        val url = when (matched.source) {
            "wy" -> resolveNeteaseBuiltIn(matched.platformId.toLongOrNull() ?: 0L)
            "kg" -> resolveKugouBuiltIn(matched.hash, matched.albumAudioId.toLongOrNull() ?: 0L)
            else -> null
        }
        if (!url.isNullOrBlank()) {
            android.util.Log.d(
                "LxMusic",
                "SongDataSource: 服务器匹配成功 $platform:$rawId -> ${matched.source}:${matched.platformId}"
            )
        }
        return url?.takeIf { it.isNotBlank() }
    }

    /** QQ/酷我/咪咕：默认先匹配服务器支持的网易云/酷狗音源，匹配不到才用落雪音源插件兜底 */
    private fun openThirdPartyPlatform(dataSpec: DataSpec, uri: Uri, platform: String): Long {
        val rawId = (uri.schemeSpecificPart ?: "").removePrefix("//").substringBefore('?')
        val albumMid = runCatching { uri.getQueryParameter("albummid") }.getOrNull().orEmpty()
        val context = PluginContext.get()
            ?: throw java.io.IOException("未初始化插件运行时")

        // 默认走服务器支持的平台（网易云/酷狗），不依赖第三方音源插件
        val serverUrl = resolveViaServerMatch(context, platform, rawId)
        if (!serverUrl.isNullOrBlank()) {
            return openWithUrl(dataSpec, serverUrl)
        }

        val current = PluginPlayback.currentSong
        // 导入/搜索时缓存的完整 musicInfo 优先（含 albumId / albumName / copyrightId / qualitys 等）
        val metaKey = when (platform) {
            "kw" -> "kwmeta|$rawId"
            "mg" -> "mgmeta|$rawId"
            "tx" -> "txmeta|$rawId"
            else -> null
        }
        val storedInfo = metaKey?.let {
            PluginSongStore.get(context, it)?.toString()
        }
        val infoJson = storedInfo ?: JSONObject().apply {
            put("id", rawId)
            put("songmid", rawId)
            if (platform == "kw") put("hash", rawId)
            if (platform == "tx" && albumMid.isNotBlank()) put("albumMid", albumMid)
            if (current != null) {
                put("name", current.title)
                put("singer", current.artist)
                put("interval", (current.duration / 1000).toInt())
            }
        }.toString()
        val url = runBlocking {
            PluginSourceProvider.resolveMusicUrl(
                context, platform, infoJson, KuGouApi.audioQuality ?: "flac", pluginBudgetMs()
            )
        }
        if (url.isNullOrBlank()) {
            val label = when (platform) {
                "tx" -> "QQ音乐"
                "mg" -> "咪咕音乐"
                else -> "酷我音乐"
            }
            notifyPluginFailure(context, label)
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                android.widget.Toast.makeText(
                    context, "$label 服务器音源未匹配到，且没有可用音源插件", android.widget.Toast.LENGTH_LONG
                ).show()
            }
            throw java.io.IOException("$label 服务器未匹配到且需要音源插件: $rawId")
        }
        android.util.Log.d("LxMusic", "SongDataSource: 插件直链($platform) id=$rawId")
        KuGouApi.lastBitRate = 320000
        KuGouApi.lastExtName = url.substringBefore('?').substringAfterLast('.', "")
        lastTimeLength = 0
        return openWithUrl(dataSpec, url)
    }

    override fun open(dataSpec: DataSpec): Long {
        val uri = dataSpec.uri
        if (uri.scheme == "tx") {
            // QQ 音乐登录后优先走 App 内直连取流（vkey/evkey），失败再回退插件音源
            val current = com.example.lxmusic.data.plugin.PluginPlayback.currentSong
            val song = com.example.lxmusic.model.SongInfo(
                title = current?.title.orEmpty(),
                artist = current?.artist.orEmpty(),
                filePath = uri.toString()
            )
            val direct = runCatching {
                runBlocking {
                    com.example.lxmusic.data.qq.QqDirectClient.resolveStreamUrl(song, KuGouApi.audioQuality)
                }
            }.getOrNull()
            if (!direct.isNullOrBlank()) {
                android.util.Log.d("LxMusic", "SongDataSource: QQ直连直链 $uri")
                KuGouApi.lastBitRate = if (KuGouApi.audioQuality == "flac") 1411200 else 320000
                KuGouApi.lastExtName = if (KuGouApi.audioQuality == "flac") "flac" else "mp3"
                lastTimeLength = 0
                return openWithUrl(dataSpec, direct)
            }
            return openThirdPartyPlatform(dataSpec, uri, "tx")
        }
        if (uri.scheme == "kw") {
            return openThirdPartyPlatform(dataSpec, uri, "kw")
        }
        if (uri.scheme == "mg") {
            return openThirdPartyPlatform(dataSpec, uri, "mg")
        }
        if (uri.scheme == "netease") {
            // netease://<songId> -> 网易云歌曲
            val songId = (uri.schemeSpecificPart ?: "").removePrefix("//").toLongOrNull() ?: 0L
            if (songId <= 0) {
                throw java.io.IOException("无效的网易云歌曲地址: $uri")
            }
            val pluginContext = PluginContext.get()
            val resolveFirst = pluginContext != null && PluginSourceProvider.isResolveFirst(pluginContext)
            // 默认服务器/内置链路优先，插件只做兜底；开启「优先用插件」时顺序反过来
            if (resolveFirst && pluginContext != null) {
                val pluginUrl = resolveNeteaseViaPlugin(pluginContext, songId)
                if (!pluginUrl.isNullOrBlank()) return openWithUrl(dataSpec, pluginUrl)
                notifyPluginFailure(pluginContext, "网易云")
            }
            val playUrl = resolveNeteaseBuiltIn(songId)
            if (!playUrl.isNullOrBlank()) return openWithUrl(dataSpec, playUrl)
            if (!resolveFirst && pluginContext != null) {
                val pluginUrl = resolveNeteaseViaPlugin(pluginContext, songId)
                if (!pluginUrl.isNullOrBlank()) return openWithUrl(dataSpec, pluginUrl)
                notifyPluginFailure(pluginContext, "网易云")
            }
            android.util.Log.e("LxMusic", "SongDataSource: 无法获取网易云播放地址 id=$songId")
            throw java.io.IOException("无法获取网易云歌曲播放地址: $songId")
        }
        if (uri.scheme == "lxsrc") {
            // lxsrc://<pluginId>/<songKey> -> 用户导入的 JS 音源插件取流
            val path = "lxsrc://" + (uri.schemeSpecificPart ?: "").removePrefix("//")
            val playUrl = runBlocking {
                val context = com.example.lxmusic.data.plugin.PluginContext.get()
                    ?: return@runBlocking null
                com.example.lxmusic.data.plugin.PluginSourceProvider.getMusicUrlLegacy(
                    context, path, KuGouApi.audioQuality ?: "flac"
                )
            }
            if (playUrl.isNullOrBlank()) {
                android.util.Log.e("LxMusic", "SongDataSource: 插件未返回播放地址 $path")
                throw java.io.IOException("插件未返回播放地址")
            }
            KuGouApi.lastBitRate = 320000
            KuGouApi.lastExtName = playUrl.substringBefore('?').substringAfterLast('.', "")
            lastTimeLength = 0
            android.util.Log.d("LxMusic", "SongDataSource: 插件直链 path=$path")
            val innerSource = androidx.media3.datasource.DefaultHttpDataSource.Factory()
                .setConnectTimeoutMs(15000)
                .setReadTimeoutMs(15000)
                .setAllowCrossProtocolRedirects(true)
                .createDataSource()
            val innerSpec = DataSpec.Builder()
                .setUri(playUrl)
                .setPosition(dataSpec.position)
                .setLength(dataSpec.length)
                .setKey(dataSpec.key)
                .build()
            inner = innerSource
            return innerSource.open(innerSpec)
        }
        if (uri.scheme == "song") {
            // song://hash|album_audio_id -> 去掉可能的 "//" 前缀
            val path = (uri.schemeSpecificPart ?: "").removePrefix("//")
            val parts = path.split("|")
            val hash = parts.getOrElse(0) { "" }
            val albumAudioId = parts.getOrElse(1) { "0" }.toLongOrNull() ?: 0L

            val pluginContext = PluginContext.get()
            val resolveFirst = pluginContext != null && PluginSourceProvider.isResolveFirst(pluginContext)
            // 默认服务器/内置链路优先，插件只做兜底；开启「优先用插件」时顺序反过来
            if (resolveFirst && pluginContext != null) {
                val pluginUrl = resolveKugouViaPlugin(pluginContext, hash, albumAudioId)
                if (!pluginUrl.isNullOrBlank()) return openWithUrl(dataSpec, pluginUrl)
                notifyPluginFailure(pluginContext, "酷狗")
            }
            val playUrl = resolveKugouBuiltIn(hash, albumAudioId)
            if (!playUrl.isNullOrBlank()) return openWithUrl(dataSpec, playUrl)
            if (!resolveFirst && pluginContext != null) {
                val pluginUrl = resolveKugouViaPlugin(pluginContext, hash, albumAudioId)
                if (!pluginUrl.isNullOrBlank()) return openWithUrl(dataSpec, pluginUrl)
                notifyPluginFailure(pluginContext, "酷狗")
            }
            android.util.Log.e("LxMusic", "SongDataSource: 无法获取播放URL hash=$hash, ownerToken=${KuGouApi.ownerToken.take(10)}, token=${KuGouApi.token.take(10)}")
            throw java.io.IOException("无法获取歌曲播放地址: $hash")
        }

        // 本地文件用 FileDataSource
        if (uri.scheme == "file" || uri.scheme == "content") {
            val fileSource = androidx.media3.datasource.FileDataSource()
            inner = object : DataSource {
                override fun addTransferListener(l: androidx.media3.datasource.TransferListener) {}
                override fun open(spec: DataSpec): Long = fileSource.open(spec)
                override fun read(buffer: ByteArray, offset: Int, length: Int): Int = fileSource.read(buffer, offset, length)
                override fun getUri(): Uri? = fileSource.uri
                override fun close() = fileSource.close()
            }
            return fileSource.open(dataSpec)
        }

        // 其他 URL（http/https）用 DefaultHttpDataSource
        val defaultSource = DefaultHttpDataSource.Factory()
            .setConnectTimeoutMs(15000)
            .setReadTimeoutMs(15000)
            .setAllowCrossProtocolRedirects(true)
            .createDataSource()
        inner = defaultSource
        return defaultSource.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        return inner?.read(buffer, offset, length) ?: -1
    }

    override fun getUri(): Uri? = inner?.uri

    override fun close() {
        inner?.close()
        inner = null
    }

    class Factory : DataSource.Factory {
        override fun createDataSource(): DataSource = SongDataSource()
    }
}
