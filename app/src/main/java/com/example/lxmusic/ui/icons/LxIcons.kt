package com.example.lxmusic.ui.icons

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.lxmusic.ui.theme.LxSkin
import com.example.lxmusic.ui.theme.LocalLxChrome

/**
 * 皮肤感知图标。
 *
 * 原生主题：Material Icons Filled（与 Material3 默认一致，实心、稳重）。
 * 现代化主题：Material Icons Outlined（线性、轻量、接近 ChatGPT / Claude / Linear 的图标语言）。
 *
 * 页面里统一写 `LxIcons.XXX`，不要直接写 `Icons.Default.XXX` / `Icons.Rounded.XXX`，
 * 这样两套皮肤的图标语族才能真正拉开差距（之前 348 处全是 Default，现代化和原生图标完全一样）。
 */
object LxIcons {

    @Composable
    private fun pick(native: ImageVector, modern: ImageVector): ImageVector =
        if (LocalLxChrome.current.skin == LxSkin.Modern) modern else native

    val Add: ImageVector
        @Composable get() = pick(Icons.Filled.Add, Icons.Outlined.Add)

    val Album: ImageVector
        @Composable get() = pick(Icons.Filled.Album, Icons.Outlined.Album)

    val Animation: ImageVector
        @Composable get() = pick(Icons.Filled.Animation, Icons.Outlined.Animation)

    val Apps: ImageVector
        @Composable get() = pick(Icons.Filled.Apps, Icons.Outlined.Apps)

    val ArrowBack: ImageVector
        @Composable get() = pick(Icons.AutoMirrored.Filled.ArrowBack, Icons.AutoMirrored.Outlined.ArrowBack)

    val ArrowDropDown: ImageVector
        @Composable get() = pick(Icons.Filled.ArrowDropDown, Icons.Outlined.ArrowDropDown)

    val ArrowForward: ImageVector
        @Composable get() = pick(Icons.Filled.ArrowForward, Icons.Outlined.ArrowForward)

    val AutoAwesome: ImageVector
        @Composable get() = pick(Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome)

    val Backup: ImageVector
        @Composable get() = pick(Icons.Filled.Backup, Icons.Outlined.Backup)

    val Bathtub: ImageVector
        @Composable get() = pick(Icons.Filled.Bathtub, Icons.Outlined.Bathtub)

    val Bedtime: ImageVector
        @Composable get() = pick(Icons.Filled.Bedtime, Icons.Outlined.Bedtime)

    val Block: ImageVector
        @Composable get() = pick(Icons.Filled.Block, Icons.Outlined.Block)

    val Bolt: ImageVector
        @Composable get() = pick(Icons.Filled.Bolt, Icons.Outlined.Bolt)

    val BookmarkAdd: ImageVector
        @Composable get() = pick(Icons.Filled.BookmarkAdd, Icons.Outlined.BookmarkAdd)

    val Casino: ImageVector
        @Composable get() = pick(Icons.Filled.Casino, Icons.Outlined.Casino)

    val Celebration: ImageVector
        @Composable get() = pick(Icons.Filled.Celebration, Icons.Outlined.Celebration)

    val CenterFocusStrong: ImageVector
        @Composable get() = pick(Icons.Filled.CenterFocusStrong, Icons.Outlined.CenterFocusStrong)

    val Check: ImageVector
        @Composable get() = pick(Icons.Filled.Check, Icons.Outlined.Check)

    val Checklist: ImageVector
        @Composable get() = pick(Icons.Filled.Checklist, Icons.Outlined.Checklist)

    val ChevronRight: ImageVector
        @Composable get() = pick(Icons.Filled.ChevronRight, Icons.Outlined.ChevronRight)

    val Clear: ImageVector
        @Composable get() = pick(Icons.Filled.Clear, Icons.Outlined.Clear)

    val Close: ImageVector
        @Composable get() = pick(Icons.Filled.Close, Icons.Outlined.Close)

    val Cloud: ImageVector
        @Composable get() = pick(Icons.Filled.Cloud, Icons.Outlined.Cloud)

    val Code: ImageVector
        @Composable get() = pick(Icons.Filled.Code, Icons.Outlined.Code)

    val ColorLens: ImageVector
        @Composable get() = pick(Icons.Filled.ColorLens, Icons.Outlined.ColorLens)

    val ContentCopy: ImageVector
        @Composable get() = pick(Icons.Filled.ContentCopy, Icons.Outlined.ContentCopy)

    val ContentPaste: ImageVector
        @Composable get() = pick(Icons.Filled.ContentPaste, Icons.Outlined.ContentPaste)

    val Create: ImageVector
        @Composable get() = pick(Icons.Filled.Create, Icons.Outlined.Create)

    val DarkMode: ImageVector
        @Composable get() = pick(Icons.Filled.DarkMode, Icons.Outlined.DarkMode)

    val Delete: ImageVector
        @Composable get() = pick(Icons.Filled.Delete, Icons.Outlined.Delete)

    val DeleteForever: ImageVector
        @Composable get() = pick(Icons.Filled.DeleteForever, Icons.Outlined.DeleteForever)

    val DirectionsCar: ImageVector
        @Composable get() = pick(Icons.Filled.DirectionsCar, Icons.Outlined.DirectionsCar)

    val DirectionsRun: ImageVector
        @Composable get() = pick(Icons.Filled.DirectionsRun, Icons.Outlined.DirectionsRun)

    val Download: ImageVector
        @Composable get() = pick(Icons.Filled.Download, Icons.Outlined.Download)

    val DragHandle: ImageVector
        @Composable get() = pick(Icons.Filled.DragHandle, Icons.Outlined.DragHandle)

    val DriveFileRenameOutline: ImageVector
        @Composable get() = pick(Icons.Filled.DriveFileRenameOutline, Icons.Outlined.DriveFileRenameOutline)

    val Edit: ImageVector
        @Composable get() = pick(Icons.Filled.Edit, Icons.Outlined.Edit)

    val EmojiEmotions: ImageVector
        @Composable get() = pick(Icons.Filled.EmojiEmotions, Icons.Outlined.EmojiEmotions)

    val Equalizer: ImageVector
        @Composable get() = pick(Icons.Filled.Equalizer, Icons.Outlined.Equalizer)

    val ExpandLess: ImageVector
        @Composable get() = pick(Icons.Filled.ExpandLess, Icons.Outlined.ExpandLess)

    val ExpandMore: ImageVector
        @Composable get() = pick(Icons.Filled.ExpandMore, Icons.Outlined.ExpandMore)

    val Favorite: ImageVector
        @Composable get() = pick(Icons.Filled.Favorite, Icons.Outlined.Favorite)

    val FavoriteBorder: ImageVector
        @Composable get() = pick(Icons.Filled.FavoriteBorder, Icons.Outlined.FavoriteBorder)

    val FileDownload: ImageVector
        @Composable get() = pick(Icons.Filled.FileDownload, Icons.Outlined.FileDownload)

    val FileUpload: ImageVector
        @Composable get() = pick(Icons.Filled.FileUpload, Icons.Outlined.FileUpload)

    val FilterList: ImageVector
        @Composable get() = pick(Icons.Filled.FilterList, Icons.Outlined.FilterList)

    val FitnessCenter: ImageVector
        @Composable get() = pick(Icons.Filled.FitnessCenter, Icons.Outlined.FitnessCenter)

    val Folder: ImageVector
        @Composable get() = pick(Icons.Filled.Folder, Icons.Outlined.Folder)

    val GraphicEq: ImageVector
        @Composable get() = pick(Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq)

    val GridView: ImageVector
        @Composable get() = pick(Icons.Filled.GridView, Icons.Outlined.GridView)

    val Group: ImageVector
        @Composable get() = pick(Icons.Filled.Group, Icons.Outlined.Group)

    val Headphones: ImageVector
        @Composable get() = pick(Icons.Filled.Headphones, Icons.Outlined.Headphones)

    val Headset: ImageVector
        @Composable get() = pick(Icons.Filled.Headset, Icons.Outlined.Headset)

    val Healing: ImageVector
        @Composable get() = pick(Icons.Filled.Healing, Icons.Outlined.Healing)

    val Image: ImageVector
        @Composable get() = pick(Icons.Filled.Image, Icons.Outlined.Image)

    val Info: ImageVector
        @Composable get() = pick(Icons.Filled.Info, Icons.Outlined.Info)

    val KeyboardArrowRight: ImageVector
        @Composable get() = pick(Icons.AutoMirrored.Filled.KeyboardArrowRight, Icons.AutoMirrored.Outlined.KeyboardArrowRight)

    val KeyboardArrowUp: ImageVector
        @Composable get() = pick(Icons.Filled.KeyboardArrowUp, Icons.Outlined.KeyboardArrowUp)

    val Landscape: ImageVector
        @Composable get() = pick(Icons.Filled.Landscape, Icons.Outlined.Landscape)

    val Language: ImageVector
        @Composable get() = pick(Icons.Filled.Language, Icons.Outlined.Language)

    val Leaderboard: ImageVector
        @Composable get() = pick(Icons.Filled.Leaderboard, Icons.Outlined.Leaderboard)

    val LibraryMusic: ImageVector
        @Composable get() = pick(Icons.Filled.LibraryMusic, Icons.Outlined.LibraryMusic)

    val LightMode: ImageVector
        @Composable get() = pick(Icons.Filled.LightMode, Icons.Outlined.LightMode)

    val List: ImageVector
        @Composable get() = pick(Icons.Filled.List, Icons.Outlined.List)

    val LocalCafe: ImageVector
        @Composable get() = pick(Icons.Filled.LocalCafe, Icons.Outlined.LocalCafe)

    val LocalFireDepartment: ImageVector
        @Composable get() = pick(Icons.Filled.LocalFireDepartment, Icons.Outlined.LocalFireDepartment)

    val Lock: ImageVector
        @Composable get() = pick(Icons.Filled.Lock, Icons.Outlined.Lock)

    val Menu: ImageVector
        @Composable get() = pick(Icons.Filled.Menu, Icons.Outlined.Menu)

    val MenuBook: ImageVector
        @Composable get() = pick(Icons.Filled.MenuBook, Icons.Outlined.MenuBook)

    val Mic: ImageVector
        @Composable get() = pick(Icons.Filled.Mic, Icons.Outlined.Mic)

    val MoreVert: ImageVector
        @Composable get() = pick(Icons.Filled.MoreVert, Icons.Outlined.MoreVert)

    val Movie: ImageVector
        @Composable get() = pick(Icons.Filled.Movie, Icons.Outlined.Movie)

    val MusicNote: ImageVector
        @Composable get() = pick(Icons.Filled.MusicNote, Icons.Outlined.MusicNote)

    val MusicOff: ImageVector
        @Composable get() = pick(Icons.Filled.MusicOff, Icons.Outlined.MusicOff)

    val MyLocation: ImageVector
        @Composable get() = pick(Icons.Filled.MyLocation, Icons.Outlined.MyLocation)

    val Opacity: ImageVector
        @Composable get() = pick(Icons.Filled.Opacity, Icons.Outlined.Opacity)

    val BlurOn: ImageVector
        @Composable get() = pick(Icons.Filled.BlurOn, Icons.Outlined.BlurOn)

    val OpenInBrowser: ImageVector
        @Composable get() = pick(Icons.Filled.OpenInBrowser, Icons.Outlined.OpenInBrowser)

    val Palette: ImageVector
        @Composable get() = pick(Icons.Filled.Palette, Icons.Outlined.Palette)

    val Pause: ImageVector
        @Composable get() = pick(Icons.Filled.Pause, Icons.Outlined.Pause)

    val Person: ImageVector
        @Composable get() = pick(Icons.Filled.Person, Icons.Outlined.Person)

    val PlayArrow: ImageVector
        @Composable get() = pick(Icons.Filled.PlayArrow, Icons.Outlined.PlayArrow)

    val PlaylistPlay: ImageVector
        @Composable get() = pick(Icons.AutoMirrored.Filled.PlaylistPlay, Icons.AutoMirrored.Outlined.PlaylistPlay)

    val Public: ImageVector
        @Composable get() = pick(Icons.Filled.Public, Icons.Outlined.Public)

    val Queue: ImageVector
        @Composable get() = pick(Icons.Filled.Queue, Icons.Outlined.Queue)

    val QueueMusic: ImageVector
        @Composable get() = pick(Icons.AutoMirrored.Filled.QueueMusic, Icons.AutoMirrored.Outlined.QueueMusic)

    val Refresh: ImageVector
        @Composable get() = pick(Icons.Filled.Refresh, Icons.Outlined.Refresh)

    val Repeat: ImageVector
        @Composable get() = pick(Icons.Filled.Repeat, Icons.Outlined.Repeat)

    val RepeatOne: ImageVector
        @Composable get() = pick(Icons.Filled.RepeatOne, Icons.Outlined.RepeatOne)

    val RestartAlt: ImageVector
        @Composable get() = pick(Icons.Filled.RestartAlt, Icons.Outlined.RestartAlt)

    val Search: ImageVector
        @Composable get() = pick(Icons.Filled.Search, Icons.Outlined.Search)

    val Share: ImageVector
        @Composable get() = pick(Icons.Filled.Share, Icons.Outlined.Share)

    val Settings: ImageVector
        @Composable get() = pick(Icons.Filled.Settings, Icons.Outlined.Settings)

    val SettingsInputComponent: ImageVector
        @Composable get() = pick(Icons.Filled.SettingsInputComponent, Icons.Outlined.SettingsInputComponent)

    val Shuffle: ImageVector
        @Composable get() = pick(Icons.Filled.Shuffle, Icons.Outlined.Shuffle)

    val SkipNext: ImageVector
        @Composable get() = pick(Icons.Filled.SkipNext, Icons.Outlined.SkipNext)

    val SkipPrevious: ImageVector
        @Composable get() = pick(Icons.Filled.SkipPrevious, Icons.Outlined.SkipPrevious)

    val Sort: ImageVector
        @Composable get() = pick(Icons.Filled.Sort, Icons.Outlined.Sort)

    val Spa: ImageVector
        @Composable get() = pick(Icons.Filled.Spa, Icons.Outlined.Spa)

    val Speed: ImageVector
        @Composable get() = pick(Icons.Filled.Speed, Icons.Outlined.Speed)

    val SportsEsports: ImageVector
        @Composable get() = pick(Icons.Filled.SportsEsports, Icons.Outlined.SportsEsports)

    val Stars: ImageVector
        @Composable get() = pick(Icons.Filled.Stars, Icons.Outlined.Stars)

    val Storage: ImageVector
        @Composable get() = pick(Icons.Filled.Storage, Icons.Outlined.Storage)

    val Storefront: ImageVector
        @Composable get() = pick(Icons.Filled.Storefront, Icons.Outlined.Storefront)

    val SurroundSound: ImageVector
        @Composable get() = pick(Icons.Filled.SurroundSound, Icons.Outlined.SurroundSound)

    val SwapHoriz: ImageVector
        @Composable get() = pick(Icons.Filled.SwapHoriz, Icons.Outlined.SwapHoriz)

    val SystemUpdate: ImageVector
        @Composable get() = pick(Icons.Filled.SystemUpdate, Icons.Outlined.SystemUpdate)

    val Theaters: ImageVector
        @Composable get() = pick(Icons.Filled.Theaters, Icons.Outlined.Theaters)

    val Timer: ImageVector
        @Composable get() = pick(Icons.Filled.Timer, Icons.Outlined.Timer)

    val TouchApp: ImageVector
        @Composable get() = pick(Icons.Filled.TouchApp, Icons.Outlined.TouchApp)

    val TrendingUp: ImageVector
        @Composable get() = pick(Icons.AutoMirrored.Filled.TrendingUp, Icons.AutoMirrored.Outlined.TrendingUp)

    val Tune: ImageVector
        @Composable get() = pick(Icons.Filled.Tune, Icons.Outlined.Tune)

    val Umbrella: ImageVector
        @Composable get() = pick(Icons.Filled.Umbrella, Icons.Outlined.Umbrella)

    val Usb: ImageVector
        @Composable get() = pick(Icons.Filled.Usb, Icons.Outlined.Usb)

    val ViewAgenda: ImageVector
        @Composable get() = pick(Icons.Filled.ViewAgenda, Icons.Outlined.ViewAgenda)

    val VolumeDown: ImageVector
        @Composable get() = pick(Icons.Filled.VolumeDown, Icons.Outlined.VolumeDown)

    val VolumeMute: ImageVector
        @Composable get() = pick(Icons.Filled.VolumeMute, Icons.Outlined.VolumeMute)

    val VolumeUp: ImageVector
        @Composable get() = pick(Icons.Filled.VolumeUp, Icons.Outlined.VolumeUp)

    val Wallpaper: ImageVector
        @Composable get() = pick(Icons.Filled.Wallpaper, Icons.Outlined.Wallpaper)

    val WaterDrop: ImageVector
        @Composable get() = pick(Icons.Filled.WaterDrop, Icons.Outlined.WaterDrop)

    val Window: ImageVector
        @Composable get() = pick(Icons.Filled.Window, Icons.Outlined.Window)

    val Waves: ImageVector
        @Composable get() = pick(Icons.Filled.Waves, Icons.Outlined.Waves)

    val Whatshot: ImageVector
        @Composable get() = pick(Icons.Filled.Whatshot, Icons.Outlined.Whatshot)

}
