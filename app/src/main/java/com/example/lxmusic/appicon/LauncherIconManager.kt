package com.example.lxmusic.appicon

import android.app.Activity
import android.app.ActivityManager
import android.app.Application
import android.app.KeyguardManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import java.util.concurrent.Executors

/** 桌面图标当前状态：正在显示的图标 + 系统自适应图标遮罩轮廓（0..1 的闭合折线）。 */
data class AppIconState(
    val current: String,
    val mask: FloatArray?,
)

/**
 * 桌面图标切换器（对齐 dsh-go 的 LauncherIconPlugin，去掉 Flutter 桥接）：
 * 用 PackageManager 启停 manifest 里的 `<activity-alias>`，永不杀进程。
 *
 * 规则见 [LauncherIcons]。
 */
object LauncherIconManager {

    private const val PREFS = "launcher_icon"
    private const val KEY_CHOSEN = "chosen"

    /** 传给 Compose 绘制预览的遮罩点数。 */
    private const val MASK_POINTS = 240

    /** AdaptiveIconDrawable 的遮罩坐标系是 100 × 100。 */
    private const val MASK_SIZE = 100f

    private val worker = Executors.newSingleThreadExecutor { r ->
        Thread(r, "launcher-icon").apply { isDaemon = true }
    }
    private val main = Handler(Looper.getMainLooper())

    /** 旧入口（[LauncherIcons.ORIGINAL]）等待安全关闭。 */
    @Volatile
    private var waiting = false

    private var installed = false
    private var appContext: Context? = null
    private var registered = false

    /** 本应用已 start 的 Activity；为空表示应用在后台。 */
    private val started = HashSet<Activity>()
    @Volatile
    private var visible = false
    @Volatile
    private var resumedTask: Int? = null
    @Volatile
    private var lifecycleReady = false

    private val settleInBackground = Runnable {
        worker.execute { runCatching { settle(background = true) } }
    }

    /** 在 Application.onCreate 里调用一次：注册生命周期监听并修复上次中断的切换。 */
    fun install(application: Application) {
        if (installed) return
        installed = true
        appContext = application.applicationContext
        if (!registered) {
            application.registerActivityLifecycleCallbacks(Watcher)
            registered = true
        }
        worker.execute { runCatching { settle(background = true) } }
    }

    /** 当前桌面图标 + 系统图标遮罩。可在任意线程调用。 */
    fun state(context: Context): AppIconState {
        val ctx = context.applicationContext
        val id = runCatching { current(ctx) }.getOrDefault(LauncherIcons.DEFAULT)
        return AppIconState(current = id, mask = maskOutline())
    }

    /** 当前桌面图标 id。 */
    fun current(context: Context): String =
        LauncherIcons.current(stateReader(context), chosen(context))

    /**
     * 切换到 [id] 图标。同步执行（调用方放在 IO 线程），返回切换后桌面显示的图标；
     * 失败返回 null。
     */
    fun select(context: Context, id: String): String? {
        if (id !in LauncherIcons.variants) return null
        val ctx = context.applicationContext
        return try {
            val preferences = prefs(ctx)
            val previous = preferences.getString(KEY_CHOSEN, null)
            if (!preferences.edit().putString(KEY_CHOSEN, id).commit()) {
                // commit 失败时内存里可能已经改了，回滚。
                preferences.edit().putString(KEY_CHOSEN, previous).apply()
                throw IllegalStateException("could not save launcher icon")
            }
            applyPlan(ctx, LauncherIcons.plan(id, stateReader(ctx), originalInUse(ctx)))
            // Home 可能抢在 worker 前面：onStopped 执行时 waiting 还没置位，这里补一次 settle。
            settle(background = true)
            LauncherIcons.current(stateReader(ctx), id)
        } catch (_: Exception) {
            null
        }
    }

    private object Watcher : Application.ActivityLifecycleCallbacks {
        override fun onActivityStarted(activity: Activity) {
            started += activity
            visible = true
            lifecycleReady = true
            main.removeCallbacks(settleInBackground)
        }

        override fun onActivityStopped(activity: Activity) {
            started.remove(activity)
            visible = started.isNotEmpty()
            if (!visible && !activity.isChangingConfigurations && waiting) {
                // 回到桌面时收尾待关闭的旧入口；worker 里会再核对一次可见性。
                main.post(settleInBackground)
            }
        }

        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}

        override fun onActivityResumed(activity: Activity) {
            resumedTask = activity.taskId
            if (waiting) worker.execute { runCatching { settle(background = false) } }
        }

        override fun onActivityPaused(activity: Activity) {
            if (resumedTask == activity.taskId) resumedTask = null
        }

        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}

        override fun onActivityDestroyed(activity: Activity) {
            started.remove(activity)
            visible = started.isNotEmpty()
            if (!visible && !activity.isChangingConfigurations && waiting) {
                main.post(settleInBackground)
            }
        }
    }

    /**
     * 让所有入口与保存的选择保持一致：完成延后的关闭，修复被中断的切换或重启后的组件状态回滚。
     * [background]：应用可能已经不在视野里，可以安全关掉旧入口的任务。
     */
    private fun settle(background: Boolean) {
        val ctx = appContext ?: return
        try {
            val stateOf = stateReader(ctx)
            val inUse = originalInUse(ctx, background)
            applyPlan(ctx, LauncherIcons.settlePlan(stateOf, chosen(ctx), inUse))
        } catch (_: Exception) {
        }
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun chosen(context: Context): String? =
        prefs(context).getString(KEY_CHOSEN, null)

    private fun stateReader(context: Context): (String) -> Int {
        val pm = context.packageManager
        return { cls -> pm.getComponentEnabledSetting(ComponentName(context.packageName, cls)) }
    }

    private fun component(context: Context, alias: LauncherIcons.Alias) =
        ComponentName(context.packageName, alias.className)

    private fun applyPlan(context: Context, plan: LauncherIcons.Plan) {
        waiting = plan.deferred
        if (plan.isEmpty) return
        val pm = context.packageManager
        for (step in plan.enable) set(pm, context, step)
        for (step in plan.disable) set(pm, context, step)
    }

    private fun set(pm: PackageManager, context: Context, step: LauncherIcons.Step) {
        pm.setComponentEnabledSetting(
            ComponentName(context.packageName, step.className),
            step.state,
            PackageManager.DONT_KILL_APP,
        )
    }

    /** 有通过初始入口（[LauncherIcons.ORIGINAL]）打开的任务还开着 → 现在关它会把应用退出。 */
    private fun originalInUse(context: Context): Boolean =
        tasks(context)?.let(LauncherIcons::originalInUse) ?: true

    private fun originalInUse(context: Context, background: Boolean): Boolean {
        val list = tasks(context) ?: return true
        val power = context.getSystemService(PowerManager::class.java)
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        return LauncherIcons.keepOriginal(
            list,
            ownPackage = context.packageName,
            appVisible = !background || !lifecycleReady || visible,
            resumedTask = resumedTask,
            interactive = power?.isInteractive == true,
            locked = keyguard?.isKeyguardLocked != false,
        )
    }

    private fun tasks(context: Context): List<LauncherIcons.Task>? = try {
        context.getSystemService(ActivityManager::class.java)?.appTasks?.mapNotNull { task ->
            val info = task.taskInfo ?: return@mapNotNull null
            @Suppress("DEPRECATION") // RecentTaskInfo.taskId 是 API 29 才加的；minSdk 24。
            val id = info.id
            LauncherIcons.Task(
                listOf(info.baseIntent.component?.className, info.origActivity?.className),
                info.numActivities,
                id,
                info.topActivity?.packageName,
            )
        }
    } catch (_: Exception) {
        null
    }

    /** 系统自适应图标遮罩的轮廓（x、y 在 0..1）。API < 26 没有自适应图标，返回 null。 */
    private fun maskOutline(): FloatArray? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        return try {
            MaskApi26.outline()
        } catch (_: Throwable) {
            null
        }
    }

    /** 把 AdaptiveIconDrawable 相关引用隔离在只在 API 26+ 才加载的对象里，避免低版本类校验问题。 */
    @android.annotation.TargetApi(Build.VERSION_CODES.O)
    private object MaskApi26 {
        fun outline(): FloatArray? {
            val mask: Path = AdaptiveIconDrawable(ColorDrawable(0), ColorDrawable(0)).iconMask
            val measure = PathMeasure(mask, true)
            val length = measure.length
            if (length <= 0f) return null
            val pos = FloatArray(2)
            val points = FloatArray(MASK_POINTS * 2)
            for (i in 0 until MASK_POINTS) {
                measure.getPosTan(length * i / MASK_POINTS, pos, null)
                points[i * 2] = pos[0] / MASK_SIZE
                points[i * 2 + 1] = pos[1] / MASK_SIZE
            }
            return points
        }
    }
}
