package com.example.lxmusic.appicon

/**
 * 桌面图标：哪个 `<activity-alias>`（AndroidManifest.xml）是桌面入口，以及如何在它们之间切换。
 * 纯逻辑，不依赖 Android，方便单元测试；[LauncherIconManager] 负责读写组件状态。
 *
 * 规则移植自开源项目 dsh-go（icons/LauncherIcons.kt）：
 *
 * - 每个 alias 都指向 MainActivity，只携带 MAIN / LAUNCHER；任何时刻至少有一个启用。
 * - 系统会把「显式 DISABLED」的组件上打开的任务一并关掉（ActivityManagerService 会清理
 *   该组件的任务栈），而把组件设回 DEFAULT 不会。所以除 [ORIGINAL] 外的 alias 在清单里都是
 *   `enabled="false"`，关闭它们用 DEFAULT，绝不用 DISABLED。
 * - [ORIGINAL] 在清单里默认启用（首次安装必须有入口），只能靠 DISABLED 关闭。如果它的任务
 *   还开着，关闭会直接把应用踢掉，因此等到回到后台/桌面时再关（[Plan.deferred]）。它只会
 *   被关一次：以后切回默认图标走孪生 alias [DEFAULT_ALT]，永不重建 Activity、不杀进程。
 * - 顺序：先启用新入口，再关闭旧入口，保证应用不会从桌面消失。
 */
internal object LauncherIcons {
    /** PackageManager.COMPONENT_ENABLED_STATE_*。 */
    const val STATE_DEFAULT = 0
    const val STATE_ENABLED = 1
    const val STATE_DISABLED = 2

    const val DEFAULT = "default"
    const val DEEP = "deep"
    const val FROST = "frost"
    const val INK = "ink"

    /** 选择器里的顺序；[DEFAULT] 是默认图标。 */
    val variants = listOf(DEFAULT, DEEP, FROST, INK)

    /** 该变体的桌面入口使用哪个 mipmap（对应 alias 的 android:icon）。 */
    fun mipmapOf(variant: String): String = if (variant == DEFAULT) "ic_launcher" else "ic_launcher_$variant"

    private const val PKG = "com.example.lxmusic"

    class Alias(val variant: String, val className: String, val enabledByManifest: Boolean) {
        override fun toString() = className.substringAfterLast('.')
    }

    /** 每次安装自带的入口。 */
    val ORIGINAL = Alias(DEFAULT, "$PKG.LauncherDefault", enabledByManifest = true)

    /** 默认图标再次启用时使用（[ORIGINAL] 被关掉之后）。 */
    val DEFAULT_ALT = Alias(DEFAULT, "$PKG.LauncherDefaultAlt", enabledByManifest = false)

    val aliases = listOf(
        ORIGINAL,
        DEFAULT_ALT,
        Alias(DEEP, "$PKG.LauncherDeep", enabledByManifest = false),
        Alias(FROST, "$PKG.LauncherFrost", enabledByManifest = false),
        Alias(INK, "$PKG.LauncherInk", enabledByManifest = false),
    )

    /** 组件存储状态为 [state] 时，[alias] 是否是桌面入口。 */
    fun isOn(alias: Alias, state: Int): Boolean = when (state) {
        STATE_ENABLED -> true
        STATE_DEFAULT -> alias.enabledByManifest
        else -> false
    }

    /**
     * 桌面当前显示的图标。[chosen] 是上次选择（用来判断切换过程中的中间状态）；
     * 否则优先取非 [ORIGINAL] 的已启用入口（[ORIGINAL] 只会在它旁边短暂多留一会儿）。
     */
    fun current(stateOf: (String) -> Int, chosen: String?): String {
        val on = aliases.filter { isOn(it, stateOf(it.className)) }
        if (chosen != null && on.any { it.variant == chosen }) return chosen
        return on.firstOrNull { it !== ORIGINAL }?.variant ?: DEFAULT
    }

    /**
     * 恢复用户保存的选择：即使重启把 PackageManager 的异步组件写入回滚成旧状态。
     * 没有保存的选择（或旧版本遗留的无效值）时保持现有入口。
     */
    fun settlePlan(stateOf: (String) -> Int, chosen: String?, originalInUse: Boolean): Plan {
        val target = chosen?.takeIf { it in variants } ?: current(stateOf, null)
        return plan(target, stateOf, originalInUse)
    }

    /** 显示 [variant] 的 alias：默认图标在 [ORIGINAL] 还启用时用 [ORIGINAL]，否则用孪生 alias。 */
    fun aliasFor(variant: String, stateOf: (String) -> Int): Alias =
        if (variant == DEFAULT && isOn(ORIGINAL, stateOf(ORIGINAL.className))) ORIGINAL
        else aliases.first { it.variant == variant && it !== ORIGINAL }

    class Step(val className: String, val state: Int) {
        override fun toString() = "${className.substringAfterLast('.')}=$state"
    }

    /**
     * 依次执行 [enable]、[disable]（每一步是一次 setComponentEnabledSetting）。
     * [deferred]：[ORIGINAL] 暂时保留，等它的任务安全离开视野后再关（见 [keepOriginal]）。
     */
    class Plan(val target: Alias, val enable: List<Step>, val disable: List<Step>, val deferred: Boolean) {
        val isEmpty get() = enable.isEmpty() && disable.isEmpty()
    }

    /**
     * 让 [variant] 成为唯一桌面入口。[originalInUse]：有通过 [ORIGINAL] 打开的任务还在，
     * 现在关它会直接退出应用（这时先保留，[Plan.deferred]）。
     */
    fun plan(variant: String, stateOf: (String) -> Int, originalInUse: Boolean): Plan {
        require(variant in variants) { "unknown icon $variant" }
        val target = aliasFor(variant, stateOf)
        val enable = if (isOn(target, stateOf(target.className))) emptyList()
        else listOf(Step(target.className, if (target.enabledByManifest) STATE_DEFAULT else STATE_ENABLED))
        val disable = ArrayList<Step>()
        var deferred = false
        for (alias in aliases) {
            if (alias === target || !isOn(alias, stateOf(alias.className))) continue
            when {
                !alias.enabledByManifest -> disable += Step(alias.className, STATE_DEFAULT)
                originalInUse -> deferred = true
                else -> disable += Step(alias.className, STATE_DISABLED)
            }
        }
        return Plan(target, enable, disable, deferred)
    }

    /** ActivityManager 列出的一个本应用任务：通过哪些组件打开、activity 数量。 */
    class Task(
        val openedThrough: List<String?>,
        val activities: Int,
        val id: Int = -1,
        val topPackage: String? = null,
    ) {
        val openedThroughOriginal get() = ORIGINAL.className in openedThrough
    }

    /**
     * 关掉 [ORIGINAL] 会不会关掉 [tasks] 里还开着的任务。Recents 里 activity 已经没了的卡片不算：
     * 关闭只是把卡片去掉。
     */
    fun originalInUse(tasks: List<Task>): Boolean =
        tasks.any { it.activities > 0 && it.openedThroughOriginal }

    /** 只有当另一个任务回到前台、或者应用安全地退到看不见的地方，才收掉 [ORIGINAL]。 */
    fun keepOriginal(
        tasks: List<Task>,
        ownPackage: String,
        appVisible: Boolean,
        resumedTask: Int?,
        interactive: Boolean,
        locked: Boolean,
    ): Boolean {
        val open = tasks.filter { it.activities > 0 && it.openedThroughOriginal }
        if (open.isEmpty()) return false
        // 未知的顶层包也保守处理：拿不到快照不代表可以关掉一个选择器。
        if (open.any { it.topPackage != ownPackage }) return true
        if (!interactive || locked) return true
        return appVisible && (resumedTask == null || open.any { it.id == resumedTask })
    }
}

/** 桌面图标的一个可选方案。 */
data class AppIconOption(val id: String, val label: String)

internal val appIconOptions = listOf(
    AppIconOption(LauncherIcons.DEFAULT, "默认"),
    AppIconOption(LauncherIcons.DEEP, "夜幕"),
    AppIconOption(LauncherIcons.FROST, "霜白"),
    AppIconOption(LauncherIcons.INK, "墨"),
)
