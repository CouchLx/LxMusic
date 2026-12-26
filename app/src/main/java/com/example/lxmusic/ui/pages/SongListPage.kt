package com.example.lxmusic.ui.pages

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.example.lxmusic.model.SongInfo
import com.example.lxmusic.ui.components.SongContextMenuActions
import com.example.lxmusic.ui.design.LxTheme
import com.example.lxmusic.ui.icons.LxIcons
import com.example.lxmusic.ui.theme.LxRadius
import com.example.lxmusic.ui.theme.LxSpacing
import com.kyant.backdrop.Backdrop
import kotlinx.coroutines.launch

/**
 * 首页各类推荐卡片（每日推荐 / VIP / 历史 / 风格 / 百万收藏 / 热歌 / 定制）进入的歌曲列表页。
 * 头部、操作按钮、顶栏与榜单/歌单详情完全统一。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongListPage(
    title: String,
    songs: List<SongInfo>,
    onBack: () -> Unit,
    onPlaySong: (List<SongInfo>, Int) -> Unit,
    currentPlayingPath: String? = null,
    isPlaying: Boolean = false,
    onLocateReady: (() -> Unit) -> Unit = {},
    onPlayAllReady: (() -> Unit) -> Unit = {},
    onHeaderCollapsedChange: (Boolean) -> Unit = {},
    onBatchManageReady: ((() -> Unit)?) -> Unit = {},
    onAddToQueueNext: (SongInfo) -> Unit = {},
    onToggleLike: ((SongInfo) -> Unit)? = null,
    isLiked: (SongInfo) -> Boolean = { false },
    backdrop: Backdrop? = null,
    liquidGlass: Boolean = false,
    hasCustomWallpaper: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val prefs = remember { context.getSharedPreferences("rank_cache", android.content.Context.MODE_PRIVATE) }
    var showRankNumbers by remember { mutableStateOf(prefs.getBoolean("show_rank_numbers", true)) }

    fun locateToCurrentSong() {
        val targetIndex = songs.indexOfFirst { it.filePath == currentPlayingPath }
        if (targetIndex >= 0) {
            scope.launch { listState.animateScrollToItem(targetIndex + 1) }
        }
    }
    fun playAll(shuffle: Boolean = false) {
        if (songs.isEmpty()) return
        onPlaySong(if (shuffle) songs.shuffled() else songs, 0)
    }
    LaunchedEffect(Unit) { onLocateReady(::locateToCurrentSong) }
    LaunchedEffect(songs) { onPlayAllReady { playAll() } }

    val headerCollapsed by remember {
        derivedStateOf { songs.isNotEmpty() && listState.firstVisibleItemIndex > 0 }
    }
    LaunchedEffect(headerCollapsed) { onHeaderCollapsedChange(headerCollapsed) }

    var contentVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { contentVisible = true }
    val contentAlpha by animateFloatAsState(
        targetValue = if (contentVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 400),
        label = "contentAlpha"
    )
    val contentOffsetY by animateFloatAsState(
        targetValue = if (contentVisible) 0f else with(LocalDensity.current) { 30.dp.toPx() },
        animationSpec = tween(durationMillis = 400),
        label = "contentOffsetY"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = contentAlpha
                translationY = contentOffsetY
            }
    ) {
        if (songs.isEmpty()) {
            Text(
                text = "暂无歌曲",
                modifier = Modifier.align(Alignment.Center),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 140.dp)
            ) {
                item(key = "header") {
                    CollectionDetailHeader(
                        coverUrl = songs.firstOrNull()?.albumArtUri ?: "",
                        title = title,
                        subtitle = null,
                        meta = "共 ${songs.size} 首",
                        playAllEnabled = songs.isNotEmpty(),
                        onPlayAll = { playAll() },
                        onShufflePlay = { playAll(shuffle = true) },
                        songs = songs,
                        onPlaySong = onPlaySong,
                        currentPlayingPath = currentPlayingPath,
                        collectionKey = title,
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
                    var showSheet by remember { mutableStateOf(false) }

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
                            containerColor = LxTheme.colors.canvas,
                            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val coverUrl = song.albumArtUri
                                if (!coverUrl.isNullOrBlank()) {
                                    val painter = rememberAsyncImagePainter(
                                        model = ImageRequest.Builder(context)
                                            .data(coverUrl)
                                            .memoryCacheKey(coverUrl)
                                            .crossfade(150)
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
                                } else {
                                    Box(
                                        Modifier
                                            .size(48.dp)
                                            .clip(LxRadius.sm)
                                            .background(LxTheme.colors.surfaceMuted),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            LxIcons.MusicNote,
                                            contentDescription = null,
                                            modifier = Modifier.size(24.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(LxSpacing.m))
                                Column {
                                    Text(
                                        song.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        song.artist,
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
                                onAddToQueueNext = { onAddToQueueNext(song) }
                            )
                        }
                    }
                }
            }
        }
        CollectionScrollToTopButton(listState = listState)
    }
}
