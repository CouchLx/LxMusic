# A — 架构与全局结构评审（只读）

> 评审范围：`D:/Porject/Android/Lxmusic` 全仓只读分析（未运行 gradle、未修改任何源码）。
> 数据口径：`app/src/main/java` 下 248 个 `.kt`（91,401 行）+ 1 个 `.java`；C++ `app/src/main/cpp` 109 个文件（约 55,000 行）；测试 17 个文件（1,202 行）。统计时间 2026-12-19，工作区有 89 项未提交改动（81 M / 8 ??），不改变结构结论。

---

## ① 一句话总评 + 成熟度评级

**一句话总评**：这是一个**功能纵深很强、工程结构仍停留在“按时间堆叠的 UI 驱动单体”**的项目——单模块 9.1 万行 Kotlin，没有分层、没有导航框架、没有统一状态/存储/主题系统，UI 直接调网络、偏好、数据库、原生库；离“旗舰/专业开源”最远的不是功能，而是**边界与所有权**：状态放哪、谁拥有数据、谁负责路由，目前都由 `MainActivity` / 全局 `object` / 各页面各自决定。

**成熟度评级（5 级制）**：**L2 / L5 —— 可运行、有真实用户与真实迭代纪律的个人项目；架构层面尚未进入“有边界的中型产品（L3）”。**

| 维度 | 评级 | 依据（详见后文） |
|---|---|---|
| 分层与边界 | L1.5 | UI 直连网络/存储/原生（36 个文件直接 `getSharedPreferences`、13 个 UI 文件直接调 `KuGouApi`；数据层 `SettingsRepository` 反过来 import Compose 运行时） |
| 状态与数据流 | L1.5 | 79 处 `object` 声明（77 处顶层），多个 `@Volatile` 全局可变认证态 + 静态服务实例；初始化顺序即正确性 |
| 导航与页面粒度 | L1.5 | 无 NavHost/路由；`selectedTab: Int` 0..19 + 十几个正交布尔旗标 + 手写 BackHandler，全在 `MainActivity` |
| UI/主题系统 | L2 | 主题相关代码横跨 `ui/theme` `ui/design` `ui/effect` `ui/settings` `ui/components`，两套同名 `LxChrome` 并存 |
| 存储 | L2 | Room（v9，6 表，迁移规范）是亮点；但 19 个 SharedPreferences 文件 + 同一 `settings` 被 36 个文件直接读写 + 播放队列 Gson 塞 prefs |
| 原生边界 | L3 | `usb/` 包对 JNI/状态机有较清晰的封装意识（Gateway/Policy/Bridge 分层命名），但 `usb_exclusive_bridge.cpp` 单文件 6,747 行、JNI 为手写长符号名 |
| 构建/发布/合规 | L1.5 | 单模块模板名 `MyComposeApp`、包名 `com.example.lxmusic`；release 未混淆；`gradle.properties` 写死本机 JDK 路径；CI 无测试/lint；32 个 Kotlin 文件带 GPLv3 头且仓库无 LICENSE |
| 测试 | L1 | 单测 3 个有效文件约 249 行 / 91,401 行源码（≈0.27%），androidTest 多为手动探针 |

---

## ② 真实结构图

### 2.1 顶层目录与职责

```
D:/Porject/Android/Lxmusic
├─ app/                            唯一 Gradle 模块（:app）
│  ├─ build.gradle.kts             单模块构建脚本（含签名/后端地址注入/CMake/全部依赖）
│  ├─ proguard-rules.pro           全是模板注释，无一条生效规则
│  ├─ schemas/                     Room schema 导出（v5..v9，已入库，做法正确）
│  └─ src/
│     ├─ main/java/com/example/lxmusic/   206 个 .kt / 86,498 行（全部业务）
│     ├─ main/java/com/mocharealm/…       42 个 .kt / 4,903 行（内嵌歌词库副本，无版权头）
│     ├─ main/java/com/example/lxmusic/ui/view/BgEffectPainter.java  1 个 .java / 306 行
│     ├─ main/cpp/                         109 文件 ≈55,000 行（libusb 源码 + USB 独占栈 + 崩溃处理 + quickjs 泵）
│     ├─ main/res/                         37 个文件（22 xml / 15 图片），样式常量大量写在 Kotlin 里
│     ├─ main/assets/shaders/*.glsl        1 个 Mesh 背景着色器
│     ├─ test/                             3 个有效单测（249 行）
│     └─ androidTest/                      13 文件 937 行（手动探针式）
├─ gradle/libs.versions.toml       版本目录（仅覆盖约 25 个依赖；另 15 个硬编码在 app/build.gradle.kts）
├─ gradle/gradle-daemon-jvm.properties    由 updateDaemonJvm 生成，toolchainVersion=21
├─ gradle.properties               第 17 行写死本机 JDK 路径（已入库）
├─ .github/workflows/release.yml   仅 tag 触发的构建+发布，无 test/lint
├─ publish/version.json            更新清单（CI 直接 commit 回 master）
├─ server_vip_api.js               【未入库】激活码/VIP 后端（Express 路由，~10.8 KB，本机部署用）
├─ server_vip_api.template.js      【已入库】上述文件的开源模板（占位凭据）
├─ keystore.properties / release.jks   【未入库】签名与后端地址（git 历史中也没出现过）
├─ np-submodule/                   【忽略】子模块目录
├─ backups/                        【忽略】100+ 截图/源码快照/备份（个人工作流）
├─ docs/                           设计/审查文档（本次报告写入 docs/deep-review/）
└─ deploy_server.sh / DEPLOY_GUIDE.md  【忽略】部署脚本
```

**Gradle 模块与依赖**
- `settings.gradle.kts:31-32`：`rootProject.name = "MyComposeApp"`（模板残留），`include(":app")` —— **单模块**，没有 `:core` / `:feature` 拆分，也没有 `buildSrc` 或 convention plugin。
- 版本：AGP 9.1.1、Kotlin 2.3.21、Gradle 9.5.1（华为云镜像）、compileSdk/targetSdk 37、minSdk 24、Java 11。
- 依赖分两套维护：`libs.versions.toml` + 15 处字符串硬编码（`app/build.gradle.kts:143-178`，如 media3 1.5.1、Retrofit 2.9.0、OkHttp 4.12.0、Coil 2.6.0、quickjs-android 1.4.6、reorderable 3.1.0）。
- JSON 有 3 套：Gson（`converter-gson` + `Gson()` 直接 new）、kotlinx.serialization（`libs.versions.toml`）、`org.json`（`SongDataSource.kt:64`、`LxPluginRuntime.kt`）。
- HTTP 客户端：Retrofit 2 处（`KuGouApi.kt:2816,2862`）+ 手建 `OkHttpClient` 5 处（`BffApi.kt:33`、`LxPluginRuntime.kt:91`、`KuGouApi.kt` 播放 client、`NeteaseApi.kt:709` 等）。

### 2.2 Kotlin 包结构与体量（`com/example/lxmusic`，按目录只统计本级文件）

| 包 | 文件 | 行数 | 实际职责（观察） |
|---|---:|---:|---|
| （根包）`lxmusic/` | 18 | 12,287 | Activity、PlayerService、PlayerViewModel、KuGouApi、NeteaseApi、BffApi、VipConfigManager、UpdateChecker、Room 实体/DAO/DB、SongDataSource、Application —— **入口/服务/网络/DB/安全全混在一起** |
| `ui/pages/` | 27 | 27,300 | 页面级 God Composable（设置、歌单、播放器、发现、搜索、我的、本地）；**占全部 Kotlin 30%** |
| `ui/components/`（含 8 个子包） | 35 | 12,416 | 底栏两代、播放条、顶栏、弹窗、动效、主题色盘 |
| `ui/lyrics/` | 11 | 2,936 | 自写歌词解析/渲染（QRC/LRC/网易 YRC、SyncedLyricsView、Meilox/Neri 视图） |
| `ui/settings/` | 3 | 3,362 | ThemePackStudio 1445、ModernAppearance 1089、ThemePackSection 828 |
| `ui/shelf/` | 8 | 2,004 | 唱片架/歌单架 UI |
| `ui/design/` | 7 | 1,763 | 第二套“设计系统”：LxPalette、LxDesignSystem（LxChrome/LxMotion/LxTheme）、ThemePack |
| `ui/effect/`（含 `mesh/`） | 11 | 3,068 | 4 套动态背景 + LiquidGlassTokens 全局可变 token |
| `ui/theme/` | 6 | 1,014 | Material 主题装配 `LxMusicTheme`、另一套 LxChrome/LxTokens |
| `ui/roaming/` `ui/player/` `ui/pages/playback/` `ui/animation/` `ui/view/` `ui/icons/` | 12 | 3,120 | 漫游、播放页附加、形变动画、HyperBackground(707)+BgEffectPainter.java(306)、图标 |
| `data/` | 8 | 2,591 | SettingsRepository(1217)、LyricRepository(552)、CrossSourceLyric、存储分析等 |
| `data/search/` | 8 | 2,029 | 多平台元数据搜索/榜单/歌单 provider（酷狗/网易/QQ/酷我/公开 API） |
| `data/plugin/` | 5 | 1,288 | 落雪 JS 插件运行时（QuickJS）、插件 Store、PluginSourceProvider（含全局对象） |
| `data/qq/` | 2 | 721 | QQ 音乐 QRC 解密与 API |
| `data/roaming/` | 1 | 374 | 私人漫游控制器 |
| `usb/`（6 个子包） | 24 | 6,237 | USB 独占 Kotlin 栈：权限/设备/路径/会话/传输桥/sink/系统音量 |
| `audio/eq/` | 3 | 1,267 | 均衡器控制器（全局 object）+ 引擎 + 预设 |
| `util/` | 12 | 1,768 | 回放效果、频谱分流全局对象、USB 音频管理器、缓存等 |
| `backup/` `coil/` `model/` | 5 | 537 | 自动备份、Coil 音频封面解码、`SongInfo`（model 包唯一 37 行文件） |
| **小计** | **206** | **86,498** | |
| `com/mocharealm/accompanist/lyrics/`（内嵌副本） | 42 | 4,903 | 第三方歌词库副本（QRC 解析 + Karaoke 视图），无版权头 |
| **Java 主源码合计** | **249** | **91,401** | |

> 比例：`ui/**` 占 57,399 / 86,498 = **66.4%**；`data/**`（含子包）仅 7,003 = **8.1%**；根包 12,287 = **14.2%**；`usb/**` 6,237 = **7.2%**。

### 2.3 原生层（C++）与边界

| 目录 | 文件 | 行数 | 角色 |
|---|---:|---:|---|
| `cpp/libusb/` | 49 | 35,966 | 上游 libusb 源码直接拷入（文件头带 SPDX LGPL-2.1，仓库内无 LICENSE 文件） |
| `cpp/usb/` | 56 | 17,713 | USB 独占播放栈（UAC1/UAC2 描述符、反馈环、PCM 编解码管线），**入口文件 `usb/exclusive/usb_exclusive_bridge.cpp` 单文件 6,747 行**，无任何版权/许可头 |
| `cpp/crash/` | 1 | 1,041 | 原生崩溃处理 |
| `cpp/quickjs_pump.cpp` + `config.h` + `CMakeLists.txt` | 3 | 252 | `dlopen` libquickjs.so 并 `dlsym(JS_ExecutePendingJob)`，弥补 quickjs-android 1.4.6 未暴露的 Promise 任务队列泵 |

- **JNI 接法**：传统静态命名导出（`Java_com_example_lxmusic_usb_transport_UsbExclusiveNativeBridge_nativeOpen` 等 22 个函数，`usb_exclusive_bridge.cpp:5142-6733`；`quickjs_pump.cpp:14`），Kotlin 侧 `UsbExclusiveNativeBridge.kt:31` 单例封装 `System.loadLibrary("lxmusic_usb")`，传 `UsbDeviceConnection.fileDescriptor` 给 C++，返回长整型 handle + `AtomicReference` 全局错误报告。
- **C++ → Kotlin 回调**：无 JNI 回调，只有 Kotlin 轮询（`nativeGetCompletedAudioFrames` / `nativeRuntimeReport` 返回 String），边界方向单一，这是原生层做得较好的地方。
- **JS 插件运行时**：QuickJS 在 `data/plugin/LxPluginRuntime.kt`（对象内建 `lx.request/on/send` 宿主桥，`OkHttpClient` 直接发网），全局单例通过 `PluginSourceProvider.kt:320-335` 的 `PluginContext`（Application Context 暂停）与 `PluginPlayback.currentSong` 与播放链路耦合；`SongDataSource.kt:60-80` 在 Media3 `DataSource.open()` 里 `runBlocking` 等它。**没有独立的插件边界（无接口/无超时隔离之外的进程隔离），插件与播放器共享进程与全局状态。**

### 2.4 JS 后端（`server_vip_api.js`）与客户端边界

- **角色**：Express 路由，提供 `/vip/activate`（激活码+设备绑定）、`/vip/config`（下发 VIP token）、管理员接口（`ADMIN_KEY` 环境变量）；凭据来自 `process.env.VIP_TOKEN / VIP_USERID / ADMIN_KEY`（`server_vip_api.js:27-35`），无硬编码密钥 ✅。
- **客户端侧**：`VipConfigManager.kt:49` 全局 object 负责设备号、激活请求、token 刷新、写入 `vip_config` prefs，并同步到 `KuGouApi` 全局变量（`applyVipToApi`，`VipConfigManager.kt:442-467`）；`ActivationState.canUseVip`（`VipConfigManager.kt:25-38`）是 Compose 可观察布尔值，**只控制 UI 显示与部分 BFF 前置判断**。
- **边界问题**：BFF 后端（`LX_BFF_URL` 注入 `BuildConfig`，`app/build.gradle.kts:39`）与直连后端（`LX_SERVER_URL`，`:36`）双链路并存，路由判断散落在 `KuGouApi.bffInterceptor()`、`BffApi.isEnabled`、`SongDataSource`、`HomePage`、`DiscoverPage`、`SearchPage`、`PlaylistDetailPage` 等 8+ 个文件；“是否在线可用”由客户端全局 `BffApi.onlineAllowed` 决定（`BffApi.kt:30`）。换句话说：**VIP/激活是客户端自觉遵守的约定，不是服务端强制的边界**。

---

## ③ 量化数据表

### 3.1 最大的 20 个文件及其“实际承担了几种职责”

职责缩写：**UI**=界面/布局/交互；**状态**=页面或全局可变状态机；**业务**=领域规则/编排/格式化/解析；**网络**=HTTP/API/协议；**存储**=SharedPreferences/Room/文件；**平台**=Service/广播/权限/JNI/AudioManager。

| # | 文件（相对 `app/src/main/java/com/example/lxmusic/`） | 行数 | 职责 | 具体做了什么 |
|---|---|---:|---|---|
| 1 | `ui/pages/SettingsPage.kt` | 4,376 | UI+状态+存储+业务（4） | 1 个文件塞 7 个设置子页（`:876-1057` 分派），直接读 `auth/mine_state/settings/home_cache` 等 prefs（8 处），内置主题迁移/备份/清缓存/管理员验证等逻辑 |
| 2 | `MainActivity.kt` | 4,034 | UI+状态+导航+存储+业务（5） | `MainActivity`(244) + 3,379 行 `AppScaffold`(655)；启动时同步恢复 auth/VIP/主题到全局变量(285-298)；20 个 Int tab 页面分派(2394-3275)；169 处 `remember*`、41 个 `LaunchedEffect`；手写 BackHandler(1457)；Coil 单例配置 |
| 3 | `KuGouApi.kt` | 2,869 | 网络+业务+状态+存储（4） | 全局 `object`(1868)，9+ 个 `@Volatile` 全局凭据/配置(1872-1905)，1,800 行 DTO(13-1860)，Retrofit+拦截器(2816/2862)，播放 URL 签名/歌单/登录等业务全在 API 对象里 |
| 4 | `ui/pages/PlaylistDetailPage.kt` | 2,785 | UI+网络+存储+状态（4） | 同文件 3 个完整页面（PlaylistDetail/SearchPlaylistDetail/CollectionDetail，`:133,825,1684`）；直连 `KuGouApi` 21 处、Room、prefs、分页状态机 |
| 5 | `ui/pages/PlayerStage.kt` | 2,602 | UI+业务+状态（3） | 播放器全部 UI（顶栏/进度/控制/封面/歌词/菜单/手势）；**70 个参数**（`:200-293`）；音频格式文案换算等业务内联 |
| 6 | `ui/pages/DiscoverPage.kt` | 2,069 | UI+网络+存储+状态（4） | 4 个 tab 内容同文件；直连 `KuGouApi.service`；4 种 prefs 缓存文件；刷新/缓存回退状态机 |
| 7 | `ui/pages/SettingsUsbContent.kt` | 2,031 | UI+平台+存储（3） | 整页 USB 独占设置，直接调 `UsbExclusiveSessionController` / `NativeBridge`、注册 USB 广播、读写 prefs 与 `UsbExclusiveSettingsStore` |
| 8 | `ui/pages/SearchPage.kt` | 1,610 | UI+网络+存储+业务（4） | 多源搜索占位/历史/联想/分页全部在 composable 内；直接调酷狗/网易/QQ/插件 Provider 与 `BffApi` |
| 9 | `ui/settings/ThemePackStudio.kt` | 1,445 | UI+状态+存储（3） | 主题工坊编辑/保存/应用；脚本式读写 SettingsRepository 与 ThemePackStore |
| 10 | `ui/pages/HomePage.kt` | 1,428 | UI+网络+存储+业务（4） | 组合函数里 new Gson、拿 5 个 prefs 文件(271-278)，`BffApi.homeFeed`/`KuGouApi.service` 直调(582,693,717-845)，刷新预算与缓存合并业务 |
| 11 | `PlayerService.kt` | 1,420 | 平台+业务+状态+存储（4） | MediaSessionService 内混：焦点策略、淡入淡出/交叉淡化、其他 App 播放监听、静音检测、USB 路由、睡眠定时、通知；companion 持有存活实例/静态 Flow(111-150)；热路径反复读 prefs |
| 12 | `usb/sink/UsbExclusiveAudioSink.kt` | 1,237 | 平台+业务+状态（3） | Media3 `AudioSink` 适配 + 独占缓冲/线程/同步状态机 |
| 13 | `data/SettingsRepository.kt` | 1,217 | 存储+状态+业务（3） | 91 个 `var`（其中 90 个私有 backing）、94 个 Compose `mutableStateOf`、105 次 `prefs.edit()`；Compose 运行时被数据层直接依赖；迁移逻辑(906-960) |
| 14 | `ui/pages/MinePage.kt` | 1,125 | UI+网络+存储（3） | 账号卡/收藏/歌单入口；直调 `KuGouApi` 11 处、3 个 prefs |
| 15 | `usb/session/UsbExclusiveSessionController.kt` | 1,102 | 平台+状态+业务（3） | 全局 `internal object`(58) 协调 USB 权限/会话/广播/原生会话生命周期 |
| 16 | `ui/components/ThemeSeedColorDialog.kt` | 1,090 | UI+业务+存储（3） | 取色盘/预设/收藏色 + HSV/HEX 算法 + prefs |
| 17 | `ui/settings/ModernAppearance.kt` | 1,089 | UI+状态（2） | 现代化外观设置大页（缩放预览、皮肤、暗色模式） |
| 18 | `ui/lyrics/SyncedLyricsView.kt` | 968 | UI+业务（2） | 旧/主歌词视图渲染 + 滚动/动画逻辑 |
| 19 | `ui/pages/LocalMusicPage.kt` | 955 | UI+业务+存储（3） | 本地扫描/权限/排序（`local_music_sort` prefs）+ 列表 UI |
| 20 | `ui/components/topbar/ModernHomeTopBar.kt` | 831 | UI（1） | 顶栏组件（较纯的 UI） |

> 合计 36,283 行 ≈ 全量 Kotlin（91,401）的 **39.7%** 集中在这 20 个文件；其中 15 个文件承担 ≥3 类职责。

### 3.2 God Object 清单（按“角色”归位）

| 类型 | 证据 | 量化 |
|---|---|---|
| **God Activity / 事实上的导航+DI 容器** | `MainActivity.kt:244`（类定义）、`:655`（`AppScaffold` 起，到文件尾 ≈3,379 行）、`:693`（`selectedTab`）、`:1433-1475`（BackHandler）、`:2394-3275`（`when(tab)` 20 个分支） | 4,034 行；169 处 `remember*`；41 个 `LaunchedEffect`；20 个 Int tab + ≈15 个布尔页面旗标；`AppScaffold` 23 个参数（`:655-678`） |
| **God Composable** | `PlayerStage.kt:200-293` | 2,602 行 / **70 个参数**（其中 20+ 是与设置项一一对应的 `x + onXChange + onXPersist` 三件套） |
| **God 设置页** | `SettingsPage.kt:491`（签名）→ `:876-1057`（分派 7 个子页）→ `:1096/1628/2252/2693/3084/3816` 子页定义 | 4,376 行 / 7 个子页 / 8 处 SharedPreferences |
| **God Repository / 数据层门面** | `data/SettingsRepository.kt` | 1,217 行；91 个 `var` 属性（含 90 个私有 backing 字段，`:161-1184`）；94 个 Compose state；105 次 `edit()`；反向依赖 `androidx.compose.runtime`（`:5-9`） |
| **God API 单例** | `KuGouApi.kt:1868` 起 `object KuGouApi` | 2,869 行；1,800 行 DTO；9+ 个 `@Volatile` 全局变量（`:1872-1905`）；被 13 个 UI 文件直接调用；`NeteaseApi.kt:464`（724 行）、`BffApi.kt:17`（225 行）、`VipConfigManager.kt:49`（496 行）同构 |
| **巨型 ViewModel** | `PlayerViewModel.kt:84` | 820 行——不算最大，但它同时承担队列/播放/进度/音效参数/音量/睡眠定时转发/prefs 快照读写（`:86-87, 694-757`），并通过静态成员直连 Service（`:193, 437, 445`） |
| **全局状态单例** | 见 P0-2 | 79 处 `object` 声明（77 处顶层）；至少 13 个 `object` 持有 `@Volatile` 可变字段 |

### 3.3 存储碎片化

`SharedPreferences` 文件名共 **19 个**（`rg` 实测）：
`settings`、`auth`、`playback`、`player_settings`、`mine_state`、`home_cache`、`rank_cache`、`yueku_cache`、`channel_cache`、`discover_recommend_cache`、`search_history`、`local_music_sort`、`netease_home`、`roaming`、`liquid_glass_settings`、`equalizer`、`update_prefs`、`vip_config`、`vip_device_identity`。
- **36 个文件**直接调用 `getSharedPreferences`（其中 20 个在 `ui/` 下），而使用 `SettingsRepository` 的只有 11 个文件。
- 使用 `SettingsRepository` 的人拿到的是 Compose 状态；绕过它的人读写同名 `settings` 文件 —— 两套写法操作同一份存储，没有通知机制。
- 结构化数据落点：Room（`MusicDatabase.kt`，v9，6 张表，显式 Migration，全库最规范的一块）+ 播放队列用 Gson 整段 JSON 塞进 `playback` prefs（`PlayerViewModel.kt:735-750`）+ 缓存用 Gson 塞进 5 个 `*_cache` prefs。

---

## ④ 结构性问题清单（P0 / P1 / P2）

> 每条：**证据（可核验）→ 后果（具体、不夸大）**。行号以当前工作区为准。

### P0 —— 决定“能否长成专业项目”的地基问题

#### P0-1 分层不成立：UI 直接承担网络/存储/业务，数据层名存实亡
- **证据**
  - 36 个文件直接 `getSharedPreferences`，`ui/` 占 20 个（`HomePage.kt:273-278`、`DiscoverPage.kt:458,1196,1348,1481,1697`、`SearchPage.kt:522`、`PlaylistDetailPage.kt:881,1011-1012`、`SettingsPage.kt:2258` 等）。
  - 13 个 `ui/` 文件直接 import 并调用 `KuGouApi` 全局对象（`PlaylistDetailPage.kt` 21 处、`PlaylistManagePage.kt` 12、`LoginPage.kt` 12、`SearchPage.kt` 11、`MinePage.kt` 11、`SongContextMenuActions.kt` 11…）。
  - 页面函数体里直接写请求 + 缓存 + 分页 + 错误回退：`HomePage.kt:717-845`（10 多个酷狗接口直接 `KuGouApi.service.xxx` 后手写缓存）、`PlaylistDetailPage.kt:210-331`（分页 + `KuGouApi.filterLocallyRemoved` + 写 Room + 播放）。
  - 反向依赖：`data/SettingsRepository.kt:5-9` 直接 import `androidx.compose.runtime.mutableStateOf` 等 —— data 层依赖 UI 框架。
  - `MainActivity.kt:291-298` 在 `onCreate` 同步把 prefs 写入 `KuGouApi.token/userid` 全局；注释明写“晚一步就会用空身份拉到空数据”。
- **后果**：任何页面逻辑只能在完整 app 里手动验证（0 个页面单测）；换音源/换存储/换主题都要改 UI 文件；“改了没反应 / 显示与生效不一致”类 bug 天然出现（代码注释自述：`SettingsRepository.kt:15-21`、`MainActivity.kt:329-345`）；页面重组与网络请求生命周期耦合。

#### P0-2 全局可变静态状态网：初始化顺序即正确性，跨进程/跨账号都是隐式约定
- **证据**
  - `KuGouApi.kt:1872-1905`：`baseUrl/bffUrl/dfid/token/userid/ownerToken/ownerUserid/vipUserid/audioQuality/lastBitRate/lastExtName` 全是 `@Volatile` 全局 var；`:1925` 还有可变回调 `onServerCookiesChanged`；`:1955-1965` 注释记载因全局态残留导致“切换账号后歌单串号”的历史 bug。
  - `BffApi.kt:26-30`：`vipCode/vipDevice/onlineAllowed` 全局可变；`NeteaseApi.kt:474-490`：`authCookie` 全局 + 回调；`VipConfigManager.kt:25-38`：`ActivationState.canUseVip` 用 Compose `mutableStateOf` 放在全局 object 里并从 IO 线程 post 回主线程。
  - `PlayerService.kt:124-147`：companion 持有 `anchorServiceInstance`（存活 Service 引用）、`lastAudioFormat`、`sleepTimerFlow`、`appInForeground`；`PlayerViewModel.kt:193` 直接读 `PlayerService.lastAudioFormat`，`:437/445` 直调静态入口。
  - `PluginSourceProvider.kt:320-335`：`PluginContext`（Application Context 单例）与 `PluginPlayback.currentSong`；`LiquidGlassTokens.kt:27-80`：主题材质 token 是全局可变 Compose 状态；`ActivationGate.kt:34`：`AppUiEvents` 全局事件旗标；`NeteaseHomePage.kt:624`、`PreviewPushPageSongSection.kt:72`：页面级全局 Store；`AudioReactive.kt:43`、`MeshSpectrumProvider.kt:26`：音频→UI 的全局 Spectrum 通道；`PlaybackEffects.kt:51,180`：播放参数全局状态。
- **后果**：正确性依赖“谁先初始化”（MainActivity 必须早于首帧恢复 3 处全局状态）；进程重建后需人工补齐每个全局对象；无法并行/多账号会话；静态持有 Service 引用造成泄漏风险（`anchorServiceInstance`；`PluginContext` 永久持有 Application 虽然无害，但同一模式扩散到 Service 上）；单元测试无法隔离。

#### P0-3 导航与页面状态全部塞在 MainActivity：Int 魔法数 + 正交布尔旗标 + 手写返回栈
- **证据**
  - `MainActivity.kt:693`：`selectedTab by rememberSaveable { mutableIntStateOf(...) }`；取值 0..19 硬编码 45+ 处（`selectedTab = 11`×7、`= 2`×15、`= 0`×23、`= 13..19` 各 1-2 次；比较 `selectedTab in 4..7`、`in 8..10`、`== 11` …）。
  - 同级布尔/引用旗标：`showPlayerPage`(734)、`showLyricsPage`(744)、`showSoundSettingsPage`(785)、`showEqualizerPage`(786)、`showPlaylistSheet`(860)、`showQueueShelf`(862)、`showRankDetail`(1011)、`showPublicPlaylist`(1012)、`showPublicAlbum`(1013)、`showLoginPage`(1014)、`showNeteaseLoginPage`(1017)、`selectedPlaylist`(1044)、`selectedCollectionType`(1045)、`selectedCollectionPlaylistId`(1104)、`settingsSubPage`、`mineAccountPlatform`(791) …
  - `MainActivity.kt:1457-1490`：手写 `BackHandler` 的 `when` 分支还原返回栈；`MainActivity.kt:2394-3275` 的 `when (tab)` 20 分支直接内联各页面调用与参数（12 号设置分支 `:2805-3193` 单支 389 行）。
  - 同一个 `MainActivity.kt` 还负责：Coil `ImageLoader` 配置（`~304-322`）、启动凭据/主题/VIP 恢复（`:285-300`）、`AppScaffold` 23 参数透传（`:655-678`）。
- **后果**：新增一个页面要改 `selectedTab` 常量集合、`when(tab)`、`BackHandler`、`topLevelTabs`/`bottomTabs`、可能还有 `settingsSubPage`——至少 5 个分散点；无深链、无路由参数类型安全、无独立页面测试；进程被杀后的恢复依赖 20 个 `rememberSaveable` 共同正确；整页切换触发根级重组。

#### P0-4 存储没有“所有权”：19 个 prefs 文件 + prefs 当数据库用 + 设置状态寄居在 data 层
- **证据**：见 3.3 节统计；`PlayerViewModel.kt:86-87`（VM 直拿 `playback`/`settings`）、`:735-750`（整个播放队列 `Gson().toJson(queue)` 写 prefs）、`:695-703`（`Gson().fromJson` 恢复）；`PlayerService.kt:154-160, 236, 472, 656, 794, 812, 831, 1233`（服务内 9 次 `getSharedPreferences`，每次调用重新读取/解析 key）；`SettingsRepository.kt` 94 个 Compose state + 105 次 `edit()`，按属性逐个 `apply()`。
- **后果**：设置项没有 schema/版本/默认值单一来源，迁移代码越积越长（`SettingsRepository.kt:906-960`）；缓存与账号态混在 prefs（`auth`、`mine_state` 同时被 `SettingsPage`、`PlaylistDetailPage`、`HomePage`、`LoginPage` 等直写）；队列 JSON 大于 Binder/XML 舒适区时启动恢复变慢且无版本兼容；未来接入 DataStore / 备份 / 导入导出都要逐 key 适配。

#### P0-5 合规与安全基线缺失（开源/旗舰项目的硬门槛）
- **证据**
  - **GPL 派生代码**：`app/src/main` 下 50 个文件提到 `NeriPlayer`，其中 **32 个 Kotlin 文件头部带完整 GPLv3 声明并写明 adapted（如 `UsbExclusiveNativeBridge.kt:3-23`）**；`cpp/usb/` 56 个文件（17,713 行）无任何版权/许可头，但 Kotlin 侧大量注释指向 NeriPlayer 的 USB 栈。仓库**无 LICENSE 文件**；`README.md:95-97` 写“代码仅供学习交流，第三方组件遵循各自协议”。`app/src/main/java/com/mocharealm/**` 42 文件 4,903 行无任何版权头，README 未提及。
  - **服务端信息泄露**：`app/src/androidTest/assets/lx_test_plugin.js:17` 在 HEAD 中硬编码 `http://39.96.75.20:8080/api/health`；`git log --all -S "39.96.75.20"` 命中 5 个历史提交（`33c253f`、`3d1c814`、`269d520` 的 `NeteaseApi.kt` 与 `9a73032`、`eeeee80` 的 `publish/version.json`）。`LX_BFF_URL`（`app/build.gradle.kts:39`）被编译进 APK，未混淆时明文可见；`network_security_config.xml` 全局放行 `cleartextTrafficPermitted="true"`，对国内 IP 走明文 HTTP。
  - **管理员密码进包**：`app/build.gradle.kts:40` 把 `LX_ADMIN_PASSWORD` 生成到 `BuildConfig`，而全仓 Kotlin 无一处使用（`rg` 0 命中）——但它仍会被编进 `BuildConfig.java`，release 未开混淆时永久留在 APK。
  - **release 未混淆**：`app/build.gradle.kts:74` `isMinifyEnabled = false`；`proguard-rules.pro` 全是注释模板。
  - **激活/VIP 是客户端自觉**：`ActivationState.canUseVip` 仅控制 UI（`VipConfigManager.kt:25-38`、`MainActivity.kt:691`（`isGuest`）、`SettingsPage.kt` 等），客户端仍保留直连上游的链路（`KuGouApi.kt:1869-1870` 默认 baseUrl）——这是产品模型问题，但结构上意味着“激活码防二次传播”只能靠 BFF 不透明。
  - **负责任的部分**：`keystore.properties`、`release.jks` 未被 git 跟踪（`git ls-files` 未命中；`git log --all -- keystore.properties` 为空；`git log -S "lxmusic2026"` 无结果）；`server_vip_api.js` 不在仓库（仅模板），模板密钥读环境变量。
- **后果**：以现状公开分发 APK，许可证上处于“要么整体 GPLv3 开源、要么存在侵权风险”的不确定状态；服务器 IP/端口已进入公开 git 历史，应按已泄露处理；`com.example.lxmusic` 包名 + 明文 HTTP + 无混淆，使抓包/逆向/改包门槛极低。

#### P0-6 构建/发布不可复现
- **证据**
  - `gradle.properties:17`（已入库）：`org.gradle.java.home=C:/Users/lx/.gradle/jdks/jdk-21.0.12.1` —— 写死本机 Windows 路径。
  - `.github/workflows/release.yml:21` 用 `java-version: '17'`，与 `gradle/gradle-daemon-jvm.properties` 的 `toolchainVersion=21` 及上述 java.home 冲突；`org.gradle.java.home` 在 ubuntu runner 上不存在，Gradle 会直接报错（**未实际运行 CI，见存疑**）。
  - `release.yml:47` 只跑 `./gradlew assembleRelease --no-daemon`：**没有 `test`、没有 `lint`、没有 `connectedCheck`**；`:68-74` 把生成的 `version.json` 直接 `git push origin master`，允许 CI 写主分支。
  - `release.yml:55-57` 用正则从 `build.gradle.kts` 抓 `versionCode/versionName`；`:30` 写入 `LX_ADMIN_PASSWORD` 到构建环境。
  - `app/build.gradle.kts:72-82`：仅当 `STORE_PASSWORD` 存在时才设置 signingConfig（`:79-81`），否则静默产出 **unsigned release APK** 并把发布步骤继续执行。
  - 模板残留：`settings.gradle.kts:31` `rootProject.name = "MyComposeApp"`；`app/build.gradle.kts:23,27` `namespace/applicationId = "com.example.lxmusic"`，而 `publish/version.json` 显示已发布到 `v3.7.65`。
  - 依赖双轨：15 处硬编码版本（`:143-178`）；Material3 用 `1.5.0-alpha22`（`libs.versions.toml:9`）。
- **后果**：除作者本机外任何人（包括新贡献者、CI）都无法一把构建；发布链路无质量门禁；版本号与签名状态不可审计；改 `applicationId` 会丢已有用户本地数据（prefs/DB 在应用私有目录），属于“要么不改、要么迁移”的结构性负债。

---

### P1 —— 明显拖慢迭代/持续制造回归的问题

#### P1-1 主题/设计系统多套并存，样式来源不唯一
- **证据**：`ui/theme/Theme.kt:63`（`LxMusicTheme` 11 个参数）、`ui/theme/LxChrome.kt:94`（`data class LxChrome` + `LxChromeTokens`）、`ui/theme/LxTokens.kt:35,53,68`（LxRadius/LxSpacing/LxSize） vs `ui/design/LxDesignSystem.kt:233,260,291`（**同名 `object LxChrome`**、LxMotion、LxTheme）、`ui/design/LxPalette.kt:19,146`（OKLCH 配色 + 另一套 `LxPalette`）、`ui/effect/LiquidGlassTokens.kt:27`（全局可变 token）；主题编辑入口 5+ 个：`ui/pages/SettingsPage.kt:1096`（SettingsAppearanceContent）、`ui/settings/ThemePackStudio.kt:84`、`ui/settings/ThemePackSection.kt:88`、`ui/settings/ModernAppearance.kt:76`、`ui/components/ThemeCustomization.kt:101`、`ui/components/ThemeSeedColorDialog.kt:180`；`MainActivity.kt:331,347,350,353,361` 等 5 条 `LaunchedEffect` 在本地 `remember` 状态与 `SettingsRepository` 之间做反向同步，`:413-433` 又一条 `LaunchedEffect` 把材质档写回 Repository 与 `LiquidGlassSettings`。
- **后果**：改一个样式要跨 4 个包 6-8 个文件；主题包/工坊/原生皮肤各写各的，`LiquidGlassTokens` 这种全局 mutableState 让预览、重建、进程恢复都隐式依赖调用顺序；这类“显示与存储不一致”的问题在注释里已经多次出现（`MainActivity.kt:329-336`、`:355-358`）。

#### P1-2 God Composable 参数爆炸 = 设置项穿过 4 层签名
- **证据**：`PlayerStage.kt:200-293` 70 个参数，其中歌词字号/字重/对齐就有 `lyricX + onLyricXChange + onLyricXPersist` 6 个，封面歌词再来 6 个，播放器开关 10+ 个；`AppScaffold` 23 个参数（`MainActivity.kt:655-678`），其中 22 个是主题状态的回调二联体；`SettingsPage` 需要 `settingsSubPage` 等由 MainActivity 维护。
- **后果**：新增一个设置 = 改 `SettingsRepository` + `MainActivity` 的 state/回调 + `AppScaffold` 签名 + `PlayerStage` 签名 + 页面 UI；Compose 重组范围无法收敛（根层持有全部主题/设置状态）；Composable 无法单独预览/复用/测试。

#### P1-3 ViewModel ↔ Service 通信靠静态旁路；Service 单类承担 8 种职责
- **证据**：`PlayerViewModel.kt:152-168` 用 `MediaController` 连 `PlayerService` 是正确路线，但 `:193` 直接读 `PlayerService.lastAudioFormat`、`:437/445` 调 `startSleepTimerStatic/cancelSleepTimerStatic`、`:540-552`（`setSkipSilence`）走自定义 `SessionCommand`；`PlayerService.kt:111-150` companion 静态字段；`PlayerService.kt` 内同时有：焦点策略（989-1083）、淡入淡出（836-935）、其他 App 播放监听（1085-1206）、睡眠定时（1256-1318）、USB 路由重建（708-793）、通知（1320-1347）、`onCreate` 300 行（228-530）。另 `PlayerService.kt:154-160` 每次调用 `usbExclusivePlaybackActive()` 都 `getSharedPreferences().getBoolean(...)`。
- **后果**：服务一旦被系统回收，静态 `anchorServiceInstance` 为 null，睡眠定时等入口静默失败；Service 逻辑无法在 JVM 单测；改音频策略（如焦点/其他 App 暂停）要通读 1400 行神类，回归面巨大。

#### P1-4 播放解析链路 `runBlocking` + 全局上下文 + 路由分支散落
- **证据**：`SongDataSource.kt:76,126,152,199,253,294` 六处 `runBlocking`（在 Media3 DataSource 线程上阻塞等插件/API，超时预算 5–12 秒，`:29`）；`:60-80` 通过 `PluginContext.get()` / `PluginPlayback.currentSong` 全局取值；“走 BFF 还是直连 / 走插件还是内置”的判定散布在 `SongDataSource.kt`、`HomePage.kt:582,693`、`DiscoverPage.kt:1740`、`SearchPage.kt:1525,1555`、`PlaylistDetailPage.kt`、`BffApi.kt:44-55`、`KuGouApi.kt`（拦截器）。
- **后果**：切源/切后端成本高且容易漏分支；`runBlocking` 在网络回退叠加时占用线程池，冷启动/切歌卡顿与 ANR 风险；解析链无法去重、无法缓存（每次打开都重跑阻塞逻辑）。

#### P1-5 数据模型分裂：`SongInfo.filePath` 一个字符串承载 6 种协议
- **证据**：`model/SongInfo.kt`（model 包唯一 37 行文件，同时被 UI、Room 转换、MediaItem 构建、插件协议使用）；`filePath` 语义：本地绝对路径 / `"hash|audioId"`（酷狗）/ `"hash|audioId"` 也承载 `audioId` / `netease://<id>` / `tx://<id>?albummid=` / `kw://<id>` / `pubsrc://platform/id`（`data/search/PlatformSong.kt:22-60`、`SongEntity.kt:68-82` 的 `toSongInfo` 各自维护规则）；另有 `BffSong.toSongInfo()`（`BffApi.kt:141`）、Room 6 张表 9 个实体字段重复（`SongEntity.kt` 106 行塞 6 个实体）；播放队列用 Gson 序列化 `SongInfo` 恢复（`PlayerViewModel.kt:702`，结构一变即历史队列反序列化行为漂移）。
- **后果**：新音源/新字段要同时改 `PlatformSong`、`SongEntity`、`BffApi`、`SongDataSource` 与各页面判断；协议解析散落、无统一 `TrackId`/`MediaRef` 类型；序列化兼容靠运气。

#### P1-6 歌词子系统两套并行
- **证据**：`ui/lyrics/LyricParser.kt:94,134,158,216`（自写 KRC/YRC/网易解析）与内嵌 `com/mocharealm` 的 `QRCParser` + `KaraokeLyricsView`（`app/src/main/java/com/mocharealm/...` 42 文件 4,903 行）同时存在；`ui/lyrics/QRCParser.kt:13` 也是 `object QRCParser : ILyricsParser` 实现了 QRC 解析；`PlayerStage.kt:2213`（`LyricsDisplay`）在两套视图间选择；`data/LyricRepository.kt`（552 行）+ `AmllLyricFetcher` + `CrossSourceLyric` + `NeteaseLyricSource` 四个来源实现。
- **后果**：修一个逐字歌词边界 bug 要同步两边；多出 4,903 行无许可证/无版本的 vendored 代码；歌词渲染性能/交互差异会继续分叉。

#### P1-7 背景特效与底栏组件“代际并存”、互斥开关组合爆炸
- **证据**：背景 4 套：`ui/view/HyperBackground.kt`（707）+ `BgEffectPainter.java`（306）、`ui/effect/FluidAmbientBackground.kt`（354）、`ui/effect/FluidMeshBackground.kt`（318）+ `ui/effect/mesh/`（1,692）、`ui/effect/DynamicPlayerBackground.kt`（287）；对应设置项 `playerBgEnhance/playerHyperBg/playerFluidAmbientBg/playerMeshBg/playerCoverBlurBg` 互相排斥（`SettingsRepository.kt:444-490`）；底栏并存 `components/FloatingBottomBar.kt`(306)、`components/bottombar/FloatingGlassBottomBar.kt`(524)、`FloatingGlassPlayerCapsule.kt`(333)；`DampedDragAnimation` 有两个同名文件（`components/animation/` 356 行、`components/bottombar/` 131 行）。（注：胶囊底栏是用户确认的现行样式，另见记忆；此处只指出“并存”会增加理解/维护面，不代表要删。）
- **后果**：每加一种效果要把“状态位 × 设置页 × 播放器背景选择 × 舞台层（MainActivity） × 渲染实现”全改一遍；`LiquidGlassTokens` 与 `PackMaterial` 的全局生效还会影响无关页面。

#### P1-8 依赖与质量门禁缺失
- **证据**：见 P0-6 依赖双轨；无 ktlint/detekt/spotless 配置；CI 无 test/lint；单测：`CrossSourceLyricTest`(93 行)+`NeteaseSongParseTest`(110)+`StableDeviceIdTest`(46) 合计 249 行，其余 `ExampleUnitTest` 16 行；androidTest 13 个文件多数是实时网络/设备探针（`RealLxSourceTest`、`AudioPlaybackProbeTest`、`QualityProbeTest`）。
- **后果**：重构没有回归保护；USB/播放/歌词这些最复杂的逻辑无法自动验证；依赖升级靠人肉。

---

### P2 —— 值得处理但不阻塞当前迭代

1. **第三方代码无溯源**：`cpp/libusb` 49 文件无 LICENSE 文本（靠文件头 SPDX）；`cpp/usb` 56 文件无头；`com/mocharealm` 42 文件无头；README 未列 third-party notices → 建议 `THIRD_PARTY_NOTICES.md` + `LICENSE`。
2. **`publish/version.json` 由 CI 直接写主分支**：发布元数据与代码同仓同分支，tag 触发 commit 容易产生权限/冲突问题。
3. **`SettingsRepository` 逐属性 `edit().apply()`（105 处）**：主线程设置修改触发整份 XML 写回；注释已承认“松手才落盘避免每帧重写”（`PlayerStage.kt:262-266`），说明这是已知痛点的局部补丁，而非统一机制。
4. **本地目录污染工作流**：`backups/`（100+ PNG/tar/源码快照）、`ui-test-shots/`、`docs/` 截图靠人工管理（已 gitignore，不伤仓库，但拖慢 IDE/Gradle 索引与 `rg` 速度）。
5. **`docs/` 没有架构文档**：有 UI 审查、液态玻璃对比、插件设计，却没有 `ARCHITECTURE.md`（模块/边界/数据流/发布流程的唯一事实来源缺失）。
6. **`extractAlbumSeedHex` 等主题取色逻辑以 `LaunchedEffect` 跑在 MainActivity 根层**（`MainActivity.kt:339-353`），依赖 Coil/ImageLoader 与全局色缓存（`ui/effect` 内 `warmAlbumColorCache`）→ 看视频/播放器打开时每首歌触发两次预热，这是性能结构隐患而非 bug，但归入“根组件承担业务”。
7. **`apiReady`/`restored`/`pendingOnlinePlayJob` 等时序标志位在 ViewModel 里手工编排**（`PlayerViewModel.kt:116-127`）——正确但与全局静态状态叠加后，状态迁移图难以枚举。

---

## ⑤ 目标架构与渐进迁移路线图（不需推倒重来）

### 5.1 目标形态（建议模块划分）

```
:app                        壳：Application、MainActivity、唯一 NavHost、DI 装配、BuildConfig
:core:model                 纯 Kotlin：SongInfo→Track/MediaRef、播放队列/进度/音质等模型、
                            TrackId 密封类（Local/Http/Kugou/Netease/QQ/Kuwo/Plugin）
:core:common                协程工具、Result、日志、设备号等无 Android UI 依赖代码
:core:designsystem          【唯一】设计系统：Token、LxMusicTheme、LxControls、图标、
                            液态玻璃 token（改为不可变 data class + CompositionLocal，不再 object 可变）
:core:data                  仓库层 + Room + 统一的 SettingsStore（DataStore 或带 schema 的 prefs 封装）
                            + SessionManager（单一凭据 StateFlow），不 import Compose
:core:network               各源客户端实现（KuGou/Netease/BFF/QQ），暴露接口 MusicSource
:core:playback              PlayerService/MediaSession + QueueRepository + FocusController +
                            FadeController + SleepTimer + RouteController；只暴露 StateFlow 与
                            MediaController 自定义命令
:core:usb                   Kotlin USB 独占栈（现有 usb/ 包迁入）+ JNI bridge；C++ 源码与 CMake 留在这里
:core:plugin                QuickJS 插件运行时（接口化：PluginResolver，不触碰全局播放状态）
:feature:player             PlayerStage（拆成 Route/State/纯 UI 三段）+ 歌词子系统（合并两套解析到一套）
:feature:home / discover / search / mine / playlist / local / settings / usb-exclusive
:backend:vip-api            server_vip_api.js 迁出仓库或放进独立目录（自己的 package.json/README）
```

**依赖方向（单向）**：`feature → {core:playback, core:data, core:network, core:designsystem, core:model}`；`core:data → {core:model, core:common}`；`core:designsystem` 不依赖业务；`core:playback` 不依赖 `feature`。用 Detekt 规则或模块边界测试锁死。

**关键原则**
- **UI 不直接调网络/存储/原生**：Composable 只接收 `UiState` + 事件回调；数据获取都在 ViewModel/Repository。
- **状态归属唯一**：认证/账号 → `SessionManager`；设置 → `SettingsStore`（不可变快照 + Flow）；播放 → `PlaybackStateHolder`；主题 → `ThemeState`（由一份状态推导全部 token）。禁止新的顶层可变 `object`。
- **导航用类型**：`sealed interface AppDestination` + Navigation Compose（或自研有类型参数的路由栈），彻底移除 `selectedTab: Int` 与布尔旗标。
- **后端是边界**：BFF 是唯一在线入口（直连降级是否保留由产品决定），激活/VIP 在服务端强制；`LX_ADMIN_PASSWORD` 等不进 `BuildConfig`。

### 5.2 渐进迁移顺序（每一步可独立发布、不破坏现有功能）

#### 第 0 步：止血与安全基线（1–2 天，不改架构）
**做什么**
- 删 `gradle.properties:17` 的 `org.gradle.java.home` 与 `installations.paths`（改用 toolchain 自动探测），CI 统一 JDK 21；在 CI 增加 `./gradlew testDebugUnitTest lint`；release 增加 `isMinifyEnabled = true` + 必需 keep 规则并实机验证；移除 `BuildConfig.LX_ADMIN_PASSWORD`，清掉 `lx_test_plugin.js:17` 的 IP（并把这串 IP 当作已泄露处理，轮换服务器/激活码）；在仓库根加 `LICENSE` + `THIRD_PARTY_NOTICES.md`（列 libusb LGPL、NeriPlayer 派生文件、mocharealm、quickjs-android、MaterialKolor 等）；把 `rootProject.name` 改掉，`com.example.lxmusic` 暂不动（改 applicationId 会丢用户数据，放到第 3 步单独决策）。
- 补一个最小的“重构前冒烟清单”文档（见下）。
**如何验证（不破坏现有功能）**
- 新克隆 + 干净机器能 `./gradlew assembleRelease` 成功并安装；
- 走冒烟清单：本地播放、在线播放、网易云播放、USB DAC 独占插拔、歌词逐字、主题切换/工坊保存、设置重启保持、激活码流程、应用内更新检查；
- `testDebugUnitTest`、`lint` 在 CI 通过；APK 反编译确认无 `LX_ADMIN_PASSWORD`。
> 风险提示：开启 R8 是全项目唯一可能“改坏”的一步，需单独提交、准备 keep 规则（反射/Gson/Media3/QuickJS）并用真机回归。

#### 第 1 步：抽“接缝”，引入 core 模块与单一状态源（行为零变化）
**做什么（按顺序，每小步一个 PR，可随时停）**
1. 新建 `:core:model` + `:core:common`（纯 Kotlin）。把 `SongInfo`、`PlayerUiState`、`PlayerProgress`、`SoundUiState`、`PlatformSong` 等迁入并统一为 `Track`/`TrackId`；`SongEntity` 等 Room 实体留在数据模块，转换函数只保留一处（先保留旧类型别名/扩展函数过渡）。
2. 新建 `:core:data`：
   - 先把 `SettingsRepository` 的 `SettingsStore`（接口 + prefs 实现）抽出来，**去掉 Compose 依赖**（暴露 `Flow<SettingsSnapshot>`）；再在 UI 侧加一个 `rememberSettingsState()` 适配器，调用点暂时不改。
   - 把 36 个文件的 `getSharedPreferences` 逐文件迁到 `SettingsStore` / `CacheStore` / `SessionStore`（一次一文件，每次编译 + 跑单测）。合并 5 个 `*_cache` prefs 到统一缓存目录/Store。
   - `SessionManager` 接管 `KuGouApi.token/userid/...`、`NeteaseApi.authCookie`、`BffApi.vip*` 与 `VipConfigManager` 的持久化；`KuGouApi` 退化为无状态客户端（构造时注入 `SessionManager`），`MainActivity:285-298` 的启动恢复变成 `sessionManager.restore(ctx)` 一行。
3. 新建 `:core:network`：把 `KuGouApi`（先保留 `object` 门面委托到内部实例）、`NeteaseApi`、`BffApi`、`QQMusicApi`、`data/search/*`、Retrofit/OkHttp 客户端收拢；对外只暴露接口。`SongDataSource` 改为依赖 `TrackUrlResolver` 接口（BFF/直连/插件三选一的逻辑集中一处），`runBlocking` 换成 `suspend`（Media3 的 DataSource 是同步阻塞线程，用 `runInterruptible` 或专用执行器，不再阻塞调用线程的协程调度器）。
4. 新建 `:core:playback`：把 `PlayerService` 按职责拆成 Receiver/Controller 类（Focus、Fade、OtherAppWatch、SleepTimer、UsbRoute、Notification）；用 `SessionCommand` 或 `PlaybackStateHolder` StateFlow 替换 companion 静态；`PlayerViewModel` 只保留 UI 编排。
5. `:core:usb`、`:core:plugin`：把现有包原样挪入（包名/类名不变，只改 Gradle 模块与 `build.gradle.kts`），插件通过 `PluginResolver` 接口与 `PluginRuntime` 生命周期解耦 `PluginPlayback.currentSong`。
**如何验证**
- 每小步：`./gradlew testDebugUnitTest` + 编译 + 冒烟清单；纯移动类（第 5 步）用 diff 校验文件内容除 package 外无变化；
- 新增第 1 批真正的 JVM 单测：`SettingsStore` 读写/迁移、`TrackId` 解析、`TrackUrlResolver` 路由、`SessionManager` 恢复；
- 可加“架构守卫”测试（Konsist/ArchUnit）：`feature` 不得依赖 `android.content.SharedPreferences`、`core:data` 不得依赖 `androidx.compose`。

#### 第 2 步：导航与 UI 边界（feature 模块 + 路由 + 主题统一）
**做什么**
1. `:app` 只留 `MainActivity` + `NavHost`；定义 `sealed interface AppDestination`（Home、Discover、Mine、Search、Settings(section)、PlaylistDetail(id,type)、Player、Login…），把 `selectedTab` 0..19 与全部布尔旗标逐条映射为路由；`BackHandler` 全部删除，返回栈由 NavHost 管；保留与现在一致的转场动画（用 NavHost 的 enter/exitTransition 复刻 280/300ms）。
2. `AppScaffold` 的 `when(tab)` 各分支拆成 `feature:*` 的入口 `Route`（`viewModel()` 拿状态，Composable 只拿 `UiState`）；`PlayerStage` 70 参数改为 `PlayerUiState`（一个不可变 data class）+ `PlayerActions`（事件接口），歌词字号等设置走 `SettingsStore` 而不是 6 个回调；`SettingsPage` 按 section 拆文件并改由路由分发；`ThemePackStudio/ModernAppearance/ThemePackSection/ThemeCustomization` 收拢到一个 `:feature:settings` 包。
3. 主题收口：`ui/theme` + `ui/design` 合并成 `:core:designsystem` 一套（删同名重复定义与旧 `LxChrome`）；`LiquidGlassTokens` 改成 `LiquidGlassSpec` 不可变对象由 `LxMusicTheme` 提供 CompositionLocal；`MainActivity:322-402` 的 15 个双向同步消失，改为 `ThemeState` 单向 flow：`SettingsStore → ThemeResolver → LxMusicTheme`。
**如何验证**
- 截图基线对比（仓库已有 `backups/*.png` 与 `ui-test-shots/` 工作流）：首页/发现/我的/搜索/设置/播放器封面/歌词/USB 设置/主题工坊逐页对比；
- 返回键矩阵手测：播放器展开→歌词→漫游→声音设置→均衡器→榜单→公开歌单→登录→激活弹窗，与现状一致；
- 旋转/进程重建（开发者选项“不保留活动”）后所在页面与滚动位置可接受回退；
- Compose Preview 可独立渲染主要页面（参数解耦的副产物）。

#### 第 3 步：加固与长期治理
- 质量门禁：Detekt/Ktlint + 模块边界规则 + 单测覆盖率门槛（从 core 模块 60% 起）；CI：`assembleDebug + testDebugUnitTest + lint + 关键 connected 冒烟（可选自托管 runner）`；release 流程：版本号由 git tag 推导、强制签名（缺 secret 直接失败）、上传 mapping 文件、不直接写 master。
- `applicationId` 迁移（可选）：若决定改包名，先做“设置 + 数据库 + 激活设备号”导出/导入迁移向导（或保留数据目录方案），再改 `applicationId`；否则永久保持 `com.example.lxmusic` 或在第 0–1 步就改（改动越早成本越低，但会丢旧用户数据，需产品决策）。
- 插件/后端边界固化：`backend/vip-api` 独立依赖与测试；客户端不再内置管理员凭据；所有 HTTP 收口到单一 `NetworkClient`（统一超时/重试/证书/日志脱敏）。
- 文档：`ARCHITECTURE.md`（模块图、依赖规则、状态归属表、发布流程、密钥/签名清单）+ 冒烟清单入库。

**为什么不推倒重来**：42% 以上的代码行是硬攒出来的领域知识与实机调校（USB UAC2 反馈环 17.7k 行 C++、逐字歌词对齐、交叉淡化/焦点策略、插件协议、主题取色），代码注释记录了大量“实机才暴露”的决策（如 `PlayerStage.kt:222-226`、`PlayerService.kt` 多处、`Theme.kt:83`）。重写会把这些行为重新踩一遍坑；而上述每一步都是“移动 + 委托 + 替换调用点”，旧行为由现有二进制/手动冒烟与逐步新增的测试兜底，可随时停下发版。

---

## ⑥ 我判断的“最差结构点 Top 5”

1. **`MainActivity.kt`（4,034 行）是事实上的“导航 + 启动恢复 + DI + 根状态机”**：20 个 Int tab、≈15 个正交页面旗标、169 个 `remember*`、手写 BackHandler，页面渲染内联在 3,379 行 `AppScaffold` 的 `when(tab)` 里（`MainActivity.kt:244,655,693,1433-1490,2394-3275`，其中 `12 -> SettingsPage(...)` 单独占 `:2805-3193`）。任何新页面都要改它 5 处。
2. **全局可变静态状态网**：77 个顶层 `object`，`KuGouApi`/`BffApi`/`NeteaseApi` 的 `@Volatile` 凭据与配置、`PlayerService` companion 静态实例与 Flow、`ActivationState`、`LiquidGlassTokens`、`PluginContext/PluginPlayback`、`AudioReactive` 等互相耦合；`MainActivity.kt:285-298` 明说“晚一步就空数据”，`KuGouApi.kt:1955-1965` 记录过由此产生的串号 bug。正确性依赖初始化顺序。
3. **`SettingsRepository` + 19 个 prefs 文件的存储碎片化**：`SettingsRepository` 1,217 行、91 属性、94 个 Compose state、105 次 `edit()`（数据层依赖 Compose）；同时 36 个文件（20 个在 UI）绕过它直读同一批 prefs，播放队列整段 Gson 塞 prefs（`PlayerViewModel.kt:735-750`）。“改了没反应 / 两处不一致”是结构必然。
4. **UI 所有权缺失的巨型 Composable**：`PlayerStage` 2,602 行 / 70 参数（`PlayerStage.kt:200-293`）；`SettingsPage` 4,376 行 / 7 子页 / 8 处 prefs（`SettingsPage.kt:491,876-1057`）；设置项以“值 + onChange + onPersist”三件套穿 4 层；主题系统横跨 `ui/theme`、`ui/design`、`ui/effect`、`ui/settings`、`ui/components` 且存在两个同名 `LxChrome`。
5. **专业开源/旗舰基线缺失**：32 个 Kotlin 文件带 GPLv3 头（NeriPlayer 派生）而仓库无 LICENSE/第三方声明；服务器 IP:端口留在 HEAD 的测试资产与 5 个历史提交里；`LX_ADMIN_PASSWORD` 被编进 BuildConfig（未使用）；release 未混淆；`gradle.properties:17` 写死本机 JDK 路径；CI 无测试/lint 且直接向 master 回写 version.json；模板包名 `com.example.lxmusic` 与 `rootProject.name = "MyComposeApp"`。

---

## 附：未证实 / 存疑之处

1. **未运行任何构建**：AGP 9.1.1 + Kotlin 2.3.21 + Gradle 9.5.1 + compileSdk 37 在当前环境能否成功 `assembleDebug/Release` 未验证；`gradle.properties:17` 与本机路径匹配与否未验证（本机确实是 Windows + jdk-21.0.12.1 路径的可能性高，但 CI 上必然不匹配是配置事实，实际报错形态未验证）。
2. **许可证结论仅为文件证据推断**：GPLv3 结论来自 32 个源文件头部声明与 50 个文件的 NeriPlayer 提及；未核对上游仓库当前许可条款、文件边界（哪些是原创、哪些是改编），“是否必须整包 GPLv3”需作者/法务确认。`com/mocharealm` 42 个文件的来源与许可证无任何头信息，**仅从包名推断**为 accompanist-lyrics 系代码，未独立核实。
3. **`cpp/usb` 17,713 行的来源**：无版权头，Kotlin 注释指向 NeriPlayer，但无法确认逐文件对应关系。
4. **服务器 `39.96.75.20`**：未做任何网络探测；是否仍在服务、是否已更换、`keystore.properties` 中 `STORE_PASSWORD/KEY_PASSWORD`（明文值）是否与线上 keystore 一致，均未验证。已确认的是：该 IP 在 HEAD 的 `lx_test_plugin.js` 与 5 个历史提交里出现，`keystore.properties`/`release.jks`/密码串未出现在 git 历史。
5. **VIP/激活绕过与更新安装安全性**：`ActivationState` 只控 UI、`UpdateChecker` 未见 APK 哈希/签名校验（`UpdateChecker.kt` 中无 sha/md5/signature 相关代码），属于静态阅读推断，未做抓包/改包/替换 APK 实测；BFF 服务端实现不在仓库，未审计。
6. **“USB 独占/播放/歌词 42% 为领域知识”**：这是对代码注释与文件职责的判断，不是精确度量；无 git blame/作者访谈佐证。
7. **工作区有 89 项未提交改动**（81 M / 8 ??），本报告行号基于当前工作区快照，与 HEAD 可能有少量偏移；涉及文件如 `MainActivity.kt`、`PlayerViewModel.kt`、`SettingsRepository.kt` 均在改动列表中。
