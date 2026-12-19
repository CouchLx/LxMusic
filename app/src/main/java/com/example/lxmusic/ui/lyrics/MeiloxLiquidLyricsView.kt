package com.example.lxmusic.ui.lyrics

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mocharealm.accompanist.lyrics.core.model.ISyncedLine
import com.mocharealm.accompanist.lyrics.core.model.karaoke.KaraokeLine
import com.mocharealm.accompanist.lyrics.core.model.synced.SyncedLine
import com.mocharealm.accompanist.lyrics.ui.composable.lyrics.KaraokeBreathingDotsDefaults
import com.mocharealm.accompanist.lyrics.ui.composable.lyrics.KaraokeLyricsView

/**
 * MeiloX 风格液态逐字歌词视图
 * 基于 accompanist-lyrics-ui 的 KaraokeLyricsView 构建，
 * 具备完整的 Apple Music 风格液态高亮、间奏伴奏三点呼吸动画（KaraokeBreathingDots）、
 * 背景模糊与文字排版自适应。
 */
@Composable
fun MeiloxLiquidLyricsView(
    lyrics: List<LyricEntry>,
    currentTimeMs: Long,
    lyricOffsetMs: Long = 0L,
    isPlaying: Boolean,
    playbackSpeed: Float = 1f,
    onSeekTo: (Long) -> Unit,
    onLyricLongClick: ((LyricEntry) -> Unit)? = null,
    rawLyrics: String? = null,
    translatedLyrics: List<LyricEntry>? = null,
    // 无歌词时的占位文案（"纯音乐"/"暂无歌词"），作为一行真歌词渲染，位置与正常当前行一致
    emptyStateText: String = "纯音乐",
    showLyricTranslation: Boolean = true,
    textColor: Color = Color.White,
    fontSize: TextUnit = 32.sp,
    fontWeight: FontWeight = FontWeight.Bold,
    textAlign: TextAlign = TextAlign.Center,
    translationFontSize: TextUnit = 16.sp,
    // 歌词景深虚化（设置 → 播放界面动效 → 歌词设置）：关闭时非当前行完全不虚化
    lyricBlurEnabled: Boolean = true,
    lyricBlurAmount: Float = 3f,
    offset: Dp = 48.dp,
    keepAliveZone: Dp = 120.dp,
    modifier: Modifier = Modifier
) {
    val effectiveTranslatedLyrics = translatedLyrics.orEmpty()
    // 只有官方逐字（TTML/YRC/QRC/KRC）才启用 MeiloX 液态/逐字动效；
    // 为什么无官方逐字就退整行高亮：普通整行 LRC 没有字级时间戳，若按整行时长均摊出假逐字推进
    // 液态高亮，进度会比人声快、不跟歌词。这里直接关闭逐字，退化为当前行整行点亮（等同 classic）。
    // 按本视图自己的 rawLyrics 计算，AnimatedContent 切歌时进出两份内容各自判断，不沿用上一首状态。
    val officialWordTimings = remember(rawLyrics) { hasOfficialWordTimedLyrics(rawLyrics) }
    // 无歌词时合成一行占位文本，走与真歌词完全相同的渲染管线——
    // 位置、样式、滚动状态都与正常"当前行"一致（原先单独垂直居中绘制，观感突兀）。
    // endTime 足够长 → 整曲保持当前行状态，逐字填充几乎不可见（近似静态）。
    val displayLyrics = remember(lyrics, emptyStateText) {
        if (lyrics.isEmpty()) {
            listOf(
                LyricEntry(
                    text = emptyStateText,
                    startTimeMs = 0L,
                    endTimeMs = 6L * 3_600_000L
                )
            )
        } else {
            lyrics
        }
    }
    val syncedLyrics = remember(rawLyrics, displayLyrics, effectiveTranslatedLyrics) {
        buildAdvancedSyncedLyrics(
            rawLyrics = if (lyrics.isEmpty()) null else rawLyrics,
            lyrics = displayLyrics,
            translatedLyrics = effectiveTranslatedLyrics
        )
    }

    val normalTextStyle = remember(fontSize, fontWeight, textAlign) {
        TextStyle(
            fontSize = fontSize,
            fontWeight = fontWeight,
            textAlign = textAlign,
            textMotion = TextMotion.Animated,
            lineHeight = (fontSize.value * 1.25f).sp
        )
    }
    val accompanimentTextStyle = remember(fontSize, textAlign) {
        TextStyle(
            fontSize = (fontSize.value * 0.65f).sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = textAlign,
            textMotion = TextMotion.Animated,
            lineHeight = (fontSize.value * 0.65f * 1.2f).sp
        )
    }
    val translationTextStyle = remember(translationFontSize, textAlign) {
        TextStyle(
            fontSize = translationFontSize,
            textAlign = textAlign,
            lineHeight = (translationFontSize.value * 1.2f).sp
        )
    }

    val listKey = remember(displayLyrics) { displayLyrics.hashCode() }
    val listState = remember(listKey) { LazyListState() }
    val lyricAlpha = remember(listKey) { Animatable(0.2f) }
    LaunchedEffect(listKey) {
        lyricAlpha.animateTo(1f, tween(250))
    }

    val safeCurrentPosition = (currentTimeMs + lyricOffsetMs)
        .coerceAtLeast(0L)
        .coerceAtMost(Int.MAX_VALUE.toLong())
    val renderPositionProvider = rememberInterpolatedPlaybackPositionProvider(
        currentTimeMs = safeCurrentPosition,
        isPlaying = isPlaying,
        playbackSpeed = playbackSpeed
    )

    CompositionLocalProvider(LocalTextStyle provides translationTextStyle) {
        KaraokeLyricsView(
            listState = listState,
            lyrics = syncedLyrics,
            currentPosition = { safeCurrentPosition.toInt() },
            renderCurrentPosition = renderPositionProvider,
            onLineClicked = { line -> onSeekTo(line.start.toLong()) },
            onLinePressed = { line ->
                val plain = when (line) {
                    is KaraokeLine -> line.syllables.joinToString("") { it.content }
                    is SyncedLine -> line.content
                    else -> ""
                }
                val entry = displayLyrics.find { it.startTimeMs == line.start.toLong() }
                    ?: LyricEntry(plain, line.start.toLong(), line.end.toLong())
                if (onLyricLongClick != null) onLyricLongClick(entry) else onSeekTo(line.start.toLong())
            },
            modifier = modifier
                .fillMaxSize()
                .graphicsLayer { alpha = lyricAlpha.value },
            normalLineTextStyle = normalTextStyle,
            accompanimentLineTextStyle = accompanimentTextStyle,
            textColor = textColor,
            breathingDotsDefaults = KaraokeBreathingDotsDefaults(
                breathingDotsColor = textColor,
                size = 14.dp,
                margin = 10.dp
            ),
            blendMode = BlendMode.Plus,
            useBlurEffect = lyricBlurEnabled,
            // 景深强度：设置里的滑杆值直接映射到非当前行的最大模糊半径（px）
            blurDelta = lyricBlurAmount.coerceIn(0f, 8f),
            showTranslation = showLyricTranslation,
            showPhonetic = false,
            animateViewportScroll = true,
            focusedLineScale = 1.05f,
            unfocusedLineScale = 0.96f,
            activeLineAlpha = 1f,
            inactiveLineAlpha = 0.35f,
            offset = offset,
            keepAliveZone = keepAliveZone,
            // 无官方逐字时关闭逐字/液态推进，仅保留整行高亮（滚动/居中/点击跳转仍走原管线）
            karaokeEnabled = officialWordTimings
        )
    }
}
