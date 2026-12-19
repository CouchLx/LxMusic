package com.example.lxmusic.ui.components.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.lxmusic.model.SongInfo
import com.example.lxmusic.ui.pages.RankSongCard

/**
 * 首页歌曲分区：标题 + 每页 4 首的横向翻页歌曲卡。
 *
 * 样式对齐酷狗首页卡片下面的分区（`HomePage.SongSection` 的原生分支），
 * 复用同一个 [RankSongCard] 行，保证两套首页观感一致；这里只做渲染，
 * 数据、加载态、空态由调用方决定。
 */
@Composable
fun HomeSongSection(
    title: String,
    songs: List<SongInfo>,
    onSongClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    loading: Boolean = false,
    currentPlayingPath: String? = null,
    isPlaying: Boolean = false,
    action: (@Composable () -> Unit)? = null
) {
    Column(modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 20.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            action?.invoke()
        }

        when {
            songs.isEmpty() && loading -> {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    repeat(4) { SongRowSkeleton() }
                }
            }

            songs.isEmpty() -> Unit

            else -> {
                val pageSize = 4
                val pages = remember(songs) { songs.chunked(pageSize) }
                val pagerState = rememberPagerState { pages.size }

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxWidth()
                ) { pageIndex ->
                    Column {
                        pages[pageIndex].forEachIndexed { indexInPage, song ->
                            val globalIndex = pageIndex * pageSize + indexInPage
                            RankSongCard(
                                rank = globalIndex + 1,
                                song = song,
                                showRank = false,
                                isCurrentSong = song.filePath == currentPlayingPath,
                                isPlaying = isPlaying && song.filePath == currentPlayingPath,
                                onClick = { onSongClick(globalIndex) }
                            )
                        }
                    }
                }

                if (pages.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        repeat(pages.size) { index ->
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 3.dp)
                                    .size(
                                        width = if (pagerState.currentPage == index) 14.dp else 5.dp,
                                        height = 5.dp
                                    )
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(
                                        if (pagerState.currentPage == index) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)
                                        }
                                    )
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 骨架行：加载中占位，尺寸与 RankSongCard 单行接近，避免内容到位时跳一下 */
@Composable
private fun SongRowSkeleton() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(52.dp)
                .clip(com.example.lxmusic.ui.design.LxTheme.shapes.rounded(10.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        )
        Column(Modifier.padding(start = 12.dp)) {
            Box(
                Modifier
                    .width(160.dp)
                    .height(14.dp)
                    .clip(com.example.lxmusic.ui.design.LxTheme.shapes.rounded(7.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            )
            Box(
                Modifier
                    .padding(top = 6.dp)
                    .width(96.dp)
                    .height(11.dp)
                    .clip(com.example.lxmusic.ui.design.LxTheme.shapes.rounded(6.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            )
        }
    }
}
