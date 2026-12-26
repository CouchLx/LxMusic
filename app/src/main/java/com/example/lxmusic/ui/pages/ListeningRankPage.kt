package com.example.lxmusic.ui.pages
import com.example.lxmusic.ui.design.LxIconButton
import com.example.lxmusic.ui.design.lxCombinedClickable

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.example.lxmusic.ListeningRankRow
import com.example.lxmusic.ListeningSummary
import com.example.lxmusic.MusicDatabase
import com.example.lxmusic.data.listening.ListeningRange
import com.example.lxmusic.data.listening.TimeBuckets
import com.example.lxmusic.model.SongInfo
import com.example.lxmusic.ui.components.IOLoadingIndicator
import com.example.lxmusic.ui.components.SongContextMenuActions
import com.example.lxmusic.ui.design.LxTheme
import com.example.lxmusic.ui.icons.LxIcons
import com.example.lxmusic.ui.theme.LxRadius
import com.example.lxmusic.ui.theme.LxSpacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * 听歌排行页：
 *  - 总览卡：真实收听总时长 / 有效计次 / 听过的歌曲数（随「今日/本周/本月/全部」变化）
 *  - 时间范围：今日 | 本周 | 本月 | 全部
 *  - 排行维度：按次数 | 按时长（右侧主/副双数值同时展示两个维度）
 *  - 点击条目：以当前榜单为播放队列播放；长按/更多：复用歌曲上下文菜单
 * 数据由 PlayerService 内的 ListeningTracker 真实统计后落库（Room），本页只读快照。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListeningRankPage(
    onPlaySong: (List<SongInfo>, Int) -> Unit,
    onAddToQueueNext: (SongInfo) -> Unit = {},
    currentPlayingPath: String? = null,
    isPlaying: Boolean = false
) {
    val context = LocalContext.current
    val dao = remember { MusicDatabase.getDatabase(context).listeningDao() }

    var rangeOrdinal by rememberSaveable { mutableIntStateOf(ListeningRange.TODAY.ordinal) }
    val range = ListeningRange.entries.getOrElse(rangeOrdinal) { ListeningRange.TODAY }
    var sortByCount by rememberSaveable { mutableStateOf(true) }

    var rows by remember { mutableStateOf<List<ListeningRankRow>>(emptyList()) }
    var summary by remember { mutableStateOf(ListeningSummary(0, 0, 0)) }
    var loading by remember { mutableStateOf(true) }
    var everHadData by remember { mutableStateOf(true) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var lastPath by remember { mutableStateOf(currentPlayingPath) }
    var sheetSong by remember { mutableStateOf<SongInfo?>(null) }

    // 切歌时（服务已在 onTransition 里 flush）稍等落盘再重查一次，播放中停留本页也能跟上
    LaunchedEffect(currentPlayingPath) {
        if (currentPlayingPath != lastPath) {
            lastPath = currentPlayingPath
            delay(300)
            reloadKey++
        }
    }

    LaunchedEffect(range, sortByCount, reloadKey) {
        loading = true
        val result = withContext(Dispatchers.IO) {
            val bounds = TimeBuckets.rangeMs(System.currentTimeMillis(), range)
            val list = if (bounds == null) {
                if (sortByCount) dao.rankAllByCount(200) else dao.rankAllByDuration(200)
            } else if (sortByCount) {
                dao.rankRangeByCount(bounds.first, bounds.second, 200)
            } else {
                dao.rankRangeByDuration(bounds.first, bounds.second, 200)
            }
            val sum = if (bounds == null) dao.summaryAll() else dao.summaryRange(bounds.first, bounds.second)
            val any = if (list.isEmpty()) dao.summaryAll().songCount > 0 else true
            Triple(list, sum, any)
        }
        rows = result.first
        summary = result.second
        everHadData = result.third
        loading = false
    }

    val initialLoading = loading && rows.isEmpty() && summary.totalMs == 0L && summary.totalCount == 0

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            initialLoading -> {
                IOLoadingIndicator(modifier = Modifier.align(Alignment.Center))
            }
            !everHadData && !loading -> {
                EmptyAllState(modifier = Modifier.align(Alignment.Center))
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = LxSpacing.l, bottom = 100.dp)
                ) {
                    item(key = "overview") {
                        StatsOverviewCard(
                            summary = summary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = LxSpacing.pageHorizontal)
                        )
                    }
                    item(key = "range") {
                        RangeSegmentedControl(
                            selected = range,
                            onSelect = { rangeOrdinal = it.ordinal },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = LxSpacing.pageHorizontal)
                                .padding(top = LxSpacing.l)
                        )
                    }
                    item(key = "sort") {
                        SortTabRow(
                            sortByCount = sortByCount,
                            onSelect = { sortByCount = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = LxSpacing.pageHorizontal)
                                .padding(top = LxSpacing.s)
                        )
                    }
                    if (rows.isEmpty()) {
                        item(key = "empty-inline") {
                            Text(
                                text = "${range.displayName()}还没有听歌记录",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = LxSpacing.pageHorizontal, vertical = 40.dp)
                            )
                        }
                    } else {
                        itemsIndexed(
                            items = rows,
                            key = { _, row -> row.filePath }
                        ) { index, row ->
                            val song = row.toSongInfo()
                            ListeningRankRowItem(
                                rank = index + 1,
                                row = row,
                                song = song,
                                sortByCount = sortByCount,
                                isCurrentSong = song.filePath == currentPlayingPath,
                                isPlaying = isPlaying && song.filePath == currentPlayingPath,
                                onClick = { onPlaySong(rows.map { it.toSongInfo() }, index) },
                                onLongClick = { sheetSong = song },
                                onMenuClick = { sheetSong = song }
                            )
                        }
                    }
                }
            }
        }
    }

    sheetSong?.let { song ->
        ModalBottomSheet(
            onDismissRequest = { sheetSong = null },
            containerColor = LxTheme.colors.canvas,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SongCover(song = song, isCurrentSong = false, isPlaying = false, size = 48.dp)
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
                onDismiss = { sheetSong = null },
                onAddToQueueNext = { onAddToQueueNext(song) }
            )
        }
    }
}

// ==================== 总览卡 ====================

@Composable
private fun StatsOverviewCard(summary: ListeningSummary, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = LxRadius.xxl,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = LxSpacing.l, vertical = LxSpacing.xl),
            horizontalArrangement = Arrangement.spacedBy(LxSpacing.s)
        ) {
            OverviewCell(
                value = formatListeningDuration(summary.totalMs),
                label = "总时长",
                modifier = Modifier.weight(1f)
            )
            OverviewCell(
                value = formatCount(summary.totalCount, "次"),
                label = "总次数",
                modifier = Modifier.weight(1f)
            )
            OverviewCell(
                value = formatCount(summary.songCount, "首"),
                label = "听过的歌",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun OverviewCell(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(LxSpacing.xs))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

// ==================== 时间范围分段 ====================

@Composable
private fun RangeSegmentedControl(
    selected: ListeningRange,
    onSelect: (ListeningRange) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = LxRadius.xxl,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ListeningRange.entries.forEach { item ->
                val active = item == selected
                val bg by animateColorAsState(
                    targetValue = if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                    animationSpec = tween(180),
                    label = "rangeBg"
                )
                val fg by animateColorAsState(
                    targetValue = if (active) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = tween(180),
                    label = "rangeFg"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(LxRadius.pill)
                        .background(bg)
                        .clickable { onSelect(item) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = item.displayName(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        color = fg,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

// ==================== 维度切换（按次数 / 按时长） ====================

@Composable
private fun SortTabRow(
    sortByCount: Boolean,
    onSelect: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.padding(top = LxSpacing.s),
        horizontalArrangement = Arrangement.spacedBy(LxSpacing.xl)
    ) {
        SortTab(label = "按次数", selected = sortByCount, onClick = { onSelect(true) })
        SortTab(label = "按时长", selected = !sortByCount, onClick = { onSelect(false) })
    }
}

@Composable
private fun SortTab(label: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clip(LxRadius.sm)
            .clickable { onClick() }
            .padding(vertical = LxSpacing.s),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(LxSpacing.xs))
        Box(
            modifier = Modifier
                .width(24.dp)
                .height(2.dp)
                .clip(LxRadius.xs)
                .background(
                    if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                )
        )
    }
}

// ==================== 排行列表项 ====================

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ListeningRankRowItem(
    rank: Int,
    row: ListeningRankRow,
    song: SongInfo,
    sortByCount: Boolean,
    isCurrentSong: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMenuClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LxSpacing.s)
            .clip(LxRadius.lg)
            .lxCombinedClickable(onClick = onClick, onLongClick = onLongClick),
        color = if (isCurrentSong) LxTheme.colors.accentSoft else Color.Transparent
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = LxSpacing.l, end = LxSpacing.xs, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 名次：前三名 primary 徽标
            Box(
                modifier = Modifier.width(32.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (rank <= 3) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$rank",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                } else {
                    Text(
                        text = "$rank",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = if (isCurrentSong) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }

            // 封面
            SongCover(
                song = song,
                isCurrentSong = isCurrentSong,
                isPlaying = isPlaying,
                size = 52.dp
            )

            Spacer(modifier = Modifier.width(LxSpacing.m))

            // 歌名 / 歌手
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title.ifBlank { "未知歌曲" },
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isCurrentSong) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = song.artist.ifBlank { "未知歌手" },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isCurrentSong) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // 右侧主/副双数值（当前维度为主，另一维度为副）
            val countText = "${formatCount(row.rangePlayCount, "")} 次"
            val durationText = formatListeningDuration(row.rangeMs)
            Column(
                modifier = Modifier.widthIn(min = 76.dp, max = 108.dp),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = if (sortByCount) countText else durationText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (sortByCount) durationText else countText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }

            LxIconButton(
                onClick = onMenuClick,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = LxIcons.MoreVert,
                    contentDescription = "更多",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(LxSpacing.xl)
                )
            }
        }
    }
}

@Composable
private fun SongCover(
    song: SongInfo,
    isCurrentSong: Boolean,
    isPlaying: Boolean,
    size: androidx.compose.ui.unit.Dp
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(LxRadius.md)
    ) {
        val coverUrl = song.albumArtUri
        // 本地歌曲无封面时回退到音频文件本身（Coil 自动提取内嵌封面）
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
                    .then(if (isCurrentSong) Modifier.graphicsLayer { alpha = 0.5f } else Modifier),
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
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (isCurrentSong) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.3f)),
                contentAlignment = Alignment.Center
            ) {
                if (isPlaying) {
                    NowPlayingEqBars()
                } else {
                    Icon(
                        LxIcons.PlayArrow,
                        contentDescription = "已暂停",
                        modifier = Modifier.size(24.dp),
                        tint = Color.White
                    )
                }
            }
        }
    }
}

/** 播放中音阶动画（只在当前歌且正在播放时才会进入，避免给每行都创建无限动画） */
@Composable
private fun NowPlayingEqBars() {
    val infiniteTransition = rememberInfiniteTransition(label = "listeningEq")
    val bar1 by infiniteTransition.animateFloat(
        initialValue = 0.3f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(400, easing = LinearEasing), RepeatMode.Reverse),
        label = "bar1"
    )
    val bar2 by infiniteTransition.animateFloat(
        initialValue = 0.6f, targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(500, easing = LinearEasing), RepeatMode.Reverse),
        label = "bar2"
    )
    val bar3 by infiniteTransition.animateFloat(
        initialValue = 1f, targetValue = 0.4f,
        animationSpec = infiniteRepeatable(tween(350, easing = LinearEasing), RepeatMode.Reverse),
        label = "bar3"
    )
    Row(
        modifier = Modifier.height(20.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(LxSpacing.xxs)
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
}

// ==================== 空状态 ====================

@Composable
private fun EmptyAllState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = LxIcons.TrendingUp,
            contentDescription = null,
            modifier = Modifier.size(40.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
        )
        Spacer(modifier = Modifier.height(LxSpacing.m))
        Text(
            text = "还没有听歌记录",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(LxSpacing.xs))
        Text(
            text = "听满 2 分钟或听完 2/3 的歌曲会出现在这里",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

// ==================== 工具函数 ====================

private fun ListeningRange.displayName(): String = when (this) {
    ListeningRange.TODAY -> "今日"
    ListeningRange.WEEK -> "本周"
    ListeningRange.MONTH -> "本月"
    ListeningRange.ALL -> "全部"
}

private fun ListeningRankRow.toSongInfo(): SongInfo = SongInfo(
    title = title,
    artist = artist,
    filePath = filePath,
    albumArtUri = albumArtUri,
    duration = duration
)

private fun formatCount(count: Int, unit: String): String {
    val num = String.format(Locale.US, "%,d", count)
    return if (unit.isEmpty()) num else "$num $unit"
}

private fun formatListeningDuration(ms: Long): String {
    val totalSec = (ms / 1000).coerceAtLeast(0L)
    if (totalSec < 60L) return "${totalSec} 秒"
    val totalMin = totalSec / 60L
    if (totalMin < 60L) return "${totalMin} 分钟"
    val h = totalMin / 60L
    val m = totalMin % 60L
    if (h < 24L) return if (m == 0L) "${h} 小时" else "${h} 小时 ${m} 分"
    val d = h / 24L
    val rh = h % 24L
    return if (rh == 0L) "${d} 天" else "${d} 天 ${rh} 小时"
}
