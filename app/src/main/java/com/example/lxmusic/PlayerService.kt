@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.example.lxmusic

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.database.ContentObserver
import android.hardware.usb.UsbManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.example.lxmusic.audio.eq.EqualizerController
import com.example.lxmusic.util.AudioReactive
import com.example.lxmusic.util.MeshSpectrumProvider
import com.example.lxmusic.util.PlaybackVolumeBalanceState
import com.example.lxmusic.util.PlaybackVolumeNormalizationState
import com.example.lxmusic.util.StereoBalanceAudioProcessor
import com.example.lxmusic.util.UsbAudioManager
import com.example.lxmusic.util.UsbRoutingAudioSink
import com.example.lxmusic.util.VolumeNormalizationAudioProcessor
import com.example.lxmusic.usb.UsbExclusiveLog
import com.example.lxmusic.usb.UsbExclusivePermissionManager
import com.example.lxmusic.usb.sink.UsbExclusiveAudioSink
import com.example.lxmusic.usb.session.UsbExclusiveSessionController
import com.example.lxmusic.usb.system.UsbExclusiveBackgroundAudioAnchor
import com.example.lxmusic.usb.system.UsbExclusiveVolumeRoutingSession
import com.example.lxmusic.usb.system.shouldRunUsbExclusiveBackgroundAudioAnchor
import com.example.lxmusic.usb.device.listUsbAudioDevices
import com.example.lxmusic.usb.device.hasUsbExclusivePermission
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow

/** 睡眠定时状态：UI 直接 collect（companion 静态流，不随页面关闭/ViewModel 销毁丢失） */
data class SleepTimerUiState(
    val active: Boolean = false,     // 有定时任务（倒计时中或延长中）
    val extending: Boolean = false,  // 已到点、等待当前歌播完
    val remainingMs: Long = 0L,      // 倒计时剩余
    val totalMs: Long = 0L           // 本次定时总时长
)

class PlayerService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var usbRoutingSink: UsbRoutingAudioSink? = null
    private var usbExclusiveSink: UsbExclusiveAudioSink? = null
    private var idleHandler: Handler? = null
    private var idleShutdownRunnable: Runnable? = null
    private var settingsChangeReceiver: BroadcastReceiver? = null
    private var noisyReceiver: BroadcastReceiver? = null
    private var usbAttachReceiver: BroadcastReceiver? = null
    private var screenOffReceiver: BroadcastReceiver? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var volumeFadeJob: Job? = null
    // 内部暂停（焦点丢失等）不淡出
    private var suppressPauseFade = false
    // 交叉淡化后等待下一次真正出声时淡入
    private var pendingCrossfadeIn = false
    // 暂时性焦点丢失：保留焦点租约并在恢复时续播
    private var keepFocusOnPause = false
    private var resumeAfterTransientFocusLoss = false
    // 其它应用播放监测（焦点兜底）：系统播放配置回调
    private var audioPlaybackCallback: AudioManager.AudioPlaybackCallback? = null
    private var lastPlaybackConfigs: List<AudioPlaybackConfiguration> = emptyList()
    private var otherAppBaseline = -1
    private var otherAppCheckPending = false
    private var otherAppCalibratedAtMs = 0L
    private var noisyConfirmAttempts = 0
    private var noisyPausePending = false
    private var lastUsbExclusiveSetting = false
    private var volumeObserver: ContentObserver? = null
    private var volumeChangeReceiver: BroadcastReceiver? = null
    private var lastUsbRouteRebuildAtMs = 0L
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var routingRefreshJob: Job? = null

    companion object {
        const val CHANNEL_ID = "lxmusic_playback_channel"
        const val CHANNEL_NAME = "音乐播放"
        const val CHANNEL_DESCRIPTION = "音乐播放控制通知"
        const val NOTIFICATION_ID = 1001

        /**
         * 睡眠定时静态入口：UI 经 ViewModel 调用，直取存活的 PlayerService 实例。
         * 播放器页面/菜单打开时 ViewModel 的 MediaController 必然绑定着服务，实例一定存在；
         * 播放中场景下服务是前台 started 状态，退出 App 后定时照常生效。
         */
        fun startSleepTimerStatic(minutes: Int, extend: Boolean): Boolean {
            val service = anchorServiceInstance ?: return false
            service.armSleepTimer(minutes, extend)
            return true
        }

        /** 手动取消入口：服务不存活时本地也没有定时任务可清，静默即可 */
        fun cancelSleepTimerStatic() {
            anchorServiceInstance?.cancelSleepTimer()
        }

        /** 当前解码音频格式（采样率/位深/编码），UI 经 ViewModel 轮询读取 */
        @Volatile
        var lastAudioFormat: androidx.media3.common.Format? = null

        /** 睡眠定时状态：UI 直接 collect（静态流不随页面关闭/ViewModel 销毁丢失） */
        val sleepTimerFlow = MutableStateFlow(SleepTimerUiState())

        @Volatile
        private var appInForeground = true

        @Volatile
        private var anchorServiceInstance: PlayerService? = null

        /** MainActivity 前台状态变化时通知（驱动后台音频锚点） */
        fun setAppInForeground(foreground: Boolean) {
            appInForeground = foreground
            anchorServiceInstance?.updateBackgroundAnchor()
        }
    }

    private fun usbExclusivePlaybackActive(): Boolean {
        return getSharedPreferences("settings", Context.MODE_PRIVATE)
            .getBoolean("usb_exclusive_playback", false) &&
            UsbExclusiveSessionController.hasOpenSession() &&
            UsbExclusiveSessionController.isNativeTransportStarted()
    }

    /** 独占是否激活（开关开启且 native 会话已打开） */
    private fun usbExclusiveActive(): Boolean {
        return getSharedPreferences("settings", Context.MODE_PRIVATE)
            .getBoolean("usb_exclusive_playback", false) &&
            UsbExclusiveSessionController.hasOpenSession()
    }

    /** 内置扬声器设备（独占激活时系统路由的落脚点） */
    private fun builtInSpeakerOutput(): AudioDeviceInfo? {
        return runCatching {
            (getSystemService(Context.AUDIO_SERVICE) as? AudioManager)
                ?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                ?.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
        }.getOrNull()
    }

    /**
     * 独占激活时把系统路由钉到内置扬声器：native libusb 直驱 USB DAC 期间，
     * 系统侧 DefaultAudioSink 再被 setPreferredDevice 到 USB DAC 会与 libusb
     * 双主体并发写同一等时端点 → 等时包错误 → 前台沙沙声（后台正常是因为
     * 后台锚点把系统流钉到了内置输出）。独占未激活/回退时延迟恢复 USB 路由
     * （系统 HAL 重新接管 USB DAC 是异步的，立即切回会导致 AudioTrack
     * 配置到未就绪的 DAC → 扬声器异响）。
     */
    private fun refreshUsbRouteForExclusiveState() {
        val exclusive = usbExclusiveActive()
        if (exclusive) {
            usbRoutingSink?.setForceBuiltInOutput(true, builtInSpeakerOutput())
        } else {
            usbRoutingSink?.setForceBuiltInOutput(false)
            scheduleUsbRouteRestore()
        }
    }

    private var usbRouteRestorePending = false

    /** 独占关闭后延迟恢复 USB 路由（去重，约 2s 一次） */
    private fun scheduleUsbRouteRestore() {
        if (usbRouteRestorePending) return
        usbRouteRestorePending = true
        idleHandler?.postDelayed({
            usbRouteRestorePending = false
            runCatching { usbRoutingSink?.refreshUsbDevice() }
        }, 2_000L)
    }

    /**
     * USB 音频锚点：独占会话激活期间（不分前后台、不分播放/暂停）通过系统
     * AudioTrack 播放载波，把系统混音输出钉到内置扬声器，让系统侧离开 USB DAC
     * ——消除与 libusb 双写同一等时端点造成的 iso 包错误（前台沙沙声）。
     * 暂停时传输仍在跑（软静音发静音包），若锚点随 isPlaying 释放，系统侧会
     * 重新接管 DAC 与 libusb 双写 → 暂停期间 iso 错误持续累积（日志：暂停时
     * isoPacketErrors 21→57）。条件放宽为"会话已打开"即可，独占关闭才停止。
     */
    private fun updateBackgroundAnchor() {
        val shouldRun = shouldRunUsbExclusiveBackgroundAudioAnchor(
            appInForeground = appInForeground,
            serviceForeground = mediaSession?.player?.isPlaying == true,
            usbExclusivePlaybackActive = usbExclusiveActive()
        )
        if (shouldRun) {
            UsbExclusiveBackgroundAudioAnchor.start(this, "usb_exclusive_active")
        } else {
            UsbExclusiveBackgroundAudioAnchor.stop("usb_exclusive_inactive_or_idle")
        }
    }

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        anchorServiceInstance = this
        idleHandler = Handler(Looper.getMainLooper())

        // 创建通知渠道（Android 8.0+ 必需）
        createNotificationChannel()

        val prefs = getSharedPreferences("settings", Context.MODE_PRIVATE)
        lastUsbExclusiveSetting = prefs.getBoolean("usb_exclusive_playback", false)

        // 监听设置变更：USB 独占开关切换时刷新音频路由，空闲退出分钟数变更时重新调度
        val settingsFilter = IntentFilter("com.example.lxmusic.SETTINGS_CHANGED")
        settingsChangeReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                refreshUsbRouteForExclusiveState()
                // 延迟二次刷新：native 独占会话关闭后内核驱动重新挂载是异步的，
                // USB 设备需要几百毫秒才会回到 AudioManager 列表
                idleHandler?.postDelayed({
                    runCatching { refreshUsbRouteForExclusiveState() }
                }, 400L)
                // USB 独占开关变化：重建播放管线（stop → prepare 触发 sink 重新 configure）
                val usbEnabled = prefs.getBoolean("usb_exclusive_playback", false)
                if (usbEnabled != lastUsbExclusiveSetting) {
                    lastUsbExclusiveSetting = usbEnabled
                    rebuildPlaybackRoute()
                }
                updateBackgroundAnchor()
                updateUsbExclusiveVolumeRouting()
                // 焦点策略 / 淡入淡出开关切换后立即生效
                refreshAudioFocusPolicy()
                // 同步 USB 插入自动响应 alias 状态
                applyComponentStateForAttachHandling(prefs)
            }
        }
        // Android 13+（targetSdk>=33）注册非系统广播必须声明 exported flag，否则抛
        // SecurityException——此前被 runCatching 吞掉，接收器从未注册成功：
        // 设置页的 USB 独占开关/焦点策略/淡入淡出变更对运行中的服务全部失效。
        runCatching {
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(settingsChangeReceiver, settingsFilter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(settingsChangeReceiver, settingsFilter)
            }
        }

        // USB 设备拔插监听：拔出熔断 + 插入解除熔断
        val usbFilter = IntentFilter().apply {
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        usbAttachReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                        val device = if (Build.VERSION.SDK_INT >= 33) {
                            intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, android.hardware.usb.UsbDevice::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
                        }
                        UsbExclusiveSessionController.handleUsbDeviceDetached(device)
                        updateBackgroundAnchor()
                        updateUsbExclusiveVolumeRouting()
                        // 拔出后刷新路由（设备从 AudioManager 消失 → 回到默认输出）
                        usbRoutingSink?.refreshUsbDevice()
                        // 拔出后若正在独占播放：停止（保留意图，等待重插恢复由用户触发）
                        if (lastUsbExclusiveSetting) {
                            mediaSession?.player?.pause()
                        }
                    }
                    UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                        UsbExclusiveSessionController.handleUsbDeviceAttached(this@PlayerService)
                        updateBackgroundAnchor()
                        updateUsbExclusiveVolumeRouting()
                        // 插入后延迟刷新路由：等系统 USB 音频 HAL 完成探测、
                        // 设备进入 AudioManager 列表后再 setPreferredDevice，
                        // 否则系统路径会继续走扬声器
                        idleHandler?.postDelayed({
                            runCatching { usbRoutingSink?.refreshUsbDevice() }
                        }, 400L)
                        if (lastUsbExclusiveSetting) {
                            // 自动请求权限（对齐 NeriPlayer：插入即授权，3s 冷却限流）
                            UsbExclusivePermissionManager.register(this@PlayerService)
                            val devices = listUsbAudioDevices(this@PlayerService)
                            val unpermitted = devices.firstOrNull {
                                !it.hasUsbExclusivePermission(this@PlayerService)
                            }
                            if (unpermitted != null) {
                                UsbExclusivePermissionManager.requestPermission(
                                    this@PlayerService,
                                    unpermitted
                                )
                            }
                            // 插入/授权后不重建播放管线：stop→seekTo→prepare 会打断当前状态，
                            // 即使播放器处于暂停也会触发渲染器预滚喂数据 → native 传输启动出声
                            // （"暂停中却自动播放、显示暂停但声音在播"）。独占会话由用户
                            // 主动播放/切歌时 sink.configure 自然打开，无需此处干预。
                        }
                    }
                }
            }
        }
        if (Build.VERSION.SDK_INT >= 33) {
            runCatching {
                registerReceiver(usbAttachReceiver, usbFilter, Context.RECEIVER_NOT_EXPORTED)
            }
        } else {
            runCatching {
                registerReceiver(usbAttachReceiver, usbFilter)
            }
        }

        // 蓝牙/耳机断开自动停止（对齐 Neri：采样确认防误判）
        if (prefs.getBoolean("playback_bluetooth_stop", true)) {
            val noisyFilter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            noisyReceiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    handleBecomingNoisy()
                }
            }
            if (Build.VERSION.SDK_INT >= 33) {
                runCatching {
                    registerReceiver(noisyReceiver, noisyFilter, Context.RECEIVER_NOT_EXPORTED)
                }
            } else {
                runCatching {
                    registerReceiver(noisyReceiver, noisyFilter)
                }
            }
        }

        // 息屏且未在播放时主动关闭 USB 独占会话：
        // 手机深睡后 USB 设备会被内核挂起/复位，libusb 会话跨休眠会挂死
        // （之后点歌永远加载、开关无效，只有拔线才能恢复），息屏关闭可避免跨休眠持有。
        screenOffReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action != Intent.ACTION_SCREEN_OFF) return
                if (UsbExclusiveSessionController.isNativeTransportStarted()) {
                    // 正在独占播放：wakelock 持有中，不会深睡，保持会话
                    return
                }
                if (UsbExclusiveSessionController.hasOpenSession()) {
                    UsbExclusiveLog.i(
                        "LxUsbSession",
                        "screen off, closing idle exclusive session"
                    )
                    UsbExclusiveSessionController.forceStopAllSessions()
                }
            }
        }
        val screenOffFilter = IntentFilter(Intent.ACTION_SCREEN_OFF)
        runCatching {
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(screenOffReceiver, screenOffFilter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                registerReceiver(screenOffReceiver, screenOffFilter)
            }
        }

        // 同步响度均衡 / 声道平衡状态（AudioProcessor 全局状态，实时生效）
        PlaybackVolumeNormalizationState.updateEnabled(
            prefs.getBoolean("playback_volume_normalization", false)
        )
        PlaybackVolumeBalanceState.update(prefs.getFloat("playback_volume_balance", 0f))

        // 系统音量观察（USB 独占时系统音量² 驱动 native 增益）
        setupVolumeObserver()

        // 恢复上次保存的独占音量（设置页滑杆保存；默认 -40dB）
        UsbExclusiveSessionController.setPlayerVolume(
            prefs.getFloat("usb_exclusive_player_volume", 1f / 3f).coerceIn(0f, 1f)
        )

        // 同步 USB 插入自动响应组件状态
        applyComponentStateForAttachHandling(prefs)

        // 音频焦点（播放时按设置持有；自动暂停开关默认开启）
        setupAudioFocus()
        // 其它应用播放监测：MIUI 等 ROM 忽略焦点请求时的兜底
        setupOtherAppPlaybackWatch()

        // 高解析度输出（重启生效）
        val highResolution = prefs.getBoolean("playback_high_res", false)

        // 设置通知提供者，使用应用图标
        val notificationProvider = DefaultMediaNotificationProvider(this).apply {
            setSmallIcon(R.mipmap.ic_launcher_foreground)
        }
        setMediaNotificationProvider(notificationProvider)

        val dataSourceFactory = SongDataSource.Factory()
        val mediaSourceFactory = ProgressiveMediaSource.Factory(dataSourceFactory)

        // 支持 USB DAC 路由：覆写 buildAudioSink，把输出直通到 USB 音频设备
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): androidx.media3.exoplayer.audio.AudioSink {
                // 处理链：响度均衡 → 声道平衡 → 可视化 Tee
                // （分流 PCM 到 AudioReactive 音量/鼓点 + MeshSpectrumProvider 三频段频谱）
                val volumeNormalization = VolumeNormalizationAudioProcessor()
                val balance = StereoBalanceAudioProcessor()
                val tee = TeeAudioProcessor(MeshSpectrumProvider.pcmSink)
                val delegate = DefaultAudioSink.Builder(context)
                    .setAudioProcessors(
                        arrayOf<AudioProcessor>(volumeNormalization, balance, tee)
                    )
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .build()
                // 系统路由：只要检测到 USB 音频设备就路由到它（与独占开关无关）。
                // 独占开关只决定是否走 native 直驱；即使独占未启用/回退，
                // 声音也应从 USB DAC 耳机出来，而不是手机扬声器。
                val routingSink = UsbRoutingAudioSink(delegate) {
                    UsbAudioManager.currentUsbAudioDevice(this@PlayerService)
                }
                routingSink.refreshUsbDevice()
                usbRoutingSink = routingSink
                // USB 独占装饰器：开启时绕过系统 sink 直驱 USB 设备
                val exclusiveSink = UsbExclusiveAudioSink(
                    context = this@PlayerService,
                    fallbackSink = routingSink
                )
                usbExclusiveSink = exclusiveSink
                return exclusiveSink
            }
        }

        // 高解析度输出：优先 float 输出（32-bit，重启生效）
        if (highResolution) {
            runCatching { renderersFactory.setEnableAudioFloatOutput(true) }
        }

        val player = ExoPlayer.Builder(this)
            .setRenderersFactory(renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .build()

        // ===== 声音设置恢复：音量 / 变速变调 / 跳过静音 =====
        // 与 PlayerViewModel 共用 "playback" prefs，重启服务后设置不丢
        val soundPrefs = getSharedPreferences("playback", Context.MODE_PRIVATE)
        val savedVolume = soundPrefs.getFloat(KEY_SOUND_VOLUME, 1f).coerceIn(0f, 1f)
        val savedSpeed = soundPrefs.getFloat(KEY_SOUND_SPEED, 1f)
            .coerceIn(MIN_SOUND_SPEED, MAX_SOUND_SPEED)
        val savedPitch = soundPrefs.getFloat(KEY_SOUND_PITCH, 1f)
            .coerceIn(MIN_SOUND_SPEED, MAX_SOUND_SPEED)
        val savedFixedPitch = soundPrefs.getBoolean(KEY_SOUND_FIXED_PITCH, true)
        player.volume = savedVolume
        runCatching {
            player.playbackParameters = androidx.media3.common.PlaybackParameters(
                savedSpeed,
                if (savedFixedPitch) savedSpeed else savedPitch
            )
        }
        runCatching {
            player.skipSilenceEnabled = soundPrefs.getBoolean(KEY_SOUND_SKIP_SILENCE, false)
        }

        // 均衡器：读设置 + 绑定当前播放会话（会话 id 变化时由 Player.Listener 重新绑定）
        EqualizerController.initialize(this)
        EqualizerController.attachSession(player.audioSessionId)

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        // 会话侧播放器：
        // 1) 改写 seekToPrevious 的 Media3 默认语义（3 秒后重播当前曲），
        //    使通知栏/蓝牙耳机按键的"上一首"始终切上一曲，与 UI 端 playPrevious 一致；
        // 2) 淡入淡出 / 交叉淡化统一在服务侧拦截——UI、通知栏、锁屏、蓝牙按键
        //    都走同一条链路（之前只在 UI 的 ViewModel 里做，通知栏切歌听不到效果）。
        val sessionPlayer = object : ForwardingPlayer(player) {
            private fun pauseNow() = super.pause()
            private fun nextNow() = super.seekToNext()
            private fun nextItemNow() = super.seekToNextMediaItem()
            private fun previousNow() =
                if (hasPreviousMediaItem()) super.seekToPreviousMediaItem() else super.seekTo(0, 0)
            private fun previousItemNow() = super.seekToPreviousMediaItem()

            override fun pause() {
                // 焦点丢失 / 服务重建等内部暂停不做淡出
                if (suppressPauseFade || !isPlaying) {
                    super.pause()
                    return
                }
                val duration = fadeDurationMs()
                if (!playbackFadeEnabled() || duration <= 0) {
                    super.pause()
                    return
                }
                fadeOutThen(duration) { pauseNow() }
            }

            override fun seekToNext() {
                switchWithCrossfade { nextNow() }
            }

            override fun seekToNextMediaItem() {
                switchWithCrossfade { nextItemNow() }
            }

            override fun seekToPrevious() {
                switchWithCrossfade { previousNow() }
            }

            override fun seekToPreviousMediaItem() {
                switchWithCrossfade { previousItemNow() }
            }
        }
        mediaSession = MediaSession.Builder(this, sessionPlayer)
            .setSessionActivity(pendingIntent)
            .setCallback(object : MediaSession.Callback {
                // 自定义会话命令必须在连接时声明，否则控制器发送会被拒绝
                override fun onConnect(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo
                ): MediaSession.ConnectionResult {
                    // 通知栏/车机控制器保持默认连接结果（默认自定义布局由父类处理）
                    if (session.isMediaNotificationController(controller) ||
                        session.isAutomotiveController(controller) ||
                        session.isAutoCompanionController(controller)
                    ) {
                        return super.onConnect(session, controller)
                    }
                    val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                        .buildUpon()
                        .add(SessionCommand(ACTION_SET_SKIP_SILENCE, android.os.Bundle.EMPTY))
                        .build()
                    return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                        .setAvailableSessionCommands(sessionCommands)
                        .build()
                }

                // 「跳过静音」不在 Player/MediaController 公开接口里，通过会话自定义命令下发
                override fun onCustomCommand(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    customCommand: SessionCommand,
                    args: android.os.Bundle
                ): com.google.common.util.concurrent.ListenableFuture<SessionResult> {
                    if (customCommand.customAction == ACTION_SET_SKIP_SILENCE) {
                        runCatching {
                            player.skipSilenceEnabled = args.getBoolean("enabled", false)
                        }
                        return com.google.common.util.concurrent.Futures.immediateFuture(
                            SessionResult(SessionResult.RESULT_SUCCESS)
                        )
                    }
                    return super.onCustomCommand(session, controller, customCommand, args)
                }
            })
            .build()

        // 添加播放器监听器，确保播放时启动前台服务 + 暂停时调度空闲退出
        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
                lastAudioFormat = null
                // 每首歌重新统计响度，避免上一首的积分 RMS 拖慢下一首的增益收敛
                PlaybackVolumeNormalizationState.resetForNewTrack()
                // 睡眠定时延长态：自然播完（含单曲循环点）→ 暂停兑现；
                // 手动切歌/跨歌 seek → 取消定时并告知
                if (sleepTimerFlow.value.extending) {
                    if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                        fulfillSleepTimer()
                    } else {
                        cancelSleepTimer()
                        Toast.makeText(applicationContext, "睡眠定时已取消", Toast.LENGTH_LONG).show()
                    }
                }
            }

            override fun onEvents(p: Player, events: Player.Events) {
                // 更新当前解码音频格式（采样率/位深/编码/码率），供播放器页显示
                var sourceFormat: androidx.media3.common.Format? = null
                for (group in p.currentTracks.groups) {
                    if (group.type == androidx.media3.common.C.TRACK_TYPE_AUDIO && group.isSelected) {
                        sourceFormat = group.getTrackFormat(0)
                        break
                    }
                }
                if (sourceFormat != null) {
                    lastAudioFormat = sourceFormat
                }
            }

            // 播放会话 id 变化（首次出声 / 音频轨道重建）→ 重新绑定均衡器
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                EqualizerController.attachSession(audioSessionId)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    cancelIdleShutdown()
                    // 播放时刷新系统路由：USB 音频设备可能晚注册（内核驱动
                    // 重新挂载/系统 HAL 探测），确保系统路径从小尾巴耳机出声
                    usbRoutingSink?.refreshUsbDevice()
                    // 独占激活时系统路由钉内置扬声器（避免与 libusb 双写 USB DAC 等时端点）
                    refreshUsbRouteForExclusiveState()
                    // 需要接收"其他应用开始播放"的通知，必须先持有音频焦点：
                    // 自动暂停（默认开）/ 抢占焦点 / USB 独占任一开启都要持有
                    if (shouldHoldAudioFocus() || usbExclusiveActive()) {
                        acquireAudioFocus()
                    }
                    // 播放期间每 3s 轮询刷新路由：覆盖设备晚注册/重新注册场景，
                    // 避免独占回退后系统路径落回扬声器
                    routingRefreshJob?.cancel()
                    routingRefreshJob = serviceScope.launch {
                        while (true) {
                            delay(3000)
                            if (mediaSession?.player?.isPlaying != true) break
                            runCatching { refreshUsbRouteForExclusiveState() }
                            // 兜底同步锚点：自动恢复播放时 onIsPlayingChanged 早于 native
                            // 会话打开（hasOpenSession=false），锚点未启动 → 系统侧与 libusb
                            // 双写 USB DAC → iso 错误 → 沙沙声。轮询兜底让会话打开后
                            // 3s 内自动启动锚点（把系统流钉到内置扬声器）。
                            runCatching { updateBackgroundAnchor() }
                        }
                    }
                    // 独占已开启但 USB 未授权：播放时请求（前台服务场景弹窗可靠显示），
                    // 授权成功后 PlayerService 的权限接收器会自动重试独占打开
                    val prefs = getSharedPreferences("settings", Context.MODE_PRIVATE)
                    if (prefs.getBoolean("usb_exclusive_playback", false)) {
                        UsbExclusivePermissionManager.register(this@PlayerService)
                        val unpermitted = listUsbAudioDevices(this@PlayerService).firstOrNull {
                            !it.hasUsbExclusivePermission(this@PlayerService)
                        }
                        if (unpermitted != null) {
                            UsbExclusivePermissionManager.requestPermission(
                                this@PlayerService,
                                unpermitted
                            )
                        }
                    }
                    // 淡入：交叉淡化后的新曲用交叉淡化时长，普通起播/恢复用淡入时长
                    startFadeInIfNeeded()
                    // 重新校准"其它应用播放"基线（播放开始后 1.5s，等自身 AudioTrack 稳定）
                    scheduleOtherAppBaseline()
                } else {
                    // 睡眠定时延长态下的手动暂停（含耳机拔出暂停）→ 取消定时并告知。
                    // 定时器自身触发的暂停在 fulfillSleepTimer 里先清状态，不会走到这里。
                    if (sleepTimerFlow.value.extending) {
                        cancelSleepTimer()
                        Toast.makeText(applicationContext, "睡眠定时已取消", Toast.LENGTH_LONG).show()
                    }
                    routingRefreshJob?.cancel()
                    routingRefreshJob = null
                    if (keepFocusOnPause) {
                        // 暂时性丢失：保留焦点租约，焦点恢复后由 GAIN 回调续播
                        keepFocusOnPause = false
                    } else {
                        resumeAfterTransientFocusLoss = false
                        abandonAudioFocus()
                    }
                    scheduleIdleShutdownIfNeeded()
                    resetOtherAppBaseline()
                }
                updateBackgroundAnchor()
                updateUsbExclusiveVolumeRouting()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                updateUsbExclusiveVolumeRouting()
                // 睡眠定时延长态：队列末尾播完不再产生 transition，用 ENDED 兑现
                if (playbackState == Player.STATE_ENDED && sleepTimerFlow.value.extending) {
                    fulfillSleepTimer()
                }
            }
        })
    }

    // ==================== 播放淡入淡出 ====================

    private fun rebuildPlaybackRoute() {
        val player = mediaSession?.player ?: return
        val now = System.currentTimeMillis()
        if (now - lastUsbRouteRebuildAtMs < 500) return
        lastUsbRouteRebuildAtMs = now
        val wasPlaying = player.playWhenReady
        val position = player.currentPosition
        val index = player.currentMediaItemIndex
        serviceScope.launch {
            player.stop()
            delay(400) // 等待 sink/系统音频释放
            if (index >= 0 && player.mediaItemCount > 0) {
                player.seekTo(index, position)
                player.prepare()
                if (wasPlaying) player.play()
            }
            // 重建后按独占状态重新决定系统路由（独占激活 → 钉内置）
            refreshUsbRouteForExclusiveState()
        }
    }

    private fun setupVolumeObserver() {
        val audioManager = getSystemService(AudioManager::class.java)
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                updateUsbSystemVolume()
            }
        }
        volumeObserver = observer
        runCatching {
            contentResolver.registerContentObserver(
                android.provider.Settings.System.CONTENT_URI,
                true,
                observer
            )
        }
        // 广播路径（比 Settings.System 观察更可靠，覆盖部分 ROM 不写设置表的情况）
        // 注：AudioManager.VOLUME_CHANGED_ACTION 在部分新 SDK stub 中隐藏，直接使用常量值
        volumeChangeReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action != "android.media.VOLUME_CHANGED_ACTION") return
                updateUsbSystemVolume()
            }
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(
                    volumeChangeReceiver,
                    IntentFilter("android.media.VOLUME_CHANGED_ACTION"),
                    Context.RECEIVER_NOT_EXPORTED
                )
            } else {
                @Suppress("DEPRECATION")
                registerReceiver(
                    volumeChangeReceiver,
                    IntentFilter("android.media.VOLUME_CHANGED_ACTION")
                )
            }
        }
        updateUsbSystemVolume()
    }

    private fun updateUsbSystemVolume() {
        val audioManager = getSystemService(AudioManager::class.java)
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val fraction = if (audioManager.isStreamMute(AudioManager.STREAM_MUSIC)) {
            0f
        } else {
            audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
        }
        com.example.lxmusic.usb.system.UsbExclusiveSystemVolumeBridge
            .updateSessionVolumeFraction(fraction.coerceIn(0f, 1f))
    }

    private fun applyComponentStateForAttachHandling(prefs: android.content.SharedPreferences) {
        val handlingEnabled = prefs.getBoolean("usb_exclusive_auto_attach_handling", true)
        UsbDeviceAttachHandling.applyComponentState(this, handlingEnabled)
    }

    /**
     * USB 独占音量路由（默认关闭）：独占激活且非比特完美且用户开启时，
     * 用框架 MediaSession + VolumeProvider 接管系统音量（音量键/锁屏条 → native 增益）。
     * 默认走系统音量观察（VOLUME_CHANGED_ACTION 广播）即可生效；框架会话在部分 ROM
     * （如 MIUI）会干扰媒体会话栈导致播放卡顿，故默认关闭，由设置页手动开启。
     */
    private fun updateUsbExclusiveVolumeRouting() {
        val prefs = getSharedPreferences("settings", Context.MODE_PRIVATE)
        val bitPerfect = prefs.getBoolean("usb_exclusive_bit_perfect", false)
        val routingEnabled = prefs.getBoolean("usb_exclusive_system_volume_routing", false)
        val active = routingEnabled &&
            prefs.getBoolean("usb_exclusive_playback", false) &&
            !bitPerfect &&
            UsbExclusiveSessionController.isNativeTransportStarted()
        UsbExclusiveVolumeRoutingSession.refresh(this, active)
        val player = mediaSession?.player
        if (player != null) {
            UsbExclusiveVolumeRoutingSession.syncPlaybackState(
                playing = player.isPlaying,
                positionMs = player.currentPosition
            )
        }
    }

    private fun settingsPrefsForPlayback() =
        getSharedPreferences("settings", Context.MODE_PRIVATE)

    private fun playbackFadeEnabled(): Boolean =
        settingsPrefsForPlayback().getBoolean("playback_fade_in", false)

    private fun fadeDurationMs(): Int =
        settingsPrefsForPlayback().getInt("playback_fade_in_ms", 500).coerceIn(0, 3000)

    private fun crossfadeEnabled(): Boolean =
        settingsPrefsForPlayback().getBoolean("playback_crossfade_next", false)

    private fun crossfadeOutMs(): Int =
        settingsPrefsForPlayback().getInt("playback_crossfade_out_ms", 500).coerceIn(0, 3000)

    private fun crossfadeInMs(): Int =
        settingsPrefsForPlayback().getInt("playback_crossfade_in_ms", 500).coerceIn(0, 3000)

    /** 应用内音量：淡入的终点（不是固定 1f，尊重声音设置里的音量滑杆） */
    private fun userVolume(): Float =
        getSharedPreferences("playback", Context.MODE_PRIVATE)
            .getFloat(KEY_SOUND_VOLUME, 1f)
            .coerceIn(0f, 1f)

    /** 淡出到静音后执行 action（暂停/切歌）。action 在主线程执行 */
    private fun fadeOutThen(durationMs: Int, action: () -> Unit) {
        val player = mediaSession?.player
        if (player == null) return
        volumeFadeJob?.cancel()
        val start = player.volume.coerceIn(0f, 1f)
        if (durationMs <= 0 || start <= 0f) {
            action()
            return
        }
        volumeFadeJob = serviceScope.launch {
            val steps = (durationMs / 40).coerceIn(4, 50)
            val stepDelay = (durationMs / steps).coerceAtLeast(1)
            repeat(steps) { step ->
                delay(stepDelay.toLong())
                if (mediaSession?.player !== player) return@launch
                player.volume = (start * (1f - (step + 1f) / steps)).coerceAtLeast(0f)
            }
            if (mediaSession?.player !== player) return@launch
            player.volume = 0f
            action()
        }
    }

    /** 从当前音量平滑升到用户音量 */
    private fun startFadeIn(durationMs: Int) {
        val player = mediaSession?.player ?: return
        volumeFadeJob?.cancel()
        val target = userVolume()
        if (durationMs <= 0) {
            player.volume = target
            return
        }
        volumeFadeJob = serviceScope.launch {
            val start = player.volume.coerceIn(0f, 1f)
            val steps = (durationMs / 40).coerceIn(4, 50)
            val stepDelay = (durationMs / steps).coerceAtLeast(1)
            repeat(steps) { step ->
                delay(stepDelay.toLong())
                if (mediaSession?.player !== player) return@launch
                player.volume = start + (target - start) * ((step + 1f) / steps)
            }
            if (mediaSession?.player !== player) return@launch
            player.volume = target
        }
    }

    /** 播放开始时的淡入：优先兑现交叉淡化，其次普通淡入；都没开则校正音量 */
    private fun startFadeInIfNeeded() {
        val player = mediaSession?.player ?: return
        if (pendingCrossfadeIn) {
            pendingCrossfadeIn = false
            startFadeIn(crossfadeInMs())
            return
        }
        if (playbackFadeEnabled()) {
            val duration = fadeDurationMs()
            if (duration > 0) {
                startFadeIn(duration)
                return
            }
        }
        // 交叉淡化开启时，切歌后的新曲同样按交叉淡化时长淡入
        // （否则 buffering 结束后的 isPlaying(true) 会把淡入中的音量直接顶满）
        val target = userVolume()
        if (crossfadeEnabled() && player.volume < target - 0.01f) {
            startFadeIn(crossfadeInMs())
            return
        }
        // 上一次淡出可能把音量留在了 0，这里恢复用户音量
        if (player.volume != target) player.volume = target
    }

    /**
     * 交叉淡化切歌：当前曲淡出 → 执行切歌 → 下一首真正出声时淡入。
     * 未开启交叉淡化或当前没在播放时直接切歌（不额外引入延迟）。
     */
    private fun switchWithCrossfade(action: () -> Unit) {
        val player = mediaSession?.player
        if (player == null) return
        if (!crossfadeEnabled() || !player.isPlaying) {
            action()
            return
        }
        pendingCrossfadeIn = true
        fadeOutThen(crossfadeOutMs()) {
            action()
            val p = mediaSession?.player
            if (p != null) {
                p.volume = 0f
                // 本地无缝/快速切歌时 isPlaying 可能不翻转，直接在这里兑现淡入
                if (p.isPlaying && pendingCrossfadeIn) {
                    pendingCrossfadeIn = false
                    startFadeIn(crossfadeInMs())
                }
            }
        }
    }

    // ==================== 蓝牙/耳机断开自动停止 ====================

    private fun handleBecomingNoisy() {
        val player = mediaSession?.player ?: return
        if (!player.playWhenReady) return
        if (noisyPausePending) return
        noisyPausePending = true
        noisyConfirmAttempts = 0
        // 采样确认：3 次采样（间隔 300ms），期间恢复播放则取消
        serviceScope.launch {
            repeat(3) {
                delay(300)
                if (!player.playWhenReady) {
                    noisyPausePending = false
                    return@launch
                }
                noisyConfirmAttempts++
            }
            noisyPausePending = false
            val stillNoisy = !isAudioRouteRestored()
            if (stillNoisy && player.playWhenReady) {
                player.pause()
            }
        }
    }

    private fun isAudioRouteRestored(): Boolean {
        return runCatching {
            val audioManager = getSystemService(AudioManager::class.java)
            val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            // 蓝牙重新连上或用户切回有线输出视为已恢复
            devices.any {
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES
            }
        }.getOrDefault(true)
    }

    // ==================== 音频焦点 ====================

    /** 其它应用播放媒体时自动暂停（默认开启） */
    private fun pauseOnOtherApps(): Boolean =
        settingsPrefsForPlayback().getBoolean("playback_pause_on_other_app", true)

    /** 抢占音频焦点：播放时请求独占焦点，让其它媒体让出声音 */
    private fun preemptFocus(): Boolean =
        settingsPrefsForPlayback().getBoolean("playback_preempt_focus", false)

    /**
     * 是否需要持有音频焦点。要收到"其它应用开始播放"的焦点丢失回调，前提是自己持有焦点，
     * 所以自动暂停和抢占焦点两种策略都需要在播放开始时请求 AUDIOFOCUS_GAIN。
     */
    private fun shouldHoldAudioFocus(): Boolean = pauseOnOtherApps() || preemptFocus()

    private fun setupAudioFocus() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            // 被系统要求压低音量时直接暂停，而不是继续以低音量播放
            .setWillPauseWhenDucked(true)
            .setOnAudioFocusChangeListener(
                { change -> handleAudioFocusChange(change) },
                Handler(Looper.getMainLooper())
            )
            .build()
        audioFocusRequest = focusRequest
    }

    /**
     * 焦点变化：
     * - LOSS / LOSS_TRANSIENT：其它应用要出声。自动暂停开启时暂停（默认行为）；
     *   暂时性丢失保留焦点租约，焦点回来时续播；永久性丢失放弃焦点，等待用户手动播放。
     * - GAIN：解除 USB 独占抑制，暂时性丢失期间暂停的播放自动续播。
     */
    private fun handleAudioFocusChange(change: Int) {
        val player = mediaSession?.player ?: return
        android.util.Log.i(
            "LxMusic",
            "音频焦点变化: $change, playWhenReady=${player.playWhenReady}, " +
                "pauseOnOtherApp=${pauseOnOtherApps()}, preempt=${preemptFocus()}"
        )
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                // 其他 app 接管音频：释放独占会话并抑制重开，
                // 避免 libusb 与系统侧双写 USB DAC 等时端点（包错误/沙沙声）
                usbExclusiveSink?.setFocusInhibited(true)
                if (!pauseOnOtherApps() || !player.playWhenReady) return
                val transient = change != AudioManager.AUDIOFOCUS_LOSS
                keepFocusOnPause = transient
                resumeAfterTransientFocusLoss = transient
                suppressPauseFade = true
                runCatching { player.pause() }
                suppressPauseFade = false
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                usbExclusiveSink?.setFocusInhibited(false)
                if (resumeAfterTransientFocusLoss) {
                    resumeAfterTransientFocusLoss = false
                    if (!player.playWhenReady) player.play()
                }
            }
        }
    }

    /** 设置页切换焦点策略后立即生效（播放中也能改） */
    private fun refreshAudioFocusPolicy() {
        val player = mediaSession?.player ?: return
        if (shouldHoldAudioFocus() || usbExclusiveActive()) {
            if (player.playWhenReady) acquireAudioFocus()
        } else if (!usbExclusiveActive()) {
            abandonAudioFocus()
        }
        // 关闭淡入/交叉淡化后，避免上一次淡出把音量留在 0
        if (!playbackFadeEnabled() && !crossfadeEnabled()) {
            val target = userVolume()
            if (player.volume != target) player.volume = target
        }
        // 自动暂停开关变化：重新校准兜底基线
        if (pauseOnOtherApps()) {
            if (player.isPlaying) scheduleOtherAppBaseline() else resetOtherAppBaseline()
        } else {
            resetOtherAppBaseline()
        }
    }

    fun acquireAudioFocus() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val req = audioFocusRequest ?: return
        runCatching {
            getSystemService(AudioManager::class.java).requestAudioFocus(req)
        }
    }

    fun abandonAudioFocus() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val req = audioFocusRequest ?: return
        runCatching {
            getSystemService(AudioManager::class.java).abandonAudioFocusRequest(req)
        }
    }

    // ==================== 其它应用播放监测（音频焦点兜底） ====================

    private val otherAppCalibrationRunnable = Runnable {
        calibrateOtherAppBaseline()
    }

    private val otherAppConfirmRunnable = Runnable {
        if (!otherAppCheckPending) return@Runnable
        otherAppCheckPending = false
        confirmOtherAppPlayback()
    }

    /**
     * 部分 ROM（如 MIUI/HyperOS 声音助手「忽略音乐焦点请求」开启时）不会向持有焦点的
     * 应用下发 AUDIOFOCUS_LOSS，只靠焦点监听会完全失效。
     * 这里用系统播放配置回调兜底：播放开始后记录"当前活跃媒体播放器数"作为基线，
     * 之后数量增加并持续 1.2s，就判定有其它应用开始播放媒体并暂停。
     *
     * 公开 SDK 的 AudioPlaybackConfiguration 只暴露 getAudioAttributes()，
     * isActive()/getPlayerState() 是 @SystemApi，需要反射读取；UID 会被匿名化成 -1，
     * 无法区分归属，所以用"基线差值"而不是 UID 判断。
     */
    private fun setupOtherAppPlaybackWatch() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val audioManager = getSystemService(AudioManager::class.java)
        val callback = object : AudioManager.AudioPlaybackCallback() {
            override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>) {
                lastPlaybackConfigs = configs.toList()
                evaluateOtherAppPlayback()
            }
        }
        audioPlaybackCallback = callback
        runCatching {
            audioManager.registerAudioPlaybackCallback(
                callback,
                Handler(Looper.getMainLooper())
            )
        }
        refreshPlaybackConfigs()
    }

    @Suppress("DEPRECATION")
    private fun refreshPlaybackConfigs() {
        runCatching {
            lastPlaybackConfigs =
                getSystemService(AudioManager::class.java).activePlaybackConfigurations
        }
    }

    /** 是否为"正在出声的媒体/游戏"播放器（通知音、铃声、导航音不算） */
    private fun isActiveMediaConfig(config: AudioPlaybackConfiguration): Boolean {
        val usage = config.audioAttributes?.usage ?: return false
        if (usage != AudioAttributes.USAGE_MEDIA && usage != AudioAttributes.USAGE_GAME) {
            return false
        }
        // getActivePlaybackConfigurations() 本身只返回活跃配置；isActive 是 @SystemApi，
        // 反射失败时按"活跃"处理，避免少数机型上兜底完全失效
        return runCatching {
            AudioPlaybackConfiguration::class.java
                .getMethod("isActive")
                .invoke(config) as? Boolean
        }.getOrNull() ?: true
    }

    /**
     * 当前活跃媒体播放器数量。USB 独占后台锚点是自己发的无声载波，不能算作其它应用。
     * 若系统把本应用播放器也列进来，基线校准会把这一路抵消掉。
     */
    private fun activeMediaConfigCount(): Int {
        var count = lastPlaybackConfigs.count { isActiveMediaConfig(it) }
        if (UsbExclusiveBackgroundAudioAnchor.isActive()) count--
        return count.coerceAtLeast(0)
    }

    /** 播放开始后重新校准基线：已经存在的其它播放（用户手动覆盖播放）不会被立刻判为抢占 */
    private fun scheduleOtherAppBaseline() {
        // AudioPlaybackConfiguration 是 API 26+；低版本保持纯焦点方案
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        otherAppBaseline = -1
        otherAppCheckPending = false
        idleHandler?.removeCallbacks(otherAppCalibrationRunnable)
        idleHandler?.removeCallbacks(otherAppConfirmRunnable)
        idleHandler?.postDelayed(otherAppCalibrationRunnable, OTHER_APP_CALIBRATE_MS)
    }

    private fun resetOtherAppBaseline() {
        otherAppBaseline = -1
        otherAppCheckPending = false
        idleHandler?.removeCallbacks(otherAppCalibrationRunnable)
        idleHandler?.removeCallbacks(otherAppConfirmRunnable)
    }

    private fun calibrateOtherAppBaseline() {
        val player = mediaSession?.player ?: return
        if (!pauseOnOtherApps() || !player.isPlaying) {
            otherAppBaseline = -1
            return
        }
        refreshPlaybackConfigs()
        otherAppBaseline = activeMediaConfigCount()
        otherAppCalibratedAtMs = SystemClock.elapsedRealtime()
        android.util.Log.i("LxMusic", "其它应用播放基线=$otherAppBaseline")
    }

    private fun evaluateOtherAppPlayback() {
        val player = mediaSession?.player ?: return
        if (!pauseOnOtherApps() || !player.isPlaying || otherAppBaseline < 0) {
            idleHandler?.removeCallbacks(otherAppConfirmRunnable)
            otherAppCheckPending = false
            return
        }
        if (SystemClock.elapsedRealtime() - otherAppCalibratedAtMs < OTHER_APP_CALIBRATE_MS) {
            return
        }
        val others = activeMediaConfigCount() - otherAppBaseline
        if (others <= 0) {
            idleHandler?.removeCallbacks(otherAppConfirmRunnable)
            otherAppCheckPending = false
            return
        }
        if (otherAppCheckPending) return
        otherAppCheckPending = true
        idleHandler?.postDelayed(otherAppConfirmRunnable, OTHER_APP_CONFIRM_MS)
    }

    private fun confirmOtherAppPlayback() {
        val player = mediaSession?.player ?: return
        if (!pauseOnOtherApps() || !player.isPlaying || otherAppBaseline < 0) return
        val count = activeMediaConfigCount()
        val others = count - otherAppBaseline
        if (others <= 0) return
        android.util.Log.i(
            "LxMusic",
            "检测到其它应用正在播放媒体（活跃 $count，基线 $otherAppBaseline），自动暂停"
        )
        // 把基线抬到当前数量，避免同一次播放重复触发
        otherAppBaseline = count
        suppressPauseFade = true
        runCatching { player.pause() }
        suppressPauseFade = false
    }

    // ==================== 暂停后退出播放服务 ====================

    private fun scheduleIdleShutdownIfNeeded() {
        // 睡眠定时进行中：保持服务存活，避免空闲退出把挂起的定时一起带走
        if (sleepTimerFlow.value.active) return
        val player = mediaSession?.player ?: return
        if (player.playWhenReady) return // 仍在播放/缓冲中
        if (player.mediaItemCount == 0) return
        val minutes = getSharedPreferences("settings", Context.MODE_PRIVATE)
            .getInt("playback_service_idle_shutdown_minutes", 0)
        if (minutes <= 0) return
        idleShutdownRunnable?.let { idleHandler?.removeCallbacks(it) }
        val runnable = Runnable {
            // 兜底：调度后用户才挂上睡眠定时的场景，到点也不退出
            if (sleepTimerFlow.value.active) return@Runnable
            val p = mediaSession?.player
            if (p != null && !p.isPlaying && !p.playWhenReady) {
                stopSelf()
            }
        }
        idleShutdownRunnable = runnable
        idleHandler?.postDelayed(runnable, minutes * 60_000L)
    }

    private fun cancelIdleShutdown() {
        idleShutdownRunnable?.let { idleHandler?.removeCallbacks(it) }
        idleShutdownRunnable = null
    }

    // ==================== 睡眠定时 ====================

    private var sleepTimerJob: Job? = null
    private var sleepTimerExtend = false
    private var sleepTimerEndAtElapsedMs = 0L

    /** 启动睡眠定时：协程 500ms 轮询刷新剩余时间，到点按延长开关决定直接暂停或等当前歌播完 */
    private fun armSleepTimer(minutes: Int, extendOnSongEnd: Boolean) {
        cancelSleepTimer()
        sleepTimerExtend = extendOnSongEnd
        val totalMs = minutes * 60_000L
        sleepTimerEndAtElapsedMs = SystemClock.elapsedRealtime() + totalMs
        sleepTimerFlow.value = SleepTimerUiState(
            active = true,
            remainingMs = totalMs,
            totalMs = totalMs
        )
        sleepTimerJob = serviceScope.launch {
            while (true) {
                val remain = sleepTimerEndAtElapsedMs - SystemClock.elapsedRealtime()
                if (remain <= 0) {
                    onSleepTimerFired()
                    return@launch
                }
                sleepTimerFlow.value = sleepTimerFlow.value.copy(remainingMs = remain)
                delay(500)
            }
        }
    }

    /** 手动停止：只清定时，不动播放状态 */
    private fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        sleepTimerExtend = false
        sleepTimerFlow.value = SleepTimerUiState()
    }

    /** 到点：延长开且正在播 → 进入延长态等当前歌播完；否则静默结束并告知 */
    private fun onSleepTimerFired() {
        val player = mediaSession?.player
        if (player != null && player.isPlaying && sleepTimerExtend) {
            sleepTimerFlow.value = sleepTimerFlow.value.copy(extending = true)
            return
        }
        sleepTimerFlow.value = SleepTimerUiState()
        Toast.makeText(applicationContext, "睡眠定时已结束", Toast.LENGTH_LONG).show()
        scheduleIdleShutdownIfNeeded()
    }

    /**
     * 兑现暂停：先清状态再 pause——否则自己触发的暂停会被 onIsPlayingChanged(false)
     * 误判成"延长期间手动暂停"，造成二次取消重复弹提示。
     */
    private fun fulfillSleepTimer() {
        sleepTimerFlow.value = SleepTimerUiState()
        val player = mediaSession?.player
        val wasPlaying = player?.isPlaying == true
        player?.pause()
        Toast.makeText(
            applicationContext,
            if (wasPlaying) "睡眠定时已暂停播放" else "睡眠定时已结束",
            Toast.LENGTH_LONG
        ).show()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = CHANNEL_DESCRIPTION
                setShowBadge(false)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
                // 确保通知不会被系统隐藏
                setBypassDnd(true)
            }

            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
        }
    }

    /*
     * 通知栏/前台服务：完全交给 Media3 的 MediaSessionService + DefaultMediaNotificationProvider 管理。
     * 这里曾额外用 startForeground(NOTIFICATION_ID=1001) 发过一条普通通知，和 Media3 媒体通知
     * 使用同一个 id（DefaultMediaNotificationProvider.DEFAULT_NOTIFICATION_ID=1001）互相覆盖：
     * 切歌时 isPlaying 从 false→true 会把带 MediaStyle 的媒体通知换成没有 MediaSession 的普通通知，
     * 系统媒体卡片（状态栏/锁屏的整块歌曲控件）因此整块消失，随后 Media3 再更新又冒出来。
     * 不要在这里自行 startForeground。
     */

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        anchorServiceInstance = null
        UsbExclusiveBackgroundAudioAnchor.stop("service_destroy")
        cancelSleepTimer()
        cancelIdleShutdown()
        idleHandler?.removeCallbacksAndMessages(null)
        idleHandler = null
        volumeFadeJob?.cancel()
        volumeFadeJob = null
        // 播放期间启动的 3s 路由轮询 Job 与整个 serviceScope：
        // 销毁后最多再跑一轮，对已销毁服务继续调 prefs/USB 路由/锚点
        routingRefreshJob?.cancel()
        routingRefreshJob = null
        serviceScope.cancel()
        abandonAudioFocus()
        audioFocusRequest = null
        runCatching {
            settingsChangeReceiver?.let { unregisterReceiver(it) }
        }
        settingsChangeReceiver = null
        runCatching {
            noisyReceiver?.let { unregisterReceiver(it) }
        }
        noisyReceiver = null
        runCatching {
            usbAttachReceiver?.let { unregisterReceiver(it) }
        }
        usbAttachReceiver = null
        runCatching {
            screenOffReceiver?.let { unregisterReceiver(it) }
        }
        screenOffReceiver = null
        runCatching {
            volumeObserver?.let { contentResolver.unregisterContentObserver(it) }
        }
        volumeObserver = null
        runCatching {
            volumeChangeReceiver?.let { unregisterReceiver(it) }
        }
        volumeChangeReceiver = null
        runCatching {
            audioPlaybackCallback?.let {
                getSystemService(AudioManager::class.java)
                    .unregisterAudioPlaybackCallback(it)
            }
        }
        audioPlaybackCallback = null
        UsbExclusiveVolumeRoutingSession.refresh(this, active = false)
        EqualizerController.release()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }
}

/** 播放开始后等待自身 AudioTrack 稳定再取"其它应用播放"基线 */
private const val OTHER_APP_CALIBRATE_MS = 1_500L
/** 其它应用持续出声多久才判定为抢占 */
private const val OTHER_APP_CONFIRM_MS = 1_200L
