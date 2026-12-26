package com.example.lxmusic.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * 液态玻璃开关。
 *
 * 历史包袱：这里曾有一整套 preset / intensity / refractIntensity / chromaticAberration /
 * blurRadius / cornerRadius / animationEnabled / backgroundColor 可调参数，但渲染端从未读取
 * （底栏 / 播放条 / 顶栏各自硬编码），设置页也没有入口，属于「写了没人用」的空转 API。
 * 2026-11-27 清理时只保留开关；材质参数统一收敛到 [com.example.lxmusic.ui.effect.LiquidGlassTokens]。
 */
class LiquidGlassSettings(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    companion object {
        // 迁移（SettingsRepository）也要写这两项，所以公开
        const val PREF_NAME = "liquid_glass_settings"
        const val KEY_ENABLED = "liquid_glass_enabled"
    }

    var _enabled: Boolean = getEnabled()

    fun getEnabled(): Boolean = prefs.getBoolean(KEY_ENABLED, false)

    fun saveEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_ENABLED, enabled) }
        this._enabled = enabled
    }
}
