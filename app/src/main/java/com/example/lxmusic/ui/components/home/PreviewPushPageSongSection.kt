package com.example.lxmusic.ui.components.home
import com.example.lxmusic.ui.design.LxIconButton

import com.example.lxmusic.ui.icons.LxIcons

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.example.lxmusic.model.SongInfo
import com.example.lxmusic.ui.components.SongContextMenuActions
import com.example.lxmusic.ui.design.LxSongTag
import com.example.lxmusic.ui.theme.LxRadius
import com.example.lxmusic.ui.theme.LxSpacing
import kotlin.math.abs

/** 首页各区块翻页状态（内存级，退出应用后重置） */
object HomePagerStateStore {
    val states = mutableMapOf<String, Int>()
    fun clear() = states.clear()
}

/**
 * 为推页栏生成精致的推荐标签（如"万人收藏"、"非常喜欢的调调"等）。
 */
internal fun getSongRecommendationTag(title: String, artist: String): String? {
    val tags = listOf(
        "非常喜欢的调调",
        "万人收藏",
        "缓慢中不失温柔",
        "超80%人收藏",
        "宝藏旋律",
        "治愈系私藏",
        "单曲循环",
        "近期热听",
        "评论999+",
        "经典回响",
        "高分神作"
    )
    val hash = abs((title + artist).hashCode())
    return if (hash % 3 != 0) {
        tags[hash % tags.size]
    } else null
}

/**
 * 预览化推页栏歌曲区块（右侧露边预览 + 4首单列 + 胶囊标签 + 更多菜单）。
 * 酷狗首页与网易云首页共用，保证两套模式下的歌曲分区观感一致。
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun PreviewPushPageSongSection(
    title: String,
    sectionKey: String,
    refreshGeneration: Int,
    songs: List<SongInfo>,
    onSongClick: (Int) -> Unit,
    currentPlayingPath: String? = null,
    isPlaying: Boolean = false,
    onAddToQueueNext: ((SongInfo) -> Unit)? = null,
    action: (@Composable () -> Unit)? = null
) {
    val infiniteTransition = rememberInfiniteTransition(label = "push_page_eq")
    val bar1 by infiniteTransition.animateFloat(
        initialValue = 0.2f, targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "push_bar1"
    )
    val bar2 by infiniteTransition.animateFloat(
        initialValue = 0.8f, targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(560, easing = LinearEasing), RepeatMode.Reverse),
        label = "push_bar2"
    )
    val bar3 by infiniteTransition.animateFloat(
        initialValue = 0.4f, targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(380, easing = LinearEasing), RepeatMode.Reverse),
        label = "push_bar3"
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        // 头部栏：标题
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 18.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            if (action != null) {
                Spacer(Modifier.weight(1f))
                action()
            }
        }

        if (songs.isEmpty()) {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                repeat(4) { SongSkeletonCard() }
            }
        } else {
            val pageSize = 4
            val pages = songs.chunked(pageSize)
            key(refreshGeneration) {
                val savedPage = (HomePagerStateStore.states[sectionKey] ?: 0)
                    .coerceIn(0, (pages.size - 1).coerceAtLeast(0))
                val pagerState = rememberPagerState(initialPage = savedPage) { pages.size }
                LaunchedEffect(pagerState.currentPage) {
                    HomePagerStateStore.states[sectionKey] = pagerState.currentPage
                }

                // 露边滑动推页 Pager：end = 48.dp 露出右侧下一页边缘卡片
                HorizontalPager(
                    state = pagerState,
                    contentPadding = PaddingValues(start = 16.dp, end = 48.dp),
                    pageSpacing = 14.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(pages.size) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                var horizontalLocked = false
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull() ?: break
                                    if (change.changedToUp()) {
                                        change.consume()
                                        break
                                    }
                                    if (!horizontalLocked) {
                                        val dx = change.position.x - down.position.x
                                        val dy = change.position.y - down.position.y
                                        val slop = viewConfiguration.touchSlop
                                        if (abs(dx) > slop || abs(dy) > slop) {
                                            if (abs(dx) > abs(dy)) {
                                                horizontalLocked = true
                                            } else {
                                                break
                                            }
                                        }
                                    }
                                    if (horizontalLocked) {
                                        change.consume()
                                    }
                                }
                            }
                        }
                ) { pageIndex ->
                    val pageSongs = pages[pageIndex]
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        pageSongs.forEachIndexed { indexInPage, song ->
                            val globalIndex = pageIndex * pageSize + indexInPage
                            val isCurrent = song.filePath == currentPlayingPath
                            key(song.filePath.ifEmpty { "song_${pageIndex}_$indexInPage" }) {
                                var showSheet by remember { mutableStateOf(false) }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(com.example.lxmusic.ui.design.LxTheme.shapes.rounded(10.dp))
                                        .background(
                                            if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                                            else Color.Transparent
                                        )
                                        .clickable { onSongClick(globalIndex) }
                                        .padding(horizontal = 4.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // 封面图 + 正在播放动效遮罩
                                    Box(
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(com.example.lxmusic.ui.design.LxTheme.shapes.rounded(10.dp))
                                    ) {
                                        val coverUrl = song.albumArtUri
                                        val coverModel: Any? = when {
                                            !coverUrl.isNullOrBlank() -> coverUrl
                                            song.filePath.startsWith("/") -> java.io.File(song.filePath)
                                            else -> null
                                        }
                                        if (coverModel != null) {
                                            val painter = rememberAsyncImagePainter(
                                                model = ImageRequest.Builder(LocalContext.current)
                                                    .data(coverModel)
                                                    .memoryCacheKey(coverModel.toString())
                                                    .crossfade(150)
                                                    .size(200)
                                                    .build()
                                            )
                                            Image(
                                                painter = painter,
                                                contentDescription = null,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .then(if (isCurrent) Modifier.graphicsLayer { alpha = 0.55f } else Modifier),
                                                contentScale = ContentScale.Crop
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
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

                                        // 当前播放曲目覆盖层：音律跳动动效 或 暂停图标
                                        if (isCurrent) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(Color.Black.copy(alpha = 0.35f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (isPlaying) {
                                                    Row(
                                                        modifier = Modifier.height(18.dp),
                                                        verticalAlignment = Alignment.Bottom,
                                                        horizontalArrangement = Arrangement.spacedBy(2.5.dp)
                                                    ) {
                                                        listOf(bar1, bar2, bar3).forEach { h ->
                                                            Box(
                                                                modifier = Modifier
                                                                    .width(3.dp)
                                                                    .fillMaxHeight(h)
                                                                    .clip(RoundedCornerShape(1.dp))
                                                                    .background(Color.White)
                                                            )
                                                        }
                                                    }
                                                } else {
                                                    Icon(
                                                        LxIcons.PlayArrow,
                                                        contentDescription = "暂停中",
                                                        modifier = Modifier.size(22.dp),
                                                        tint = Color.White
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(LxSpacing.m))

                                    // 中间信息列：歌名 + 标签；歌手名
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = song.title,
                                                style = MaterialTheme.typography.bodyLarge.copy(
                                                    fontSize = 15.sp,
                                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )

                                            val tag = remember(song.title, song.artist) {
                                                getSongRecommendationTag(song.title, song.artist)
                                            }
                                            if (!tag.isNullOrBlank()) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                LxSongTag(text = tag)
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(3.dp))

                                        Text(
                                            text = song.artist,
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                            color = if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    // 右侧更多操作菜单按钮
                                    LxIconButton(
                                        onClick = { showSheet = true },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = LxIcons.MoreVert,
                                            contentDescription = "更多操作",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                if (showSheet) {
                                    ModalBottomSheet(
                                        onDismissRequest = { showSheet = false },
                                        containerColor = com.example.lxmusic.ui.design.LxTheme.colors.canvas,
                                        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 20.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            val sheetCoverUrl = song.albumArtUri
                                            if (!sheetCoverUrl.isNullOrBlank()) {
                                                val painter = rememberAsyncImagePainter(
                                                    model = ImageRequest.Builder(LocalContext.current)
                                                        .data(sheetCoverUrl)
                                                        .memoryCacheKey(sheetCoverUrl)
                                                        .crossfade(150)
                                                        .size(200)
                                                        .build()
                                                )
                                                Image(painter, null, Modifier.size(48.dp).clip(LxRadius.sm), contentScale = ContentScale.Crop)
                                            } else {
                                                Box(Modifier.size(48.dp).clip(LxRadius.sm).background(com.example.lxmusic.ui.design.LxTheme.colors.surfaceMuted), contentAlignment = Alignment.Center) {
                                                    Icon(LxIcons.MusicNote, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(LxSpacing.m))
                                            Column {
                                                Text(song.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(song.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                        }
                    }
                }
            }
        }
    }
}

/** 骨架行：加载中占位，尺寸与歌曲行接近，避免内容到位时跳一下 */
@Composable
internal fun SongSkeletonCard() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(LxRadius.sm)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        )
        Spacer(modifier = Modifier.width(LxSpacing.m))
        Column {
            Box(
                modifier = Modifier
                    .width(140.dp)
                    .height(14.dp)
                    .clip(com.example.lxmusic.ui.design.LxTheme.shapes.rounded(7.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            )
            Spacer(modifier = Modifier.height(LxSpacing.s))
            Box(
                modifier = Modifier
                    .width(90.dp)
                    .height(12.dp)
                    .clip(com.example.lxmusic.ui.design.LxTheme.shapes.rounded(6.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f))
            )
        }
    }
}
