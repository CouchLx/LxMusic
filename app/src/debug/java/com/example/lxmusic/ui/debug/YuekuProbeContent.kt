@file:Suppress("unused", "unused_import")

package com.example.lxmusic.ui.debug

/*
 * 接口探针（调试工具）
 *
 * 2026-12-06 UI 整治：这段代码原来以 private fun ProbeTabContent() 的形式埋在
 * ui/pages/DiscoverPage.kt 里（约 410 行），从未被 tab 挂载，却会跟着 release 一起编译。
 * 现在挪到 debug source set：只在 debug 构建里存在，release APK 不再包含。
 *
 * 临时抓酷狗乐库系接口真实返回用。要临时使用，在 debug 代码里调用 ProbeTabContent() 即可。
 */

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lxmusic.KuGouApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ==================== 探针 JSON 工具 ====================
// 结构摘要：对象只列 key+类型，数组只给长度+首元素结构，深度/数量封顶，专治 373KB 巨包。
// 先看结构定骨架，再看原文抠字段，完整包一键存 Download。

internal const val PROBE_SUMMARY_MAX_DEPTH = 4
internal const val PROBE_SUMMARY_MAX_KEYS = 40

internal fun summarizeJson(json: String): String {
    return try {
        // 用 fromJson 而不用 JsonParser.parseString：兼容手头这个老版本 Gson
        val el = com.google.gson.Gson().fromJson(json, com.google.gson.JsonElement::class.java)
        buildString { appendJsonSummary(el, "", 0, this) }.ifBlank { "(空)" }
    } catch (e: Exception) {
        "结构解析失败: ${e.message}"
    }
}

internal fun appendJsonSummary(
    el: com.google.gson.JsonElement,
    indent: String,
    depth: Int,
    sb: StringBuilder
) {
    if (depth > PROBE_SUMMARY_MAX_DEPTH) {
        sb.append("…")
        return
    }
    when {
        el.isJsonObject -> {
            val obj = el.asJsonObject
            sb.append("object{${obj.size()}}")
            if (depth == PROBE_SUMMARY_MAX_DEPTH) return
            var count = 0
            for ((k, v) in obj.entrySet()) {
                if (count >= PROBE_SUMMARY_MAX_KEYS) {
                    sb.append("\n$indent  …(+${obj.size() - count}个key)")
                    break
                }
                sb.append("\n$indent- $k: ")
                appendJsonSummary(v, "$indent  ", depth + 1, sb)
                count++
            }
        }
        el.isJsonArray -> {
            val arr = el.asJsonArray
            sb.append("array[${arr.size()}]")
            if (arr.size() > 0 && depth < PROBE_SUMMARY_MAX_DEPTH) {
                sb.append(" 首元素: ")
                appendJsonSummary(arr[0], "$indent  ", depth + 1, sb)
            }
        }
        el.isJsonPrimitive -> {
            val p = el.asJsonPrimitive
            sb.append(
                when {
                    p.isString -> "string(\"${p.asString.take(30)}\")"
                    p.isNumber -> "number(${p.asString.take(20)})"
                    p.isBoolean -> "bool(${p.asBoolean})"
                    else -> "primitive"
                }
            )
        }
        else -> sb.append("null")
    }
}

/** 探针原文存到 Download（完整无截断，文件名带接口名+时间戳）。API 29 以下返回 null。 */
internal fun saveProbeJsonToDownload(context: Context, endpoint: String, content: String): String? {
    return try {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val safeName = endpoint.replace('/', '_')
        val name = "lxprobe_${safeName}_${System.currentTimeMillis()}.json"
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, "application/json")
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
        }
        val uri = context.contentResolver.insert(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI, values
        ) ?: return null
        context.contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray()) }
        "Download/$name"
    } catch (e: Exception) {
        Log.w(YUEKU_PROBE_TAG, "[探针] 保存文件失败: ${e.message}")
        null
    }
}

// ==================== 接口探针子页面（临时调试用） ====================
// 目标：把乐库系（/yueku、/yueku/banner、/yueku/fm）与编辑精选系
// （/top/ip、/ip、/ip/playlist、/ip/zone、/ip/zone/home）的真实返回抓出来看。
// 用法：进发现页 → 点“探针” → 切换接口（需 id 的接口先填 id，/ip 还可选 type）→
// 完整 JSON 打到 Logcat（tag=LxMusic_Probe），屏幕显示摘要 + 前 15000 字符预览（长按可复制）。
// 拿到结构后，第二步再做正式 UI。

internal const val YUEKU_PROBE_TAG = "LxMusic_Probe"
internal const val YUEKU_PROBE_PREVIEW_LIMIT = 15000

/** 需要填 id 才能调用的探针接口 */
internal val PROBE_ID_REQUIRED = setOf("ip", "ip/playlist", "ip/zone/home")

/** 各需 id 接口的默认示例 id（来自官方文档调用例子） */
internal fun probeDefaultId(endpoint: String): String = if (endpoint == "ip/zone/home") "329" else "87473"

internal fun logChunked(tag: String, content: String) {
    var start = 0
    var index = 0
    while (start < content.length) {
        val end = minOf(start + 3500, content.length)
        Log.d(tag, "[$index] ${content.substring(start, end)}")
        start = end
        index++
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ProbeTabContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val endpoints = remember {
        listOf("yueku", "yueku/banner", "yueku/fm", "top/ip", "ip", "ip/playlist", "ip/zone", "ip/zone/home")
    }
    var selectedEndpoint by remember { mutableStateOf("yueku") }
    var probeId by remember { mutableStateOf("87473") }
    val ipTypes = remember { listOf("audios", "albums", "videos", "author_list") }
    var selectedIpType by remember { mutableStateOf("audios") }

    var rawJson by remember { mutableStateOf<String?>(null) }
    var structureSummary by remember { mutableStateOf<String?>(null) }
    var showStructure by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var respLength by remember { mutableIntStateOf(0) }
    var costMs by remember { mutableStateOf(0L) }

    fun loadData() {
        val endpoint = selectedEndpoint
        val id = probeId.trim().toLongOrNull() ?: 0L
        val ipType = selectedIpType
        if (endpoint in PROBE_ID_REQUIRED && id <= 0) {
            errorMsg = "请先填写有效的 id（正整数）"
            return
        }
        isLoading = true
        errorMsg = null
        rawJson = null
        structureSummary = null
        respLength = 0
        costMs = 0
        scope.launch(Dispatchers.IO) {
            val t0 = System.currentTimeMillis()
            try {
                // timestamp 打散后端 2 分钟 URL 缓存，保证每次都打到真实上游
                val ts = System.currentTimeMillis()
                val body = when (endpoint) {
                    "yueku/banner" -> KuGouApi.service.getYuekuBannerRaw(ts)
                    "yueku/fm" -> KuGouApi.service.getYuekuFmRaw(ts)
                    "top/ip" -> KuGouApi.service.getTopIpRaw(ts)
                    "ip" -> KuGouApi.service.getIpRaw(id, ipType, 1, 30, ts)
                    "ip/playlist" -> KuGouApi.service.getIpPlaylistRaw(id, 1, 30, ts)
                    "ip/zone" -> KuGouApi.service.getIpZoneRaw(ts)
                    "ip/zone/home" -> KuGouApi.service.getIpZoneHomeRaw(id, ts)
                    else -> KuGouApi.service.getYuekuRaw(ts)
                }
                val str = runCatching { body.string() }.getOrDefault("")
                runCatching { body.close() }
                val cost = System.currentTimeMillis() - t0
                // 结构摘要后台算好，UI 直接显示
                val summary = summarizeJson(str)
                val extra = when {
                    endpoint == "ip" -> "&id=$id&type=$ipType"
                    endpoint in PROBE_ID_REQUIRED -> "&id=$id"
                    else -> ""
                }
                Log.d(YUEKU_PROBE_TAG, "=== [接口探针] endpoint=$endpoint$extra, 长度=${str.length}, 耗时=${cost}ms ===")
                if (str.isNotBlank()) logChunked(YUEKU_PROBE_TAG, str)
                withContext(Dispatchers.Main) {
                    rawJson = str
                    structureSummary = summary
                    respLength = str.length
                    costMs = cost
                    isLoading = false
                }
            } catch (e: Exception) {
                Log.w(YUEKU_PROBE_TAG, "[接口探针] endpoint=$endpoint 请求失败: ${e.message}")
                withContext(Dispatchers.Main) {
                    errorMsg = e.message ?: "未知错误"
                    costMs = System.currentTimeMillis() - t0
                    isLoading = false
                }
            }
        }
    }

    // 切换接口时：需 id 的接口填入默认示例 id，并自动抓取一次
    LaunchedEffect(selectedEndpoint) {
        if (selectedEndpoint in PROBE_ID_REQUIRED) probeId = probeDefaultId(selectedEndpoint)
        loadData()
    }
    // /ip 的 type 切换时自动重抓
    LaunchedEffect(selectedIpType) {
        if (selectedEndpoint == "ip") loadData()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (isLoading && rawJson == null && errorMsg == null) {
            CircularWavyProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.Center)
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 接口切换（横滑）+ 重抓按钮
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(endpoints) { ep ->
                            val isSelected = ep == selectedEndpoint
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { selectedEndpoint = ep }
                            ) {
                                Text(
                                    text = ep,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 13.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        fontFamily = FontFamily.Monospace
                                    ),
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = { loadData() },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = "重新抓取",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // 需 id 的接口：id 输入框（数字键盘，回车直接抓取）
                if (selectedEndpoint in PROBE_ID_REQUIRED) {
                    OutlinedTextField(
                        value = probeId,
                        onValueChange = { probeId = it.filter { c -> c.isDigit() } },
                        label = { Text("id（/$selectedEndpoint 必选，例：${probeDefaultId(selectedEndpoint)}）") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { loadData() }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // /ip 的 type 选择
                if (selectedEndpoint == "ip") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ipTypes) { t ->
                            val isSelected = t == selectedIpType
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { selectedIpType = t }
                            ) {
                                Text(
                                    text = t,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        fontFamily = FontFamily.Monospace
                                    ),
                                    color = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                // 视图切换（原文/结构）+ 保存完整 JSON 到 Download
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("原文" to false, "结构" to true).forEach { (label, isStruct) ->
                        val isSelected = showStructure == isStruct
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { showStructure = isStruct }
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                ),
                                color = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(
                        onClick = {
                            val json = rawJson
                            val path = if (!json.isNullOrBlank()) {
                                saveProbeJsonToDownload(context, selectedEndpoint, json)
                            } else null
                            Toast.makeText(
                                context,
                                if (path != null) "已保存到 $path" else "保存失败（需 Android 10+ 且先抓到数据）",
                                Toast.LENGTH_LONG
                            ).show()
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Default.Save,
                            contentDescription = "保存完整JSON到Download",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // 摘要行
                if (errorMsg != null) {
                    Text(
                        text = "请求失败（${costMs}ms）：$errorMsg",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    Button(onClick = { loadData() }) {
                        Text("重试")
                    }
                } else {
                    Text(
                        text = "endpoint=/$selectedEndpoint ｜ 长度=$respLength 字符 ｜ 耗时=${costMs}ms ｜ 完整内容见 Logcat($YUEKU_PROBE_TAG)",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // 原始 JSON 预览（长按可复制）
                val json = rawJson
                if (!json.isNullOrBlank()) {
                    val body = if (showStructure) {
                        structureSummary ?: "结构生成中…"
                    } else if (json.length > YUEKU_PROBE_PREVIEW_LIMIT) {
                        json.take(YUEKU_PROBE_PREVIEW_LIMIT) + "\n\n…（已截断，只显示前 $YUEKU_PROBE_PREVIEW_LIMIT 字符，完整包点右上保存按钮存到 Download）"
                    } else json
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SelectionContainer {
                            Text(
                                text = body,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    lineHeight = 15.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(160.dp))
                }
            }
        }
    }
}
