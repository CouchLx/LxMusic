package com.example.lxmusic

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * 完整更新信息数据结构
 */
data class UpdateInfo(
    val versionCode: Int = 0,
    val versionName: String,
    val title: String = "",
    val desc: String = "",
    val apkUrl: String = "",
    val apkUrls: List<String> = emptyList(),
    val releaseUrl: String = "https://github.com/CouchLx/LxMusic/releases",
    val assetSize: Long = 0L,
    val publishedAt: String = "",
    val sha256: String = ""
)

/**
 * 应用更新检查器
 *
 * 更新链路顺序（按优先级）：
 * 1. 自有更新清单（BuildConfig.LX_UPDATE_VERSION_URL，服务器上的 /update/version.json）
 * 2. GitHub Releases API（直连 + 镜像）与仓库 publish/version.json（并发竞速，先成功者胜）
 *
 * APK 下载源顺序：
 * 自有服务器地址（version.json 里 apkUrl 指向的那台）→ 实测可用的国内免费镜像 → GitHub 直链（最后兜底）
 *
 * 下载前会并发测速选最快源；下载中低速自动切换；完成后校验 size / sha256 / ZIP 头，绝不返回半截文件。
 */
object UpdateChecker {
    private const val TAG = "UpdateChecker"
    private const val PREF_NAME = "update_prefs"
    private const val KEY_IGNORED_VERSION = "ignored_version"
    private const val KEY_BEST_SOURCE = "best_source"

    const val GITHUB_OWNER = "CouchLx"
    const val GITHUB_REPO = "LxMusic"
    const val REPO_URL = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO"
    const val RELEASES_URL = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases"

    /**
     * 国内实测可用的 GitHub 免费镜像前缀（2026-12-19 实测，按速度与稳定性排序）。
     * 完整实测报告见 docs/deep-review/04-github-mirror-probe.md
     */
    private val MIRROR_PREFIXES = listOf(
        "https://g.blfrp.cn/",
        "https://ghproxy.monkeyray.net/",
        "https://cfgh.ikgy.top/",
        "https://ghgo.de5.net/",
        "https://down.mxw.xx.kg/",
        "https://jiashu.1win.eu.org/",
        "https://ghproxy.icu/",
        "https://gh-proxy.org/",
        "https://ghproxy.net/",
        "https://gh-proxy.com/"
    )

    private const val GITHUB_API_RELEASE =
        "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
    private const val RAW_VERSION_JSON =
        "https://raw.githubusercontent.com/$GITHUB_OWNER/$GITHUB_REPO/master/publish/version.json"

    /** 并发竞速的整体超时（毫秒） */
    private const val RACE_TIMEOUT_MS = 6000L
    /** 单源测速超时（毫秒） */
    private const val PROBE_TIMEOUT_MS = 3500L
    /** 下载低速阈值：连续窗口平均低于该速度就切换下一个源 */
    private const val MIN_SPEED_BYTES_PER_SEC = 16 * 1024L
    /** 低速判定窗口（毫秒） */
    private const val STALL_WINDOW_MS = 6000L

    private val checkClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .callTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    private val probeClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .callTimeout(PROBE_TIMEOUT_MS + 500, TimeUnit.MILLISECONDS)
            .build()
    }

    private val downloadClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    /** 一次源探测的结果：fetched=false 表示这个源请求失败；fetched=true + info=null 表示已是最新版本 */
    private data class CheckOutcome(val fetched: Boolean, val info: UpdateInfo?)

    /**
     * 语义化版本比对：若 remoteVersion > localVersion 返回 true
     */
    fun isNewerVersion(remoteVersion: String, localVersion: String): Boolean {
        val cleanRemote = remoteVersion.trim().removePrefix("v").removePrefix("V").trim()
        val cleanLocal = localVersion.trim().removePrefix("v").removePrefix("V").trim()
        if (cleanRemote.isBlank()) return false
        if (cleanRemote == cleanLocal) return false

        val remoteParts = cleanRemote.split('.').mapNotNull { it.takeWhile { ch -> ch.isDigit() }.toIntOrNull() }
        val localParts = cleanLocal.split('.').mapNotNull { it.takeWhile { ch -> ch.isDigit() }.toIntOrNull() }
        val maxLen = maxOf(remoteParts.size, localParts.size)

        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val l = localParts.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }

    /**
     * 检查版本是否被用户设置为「不再提示」
     */
    fun isVersionIgnored(context: Context, versionName: String): Boolean {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val ignored = prefs.getString(KEY_IGNORED_VERSION, null) ?: return false
        val cleanIgnored = ignored.trim().removePrefix("v").removePrefix("V")
        val cleanTarget = versionName.trim().removePrefix("v").removePrefix("V")
        return cleanIgnored.isNotBlank() && cleanIgnored == cleanTarget
    }

    /**
     * 设置某个版本为「不再提示」
     */
    fun setVersionIgnored(context: Context, versionName: String) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_IGNORED_VERSION, versionName).apply()
    }

    /**
     * 检查是否有新版本。
     * 优先自己的更新清单（LX_UPDATE_VERSION_URL，通常 <1s 返回），
     * 失败则并发竞速 GitHub Releases API + 仓库 version.json 各种入口。
     */
    suspend fun checkForUpdate(): UpdateInfo? = withContext(Dispatchers.IO) {
        // 1) 自有更新清单优先
        val ownUrl = BuildConfig.LX_UPDATE_VERSION_URL.trim()
        if (ownUrl.isNotBlank()) {
            val ownOutcome = fetchVersionJson(ownUrl)
            if (ownOutcome.fetched) {
                Log.i(TAG, "使用自有更新清单: $ownUrl (hasNew=${ownOutcome.info != null})")
                return@withContext ownOutcome.info
            }
            Log.w(TAG, "自有更新清单不可用，切换备用源: $ownUrl")
        }

        // 2) 并发竞速其余所有来源
        val sources = buildList<suspend () -> CheckOutcome> {
            add { fetchGithubRelease(GITHUB_API_RELEASE) }
            for (prefix in MIRROR_PREFIXES.take(3)) {
                add { fetchGithubRelease(prefix + GITHUB_API_RELEASE) }
            }
            add { fetchVersionJson(RAW_VERSION_JSON) }
            for (prefix in MIRROR_PREFIXES.take(4)) {
                add { fetchVersionJson(prefix + RAW_VERSION_JSON) }
            }
        }
        val raced = raceOutcomes(RACE_TIMEOUT_MS, sources)
        raced?.info
    }

    /** 并发竞速：第一个 fetched=true 的结果胜出；全部失败或超时返回 null */
    private suspend fun raceOutcomes(
        timeoutMs: Long,
        sources: List<suspend () -> CheckOutcome>
    ): CheckOutcome? = coroutineScope {
        if (sources.isEmpty()) return@coroutineScope null
        val channel = Channel<CheckOutcome>(Channel.UNLIMITED)
        val jobs = sources.map { source ->
            launch(Dispatchers.IO) {
                val outcome = try {
                    source()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    CheckOutcome(false, null)
                }
                channel.trySend(outcome)
            }
        }
        var chosen: CheckOutcome? = null
        withTimeoutOrNull(timeoutMs) {
            var remaining = sources.size
            while (remaining > 0) {
                val outcome = channel.receive()
                remaining--
                if (outcome.fetched) {
                    chosen = outcome
                    break
                }
            }
        }
        jobs.forEach { it.cancel() }
        channel.close()
        chosen
    }

    /** 解析 GitHub Releases API 的结果 */
    private fun fetchGithubRelease(url: String): CheckOutcome {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github.v3+json")
                .header("User-Agent", "LxMusic-Android-App")
                .build()
            checkClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return CheckOutcome(false, null)
                val json = JSONObject(resp.body?.string().orEmpty())
                val tagName = json.optString("tag_name", "").trim()
                val releaseTitle = json.optString("name", "").ifBlank { tagName }
                val releaseBody = json.optString("body", "").trim()
                val htmlUrl = json.optString("html_url", RELEASES_URL)
                val publishedAt = json.optString("published_at", "")

                var apkDownloadUrl = ""
                var assetSize = 0L
                var sha256 = ""
                val assetsArray = json.optJSONArray("assets") ?: JSONArray()
                for (i in 0 until assetsArray.length()) {
                    val asset = assetsArray.getJSONObject(i)
                    val name = asset.optString("name", "")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkDownloadUrl = asset.optString("browser_download_url", "")
                        assetSize = asset.optLong("size", 0L)
                        sha256 = asset.optString("digest", "").removePrefix("sha256:").trim()
                        break
                    }
                }
                if (apkDownloadUrl.isBlank()) apkDownloadUrl = htmlUrl

                val hasNew = isNewerVersion(tagName, BuildConfig.VERSION_NAME)
                if (hasNew) {
                    CheckOutcome(
                        fetched = true,
                        info = UpdateInfo(
                            versionCode = 0,
                            versionName = tagName.removePrefix("v").removePrefix("V"),
                            title = releaseTitle,
                            desc = releaseBody,
                            apkUrl = apkDownloadUrl,
                            apkUrls = buildMirrorUrls(apkDownloadUrl),
                            releaseUrl = htmlUrl,
                            assetSize = assetSize,
                            publishedAt = publishedAt,
                            sha256 = sha256
                        )
                    )
                } else {
                    CheckOutcome(true, null)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "GitHub Releases API 探测失败: $url - ${e.message}")
            CheckOutcome(false, null)
        }
    }

    /** 解析某个 version.json 地址 */
    private fun fetchVersionJson(url: String): CheckOutcome {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "LxMusic-Android-App")
                .build()
            checkClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return CheckOutcome(false, null)
                val json = JSONObject(resp.body?.string().orEmpty())
                val vCode = json.optInt("versionCode", 0)
                val vName = json.optString("versionName", "")
                val desc = json.optString("desc", "")
                val apkUrl = json.optString("apkUrl", "")
                val size = json.optLong("size", json.optLong("assetSize", 0L))
                val sha256 = json.optString("sha256", "").removePrefix("sha256:").trim()

                val isNew = (vCode > BuildConfig.VERSION_CODE) || isNewerVersion(vName, BuildConfig.VERSION_NAME)
                if (!isNew) return CheckOutcome(true, null)

                CheckOutcome(
                    fetched = true,
                    info = UpdateInfo(
                        versionCode = vCode,
                        versionName = vName.removePrefix("v").removePrefix("V"),
                        title = "v$vName",
                        desc = desc,
                        apkUrl = apkUrl,
                        apkUrls = parseApkMirrors(json, apkUrl),
                        releaseUrl = RELEASES_URL,
                        assetSize = size,
                        sha256 = sha256
                    )
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "version.json 探测失败: $url - ${e.message}")
            CheckOutcome(false, null)
        }
    }

    private fun isGithubDirectUrl(url: String): Boolean {
        val host = try {
            Uri.parse(url).host?.lowercase() ?: ""
        } catch (_: Exception) {
            ""
        }
        return host == "github.com" ||
            host == "api.github.com" ||
            host == "objects.githubusercontent.com" ||
            host == "release-assets.githubusercontent.com" ||
            host == "raw.githubusercontent.com" ||
            host == "gist.githubusercontent.com" ||
            host == "codeload.github.com"
    }

    /**
     * 根据 GitHub 直链生成候选列表。
     * 顺序：国内实测可用的镜像前缀 → GitHub 直链（最后兜底）。
     * 若传入的本来就是自有服务器/非 GitHub 地址，原样返回（不动它的优先级）。
     */
    fun buildMirrorUrls(directUrl: String): List<String> {
        if (directUrl.isBlank()) return emptyList()
        if (!isGithubDirectUrl(directUrl)) return listOf(directUrl)
        val result = LinkedHashSet<String>()
        for (mirror in MIRROR_PREFIXES) {
            result.add(mirror + directUrl)
        }
        result.add(directUrl)
        return result.toList()
    }

    /**
     * 解析 version.json 的下载源列表。
     * 规则：
     * - apkUrl 若是自有服务器（非 GitHub）地址，排最前（主源）
     * - 清单自带 apkMirrors 按原顺序
     * - 若 apkUrl 是 GitHub 直链，则自动补齐内置镜像并把它排最后
     */
    private fun parseApkMirrors(json: JSONObject, apkUrl: String): List<String> {
        val result = LinkedHashSet<String>()
        fun add(u: String) {
            val t = u.trim()
            if (t.isNotBlank()) result.add(t)
        }
        val apkIsGithub = apkUrl.isBlank() || isGithubDirectUrl(apkUrl)
        if (apkUrl.isNotBlank() && !apkIsGithub) add(apkUrl)

        val arr = json.optJSONArray("apkMirrors")
        if (arr != null) {
            for (i in 0 until arr.length()) add(arr.optString(i, ""))
        }

        if (apkUrl.isNotBlank()) {
            if (apkIsGithub) {
                for (u in buildMirrorUrls(apkUrl)) add(u)
            } else {
                // 自有主源已在前，补齐 GitHub 兜底（若有）
                for (u in buildMirrorUrls(apkUrl)) add(u)
            }
        }
        if (result.isEmpty() && apkUrl.isNotBlank()) add(apkUrl)
        return result.toList()
    }

    // ==================== 下载 ====================

    /**
     * 下载 APK：并发测速选最快源 → 下载（支持同源续传、低速自动切换）→ 校验大小/sha256/ZIP → 保存到公共 Download 目录。
     *
     * @param urls 候选下载地址（按优先级排列，但函数内部会测速重排）
     * @param onProgress 进度回调（主线程），downloaded/total 字节数
     * @param expectedSize 期望大小（0 = 未知，用响应头/清单大小）
     * @param expectedSha256 期望 SHA-256（空 = 不校验哈希）
     * @return 可安装的 APK Uri；全部来源失败或校验不过返回 null（绝不会返回半截文件）
     */
    suspend fun downloadApk(
        context: Context,
        urls: List<String>,
        onProgress: (downloaded: Long, total: Long) -> Unit,
        expectedSize: Long = 0L,
        expectedSha256: String = "",
        apkVersionName: String = ""
    ): Uri? = withContext(Dispatchers.IO) {
        val candidates = urls.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (candidates.isEmpty()) return@withContext null

        val cacheFile = File(context.cacheDir, "lxmusic_update.apk")
        val partFile = File(context.cacheDir, "lxmusic_update.apk.part")
        val metaFile = File(context.cacheDir, "lxmusic_update.apk.meta")
        if (cacheFile.exists()) cacheFile.delete()

        // 1) 并发测速，最快源排第一（上次成功的源若仍可用也优先）
        val ordered = rankSources(context, candidates)
        Log.i(TAG, "下载源顺序: " + ordered.joinToString(" → ") { it.take(70) })

        var lastError: String? = null
        val job = currentCoroutineContext()[Job]

        for (url in ordered) {
            currentCoroutineContext().ensureActive()
            try {
                val ok = downloadOne(
                    context = context,
                    cacheFile = cacheFile,
                    partFile = partFile,
                    metaFile = metaFile,
                    url = url,
                    expectedSize = expectedSize,
                    expectedSha256 = expectedSha256,
                    onProgress = onProgress,
                    job = job
                )
                if (!ok) continue
                rememberBestSource(context, url)
                Log.i(TAG, "下载完成并校验通过: $url (${cacheFile.length()} bytes)")
                val saved = saveToPublicDownload(context, cacheFile, apkVersionName)
                return@withContext saved ?: FileProvider.getUriForFile(
                    context, "${context.packageName}.fileprovider", cacheFile
                )
            } catch (e: CancellationException) {
                // 用户取消：清掉半截文件并真实中断请求
                cacheFile.delete(); partFile.delete(); metaFile.delete()
                throw e
            } catch (e: Exception) {
                lastError = e.message
                Log.w(TAG, "下载源失败: $url -> ${e.message}")
            }
        }

        // 全部失败：保留 part + meta（同源续传用），但绝不返回半截文件
        Log.e(TAG, "所有下载源失败: $lastError")
        null
    }

    /**
     * 并发探测每个候选源的速度（请求前 96KB），按速度降序排列。
     * 上次成功下载的源若当前仍可用则排第一。
     */
    private suspend fun rankSources(context: Context, urls: List<String>): List<String> = coroutineScope {
        val probes = urls.map { url ->
            async(Dispatchers.IO) { url to probeUrl(url) }
        }
        val scored = probes.awaitAll()
        val sorted = scored.sortedWith(
            compareByDescending<Pair<String, Long>> { it.second }
                .thenBy { urls.indexOf(it.first) }
        )
        val ranked = sorted.map { it.first }.toMutableList()
        val lastGood = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_BEST_SOURCE, null)
        if (!lastGood.isNullOrBlank()) {
            val score = scored.firstOrNull { it.first == lastGood }?.second ?: -1L
            if (score > 0 && ranked.remove(lastGood)) {
                ranked.add(0, lastGood)
            }
        }
        ranked
    }

    /** 探测单个源的速度，返回 bytes/s；失败返回 -1 */
    private suspend fun probeUrl(url: String): Long = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "LxMusic-Android-App")
                .header("Range", "bytes=0-98303")
                .build()
            val startNs = System.nanoTime()
            probeClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext -1L
                val input = resp.body?.byteStream() ?: return@withContext -1L
                var got = 0L
                input.use { ins ->
                    val buf = ByteArray(16 * 1024)
                    while (got < 96 * 1024L) {
                        val n = ins.read(buf)
                        if (n == -1) break
                        got += n
                    }
                }
                if (got <= 0L) return@withContext -1L
                val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                got * 1000L / elapsedMs
            }
        } catch (e: Exception) {
            -1L
        }
    }

    private fun rememberBestSource(context: Context, url: String) {
        try {
            context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .edit().putString(KEY_BEST_SOURCE, url).apply()
        } catch (_: Exception) {
        }
    }

    /**
     * 从单个源下载并校验。成功返回 true（cacheFile 就绪）；失败返回 false（半截文件保留供同源续传）。
     */
    private suspend fun downloadOne(
        context: Context,
        cacheFile: File,
        partFile: File,
        metaFile: File,
        url: String,
        expectedSize: Long,
        expectedSha256: String,
        onProgress: (downloaded: Long, total: Long) -> Unit,
        job: Job?
    ): Boolean {
        // 读取半截文件信息：只有 同 URL + 同期望大小/哈希 才允许续传，避免拼错文件
        var resumeFrom = 0L
        var knownTotal = if (expectedSize > 0) expectedSize else 0L
        if (partFile.exists() && metaFile.exists()) {
            val canResume = try {
                val meta = JSONObject(metaFile.readText())
                val sameUrl = meta.optString("url", "") == url
                val metaTotal = meta.optLong("total", 0L)
                val metaSha = meta.optString("sha256", "")
                val metaExpectedSize = meta.optLong("expectedSize", 0L)
                val len = partFile.length()
                val identityOk = (expectedSha256.isBlank() || metaSha == expectedSha256) &&
                    (expectedSize <= 0 || metaExpectedSize == expectedSize)
                val usable = sameUrl && identityOk && len > 0 &&
                    (metaTotal <= 0 || len <= metaTotal) &&
                    (knownTotal <= 0 || metaTotal <= 0 || metaTotal == knownTotal)
                if (usable) {
                    resumeFrom = len
                    if (knownTotal <= 0 && metaTotal > 0) knownTotal = metaTotal
                }
                usable
            } catch (_: Exception) {
                false
            }
            if (!canResume) {
                partFile.delete(); metaFile.delete(); resumeFrom = 0L
            }
        } else if (partFile.exists()) {
            partFile.delete()
        }

        val requestBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", "LxMusic-Android-App")
        if (resumeFrom > 0) requestBuilder.header("Range", "bytes=$resumeFrom-")

        val call = downloadClient.newCall(requestBuilder.build())
        val cancelHook = job?.invokeOnCompletion { call.cancel() }
        try {
            call.execute().use { resp ->
                val code = resp.code
                if (code == 416 && resumeFrom > 0) {
                    // 服务器认为 Range 越界/不一致，清掉残包从头来（下一次机会由调用方换源）
                    partFile.delete(); metaFile.delete()
                    return false
                }
                var total = knownTotal
                if (code == 206 && resumeFrom > 0) {
                    val contentRange = resp.header("Content-Range") ?: ""
                    val m = Regex("bytes (\\d+)-(\\d+)/(\\d+|\\*)").find(contentRange)
                    val start = m?.groupValues?.get(1)?.toLongOrNull() ?: -1L
                    val rangeTotal = m?.groupValues?.get(3)?.toLongOrNull() ?: -1L
                    if (start != resumeFrom) {
                        Log.w(TAG, "续传起点不一致($start != $resumeFrom)，重下: $url")
                        partFile.delete(); metaFile.delete()
                        return false
                    }
                    if (rangeTotal > 0) {
                        if (expectedSize > 0 && rangeTotal != expectedSize) {
                            Log.w(TAG, "续传文件总大小不符($rangeTotal != $expectedSize)，重下: $url")
                            partFile.delete(); metaFile.delete()
                            return false
                        }
                        total = rangeTotal
                    }
                } else if (code == 200) {
                    // 服务器不支持 Range（或首次下载）：从头开始
                    if (resumeFrom > 0) {
                        Log.w(TAG, "服务器不支持断点续传，从头下载: $url")
                        partFile.delete(); metaFile.delete(); resumeFrom = 0L
                    }
                    val len = resp.body?.contentLength() ?: -1L
                    if (len > 0) total = len
                } else if (!resp.isSuccessful) {
                    Log.e(TAG, "HTTP $code: $url")
                    return false
                }

                if (expectedSize > 0 && total > 0 && total != expectedSize) {
                    Log.w(TAG, "响应大小($total)与清单大小($expectedSize)不一致: $url")
                    return false
                }
                if (total <= 0) total = expectedSize

                try {
                    metaFile.writeText(
                        JSONObject()
                            .put("url", url)
                            .put("total", total)
                            .put("sha256", expectedSha256)
                            .put("expectedSize", expectedSize)
                            .toString()
                    )
                } catch (_: Exception) {
                }

                val body = resp.body ?: return false
                var downloaded = resumeFrom
                var windowStart = System.currentTimeMillis()
                var windowBytes = 0L
                var lastEmit = 0L
                body.byteStream().use { input ->
                    FileOutputStream(partFile, resumeFrom > 0).use { output ->
                        val buffer = ByteArray(32 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            windowBytes += read
                            val now = System.currentTimeMillis()
                            if (now - windowStart >= STALL_WINDOW_MS) {
                                val speed = windowBytes * 1000L / (now - windowStart)
                                if (speed < MIN_SPEED_BYTES_PER_SEC) {
                                    throw IOException("速度过慢(${speed / 1024}KB/s)，切换下一个源")
                                }
                                windowStart = now
                                windowBytes = 0L
                            }
                            if (now - lastEmit >= 150L) {
                                lastEmit = now
                                emitProgress(onProgress, downloaded, total)
                            }
                        }
                    }
                }
                emitProgress(onProgress, downloaded, total)

                // 完整性校验（绝不放行半截文件 / 错误页 / 被篡改的包）
                if (total > 0 && downloaded != total) {
                    throw IOException("下载不完整: $downloaded/$total")
                }
                if (expectedSize > 0 && partFile.length() != expectedSize) {
                    throw IOException("文件大小不符: ${partFile.length()} != $expectedSize")
                }
                if (!isZipFile(partFile)) {
                    throw IOException("下载内容不是 APK(ZIP)")
                }
                if (expectedSha256.isNotBlank()) {
                    val actual = sha256(partFile)
                    if (!actual.equals(expectedSha256, ignoreCase = true)) {
                        // 哈希不符必须删包，不能续传
                        partFile.delete(); metaFile.delete()
                        throw IOException("sha256 校验失败: $actual")
                    }
                }
                if (!isPackageOk(context, partFile)) {
                    partFile.delete(); metaFile.delete()
                    throw IOException("APK 包信息校验失败")
                }

                if (cacheFile.exists()) cacheFile.delete()
                if (!partFile.renameTo(cacheFile)) {
                    partFile.copyTo(cacheFile, overwrite = true)
                    partFile.delete()
                }
                metaFile.delete()
                return true
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            Log.w(TAG, "下载中断/失败: $url -> ${e.message}（已下 ${partFile.length()} 字节）")
            currentCoroutineContext().ensureActive()
            return false
        } catch (e: Exception) {
            Log.w(TAG, "下载异常: $url -> ${e.message}")
            currentCoroutineContext().ensureActive()
            return false
        } finally {
            cancelHook?.dispose()
        }
    }

    private suspend fun emitProgress(
        onProgress: (Long, Long) -> Unit,
        downloaded: Long,
        total: Long
    ) {
        try {
            withContext(Dispatchers.Main.immediate) { onProgress(downloaded, total) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // 主线程不可用时退回直接回调，不影响下载
            onProgress(downloaded, total)
        }
    }

    private fun isZipFile(file: File): Boolean {
        if (!file.exists() || file.length() < 4L) return false
        return try {
            file.inputStream().use { ins ->
                val h = ByteArray(4)
                val n = ins.read(h)
                n == 4 &&
                    h[0] == 0x50.toByte() && h[1] == 0x4B.toByte() && (
                    (h[2] == 0x03.toByte() && h[3] == 0x04.toByte()) ||
                        (h[2] == 0x05.toByte() && h[3] == 0x06.toByte()) ||
                        (h[2] == 0x07.toByte() && h[3] == 0x08.toByte())
                    )
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { ins ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = ins.read(buf)
                if (n == -1) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /** 用 PackageManager 确认是能解析的 APK 且包名与本 App 一致（同包覆盖安装） */
    private fun isPackageOk(context: Context, apkFile: File): Boolean {
        return try {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= 33) {
                pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkFile.absolutePath, 0)
            }
            val pkg = info?.packageName
            if (pkg != null && pkg != context.packageName) {
                Log.w(TAG, "APK 包名不符: $pkg != ${context.packageName}")
                false
            } else true
        } catch (e: Exception) {
            Log.w(TAG, "APK 解析检查异常（忽略）: ${e.message}")
            true
        }
    }

    /**
     * 将 APK 保存到公共 Download 目录（用户可见、可找到），返回可安装的 Uri
     *
     * - Android 10+ (API 29+)：通过 MediaStore.Downloads 写入，无需权限
     * - Android 9- (API 28-)：直接写入公共目录（需 WRITE_EXTERNAL_STORAGE 权限，
     *   无权限时降级为缓存文件 + FileProvider）
     */
    private fun saveToPublicDownload(context: Context, source: File, apkVersionName: String = ""): Uri? {
        return try {
            val vName = apkVersionName.trim().removePrefix("v").removePrefix("V")
                .ifBlank { BuildConfig.VERSION_NAME }
            val fileName = "LxMusic_v${vName}.apk"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                // Android 10+：MediaStore（分区存储，公共目录必须走 MediaStore）
                val values = android.content.ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        source.inputStream().use { it.copyTo(out) }
                    }
                    source.delete()
                    Log.i(TAG, "APK 已保存到公共下载目录: Download/$fileName")
                    uri
                } else null
            } else {
                // Android 9-：直接写公共目录
                val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (!downloadsDir.exists()) downloadsDir.mkdirs()
                val dest = File(downloadsDir, fileName)
                if (dest.exists()) dest.delete()
                source.copyTo(dest, overwrite = true)
                source.delete()
                Log.i(TAG, "APK 已保存到公共下载目录: ${dest.absolutePath}")
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", dest)
            }
        } catch (e: Exception) {
            Log.e(TAG, "保存到公共下载目录失败，保留缓存文件: ${e.message}")
            null
        }
    }

    /**
     * 调用系统包安装器安装 APK
     */
    fun installApk(context: Context, apkUri: Uri) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
