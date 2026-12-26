package com.example.lxmusic.ui.pages
import android.widget.Toast
import com.example.lxmusic.ui.design.LxIconButton
import com.example.lxmusic.ui.design.LxButton

import com.example.lxmusic.ui.icons.LxIcons

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.example.lxmusic.data.search.PublicAlbumProviders
import com.example.lxmusic.model.SongInfo
import com.example.lxmusic.ui.shelf.RecordShelfEntry
import com.example.lxmusic.ui.components.SongContextMenuActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.lxmusic.ui.theme.LxRadius
import com.example.lxmusic.ui.theme.LxSpacing

/**
 * 酷狗专辑详情页（搜索「专辑」点进来）。
 * 交互与公共歌单详情一致：分页、播放全部、序号开关、正在播放音阶、底栏隐藏但保留胶囊播放条。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PublicAlbumDetailPage(
    albumId: Long,
    albumName: String,
    artist: String,
    coverUrl: String,
    songCount: Int,
    onBack: () -> Unit,
    onPlaySong: (List<SongInfo>, Int) -> Unit,
    currentPlayingPath: String? = null,
    isPlaying: Boolean = false,
    onLocateReady: (() -> Unit) -> Unit = {},
    onAddToQueueNext: ((SongInfo) -> Unit)? = null,
    backdrop: com.kyant.backdrop.Backdrop? = null,
    liquidGlass: Boolean = false,
    hasCustomWallpaper: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pageSize = 30
    var songs by remember(albumId) { mutableStateOf<List<SongInfo>>(emptyList()) }
    var total by remember(albumId) { mutableIntStateOf(if (songCount > 0) songCount else 0) }
    var page by remember(albumId) { mutableIntStateOf(0) }
    var isLoading by remember(albumId) { mutableStateOf(true) }
    var isLoadingMore by remember(albumId) { mutableStateOf(false) }
    var loadMoreFailed by remember(albumId) { mutableStateOf(false) }
    var loadError by remember(albumId) { mutableStateOf(false) }
    var noMore by remember(albumId) { mutableStateOf(false) }
    var preparingAction by remember(albumId) { mutableStateOf<String?>(null) }
    var showShareSheet by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val prefs = remember { context.getSharedPreferences("rank_cache", android.content.Context.MODE_PRIVATE) }
    var showRankNumbers by remember { mutableStateOf(prefs.getBoolean("show_rank_numbers", true)) }
    // 头部随列表滚走；滚出后顶栏显示标题 + 播放全部
    val headerShown = !isLoading && songs.isNotEmpty()
    val headerCollapsed by remember(headerShown) {
        derivedStateOf { headerShown && listState.firstVisibleItemIndex > 0 }
    }

    // 搜索项可能缺歌手/封面：补拉一次专辑信息
    var headerName by remember(albumId) { mutableStateOf(albumName) }
    var headerArtist by remember(albumId) { mutableStateOf(artist) }
    var headerCover by remember(albumId) { mutableStateOf(coverUrl) }
    LaunchedEffect(albumId) {
        if (headerArtist.isBlank() || headerCover.isBlank()) {
            val info = withContext(Dispatchers.IO) { PublicAlbumProviders.info(albumId) }
            if (info != null) {
                if (headerName.isBlank()) headerName = info.name
                if (headerArtist.isBlank()) headerArtist = info.artist
                if (headerCover.isBlank()) headerCover = info.coverUrl
            }
        }
    }

    // 返回键统一交给 MainActivity 的全局 BackHandler（与榜单详情一致）：
    // 页面自己再注册会抢在全局之前触发，导致播放器盖在上面时按返回先把本页关掉。

    fun load(targetPage: Int, append: Boolean) {
        if (append) {
            if (isLoadingMore || noMore) return
            isLoadingMore = true
        } else {
            isLoading = songs.isEmpty()
        }
        loadError = false
        loadMoreFailed = false
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    PublicAlbumProviders.songs(albumId, coverUrl, targetPage, pageSize)
                }.getOrNull()
            }
            if (result == null) {
                isLoading = false
                isLoadingMore = false
                if (append) loadMoreFailed = true else loadError = songs.isEmpty()
                return@launch
            }
            val merged = if (append) {
                (songs + result.songs).distinctBy { it.filePath }
            } else {
                result.songs.distinctBy { it.filePath }
            }
            songs = merged
            total = if (result.total > 0) result.total else merged.size
            page = targetPage
            noMore = result.songs.isEmpty() || merged.size >= total
            isLoading = false
            isLoadingMore = false
        }
    }

    LaunchedEffect(albumId) { load(1, append = false) }

    val shouldLoadMore by remember(albumId, listState) {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            songs.isNotEmpty() && !noMore && !isLoading && !isLoadingMore && !loadMoreFailed &&
                preparingAction == null && (total <= 0 || songs.size < total) &&
                lastVisible >= songs.size - 5
        }
    }
    LaunchedEffect(shouldLoadMore, songs.size) {
        if (shouldLoadMore) load(page + 1, append = true)
    }

    fun playAll(shuffle: Boolean = false) {
        if (songs.isEmpty() || preparingAction != null) return
        val playQueue: (List<SongInfo>) -> Unit = { list ->
            onPlaySong(if (shuffle) list.shuffled() else list, 0)
        }
        if (noMore || (total > 0 && songs.size >= total)) {
            playQueue(songs)
            return
        }
        preparingAction = if (shuffle) "shuffle" else "play"
        scope.launch {
            val all = withContext(Dispatchers.IO) {
                val out = mutableListOf<SongInfo>()
                var p = 1
                var t = total
                while (p <= 40) {
                    val res = runCatching {
                        PublicAlbumProviders.songs(albumId, coverUrl, p, pageSize)
                    }.getOrNull() ?: break
                    if (res.songs.isEmpty()) break
                    out += res.songs
                    if (res.total > 0) t = res.total
                    if (t > 0 && out.size >= t) break
                    p++
                }
                out.distinctBy { it.filePath }
            }
            preparingAction = null
            if (all.isNotEmpty()) {
                songs = all
                total = all.size
                noMore = true
                playQueue(all)
            } else {
                playQueue(songs)
            }
        }
    }

    fun locateToCurrentSong() {
        val targetPath = currentPlayingPath
        if (targetPath.isNullOrBlank()) {
            Toast.makeText(context, "当前没有正在播放的歌曲", Toast.LENGTH_SHORT).show()
            return
        }
        val targetHash = targetPath.substringBefore("|").uppercase()
        val targetIndex = songs.indexOfFirst {
            it.filePath == targetPath || (targetHash.isNotBlank() && it.filePath.substringBefore("|").uppercase() == targetHash)
        }
        if (targetIndex >= 0) {
            scope.launch { listState.animateScrollToItem((targetIndex + 1).coerceAtLeast(0)) }
        } else {
            Toast.makeText(context, "当前播放歌曲不在本列表中", Toast.LENGTH_SHORT).show()
        }
    }
    LaunchedEffect(songs.size, currentPlayingPath) { onLocateReady { locateToCurrentSong() } }

    Column(
        modifier = Modifier
            .fillMaxSize()
    ) {
        // 顶栏与榜单详情统一：圆形材质按键 + 分类标题；头部滚出后标题换成专辑名
        CollectionTopBar(
            label = "专辑",
            title = headerName,
            collapsed = headerCollapsed,
            onBack = onBack,
            backdrop = backdrop,
            liquidGlass = liquidGlass,
            hasCustomWallpaper = hasCustomWallpaper,
        ) {
            CollectionCircleButton(
                icon = LxIcons.MyLocation,
                contentDescription = "定位当前播放",
                onClick = { locateToCurrentSong() },
                backdrop = backdrop,
                liquidGlass = liquidGlass,
                hasCustomWallpaper = hasCustomWallpaper,
            )
            Spacer(Modifier.width(8.dp))
            CollectionCircleButton(
                icon = LxIcons.MoreVert,
                contentDescription = "更多",
                onClick = { showShareSheet = true },
                backdrop = backdrop,
                liquidGlass = liquidGlass,
                hasCustomWallpaper = hasCustomWallpaper,
            )
        }

        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            when {
                isLoading -> CircularWavyProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.Center)
                )
                loadError || songs.isEmpty() -> Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "该专辑暂时无法读取",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    LxButton(onClick = { load(1, append = false) }, shape = LxRadius.xl) {
                        Text("重试")
                    }
                }
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = listState,
                    contentPadding = PaddingValues(bottom = 140.dp)
                ) {
                    item(key = "header") {
                        CollectionDetailHeader(
                            coverUrl = headerCover.replace("{size}", "240"),
                            title = headerName,
                            subtitle = headerArtist.ifBlank { null },
                            meta = buildString {
                                val count = if (total > 0) total else songCount
                                if (count > 0) append("共 $count 首")
                                if (songs.isNotEmpty() && songs.size < count) append(" · 已加载 ${songs.size}")
                            }.ifBlank { null },
                            playAllEnabled = songs.isNotEmpty() && preparingAction != "play",
                            playLoading = preparingAction == "play",
                            shuffleEnabled = songs.isNotEmpty() && preparingAction != "shuffle",
                            shuffleLoading = preparingAction == "shuffle",
                            onPlayAll = { playAll() },
                            onShufflePlay = { playAll(shuffle = true) },
                            songs = songs,
                            onPlaySong = onPlaySong,
                            currentPlayingPath = currentPlayingPath,
                            collectionKey = albumName,
                            showRankNumbers = showRankNumbers,
                            onToggleRankNumbers = {
                                showRankNumbers = !showRankNumbers
                                prefs.edit().putBoolean("show_rank_numbers", showRankNumbers).apply()
                            },
                            backdrop = backdrop,
                            liquidGlass = liquidGlass,
                            hasCustomWallpaper = hasCustomWallpaper,
                        )
                    }
                    itemsIndexed(songs, key = { _, song -> song.filePath }) { index, song ->
                        var showSheet by remember(song.filePath) { mutableStateOf(false) }
                        RankSongCard(
                            rank = index + 1,
                            song = song,
                            showRank = showRankNumbers,
                            isCurrentSong = song.filePath == currentPlayingPath,
                            isPlaying = isPlaying && song.filePath == currentPlayingPath,
                            onClick = { onPlaySong(songs, index) },
                            onMenuClick = { showSheet = true }
                        )
                        if (showSheet) {
                            ModalBottomSheet(
                                onDismissRequest = { showSheet = false },
                                containerColor = com.example.lxmusic.ui.design.LxTheme.colors.canvas,
                                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val cover = song.albumArtUri
                                    if (!cover.isNullOrBlank()) {
                                        val painter = rememberAsyncImagePainter(
                                            model = ImageRequest.Builder(context)
                                                .data(cover)
                                                .memoryCacheKey(cover)
                                                .crossfade(120)
                                                .build()
                                        )
                                        Image(
                                            painter = painter,
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(LxRadius.sm),
                                            contentScale = ContentScale.Crop
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = song.title,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = song.artist,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                SongContextMenuActions(
                                    song = song,
                                    onDismiss = { showSheet = false },
                                    onAddToQueueNext = onAddToQueueNext?.let { cb -> { cb(song) } }
                                )
                            }
                        }
                    }
                    if (isLoadingMore) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularWavyProgressIndicator(
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    } else if (loadMoreFailed) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "加载失败，点击重试",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clickable { load(page + 1, append = true) }
                                        .padding(LxSpacing.s)
                                )
                            }
                        }
                    } else if (noMore && songs.size > 12) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "已加载全部 ${songs.size} 首",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
            CollectionScrollToTopButton(listState = listState)
        }
    }
    CollectionShareSheet(
        visible = showShareSheet,
        title = headerName,
        onDismiss = { showShareSheet = false },
    )
}
