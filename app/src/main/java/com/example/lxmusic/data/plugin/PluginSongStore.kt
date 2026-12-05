package com.example.lxmusic.data.plugin

import android.content.Context
import android.util.Log
import org.json.JSONObject
import java.io.File
import java.util.Collections
import java.util.LinkedHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 插件歌曲原始对象存储：插件 getMusicUrl/getLyric 需要搜索时返回的完整对象，
 * 以 filePath（lxsrc://<id>/<key>）为键持久化，保证重启/收藏后仍可取流。
 */
object PluginSongStore {

    private const val TAG = "PluginSongStore"
    private const val FILE = "plugin_songs.json"
    private const val MAX_ENTRIES = 3000
    /** 落盘合并窗口：一次搜索入库 N 条只触发一次全量落盘（原实现每条都全量重写） */
    private const val PERSIST_COALESCE_MS = 200L

    // LinkedHashMap 保插入序：超限驱逐 takeLast 时淘汰的是最早的条目
    // （原 ConcurrentHashMap 无序，驱逐实际是随机的）
    private val cache = Collections.synchronizedMap(LinkedHashMap<String, String>())
    private val loaded = AtomicBoolean(false)

    // 单线程串行落盘：杜绝并发 writeText 损坏 JSON 文件（原实现无锁）
    private val persistExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "lx-plugin-song-persist").apply { isDaemon = true }
    }
    @Volatile
    private var persistPending = false

    private fun file(context: Context): File = File(context.filesDir, FILE)

    private fun ensureLoaded(context: Context) {
        if (!loaded.compareAndSet(false, true)) return
        runCatching {
            val f = file(context)
            if (!f.exists()) return@runCatching
            val obj = JSONObject(f.readText())
            obj.keys().forEach { key -> cache[key] = obj.optString(key) }
        }.onFailure { Log.w(TAG, "加载失败: ${it.message}") }
    }

    fun put(context: Context, path: String, rawJson: String) {
        ensureLoaded(context)
        cache[path] = rawJson
        schedulePersist(context)
    }

    fun get(context: Context, path: String): JSONObject? {
        ensureLoaded(context)
        val raw = cache[path] ?: return null
        return runCatching { JSONObject(raw) }.getOrNull()
    }

    private fun schedulePersist(context: Context) {
        if (persistPending) return
        persistPending = true
        val appContext = context.applicationContext
        persistExecutor.execute {
            try {
                Thread.sleep(PERSIST_COALESCE_MS)
                // 窗口结束才取快照：窗口内连续 put（搜索结果逐条入库）合并成一次写
                val snapshot: Map<String, String> = synchronized(cache) {
                    persistPending = false
                    if (cache.size <= MAX_ENTRIES) {
                        LinkedHashMap(cache)
                    } else {
                        val entries = cache.entries.toList()
                        LinkedHashMap<String, String>().apply {
                            entries.takeLast(MAX_ENTRIES).forEach { put(it.key, it.value) }
                        }
                    }
                }
                val obj = JSONObject()
                snapshot.forEach { (k, v) -> obj.put(k, v) }
                file(appContext).writeText(obj.toString())
            } catch (t: Throwable) {
                persistPending = false
                Log.w(TAG, "保存失败: ${t.message}")
            }
        }
    }
}
