package com.example.lxmusic

import android.app.Application
import android.content.ComponentName
import android.content.pm.PackageManager

/**
 * 应用入口：启动时同步 USB 插入自动响应组件状态
 */
class LxMusicApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        applyUsbAttachHandlingComponentState()
        // 桌面图标：注册生命周期监听，并修复上次被中断/重启回滚的 alias 状态
        runCatching { com.example.lxmusic.appicon.LauncherIconManager.install(this) }
        // 定时自动备份自愈：开关开着但周期任务被系统清理/重装丢失时补建（KEEP 策略不会重置计时）
        runCatching { com.example.lxmusic.backup.AutoBackupScheduler.ensureScheduled(this) }
        // 均衡器：提前读取设置并探测可选音效（引擎要等播放会话建立后才挂载）
        runCatching { com.example.lxmusic.audio.eq.EqualizerController.initialize(this) }
    }

    /**
     * 同步 activity-alias 启用/禁用状态：
     * 用户在设置页关闭"自动响应 USB 插入"后，alias 被禁用，系统不再在插入小尾巴时拉起应用。
     */
    fun applyUsbAttachHandlingComponentState() {
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        val handlingEnabled = prefs.getBoolean("usb_exclusive_auto_attach_handling", true)
        val component = ComponentName(this, UsbDeviceAttachHandling.ACTIVITY_ALIAS_NAME)
        val desiredState = if (handlingEnabled) {
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        runCatching {
            val current = packageManager.getComponentEnabledSetting(component)
            if (current != desiredState) {
                packageManager.setComponentEnabledSetting(
                    component,
                    desiredState,
                    PackageManager.DONT_KILL_APP
                )
            }
        }
    }
}
