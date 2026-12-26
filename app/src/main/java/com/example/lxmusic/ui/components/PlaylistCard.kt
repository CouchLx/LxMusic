package com.example.lxmusic.ui.components

import com.example.lxmusic.ui.icons.LxIcons

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.example.lxmusic.UserPlaylistItem
import com.example.lxmusic.ui.theme.LxRadius
import com.example.lxmusic.ui.theme.LxSpacing

@Composable
fun PlaylistCard(playlist: UserPlaylistItem, onClick: () -> Unit = {}, countOverride: Int? = null, countLabel: String? = null, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = LxRadius.md,
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 歌单封面
            Surface(
                modifier = Modifier.size(64.dp),
                shape = LxRadius.sm,
                color = com.example.lxmusic.ui.design.LxTheme.colors.surfaceMuted
            ) {
                val imgUrl = playlist.coverUrl
                if (imgUrl.isNotBlank()) {
                    val painter = rememberAsyncImagePainter(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(imgUrl)
                            .memoryCacheKey(imgUrl)
                            .crossfade(150)
                            .build()
                    )
                    Image(
                        painter = painter,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = LxIcons.LibraryMusic,
                            contentDescription = null,
                            modifier = Modifier.size(32.dp),
                            tint = com.example.lxmusic.ui.design.LxTheme.colors.accent
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(LxSpacing.m))

            // 歌单信息
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.listname ?: "未知歌单",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(LxSpacing.xs))
                Text(
                    text = countLabel ?: "${countOverride ?: playlist.songcount} 首歌曲",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
