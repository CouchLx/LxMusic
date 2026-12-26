package com.example.lxmusic.ui.pages

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.example.lxmusic.model.SongInfo
import com.example.lxmusic.ui.components.topbar.ModernCapsuleContainer
import com.example.lxmusic.ui.design.LxButton
import com.example.lxmusic.ui.design.LxChrome
import com.example.lxmusic.ui.design.LxPressSurface
import com.example.lxmusic.ui.design.LxSmallFloatingActionButton
import com.example.lxmusic.ui.design.LxTheme
import com.example.lxmusic.ui.design.lxClickable
import com.example.lxmusic.ui.icons.LxIcons
import com.example.lxmusic.ui.shelf.RecordShelfDialog
import com.example.lxmusic.ui.theme.LxRadius
import com.example.lxmusic.ui.theme.LxSpacing
import com.kyant.backdrop.Backdrop
import kotlinx.coroutines.launch

/**
 * 与首页 / 我的页顶栏同款的圆形按键：42dp 圆底 + 22dp 图标，
 * 材质随当前主题包（玻璃走液态玻璃采样，纸面/纯平走对应实底）。
 * loading 时图标原位换成小转圈，尺寸不变。
 */
@Composable
internal fun CollectionCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    tint: Color? = null,
    backdrop: Backdrop? = null,
    liquidGlass: Boolean = false,
    hasCustomWallpaper: Boolean = false,
) {
    ModernCapsuleContainer(
        modifier = modifier
            .size(LxChrome.capsuleHeight)
            .alpha(if (enabled || loading) 1f else 0.38f),
        backdrop = backdrop,
        liquidGlass = liquidGlass,
        hasCustomWallpaper = hasCustomWallpaper,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .lxClickable(
                    enabled = enabled && !loading,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { onClick() }
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    modifier = Modifier.size(LxChrome.capsuleIcon),
                    tint = tint ?: MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                )
            }
        }
    }
}

/**
 * 与操作行其他圆钮同尺寸（42dp）的开关圆钮：
 * 关闭时走与普通圆钮一致的材质底 + 清晰图标（不再用低对比灰），开启时淡主色底 + 主色图标。
 */
@Composable
internal fun CollectionToggleCircleButton(
    icon: ImageVector,
    contentDescription: String,
    checked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = null,
    liquidGlass: Boolean = false,
    hasCustomWallpaper: Boolean = false,
) {
    val colors = LxTheme.colors
    val desc = contentDescription
    val toggleSemantics = Modifier.semantics {
        this.contentDescription = desc
        stateDescription = if (checked) "已开启" else "已关闭"
    }
    if (checked) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .size(LxChrome.capsuleHeight)
                .clip(CircleShape)
                .background(colors.accentSoft)
                .lxClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { onClick() }
                .then(toggleSemantics),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(LxChrome.capsuleIcon),
                tint = colors.accent,
            )
        }
    } else {
        ModernCapsuleContainer(
            modifier = modifier.size(LxChrome.capsuleHeight),
            backdrop = backdrop,
            liquidGlass = liquidGlass,
            hasCustomWallpaper = hasCustomWallpaper,
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .lxClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onClick() }
                    .then(toggleSemantics),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(LxChrome.capsuleIcon),
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                )
            }
        }
    }
}

/**
 * 歌单详情页「一键回到顶部」：与本地音乐页同款（44dp 主色圆钮，滚过 3 项后出现）。
 */
@Composable
internal fun BoxScope.CollectionScrollToTopButton(
    listState: LazyListState,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    threshold: Int = 3,
) {
    // 作用域必须在条件返回之前记住：滚动到顶部时按钮隐藏会离开组合，
    // 若 scope 建在条件之后会被一起取消，导致动画中途停在歌曲列表位置、回不到头部。
    val scope = rememberCoroutineScope()
    val show by remember(visible) {
        derivedStateOf { visible && listState.firstVisibleItemIndex > threshold }
    }
    if (!show) return
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LxSmallFloatingActionButton(
        onClick = { scope.launch { listState.animateScrollToItem(0) } },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = modifier
            .align(Alignment.BottomEnd)
            .padding(end = 20.dp, bottom = 96.dp + navBottom)
            .size(44.dp),
    ) {
        Icon(
            imageVector = LxIcons.KeyboardArrowUp,
            contentDescription = "回到顶部",
            modifier = Modifier.size(22.dp),
        )
    }
}

/**
 * 所有歌单 / 榜单 / 专辑详情页共用顶栏：
 * 左侧圆形返回键（离屏幕边缘留 8dp）+ 分类标题（滚动后切成具体名称）+ 右侧圆形操作键。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CollectionTopBar(
    label: String,
    title: String,
    collapsed: Boolean,
    onBack: () -> Unit,
    backdrop: Backdrop? = null,
    liquidGlass: Boolean = false,
    hasCustomWallpaper: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
) {
    TopAppBar(
        title = {
            Crossfade(
                targetState = collapsed,
                animationSpec = tween(180),
                label = "collectionTopTitle"
            ) { isCollapsed ->
                Text(
                    text = if (isCollapsed) title else label,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        navigationIcon = {
            Box(modifier = Modifier.padding(start = 8.dp)) {
                CollectionCircleButton(
                    icon = LxIcons.ArrowBack,
                    contentDescription = "返回",
                    onClick = onBack,
                    backdrop = backdrop,
                    liquidGlass = liquidGlass,
                    hasCustomWallpaper = hasCustomWallpaper,
                )
            }
        },
        actions = {
            actions()
            Spacer(Modifier.width(12.dp))
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
    )
}

/**
 * 榜单 / 公开歌单 / 专辑 / 推荐歌单 / 平台歌单 / 本地收藏 / 搜索结果歌单 共用的顶部信息区。
 *
 * 左侧封面 + 右侧标题/作者/数量 → 下方操作行（播放 + 随机 + 唱片架 + 额外操作，最右为序号开关）
 * → 「全部歌曲」列表标题。
 * 全部作为 LazyColumn 的一个 item 随列表滚走；滚出后由页面顶栏接管标题与播放键。
 */
@Composable
internal fun CollectionDetailHeader(
    coverUrl: String,
    title: String,
    subtitle: String?,
    meta: String?,
    playAllEnabled: Boolean,
    onPlayAll: () -> Unit,
    onShufflePlay: () -> Unit,
    songs: List<SongInfo>,
    onPlaySong: (List<SongInfo>, Int) -> Unit,
    currentPlayingPath: String?,
    collectionKey: String,
    showRankNumbers: Boolean,
    onToggleRankNumbers: () -> Unit,
    modifier: Modifier = Modifier,
    playLoading: Boolean = false,
    shuffleLoading: Boolean = false,
    shuffleEnabled: Boolean = playAllEnabled,
    listLabel: String = "全部歌曲",
    showRankToggle: Boolean = true,
    backdrop: Backdrop? = null,
    liquidGlass: Boolean = false,
    hasCustomWallpaper: Boolean = false,
    fallbackIcon: ImageVector = LxIcons.MusicNote,
    fallbackIconTint: Color? = null,
    extraActions: @Composable RowScope.() -> Unit = {},
) {
    val colors = LxTheme.colors
    val context = LocalContext.current
    var showShelf by rememberSaveable { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth().padding(top = 6.dp)) {
        // 封面 + 信息
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = LxSpacing.pageHorizontal),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(104.dp)
                    .clip(LxRadius.lg)
                    .background(colors.surfaceMuted),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = fallbackIcon,
                    contentDescription = null,
                    tint = fallbackIconTint ?: colors.textTertiary,
                    modifier = Modifier.size(34.dp),
                )
                if (coverUrl.isNotBlank()) {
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
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = LxTheme.type.title,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        style = LxTheme.type.meta,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!meta.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = meta,
                        style = LxTheme.type.meta,
                        color = colors.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // 操作行：紧凑「播放」胶囊（固定内容尺寸，加载只换图标不换宽度）+ 随机 / 唱片架 / 额外操作 + 最右序号开关
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = LxSpacing.pageHorizontal),
            horizontalArrangement = Arrangement.spacedBy(LxSpacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LxButton(
                onClick = onPlayAll,
                enabled = playAllEnabled && !playLoading,
                shape = LxRadius.pill,
                modifier = Modifier.height(42.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
            ) {
                Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
                    if (playLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Icon(
                            imageVector = LxIcons.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "播放",
                    style = LxTheme.type.body.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                )
            }
            CollectionCircleButton(
                icon = LxIcons.Shuffle,
                contentDescription = "随机播放",
                onClick = onShufflePlay,
                enabled = shuffleEnabled && !shuffleLoading,
                loading = shuffleLoading,
                backdrop = backdrop,
                liquidGlass = liquidGlass,
                hasCustomWallpaper = hasCustomWallpaper,
            )
            CollectionCircleButton(
                icon = LxIcons.Album,
                contentDescription = "唱片架",
                onClick = { if (songs.isNotEmpty()) showShelf = true },
                enabled = songs.isNotEmpty(),
                backdrop = backdrop,
                liquidGlass = liquidGlass,
                hasCustomWallpaper = hasCustomWallpaper,
            )
            extraActions()
            Spacer(Modifier.weight(1f))
            if (showRankToggle) {
                // 序号开关：与其他操作圆钮同尺寸，未开启时也用清晰材质底 + 亮图标
                CollectionToggleCircleButton(
                    icon = LxIcons.FilterList,
                    contentDescription = "序号显示开关",
                    checked = showRankNumbers,
                    onClick = onToggleRankNumbers,
                    backdrop = backdrop,
                    liquidGlass = liquidGlass,
                    hasCustomWallpaper = hasCustomWallpaper,
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // 列表标题
        if (listLabel.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = LxSpacing.pageHorizontal),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = listLabel,
                    style = LxTheme.type.headline,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
    }

    if (showShelf && songs.isNotEmpty()) {
        RecordShelfDialog(
            songs = songs,
            onPlaySong = onPlaySong,
            currentPlayingPath = currentPlayingPath,
            onDismiss = { showShelf = false },
            collectionKey = collectionKey,
        )
    }
}

/**
 * 通用「更多」菜单（当前先提供系统分享；后续可继续加收藏歌单等入口）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CollectionShareSheet(
    visible: Boolean,
    title: String,
    onDismiss: () -> Unit,
    onBatchManage: (() -> Unit)? = null,
) {
    if (!visible) return
    val context = LocalContext.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = LxTheme.colors.canvas,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            Text(
                text = title,
                style = LxTheme.type.headline,
                color = LxTheme.colors.textPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(10.dp))
            if (onBatchManage != null) {
                LxPressSurface(
                    onClick = {
                        onDismiss()
                        onBatchManage.invoke()
                    },
                    shape = LxRadius.md,
                    color = Color.Transparent,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(LxTheme.shapes.rounded(10.dp))
                                .background(LxTheme.colors.accentSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = LxIcons.Checklist,
                                contentDescription = "批量管理歌曲",
                                modifier = Modifier.size(20.dp),
                                tint = LxTheme.colors.accent,
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "批量管理歌曲",
                                style = LxTheme.type.body,
                                color = LxTheme.colors.textPrimary,
                            )
                            Text(
                                text = "多选歌曲进行移除等操作",
                                style = LxTheme.type.meta,
                                color = LxTheme.colors.textTertiary,
                            )
                        }
                        Icon(
                            imageVector = LxIcons.ChevronRight,
                            contentDescription = null,
                            tint = LxTheme.colors.textTertiary,
                        )
                    }
                }
            }
            LxPressSurface(
                onClick = {
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "我在 LxMusic 发现了「$title」")
                    }
                    context.startActivity(Intent.createChooser(share, "分享"))
                    onDismiss()
                },
                shape = LxRadius.md,
                color = Color.Transparent,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(LxTheme.shapes.rounded(10.dp))
                            .background(LxTheme.colors.accentSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = LxIcons.Share,
                            contentDescription = "分享",
                            modifier = Modifier.size(20.dp),
                            tint = LxTheme.colors.accent,
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = "分享",
                        style = LxTheme.type.body,
                        color = LxTheme.colors.textPrimary,
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}