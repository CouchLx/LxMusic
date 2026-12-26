package com.example.lxmusic.ui.roaming

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.lxmusic.data.roaming.PersonalRoamingController

/**
 * 播放器里的私人漫游整页（网易云 / 酷狗平台按当前平台传入的控制器出现）。
 *
 * 不铺自己的底色：侧页底就是播放器侧页那层深色，文字固定用白色系前景，
 * 不依赖播放器背景开关（否则浅色主题下会把深色文字画在深底上看不见）。
 * 进入这一页时歌名顶栏和底部进度/控制会收起，所以这里占满整屏。
 */
@Composable
fun PlayerRoamingPage(
    controller: PersonalRoamingController,
    isLoggedIn: Boolean,
    onLogin: () -> Unit,
    onBackToPlayer: () -> Unit,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER")
    tint: Color = Color.White,
    @Suppress("UNUSED_PARAMETER")
    tintVariant: Color = Color.White.copy(alpha = .62f)
) {
    // 用 LazyColumn 而不是 Column+verticalScroll：它和 HorizontalPager 的嵌套滚动配合正常，
    // 快速横滑不会被竖向滚动容器抢走（否则 pager 翻不回去）
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        // 右侧多留一段：滑出后右边缘会被缩小的播放器前景盖住约 8% 屏宽，再额外留出可视间距
        contentPadding = PaddingValues(start = 20.dp, end = 64.dp, top = 26.dp, bottom = 28.dp)
    ) {
        item {
            PersonalRoamingContent(
                controller = controller,
                isLoggedIn = isLoggedIn,
                onLogin = onLogin,
                onContinue = onBackToPlayer,
                embedded = true,
                onDark = true,
                tint = Color.White,
                tintVariant = Color.White.copy(alpha = .62f),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
