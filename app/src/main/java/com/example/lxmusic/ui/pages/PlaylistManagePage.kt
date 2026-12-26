package com.example.lxmusic.ui.pages
import com.example.lxmusic.ui.design.LxTextButton
import com.example.lxmusic.ui.design.LxButton

import com.example.lxmusic.ui.icons.LxIcons

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Lock
import com.example.lxmusic.ui.design.LxAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.lxmusic.KuGouApi
import com.example.lxmusic.NeteaseApi
import com.example.lxmusic.MusicDatabase
import com.example.lxmusic.NeteaseAuth
import com.example.lxmusic.data.netease.NeteaseLibrary
import com.example.lxmusic.data.qq.QqAuth
import com.example.lxmusic.data.qq.QqDirectClient
import com.example.lxmusic.data.qq.QqLibrary
import com.example.lxmusic.UserPlaylistItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import com.example.lxmusic.ui.theme.LxRadius
import com.example.lxmusic.ui.theme.LxSpacing

/** QQ「我喜欢」在管理页里的占位 id（负数，避免与真实歌单 id 冲突） */
private const val QQ_LIKED_LISTID = -1001L

/**
 * 在线歌单管理页（酷狗 / 网易云 / QQ 音乐共用，platform = "kg" / "wy" / "tx"）：
 * 1. 【长按拖动排序】：基于 sh.calvin.reorderable 实现平滑换位与阴影悬浮动效，实时保存本地自定义排序。
 * 2. 【现代卡片 UI】：精致圆角卡片、封面高清呈现、歌曲数与类型标签、丝滑选中动效。
 * 3. 【批量操作与保护】：底部悬浮批量删除栏、系统内置歌单（如「我喜欢」）标识保护、酷狗服务端异步同步与本地黑名单兜底。
 */
@Composable
fun PlaylistManagePage(
    onBack: () -> Unit,
    platform: String = "kg",
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val authPrefs = remember { context.getSharedPreferences("auth", android.content.Context.MODE_PRIVATE) }
    val minePrefs = remember { context.getSharedPreferences("mine_state", android.content.Context.MODE_PRIVATE) }
    val platformKey = when (platform) {
        "wy", "netease" -> "wy"
        "tx", "qq" -> "tx"
        else -> "kg"
    }
    val uid = authPrefs.getLong("userid", 0)
    val neteaseAuth = remember { if (platformKey == "wy") NeteaseAuth.load(context) else null }
    val neteaseUid = neteaseAuth?.uid ?: 0L
    val qqCred = remember { if (platformKey == "tx") QqAuth.load(context) else null }
    val qqUid = remember { if (platformKey == "tx") QqLibrary.currentUid(context) else "" }
    val orderKey = when (platformKey) {
        "wy" -> "netease_playlists_order_$neteaseUid"
        "tx" -> "qq_playlists_order_$qqUid"
        else -> "playlists_order_$uid"
    }
    val deletedKey = when (platformKey) {
        "wy" -> "deleted_netease_playlists_$neteaseUid"
        "tx" -> "deleted_qq_playlists_$qqUid"
        else -> null
    }

    fun readDeletedIds(): Set<Long> =
        minePrefs.getString(deletedKey, null)
            ?.split(",")?.mapNotNull { it.trim().toLongOrNull() }?.toSet() ?: emptySet()

    fun addDeletedId(id: Long) {
        val key = deletedKey ?: return
        if (id == 0L) return
        val ids = readDeletedIds().toMutableSet()
        if (ids.add(id)) minePrefs.edit().putString(key, ids.joinToString(",")).apply()
    }

    fun removeDeletedId(id: Long) {
        val key = deletedKey ?: return
        val ids = readDeletedIds().toMutableSet()
        if (ids.remove(id)) minePrefs.edit().putString(key, ids.joinToString(",")).apply()
    }

    var playlists by remember { mutableStateOf<List<UserPlaylistItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var selection by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val db = remember { MusicDatabase.getDatabase(context) }
    val collectionDao = remember { db.collectionDao() }
    var likedMirrorIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var officialList by remember { mutableStateOf<List<UserPlaylistItem>>(emptyList()) }
    // QQ 歌单外部 id（字符串）↔ 展示用数字 id
    var qqIdByListId by remember { mutableStateOf<Map<Long, String>>(emptyMap()) }

    fun load() {
        when (platformKey) {
            "wy" -> {
                val auth = neteaseAuth
                if (auth == null || !auth.loggedIn || auth.uid <= 0L) {
                    loading = false
                    error = "未登录网易云音乐"
                    return
                }
                scope.launch(Dispatchers.IO) {
                    try {
                        val resp = NeteaseApi.service.userPlaylists(
                            uid = auth.uid,
                            limit = 100,
                            offset = 0,
                            timestamp = System.currentTimeMillis(),
                        )
                        if (resp.code != 200) {
                            withContext(Dispatchers.Main) {
                                loading = false
                                error = "获取歌单失败（${resp.code}）"
                            }
                            return@launch
                        }
                        val rawAll = resp.playlist.orEmpty()
                        rawAll.forEach {
                            if (it.id > 0L) NeteaseLibrary.recordPlaylistRealCount(it.id, it.trackCount)
                        }
                        val blacklist = readDeletedIds()
                        val raw = rawAll.map { pl ->
                            // 我喜欢的音乐 / 收藏的别人歌单不可删除（标为系统条目）
                            val system = pl.specialType == 5 || pl.subscribed
                            UserPlaylistItem(
                                listid = pl.id,
                                listname = pl.name ?: "未命名歌单",
                                pic = pl.coverImgUrl,
                                songcount = pl.trackCount,
                                is_default = if (system) 1 else 0,
                            )
                        }.filter { it.listid !in blacklist }
                        blacklist.forEach { id ->
                            if (rawAll.none { it.id == id }) removeDeletedId(id)
                        }
                        val orderRaw = minePrefs.getString(orderKey, null)
                        val (stable, newOrder) = KuGouApi.stabilizePlaylistOrder(raw, orderRaw)
                        if (newOrder != orderRaw) minePrefs.edit().putString(orderKey, newOrder).apply()
                        withContext(Dispatchers.Main) {
                            officialList = rawAll.map {
                                UserPlaylistItem(
                                    listid = it.id,
                                    listname = it.name ?: "未命名歌单",
                                    pic = it.coverImgUrl,
                                    songcount = it.trackCount,
                                )
                            }
                            playlists = stable
                            loading = false
                            error = null
                        }
                    } catch (e: Exception) {
                        withContext(Dispatchers.Main) {
                            loading = false
                            error = "获取歌单失败: ${e.message}"
                        }
                    }
                }
            }
            "tx" -> {
                val cred = qqCred
                if (cred == null || !cred.valid) {
                    loading = false
                    error = "未登录 QQ 音乐"
                    return
                }
                scope.launch(Dispatchers.IO) {
                    try {
                        val list = QqDirectClient.userPlaylists(cred)
                        val likedTotal = runCatching {
                            QqLibrary.likedMids.value.size.takeIf { it > 0 }
                                ?: QqDirectClient.likedSongs(cred, 0, 1).total
                        }.getOrDefault(0)
                        val blacklist = readDeletedIds()
                        val idMap = HashMap<Long, String>()
                        val rawAll = ArrayList<UserPlaylistItem>()
                        // 「我喜欢」固定在最前（系统歌单不可删除）
                        rawAll += UserPlaylistItem(
                            listid = QQ_LIKED_LISTID,
                            listname = "我喜欢",
                            pic = null,
                            songcount = likedTotal,
                            is_default = 1,
                        )
                        list.forEach { pl ->
                            val lid = pl.id.toLongOrNull()
                                ?: ((pl.id.hashCode().toLong() and 0x7FFFFFFFL) or (1L shl 40))
                            idMap[lid] = pl.id
                            rawAll += UserPlaylistItem(
                                listid = lid,
                                listname = pl.name,
                                pic = pl.cover,
                                songcount = pl.songCount,
                                // QQ 只能删除自建歌单；收藏的别人歌单标为系统条目
                                is_default = if (pl.owned) 0 else 1,
                            )
                        }
                        val raw = rawAll.filter { it.listid !in blacklist }
                        blacklist.forEach { id ->
                            if (rawAll.none { it.listid == id }) removeDeletedId(id)
                        }
                        val orderRaw = minePrefs.getString(orderKey, null)
                        val (stable, newOrder) = KuGouApi.stabilizePlaylistOrder(raw, orderRaw)
                        if (newOrder != orderRaw) minePrefs.edit().putString(orderKey, newOrder).apply()
                        withContext(Dispatchers.Main) {
                            qqIdByListId = idMap
                            officialList = rawAll.filter { it.listid != QQ_LIKED_LISTID }
                            playlists = stable
                            loading = false
                            error = null
                        }
                    } catch (e: Exception) {
                        withContext(Dispatchers.Main) {
                            loading = false
                            error = "获取歌单失败: ${e.message}"
                        }
                    }
                }
            }
            else -> {
                scope.launch(Dispatchers.IO) {
                    try {
                        val resp = KuGouApi.service.getUserPlaylist(KuGouApi.token, KuGouApi.userid.toLongOrNull() ?: 0L)
                        val orderRaw = minePrefs.getString("playlists_order_$uid", null)
                        val blacklist = KuGouApi.readDeletedPlaylistIds(minePrefs, uid)
                        val raw = resp.data?.list.orEmpty()
                        val list = raw.filter { it.listid !in blacklist }
                        blacklist.forEach { id ->
                            if (raw.none { it.listid == id }) KuGouApi.removeDeletedPlaylistId(minePrefs, uid, id)
                        }
                        val mirror = collectionDao.getAllLikedPlaylists().map {
                            UserPlaylistItem(
                                listid = -it.id,
                                listname = it.name,
                                pic = it.coverUrl,
                                global_collection_id = it.gid,
                                songcount = it.songcount
                            )
                        }
                        val (stable, newOrder) = KuGouApi.stabilizePlaylistOrder(list, orderRaw)
                        if (newOrder != orderRaw) minePrefs.edit().putString("playlists_order_$uid", newOrder).apply()
                        val (grouped, mirrorIds) = KuGouApi.groupPlaylists(stable, mirror, uid, "我喜欢")
                        withContext(Dispatchers.Main) {
                            officialList = list
                            likedMirrorIds = mirrorIds
                            playlists = grouped
                            loading = false
                            error = null
                        }
                    } catch (e: Exception) {
                        withContext(Dispatchers.Main) {
                            loading = false
                            error = "获取歌单失败: ${e.message}"
                        }
                    }
                }
            }
        }
    }

    fun saveOrder(list: List<UserPlaylistItem>) {
        minePrefs.edit().putString(orderKey, KuGouApi.encodePlaylistOrder(list)).apply()
    }

    fun isProtected(pl: UserPlaylistItem): Boolean =
        platformKey != "kg" && pl.is_default > 0

    fun toggle(id: Long) {
        if (platformKey != "kg") {
            val item = playlists.firstOrNull { it.listid == id }
            if (item != null && isProtected(item)) {
                Toast.makeText(context, "系统/收藏歌单不可删除", Toast.LENGTH_SHORT).show()
                return
            }
        }
        selection = if (id in selection) selection - id else selection + id
    }

    fun deleteSelected() {
        if (selection.isEmpty()) return
        deleting = true
        scope.launch(Dispatchers.IO) {
            var okCount = 0
            var failCount = 0
            val removedIds = selection.toMutableSet()
            when (platformKey) {
                "wy" -> {
                    selection.forEach { id ->
                        val item = playlists.firstOrNull { it.listid == id } ?: return@forEach
                        if (item.is_default > 0) return@forEach
                        // 本地先隐藏（黑名单），即使服务端接口失败也不会回弹
                        addDeletedId(id)
                        val resp = runCatching {
                            NeteaseApi.service.deletePlaylist(id.toString(), System.currentTimeMillis())
                        }.getOrNull()
                        if (resp != null && resp.code == 200) {
                            okCount++
                        } else {
                            failCount++
                            okCount++
                        }
                    }
                }
                "tx" -> {
                    val cred = qqCred
                    selection.forEach { id ->
                        val item = playlists.firstOrNull { it.listid == id } ?: return@forEach
                        if (item.is_default > 0) return@forEach
                        val extId = qqIdByListId[id]
                        addDeletedId(id)
                        if (cred != null && extId != null) {
                            val res = runCatching { QqDirectClient.deletePlaylist(cred, extId) }
                            if (res.isSuccess) okCount++ else {
                                failCount++
                                okCount++
                            }
                        } else {
                            okCount++
                        }
                    }
                }
                else -> {
                    selection.forEach { id ->
                        val item = playlists.firstOrNull { it.listid == id } ?: return@forEach
                        if (id in likedMirrorIds) {
                            collectionDao.deleteLikedPlaylistById(-id)
                            val officialSame = officialList.firstOrNull { it.listname == item.listname && it.listid != id }
                            if (officialSame != null) {
                                removedIds.add(officialSame.listid)
                                KuGouApi.addDeletedPlaylistId(minePrefs, uid, officialSame.listid)
                                if (!KuGouApi.deleteKuGouPlaylist(officialSame.listid)) failCount++
                            }
                            okCount++
                        } else if (item.is_default > 0) {
                            KuGouApi.addDeletedPlaylistId(minePrefs, uid, id)
                            okCount++
                        } else {
                            KuGouApi.addDeletedPlaylistId(minePrefs, uid, id)
                            if (KuGouApi.deleteKuGouPlaylist(id)) okCount++ else {
                                failCount++
                                okCount++
                            }
                        }
                    }
                }
            }
            withContext(Dispatchers.Main) {
                playlists = playlists.filter { it.listid !in removedIds }
                saveOrder(playlists)
                when (platformKey) {
                    "wy" -> minePrefs.edit()
                        .remove("netease_playlists_json")
                        .remove("netease_playlists_json_uid")
                        .apply()
                    "kg" -> minePrefs.edit()
                        .remove("playlists_json")
                        .remove("playlists_json_uid")
                        .apply()
                    else -> {}
                }
                Toast.makeText(
                    context,
                    if (failCount == 0) "已删除 $okCount 个歌单"
                    else "已删除 $okCount 个歌单（服务端同步失败 $failCount 个，本地已隐藏）",
                    Toast.LENGTH_SHORT
                ).show()
                deleting = false
                selection = emptySet()
            }
        }
    }

    LaunchedEffect(Unit) { load() }

    val manageListState = rememberLazyListState()
    val reorderableState = rememberReorderableLazyListState(
        lazyListState = manageListState,
        onMove = { from, to ->
            val fromId = from.key as? Long ?: return@rememberReorderableLazyListState
            val toId = to.key as? Long ?: return@rememberReorderableLazyListState
            val fromIdx = playlists.indexOfFirst { it.listid == fromId }
            val toIdx = playlists.indexOfFirst { it.listid == toId }
            if (fromIdx >= 0 && toIdx >= 0 && fromIdx != toIdx) {
                val newList = playlists.toMutableList().apply { add(toIdx, removeAt(fromIdx)) }
                playlists = newList
                saveOrder(newList)
            }
        }
    )

    val selectableIds = remember(playlists, platformKey) {
        if (platformKey == "kg") playlists.map { it.listid }.toSet()
        else playlists.filter { it.is_default <= 0 }.map { it.listid }.toSet()
    }
    val allSelected = selectableIds.isNotEmpty() && selection.containsAll(selectableIds)

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 顶部操作栏：透明无卡片底
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .clip(LxRadius.pill)
                        .clickable {
                            selection = if (allSelected) emptySet() else selectableIds
                        }
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(
                                if (allSelected) MaterialTheme.colorScheme.primary
                                else Color.Transparent
                            )
                            .border(
                                1.5.dp,
                                if (allSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (allSelected) {
                            Icon(
                                imageVector = LxIcons.Check,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (selection.isEmpty()) "全选" else "已选 ${selection.size} 项",
                        style = com.example.lxmusic.ui.design.LxTheme.type.meta,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Spacer(Modifier.weight(1f))

                LxTextButton(onClick = onBack) {
                    Text("完成", fontWeight = FontWeight.SemiBold)
                }
            }

            Text(
                text = "共 ${playlists.size} 个歌单 · 长按拖动排序",
                style = com.example.lxmusic.ui.design.LxTheme.type.meta,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
            )

            when {
                loading -> {
                    Box(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularWavyProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
                error != null -> {
                    Box(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = error!!,
                            modifier = Modifier.padding(LxSpacing.l),
                            color = MaterialTheme.colorScheme.error,
                            style = com.example.lxmusic.ui.design.LxTheme.type.body,
                        )
                    }
                }
                playlists.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = LxIcons.LibraryMusic,
                                contentDescription = null,
                                modifier = Modifier.size(52.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "暂无歌单",
                                style = com.example.lxmusic.ui.design.LxTheme.type.headline,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        state = manageListState,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        items(playlists.size, key = { playlists[it].listid }) { index ->
                            val pl = playlists[index]
                            val selected = pl.listid in selection
                            val isMirror = pl.listid in likedMirrorIds
                            val isDefault = pl.is_default > 0 || pl.listname == "我喜欢" || pl.listname == "默认收藏"
                            val realCount = when (platformKey) {
                                "kg" -> if (isMirror) pl.songcount else (KuGouApi.playlistRealCount(pl.listid) ?: pl.songcount)
                                "wy" -> NeteaseLibrary.playlistRealCount(pl.listid) ?: pl.songcount
                                else -> pl.songcount
                            }

                            ReorderableItem(state = reorderableState, key = pl.listid) { isDragging ->
                                val elevation by animateDpAsState(
                                    targetValue = if (isDragging) 6.dp else 0.dp,
                                    label = "cardElevation",
                                )
                                val scale by animateFloatAsState(
                                    targetValue = if (isDragging) 1.02f else 1.0f,
                                    label = "cardScale",
                                )
                                val rowShape = LxRadius.md
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .scale(scale)
                                        .then(
                                            if (isDragging) Modifier.shadow(elevation, rowShape, clip = false)
                                            else Modifier
                                        )
                                        .clip(rowShape)
                                        .background(
                                            if (selected) com.example.lxmusic.ui.design.LxTheme.colors.accentSoft
                                            else Color.Transparent
                                        )
                                        .longPressDraggableHandle(onDragStarted = {}, onDragStopped = {})
                                        .clickable { toggle(pl.listid) }
                                        .padding(horizontal = 6.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (selected) MaterialTheme.colorScheme.primary
                                                else Color.Transparent
                                            )
                                            .border(
                                                1.5.dp,
                                                if (selected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                                CircleShape,
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (selected) {
                                            Icon(
                                                imageVector = LxIcons.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp),
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                            )
                                        }
                                    }

                                    Spacer(Modifier.width(10.dp))

                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(com.example.lxmusic.ui.design.LxTheme.colors.surfaceMuted),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        val coverUrl = pl.pic?.replace("{size}", "400")?.replace("http://", "https://")
                                        if (!coverUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = coverUrl,
                                                contentDescription = null,
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Crop,
                                            )
                                        } else {
                                            Icon(
                                                if (pl.listname == "我喜欢") LxIcons.Favorite else LxIcons.LibraryMusic,
                                                contentDescription = null,
                                                modifier = Modifier.size(24.dp),
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }

                                    Spacer(Modifier.width(12.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = pl.listname ?: "歌单",
                                                style = com.example.lxmusic.ui.design.LxTheme.type.headline,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            if (isDefault) {
                                                Spacer(Modifier.width(6.dp))
                                                Surface(
                                                    shape = LxRadius.pill,
                                                    color = com.example.lxmusic.ui.design.LxTheme.colors.accentSoft,
                                                ) {
                                                    Text(
                                                        text = if (platformKey != "kg" &&
                                                            pl.listname != "我喜欢" &&
                                                            pl.listname != "默认收藏"
                                                        ) "收藏" else "系统",
                                                        style = com.example.lxmusic.ui.design.LxTheme.type.label,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                                    )
                                                }
                                            } else if (isMirror) {
                                                Spacer(Modifier.width(6.dp))
                                                Surface(
                                                    shape = LxRadius.pill,
                                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                                                ) {
                                                    Text(
                                                        text = "已收藏",
                                                        style = com.example.lxmusic.ui.design.LxTheme.type.label,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(Modifier.height(2.dp))

                                        Text(
                                            text = if (isMirror && realCount <= 0) "已收藏歌单" else "$realCount 首歌曲",
                                            style = com.example.lxmusic.ui.design.LxTheme.type.meta,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }

                                    Spacer(Modifier.width(8.dp))

                                    Box(
                                        modifier = Modifier.padding(6.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = LxIcons.DragHandle,
                                            contentDescription = "拖动排序",
                                            modifier = Modifier.size(22.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 底部悬浮批量删除栏（单块玻璃卡）
        AnimatedVisibility(
            visible = selection.isNotEmpty(),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(LxSpacing.l),
        ) {
            com.example.lxmusic.ui.theme.LxGlassCard(
                shape = LxRadius.xxl,
                modifier = Modifier.fillMaxWidth(),
                material = com.example.lxmusic.ui.effect.LiquidGlassTokens.cardMaterial,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "已选 ${selection.size} 项",
                        style = com.example.lxmusic.ui.design.LxTheme.type.meta,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    LxTextButton(onClick = { selection = emptySet() }) { Text("取消") }
                    Spacer(Modifier.width(8.dp))
                    LxButton(
                        onClick = { showDeleteDialog = true },
                        enabled = !deleting,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        shape = LxRadius.lg,
                    ) {
                        Icon(LxIcons.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (deleting) "删除中…" else "删除")
                    }
                }
            }
        }
    }

    // 删除确认对话框
    if (showDeleteDialog) {
        LxAlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("删除歌单") },
            text = {
                Text(
                    "确定删除选中的 ${selection.size} 个歌单吗？\n" +
                    "• 自建歌单将被彻底删除；\n" +
                    "• 系统/收藏的歌单不可删除；\n" +
                    "• 若服务端同步受阻，本地将先隐藏。"
                )
            },
            confirmButton = {
                LxTextButton(onClick = {
                    showDeleteDialog = false
                    deleteSelected()
                }) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                LxTextButton(onClick = { showDeleteDialog = false }) { Text("取消") }
            }
        )
    }
}
