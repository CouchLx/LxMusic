package com.example.lxmusic.ui.roaming
import com.example.lxmusic.ui.design.lxSelectable
import com.example.lxmusic.ui.design.LxTextButton
import com.example.lxmusic.ui.design.LxButton
import com.example.lxmusic.ui.design.lxClickable

import com.example.lxmusic.ui.icons.LxIcons

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import com.example.lxmusic.ui.design.LxAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bathtub
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Theaters
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Umbrella
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import com.example.lxmusic.ui.design.LxSwitch
import com.example.lxmusic.ui.design.LxTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lxmusic.data.roaming.PersonalRoamingController
import com.example.lxmusic.data.roaming.RoamingChoice
import com.example.lxmusic.ui.theme.LxRadius
import coil.compose.AsyncImage

/**
 * 私人漫游弹窗（首页入口用）：模式单选 + 场景九宫格 + 设置 + 开始/切换/结束。
 *
 * 布局参照 CurrentMusicX 的 PersonalRoamingDialog：
 * 分组圆角容器装三个模式（分隔线隔开），场景无底图标网格，底部胶囊按钮。
 * 全站现代简约风：无描边、实色圆角块，靠底色深浅区分层级与选中态。
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun PersonalRoamingSheet(
    controller: PersonalRoamingController,
    isLoggedIn: Boolean,
    onDismiss: () -> Unit,
    onLogin: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = LxTheme.colors.canvas
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
        ) {
            // 模式 + 场景：只有这块滚动
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
            ) {
                PersonalRoamingContent(
                    controller = controller,
                    isLoggedIn = isLoggedIn,
                    onLogin = onLogin,
                    onContinue = onDismiss,
                    embedded = false,
                    showActions = false
                )
            }
            // 开始/切换/结束按钮常驻底部，不用翻到最下面
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .35f))
            PersonalRoamingActions(
                controller = controller,
                isLoggedIn = isLoggedIn,
                onLogin = onLogin,
                onContinue = onDismiss,
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .padding(top = 12.dp, bottom = 24.dp)
            )
        }
    }
}

/**
 * 漫游内容本体。`embedded=true` 时给播放器侧页复用（不自己滚动，由外层提供滚动）。
 */
@Composable
fun PersonalRoamingContent(
    controller: PersonalRoamingController,
    isLoggedIn: Boolean,
    onLogin: () -> Unit,
    onContinue: () -> Unit,
    embedded: Boolean,
    modifier: Modifier = Modifier,
    // onDark=true：播放器漫游页，内容压在侧页深色底上，用白色前景
    onDark: Boolean = false,
    tint: Color = Color.Unspecified,
    tintVariant: Color = Color.Unspecified,
    // 弹窗要把按钮常驻底部，就自己在外面渲染 PersonalRoamingActions，这里关掉
    showActions: Boolean = true
) {
    val state by controller.state.collectAsState()
    val colors = LxTheme.colors
    var settingsOpen by remember { mutableStateOf(false) }
    val puzzleMode = state.choice.code == "PUZZLE_MODE_RCMD"
    // 点模式/场景 = 直接开始漫游（不再要求滚到底部点「开始漫游」）：
    // 拉歌成功后关掉弹窗或翻回播放器页面
    val startNow: (RoamingChoice) -> Unit = { choice ->
        controller.select(choice)
        controller.start(choice) { onContinue() }
    }

    val titleColor = if (onDark) tint else colors.textPrimary
    val subColor = if (onDark) tintVariant else colors.textSecondary
    val accent = if (onDark) tint else colors.accent
    val onAccent = if (accent.luminance() > .5f) Color(0xFF151517) else colors.onAccent
    val groupBg = if (onDark) Color.White.copy(alpha = .07f) else colors.surfaceElevated
    val selectedBg = if (onDark) Color.White.copy(alpha = .14f) else colors.accentSoft
    val dividerColor = if (onDark) Color.White.copy(alpha = .07f) else colors.hairline.copy(alpha = .5f)
    val errorColor = if (onDark) Color(0xFFFF8A80) else colors.error

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // ===== 头部：标题 + 状态 + 设置入口 =====
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "私人漫游",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.2).sp,
                    color = titleColor
                )
                Row(
                    Modifier.padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    if (state.active) {
                        Box(
                            Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                    }
                    Text(
                        if (state.active) "漫游中 · ${state.choice.title}" else "按你的喜好，连续听点好音乐",
                        fontSize = 12.5.sp,
                        color = subColor
                    )
                }
            }
            Text(
                "设置",
                Modifier
                    .clip(LxRadius.pill)
                    .background(if (onDark) Color.White.copy(alpha = .08f) else groupBg)
                    .lxClickable(role = Role.Button) { settingsOpen = true }
                    .padding(horizontal = 15.dp, vertical = 8.dp),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = subColor
            )
        }

        if (state.active && puzzleMode) {
            RoamingCoverPuzzle(
                cover = state.currentCover,
                songKey = state.currentSongId,
                modifier = Modifier.padding(top = 4.dp)
            )
        } else {
            // ===== 漫游模式：一个分组容器，分隔线隔开 =====
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(LxRadius.xl)
                    .background(groupBg)
            ) {
                state.catalog.modes.forEachIndexed { index, mode ->
                    val selected = state.choice.key == mode.key
                    RoamingModeRow(
                        choice = mode,
                        selected = selected,
                        enabled = !state.loading,
                        onClick = { startNow(mode) },
                        titleColor = if (selected) accent else titleColor,
                        subColor = subColor,
                        selectedBg = if (selected) selectedBg else Color.Transparent
                    )
                    if (index < state.catalog.modes.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            thickness = 0.5.dp,
                            color = dividerColor
                        )
                    }
                }
            }

            // ===== 场景：无底图标网格，选中才铺一层淡底 =====
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "音乐风格与生活场景",
                    Modifier.padding(start = 2.dp, bottom = 4.dp),
                    fontSize = 12.5.sp,
                    color = subColor
                )
                SceneGrid(
                    scenes = state.catalog.scenes,
                    selectedKey = state.choice.key,
                    enabled = !state.loading,
                    onSelect = { startNow(it) },
                    titleColor = titleColor,
                    subColor = subColor,
                    accent = accent,
                    selectedBg = selectedBg
                )
            }
        }

        state.error?.let {
            Text(
                it,
                Modifier
                    .fillMaxWidth()
                    .clip(LxRadius.lg)
                    .background(errorColor.copy(alpha = .12f))
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                fontSize = 12.5.sp,
                color = errorColor
            )
        }

        if (showActions) {
            PersonalRoamingActions(
                controller = controller,
                isLoggedIn = isLoggedIn,
                onLogin = onLogin,
                onContinue = onContinue,
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                accent = accent,
                onAccent = onAccent,
                onDark = onDark,
                groupBg = groupBg
            )
        }
    }

    if (settingsOpen) {
        LxAlertDialog(
            onDismissRequest = { settingsOpen = false },
            title = { Text("漫游设置") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SettingRow(
                        title = "提前补充推荐",
                        summary = "快播完时自动拉下一批，避免中途断流",
                        checked = state.settings.preload,
                        onChange = { controller.updateSettings(state.settings.copy(preload = it)) }
                    )
                    SettingRow(
                        title = "结束时恢复原队列",
                        summary = if (state.settings.restoreQueue) "结束后回到之前的队列与进度，保持暂停"
                        else "结束后保留当前歌曲与队列",
                        checked = state.settings.restoreQueue,
                        onChange = { controller.updateSettings(state.settings.copy(restoreQueue = it)) }
                    )
                }
            },
            confirmButton = {
                LxTextButton(onClick = { settingsOpen = false }) { Text("返回模式选择") }
            }
        )
    }
}

@Composable
/** 底部动作区：登录 / 开始漫游 / 切换 / 重试 / 结束。弹窗里常驻在底部，播放器页里跟在内容后面。 */
fun PersonalRoamingActions(
    controller: PersonalRoamingController,
    isLoggedIn: Boolean,
    onLogin: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = Color.Unspecified,
    onAccent: Color = Color.Unspecified,
    onDark: Boolean = false,
    groupBg: Color = Color.Unspecified
) {
    val state by controller.state.collectAsState()
    val colors = LxTheme.colors
    val container = if (accent == Color.Unspecified) colors.accent else accent
    val content = if (onAccent == Color.Unspecified) colors.onAccent else onAccent
    val secondaryBg = if (groupBg == Color.Unspecified) colors.surfaceElevated else groupBg
    val titleColor = if (onDark) Color.White else colors.textPrimary
    val subColor = if (onDark) Color.White.copy(alpha = .62f) else colors.textSecondary
    val errorColor = if (onDark) Color(0xFFFF8A80) else colors.error

    val changed = state.choice.key != state.settings.selection
    val primaryLabel = when {
        state.loading -> "寻找中…"
        !state.active -> "开始漫游"
        changed -> "切换到${state.choice.title}"
        state.error != null -> "重试推荐"
        else -> "继续聆听"
    }
    val onPrimaryClick: () -> Unit = {
        if (!state.loading) {
            when {
                !state.active || changed -> controller.start(state.choice)
                state.error != null -> controller.retry()
                else -> onContinue()
            }
        }
    }

    if (!isLoggedIn) {
        LxButton(
            onClick = onLogin,
            modifier = modifier.fillMaxWidth().height(50.dp),
            shape = LxRadius.pill,
            colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content)
        ) {
            Text("登录网易云", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
        return
    }

    if (state.active) {
        Row(
            modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LxButton(
                onClick = { controller.stop() },
                modifier = Modifier.weight(1f).height(48.dp),
                shape = LxRadius.pill,
                colors = ButtonDefaults.buttonColors(
                    containerColor = secondaryBg,
                    contentColor = titleColor
                )
            ) {
                Text("结束漫游", fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
            }
            LxButton(
                onClick = onPrimaryClick,
                enabled = !state.loading,
                modifier = Modifier.weight(1f).height(48.dp),
                shape = LxRadius.pill,
                colors = if (onDark) {
                    ButtonDefaults.buttonColors(
                        containerColor = Color.White.copy(alpha = .14f),
                        contentColor = Color.White,
                        disabledContainerColor = Color.White.copy(alpha = .06f),
                        disabledContentColor = subColor
                    )
                } else {
                    ButtonDefaults.buttonColors(
                        containerColor = container,
                        contentColor = content,
                        disabledContainerColor = container.copy(alpha = .55f),
                        disabledContentColor = content.copy(alpha = .8f)
                    )
                }
            ) {
                if (state.loading) {
                    CircularProgressIndicator(
                        Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = if (onDark) Color.White else content
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    primaryLabel,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    } else {
        LxButton(
            onClick = onPrimaryClick,
            enabled = !state.loading,
            modifier = modifier.fillMaxWidth().height(50.dp),
            shape = LxRadius.pill,
            colors = if (onDark) {
                ButtonDefaults.buttonColors(
                    containerColor = Color.White.copy(alpha = .14f),
                    contentColor = Color.White,
                    disabledContainerColor = Color.White.copy(alpha = .06f),
                    disabledContentColor = subColor
                )
            } else {
                ButtonDefaults.buttonColors(
                    containerColor = container,
                    contentColor = content,
                    disabledContainerColor = container.copy(alpha = .55f),
                    disabledContentColor = content.copy(alpha = .8f)
                )
            }
        ) {
            if (state.loading) {
                CircularProgressIndicator(
                    Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = if (onDark) Color.White else content
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(primaryLabel, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun RoamingModeRow(
    choice: RoamingChoice,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    titleColor: Color,
    subColor: Color,
    selectedBg: Color
) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(selectedBg)
            .lxSelectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp)
    ) {
        Text(
            choice.title,
            fontSize = 16.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = titleColor
        )
        if (choice.subtitle.isNotBlank()) {
            Text(
                choice.subtitle,
                fontSize = 12.5.sp,
                color = subColor,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

@Composable
private fun SceneGrid(
    scenes: List<RoamingChoice>,
    selectedKey: String,
    enabled: Boolean,
    onSelect: (RoamingChoice) -> Unit,
    titleColor: Color,
    subColor: Color,
    accent: Color,
    selectedBg: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        scenes.chunked(4).forEach { group ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                group.forEach { scene ->
                    val selected = selectedKey == scene.key
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(LxRadius.lg)
                            .background(if (selected) selectedBg else Color.Transparent)
                            .lxSelectable(
                                selected = selected,
                                enabled = enabled,
                                role = Role.RadioButton,
                                onClick = { onSelect(scene) }
                            )
                            .padding(horizontal = 2.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (scene.iconUrl.isNotBlank()) {
                            AsyncImage(
                                model = scene.iconUrl,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                                colorFilter = ColorFilter.tint(if (selected) accent else subColor)
                            )
                        } else {
                            Icon(
                                imageVector = roamingSceneIcon(scene.code),
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                                tint = if (selected) accent else subColor
                            )
                        }
                        Text(
                            scene.title,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = if (selected) accent else titleColor.copy(alpha = .92f)
                        )
                    }
                }
                repeat(4 - group.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun SettingRow(
    title: String,
    summary: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp)
            Text(summary, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LxSwitch(checked = checked, onCheckedChange = onChange)
    }
}

/** 场景码 → 单色图标（对齐参考项目的单色 SVG 画风） */
@Composable
internal fun roamingSceneIcon(code: String) = when (code) {
    // 网易云场景
    "EXERCISE" -> LxIcons.FitnessCenter
    "FOCUS" -> LxIcons.CenterFocusStrong
    "NIGHT_EMO" -> LxIcons.DarkMode
    "SLEEP_HELP" -> LxIcons.Bedtime
    "RELAX" -> LxIcons.Spa
    "COMMUTE" -> LxIcons.DirectionsCar
    "CHEERFUL" -> LxIcons.Celebration
    "LYRICAL" -> LxIcons.Edit
    "CURE" -> LxIcons.Healing
    "SWEET" -> LxIcons.Favorite
    "RHYTHM_BLUES" -> LxIcons.MusicNote
    "RAINY" -> LxIcons.Umbrella
    "GAMES" -> LxIcons.SportsEsports
    "RAP" -> LxIcons.Mic
    "K_POP" -> LxIcons.Stars
    "ORIGINAL_MUSICAL" -> LxIcons.AutoAwesome
    "ELECTRONIC" -> LxIcons.Headphones
    "TAKE_SHOWER" -> LxIcons.Bathtub
    "COFFEE_SHOP" -> LxIcons.LocalCafe
    "ROCK", "PUNK" -> LxIcons.Bolt
    "INSPIRATIONAL" -> LxIcons.TrendingUp
    "CHINESE", "ENGLISH", "YUEYU", "JAPANESE", "FRANCH" -> LxIcons.Language
    "MANYAO" -> LxIcons.GraphicEq
    "JINGDIAN" -> LxIcons.Album
    "LIGHT" -> LxIcons.Waves
    "GUOFENG" -> LxIcons.MenuBook
    "FOLK" -> LxIcons.QueueMusic
    "ACG" -> LxIcons.EmojiEmotions
    "GUDIAN", "JAZZ" -> LxIcons.MusicNote
    "GLOBAL" -> LxIcons.Public
    "BLUE" -> LxIcons.ColorLens
    "DANCE" -> LxIcons.DirectionsRun
    "LATIN" -> LxIcons.LocalFireDepartment
    "COUNTRY" -> LxIcons.Landscape
    "MUSICAL" -> LxIcons.Theaters
    "YINGSHI" -> LxIcons.Movie
    // 酷狗场景（pfm_scene_list_new 的 poolId）
    "88104" -> LxIcons.LocalFireDepartment
    "87495" -> LxIcons.Language
    "112816" -> LxIcons.Headphones
    "87963" -> LxIcons.DirectionsCar
    "112815" -> LxIcons.DirectionsRun
    "112806" -> LxIcons.Bedtime
    "87641" -> LxIcons.GraphicEq
    "112817" -> LxIcons.Spa
    "98934" -> LxIcons.DarkMode
    "1001000" -> LxIcons.AutoAwesome
    else -> LxIcons.MusicNote
}
