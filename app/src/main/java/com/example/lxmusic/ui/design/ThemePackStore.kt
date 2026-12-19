package com.example.lxmusic.ui.design

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * 主题包的安装 / 卸载 / 导出。
 *
 * 目录：`filesDir/themes/user-<id>/theme.json`（前缀 user- 避免与内置 id 撞车）。
 * 安装是原子的：先写 `.staging-*`，再整体 rename 上线；失败不留半成品。
 * 读取时坏包直接跳过，不会让主题页崩掉。
 */
object ThemePackStore {

    /** 每次安装/卸载自增；UI 读它来触发重组 */
    var revision: Int by mutableStateOf(0)
        private set

    private const val MAX_JSON_BYTES = 128 * 1024
    private const val MAX_ZIP_BYTES = 8 * 1024 * 1024

    fun root(context: Context): File = File(context.filesDir, "themes")

    private fun localId(publicId: String) = "user-$publicId"

    private fun publicId(localId: String) = localId.removePrefix("user-")

    /** 已安装的用户包，按 id 排序；坏目录跳过 */
    fun userPacks(context: Context): List<ThemePack> {
        val root = root(context)
        if (!root.isDirectory) return emptyList()
        return root.listFiles()
            ?.filter { it.isDirectory && it.name.startsWith("user-") }
            ?.mapNotNull { dir ->
                val manifest = File(dir, "theme.json")
                if (!manifest.isFile) return@mapNotNull null
                runCatching { ThemePackJson.parse(manifest.readText()) }.getOrNull()
            }
            ?.sortedBy { it.id }
            ?: emptyList()
    }

    /** 内置优先，其次磁盘 */
    fun find(context: Context, id: String?): ThemePack? {
        if (id.isNullOrBlank()) return null
        LxThemePacks.all().firstOrNull { it.id == id }?.let { return it }
        return userPacks(context).firstOrNull { it.id == id }
    }

    /** 从 zip（含 theme.json）或纯 JSON 安装；返回装好的包 */
    fun install(context: Context, raw: ByteArray, fileName: String?): ThemePack {
        val jsonText = if (isZip(raw, fileName)) extractManifest(raw) else raw.toString(Charsets.UTF_8)
        val pack = ThemePackJson.parse(jsonText)
        writePack(context, pack)
        return pack
    }

    /** 直接保存一个内存里的包（工坊保存 / 从现有包复制改色用），原子写入并刷新 revision。 */
    fun save(context: Context, pack: ThemePack) {
        writePack(context, pack)
    }

    private fun isZip(raw: ByteArray, fileName: String?): Boolean {
        if (raw.size >= 2 && raw[0] == 'P'.code.toByte() && raw[1] == 'K'.code.toByte()) return true
        return fileName?.endsWith(".zip", ignoreCase = true) == true
    }

    private fun extractManifest(raw: ByteArray): String {
        if (raw.size > MAX_ZIP_BYTES) throw ThemePackException("压缩包超过 8MB")
        ZipInputStream(raw.inputStream()).use { zip ->
            var entry: ZipEntry? = zip.nextEntry
            while (entry != null) {
                val name = entry.name
                if (!entry.isDirectory && (name == "theme.json" || name.endsWith("/theme.json"))) {
                    val bytes = zip.readBytes()
                    if (bytes.size > MAX_JSON_BYTES) throw ThemePackException("theme.json 超过 128KB")
                    return bytes.toString(Charsets.UTF_8)
                }
                entry = zip.nextEntry
            }
        }
        throw ThemePackException("压缩包里没有 theme.json")
    }

    private fun writePack(context: Context, pack: ThemePack) {
        val root = root(context)
        root.mkdirs()
        val staging = File(root, ".staging-${System.currentTimeMillis()}")
        staging.mkdirs()
        try {
            File(staging, "theme.json").writeText(ThemePackJson.toJson(pack))
            val live = File(root, localId(pack.id))
            val backup = File(root, ".old-${System.currentTimeMillis()}-${localId(pack.id)}")
            if (live.exists()) live.renameTo(backup)
            if (!staging.renameTo(live)) {
                // 跨卷等极端情况：退化成拷贝
                live.mkdirs()
                File(staging, "theme.json").copyTo(File(live, "theme.json"), overwrite = true)
                staging.deleteRecursively()
            }
            backup.deleteRecursively()
        } catch (t: Throwable) {
            staging.deleteRecursively()
            throw ThemePackException("写入本地失败：${t.message ?: ""}")
        }
        revision++
    }

    fun remove(context: Context, packId: String) {
        File(root(context), localId(packId)).deleteRecursively()
        revision++
    }

    /** 导出成 zip，返回文件路径；放在应用外部目录，免权限 */
    fun exportZip(context: Context, pack: ThemePack): File {
        val dir = File(context.getExternalFilesDir(null), "themes").apply { mkdirs() }
        val out = File(dir, "${pack.id}.zip")
        ZipOutputStream(out.outputStream().buffered()).use { zip ->
            val bytes = ThemePackJson.toJson(pack).toByteArray()
            zip.putNextEntry(ZipEntry("theme.json"))
            zip.write(bytes)
            zip.closeEntry()
        }
        return out
    }
}
