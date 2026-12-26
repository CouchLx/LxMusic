package com.example.lxmusic.ui.components
import com.example.lxmusic.ui.design.lxClickable

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.example.lxmusic.ui.icons.LxIcons
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** 平台强调色：酷狗跟随主题强调色，其余用品牌色；深色下品牌色提亮一档保证可读。 */
@Composable
internal fun platformAccent(platform: AccountPlatform, dark: Boolean = isDarkTheme()): Color =
    when {
        platform.followsThemeAccent -> MaterialTheme.colorScheme.primary
        dark -> lerp(platform.brandColor, Color.White, 0.28f)
        else -> platform.brandColor
    }

@Composable
internal fun isDarkTheme(): Boolean =
    MaterialTheme.colorScheme.background.luminance() < 0.5f

/** 平台品牌徽标：全彩圆角矢量（不要用 Icon tint，会变单色方块） */
@Composable
fun PlatformBrandIcon(platform: String, size: Dp, modifier: Modifier = Modifier) {
    val p = AccountPlatforms.byId(platform)
    Image(
        painter = painterResource(p.brandIconRes),
        contentDescription = p.displayName,
        modifier = modifier.size(size),
    )
}

internal val TriggerSize = 38.dp
private val CapsuleWidth = 44.dp
private val CapsuleItemSize = 36.dp

/**
 * 账号平台切换器（紧凑圆形版）：
 *   · 收起：一枚小圆钮，只显示当前平台的品牌图标（不带文字、不带箭头）
 *   · 点击：同一位置向下展开一条竖向胶囊（会盖住原圆钮，所以当前平台不会重复出现）；
 *     胶囊里按「当前平台在最上」排列所有已登录平台 + 底部 ＋ 添加按钮
 *   · 点击其它任意位置 / 返回键自动收起；胶囊高度只占账号卡内部，不会压到下面的快捷入口
 *
 * @param platforms 已登录的平台列表（由外部按登录态过滤）
 */
@Composable
fun AccountPlatformSwitcher(
    platforms: List<AccountPlatform>,
    currentId: String?,
    onPlatformChange: (String) -> Unit,
    onManageAccounts: () -> Unit,
    modifier: Modifier = Modifier,
    /** 页面开始滚动 / 手势介入时传 true，胶囊立即收起（避免悬浮在滚动内容上） */
    dismissSignal: Boolean = false,
    /** true = 胶囊向左横向展开（横向卡片用）；false = 向下纵向展开（居中卡片用） */
    expandLeft: Boolean = false,
) {
    val current = platforms.firstOrNull { it.id == currentId } ?: platforms.firstOrNull()
    var expanded by remember { mutableStateOf(false) }
    var anchorRect by remember { mutableStateOf(IntRect.Zero) }
    val dark = isDarkTheme()
    val colors = MaterialTheme.colorScheme
    val padPx = with(LocalDensity.current) { 4.dp.roundToPx() }
    // 展开/收起共用同一个 transition：收起时先播放动画，播完再移除 Popup，避免瞬间消失的割裂感
    val capsuleTransition = remember { MutableTransitionState(false) }
    var renderPopup by remember { mutableStateOf(false) }
    LaunchedEffect(expanded) {
        if (expanded) {
            renderPopup = true
            capsuleTransition.targetState = true
        } else {
            capsuleTransition.targetState = false
        }
    }
    // 打开后一段时间无操作自动收起
    LaunchedEffect(expanded) {
        if (expanded) {
            delay(4000)
            expanded = false
        }
    }
    // 页面滚动 / 手势介入时立即收起
    LaunchedEffect(dismissSignal) {
        if (dismissSignal) expanded = false
    }
    LaunchedEffect(capsuleTransition.isIdle, capsuleTransition.currentState, capsuleTransition.targetState) {
        if (renderPopup && capsuleTransition.isIdle &&
            !capsuleTransition.currentState && !capsuleTransition.targetState
        ) {
            renderPopup = false
        }
    }

    Box(modifier) {
        // 收起状态：小圆形按钮（当前平台图标；没有登录平台时显示 ＋）
        Box(
            modifier = Modifier
                .size(TriggerSize)
                .onGloballyPositioned { coords ->
                    val r = coords.boundsInWindow()
                    anchorRect = IntRect(
                        r.left.roundToInt(),
                        r.top.roundToInt(),
                        r.right.roundToInt(),
                        r.bottom.roundToInt(),
                    )
                }
                .clip(CircleShape)
                .background(colors.surfaceContainerHigh.copy(alpha = if (dark) 0.50f else 0.82f))
                .border(1.dp, colors.onSurface.copy(alpha = 0.08f), CircleShape)
                .lxClickable(role = Role.Button) {
                    if (platforms.isEmpty()) onManageAccounts() else expanded = !expanded
                }
                .semantics {
                    contentDescription = if (current != null) {
                        "切换音乐平台，当前：${current.displayName}"
                    } else {
                        "添加音乐平台账号"
                    }
                    stateDescription = if (expanded) "已展开" else "已收起"
                },
            contentAlignment = Alignment.Center,
        ) {
            Crossfade(
                targetState = current?.id,
                animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                label = "minePlatformIcon",
            ) { platformId ->
                if (platformId != null) {
                    Image(
                        painter = painterResource(AccountPlatforms.byId(platformId).brandIconRes),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                } else {
                    Icon(
                        imageVector = LxIcons.Add,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = colors.onSurface,
                    )
                }
            }
        }

        if (renderPopup && platforms.isNotEmpty()) {
            // 当前平台始终紧贴圆钮：纵向展开时排最上；横向向左展开时排最右
            val orderedVertical = remember(platforms, current?.id) {
                val first = platforms.firstOrNull { it.id == current?.id }
                if (first == null) platforms else listOf(first) + platforms.filter { it.id != first.id }
            }
            val orderedHorizontal = remember(platforms, current?.id) {
                val first = platforms.firstOrNull { it.id == current?.id }
                val rest = platforms.filter { it.id != first?.id }
                rest + listOfNotNull(first)
            }
            val overlapPx = with(LocalDensity.current) { 3.dp.roundToPx() }
            val positionProvider = remember(anchorRect, padPx, expandLeft, overlapPx) {
                object : PopupPositionProvider {
                    override fun calculatePosition(
                        anchorBounds: IntRect,
                        windowSize: IntSize,
                        layoutDirection: LayoutDirection,
                        popupContentSize: IntSize,
                    ): IntOffset {
                        val trigger = anchorRect
                        return if (expandLeft) {
                            // 右侧贴住圆钮、向左展开；纵向居中对齐圆钮，保证不超出卡片高度
                            val x = (trigger.right + overlapPx - popupContentSize.width)
                                .coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
                            val y = (trigger.top + trigger.height / 2 - popupContentSize.height / 2)
                                .coerceIn(0, (windowSize.height - popupContentSize.height).coerceAtLeast(0))
                            IntOffset(x, y)
                        } else {
                            val x = (trigger.left + trigger.width / 2 - popupContentSize.width / 2)
                                .coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
                            // 胶囊顶部内边距让第一项正好盖住圆钮
                            val y = (trigger.top - padPx)
                                .coerceIn(0, (windowSize.height - popupContentSize.height).coerceAtLeast(0))
                            IntOffset(x, y)
                        }
                    }
                }
            }
            Popup(
                popupPositionProvider = positionProvider,
                onDismissRequest = { expanded = false },
                properties = PopupProperties(focusable = true),
            ) {
                AnimatedVisibility(
                    visibleState = capsuleTransition,
                    enter = if (expandLeft) {
                        expandHorizontally(
                            animationSpec = tween(200, easing = FastOutSlowInEasing),
                            expandFrom = Alignment.End,
                        ) + fadeIn(tween(130))
                    } else {
                        expandVertically(
                            animationSpec = tween(200, easing = FastOutSlowInEasing),
                            expandFrom = Alignment.Top,
                        ) + fadeIn(tween(130))
                    },
                    exit = if (expandLeft) {
                        shrinkHorizontally(
                            animationSpec = tween(170, easing = FastOutSlowInEasing),
                            shrinkTowards = Alignment.End,
                        ) + fadeOut(tween(120))
                    } else {
                        shrinkVertically(
                            animationSpec = tween(170, easing = FastOutSlowInEasing),
                            shrinkTowards = Alignment.Top,
                        ) + fadeOut(tween(120))
                    },
                ) {
                    val capsuleShape = RoundedCornerShape(22.dp)
                    val baseModifier = Modifier
                        .clip(capsuleShape)
                        .pointerInput(Unit) {
                            // 在胶囊上拖动也直接收起，交给页面手势
                            detectDragGestures(
                                onDragStart = { expanded = false },
                            ) { change, _ -> change.consume() }
                        }
                        .background(colors.surfaceContainerHigh)
                        .border(1.dp, colors.onSurface.copy(alpha = 0.08f), capsuleShape)
                    if (expandLeft) {
                        Row(
                            modifier = baseModifier
                                .height(CapsuleWidth)
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CapsuleAddItem(onClick = {
                                expanded = false
                                onManageAccounts()
                            })
                            Spacer(Modifier.width(3.dp))
                            Box(
                                Modifier
                                    .width(1.dp)
                                    .height(16.dp)
                                    .background(colors.onSurface.copy(alpha = 0.10f))
                            )
                            Spacer(Modifier.width(3.dp))
                            orderedHorizontal.forEachIndexed { index, platform ->
                                if (index > 0) Spacer(Modifier.width(2.dp))
                                CapsulePlatformItem(
                                    platform = platform,
                                    selected = platform.id == current?.id,
                                    dark = dark,
                                    onClick = {
                                        expanded = false
                                        if (platform.id != current?.id) onPlatformChange(platform.id)
                                    },
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = baseModifier
                                .width(CapsuleWidth)
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            orderedVertical.forEachIndexed { index, platform ->
                                if (index > 0) Spacer(Modifier.height(2.dp))
                                CapsulePlatformItem(
                                    platform = platform,
                                    selected = platform.id == current?.id,
                                    dark = dark,
                                    onClick = {
                                        expanded = false
                                        if (platform.id != current?.id) onPlatformChange(platform.id)
                                    },
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Box(
                                Modifier
                                    .width(16.dp)
                                    .height(1.dp)
                                    .background(colors.onSurface.copy(alpha = 0.10f))
                            )
                            Spacer(Modifier.height(3.dp))
                            CapsuleAddItem(onClick = {
                                expanded = false
                                onManageAccounts()
                            })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CapsuleAddItem(onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(CapsuleItemSize)
            .clip(CircleShape)
            .background(colors.onSurface.copy(alpha = 0.06f))
            .lxClickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "管理平台账号" },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = LxIcons.Add,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun CapsulePlatformItem(
    platform: AccountPlatform,
    selected: Boolean,
    dark: Boolean,
    onClick: () -> Unit,
) {
    val accent = platformAccent(platform, dark)
    val shape = CircleShape
    Box(
        modifier = Modifier
            .size(CapsuleItemSize)
            .clip(shape)
            .background(if (selected) accent.copy(alpha = 0.14f) else Color.Transparent)
            .then(
                if (selected) Modifier.border(1.5.dp, accent.copy(alpha = 0.55f), shape) else Modifier
            )
            .lxClickable(role = Role.RadioButton, onClick = onClick)
            .semantics {
                contentDescription = platform.displayName
                stateDescription = if (selected) "当前平台" else "切换"
            },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(platform.brandIconRes),
            contentDescription = null,
            modifier = Modifier.size(25.dp),
        )
    }
}
