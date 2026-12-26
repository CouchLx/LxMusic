package com.example.lxmusic.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 设置存储仓库：统一封装 settings SharedPreferences。
 * 每个属性读取时同步初始化，写入时自动持久化，供 Compose 直接订阅。
 */
class SettingsRepository(context: Context) {

    companion object {
        /**
         * 进程内单例。
         *
         * 以前每个调用点都 `SettingsRepository(context)` 新建一个实例：设置页写 A 实例的
         * Compose 状态，主题层读 B 实例的状态——于是"改了颜色不生效""切回原生还留着现代化的样式"。
         * 主题/颜色这类跨页状态必须只有一份，统一从这里取。
         */
        @Volatile
        private var shared: SettingsRepository? = null

        fun get(context: Context): SettingsRepository =
            shared ?: synchronized(this) {
                shared ?: SettingsRepository(context.applicationContext).also { shared = it }
            }
    }

    private val prefs: SharedPreferences =
        context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    // 液态玻璃的开关有独立存储（运行时的 liquidGlass 状态读的是这个文件，不是 settings），
    // 迁移时必须两处一起写，否则设置页显示"开"但实际不生效。
    private val liquidGlassPrefs: SharedPreferences =
        context.getSharedPreferences(LiquidGlassSettings.PREF_NAME, Context.MODE_PRIVATE)

    object Keys {
        const val THEME_MODE = "theme_mode"
        const val THEME_PACK_ID = "theme_pack_id"
        const val UI_MATERIAL = "ui_material"
        const val CHROME_MATERIAL = "chrome_material"
        const val DYNAMIC_COLOR = "dynamic_color"
        const val THEME_COLOR = "theme_color"
        const val FLOATING_BOTTOM_BAR = "floating_bottom_bar"
        // 纸面 / 纯平材质底栏的滑动指示器开关（玻璃材质自带折射指示器，不读这项）
        const val BOTTOM_BAR_INDICATOR = "bottom_bar_indicator"
        // 纸面 / 纯平指示器是否保留点击/长按放大形变（关闭后只滑动）
        const val BOTTOM_BAR_INDICATOR_SCALE = "bottom_bar_indicator_scale"
        const val BLUR_NAV_BAR = "blur_nav_bar"
        const val NAV_BAR_OPACITY = "nav_bar_opacity"
        const val PLAYER_BAR_OPACITY = "player_bar_opacity"
        const val FOLLOW_THEME_COLOR = "follow_theme_color"
        const val PLAYER_BAR_WHITE_BLEND = "player_bar_white_blend"
        const val FLOATING_BAR_OPACITY = "floating_bar_opacity"
        const val PLAYER_BG_OPACITY = "player_bg_opacity"
        const val PLAYER_BLUR = "player_blur"
        const val PLAYER_DYNAMIC_BG = "player_dynamic_bg"
        const val PLAYER_ROUND_ALBUM = "player_round_album"
        const val PLAYER_ROTATE = "player_rotate"
        const val PLAYER_VINYL_STYLE = "player_vinyl_style"
        const val PLAYER_VINYL_POINTER = "player_vinyl_pointer"
        const val PLAYER_VINYL_BASE = "player_vinyl_base"
        const val RECORD_SHELF_FULL_PREVIEW = "record_shelf_full_preview"
        const val RECORD_SHELF_PREVIEW_MODE = "record_shelf_preview_mode"
        const val PLAYER_BG_ENHANCE = "player_bg_enhance"
        const val PLAYER_HYPER_BG = "player_hyper_bg"
        const val PLAYER_FLUID_AMBIENT_BG = "player_fluid_ambient_bg"
        const val PLAYER_MESH_BG = "player_mesh_bg"
        // 频谱律动（Mesh）高级参数（对齐 MeiloX 的 6 个设置）
        const val PLAYER_MESH_FLOW_SPEED = "player_mesh_flow_speed"
        const val PLAYER_MESH_RENDER_SCALE = "player_mesh_render_scale"
        const val PLAYER_MESH_SENSITIVITY = "player_mesh_sensitivity"
        const val PLAYER_MESH_SUBDIVISION = "player_mesh_subdivision"
        const val PLAYER_MESH_STATIC_MODE = "player_mesh_static_mode"
        const val PLAYER_MESH_ANIMATION = "player_mesh_animation"
        const val PLAYER_WAVEFORM_SLIDER = "player_waveform_slider"
        // 逐字歌词动效：当前行逐字点亮（关闭=整行高亮，其余样式不变）
        const val PLAYER_LYRICS_WORD_EFFECT = "player_lyrics_word_effect"
        // MeiloX 风格液态动效歌词（与普通逐字排斥）
        const val PLAYER_MEILOX_LYRICS = "player_meilox_lyrics"
        const val PLAYER_LYRICS_SEEK_PREVIEW = "player_lyrics_seek_preview"
        // 动效设置（对齐 Neri：封面模糊背景 / 音频律动 / 歌词模糊）
        const val PLAYER_COVER_BLUR_BG = "player_cover_blur_bg"
        const val PLAYER_COVER_BLUR_AMOUNT = "player_cover_blur_amount"
        const val PLAYER_COVER_BLUR_DARKEN = "player_cover_blur_darken"
        const val PLAYER_AUDIO_REACTIVE = "player_audio_reactive"
        const val PLAYER_LYRIC_BLUR = "player_lyric_blur"
        const val PLAYER_LYRIC_BLUR_AMOUNT = "player_lyric_blur_amount"
        const val PLAYER_TAP_COVER_TO_LYRICS = "player_tap_cover_to_lyrics"
        const val PLAYER_SHOW_TOP_FAVORITE = "player_show_top_favorite"
        const val PLAYER_MINIMALIST_CONTROLS = "player_minimalist_controls"
        // 歌词显示（播放器菜单-歌词设置：字号/粗细/排版，持久化）
        // 歌词页（歌词卡）与封面卡（歌词预览条）两套独立，互不互通
        const val PLAYER_LYRIC_FONT_SIZE = "player_lyric_font_size"
        const val PLAYER_LYRIC_FONT_WEIGHT = "player_lyric_font_weight"
        const val PLAYER_LYRIC_ALIGNMENT = "player_lyric_alignment"
        const val PLAYER_COVER_LYRIC_FONT_SIZE = "player_cover_lyric_font_size"
        const val PLAYER_COVER_LYRIC_FONT_WEIGHT = "player_cover_lyric_font_weight"
        const val PLAYER_COVER_LYRIC_ALIGNMENT = "player_cover_lyric_alignment"
        // 播放设置（对齐 Neri：进度保留 / 播放状态 / 蓝牙断开 / 淡入淡出 / 交叉淡化 / 响度均衡 / 声道平衡 / 高解析输出 / 焦点）
        const val PLAYBACK_KEEP_PROGRESS = "playback_keep_progress"
        const val PLAYBACK_KEEP_MODE = "playback_keep_mode"
        const val PLAYBACK_BLUETOOTH_STOP = "playback_bluetooth_stop"
        const val PLAYBACK_FADE_IN = "playback_fade_in"
        const val PLAYBACK_FADE_IN_MS = "playback_fade_in_ms"
        const val PLAYBACK_CROSSFADE_NEXT = "playback_crossfade_next"
        const val PLAYBACK_CROSSFADE_IN_MS = "playback_crossfade_in_ms"
        const val PLAYBACK_VOLUME_NORMALIZATION = "playback_volume_normalization"
        const val PLAYBACK_VOLUME_BALANCE = "playback_volume_balance"
        const val PLAYBACK_HIGH_RES = "playback_high_res"
        const val PLAYBACK_PREEMPT_FOCUS = "playback_preempt_focus"
        // 其它应用播放媒体时自动暂停（默认开启：持有音频焦点并响应焦点丢失）
        const val PLAYBACK_PAUSE_ON_OTHER_APP = "playback_pause_on_other_app"
        // 通知栏显示「退出」按钮（默认关闭；开启后在播放通知最右侧显示，点击彻底退出应用）
        const val NOTIFICATION_EXIT_BUTTON = "notification_exit_button"
        const val BG_IMAGE_PATH = "bg_image_path"
        const val BG_OPACITY = "bg_opacity"
        const val LIQUID_GLASS = "liquid_glass"
        const val HOME_PLAY_MODE = "home_play_mode"
        // 发现页排行榜列数：1 / 2 / 3（默认 1 列，保持原有单列卡片）
        const val DISCOVER_RANK_COLUMNS = "discover_rank_columns"
        const val AUDIO_QUALITY = "audio_quality"
        const val SERVER_URL = "server_url"
        const val DFID = "dfid"
        // 主题设置（对齐 Neri：种子色 / 取色风格 / 明暗模式 / 颜色过渡动画）
        const val THEME_SEED_COLOR = "theme_seed_color"
        const val THEME_PALETTE_STYLE = "theme_palette_style"
        const val THEME_DARK_MODE = "theme_dark_mode"
        const val THEME_COLOR_ANIMATION = "theme_color_animation"
        // 通用设置（对齐 Neri：触感反馈 / 高刷新率 / UI 缩放 / 播放服务空闲退出 / USB DAC）
        const val HAPTIC_FEEDBACK = "haptic_feedback_enabled"
        const val PREFER_HIGH_REFRESH_RATE = "prefer_high_refresh_rate"
        // 收藏：开启后「喜欢/收藏」写入酷狗官方歌单，关闭恢复本地收藏
        const val FAVORITE_TO_KUGOU = "favorite_to_kugou"
        // 收藏：网易云歌曲默认写入官方「我喜欢」（默认开启）
        const val FAVORITE_TO_NETEASE = "favorite_to_netease"
        // 收藏：QQ 音乐歌曲默认写入官方「我喜欢」（默认开启）
        const val FAVORITE_TO_QQ = "favorite_to_qq"
        // 收藏歌曲同步到本地：官方收藏开启后，喜欢/收藏的歌曲同时加入本地“我的收藏”
        const val FAVORITE_SYNC_LOCAL = "favorite_sync_local"
        const val UI_DENSITY_SCALE = "ui_density_scale"
        // 原生底栏高度缩放（0.8~1.2，默认 1.0 即 Material3 原生 80dp 高度）
        const val BOTTOM_BAR_HEIGHT_SCALE = "bottom_bar_height_scale"
        const val PLAYBACK_SERVICE_IDLE_SHUTDOWN_MINUTES = "playback_service_idle_shutdown_minutes"
        const val MAX_CACHE_SIZE_BYTES = "max_cache_size_bytes"
        // USB DAC
        const val USB_EXCLUSIVE_PLAYBACK = "usb_exclusive_playback"
        const val USB_EXCLUSIVE_SAMPLE_RATE = "usb_exclusive_sample_rate"
        const val USB_EXCLUSIVE_BIT_DEPTH = "usb_exclusive_bit_depth"
        // 自动更新
        const val AUTO_CHECK_UPDATE_DIALOG = "auto_check_update_dialog"
        // 一次性首页刷新请求：仅在登录/激活成功（账号身份变化）时置位，
        // 首页进入时消费一次（刷新后清除），平时进首页不刷新
        const val PENDING_HOME_REFRESH = "home_pending_refresh"
        // 默认值换代迁移标记（2026-10：背景默认→MeiloX 网格渐变，歌词动效默认→液态歌词，底栏高度默认→85%）
        const val SETTINGS_DEFAULT_V4 = "settings_default_v4"
        // 2026-11-06 默认换代标记（歌词默认居左 / 黑胶唱机默认关闭）
        const val SETTINGS_DEFAULT_V5 = "settings_default_v5"
        // 2026-11-18 默认换代标记（歌词特效默认 → MeiloX 液态歌词）
        const val SETTINGS_DEFAULT_V6 = "settings_default_v6"
        // 2026-11-19 默认换代标记（主题 → 现代化 / 液态玻璃+随主题取色 → 开 / 封面 → 矩形）
        const val SETTINGS_DEFAULT_V7 = "settings_default_v7"
        // 新版本默认设置标记：只强制本版本「新增的功能选项」与收藏开关（见 applyReleaseDefaultsV8）
        const val SETTINGS_DEFAULT_V8 = "settings_default_v8"
    }

    // ==================== 主题 ====================

    var themeMode: String
        get() = _themeMode
        set(value) {
            _themeMode = value
            prefs.edit().putString(Keys.THEME_MODE, value).apply()
        }
    private var _themeMode: String by mutableStateOf(
        // 2026-11-19 起默认「现代化主题」（老用户由 SETTINGS_DEFAULT_V7 迁移覆盖一次）
        prefs.getString(Keys.THEME_MODE, "modern") ?: "modern"
    )

    /**
     * 当前启用的主题包 id；null = 跟随「配色」里的自定义种子色。
     * 主题包与自定义配色互斥：选包会清掉自定义种子色的生效，选手动配色会清掉包。
     */
    var themePackId: String?
        get() = _themePackId
        set(value) {
            _themePackId = value
            prefs.edit().putString(Keys.THEME_PACK_ID, value).apply()
        }
    private var _themePackId: String? by mutableStateOf(prefs.getString(Keys.THEME_PACK_ID, "graphite"))

    /**
     * 全局材质档位：glass / paper / flat。
     * 空串 = 未手动选过（此时跟当前主题包的材质）。选过之后独立生效，
     * 这样材质不再被“主题包”藏起来，也不会选个材质就把包里的配色弄丢。
     */
    var uiMaterial: String
        get() = _uiMaterial
        set(value) {
            _uiMaterial = value
            prefs.edit().putString(Keys.UI_MATERIAL, value).apply()
        }
    private var _uiMaterial: String by mutableStateOf(prefs.getString(Keys.UI_MATERIAL, "") ?: "")

    /**
     * 外壳材质（底栏 / 播放条）：glass / paper / flat。
     * 空串 = 跟随当前主题包的 [ThemePack.chromeMaterial]（再回退到包材质）。
     */
    var chromeMaterial: String
        get() = _chromeMaterial
        set(value) {
            _chromeMaterial = value
            prefs.edit().putString(Keys.CHROME_MATERIAL, value).apply()
        }
    private var _chromeMaterial: String by mutableStateOf(prefs.getString(Keys.CHROME_MATERIAL, "") ?: "")

    var dynamicColor: Boolean
        get() = _dynamicColor
        set(value) {
            _dynamicColor = value
            prefs.edit().putBoolean(Keys.DYNAMIC_COLOR, value).apply()
        }
    private var _dynamicColor: Boolean by mutableStateOf(prefs.getBoolean(Keys.DYNAMIC_COLOR, false))

    var themeColorHex: String
        get() = _themeColorHex
        set(value) {
            _themeColorHex = value
            prefs.edit().putString(Keys.THEME_COLOR, value).apply()
        }
    private var _themeColorHex: String by mutableStateOf(prefs.getString(Keys.THEME_COLOR, "") ?: "")

    // ==================== 主题设置（Neri 风格） ====================

    var themeSeedColor: String
        get() = _themeSeedColor
        set(value) {
            _themeSeedColor = value
            prefs.edit().putString(Keys.THEME_SEED_COLOR, value).apply()
        }
    private var _themeSeedColor: String by mutableStateOf(
        prefs.getString(Keys.THEME_SEED_COLOR, "FF0087") ?: "FF0087"
    )

    var themePaletteStyle: String
        get() = _themePaletteStyle
        set(value) {
            _themePaletteStyle = value
            prefs.edit().putString(Keys.THEME_PALETTE_STYLE, value).apply()
        }
    private var _themePaletteStyle: String by mutableStateOf(
        prefs.getString(Keys.THEME_PALETTE_STYLE, "Vibrant") ?: "Vibrant"
    )

    var themeDarkMode: String
        get() = _themeDarkMode
        set(value) {
            _themeDarkMode = value
            prefs.edit().putString(Keys.THEME_DARK_MODE, value).apply()
        }
    private var _themeDarkMode: String by mutableStateOf(
        prefs.getString(Keys.THEME_DARK_MODE, "auto") ?: "auto"
    )

    var themeColorAnimation: Boolean
        get() = _themeColorAnimation
        set(value) {
            _themeColorAnimation = value
            prefs.edit().putBoolean(Keys.THEME_COLOR_ANIMATION, value).apply()
        }
    private var _themeColorAnimation: Boolean by mutableStateOf(
        prefs.getBoolean(Keys.THEME_COLOR_ANIMATION, true)
    )

    // ==================== 导航栏 ====================

    var blurNavBar: Boolean
        get() = _blurNavBar
        set(value) {
            _blurNavBar = value
            prefs.edit().putBoolean(Keys.BLUR_NAV_BAR, value).apply()
        }
    private var _blurNavBar: Boolean by mutableStateOf(prefs.getBoolean(Keys.BLUR_NAV_BAR, false))

    var floatingBottomBar: Boolean
        get() = _floatingBottomBar
        set(value) {
            _floatingBottomBar = value
            prefs.edit().putBoolean(Keys.FLOATING_BOTTOM_BAR, value).apply()
        }
    private var _floatingBottomBar: Boolean by mutableStateOf(
        // 2026-11-19 起默认开启（与「现代化主题」配套，否则底栏仍是原生 M3 全宽样式）
        prefs.getBoolean(Keys.FLOATING_BOTTOM_BAR, true)
    )

    var bottomBarIndicator: Boolean
        get() = _bottomBarIndicator
        set(value) {
            _bottomBarIndicator = value
            prefs.edit().putBoolean(Keys.BOTTOM_BAR_INDICATOR, value).apply()
        }
    private var _bottomBarIndicator: Boolean by mutableStateOf(
        // 默认关闭：保持纸面/纯平原有的「只变图标颜色」观感，由用户按需打开
        prefs.getBoolean(Keys.BOTTOM_BAR_INDICATOR, true)
    )

    var bottomBarIndicatorScale: Boolean
        get() = _bottomBarIndicatorScale
        set(value) {
            _bottomBarIndicatorScale = value
            prefs.edit().putBoolean(Keys.BOTTOM_BAR_INDICATOR_SCALE, value).apply()
        }
    private var _bottomBarIndicatorScale: Boolean by mutableStateOf(
        // 默认开启：与玻璃水滴同款的点击/长按放大回弹，可按需关闭只留滑动
        prefs.getBoolean(Keys.BOTTOM_BAR_INDICATOR_SCALE, false)
    )

    var navBarOpacity: Float
        get() = _navBarOpacity
        set(value) {
            _navBarOpacity = value
            prefs.edit().putFloat(Keys.NAV_BAR_OPACITY, value).apply()
        }
    private var _navBarOpacity: Float by mutableFloatStateOf(prefs.getFloat(Keys.NAV_BAR_OPACITY, 1f))

    var playerBarOpacity: Float
        get() = _playerBarOpacity
        set(value) {
            _playerBarOpacity = value
            prefs.edit().putFloat(Keys.PLAYER_BAR_OPACITY, value).apply()
        }
    private var _playerBarOpacity: Float by mutableFloatStateOf(prefs.getFloat(Keys.PLAYER_BAR_OPACITY, 1f))

    var followThemeColor: Boolean
        get() = _followThemeColor
        set(value) {
            _followThemeColor = value
            prefs.edit().putBoolean(Keys.FOLLOW_THEME_COLOR, value).apply()
        }
    private var _followThemeColor: Boolean by mutableStateOf(
        // 2026-11-19 起默认开启（随主题颜色变化）
        prefs.getBoolean(Keys.FOLLOW_THEME_COLOR, true)
    )

    var playerBarWhiteBlend: Float
        get() = _playerBarWhiteBlend
        set(value) {
            _playerBarWhiteBlend = value
            prefs.edit().putFloat(Keys.PLAYER_BAR_WHITE_BLEND, value).apply()
        }
    private var _playerBarWhiteBlend: Float by mutableFloatStateOf(prefs.getFloat(Keys.PLAYER_BAR_WHITE_BLEND, 1.0f))

    var floatingBarOpacity: Float
        get() = _floatingBarOpacity
        set(value) {
            _floatingBarOpacity = value
            prefs.edit().putFloat(Keys.FLOATING_BAR_OPACITY, value).apply()
        }
    private var _floatingBarOpacity: Float by mutableFloatStateOf(prefs.getFloat(Keys.FLOATING_BAR_OPACITY, 1f))

    // ==================== 播放器 / 背景 ====================

    var playerBgOpacity: Float
        get() = _playerBgOpacity
        set(value) {
            _playerBgOpacity = value
            prefs.edit().putFloat(Keys.PLAYER_BG_OPACITY, value).apply()
        }
    private var _playerBgOpacity: Float by mutableFloatStateOf(prefs.getFloat(Keys.PLAYER_BG_OPACITY, 0.5f))

    var playerBlur: Boolean
        get() = _playerBlur
        set(value) {
            _playerBlur = value
            prefs.edit().putBoolean(Keys.PLAYER_BLUR, value).apply()
        }
    private var _playerBlur: Boolean by mutableStateOf(prefs.getBoolean(Keys.PLAYER_BLUR, false))

    var playerDynamicBg: Boolean
        get() = _playerDynamicBg
        set(value) {
            _playerDynamicBg = value
            prefs.edit().putBoolean(Keys.PLAYER_DYNAMIC_BG, value).apply()
        }
    private var _playerDynamicBg: Boolean by mutableStateOf(
        prefs.getBoolean(Keys.PLAYER_DYNAMIC_BG, false)
    )

    /**
     * 我的页面顶部信息卡样式（只作用于「我的」页）：
     *   "centered" 居中头像卡片（默认）
     *   "compact"  横向长方形卡片（正方形大圆角头像在左上，平台切换在右上并向左展开）
     */
    var minePageStyle: String
        get() = _minePageStyle
        set(value) {
            _minePageStyle = value
            prefs.edit().putString("mine_page_style", value).apply()
        }
    private var _minePageStyle: String by mutableStateOf(
        prefs.getString("mine_page_style", "centered") ?: "centered"
    )

    var playerRoundAlbum: Boolean
        get() = _playerRoundAlbum
        set(value) {
            _playerRoundAlbum = value
            prefs.edit().putBoolean(Keys.PLAYER_ROUND_ALBUM, value).apply()
        }
    private var _playerRoundAlbum: Boolean by mutableStateOf(
        // 2026-11-19 起默认「矩形封面」（圆形/黑胶都关）
        prefs.getBoolean(Keys.PLAYER_ROUND_ALBUM, true)
    )

    var playerRotate: Boolean
        get() = _playerRotate
        set(value) {
            _playerRotate = value
            prefs.edit().putBoolean(Keys.PLAYER_ROTATE, value).apply()
        }
    private var _playerRotate: Boolean by mutableStateOf(prefs.getBoolean(Keys.PLAYER_ROTATE, true))

    var playerVinylStyle: Boolean
        get() = _playerVinylStyle
        set(value) {
            _playerVinylStyle = value
            prefs.edit().putBoolean(Keys.PLAYER_VINYL_STYLE, value).apply()
        }
    private var _playerVinylStyle: Boolean by mutableStateOf(
        // 2026-11 起默认关闭（老用户由 SETTINGS_DEFAULT_V5 迁移覆盖一次）
        prefs.getBoolean(Keys.PLAYER_VINYL_STYLE, true)
    )

    var playerVinylPointer: Boolean
        get() = _playerVinylPointer
        set(value) {
            _playerVinylPointer = value
            prefs.edit().putBoolean(Keys.PLAYER_VINYL_POINTER, value).apply()
        }
    private var _playerVinylPointer: Boolean by mutableStateOf(
        prefs.getBoolean(Keys.PLAYER_VINYL_POINTER, true)
    )

    var playerVinylBase: Boolean
        get() = _playerVinylBase
        set(value) {
            _playerVinylBase = value
            prefs.edit().putBoolean(Keys.PLAYER_VINYL_BASE, value).apply()
        }
    private var _playerVinylBase: Boolean by mutableStateOf(
        prefs.getBoolean(Keys.PLAYER_VINYL_BASE, false)
    )

    /** CD 唱片架：整首试听（false = 从 35% 处试听 45 秒片段） */
    var recordShelfFullPreview: Boolean
        get() = _recordShelfFullPreview
        set(value) {
            _recordShelfFullPreview = value
            prefs.edit().putBoolean(Keys.RECORD_SHELF_FULL_PREVIEW, value).apply()
        }
    private var _recordShelfFullPreview: Boolean by mutableStateOf(
        prefs.getBoolean(Keys.RECORD_SHELF_FULL_PREVIEW, true)
    )

    /** CD 唱片架：once / loop / next / random */
    var recordShelfPreviewMode: String
        get() = _recordShelfPreviewMode
        set(value) {
            _recordShelfPreviewMode = value
            prefs.edit().putString(Keys.RECORD_SHELF_PREVIEW_MODE, value).apply()
        }
    private var _recordShelfPreviewMode: String by mutableStateOf(
        prefs.getString(Keys.RECORD_SHELF_PREVIEW_MODE, "once") ?: "once"
    )

    var playerBgEnhance: Boolean
        get() = _playerBgEnhance
        set(value) {
            _playerBgEnhance = value
            prefs.edit().putBoolean(Keys.PLAYER_BG_ENHANCE, value).apply()
        }
    private var _playerBgEnhance: Boolean by mutableStateOf(
        prefs.getBoolean(Keys.PLAYER_BG_ENHANCE, false)
    )

    var playerHyperBg: Boolean
        get() = _playerHyperBg
        set(value) {
            _playerHyperBg = value
            prefs.edit().putBoolean(Keys.PLAYER_HYPER_BG, value).apply()
        }
    private var _playerHyperBg: Boolean by mutableStateOf(
        // 2026-10 默认换代：流体动态背景让位 MeiloX 网格渐变（老用户由 init 的 V3 迁移负责切换）
        prefs.getBoolean(Keys.PLAYER_HYPER_BG, false)
    )

    var playerFluidAmbientBg: Boolean
        get() = _playerFluidAmbientBg
        set(value) {
            _playerFluidAmbientBg = value
            prefs.edit().putBoolean(Keys.PLAYER_FLUID_AMBIENT_BG, value).apply()
        }
    private var _playerFluidAmbientBg: Boolean by mutableStateOf(
        prefs.getBoolean(Keys.PLAYER_FLUID_AMBIENT_BG, false)
    )

    var playerMeshBg: Boolean
        get() = _playerMeshBg
        set(value) {
            _playerMeshBg = value
            prefs.edit().putBoolean(Keys.PLAYER_MESH_BG, value).apply()
        }
    private var _playerMeshBg: Boolean by mutableStateOf(
        prefs.getBoolean(Keys.PLAYER_MESH_BG, true)
    )

    // ==================== 频谱律动（Mesh）高级参数 ====================
    // 默认值全部对齐 MeiloX 原版

    /** 流动速度，默认 0.25 */
    var meshFlowSpeed: Float
        get() = _meshFlowSpeed
        set(value) {
            _meshFlowSpeed = value
            prefs.edit().putFloat(Keys.PLAYER_MESH_FLOW_SPEED, value).apply()
        }
    private var _meshFlowSpeed: Float by mutableFloatStateOf(
        prefs.getFloat(Keys.PLAYER_MESH_FLOW_SPEED, 0.2f)
    )

    /** 渲染精度（Surface 缓冲缩放），默认 0.75；越低越省电 */
    var meshRenderScale: Float
        get() = _meshRenderScale
        set(value) {
            _meshRenderScale = value
            prefs.edit().putFloat(Keys.PLAYER_MESH_RENDER_SCALE, value).apply()
        }
    private var _meshRenderScale: Float by mutableFloatStateOf(
        prefs.getFloat(Keys.PLAYER_MESH_RENDER_SCALE, 0.25f)
    )

    /** 节拍灵敏度，默认 0.1（送进渲染器时 ×2） */
    var meshSensitivity: Float
        get() = _meshSensitivity
        set(value) {
            _meshSensitivity = value
            prefs.edit().putFloat(Keys.PLAYER_MESH_SENSITIVITY, value).apply()
        }
    private var _meshSensitivity: Float by mutableFloatStateOf(
        prefs.getFloat(Keys.PLAYER_MESH_SENSITIVITY, 0.0f)
    )

    /** 网格细分，默认 50（MeiloX 有效范围 10..50，再大内部会 clamp） */
    var meshSubdivision: Int
        get() = _meshSubdivision
        set(value) {
            _meshSubdivision = value
            prefs.edit().putInt(Keys.PLAYER_MESH_SUBDIVISION, value).apply()
        }
    private var _meshSubdivision: Int by mutableIntStateOf(
        prefs.getInt(Keys.PLAYER_MESH_SUBDIVISION, 10)
    )

    /** 静态模式：过渡完成后停止动画以省电 */
    var meshStaticMode: Boolean
        get() = _meshStaticMode
        set(value) {
            _meshStaticMode = value
            prefs.edit().putBoolean(Keys.PLAYER_MESH_STATIC_MODE, value).apply()
        }
    private var _meshStaticMode: Boolean by mutableStateOf(
        prefs.getBoolean(Keys.PLAYER_MESH_STATIC_MODE, false)
    )

    /** 背景动画：开启时只在播放中流动；关闭后暂停也保持流动 */
    var meshAnimation: Boolean
        get() = _meshAnimation
        set(value) {
            _meshAnimation = value
            prefs.edit().putBoolean(Keys.PLAYER_MESH_ANIMATION, value).apply()
        }
    private var _meshAnimation: Boolean by mutableStateOf(
        prefs.getBoolean(Keys.PLAYER_MESH_ANIMATION, true)
    )

    var playerWaveformSlider: Boolean
        get() = _playerWaveformSlider
        set(value) {
            _playerWaveformSlider = value
            prefs.edit().putBoolean(Keys.PLAYER_WAVEFORM_SLIDER, value).apply()
        }
    private var _playerWaveformSlider: Boolean by mutableStateOf(
        prefs.getBoolean(Keys.PLAYER_WAVEFORM_SLIDER, false)
    )

    // ==================== 逐字歌词动效 ====================

    var playerLyricsWordEffect: Boolean
        get() = _playerLyricsWordEffect
        set(value) {
            _playerLyricsWordEffect = value
            prefs.edit().putBoolean(Keys.PLAYER_LYRICS_WORD_EFFECT, value).apply()
        }
    private var _playerLyricsWordEffect: Boolean by mutableStateOf(
        // 2026-11-18 起「逐字点亮」不再是默认：默认特效是 MeiloX 液态歌词
        prefs.getBoolean(Keys.PLAYER_LYRICS_WORD_EFFECT, false)
    )

    var playerMeiloxLyrics: Boolean
        get() = _playerMeiloxLyrics
        set(value) {
            _playerMeiloxLyrics = value
            prefs.edit().putBoolean(Keys.PLAYER_MEILOX_LYRICS, value).apply()
        }
    private var _playerMeiloxLyrics: Boolean by mutableStateOf(
        // 2026-11-18 起默认开启（老用户由 SETTINGS_DEFAULT_V6 迁移覆盖一次）
        prefs.getBoolean(Keys.PLAYER_MEILOX_LYRICS, true)
    )

    var playerLyricsSeekPreview: Boolean
        get() = _playerLyricsSeekPreview
        set(value) {
            _playerLyricsSeekPreview = value
            prefs.edit().putBoolean(Keys.PLAYER_LYRICS_SEEK_PREVIEW, value).apply()
        }
    private var _playerLyricsSeekPreview: Boolean by mutableStateOf(
        prefs.getBoolean(Keys.PLAYER_LYRICS_SEEK_PREVIEW, true)
    )

    var playerCoverBlurBg: Boolean
        get() = _playerCoverBlurBg
        set(value) {
            _playerCoverBlurBg = value
            prefs.edit().putBoolean(Keys.PLAYER_COVER_BLUR_BG, value).apply()
        }
    private var _playerCoverBlurBg: Boolean by mutableStateOf(
        prefs.getBoolean(Keys.PLAYER_COVER_BLUR_BG, false)
    )

    var playerCoverBlurAmount: Float
        get() = _playerCoverBlurAmount
        set(value) {
            _playerCoverBlurAmount = value
            prefs.edit().putFloat(Keys.PLAYER_COVER_BLUR_AMOUNT, value).apply()
        }
    private var _playerCoverBlurAmount: Float by mutableFloatStateOf(
        prefs.getFloat(Keys.PLAYER_COVER_BLUR_AMOUNT, 40f)
    )

    var playerCoverBlurDarken: Float
        get() = _playerCoverBlurDarken
        set(value) {
            _playerCoverBlurDarken = value
            prefs.edit().putFloat(Keys.PLAYER_COVER_BLUR_DARKEN, value).apply()
        }
    private var _playerCoverBlurDarken: Float by mutableFloatStateOf(
        prefs.getFloat(Keys.PLAYER_COVER_BLUR_DARKEN, 0.2f)
    )

    var playerAudioReactive: Boolean
        get() = _playerAudioReactive
        set(value) {
            _playerAudioReactive = value
            prefs.edit().putBoolean(Keys.PLAYER_AUDIO_REACTIVE, value).apply()
        }
    private var _playerAudioReactive: Boolean by mutableStateOf(
        prefs.getBoolean(Keys.PLAYER_AUDIO_REACTIVE, true)
    )

    var playerLyricBlur: Boolean
        get() = _playerLyricBlur
        set(value) {
            _playerLyricBlur = value
            prefs.edit().putBoolean(Keys.PLAYER_LYRIC_BLUR, value).apply()
        }
    private var _playerLyricBlur: Boolean by mutableStateOf(
        prefs.getBoolean(Keys.PLAYER_LYRIC_BLUR, false)
    )

    var playerLyricBlurAmount: Float
        get() = _playerLyricBlurAmount
        set(value) {
            _playerLyricBlurAmount = value
            prefs.edit().putFloat(Keys.PLAYER_LYRIC_BLUR_AMOUNT, value).apply()
        }
    private var _playerLyricBlurAmount: Float by mutableFloatStateOf(
        prefs.getFloat(Keys.PLAYER_LYRIC_BLUR_AMOUNT, 10f)
    )

    // ==================== 播放器 UI 显示 ====================

    var playerTapCoverToLyrics: Boolean
        get() = _playerTapCoverToLyrics
        set(value) {
            _playerTapCoverToLyrics = value
            prefs.edit().putBoolean(Keys.PLAYER_TAP_COVER_TO_LYRICS, value).apply()
        }
    private var _playerTapCoverToLyrics: Boolean by mutableStateOf(
        prefs.getBoolean(Keys.PLAYER_TAP_COVER_TO_LYRICS, true)
    )

    var playerShowTopFavorite: Boolean
        get() = _playerShowTopFavorite
        set(value) {
            _playerShowTopFavorite = value
            prefs.edit().putBoolean(Keys.PLAYER_SHOW_TOP_FAVORITE, value).apply()
        }
    private var _playerShowTopFavorite: Boolean by mutableStateOf(
        prefs.getBoolean(Keys.PLAYER_SHOW_TOP_FAVORITE, true)
    )

    /** 歌词页「隐藏歌词界面控制面板」：开启后歌词页底部隐藏进度条/控制栏，只留「显示控制面板」入口 */
    var lyricsHideControls: Boolean
        get() = prefs.getBoolean("lyrics_hide_controls", true)
        set(value) {
            prefs.edit().putBoolean("lyrics_hide_controls", value).apply()
        }

    var playerMinimalistControls: Boolean
        get() = _playerMinimalistControls
        set(value) {
            _playerMinimalistControls = value
            prefs.edit().putBoolean(Keys.PLAYER_MINIMALIST_CONTROLS, value).apply()
        }
    private var _playerMinimalistControls: Boolean by mutableStateOf(
        prefs.getBoolean(Keys.PLAYER_MINIMALIST_CONTROLS, true)
    )

    // ==================== 歌词显示（播放器菜单-歌词设置） ====================

    var playerLyricFontSize: Float
        get() = _playerLyricFontSize
        set(value) {
            _playerLyricFontSize = value
            prefs.edit().putFloat(Keys.PLAYER_LYRIC_FONT_SIZE, value).apply()
        }
    private var _playerLyricFontSize: Float by mutableFloatStateOf(
        prefs.getFloat(Keys.PLAYER_LYRIC_FONT_SIZE, 35f)
    )

    var playerLyricFontWeight: Float
        get() = _playerLyricFontWeight
        set(value) {
            _playerLyricFontWeight = value
            prefs.edit().putFloat(Keys.PLAYER_LYRIC_FONT_WEIGHT, value).apply()
        }
    private var _playerLyricFontWeight: Float by mutableFloatStateOf(
        prefs.getFloat(Keys.PLAYER_LYRIC_FONT_WEIGHT, 600f)
    )

    var playerLyricAlignment: String
        get() = _playerLyricAlignment
        set(value) {
            _playerLyricAlignment = value
            prefs.edit().putString(Keys.PLAYER_LYRIC_ALIGNMENT, value).apply()
        }
    private var _playerLyricAlignment: String by mutableStateOf(
        // 2026-11 起默认居左（老用户由 SETTINGS_DEFAULT_V5 迁移覆盖一次）
        prefs.getString(Keys.PLAYER_LYRIC_ALIGNMENT, "left") ?: "left"
    )

    // ==================== 封面卡歌词显示（主页菜单-歌词设置，与歌词页独立） ====================

    var playerCoverLyricFontSize: Float
        get() = _playerCoverLyricFontSize
        set(value) {
            _playerCoverLyricFontSize = value
            prefs.edit().putFloat(Keys.PLAYER_COVER_LYRIC_FONT_SIZE, value).apply()
        }
    private var _playerCoverLyricFontSize: Float by mutableFloatStateOf(
        prefs.getFloat(Keys.PLAYER_COVER_LYRIC_FONT_SIZE, 17f)
    )

    var playerCoverLyricFontWeight: Float
        get() = _playerCoverLyricFontWeight
        set(value) {
            _playerCoverLyricFontWeight = value
            prefs.edit().putFloat(Keys.PLAYER_COVER_LYRIC_FONT_WEIGHT, value).apply()
        }
    private var _playerCoverLyricFontWeight: Float by mutableFloatStateOf(
        prefs.getFloat(Keys.PLAYER_COVER_LYRIC_FONT_WEIGHT, 500f)
    )

    var playerCoverLyricAlignment: String
        get() = _playerCoverLyricAlignment
        set(value) {
            _playerCoverLyricAlignment = value
            prefs.edit().putString(Keys.PLAYER_COVER_LYRIC_ALIGNMENT, value).apply()
        }
    private var _playerCoverLyricAlignment: String by mutableStateOf(
        prefs.getString(Keys.PLAYER_COVER_LYRIC_ALIGNMENT, "left") ?: "left"
    )

    // ==================== 播放设置（对齐 Neri） ====================

    var playbackKeepProgress: Boolean
        get() = _playbackKeepProgress
        set(value) {
            _playbackKeepProgress = value
            prefs.edit().putBoolean(Keys.PLAYBACK_KEEP_PROGRESS, value).apply()
        }
    private var _playbackKeepProgress: Boolean by mutableStateOf(
        prefs.getBoolean(Keys.PLAYBACK_KEEP_PROGRESS, true)
    )

    var playbackKeepMode: Boolean
        get() = _playbackKeepMode
        set(value) {
            _playbackKeepMode = value
            prefs.edit().putBoolean(Keys.PLAYBACK_KEEP_MODE, value).apply()
        }
    private var _playbackKeepMode: Boolean by mutableStateOf(
        prefs.getBoolean(Keys.PLAYBACK_KEEP_MODE, true)
    )

    var playbackBluetoothStop: Boolean
        get() = _playbackBluetoothStop
        set(value) {
            _playbackBluetoothStop = value
            prefs.edit().putBoolean(Keys.PLAYBACK_BLUETOOTH_STOP, value).apply()
        }
    private var _playbackBluetoothStop: Boolean by mutableStateOf(
        prefs.getBoolean(Keys.PLAYBACK_BLUETOOTH_STOP, true)
    )

    var playbackFadeIn: Boolean
        get() = _playbackFadeIn
        set(value) {
            _playbackFadeIn = value
            prefs.edit().putBoolean(Keys.PLAYBACK_FADE_IN, value).apply()
        }
    private var _playbackFadeIn: Boolean by mutableStateOf(
        prefs.getBoolean(Keys.PLAYBACK_FADE_IN, false)
    )

    var playbackFadeInMs: Int
        get() = _playbackFadeInMs
        set(value) {
            _playbackFadeInMs = value
            prefs.edit().putInt(Keys.PLAYBACK_FADE_IN_MS, value).apply()
        }
    private var _playbackFadeInMs: Int by mutableIntStateOf(
        prefs.getInt(Keys.PLAYBACK_FADE_IN_MS, 500)
    )

    var playbackCrossfadeNext: Boolean
        get() = _playbackCrossfadeNext
        set(value) {
            _playbackCrossfadeNext = value
            prefs.edit().putBoolean(Keys.PLAYBACK_CROSSFADE_NEXT, value).apply()
        }
    private var _playbackCrossfadeNext: Boolean by mutableStateOf(
        prefs.getBoolean(Keys.PLAYBACK_CROSSFADE_NEXT, true)
    )

    var playbackCrossfadeInMs: Int
        get() = _playbackCrossfadeInMs
        set(value) {
            _playbackCrossfadeInMs = value
            prefs.edit().putInt(Keys.PLAYBACK_CROSSFADE_IN_MS, value).apply()
        }
    private var _playbackCrossfadeInMs: Int by mutableIntStateOf(
        prefs.getInt(Keys.PLAYBACK_CROSSFADE_IN_MS, 500)
    )

    var playbackVolumeNormalization: Boolean
        get() = _playbackVolumeNormalization
        set(value) {
            _playbackVolumeNormalization = value
            prefs.edit().putBoolean(Keys.PLAYBACK_VOLUME_NORMALIZATION, value).apply()
        }
    private var _playbackVolumeNormalization: Boolean by mutableStateOf(
        prefs.getBoolean(Keys.PLAYBACK_VOLUME_NORMALIZATION, true)
    )

    var playbackVolumeBalance: Float
        get() = _playbackVolumeBalance
        set(value) {
            _playbackVolumeBalance = value
            prefs.edit().putFloat(Keys.PLAYBACK_VOLUME_BALANCE, value).apply()
        }
    private var _playbackVolumeBalance: Float by mutableFloatStateOf(
        prefs.getFloat(Keys.PLAYBACK_VOLUME_BALANCE, 0f)
    )

    var playbackHighRes: Boolean
        get() = _playbackHighRes
        set(value) {
            _playbackHighRes = value
            prefs.edit().putBoolean(Keys.PLAYBACK_HIGH_RES, value).apply()
        }
    private var _playbackHighRes: Boolean by mutableStateOf(
        prefs.getBoolean(Keys.PLAYBACK_HIGH_RES, false)
    )

    var playbackPreemptFocus: Boolean
        get() = _playbackPreemptFocus
        set(value) {
            _playbackPreemptFocus = value
            prefs.edit().putBoolean(Keys.PLAYBACK_PREEMPT_FOCUS, value).apply()
        }
    private var _playbackPreemptFocus: Boolean by mutableStateOf(
        prefs.getBoolean(Keys.PLAYBACK_PREEMPT_FOCUS, true)
    )

    // 其它应用播放媒体时自动暂停：播放中持有音频焦点，焦点被抢占时暂停
    var playbackPauseOnOtherApp: Boolean
        get() = _playbackPauseOnOtherApp
        set(value) {
            _playbackPauseOnOtherApp = value
            prefs.edit().putBoolean(Keys.PLAYBACK_PAUSE_ON_OTHER_APP, value).apply()
        }
    private var _playbackPauseOnOtherApp: Boolean by mutableStateOf(
        prefs.getBoolean(Keys.PLAYBACK_PAUSE_ON_OTHER_APP, true)
    )

    init {
        // 全新安装：直接使用本版的字面默认值，不再执行历史默认换代（V4–V7）；
        // 先把标记写掉，下面的历史迁移块就会全部跳过。
        // 老用户（已有设置）则照常按各版本迁移走，本版本只由 V8 覆盖「新增选项」。
        val freshInstall = !prefs.contains(Keys.THEME_MODE) &&
            !prefs.contains(Keys.SETTINGS_DEFAULT_V4) &&
            !prefs.contains(Keys.SETTINGS_DEFAULT_V5) &&
            !prefs.contains(Keys.SETTINGS_DEFAULT_V6) &&
            !prefs.contains(Keys.SETTINGS_DEFAULT_V7)
        if (freshInstall) {
            prefs.edit()
                .putBoolean(Keys.SETTINGS_DEFAULT_V4, true)
                .putBoolean(Keys.SETTINGS_DEFAULT_V5, true)
                .putBoolean(Keys.SETTINGS_DEFAULT_V6, true)
                .putBoolean(Keys.SETTINGS_DEFAULT_V7, true)
                .putBoolean(Keys.SETTINGS_DEFAULT_V8, true)
                .apply()
        }
        // 迁移旧的 player_settings 值（旧版播放器菜单设置）
        val oldPrefs = context.getSharedPreferences("player_settings", Context.MODE_PRIVATE)
        if (oldPrefs.contains("round_album") && !prefs.contains(Keys.PLAYER_ROUND_ALBUM)) {
            playerRoundAlbum = oldPrefs.getBoolean("round_album", false)
        }
        if (oldPrefs.contains("rotating") && !prefs.contains(Keys.PLAYER_ROTATE)) {
            playerRotate = oldPrefs.getBoolean("rotating", false)
        }
        if (oldPrefs.contains("background_enhance") && !prefs.contains(Keys.PLAYER_BG_ENHANCE)) {
            playerBgEnhance = oldPrefs.getBoolean("background_enhance", false)
        }
        // 新版默认配置迁移：圆形封面 / 旋转 / 黑胶唱片 / 指针默认开启。
        // 只补写用户从未动过的项（无 key 才写 true），用户明确关过的保持不动；
        // 新装用户 key 本来就不存在，读默认值即 true，老用户升级同样生效。
        // 本版新默认：圆形封面开 / 旋转开 / 黑胶唱机开 / 指针开
        if (!prefs.contains(Keys.PLAYER_ROUND_ALBUM)) playerRoundAlbum = true
        if (!prefs.contains(Keys.PLAYER_ROTATE)) playerRotate = true
        if (!prefs.contains(Keys.PLAYER_VINYL_STYLE)) playerVinylStyle = true
        if (!prefs.contains(Keys.PLAYER_VINYL_POINTER)) playerVinylPointer = true
        // 2026-10-09 发布换代迁移（SETTINGS_DEFAULT_V4 一次性，强制作废 v3 的"只动没动过的"版本）：
        // 播放页背景默认「流体动态」→「MeiloX 网格渐变」，歌词动效默认「逐字点亮」→「MeiloX 液态歌词」，
        // 底栏高度默认 → 85%。
        // 本版是无条件统一代换：真机上凡是试过开关又切回默认的用户（prefs 里留了 key）
        // 之前会被"尊重现状"拦住、永远看不到新默认，这与"版本换代"语义相悖，故本版强制写入；
        // 动过设置的用户会被覆盖一次（有意为之），之后 V4 标记写掉，永不再跑、不再覆盖。
        // 注意：迁移会经过各个 setter。旧版 setter 会置位首页刷新标记，这里仍清一次兜底，
        // 保证「版本升级」本身不触发首页自动刷新（背景/歌词动效已改为实时生效，不再刷新首页）。
        if (!prefs.getBoolean(Keys.SETTINGS_DEFAULT_V4, false)) {
            // 背景统一切到 MeiloX 网格渐变：互斥组全部收干净（对齐设置页 UI 的手动互斥行为）
            playerMeshBg = true
            if (playerHyperBg) playerHyperBg = false
            if (playerFluidAmbientBg) playerFluidAmbientBg = false
            if (playerCoverBlurBg) playerCoverBlurBg = false
            if (playerDynamicBg) playerDynamicBg = false
            if (playerBgEnhance) playerBgEnhance = false
            // 歌词动效统一切到 MeiloX 液态歌词（与普通逐字互斥，对齐设置页 UI 层逻辑）
            playerMeiloxLyrics = true
            if (playerLyricsWordEffect) playerLyricsWordEffect = false
            // 底栏高度统一回到新默认 85%（覆盖用户调整过的值一次）。
            // 注意：在这里走属性 setter 会编译报 "Variable cannot be initialized before declaration"
            // —— _bottomBarHeightScale 的声明物理位置在本 init 之后；直接写 prefs，
            // 之后执行到该属性声明时 getFloat 即读到刚写入的 0.85。
            prefs.edit().putFloat(Keys.BOTTOM_BAR_HEIGHT_SCALE, 0.8f).apply()
            prefs.edit().putBoolean(Keys.PENDING_HOME_REFRESH, false).apply()
            prefs.edit().putBoolean(Keys.SETTINGS_DEFAULT_V4, true).apply()
        }

        // 2026-11-06 默认换代（SETTINGS_DEFAULT_V5 一次性强制，老用户也覆盖一次）：
        // 歌词页排版默认「居中」→「居左」；黑胶唱机模式默认「开」→「关」。
        if (!prefs.getBoolean(Keys.SETTINGS_DEFAULT_V5, false)) {
            playerLyricAlignment = "left"
            playerVinylStyle = true
            prefs.edit().putBoolean(Keys.SETTINGS_DEFAULT_V5, true).apply()
        }

        // 2026-11-18 歌词特效默认换代（SETTINGS_DEFAULT_V6 一次性强制，老用户也覆盖一次）：
        // 「逐字点亮」→「MeiloX 液态歌词」。V4 只在 2026-10-09 那一版覆盖过；
        // 之后新装/更新过的用户存的是「逐字点亮 = true」，光靠改代码默认值对他们无效，
        // 所以这里再强制统一一次（覆盖用户手选值一次，之后 V6 标记写掉不再跑）。
        if (!prefs.getBoolean(Keys.SETTINGS_DEFAULT_V6, false)) {
            playerMeiloxLyrics = true
            if (playerLyricsWordEffect) playerLyricsWordEffect = false
            prefs.edit().putBoolean(Keys.SETTINGS_DEFAULT_V6, true).apply()
        }

        // 2026-11-19 视觉默认换代（SETTINGS_DEFAULT_V7 一次性强制，老用户也覆盖一次）：
        // 主题 → 现代化；液态玻璃 → 开；随主题颜色变化 → 开；
        // 封面 → 矩形（圆形封面 / 黑胶唱机都关）。
        // 与 V4/V5/V6 同一语义：无条件覆盖一次，之后用户自己改了不会再被拽回来。
        if (!prefs.getBoolean(Keys.SETTINGS_DEFAULT_V7, false)) {
            themeMode = "modern"
            followThemeColor = true
            playerRoundAlbum = true
            playerVinylStyle = true
            // 默认主题包：极夜石墨；主色 FF0087 / Vibrant 取色
            themePackId = "graphite"
            dynamicColor = false
            themeSeedColor = "FF0087"
            themePaletteStyle = "Vibrant"
            // 悬浮底栏与现代化主题配套
            floatingBottomBar = true
            // 液态玻璃本版默认关闭（写法同前：直接写两处 prefs，属性声明在 init 之后）
            prefs.edit().putBoolean(Keys.LIQUID_GLASS, false).apply()
            liquidGlassPrefs.edit().putBoolean(LiquidGlassSettings.KEY_ENABLED, false).apply()
            prefs.edit().putBoolean(Keys.SETTINGS_DEFAULT_V7, true).apply()
        }
    }

    /** 请求一次首页自动刷新（首页进入时消费一次，刷新后清除）。
     *  只在「账号/激活状态变化」时调用（登录成功、激活成功）。
     *  播放页背景 / 歌词动效是纯本地状态（mutableStateOf），切换后立即生效，
     *  不需要也不应该刷新首页（旧实现靠刷新才生效，是历史遗留）。 */
    fun requestHomeRefresh() {
        prefs.edit().putBoolean(Keys.PENDING_HOME_REFRESH, true).apply()
    }

    var bgOpacity: Float
        get() = _bgOpacity
        set(value) {
            _bgOpacity = value
            prefs.edit().putFloat(Keys.BG_OPACITY, value).apply()
        }
    private var _bgOpacity: Float by mutableFloatStateOf(prefs.getFloat(Keys.BG_OPACITY, 0.9f))

    /** 壁纸模糊度（0f..1f，映射到 0..24dp 模糊半径；0 = 不模糊） */
    var bgBlur: Float
        get() = _bgBlur
        set(value) {
            _bgBlur = value
            prefs.edit().putFloat("bg_blur", value).apply()
        }
    private var _bgBlur: Float by mutableFloatStateOf(prefs.getFloat("bg_blur", 0f))

    var bgImagePath: String?
        get() = _bgImagePath
        set(value) {
            _bgImagePath = value
            prefs.edit().putString(Keys.BG_IMAGE_PATH, value).apply()
        }
    private var _bgImagePath: String? by mutableStateOf(prefs.getString(Keys.BG_IMAGE_PATH, null))

    // ==================== 壁纸增强（对齐 dsh-go） ====================

    /** 壁纸位置偏移 X（-1..1，0 为居中） */
    var bgOffsetX: Float
        get() = _bgOffsetX
        set(value) {
            _bgOffsetX = value.coerceIn(-1f, 1f)
            prefs.edit().putFloat("bg_offset_x", _bgOffsetX).apply()
        }
    private var _bgOffsetX: Float by mutableFloatStateOf(prefs.getFloat("bg_offset_x", 0f))

    /** 壁纸位置偏移 Y（-1..1，0 为居中） */
    var bgOffsetY: Float
        get() = _bgOffsetY
        set(value) {
            _bgOffsetY = value.coerceIn(-1f, 1f)
            prefs.edit().putFloat("bg_offset_y", _bgOffsetY).apply()
        }
    private var _bgOffsetY: Float by mutableFloatStateOf(prefs.getFloat("bg_offset_y", 0f))

    /** 壁纸缩放（1..5，1 = 刚好铺满屏幕；与 dsh-go 的 maxZoom 一致） */
    var bgZoom: Float
        get() = _bgZoom
        set(value) {
            _bgZoom = value.coerceIn(1f, 5f)
            prefs.edit().putFloat("bg_zoom", _bgZoom).apply()
        }
    private var _bgZoom: Float by mutableFloatStateOf(prefs.getFloat("bg_zoom", 1f).coerceIn(1f, 5f))

    /** 浅色模式下的壁纸提亮强度（0..1，0 = 不提亮） */
    var bgToneLight: Float
        get() = _bgToneLight
        set(value) {
            _bgToneLight = value.coerceIn(0f, 1f)
            prefs.edit().putFloat("bg_tone_light", _bgToneLight).apply()
        }
    private var _bgToneLight: Float by mutableFloatStateOf(prefs.getFloat("bg_tone_light", 0.5f))

    /** 深色模式下的壁纸压暗强度（0..1，0 = 不压暗） */
    var bgToneDark: Float
        get() = _bgToneDark
        set(value) {
            _bgToneDark = value.coerceIn(0f, 1f)
            prefs.edit().putFloat("bg_tone_dark", _bgToneDark).apply()
        }
    private var _bgToneDark: Float by mutableFloatStateOf(prefs.getFloat("bg_tone_dark", 0.15f))

    /** 自动保证文字清晰：按壁纸明暗与当前明暗模式自动叠一层可读性遮罩 */
    var bgAutoClarity: Boolean
        get() = _bgAutoClarity
        set(value) {
            _bgAutoClarity = value
            prefs.edit().putBoolean("bg_auto_clarity", value).apply()
        }
    private var _bgAutoClarity: Boolean by mutableStateOf(prefs.getBoolean("bg_auto_clarity", true))

    /** 动图 / 视频壁纸是否播放（关闭时只显示首帧） */
    var bgPlayMotion: Boolean
        get() = _bgPlayMotion
        set(value) {
            _bgPlayMotion = value
            prefs.edit().putBoolean("bg_play_motion", value).apply()
        }
    private var _bgPlayMotion: Boolean by mutableStateOf(prefs.getBoolean("bg_play_motion", true))

    /** 视频壁纸音量（0..1，默认静音循环） */
    var bgVideoVolume: Float
        get() = _bgVideoVolume
        set(value) {
            _bgVideoVolume = value.coerceIn(0f, 1f)
            prefs.edit().putFloat("bg_video_volume", _bgVideoVolume).apply()
        }
    private var _bgVideoVolume: Float by mutableFloatStateOf(prefs.getFloat("bg_video_volume", 0f))

    /** 当前壁纸的平均亮度（0..1，应用壁纸时分析得到，供自动文字清晰使用） */
    var bgLuminance: Float
        get() = _bgLuminance
        set(value) {
            _bgLuminance = value.coerceIn(0f, 1f)
            prefs.edit().putFloat("bg_luminance", _bgLuminance).apply()
        }
    private var _bgLuminance: Float by mutableFloatStateOf(prefs.getFloat("bg_luminance", 0.5f))

    var liquidGlass: Boolean
        get() = _liquidGlass
        set(value) {
            _liquidGlass = value
            prefs.edit().putBoolean(Keys.LIQUID_GLASS, value).apply()
        }
    private var _liquidGlass: Boolean by mutableStateOf(
        // 2026-11-19 起默认开启
        prefs.getBoolean(Keys.LIQUID_GLASS, false)
    )

    var homePlayMode: Int
        get() = _homePlayMode
        set(value) {
            _homePlayMode = value
            prefs.edit().putInt(Keys.HOME_PLAY_MODE, value).apply()
        }
    private var _homePlayMode: Int by mutableIntStateOf(prefs.getInt(Keys.HOME_PLAY_MODE, 2))

    /** 发现页排行榜每行列数：1 / 2 / 3（默认 1） */
    var discoverRankColumns: Int
        get() = _discoverRankColumns
        set(value) {
            val clamped = value.coerceIn(1, 3)
            _discoverRankColumns = clamped
            prefs.edit().putInt(Keys.DISCOVER_RANK_COLUMNS, clamped).apply()
        }
    private var _discoverRankColumns: Int by mutableIntStateOf(
        prefs.getInt(Keys.DISCOVER_RANK_COLUMNS, 1).coerceIn(1, 3)
    )

    var audioQuality: String?
        get() = _audioQuality
        set(value) {
            _audioQuality = value
            prefs.edit().putString(Keys.AUDIO_QUALITY, value).apply()
        }
    private var _audioQuality: String? by mutableStateOf(prefs.getString(Keys.AUDIO_QUALITY, "flac"))

    var serverUrl: String?
        get() = _serverUrl
        set(value) {
            _serverUrl = value
            prefs.edit().putString(Keys.SERVER_URL, value).apply()
        }
    private var _serverUrl: String? by mutableStateOf(prefs.getString(Keys.SERVER_URL, null))

    var dfid: String?
        get() = _dfid
        set(value) {
            _dfid = value
            prefs.edit().putString(Keys.DFID, value).apply()
        }
    private var _dfid: String? by mutableStateOf(prefs.getString(Keys.DFID, null))

    // ==================== 通用设置（对齐 Neri） ====================

    var hapticFeedback: Boolean
        get() = _hapticFeedback
        set(value) {
            _hapticFeedback = value
            prefs.edit().putBoolean(Keys.HAPTIC_FEEDBACK, value).apply()
        }
    private var _hapticFeedback: Boolean by mutableStateOf(prefs.getBoolean(Keys.HAPTIC_FEEDBACK, true))

    var preferHighRefreshRate: Boolean
        get() = _preferHighRefreshRate
        set(value) {
            _preferHighRefreshRate = value
            prefs.edit().putBoolean(Keys.PREFER_HIGH_REFRESH_RATE, value).apply()
        }
    private var _preferHighRefreshRate: Boolean by mutableStateOf(
        // 默认开启：实测（2026-11-28）默认 false 时应用被锁在 60Hz 模式（mActiveModeId=2），
        // 120Hz 屏上液态玻璃/指示器动画会明显"不丝滑"。设置里仍可关闭以省电。
        prefs.getBoolean(Keys.PREFER_HIGH_REFRESH_RATE, true)
    )

    // 收藏到酷狗官方列表：开启后「喜欢/收藏」写入酷狗账号的喜欢歌单，关闭恢复本地收藏
    var favoriteToKugou: Boolean
        get() = _favoriteToKugou
        set(value) {
            _favoriteToKugou = value
            prefs.edit().putBoolean(Keys.FAVORITE_TO_KUGOU, value).apply()
        }
    private var _favoriteToKugou: Boolean by mutableStateOf(
        prefs.getBoolean(Keys.FAVORITE_TO_KUGOU, true)
    )

    // 网易云歌曲默认收藏到官方「我喜欢」：点击立即显示、后台同步官方；关闭则只保存在本机
    var favoriteToNetease: Boolean
        get() = _favoriteToNetease
        set(value) {
            _favoriteToNetease = value
            prefs.edit().putBoolean(Keys.FAVORITE_TO_NETEASE, value).apply()
        }
    private var _favoriteToNetease: Boolean by mutableStateOf(
        prefs.getBoolean(Keys.FAVORITE_TO_NETEASE, true)
    )

    // QQ 音乐歌曲默认收藏到官方「我喜欢」：点击立即显示、后台同步官方；关闭则只保存在本机
    var favoriteToQq: Boolean
        get() = _favoriteToQq
        set(value) {
            _favoriteToQq = value
            prefs.edit().putBoolean(Keys.FAVORITE_TO_QQ, value).apply()
        }
    private var _favoriteToQq: Boolean by mutableStateOf(
        prefs.getBoolean(Keys.FAVORITE_TO_QQ, true)
    )

    // 收藏歌曲同步到本地：开启官方收藏后，喜欢/收藏的歌曲同时加入本地“我的收藏”（默认关闭）
    var favoriteSyncLocal: Boolean
        get() = _favoriteSyncLocal
        set(value) {
            _favoriteSyncLocal = value
            prefs.edit().putBoolean(Keys.FAVORITE_SYNC_LOCAL, value).apply()
        }
    private var _favoriteSyncLocal: Boolean by mutableStateOf(
        prefs.getBoolean(Keys.FAVORITE_SYNC_LOCAL, false)
    )

    var uiDensityScale: Float
        get() = _uiDensityScale
        set(value) {
            _uiDensityScale = value
            prefs.edit().putFloat(Keys.UI_DENSITY_SCALE, value).apply()
        }
    private var _uiDensityScale: Float by mutableFloatStateOf(prefs.getFloat(Keys.UI_DENSITY_SCALE, 1.0f))

    var bottomBarHeightScale: Float
        get() = _bottomBarHeightScale
        set(value) {
            _bottomBarHeightScale = value
            prefs.edit().putFloat(Keys.BOTTOM_BAR_HEIGHT_SCALE, value).apply()
        }
    private var _bottomBarHeightScale: Float by mutableFloatStateOf(
        // 2026-10 起默认 85%；用户动过这个设置（prefs 已有 key）则保持其自己的值
        prefs.getFloat(Keys.BOTTOM_BAR_HEIGHT_SCALE, 0.8f)
    )

    var playbackServiceIdleShutdownMinutes: Int
        get() = _playbackServiceIdleShutdownMinutes
        set(value) {
            _playbackServiceIdleShutdownMinutes = value
            prefs.edit().putInt(Keys.PLAYBACK_SERVICE_IDLE_SHUTDOWN_MINUTES, value).apply()
        }
    private var _playbackServiceIdleShutdownMinutes: Int by mutableIntStateOf(
        prefs.getInt(Keys.PLAYBACK_SERVICE_IDLE_SHUTDOWN_MINUTES, 0)
    )

    var maxCacheSizeBytes: Long
        get() = _maxCacheSizeBytes
        set(value) {
            _maxCacheSizeBytes = value
            prefs.edit().putLong(Keys.MAX_CACHE_SIZE_BYTES, value).apply()
        }
    private var _maxCacheSizeBytes: Long by mutableStateOf(
        prefs.getLong(Keys.MAX_CACHE_SIZE_BYTES, 1024L * 1024 * 1024)
    )

    // ==================== USB DAC ====================

    var usbExclusivePlayback: Boolean
        get() = _usbExclusivePlayback
        set(value) {
            _usbExclusivePlayback = value
            prefs.edit().putBoolean(Keys.USB_EXCLUSIVE_PLAYBACK, value).apply()
        }
    private var _usbExclusivePlayback: Boolean by mutableStateOf(
        prefs.getBoolean(Keys.USB_EXCLUSIVE_PLAYBACK, true)
    )

    var usbExclusiveSampleRate: Int
        get() = _usbExclusiveSampleRate
        set(value) {
            _usbExclusiveSampleRate = value
            prefs.edit().putInt(Keys.USB_EXCLUSIVE_SAMPLE_RATE, value).apply()
        }
    private var _usbExclusiveSampleRate: Int by mutableIntStateOf(
        prefs.getInt(Keys.USB_EXCLUSIVE_SAMPLE_RATE, 48000)
    )

    var usbExclusiveBitDepth: Int
        get() = _usbExclusiveBitDepth
        set(value) {
            _usbExclusiveBitDepth = value
            prefs.edit().putInt(Keys.USB_EXCLUSIVE_BIT_DEPTH, value).apply()
        }
    private var _usbExclusiveBitDepth: Int by mutableIntStateOf(
        prefs.getInt(Keys.USB_EXCLUSIVE_BIT_DEPTH, 16)
    )

    // ==================== 通用 ====================

    fun contains(key: String): Boolean = prefs.contains(key)

    fun getBoolean(key: String, default: Boolean): Boolean = prefs.getBoolean(key, default)

    fun getString(key: String, default: String?): String? = prefs.getString(key, default)

    // ==================== 自动更新 ====================

    var autoCheckUpdateDialog: Boolean
        get() = _autoCheckUpdateDialog
        set(value) {
            _autoCheckUpdateDialog = value
            prefs.edit().putBoolean(Keys.AUTO_CHECK_UPDATE_DIALOG, value).apply()
        }
    private var _autoCheckUpdateDialog: Boolean by mutableStateOf(
        prefs.getBoolean(Keys.AUTO_CHECK_UPDATE_DIALOG, true)
    )

    fun getInt(key: String, default: Int): Int = prefs.getInt(key, default)

    fun getFloat(key: String, default: Float): Float = prefs.getFloat(key, default)

    fun putString(key: String, value: String?) {
        prefs.edit().putString(key, value).apply()
    }

    fun putBoolean(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
    }

    fun putInt(key: String, value: Int) {
        prefs.edit().putInt(key, value).apply()
    }

    fun putFloat(key: String, value: Float) {
        prefs.edit().putFloat(key, value).apply()
    }

    fun remove(key: String) {
        prefs.edit().remove(key).apply()
    }

    // ==================== 新版本默认设置（V8） ====================

    init {
        applyReleaseDefaultsV8()
    }

    /**
     * 本版本只强制「新增的功能选项」到默认值，其余用户已有设置一律不动：
     * - 收藏到酷狗 / 网易云 / QQ：强制默认开启；
     * - 本版本新增的外观选项：底栏指示器、页面样式、通知栏退出按钮；
     * - 本版本新增的壁纸增强选项（仅当用户已设置壁纸时）：浅色提亮 0.5 / 深色压暗 0.15 /
     *   自动保证文字清晰开 / 动效播放开 / 视频声音 0；不动用户自己调的图片位置、缩放，
     *   不动壁纸图片与壁纸库、不透明度、模糊度等旧设置；没设置壁纸的用户完全不动；
     * - 桌面图标选择、播放音量/速度、账号卡平台等一律不动。
     * 放在类末尾：此时所有属性都已声明初始化，可以直接用 setter 同步更新内存状态 + prefs。
     */
    private fun applyReleaseDefaultsV8() {
        if (prefs.getBoolean(Keys.SETTINGS_DEFAULT_V8, false)) return
        // 收藏开关：强制默认开启
        favoriteToKugou = true
        favoriteToNetease = true
        favoriteToQq = true
        // 本版本新增的外观/通用选项
        bottomBarIndicator = true
        bottomBarIndicatorScale = false
        minePageStyle = "centered"
        prefs.edit().putBoolean(Keys.NOTIFICATION_EXIT_BUTTON, true).apply()
        // 本版本新增的壁纸增强选项：只对已设置壁纸的用户生效，且只重置「文字清晰/色调/动效/声音」
        // 这些新功能设置；用户自己调的图片位置、缩放（bg_offset_x/y、bg_zoom）以及
        // 旧设置（壁纸图片、不透明度、模糊度）一律不动；没设置壁纸的用户完全不动。
        val hasWallpaper = !prefs.getString(Keys.BG_IMAGE_PATH, null).isNullOrBlank() ||
            prefs.getString("applied_wallpaper_id", null)?.isNotBlank() == true
        if (hasWallpaper) {
            bgToneLight = 0.5f
            bgToneDark = 0.15f
            bgAutoClarity = true
            bgPlayMotion = true
            bgVideoVolume = 0f
        }
        // 自动备份：强制默认开启，周期 3 天一次
        prefs.edit()
            .putBoolean("auto_backup_enabled", true)
            .putInt("auto_backup_interval_days", 3)
            .apply()
        prefs.edit().putBoolean(Keys.SETTINGS_DEFAULT_V8, true).apply()
    }
}
