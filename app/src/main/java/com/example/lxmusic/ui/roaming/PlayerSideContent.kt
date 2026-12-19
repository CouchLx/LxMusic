package com.example.lxmusic.ui.roaming

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.lxmusic.model.SongInfo
import com.example.lxmusic.ui.components.resolveCoverModel
import com.example.lxmusic.ui.theme.LxSpacing

private val SideCardColor = androidx.compose.ui.graphics.Color(0xFF27272B)
private val SideTextPrimary = androidx.compose.ui.graphics.Color.White
private val SideTextSecondary = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.6f)

/**
 * 播放器侧页「歌曲详情 / 歌曲介绍」：移植自 CurrentMusicX PlayerSidePage.kt 的
 * `PlayerSidePageContent`，版面照参考（左侧按 SIDE_TRAVEL 留出播放器露边）：
 *   标题「歌曲详情」→ 封面 + 歌名 + 时长卡片 → 歌手 / 专辑 → 其它条目。
 * 参考里有「AI 解读 / 艺人百科」等，我们暂时没有对应能力，先按要求留空/占位行。
 */
@Composable
fun PlayerSideContent(
    song: SongInfo?,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(start = maxWidth * (1f - SIDE_TRAVEL)),
            contentPadding = PaddingValues(start = 12.dp, end = 20.dp, top = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                Text(
                    text = "歌曲详情",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SideTextPrimary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            item {
                SideCard {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        AsyncImage(
                            model = song?.resolveCoverModel(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(12.dp)),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = song?.title ?: "还没有选择歌曲",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SideTextPrimary,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val durationMs = song?.duration ?: 0L
                            if (durationMs > 0) {
                                val seconds = durationMs / 1000
                                Text(
                                    text = "时长 ${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}",
                                    fontSize = 13.sp,
                                    color = SideTextSecondary,
                                )
                            }
                        }
                    }
                }
            }
            item {
                SideCard {
                    Column {
                        SideInfoRow(title = "歌手", summary = song?.artist?.takeIf { it.isNotBlank() } ?: "暂无歌手信息")
                        SideInfoRow(title = "专辑", summary = "暂无专辑信息")
                    }
                }
            }
            // 参考项目里还有「歌曲 AI 解读 / 艺人百科」等入口，我们暂未接入 → 先留空位行
            item {
                SideCard {
                    Column {
                        SideInfoRow(title = "歌曲介绍", summary = "暂无内容", enabled = false)
                        SideInfoRow(title = "更多信息", summary = "暂未接入", enabled = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun SideCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SideCardColor,
        modifier = Modifier.fillMaxWidth(),
    ) { content() }
}

@Composable
private fun SideInfoRow(title: String, summary: String, enabled: Boolean = true) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LxSpacing.m),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = SideTextPrimary,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = SideTextSecondary.copy(alpha = if (enabled) 0.75f else 0.45f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
