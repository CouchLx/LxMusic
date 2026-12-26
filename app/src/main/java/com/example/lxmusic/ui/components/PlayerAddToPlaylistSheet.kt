package com.example.lxmusic.ui.components
import com.example.lxmusic.ui.design.LxTextButton
import com.example.lxmusic.ui.design.LxButton
import com.example.lxmusic.ui.design.lxClickable

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.lxmusic.CollectedSongEntity
import com.example.lxmusic.KuGouApi
import com.example.lxmusic.MusicDatabase
import com.example.lxmusic.NeteaseApi
import com.example.lxmusic.NeteaseAuth
import com.example.lxmusic.data.kugou.KuGouLibrary
import com.example.lxmusic.data.netease.NeteaseLibrary
import com.example.lxmusic.data.qq.QqAuth
import com.example.lxmusic.data.qq.QqDirectClient
import com.example.lxmusic.data.qq.QqLibrary
import com.example.lxmusic.model.SongInfo
import com.example.lxmusic.ui.design.LxAlertDialog
import com.example.lxmusic.ui.design.LxTheme
import com.example.lxmusic.ui.icons.LxIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class OfficialPlaylistRow(
    val id: String,
    val name: String,
    val count: Int,
    /** 网易云「我喜欢的音乐」specialType=5：添加时走 /like 而不是 /playlist/tracks */
    val specialType: Int = 0,
    val listVer: Long = 0,
    /** 酷狗「我喜欢」/ QQ「我喜欢」：添加时走各自 setLiked，保持红心/列表即时同步 */
    val isLiked: Boolean = false
)

/**
 * 播放器菜单「添加到歌单」半屏页：
 * 只显示当前歌曲所属平台的官方自建歌单（含默认/喜欢歌单），支持多选后一键添加。
 * 目前支持网易云、酷狗与 QQ 音乐；其他来源给出提示。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerAddToPlaylistSheet(
    song: SongInfo,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = LxTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    // 「官方收藏同时加入本地收藏」：添加到官方「我喜欢」成功后同步镜像到本地收藏
    val syncLocalFavorite = remember {
        context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE)
            .getBoolean("favorite_sync_local", false)
    }
    val collectionDao = remember { MusicDatabase.getDatabase(context).collectionDao() }

    val isNetease = NeteaseApi.isNeteasePath(song.filePath)
    val isKugou = !song.filePath.contains("://") && !song.filePath.startsWith("/")
    val isQq = song.filePath.startsWith("tx://")
    val neteaseAuth = remember { NeteaseAuth.load(context) }
    val neteaseLogged = neteaseAuth.loggedIn && NeteaseApi.isLoggedIn
    val kugouUid = remember { KuGouApi.userid.toLongOrNull() ?: 0L }
    val kugouLogged = kugouUid > 0L && KuGouApi.token.isNotBlank()
    val qqCred = remember { QqAuth.load(context)?.takeIf { it.valid } }
    val qqLogged = qqCred != null
    val qqMid = remember(song.filePath) { QqDirectClient.midOfPath(song.filePath) }

    val supported = (isNetease && neteaseLogged) || (isKugou && kugouLogged) || (isQq && qqLogged)
    val platformName = when {
        isNetease -> "网易云音乐"
        isKugou -> "酷狗音乐"
        isQq -> "QQ 音乐"
        else -> null
    }
    val platformHint = when {
        isNetease -> "当前歌曲来自网易云音乐，仅显示网易云自建歌单"
        isKugou -> "当前歌曲来自酷狗音乐，仅显示酷狗自建歌单"
        isQq -> "当前歌曲来自 QQ 音乐，仅显示 QQ 音乐自建歌单"
        else -> null
    }
    val unsupportedHint = when {
        isNetease && !neteaseLogged -> "请先登录网易云音乐账号"
        isKugou && !kugouLogged -> "请先登录酷狗音乐账号"
        isQq && !qqLogged -> "请先登录 QQ 音乐账号"
        else -> "仅支持网易云 / 酷狗 / QQ 音乐歌曲添加到官方歌单"
    }

    var playlists by remember { mutableStateOf<List<OfficialPlaylistRow>>(emptyList()) }
    var loading by remember { mutableStateOf(supported) }
    var error by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var adding by remember { mutableStateOf(false) }
    var showCreate by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var creating by remember { mutableStateOf(false) }

    // 以 song.filePath 为 key：播放自动切歌时重载歌单并清空旧选择，避免把新歌加到上一首平台的歌单
    LaunchedEffect(song.filePath) {
        playlists = emptyList()
        selected = emptySet()
        error = null
        showCreate = false
        newName = ""
        if (!supported) {
            loading = false
            return@LaunchedEffect
        }
        loading = true
        error = null
        if (isNetease) {
            runCatching { NeteaseLibrary.ensureLoaded(context, neteaseAuth.uid) }
            val result = NeteaseLibrary.officialPlaylists(neteaseAuth.uid)
            withContext(Dispatchers.Main) {
                loading = false
                result.onSuccess { list ->
                    val likedSize = NeteaseLibrary.likedIds.value.size
                    playlists = list
                        .filter { it.id > 0L && (it.creator?.userId == neteaseAuth.uid || it.specialType == 5) }
                        .map {
                            OfficialPlaylistRow(
                                id = it.id.toString(),
                                name = it.name ?: "未命名歌单",
                                count = if (it.specialType == 5 && likedSize > 0) likedSize
                                else (NeteaseLibrary.playlistRealCount(it.id) ?: it.trackCount),
                                specialType = it.specialType
                            )
                        }
                }.onFailure { e ->
                    error = "获取网易云歌单失败：${e.message ?: "网络错误"}"
                }
            }
        } else if (isKugou) {
            // 先校准官方喜欢镜像，避免「我喜欢」数量与已喜欢判断使用过期缓存
            runCatching { KuGouLibrary.ensureLoaded(context, kugouUid) }
            val result = KuGouLibrary.officialPlaylists(kugouUid)
            val likeId = runCatching { KuGouApi.resolveKugouLikePlaylist()?.listid }.getOrNull() ?: 0L
            withContext(Dispatchers.Main) {
                loading = false
                result.onSuccess { list ->
                    val likedSize = KuGouLibrary.likedHashes.value.size
                    playlists = list
                        .filter { it.listid > 0L }
                        .map {
                            val isLiked = it.listid == likeId ||
                                (likeId == 0L && it.listname?.contains("喜欢") == true)
                            OfficialPlaylistRow(
                                id = it.listid.toString(),
                                name = it.listname ?: "未命名歌单",
                                count = if (isLiked && likedSize > 0) likedSize
                                else (KuGouApi.playlistRealCount(it.listid) ?: it.songcount),
                                listVer = it.list_ver,
                                isLiked = isLiked
                            )
                        }
                }.onFailure { e ->
                    error = "获取酷狗歌单失败：${e.message ?: "网络错误"}"
                }
            }
        } else {
            // QQ 音乐：官方自建歌单 + 固定的「我喜欢」
            runCatching { QqLibrary.ensureLoaded(context) }
            val result = QqLibrary.officialPlaylists(context)
            val likedSize = QqLibrary.likedMids.value.size
            val likedTotal = runCatching {
                QqDirectClient.likedSongs(qqCred!!, 0, 1).total
            }.getOrDefault(likedSize)
            withContext(Dispatchers.Main) {
                loading = false
                result.onSuccess { list ->
                    val owned = list
                        .filter { it.id.isNotBlank() && it.id != "201" }
                        .map {
                            OfficialPlaylistRow(
                                id = it.id,
                                name = it.name.ifBlank { "未命名歌单" },
                                count = it.songCount
                            )
                        }
                    playlists = listOf(
                        OfficialPlaylistRow(
                            id = "201",
                            name = "我喜欢",
                            count = if (likedSize > 0) likedSize else likedTotal,
                            isLiked = true
                        )
                    ) + owned
                }.onFailure { e ->
                    error = "获取 QQ 音乐歌单失败：${e.message ?: "网络错误"}"
                }
            }
        }
    }

    fun confirmAdd() {
        if (selected.isEmpty() || adding) return
        adding = true
        scope.launch {
            var okCount = 0
            var failCount = 0
            var lastError: String? = null
            val songId = NeteaseApi.neteaseSongIdOf(song.filePath) ?: 0L
            selected.forEach { id ->
                val pl = playlists.firstOrNull { it.id == id } ?: return@forEach
                val isLikedRow = when {
                    isNetease -> pl.specialType == 5
                    isKugou -> pl.isLiked
                    else -> pl.isLiked || pl.id == "201"
                }
                val result: Result<Unit> = if (isNetease) {
                    val pid = pl.id.toLongOrNull() ?: 0L
                    if (isLikedRow) {
                        when {
                            songId <= 0L -> Result.failure(IllegalStateException("无法识别该网易云歌曲"))
                            songId in NeteaseLibrary.likedIds.value -> Result.success(Unit)
                            else -> NeteaseLibrary.setLiked(context, neteaseAuth.uid, songId, true)
                        }
                    } else {
                        if (songId <= 0L || pid <= 0L) Result.failure(IllegalStateException("无法识别该网易云歌曲或歌单"))
                        else NeteaseLibrary.addSongToPlaylist(pid, songId, song)
                    }
                } else if (isKugou) {
                    val pid = pl.id.toLongOrNull() ?: 0L
                    if (isLikedRow) {
                        // 加到「我喜欢」走统一的喜欢入口：立即更新红心/列表缓存，再同步官方
                        val hash = KuGouApi.normalizedHash(song.filePath)
                        if (hash in KuGouLibrary.likedHashes.value) Result.success(Unit)
                        else KuGouLibrary.setLiked(context, kugouUid, song, true)
                    } else {
                        KuGouLibrary.addSongToPlaylist(pid, song, pl.listVer)
                    }
                } else {
                    // QQ 音乐
                    if (isLikedRow) {
                        if (qqMid.isNotBlank() && qqMid in QqLibrary.likedMids.value) Result.success(Unit)
                        else QqLibrary.setLiked(context, song, true)
                    } else {
                        QqLibrary.addSongToPlaylist(context, pl.id, song)
                    }
                }
                if (result.isSuccess) {
                    // 官方「喜欢」成功后，按设置额外镜像一份到本地收藏（默认关闭）
                    if (isLikedRow && syncLocalFavorite) {
                        buildCollectedEntity(song)?.let { collectionDao.insertCollectedSong(it) }
                    }
                    okCount++
                } else {
                    failCount++
                    lastError = result.exceptionOrNull()?.message
                }
            }
            withContext(Dispatchers.Main) {
                adding = false
                when {
                    okCount > 0 && failCount == 0 -> {
                        Toast.makeText(context, "已添加到 $okCount 个歌单", Toast.LENGTH_SHORT).show()
                        onDismiss()
                    }
                    okCount > 0 -> {
                        Toast.makeText(
                            context,
                            "成功 $okCount 个，失败 $failCount 个${lastError?.let { "：$it" } ?: ""}",
                            Toast.LENGTH_SHORT
                        ).show()
                        onDismiss()
                    }
                    else -> Toast.makeText(
                        context,
                        "添加失败：${lastError ?: "请检查网络/登录"}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    ModalBottomSheet(
        // 添加进行中不允许关闭：本页协程随组合销毁而取消，中途关掉会导致多选只加了一半
        onDismissRequest = { if (!adding) onDismiss() },
        sheetState = sheetState,
        containerColor = colors.canvas,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        dragHandle = {}
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 14.dp, bottom = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "添加到歌单",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (platformName != null) {
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = colors.accentSoft
                    ) {
                        Text(
                            text = platformName,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                if (supported) {
                    LxTextButton(
                        onClick = {
                            newName = ""
                            showCreate = true
                        },
                        enabled = !adding
                    ) {
                        Text("+ 新建歌单", color = colors.accent)
                    }
                }
            }

            if (platformHint != null) {
                Text(
                    text = platformHint,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(top = 2.dp, bottom = 4.dp)
                )
            }

            Spacer(Modifier.height(4.dp))

            when {
                !supported -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = unsupportedHint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }

                loading -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = colors.accent)
                }

                error != null -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = error!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.error
                    )
                }

                playlists.isEmpty() -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "暂无自建歌单",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }

                else -> LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                ) {
                    items(playlists, key = { it.id }) { pl ->
                        val checked = pl.id in selected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .lxClickable(enabled = !adding) {
                                    selected = if (checked) selected - pl.id else selected + pl.id
                                }
                                .padding(horizontal = 8.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pl.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${pl.count} 首",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(if (checked) colors.accent else colors.surfaceMuted),
                                contentAlignment = Alignment.Center
                            ) {
                                if (checked) {
                                    Icon(
                                        LxIcons.Check,
                                        null,
                                        Modifier.size(16.dp),
                                        tint = colors.onAccent
                                    )
                                }
                            }
                        }
                        HorizontalDivider(
                            color = colors.hairline,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            LxButton(
                onClick = { confirmAdd() },
                enabled = supported && selected.isNotEmpty() && !adding,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = LxTheme.shapes.rounded(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.onAccent
                )
            ) {
                if (adding) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = colors.onAccent
                    )
                } else {
                    Text(
                        text = if (selected.isEmpty()) "添加到歌单" else "添加（${selected.size}）",
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }

    if (showCreate) {
        LxAlertDialog(
            onDismissRequest = { if (!creating) showCreate = false },
            containerColor = colors.surface,
            title = {
                Text(
                    when {
                        isNetease -> "新建网易云歌单"
                        isKugou -> "新建酷狗歌单"
                        else -> "新建 QQ 音乐歌单"
                    }
                )
            },
            text = {
                androidx.compose.material3.OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = { Text("歌单名称") },
                    singleLine = true
                )
            },
            confirmButton = {
                LxTextButton(
                    enabled = newName.isNotBlank() && !creating,
                    onClick = {
                        val name = newName.trim()
                        if (name.isBlank() || creating) return@LxTextButton
                        creating = true
                        scope.launch {
                            val result: Result<OfficialPlaylistRow> = when {
                                isNetease -> NeteaseLibrary.createPlaylist(neteaseAuth.uid, name).map {
                                    OfficialPlaylistRow(
                                        id = it.id.toString(),
                                        name = it.name ?: name,
                                        count = it.trackCount,
                                        specialType = it.specialType
                                    )
                                }
                                isKugou -> KuGouLibrary.createPlaylist(name).map {
                                    OfficialPlaylistRow(id = it.toString(), name = name, count = 0)
                                }
                                else -> QqLibrary.createPlaylist(context, name).map {
                                    OfficialPlaylistRow(
                                        id = it.id,
                                        name = it.name.ifBlank { name },
                                        count = 0
                                    )
                                }
                            }
                            withContext(Dispatchers.Main) {
                                creating = false
                                showCreate = false
                                result.onSuccess { row ->
                                    playlists = playlists + row
                                    selected = selected + row.id
                                    Toast.makeText(context, "已创建歌单「${row.name}」", Toast.LENGTH_SHORT).show()
                                }.onFailure { e ->
                                    Toast.makeText(
                                        context,
                                        "创建歌单失败：${e.message ?: "请检查网络/登录"}",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        }
                    }
                ) { Text(if (creating) "创建中…" else "创建") }
            },
            dismissButton = {
                LxTextButton(onClick = { if (!creating) showCreate = false }) { Text("取消") }
            }
        )
    }
}

/** 生成本地收藏实体（在线歌曲存 scheme 路径，酷狗歌曲存 hash|audioId），与 SongContextMenuActions 保持一致 */
private fun buildCollectedEntity(song: SongInfo): CollectedSongEntity? {
    if (song.filePath.contains("://")) {
        return CollectedSongEntity(
            filePath = song.filePath,
            title = song.title,
            artist = song.artist,
            albumArtUri = song.albumArtUri,
            duration = song.duration,
            hash = "",
            audioId = 0,
            albumId = song.albumId,
            mixsongid = song.mixsongid
        )
    }
    val parts = song.filePath.split("|")
    val hash = parts.getOrElse(0) { "" }
    val audioId = parts.getOrElse(1) { "0" }.toLongOrNull() ?: 0L
    if (hash.isBlank()) return null
    return CollectedSongEntity(
        filePath = "${hash}|${audioId}",
        title = song.title,
        artist = song.artist,
        albumArtUri = song.albumArtUri,
        duration = song.duration,
        hash = hash,
        audioId = audioId,
        albumId = song.albumId,
        mixsongid = song.mixsongid
    )
}
