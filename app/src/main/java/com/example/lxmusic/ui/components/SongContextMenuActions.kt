package com.example.lxmusic.ui.components
import com.example.lxmusic.ui.design.LxTextButton
import com.example.lxmusic.ui.design.LxPressSurface

import com.example.lxmusic.ui.design.LxAlertDialog

import com.example.lxmusic.ui.icons.LxIcons

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Queue
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.lxmusic.CollectedSongEntity
import com.example.lxmusic.KuGouApi
import com.example.lxmusic.MusicDatabase
import com.example.lxmusic.NeteaseApi
import com.example.lxmusic.NeteaseAuth
import com.example.lxmusic.NeteasePlaylist
import com.example.lxmusic.PlaylistSongCrossRef
import com.example.lxmusic.data.kugou.KuGouLibrary
import com.example.lxmusic.data.netease.NeteaseLibrary
import com.example.lxmusic.data.qq.QqAuth
import com.example.lxmusic.data.qq.QqDirectClient
import com.example.lxmusic.data.qq.QqLibrary
import com.example.lxmusic.UserPlaylistEntity
import com.example.lxmusic.UserPlaylistItem
import com.example.lxmusic.model.SongInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.lxmusic.ui.theme.LxRadius
import com.example.lxmusic.ui.theme.LxSpacing
import com.example.lxmusic.ui.design.LxTheme

@Composable
fun SongContextMenuActions(
    song: SongInfo,
    onDismiss: () -> Unit,
    onAddToQueueNext: (() -> Unit)? = null,
    showCollectionActions: Boolean = true,
    showOnlyPlaylistAdd: Boolean = false,  // true 时隐藏收藏，仅显示「添加到我的歌单」（本地音乐用）
    /** 传入时显示「从歌单移除」（官方歌单/本地歌单详情页用） */
    onRemoveFromPlaylist: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = LxTheme.colors
    val db = remember { MusicDatabase.getDatabase(context) }
    val collectionDao = remember { db.collectionDao() }
    var showPlaylistPicker by remember { mutableStateOf(false) }
    var userPlaylists by remember { mutableStateOf<List<UserPlaylistEntity>>(emptyList()) }
    // 本地新建歌单
    var showNewLocalDialog by remember { mutableStateOf(false) }
    var newLocalName by remember { mutableStateOf("") }
    // 收藏到酷狗开关（默认开启；点击立即显示，再同步官方）
    val settingsPrefs = remember { context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE) }
    var favoriteToKugou by remember { mutableStateOf(settingsPrefs.getBoolean("favorite_to_kugou", true)) }
    // 网易云歌曲默认收藏到官方「我喜欢」（默认开启；点击立即显示，再后台同步官方）
    val favoriteToNetease = remember { settingsPrefs.getBoolean("favorite_to_netease", true) }
    val neteaseAuth = remember { NeteaseAuth.load(context) }
    val neteaseOfficial = !showOnlyPlaylistAdd &&
        favoriteToNetease &&
        neteaseAuth.loggedIn &&
        NeteaseApi.isLoggedIn &&
        NeteaseApi.isNeteasePath(song.filePath)
    val neteaseSongId = remember(song.filePath) { NeteaseApi.neteaseSongIdOf(song.filePath) ?: 0L }
    val neteaseLiked by NeteaseLibrary.likedIds.collectAsState()
    val neteasePending by NeteaseLibrary.pendingLikes.collectAsState()
    // 酷狗官方模式：已登录且开启官方收藏时，红心/歌单都走酷狗账号
    val kugouUid = remember { KuGouApi.userid.toLongOrNull() ?: 0L }
    val kugouOfficial = !showOnlyPlaylistAdd &&
        favoriteToKugou &&
        kugouUid > 0L &&
        KuGouApi.token.isNotBlank() &&
        isKugouOnlinePath(song.filePath)
    val kugouHash = remember(song.filePath) { KuGouApi.normalizedHash(song.filePath) }
    val kugouLiked by KuGouLibrary.likedHashes.collectAsState()
    val kugouPending by KuGouLibrary.pendingHashes.collectAsState()
    // QQ 音乐官方模式：已登录且开启官方收藏时，红心/歌单都走 QQ 账号
    val favoriteToQq = remember { settingsPrefs.getBoolean("favorite_to_qq", true) }
    val qqCred = remember { QqAuth.load(context)?.takeIf { it.valid } }
    val qqUid = remember {
        qqCred?.uin?.ifBlank { qqCred?.musicId?.toString().orEmpty() }.orEmpty()
    }
    val qqOfficial = !showOnlyPlaylistAdd &&
        favoriteToQq &&
        qqCred != null &&
        song.filePath.startsWith("tx://")
    val qqMid = remember(song.filePath) { QqDirectClient.midOfPath(song.filePath) }
    val qqLiked by QqLibrary.likedMids.collectAsState()
    val qqPending by QqLibrary.pendingMids.collectAsState()
    // 收藏歌曲同步到本地收藏（读设置）
    var syncLocalFavorite by remember { mutableStateOf(settingsPrefs.getBoolean("favorite_sync_local", false)) }
    // 酷狗官方歌单选择状态
    var kugouPlaylists by remember { mutableStateOf<List<UserPlaylistItem>>(emptyList()) }
    var kugouPlaylistsLoading by remember { mutableStateOf(false) }
    var addingToKugou by remember { mutableStateOf(false) }
    var kugouPickerError by remember { mutableStateOf<String?>(null) }
    var showNewKugouDialog by remember { mutableStateOf(false) }
    var newKugouName by remember { mutableStateOf("") }
    var kugouLikeTick by remember { mutableStateOf(0) }
    // 网易云官方歌单选择状态（与本地歌单同屏分组显示）
    var neteasePlaylists by remember { mutableStateOf<List<NeteasePlaylist>>(emptyList()) }
    var neteasePlaylistsLoading by remember { mutableStateOf(false) }
    var neteasePickerError by remember { mutableStateOf<String?>(null) }
    var addingToNetease by remember { mutableStateOf(false) }
    var showNewNeteaseDialog by remember { mutableStateOf(false) }
    var newNeteaseName by remember { mutableStateOf("") }
    // QQ 音乐官方歌单选择状态
    var qqPlaylists by remember { mutableStateOf<List<QqDirectClient.QqPlaylistItem>>(emptyList()) }
    var qqPlaylistsLoading by remember { mutableStateOf(false) }
    var qqPickerError by remember { mutableStateOf<String?>(null) }
    var addingToQq by remember { mutableStateOf(false) }
    var showNewQqDialog by remember { mutableStateOf(false) }
    var newQqName by remember { mutableStateOf("") }

    fun getFilePath(): String? {
        // 在线歌曲（netease:// / tx:// / kw:// / lxsrc://）与本地绝对路径直接作为本地收藏/喜欢键
        if (song.filePath.contains("://") || song.filePath.startsWith("/")) return song.filePath
        val parts = song.filePath.split("|")
        val hash = parts.getOrElse(0) { "" }
        val audioId = parts.getOrElse(1) { "0" }.toLongOrNull() ?: 0L
        if (hash.isBlank()) return null
        return "${hash}|${audioId}"
    }

    fun saveSongEntity(): CollectedSongEntity? {
        // 在线歌曲 / 本地文件：filePath 直通，hash 为空（播放走 scheme URI 或文件路径）
        if (song.filePath.contains("://") || song.filePath.startsWith("/")) {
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

    // 生成歌单-歌曲关联数据：本地歌曲存绝对路径（离线可播+歌词），网络歌曲存 hash|audioId，
    // 网易云歌曲存 netease://<id>（播放走 netease:// URI）
    fun buildPlaylistCrossRef(playlistId: Long): PlaylistSongCrossRef? {
        if (song.filePath.startsWith("/")) {
            return PlaylistSongCrossRef(
                playlistId = playlistId,
                songFilePath = song.filePath,
                title = song.title,
                artist = song.artist,
                albumArtUri = song.albumArtUri,
                duration = song.duration,
                lyrics = song.lyrics
            )
        }
        if (song.filePath.contains("://")) {
            // 在线平台歌曲（netease:// / tx:// / kw:// / mg:// / lxsrc://）直接存 scheme 路径
            return PlaylistSongCrossRef(
                playlistId = playlistId,
                songFilePath = song.filePath,
                title = song.title,
                artist = song.artist,
                albumArtUri = song.albumArtUri,
                duration = song.duration,
                hash = "",
                audioId = 0,
                albumId = song.albumId,
                mixsongid = song.mixsongid,
                lyrics = song.lyrics
            )
        }
        val parts = song.filePath.split("|")
        val hash = parts.getOrElse(0) { "" }
        val audioId = parts.getOrElse(1) { "0" }.toLongOrNull() ?: 0L
        if (hash.isBlank()) return null
        return PlaylistSongCrossRef(
            playlistId = playlistId,
            songFilePath = "${hash}|${audioId}",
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

    // 当前歌曲是否已收藏（官方模式：网易云/酷狗各读自己的官方喜欢镜像；否则本地收藏）
    var isCollected by remember { mutableStateOf(false) }
    // 官方喜欢：进入菜单先读本地缓存秒亮，再后台校准
    LaunchedEffect(neteaseOfficial, neteaseAuth.uid) {
        if (neteaseOfficial) {
            NeteaseLibrary.prime(context, neteaseAuth.uid)
            NeteaseLibrary.ensureLoaded(context, neteaseAuth.uid)
        }
    }
    LaunchedEffect(kugouOfficial, kugouUid) {
        if (kugouOfficial) {
            KuGouLibrary.prime(context, kugouUid)
            KuGouLibrary.ensureLoaded(context, kugouUid)
        }
    }
    LaunchedEffect(qqOfficial, qqUid) {
        if (qqOfficial) {
            QqLibrary.prime(context, qqUid)
            QqLibrary.ensureLoaded(context)
        }
    }
    LaunchedEffect(
        song.filePath, favoriteToKugou, favoriteToQq, syncLocalFavorite, kugouLikeTick,
        neteaseOfficial, neteaseLiked, neteasePending,
        kugouOfficial, kugouLiked, kugouPending,
        qqOfficial, qqLiked, qqPending
    ) {
        val fp = getFilePath() ?: return@LaunchedEffect
        if (neteaseOfficial) {
            // 官方模式：状态以网易云「我喜欢」为准（内存镜像 + 本地缓存），忽略本地收藏
            isCollected = neteaseSongId > 0L && neteaseSongId in neteaseLiked
            return@LaunchedEffect
        }
        if (kugouOfficial) {
            // 官方模式：状态以酷狗「喜欢」歌单为准（乐观镜像 + 本地缓存）
            isCollected = kugouHash.isNotBlank() && kugouHash in kugouLiked
            return@LaunchedEffect
        }
        if (qqOfficial) {
            // 官方模式：状态以 QQ 音乐「我喜欢」为准
            isCollected = qqMid.isNotBlank() && qqMid in qqLiked
            return@LaunchedEffect
        }
        isCollected = collectionDao.isSongCollected(fp) ||
            (fp.startsWith("/") && collectionDao.isSongCollected("$fp|0"))
    }

    fun toast(text: String) {
        android.widget.Toast.makeText(context, text, android.widget.Toast.LENGTH_SHORT).show()
    }

    // 加载酷狗官方歌单（自己创建 + 默认；排除「喜欢」歌单，它走红心）
    fun loadKugouPlaylists() {
        if (KuGouApi.token.isBlank() || KuGouApi.userid.isBlank()) {
            kugouPickerError = "请先登录酷狗账号"
            return
        }
        kugouPlaylistsLoading = true
        kugouPickerError = null
        scope.launch(Dispatchers.IO) {
            val result = KuGouLibrary.officialPlaylists(kugouUid)
            val likeId = runCatching { KuGouApi.resolveKugouLikePlaylist()?.listid }.getOrNull() ?: 0L
            withContext(Dispatchers.Main) {
                kugouPlaylistsLoading = false
                result.onSuccess { list ->
                    kugouPlaylists = list.filter { it.listid != likeId && it.listid > 0L }
                }.onFailure { e ->
                    kugouPickerError = "获取酷狗歌单失败：${e.message ?: "网络错误"}"
                }
            }
        }
    }

    // 添加到酷狗官方歌单（官方确认后提示，失败不假成功）
    fun addToKugouPlaylist(pl: UserPlaylistItem) {
        if (addingToKugou) return
        addingToKugou = true
        scope.launch(Dispatchers.IO) {
            val result = KuGouLibrary.addSongToPlaylist(pl.listid, song, pl.list_ver)
            withContext(Dispatchers.Main) {
                addingToKugou = false
                result.onSuccess {
                    toast("已添加到「${pl.listname ?: "酷狗歌单"}」")
                    onDismiss()
                }.onFailure { e ->
                    toast("添加失败：${e.message ?: "请检查网络/登录"}")
                }
            }
        }
    }

    // 加载网易云官方歌单（排除「我喜欢的音乐」specialType=5，它走红心而不是添加歌单）
    fun loadNeteasePlaylists() {
        if (!neteaseAuth.loggedIn) {
            neteasePickerError = "请先登录网易云账号"
            return
        }
        neteasePlaylistsLoading = true
        neteasePickerError = null
        scope.launch(Dispatchers.IO) {
            val result = NeteaseLibrary.officialPlaylists(neteaseAuth.uid)
            withContext(Dispatchers.Main) {
                neteasePlaylistsLoading = false
                result.onSuccess { list ->
                    neteasePlaylists = list.filter { it.specialType != 5 && it.id > 0L }
                }.onFailure { e ->
                    neteasePickerError = "获取网易云歌单失败：${e.message ?: "网络错误"}"
                }
            }
        }
    }

    // 添加到网易云官方歌单（官方确认后提示，失败不假成功）
    fun addToNeteasePlaylist(pl: NeteasePlaylist) {
        if (addingToNetease) return
        val songId = neteaseSongId
        if (songId <= 0L) {
            toast("无法识别该网易云歌曲")
            return
        }
        addingToNetease = true
        scope.launch(Dispatchers.IO) {
            val result = NeteaseLibrary.addSongToPlaylist(pl.id, songId, song)
            withContext(Dispatchers.Main) {
                addingToNetease = false
                result.onSuccess {
                    toast("已添加到「${pl.name ?: "网易云歌单"}」")
                    onDismiss()
                }.onFailure { e ->
                    toast("添加失败：${e.message ?: "请检查网络/登录"}")
                }
            }
        }
    }

    // 加载 QQ 音乐官方自建歌单
    fun loadQqPlaylists() {
        if (qqCred == null) {
            qqPickerError = "请先登录 QQ 音乐账号"
            return
        }
        qqPlaylistsLoading = true
        qqPickerError = null
        scope.launch(Dispatchers.IO) {
            runCatching { QqLibrary.ensureLoaded(context) }
            val result = QqLibrary.officialPlaylists(context)
            withContext(Dispatchers.Main) {
                qqPlaylistsLoading = false
                result.onSuccess { list ->
                    // 201 是 QQ「我喜欢」的 dirId，红心走独立入口，避免与固定「我喜欢」行重复
                    qqPlaylists = list.filter { it.id.isNotBlank() && it.id != "201" }
                }.onFailure { e ->
                    qqPickerError = "获取 QQ 音乐歌单失败：${e.message ?: "网络错误"}"
                }
            }
        }
    }

    // 添加到 QQ 音乐「我喜欢」
    fun addToQqLiked() {
        if (addingToQq) return
        if (qqMid.isBlank()) {
            toast("无法识别该 QQ 音乐歌曲")
            return
        }
        addingToQq = true
        scope.launch(Dispatchers.IO) {
            val result = if (qqMid in QqLibrary.likedMids.value) {
                Result.success(Unit)
            } else {
                QqLibrary.setLiked(context, song, true)
            }
            // “同步到本地收藏”开启时额外镜像一份到本地收藏（与红心切换保持一致）
            if (result.isSuccess && syncLocalFavorite) {
                saveSongEntity()?.let { collectionDao.insertCollectedSong(it) }
            }
            withContext(Dispatchers.Main) {
                addingToQq = false
                result.onSuccess {
                    toast("已添加到「我喜欢」")
                    onDismiss()
                }.onFailure { e ->
                    toast("添加失败：${e.message ?: "请检查网络/登录"}")
                }
            }
        }
    }

    // 添加到 QQ 音乐自建歌单
    fun addToQqPlaylist(pl: QqDirectClient.QqPlaylistItem) {
        if (addingToQq) return
        addingToQq = true
        scope.launch(Dispatchers.IO) {
            val result = QqLibrary.addSongToPlaylist(context, pl.id, song)
            withContext(Dispatchers.Main) {
                addingToQq = false
                result.onSuccess {
                    toast("已添加到「${pl.name.ifBlank { "QQ 音乐歌单" }}」")
                    onDismiss()
                }.onFailure { e ->
                    toast("添加失败：${e.message ?: "请检查网络/登录"}")
                }
            }
        }
    }

    // 加载本地歌单（与官方歌单同屏时也刷新一次）
    fun loadLocalPlaylists() {
        scope.launch(Dispatchers.IO) {
            val list = collectionDao.getAllUserPlaylists()
            withContext(Dispatchers.Main) { userPlaylists = list }
        }
    }

    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = colors.hairline)

    // 下一首播放
    onAddToQueueNext?.let { action ->
        LxPressSurface(
            onClick = {
                action()
                onDismiss()
            },
            modifier = Modifier.fillMaxWidth(),
            color = Color.Transparent
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(LxIcons.Queue, null, Modifier.size(24.dp), tint = colors.accent)
                Spacer(Modifier.width(16.dp))
                Text("下一首播放", style = MaterialTheme.typography.bodyLarge)
            }
        }
    }

    // 收藏 / 添加歌单（本地音乐不需要时通过 showCollectionActions 关闭；showOnlyPlaylistAdd 时只保留歌单）
    if (showCollectionActions && !showOnlyPlaylistAdd) {
    // 从当前歌单移除（官方歌单/本地歌单详情页传入）
    onRemoveFromPlaylist?.let { removeAction ->
        LxPressSurface(
            onClick = {
                onDismiss()
                removeAction()
            },
            modifier = Modifier.fillMaxWidth(),
            color = Color.Transparent
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(LxIcons.Delete, null, Modifier.size(24.dp), tint = colors.error)
                Spacer(Modifier.width(16.dp))
                Text("从歌单移除", style = MaterialTheme.typography.bodyLarge, color = colors.error)
            }
        }
    }
    // 收藏 / 取消收藏（网易云官方模式走官方「我喜欢」；酷狗模式走酷狗「喜欢」；否则本地收藏）
    LxPressSurface(
        onClick = {
            // 点完立刻收起菜单：连续收藏多首时不用每次手动关。
            //
            // 注意：onDismiss 之后本组件马上离开组合，rememberCoroutineScope 会被取消，
            // Room 写入 / 官方同步都会半路夭折（表现为「点了收藏但没存上」）。
            // 所以真正的持久化丢给脱离组合的一次性作用域跑完（同 MusicScanner 的做法）。
            val target = !isCollected
            if (neteaseOfficial) {
                val songId = neteaseSongId
                if (songId <= 0L) {
                    toast("无法识别该网易云歌曲")
                    return@LxPressSurface
                }
                if (songId in neteasePending) {
                    toast("正在同步，请稍候")
                    return@LxPressSurface
                }
                isCollected = target
                onDismiss()
                runDetached {
                    val result = NeteaseLibrary.setLiked(context, neteaseAuth.uid, songId, target)
                    result.onSuccess {
                        // “同步到本地收藏”开启时额外镜像一份到本地收藏（默认关闭）
                        if (syncLocalFavorite) {
                            val entity = saveSongEntity()
                            if (entity != null) {
                                if (target) collectionDao.insertCollectedSong(entity)
                                else collectionDao.deleteCollectedSong(entity.filePath)
                            }
                        }
                        withContext(Dispatchers.Main) {
                            toast(if (target) "已添加到喜欢（网易云）" else "已取消喜欢（网易云）")
                        }
                    }.onFailure { e ->
                        withContext(Dispatchers.Main) {
                            toast("同步网易云失败，已恢复原状态：${e.message ?: "网络错误"}")
                        }
                    }
                }
            } else if (kugouOfficial) {
                if (kugouHash.isBlank()) {
                    toast("无法识别该酷狗歌曲")
                    return@LxPressSurface
                }
                if (kugouHash in kugouPending) {
                    toast("正在同步，请稍候")
                    return@LxPressSurface
                }
                isCollected = target
                onDismiss()
                runDetached {
                    val result = KuGouLibrary.setLiked(context, kugouUid, song, target)
                    result.onSuccess {
                        // “同步到本地收藏”开启时额外镜像一份到本地收藏（默认关闭）
                        if (syncLocalFavorite) {
                            val entity = saveSongEntity()
                            if (entity != null) {
                                if (target) collectionDao.insertCollectedSong(entity)
                                else collectionDao.deleteCollectedSong(entity.filePath)
                            }
                        }
                        withContext(Dispatchers.Main) {
                            toast(if (target) "已添加到喜欢（酷狗）" else "已取消喜欢（酷狗）")
                        }
                    }.onFailure { e ->
                        withContext(Dispatchers.Main) {
                            toast("同步酷狗失败，已恢复原状态：${e.message ?: "网络错误"}")
                        }
                    }
                }
            } else if (qqOfficial) {
                if (qqMid.isBlank()) {
                    toast("无法识别该 QQ 音乐歌曲")
                    return@LxPressSurface
                }
                if (qqMid in qqPending) {
                    toast("正在同步，请稍候")
                    return@LxPressSurface
                }
                isCollected = target
                onDismiss()
                runDetached {
                    val result = QqLibrary.setLiked(context, song, target)
                    result.onSuccess {
                        if (syncLocalFavorite) {
                            val entity = saveSongEntity()
                            if (entity != null) {
                                if (target) collectionDao.insertCollectedSong(entity)
                                else collectionDao.deleteCollectedSong(entity.filePath)
                            }
                        }
                        withContext(Dispatchers.Main) {
                            toast(if (target) "已添加到喜欢（QQ音乐）" else "已取消喜欢（QQ音乐）")
                        }
                    }.onFailure { e ->
                        withContext(Dispatchers.Main) {
                            toast("同步 QQ 音乐失败，已恢复原状态：${e.message ?: "网络错误"}")
                        }
                    }
                }
            } else {
                isCollected = target
                onDismiss()
                runDetached {
                    val fp = getFilePath()
                    if (fp == null) {
                        withContext(Dispatchers.Main) {
                            android.widget.Toast.makeText(context, "无法收藏该歌曲", android.widget.Toast.LENGTH_SHORT).show()
                        }
                        return@runDetached
                    }
                    val entity = saveSongEntity() ?: return@runDetached
                    if (target) {
                        collectionDao.insertCollectedSong(entity)
                        withContext(Dispatchers.Main) {
                            android.widget.Toast.makeText(context, "已添加到收藏", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        collectionDao.deleteCollectedSong(entity.filePath)
                        // 兼容旧版本把本地文件存成 "/path|0" 的记录
                        if (entity.filePath.startsWith("/")) collectionDao.deleteCollectedSong("${entity.filePath}|0")
                        withContext(Dispatchers.Main) {
                            android.widget.Toast.makeText(context, "已取消收藏", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        },
        modifier = Modifier.fillMaxWidth(),
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val pending = (neteaseOfficial && neteaseSongId in neteasePending) ||
                (kugouOfficial && kugouHash in kugouPending) ||
                (qqOfficial && qqMid in qqPending)
            if (pending) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp,
                    color = colors.accent
                )
            } else {
                Icon(
                    LxIcons.Favorite, null, Modifier.size(24.dp),
                    tint = if (isCollected) Color(0xFFE57373) else colors.iconMuted
                )
            }
            Spacer(Modifier.width(16.dp))
            Column {
                Text(
                    when {
                        (neteaseOfficial || kugouOfficial || qqOfficial) && isCollected -> "已添加到喜欢"
                        (neteaseOfficial || kugouOfficial || qqOfficial) -> "添加到喜欢"
                        isCollected -> "已收藏"
                        else -> "添加到收藏"
                    },
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    when {
                        pending && neteaseOfficial -> "正在同步到网易云…"
                        pending && kugouOfficial -> "正在同步到酷狗…"
                        pending && qqOfficial -> "正在同步到 QQ 音乐…"
                        neteaseOfficial -> "网易云音乐 · 我喜欢"
                        kugouOfficial -> "酷狗音乐 · 喜欢"
                        qqOfficial -> "QQ 音乐 · 我喜欢"
                        else -> "仅保存在本机"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            }
        }
    }
    }

    // 添加到歌单：
    // - 官方模式（网易云/酷狗）：同一面板分「本地歌单」「官方歌单」两组，不藏开关；
    // - 其余：本地歌单。
    val useKugouPlaylist = kugouOfficial
    val useNeteasePlaylist = neteaseOfficial
    val useQqPlaylist = qqOfficial
    val useOfficialPlaylist = useKugouPlaylist || useNeteasePlaylist || useQqPlaylist
    LxPressSurface(
        onClick = {
            showPlaylistPicker = !showPlaylistPicker
            if (showPlaylistPicker) {
                loadLocalPlaylists()
                if (useNeteasePlaylist) loadNeteasePlaylists()
                if (useKugouPlaylist) loadKugouPlaylists()
                if (useQqPlaylist) loadQqPlaylists()
            }
        },
        modifier = Modifier.fillMaxWidth(),
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(LxIcons.LibraryMusic, null, Modifier.size(24.dp), tint = colors.accent)
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "添加到歌单",
                    style = MaterialTheme.typography.bodyLarge
                )
                if (useOfficialPlaylist) {
                    Text(
                        when {
                            useKugouPlaylist -> "本地歌单 / 酷狗歌单"
                            useNeteasePlaylist -> "本地歌单 / 网易云歌单"
                            else -> "本地歌单 / QQ 音乐歌单"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }
            }
            Icon(
                if (showPlaylistPicker) LxIcons.ExpandLess else LxIcons.ExpandMore,
                null, Modifier.size(20.dp),
                tint = colors.iconMuted
            )
        }
    }

    // 歌单选择器：本地歌单 + 官方歌单（网易云/酷狗）同屏分组
    AnimatedVisibility(visible = showPlaylistPicker, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                if (useOfficialPlaylist) {
                    Text(
                        "本地歌单",
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                }
                if (userPlaylists.isEmpty()) {
                    Text(
                        "暂无歌单",
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                } else {
                    userPlaylists.forEachIndexed { idx, pl ->
                        if (idx > 0) Spacer(Modifier.height(2.dp))
                        LxPressSurface(
                            onClick = {
                                scope.launch(Dispatchers.IO) {
                                    val crossRef = buildPlaylistCrossRef(pl.id) ?: return@launch
                                    if (!collectionDao.isSongInPlaylist(pl.id, crossRef.songFilePath)) {
                                        collectionDao.addSongToPlaylist(crossRef)
                                    }
                                    withContext(Dispatchers.Main) {
                                        android.widget.Toast.makeText(context, "已添加到 ${pl.name}", android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = LxRadius.md,
                            color = colors.surfaceMuted
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(LxIcons.LibraryMusic, null, Modifier.size(20.dp), tint = colors.accent)
                                Spacer(Modifier.width(12.dp))
                                Text(pl.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(colors.accent),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(LxIcons.Check, null, Modifier.size(16.dp), tint = colors.onAccent)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                // 新建歌单
                LxPressSurface(
                    onClick = {
                        newLocalName = ""
                        showNewLocalDialog = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = LxRadius.md,
                    color = colors.surface
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(LxIcons.Add, null, Modifier.size(20.dp), tint = colors.accent)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            if (useOfficialPlaylist) "新建本地歌单" else "新建歌单",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }

                // 网易云官方歌单分组（仅网易云官方模式显示）
                if (useNeteasePlaylist) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "网易云歌单",
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                    when {
                        neteasePlaylistsLoading -> Text(
                            "正在加载网易云歌单…",
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        neteasePickerError != null -> Text(
                            neteasePickerError!!,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.error
                        )
                        neteasePlaylists.isEmpty() -> Text(
                            "暂无网易云自建歌单",
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        else -> Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                neteasePlaylists.forEachIndexed { idx, pl ->
                                    if (idx > 0) Spacer(Modifier.height(2.dp))
                                    LxPressSurface(
                                        onClick = { addToNeteasePlaylist(pl) },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = LxRadius.md,
                                        color = colors.surfaceMuted
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(LxIcons.LibraryMusic, null, Modifier.size(20.dp), tint = colors.accent)
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    pl.name ?: "未命名歌单",
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    maxLines = 1
                                                )
                                                Text(
                                                    "${NeteaseLibrary.playlistRealCount(pl.id) ?: pl.trackCount} 首",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.textSecondary
                                                )
                                            }
                                            if (addingToNetease) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(18.dp),
                                                    strokeWidth = 2.dp,
                                                    color = colors.accent
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    LxPressSurface(
                        onClick = {
                            newNeteaseName = ""
                            showNewNeteaseDialog = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = LxRadius.md,
                        color = colors.surface
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(LxIcons.Add, null, Modifier.size(20.dp), tint = colors.accent)
                            Spacer(Modifier.width(12.dp))
                            Text("新建网易云歌单", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }

                // 酷狗官方歌单分组（仅酷狗官方模式显示）
                if (useKugouPlaylist) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "酷狗歌单",
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                    when {
                        kugouPlaylistsLoading -> Text(
                            "正在加载酷狗歌单…",
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        kugouPickerError != null -> Text(
                            kugouPickerError!!,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.error
                        )
                        kugouPlaylists.isEmpty() -> Text(
                            "暂无酷狗自建歌单",
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        else -> Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                kugouPlaylists.forEachIndexed { idx, pl ->
                                    if (idx > 0) Spacer(Modifier.height(2.dp))
                                    LxPressSurface(
                                        onClick = { addToKugouPlaylist(pl) },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = LxRadius.md,
                                        color = colors.surfaceMuted
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(LxIcons.LibraryMusic, null, Modifier.size(20.dp), tint = colors.accent)
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    (pl.listname ?: "未命名歌单") + if (pl.is_default == 1) "（默认）" else "",
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    maxLines = 1
                                                )
                                                Text(
                                                    "${KuGouApi.playlistRealCount(pl.listid) ?: pl.songcount} 首",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.textSecondary
                                                )
                                            }
                                            if (addingToKugou) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(18.dp),
                                                    strokeWidth = 2.dp,
                                                    color = colors.accent
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    LxPressSurface(
                        onClick = {
                            newKugouName = ""
                            showNewKugouDialog = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = LxRadius.md,
                        color = colors.surface
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(LxIcons.Add, null, Modifier.size(20.dp), tint = colors.accent)
                            Spacer(Modifier.width(12.dp))
                            Text("新建酷狗歌单", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }

                // QQ 音乐官方歌单分组（仅 QQ 官方模式显示）
                if (useQqPlaylist) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "QQ 音乐歌单",
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                    when {
                        qqPlaylistsLoading -> Text(
                            "正在加载 QQ 音乐歌单…",
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        qqPickerError != null -> Text(
                            qqPickerError!!,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.error
                        )
                        else -> {
                            // 我喜欢（固定第一位）
                            LxPressSurface(
                                onClick = { addToQqLiked() },
                                modifier = Modifier.fillMaxWidth(),
                                shape = LxRadius.md,
                                color = colors.surfaceMuted
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(LxIcons.Favorite, null, Modifier.size(20.dp), tint = Color(0xFFE57373))
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("我喜欢", style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                                        Text(
                                            "${qqLiked.size} 首",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textSecondary
                                        )
                                    }
                                    if (addingToQq) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = colors.accent
                                        )
                                    }
                                }
                            }
                            if (qqPlaylists.isNotEmpty()) Spacer(Modifier.height(2.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 200.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    qqPlaylists.forEachIndexed { idx, pl ->
                                        if (idx > 0) Spacer(Modifier.height(2.dp))
                                        LxPressSurface(
                                            onClick = { addToQqPlaylist(pl) },
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = LxRadius.md,
                                            color = colors.surfaceMuted
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(LxIcons.LibraryMusic, null, Modifier.size(20.dp), tint = colors.accent)
                                                Spacer(Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        pl.name.ifBlank { "未命名歌单" },
                                                        style = MaterialTheme.typography.bodyLarge,
                                                        maxLines = 1
                                                    )
                                                    Text(
                                                        "${pl.songCount} 首",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = colors.textSecondary
                                                    )
                                                }
                                                if (addingToQq) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(18.dp),
                                                        strokeWidth = 2.dp,
                                                        color = colors.accent
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            if (qqPlaylists.isEmpty()) {
                                Text(
                                    "暂无 QQ 音乐自建歌单",
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    LxPressSurface(
                        onClick = {
                            newQqName = ""
                            showNewQqDialog = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = LxRadius.md,
                        color = colors.surface
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(LxIcons.Add, null, Modifier.size(20.dp), tint = colors.accent)
                            Spacer(Modifier.width(12.dp))
                            Text("新建 QQ 音乐歌单", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        }

    // 新建酷狗歌单对话框（创建成功后自动把当前歌曲加进去）
    if (showNewKugouDialog) {
        LxAlertDialog(
            onDismissRequest = { showNewKugouDialog = false },
            containerColor = colors.surface,
            title = { Text("新建酷狗歌单") },
            text = {
                androidx.compose.material3.OutlinedTextField(
                    value = newKugouName,
                    onValueChange = { newKugouName = it },
                    placeholder = { Text("歌单名称") },
                    singleLine = true
                )
            },
            confirmButton = {
                LxTextButton(
                    enabled = newKugouName.isNotBlank() && !addingToKugou,
                    onClick = {
                        val name = newKugouName.trim()
                        if (name.isBlank() || addingToKugou) return@LxTextButton
                        if (kugouHash.isBlank()) {
                            toast("无法识别该酷狗歌曲")
                            return@LxTextButton
                        }
                        addingToKugou = true
                        scope.launch(Dispatchers.IO) {
                            val created = KuGouLibrary.createPlaylist(name)
                            val newId = created.getOrNull()
                            if (newId == null || newId <= 0L) {
                                withContext(Dispatchers.Main) {
                                    addingToKugou = false
                                    showNewKugouDialog = false
                                    toast("创建歌单失败：${created.exceptionOrNull()?.message ?: "请检查网络/登录"}")
                                }
                                return@launch
                            }
                            val added = KuGouLibrary.addSongToPlaylist(newId, song, 0L)
                            withContext(Dispatchers.Main) {
                                addingToKugou = false
                                showNewKugouDialog = false
                                added.onSuccess {
                                    toast("已创建歌单「$name」并添加歌曲")
                                    onDismiss()
                                }.onFailure { e ->
                                    toast("歌单已创建，但添加歌曲失败：${e.message ?: "请稍后重试"}")
                                }
                            }
                        }
                    }
                ) { Text(if (addingToKugou) "创建中…" else "创建并添加") }
            },
            dismissButton = { LxTextButton(onClick = { showNewKugouDialog = false }) { Text("取消") } }
        )
    }

    // 新建网易云歌单对话框（创建成功后自动把当前歌曲加进去）
    if (showNewNeteaseDialog) {
        LxAlertDialog(
            onDismissRequest = { showNewNeteaseDialog = false },
            containerColor = colors.surface,
            title = { Text("新建网易云歌单") },
            text = {
                androidx.compose.material3.OutlinedTextField(
                    value = newNeteaseName,
                    onValueChange = { newNeteaseName = it },
                    placeholder = { Text("歌单名称") },
                    singleLine = true
                )
            },
            confirmButton = {
                LxTextButton(
                    enabled = newNeteaseName.isNotBlank() && !addingToNetease,
                    onClick = {
                        val name = newNeteaseName.trim()
                        if (name.isBlank() || addingToNetease) return@LxTextButton
                        if (neteaseSongId <= 0L) {
                            toast("无法识别该网易云歌曲")
                            return@LxTextButton
                        }
                        addingToNetease = true
                        scope.launch(Dispatchers.IO) {
                            val created = NeteaseLibrary.createPlaylist(neteaseAuth.uid, name)
                            val pl = created.getOrNull()
                            if (pl == null || pl.id <= 0L) {
                                withContext(Dispatchers.Main) {
                                    addingToNetease = false
                                    showNewNeteaseDialog = false
                                    toast("创建歌单失败：${created.exceptionOrNull()?.message ?: "请检查网络/登录"}")
                                }
                                return@launch
                            }
                            val added = NeteaseLibrary.addSongToPlaylist(pl.id, neteaseSongId, song)
                            withContext(Dispatchers.Main) {
                                addingToNetease = false
                                showNewNeteaseDialog = false
                                added.onSuccess {
                                    toast("已创建歌单「$name」并添加歌曲")
                                    onDismiss()
                                }.onFailure { e ->
                                    toast("歌单已创建，但添加歌曲失败：${e.message ?: "请稍后重试"}")
                                }
                            }
                        }
                    }
                ) { Text(if (addingToNetease) "创建中…" else "创建并添加") }
            },
            dismissButton = { LxTextButton(onClick = { showNewNeteaseDialog = false }) { Text("取消") } }
        )
    }

    // 新建 QQ 音乐歌单对话框（创建成功后自动把当前歌曲加进去）
    if (showNewQqDialog) {
        LxAlertDialog(
            onDismissRequest = { if (!addingToQq) showNewQqDialog = false },
            containerColor = colors.surface,
            title = { Text("新建 QQ 音乐歌单") },
            text = {
                androidx.compose.material3.OutlinedTextField(
                    value = newQqName,
                    onValueChange = { newQqName = it },
                    placeholder = { Text("歌单名称") },
                    singleLine = true
                )
            },
            confirmButton = {
                LxTextButton(
                    enabled = newQqName.isNotBlank() && !addingToQq,
                    onClick = {
                        val name = newQqName.trim()
                        if (name.isBlank() || addingToQq) return@LxTextButton
                        if (qqCred == null) {
                            toast("请先登录 QQ 音乐账号")
                            return@LxTextButton
                        }
                        if (qqMid.isBlank()) {
                            toast("无法识别该 QQ 音乐歌曲")
                            return@LxTextButton
                        }
                        addingToQq = true
                        scope.launch(Dispatchers.IO) {
                            val created = QqLibrary.createPlaylist(context, name)
                            val pl = created.getOrNull()
                            if (pl == null || pl.id.isBlank()) {
                                withContext(Dispatchers.Main) {
                                    addingToQq = false
                                    showNewQqDialog = false
                                    toast("创建歌单失败：${created.exceptionOrNull()?.message ?: "请检查网络/登录"}")
                                }
                                return@launch
                            }
                            val added = QqLibrary.addSongToPlaylist(context, pl.id, song)
                            withContext(Dispatchers.Main) {
                                addingToQq = false
                                showNewQqDialog = false
                                added.onSuccess {
                                    toast("已创建歌单「$name」并添加歌曲")
                                    onDismiss()
                                }.onFailure { e ->
                                    toast("歌单已创建，但添加歌曲失败：${e.message ?: "请稍后重试"}")
                                }
                            }
                        }
                    }
                ) { Text(if (addingToQq) "创建中…" else "创建并添加") }
            },
            dismissButton = { LxTextButton(onClick = { if (!addingToQq) showNewQqDialog = false }) { Text("取消") } }
        )
    }

    // 本地新建歌单对话框
    if (showNewLocalDialog) {
        LxAlertDialog(
            onDismissRequest = { showNewLocalDialog = false },
            containerColor = colors.surface,
            title = { Text("新建歌单") },
            text = {
                androidx.compose.material3.OutlinedTextField(
                    value = newLocalName,
                    onValueChange = { newLocalName = it },
                    placeholder = { Text("歌单名称") },
                    singleLine = true
                )
            },
            confirmButton = {
                LxTextButton(
                    enabled = newLocalName.isNotBlank(),
                    onClick = {
                        val name = newLocalName.trim()
                        if (name.isNotBlank()) scope.launch(Dispatchers.IO) {
                            val plId = collectionDao.createPlaylist(
                                UserPlaylistEntity(name = name)
                            )
                            val crossRef = buildPlaylistCrossRef(plId) ?: return@launch
                            if (!collectionDao.isSongInPlaylist(plId, crossRef.songFilePath)) {
                                collectionDao.addSongToPlaylist(crossRef)
                            }
                            withContext(Dispatchers.Main) {
                                showNewLocalDialog = false
                                showPlaylistPicker = true
                                userPlaylists = collectionDao.getAllUserPlaylists()
                                android.widget.Toast.makeText(context, "已创建歌单「$name」并添加歌曲", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                ) { Text("创建并添加") }
            },
            dismissButton = { LxTextButton(onClick = { showNewLocalDialog = false }) { Text("取消") } }
        )
    }

    Spacer(modifier = Modifier.height(LxSpacing.m))
}

/** 酷狗在线歌曲：hash|albumAudioId（本地文件以 / 开头，其他平台带 scheme://） */
private fun isKugouOnlinePath(path: String): Boolean =
    !path.contains("://") && !path.startsWith("/")

/**
 * 一次性脱离组合的作用域（与 MusicScanner 同款）。
 *
 * 用在「点完就关菜单」的动作上：菜单关闭后本组件离开组合，rememberCoroutineScope 会被取消，
 * 里面挂着的 Room 写入 / 网络同步会半路夭折。这个作用域不随组件销毁，写完自己结束。
 */
private fun runDetached(block: suspend CoroutineScope.() -> Unit) {
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch(block = block)
}
