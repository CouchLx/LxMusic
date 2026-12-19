/*
 * 新歌词页面渲染器（移植自 NeriPlayer AdvancedLyricsView，GPLv3）：
 * 包装 accompanist-lyrics（Apache 2.0）的 ModernKaraokeLyricsView：
 * 逐音节卡拉OK、视口滚动动效、歌词居中定位、点击/长按跳转、翻译显示。
 * 适配 LxMusic：字号/粗细/对齐沿用播放器歌词设置；视口参数按歌词卡区域调小。
 */

package com.example.lxmusic.ui.lyrics

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mocharealm.accompanist.lyrics.core.model.ISyncedLine
import com.mocharealm.accompanist.lyrics.core.model.SyncedLyrics
import com.mocharealm.accompanist.lyrics.core.model.karaoke.KaraokeAlignment
import com.mocharealm.accompanist.lyrics.core.model.karaoke.KaraokeLine
import com.mocharealm.accompanist.lyrics.core.model.karaoke.KaraokeSyllable
import com.mocharealm.accompanist.lyrics.core.model.synced.SyncedLine
import com.mocharealm.accompanist.lyrics.core.parser.AutoParser
import com.mocharealm.accompanist.lyrics.ui.composable.lyrics.ModernKaraokeLyricsView
import kotlin.math.abs
import kotlin.math.max

private const val TranslationAlignmentToleranceMs = 450L
private const val FocusedLyricVisualCompensationRatio = 0.42f
private val FocusedLyricMaskSafePadding = 24.dp

/** 歌词列表是否含逐字（word）时间戳 */
private fun List<LyricEntry>.hasWordTimedEntries(): Boolean = any { !it.words.isNullOrEmpty() }

/**
 * 是否为带官方逐字时间轴的歌词文本（AMLL TTML / 网易云 YRC / QQ QRC / 酷狗 KRC）。
 *
 * 为什么无官方逐字就退整行高亮：普通整行 LRC 只有每行的起止时间，没有任何字/词级时间戳。
 * 以前这里会把整行时长按字符数均匀摊分来合成“假逐字”，再拿它驱动逐字/液态动效；
 * 但人声并不会按字符匀速演唱，结果就是逐字进度比歌词快、踩不上节拍。
 * 因此只有在官方逐字时间轴存在时才开启逐字/液态，普通 LRC 一律退化为跟随整行切换的高亮
 * （当前行整行点亮，等同 classic 档），稳妥且不会误导用户。
 */
internal fun hasOfficialWordTimedLyrics(rawLyrics: String?): Boolean {
    if (rawLyrics.isNullOrBlank()) return false
    return isTtmlLyrics(rawLyrics) || isNeteaseYrc(rawLyrics) ||
        isQrcLyrics(rawLyrics) || isKrcLyrics(rawLyrics)
}


/**
 * 新歌词页面渲染器（NeriPlayer 高级歌词移植）：
 * 逐音节卡拉OK + 视口滚动动效 + 歌词居中 + 点击跳转 + 翻译（有翻译数据时）。
 */
@Composable
fun NeriAdvancedLyricsView(
    lyrics: List<LyricEntry>,
    currentTimeMs: Long,
    modifier: Modifier = Modifier,
    textColor: Color,
    fontSize: TextUnit,
    fontWeight: FontWeight = FontWeight.Bold,
    textAlign: TextAlign = TextAlign.Center,
    translationFontSize: TextUnit = fontSize,
    lyricOffsetMs: Long = 0L,
    rawLyrics: String? = null,
    translatedLyrics: List<LyricEntry>? = null,
    // 无歌词时的占位文案（"纯音乐"/"暂无歌词"），作为一行真歌词渲染，位置与正常当前行一致
    emptyStateText: String = "纯音乐",
    showLyricTranslation: Boolean = true,
    // 逐字歌词动效：true=当前行逐字点亮；false=整行高亮（其余样式/动效不变）
    karaokeEnabled: Boolean = true,
    lyricBlurEnabled: Boolean = false,
    lyricBlurAmount: Float = 2.5f,
    isPlaying: Boolean = false,
    animateViewportScroll: Boolean = false,
    playbackSpeed: Float = 1f,
    offset: Dp = 24.dp,
    keepAliveZone: Dp = 56.dp,
    playedLyricViewportFraction: Float = 0.30f,
    topFadeLength: Dp = 48.dp,
    bottomFadeLength: Dp = 72.dp,
    bottomContentInset: Dp = 0.dp,
    onLyricLongClick: ((LyricEntry) -> Unit)? = null,
    onSeekTo: (Long) -> Unit = {}
) {
    val effectiveTranslatedLyrics = translatedLyrics.orEmpty()
    // 只有官方逐字（TTML/YRC/QRC/KRC）才允许逐字微光；普通整行 LRC 自动退化到整行高亮。
    // 按当前视图自己的 rawLyrics 计算，切歌过渡（AnimatedContent 的 targetSong 变化）时
    // 进入/退出的两份内容各自判断，不会沿用上一首的逐字状态。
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
    val syncedLyrics = remember(
        rawLyrics,
        displayLyrics,
        effectiveTranslatedLyrics
    ) {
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
            lineHeight = (fontSize.value * 1.18f).sp
        )
    }
    val accompanimentTextStyle = remember(fontSize) {
        TextStyle(
            fontSize = (fontSize.value * 0.62f).sp,
            fontWeight = FontWeight.SemiBold,
            textMotion = TextMotion.Animated,
            lineHeight = (fontSize.value * 0.62f * 1.12f).sp
        )
    }
    val baseTranslationTextStyle = LocalTextStyle.current
    val translationTextStyle = remember(baseTranslationTextStyle, translationFontSize) {
        baseTranslationTextStyle.copy(
            fontSize = translationFontSize,
            lineHeight = (translationFontSize.value * 1.12f).sp
        )
    }
    val listKey = remember(displayLyrics) { displayLyrics.hashCode() }
    val listState = remember(listKey) { LazyListState() }
    val lyricAlpha = remember(listKey) { Animatable(0.2f) }
    LaunchedEffect(listKey) {
        lyricAlpha.animateTo(1f, tween(250))
    }
    val blurDelta = (lyricBlurAmount * 0.45f).coerceIn(0f, 4f)
    val safeCurrentPosition = (currentTimeMs + lyricOffsetMs)
        .coerceAtLeast(0L)
        .coerceAtMost(Int.MAX_VALUE.toLong())
    val renderPositionProvider = rememberInterpolatedPlaybackPositionProvider(
        currentTimeMs = safeCurrentPosition,
        isPlaying = isPlaying,
        playbackSpeed = playbackSpeed
    )

    BoxWithConstraints(
        modifier = modifier.graphicsLayer { alpha = lyricAlpha.value }
    ) {
        val density = LocalDensity.current
        val focusedLineVisualCompensation = with(density) {
            normalTextStyle.lineHeight.toDp() * FocusedLyricVisualCompensationRatio
        }
        val effectiveOffset = resolvePlayedLyricViewportOffset(
            viewportHeight = maxHeight,
            keepAliveZone = keepAliveZone,
            minimumOffset = offset,
            playedLyricViewportFraction = playedLyricViewportFraction,
            focusedLineVisualCompensation = focusedLineVisualCompensation,
            topFadeLength = topFadeLength
        )

        CompositionLocalProvider(LocalTextStyle provides translationTextStyle) {
            ModernKaraokeLyricsView(
                listState = listState,
                lyrics = syncedLyrics,
                currentPosition = { safeCurrentPosition.toInt() },
                renderCurrentPosition = renderPositionProvider,
                onLineClicked = { line -> onSeekTo(line.start.toLong()) },
                onLinePressed = { line ->
                    val entry = resolvePressedLyricEntry(line, displayLyrics)
                    if (onLyricLongClick != null) {
                        onLyricLongClick(entry)
                    } else {
                        onSeekTo(line.start.toLong())
                    }
                },
                modifier = Modifier.fillMaxSize(),
                normalLineTextStyle = normalTextStyle,
                accompanimentLineTextStyle = accompanimentTextStyle,
                textColor = textColor,
                showTranslation = showLyricTranslation,
                showPhonetic = false,
                useBlurEffect = lyricBlurEnabled,
                animateViewportScroll = animateViewportScroll,
                offset = effectiveOffset,
                keepAliveZone = keepAliveZone,
                bottomContentInset = bottomContentInset,
                blurDelta = blurDelta,
                topFadeLength = topFadeLength,
                bottomFadeLength = bottomFadeLength,
                // 设置选了逐字微光，但当前歌词没有官方逐字时间轴时强制整行高亮
                karaokeEnabled = karaokeEnabled && officialWordTimings
            )
        }
    }
}

private fun resolvePressedLyricEntry(
    line: ISyncedLine,
    lyrics: List<LyricEntry>
): LyricEntry {
    val startTimeMs = line.start.toLong()
    lyrics.firstOrNull { it.startTimeMs == startTimeMs }?.let { return it }
    lyrics.minByOrNull { abs(it.startTimeMs - startTimeMs) }
        ?.takeIf { abs(it.startTimeMs - startTimeMs) <= TranslationAlignmentToleranceMs }
        ?.let { return it }

    return LyricEntry(
        text = line.plainText(),
        startTimeMs = line.start.toLong(),
        endTimeMs = line.end.toLong()
    )
}

private fun ISyncedLine.plainText(): String {
    return when (this) {
        is KaraokeLine -> syllables.joinToString(separator = "") { it.content }
        is SyncedLine -> content
        else -> ""
    }
}

internal fun resolvePlayedLyricViewportOffset(
    viewportHeight: Dp,
    keepAliveZone: Dp,
    minimumOffset: Dp,
    playedLyricViewportFraction: Float,
    focusedLineVisualCompensation: Dp,
    topFadeLength: Dp
): Dp {
    val effectivePlayedLyricViewportFraction = playedLyricViewportFraction.coerceIn(0.18f, 0.46f)
    val desiredPlayedLyricSpace = viewportHeight * effectivePlayedLyricViewportFraction
    val minimumVisiblePlayedLyricSpace = topFadeLength +
        FocusedLyricMaskSafePadding +
        keepAliveZone
    val resolvedPlayedLyricSpace = if (desiredPlayedLyricSpace > minimumVisiblePlayedLyricSpace) {
        desiredPlayedLyricSpace
    } else {
        minimumVisiblePlayedLyricSpace
    }
    return (
        resolvedPlayedLyricSpace + focusedLineVisualCompensation - keepAliveZone
        ).coerceAtLeast(minimumOffset)
}

internal fun buildAdvancedSyncedLyrics(
    rawLyrics: String?,
    lyrics: List<LyricEntry>,
    translatedLyrics: List<LyricEntry>,
): SyncedLyrics {
    val baseLyrics = resolveAdvancedBaseSyncedLyrics(
        rawLyrics = rawLyrics,
        lyrics = lyrics
    )
    return baseLyrics.attachTranslations(translatedLyrics)
}

private fun resolveAdvancedBaseSyncedLyrics(
    rawLyrics: String?,
    lyrics: List<LyricEntry>
): SyncedLyrics {
    val rawHasOfficialWordTimings = hasOfficialWordTimedLyrics(rawLyrics)
    return when {
        // 有官方逐字且条目带字时间戳、或没有官方逐字（普通整行 LRC）：直接用我们的条目。
        // 普通 LRC 的 toSyncedLine() 不再合成假逐字，而是返回 SyncedLine 走整行高亮。
        lyrics.isNotEmpty() && (!rawHasOfficialWordTimings || lyrics.hasWordTimedEntries()) ->
            lyrics.toSyncedLyrics()
        // TTML/YRC/QRC/KRC：优先 AutoParser（自带逐字）
        else -> parseRawLyrics(rawLyrics).takeIf { it.lines.isNotEmpty() }
            ?: lyrics.toSyncedLyrics()
    }
}

private fun parseRawLyrics(rawLyrics: String?): SyncedLyrics {
    if (rawLyrics.isNullOrBlank()) {
        return SyncedLyrics(emptyList())
    }
    return runCatching {
        if (hasOfficialWordTimedLyrics(rawLyrics)) {
            AutoParser().parse(rawLyrics)
        } else {
            parseNeteaseLrc(rawLyrics).toSyncedLyrics()
        }
    }
        .getOrDefault(SyncedLyrics(emptyList()))
}

private fun List<LyricEntry>.toSyncedLyrics(): SyncedLyrics {
    if (isEmpty()) {
        return SyncedLyrics(emptyList())
    }
    return SyncedLyrics(lines = map { it.toSyncedLine() })
}

private fun LyricEntry.toSyncedLine(): ISyncedLine {
    // 只使用真实的字/词时间戳；没有就返回 SyncedLine 走整行高亮。
    // 不再按整行时长均摊合成假逐字：普通 LRC 没有字级时间轴，合成出来的逐字进度
    // 不跟人声节拍（液态界面会明显比歌词快），所以这里彻底停用该假逐字路径。
    val realWords = words.orEmpty()
    val syllables = realWords.mapIndexedNotNull { index, word ->
        val content = extractWordContent(index)
        if (content.isEmpty()) {
            null
        } else {
            KaraokeSyllable(
                content = content,
                start = word.startTimeMs.toIntSafely(),
                end = max(word.endTimeMs.toIntSafely(), word.startTimeMs.toIntSafely())
            )
        }
    }

    if (syllables.isEmpty()) {
        return SyncedLine(
            content = text,
            translation = translation,
            start = startTimeMs.toIntSafely(),
            end = endTimeMs.toIntSafely()
        )
    }

    return KaraokeLine.MainKaraokeLine(
        syllables = syllables,
        translation = translation,
        alignment = KaraokeAlignment.Unspecified,
        start = startTimeMs.toIntSafely(),
        end = max(endTimeMs.toIntSafely(), syllables.last().end)
    )
}

private fun LyricEntry.extractWordContent(index: Int): String {
    val safeWords = words.orEmpty()
    if (safeWords.isEmpty()) {
        return text
    }

    var cursor = 0
    safeWords.forEachIndexed { currentIndex, word ->
        val requestedLength = word.charCount.coerceAtLeast(0)
        val isLast = currentIndex == safeWords.lastIndex
        val endExclusive = when {
            isLast -> text.length
            requestedLength == 0 -> cursor
            else -> (cursor + requestedLength).coerceAtMost(text.length)
        }
        if (currentIndex == index) {
            return text.substring(cursor.coerceAtMost(text.length), endExclusive)
        }
        cursor = endExclusive
    }
    return ""
}

private fun SyncedLyrics.attachTranslations(
    translations: List<LyricEntry>
): SyncedLyrics {
    if (lines.isEmpty() || translations.isEmpty()) {
        return this
    }

    val baseLyricEntries = lines.map { line ->
        LyricEntry(
            text = "",
            startTimeMs = line.start.toLong(),
            endTimeMs = line.end.toLong()
        )
    }
    val translationMatchesByIndex = matchTranslationsToLineIndices(
        lines = baseLyricEntries,
        translations = translations,
        toleranceMs = TranslationAlignmentToleranceMs
    )

    val updatedLines = lines.mapIndexed { index, line ->
        val matchedTranslation = translationMatchesByIndex[index]?.text

        when {
            matchedTranslation.isNullOrBlank() -> line
            line is KaraokeLine.MainKaraokeLine && line.translation.isNullOrBlank() ->
                line.copy(translation = matchedTranslation)
            line is SyncedLine && line.translation.isNullOrBlank() ->
                line.copy(translation = matchedTranslation)
            else -> line
        }
    }

    return copy(lines = updatedLines)
}

private fun Long.toIntSafely(): Int {
    return coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt()
}

