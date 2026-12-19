# LxMusic 代码质量、正确性、安全与隐患审计（B 评审：只读）

> 评审范围：`app/src/main/java`（248 个 `.kt`，约 8.93 万行）、`app/src/main/cpp`（除第三方 libusb 外 59 个文件约 1.89 万行）、`server_vip_api.js`、`app/build.gradle.kts`、`AndroidManifest.xml`、res/xml。
> 方法：只读扫描（文件行数、函数大块、危险模式计数、重复块、硬编码、日志泄露）+ 对 `MainActivity.kt` / `PlayerService.kt` / `SongDataSource.kt` / `KuGouApi.kt` / `VipConfigManager.kt` / `UpdateChecker.kt` / `BffApi.kt` / `LxPluginRuntime.kt` / `PluginStore.kt` / `usb/*` / `server_vip_api.js` 逐段阅读。未运行 gradle、未联网、未改源码。
> 仓库里 `git status` 显示大量已修改但未提交的 Kotlin 文件，本报告按工作区当前内容评审；行号以当前文件为准。
> 保护隐私：本文只引用键名/字段名，不复制 `keystore.properties`、`release.jks`、`local.properties`、`server_vip_api.js`（含激活码表）里的真实值。

---

## ① 一句话总评

这不是一个"代码风格不好但架构扎实"的项目，而是一个**表面功能极全、内部却多处带线上级硬伤**的个人项目：发布签名/凭据明文入库且未混淆、激活码与 VIP Token 通过明文 HTTP 下发、主播放线程与主线程之间存在裸 `runBlocking`、文件 IO 与网络请求大量无超时/无取消/空 catch；插件运行时把 QuickJS 的 Java 桥（含任意 URL HTTP、任意 Cookie 注入）直接暴露给导入的 JS 脚本。对比"大厂级/专业开源级"，最缺的不是重构而是**把 P0 的信任边界、并发正确性、发布工程学补齐**。

---

## ② 量化扫描表

### 2.1 规模与热点文件

| 指标 | 数值 | 说明 |
|---|---|---|
| Kotlin 文件 / 行数 | 248 / 89,344 | 含 `com/mocharealm/accompanist/lyrics`（第三方移植，约 20 个文件） |
| C/C++（不含 libusb） | 59 文件 / 18,915 行 | `usb_exclusive_bridge.cpp` 单文件 6,748 行 |
| 最长 Kotlin 文件 | `SettingsPage.kt` 4,305 | 单文件包含 9 个顶层 Composable + 多个 `internal fun` |
| 次长 | `MainActivity.kt` 3,811、`KuGouApi.kt` 2,804、`PlaylistDetailPage.kt` 2,749、`PlayerStage.kt` 2,488、`DiscoverPage.kt` 2,028、`SettingsUsbContent.kt` 1,988 | 详见下表 |
| `server_vip_api.js` | 10,800 字节、3 个激活码条目、~330 行 | 仅内存限流；`/config` 无限流（见 B-P1-5） |

**Top 15 最长 Kotlin 文件（`app/src/main/java/com/example/lxmusic/...`）**

| 行数 | 文件 |
|---:|---|
| 4,305 | `ui/pages/SettingsPage.kt` |
| 3,811 | `MainActivity.kt` |
| 2,804 | `KuGouApi.kt` |
| 2,749 | `ui/pages/PlaylistDetailPage.kt` |
| 2,488 | `ui/pages/PlayerStage.kt` |
| 2,028 | `ui/pages/DiscoverPage.kt` |
| 1,988 | `ui/pages/SettingsUsbContent.kt` |
| 1,585 | `ui/pages/SearchPage.kt` |
| 1,446 | `ui/settings/ThemePackStudio.kt` |
| 1,363 | `ui/pages/HomePage.kt` |
| 1,319 | `PlayerService.kt` |
| 1,151 | `data/SettingsRepository.kt` |
| 1,134 | `usb/sink/UsbExclusiveAudioSink.kt` |
| 1,089 | `ui/pages/MinePage.kt` |
| 1,053 | `usb/session/UsbExclusiveSessionController.kt` |

### 2.2 超长函数 / 超长 Composable（粗略括号匹配，≥80 行共 140 个）

| 函数 | 行数 | 位置 |
|---:|---:|---|
| `AppScaffold` | **3,357** | `MainActivity.kt:655` **（整个应用页面/导航/覆盖层/弹窗/登录/歌词/漫游/背景……全部内联在一个 Composable）** |
| `HomePage` | 1,161 | `ui/pages/HomePage.kt:245` |
| `CollectionDetailPage` | 1,091 | `ui/pages/PlaylistDetailPage.kt:1684` |
| `SearchPage` | 1,018 | `ui/pages/SearchPage.kt:466` |
| `PlayerStage` | 988 | `ui/pages/PlayerStage.kt:200` |
| `SettingsUsbContent` | 942 | `ui/pages/SettingsUsbContent.kt:124` |
| `SearchPlaylistDetailPage` | 841 | `ui/pages/PlaylistDetailPage.kt:825` |
| `MinePage` | 800 | `ui/pages/MinePage.kt:102` |
| `PlaylistDetailPage` | 677 | `ui/pages/PlaylistDetailPage.kt:133` |
| `SettingsPlayerStageContent` | 620 | `ui/pages/SettingsPage.kt:3084` |
| `SettingsGeneralContent` | 606 | `ui/pages/SettingsPage.kt:1628` |
| `SongContextMenuActions` | 599 | `ui/components/SongContextMenuActions.kt:70` |
| `ThemeSeedColorDialog` | 550 | `ui/components/ThemeSeedColorDialog.kt:180` |
| `MiniPlayerBar` | 522 | `ui/components/MiniPlayerBar.kt:121` |
| `PlaylistManagerPage` / `PlaylistManagePage` | 521 / 512 | 两个几乎同名的页面并存（见 B-P2-3） |
| `SettingsAppearanceContent` | 499 | `ui/pages/SettingsPage.kt:1096` |
| `SettingsPlaybackContent` | 491 | `ui/pages/SettingsPage.kt:3816` |
| `onCreate`（Service） | 477 | `PlayerService.kt:228` |
| `NeteaseHomePage` | 465 | `ui/pages/NeteaseHomePage.kt:95` |
| `SettingsPage` | 461 | `ui/pages/SettingsPage.kt:491` |
| `KaraokeLyricsView` | 455 | `com/mocharealm/.../KaraokeLyricsView.kt:210` |
| `SettingsProxyContent` | 437 | `ui/pages/SettingsPage.kt:2252` |

**说明：** `AppScaffold` 的单函数 3,357 行比很多完整 App 的全部 UI 还长；它是整个应用唯一的状态容器——`selectedTab`、`showPublicPlaylist`、`showPublicAlbum`、登录页、播放器展开、设置、发现、搜索…全部是同一 Composable 内部的 `remember` 局部变量。任何一处状态更新都会触发整个作用域重组（recomposition），并让"条件渲染 A 时 `!!` 另一个状态"的崩溃成为必然隐患（`MainActivity.kt:3195`：`if (showPublicPlaylist != null) { PublicPlaylistDetailPage(playlist = showPublicPlaylist!!) }`，Compose 的延迟重组/动画退出窗口里 `!!` 无必要且危险）。

### 2.3 危险模式计数（Kotlin 主源码 248 个文件）

| 模式 | 次数 | 命中文件数 | 最严重示例（file:line） |
|---|---:|---:|---|
| `GlobalScope` | 0 | 0 | 已清零（历史重构成果）；但见下"伪安全"作用域 |
| `runBlocking` | 9 | 1 | `SongDataSource.kt:76` / `:126` / `:152` / `:199` / `:253` / `:294`（**在 Media3 的 `DataSource.open()` 内同步阻塞，ExoPlayer 加载线程或主线程都会被卡住**） |
| `Thread.sleep` | 3 处 / 2 文件 | 2 | `PluginSongStore.kt:66`（后台线程可接受）；`UsbExclusiveAudioSink.kt:1151`（`sleepQuietly`，若从主线程/渲染线程调用即卡 UI） |
| 空 catch（`catch (_: Exception) {}` 等单行） | 31 | 13 | `KuGouApi.kt:2726`；`MainActivity.kt:951/969/1241`；`SearchPage.kt:564/568/718`；`DiscoverPage.kt:495/511/553/1560`；`SettingsPage.kt:857` |
| `catch (…: Exception/Throwable)` 总数 | 152 | 60 | **校验结果：35 处 catch 之后 3 行内完全未使用捕获变量**（相当于静默吞掉），最危险见 B-P0-6 更新流程签名缺失 |
| `!!` 非空断言 | 38 | 21 | `MainActivity.kt:940/1000/3195/3206`；`KuGouApi.kt:386/2081`；`SongDataSource.kt:302/306`；`VipConfigManager.kt:131`；`WallpaperCropDialog.kt:190` |
| `lateinit` | 3 | 2 | `LxPluginRuntime.kt:75/76`（`quickJs`/`context` 未初始化即被跨线程访问）；`RecordShelfView.kt:145` |
| `synchronized` | 77 | 18 | 大量集中在 `UsbExclusiveSessionController`、`UsbExclusiveAudioSink`、`VipConfigManager:99`（在持有 `synchronized` 内做 SharedPreferences 读写） |
| `Handler(` / `Looper.getMainLooper` | 9 / 12 | 5 / 6 | `MainActivity.kt:581`、`PlayerService.kt:231` |
| `System.exit` / `killProcess` | 0 | 0 | 无 |
| `Log.*` | 236 | 47 | 见 2.5 凭据日志泄露 |
| `printStackTrace` | 2 | 1 | 第三方 `KugouKrcMetadataDecoder.kt:33` |
| `Dispatchers.Main` / `Dispatchers.IO` | 72 / 146 | 19 / 43 | `MainActivity.kt:922`、`PlayerService.kt:108` |
| 非 remember 的 `CoroutineScope(...)` | 7 对象 | 7 | `PlayerService.kt:108`、`MusicScanner.kt:18/32/92`（**每次调用新建 `CoroutineScope(Dispatchers.IO)` 且从不 `.cancel()`**）、`SongContextMenuActions.kt:687`、`RecordShelfPreview.kt:33`、`RecordShelfView.kt:120` |
| `remember { ... }` | 701 | 61 | 见 2.4 |
| `LaunchedEffect` | 200 | 51 | `MainActivity.kt:879`（119 行，内嵌 `coroutineScope { launch(Dispatchers.IO) {...} }` 并发拉歌词）；`HyperBackground.kt:292` |
| `rememberCoroutineScope` | 46 | 36 | `SettingsPage.kt:798`（在 `if (isLoggedIn)` 分支内调用 `rememberCoroutineScope`——**条件调用 Composable 函数违反 Compose 规则**） |
| `rememberAsyncImagePainter` | 74 | 22 | 见 2.4 |
| `collectAsState`（非 lifecycle-aware） | 13 | 8 | `MiniPlayerBar.kt:67` 等；全项目 `collectAsStateWithLifecycle` 仅 2 处 |
| `derivedStateOf` | 52 | 19 | — |
| `SharedPreferences` 读取/引用 | 142 | 40 | `SharedPreferences` 名：`settings`×32、`auth`×11、`mine_state`×10、`rank_cache`×6、`home_cache`×5、`playback`×4 等 |
| `EncryptedSharedPreferences` / `androidx.security` | **0 / 未引入依赖** | — | 凭据全部明文 SharedPreferences（B-P0-3） |
| `Base64.` | 18 | 6 | `LyricRepository.kt:370` 等（非凭据用途为主） |
| `TrustManager` / `HostnameVerifier` / `X509TrustManager` | **0** | 0 | 无 TLS 校验关闭（结论：无此项风险） |
| `usesCleartextTraffic` / `networkSecurityConfig` | 未显式设 `usesCleartextTraffic`，但 `network_security_config.xml:3` **`<base-config cleartextTrafficPermitted="true">`** | — | 全域名明文 HTTP 放行（B-P0-1 的必要条件）；同时 `http://` 内网地址硬编码在 `NeteaseApi.kt:471/556/559/562`、`KuGouApi.kt:1870`、`PublicSearchProviders.kt:73/252` 等 |
| 导出的 Activity / Service | 2 | — | `MainActivity`（launcher，`exported=true`）、`UsbDeviceAttachedActivityAlias`（`exported=true`，USB_DEVICE_ATTACHED）；`PlayerService` `exported=false` 正确 |
| 原生危险模式（除 libusb） | `memcpy` 8（3 文件）、`reinterpret_cast` 8、`catch(...)` 33（4 文件）、`static` 全局 2、`malloc/new` 0 | — | 原生桥整体是 C++ 风格，没有裸 malloc/strcpy 泛滥 |

### 2.4 资源、生命周期与 Compose

| 模式 | 数值 / 位置 | 判断 |
|---|---|---|
| `rememberAsyncImagePainter(model = Uri.parse(backgroundImageUri))` 重复 5 次 | `MainActivity.kt:1593/3186/3214/3241/3268` | 每次重组都重新解析同一 URI；同一张背景图在 5 个叠加层各起一个 painter（每个持有独立内存缓存引用），是重复代码 + 内存浪费（P2） |
| 条件调用 `rememberCoroutineScope()` | `SettingsPage.kt:798`（位于 `if (isLoggedIn)` 块内） | **Composable 调用顺序不稳定**：登录态变化时槽位错位，可能导致退出登录后旧 scope 被复用/状态错乱（P1） |
| 组合函数内直接读 SharedPreferences / 做 `JSONArray` 解析 | `SettingsPage.kt:153-173`、`loadThemePresets` 在组合路径（`SettingsPage` 再截入）中同步读 prefs | 主线程 IO，且加载失败只打日志返回空列表 |
| 无条件 `withContext(Dispatchers.IO)` 同步 `file.readText()` | `LyricRepository.kt:164-184`（`getCachedLyric` 在主线程被 `AppScaffold` 初始调用时会读盘） | 首帧小抖动 / STRICTMODE 风险（P2） |
| 无界协程作用域 | `MusicScanner.kt:18/32/92`：`CoroutineScope(Dispatchers.IO).launch { ... }` | 每次扫描都新建一个永不取消的作用域；扫描 5 次 → 5 条并发 IO 互相覆盖结果（P1） |
| Service 内全量 `Handler(Looper.getMainLooper())` + `serviceScope` | `PlayerService.kt:108/231` | 设计尚可；`onDestroy` 里有 `serviceScope.cancel()` 与 7 个 `unregisterReceiver`（B-P1 之外，总体是正面） |
| `EqualizerController.release()` / `mediaSession.player.release()` | `PlayerService.kt:1407-1411` | 资源释放到位 |
| `BitmapFactory.decode*` | 12 处（4 文件），`recycle()` 12 处 | 基线持平，未做严格 inSampleSize 计算（读取 `AudioArtFetcher.kt:30/37` 无尺寸上限） |
| `rememberAsyncImagePainter` + `Coil` | 74 次 | 可接受，但 5 处背景 painter 未合并 |

### 2.5 硬编码、凭据、日志与发布工程

| 检查项 | 结果（脱敏） | 位置 |
|---|---|---|
| 默认后端地址写死进二进制 | `BuildConfig.LX_SERVER_URL` 默认值 `http://your-server:3000/`；`NeteaseApi` 默认 `http://your-server:3001/`；`NeteaseApi.kt:471/556/559/562` 又把 `your-server` 写死 4 遍 | B-P1-1 |
| 实际服务器地址/密码经 BuildConfig 注入 | `LX_SERVER_URL=***`、`LX_BFF_URL=***`、`LX_ADMIN_PASSWORD=***`、`LX_UPDATE_VERSION_URL=***`（app/build.gradle.kts:35-39） | 值与 `keystore.properties` 同源；**`LX_ADMIN_PASSWORD` 一旦注入就会出现在反编译的 `BuildConfig` 静 class 里** |
| 签名/密钥文件是否入库 | `git ls-files` 显示 `keystore.properties`、`release.jks`、`local.properties`、`server_vip_api.js` **均不在 git 跟踪内**（.gitignore 生效），但**这些文件就躺在仓库根目录**且 `release.jks` 存在（2,730 字节） | B-P0-3：不是"已泄漏到 GitHub"，是"和源码同目录、无加密、任何人拿到目录即拿到签名" |
| 激活码表 | `server_vip_api.js` 内 `ACTIVATE_CODES` 有 3 个明文激活码（`LX***` 3 条，有效期至 `2026-12-31`，备注为"朋友1/朋友2/备用"） | 值不复制；这些是**真实可激活的凭据**且明文在未加密文件里（B-P0-2） |
| TLS 校验关闭 | 无（0 处 TrustManager 自定义） | 正面结论 |
| 凭据日志泄露 | `VipConfigManager.kt:300` 打印激活接口完整响应 `$body`（含 token/userid）；`:385` 打印 `refreshToken response: $body`；`LoginPage.kt:268` `token=$token`；`PlaylistPage.kt:66` `token=$token`；`SongDataSource.kt:353` 打印 `ownerToken.take(10)` 与 `token.take(10)`；`LoginTokenKeeper.kt:90` 打印响应 `body` | 即使 release 关日志，`Log.e/w/d` 无 `BuildConfig.DEBUG` 门控，第三方 ROM 日志采集/用户"反馈日志"会把凭证带出去（B-P1-2） |
| `HttpLoggingInterceptor` | `KuGouApi.kt:2744` 与 `NeteaseApi.kt:691` **已正确用 `BuildConfig.DEBUG` 门控**（release NONE），Netease 侧还 `redactHeader("Cookie"/"X-Vip-Code"/"X-Vip-Device")`；**但 KuGou 侧未 redact**（DEBUG 包会打出 Cookie 头） | B-P2-1（DEBUG 才生效） |
| 明文存储凭据 | 酷狗 token/userid：`auth` SharedPreferences（`MainActivity.kt:291`）；服务端下发 Cookie（t1/vip_token 等）：`settings` prefs 的 `kugou_server_cookies` 整段 JSON（`MainActivity.kt:1355`）；网易云 Cookie（MUSIC_U）：`netease_auth` prefs（`NeteaseAuth.kt:12/43/74`）；VIP token：`vip_config` prefs（`VipConfigManager.kt:55`） | 无 `EncryptedSharedPreferences`、无 Keystore 包装；`allowBackup="true"` 且 `backup_rules.xml`/`data_extraction_rules.xml` 为空模板 → 云备份/设备迁移会把全部登录态+"借号"VIP token 带走（B-P0-3） |
| Release 构建 | `isMinifyEnabled = false`、无 `isShrinkResources`、`proguardFiles` 只挂了文件但未启用；`applicationId = "com.example.lxmusic"`（示例包名）；`versionCode = 12` / `versionName = "3.7.65"` | B-P1-3 |
| 更新包校验 | `UpdateChecker.kt:284-346` 下载多镜像 APK 后直接 `saveToPublicDownload` → `installApk`，**全文无 SHA-256/签名/hash 校验**；镜像列表含 5 个第三方前缀代理（`gh-proxy.com` 等，`UpdateChecker.kt:234-240`）+ `version.json` 的 `apkMirrors` 可被服务端任意追加 | B-P0-4 |
| 证书/域名校验（更新源） | 仅靠 HTTPS；`versionJsonUrls` 优先读 `LX_UPDATE_VERSION_URL`（可被构造成 http？`UpdateChecker` 未校验 scheme） | B-P1-4 |

### 2.6 重复代码

**同一逻辑/常量多处复制（rg/脚本 8 行窗口统计）**

| 重复模式 | 次数 | 代表位置 |
|---|---:|---|
| `raw.replace("{size}", "240").replace("http://", "https://")`（封面 URL 归一化） | **≥28 处**（`KuGouApi.kt` 内 19 处：`41/96/276/319/378/524/571/610/685/717/838/917/1041/1230/1270/1307/1340/1373/1408`；另有 `Public*Providers`、`KugouYuekuProvider`、`MinePage`、`PlaylistManagePage`） | 未抽 `normalizeCoverUrl()` |
| `"http://your-server:3001/"` | 4 处 | `NeteaseApi.kt:471/556/559/562` |
| `rememberAsyncImagePainter(Uri.parse(backgroundImageUri))` 块 | 5 处 | `MainActivity.kt:1593/3186/3214/3241/3268` |
| 歌单卡片 `Box { ... shape = RoundedCornerShape(topStart=20.dp...) ... }` 整段 | 8 文件完全同 8 行（`DiscoverPage`、`HomePage`、`PlaylistDetailPage`、`RankDetailPage`、`SongListPage`、`PreviewPushPageSongSection`…） | 未抽公共 `SongCard` |
| 去重后 8 行块重复组 | **>60 组**（含 import 头，非 import 仍有 ~20 组） | 注释/UI 模板复制为主 |
| `Query → Retrofit 懒单例` | `KuGouApi.createService()` 与 `createOwnerService()` 90% 相同（仅差 `cookieJar` 与 `ownerCookieInterceptor`，`KuGouApi.kt:2739-2868`） | 抽 `buildClient(cookieStrategy)` |
| `SettingsPage` 的各 `Settings*Content` 内联重复行样式 | 4 个 Content 函数各 400-600 行 | 应抽设置项组件 |
| License 头（GPL，32 个文件） | 32 | 不是缺陷，仅告知 |

---

## ③ 最差代码清单（按 P0→P1→P2）

> 严重度：**P0** = 阻塞上线/可被直接利用/会丢数据或装进恶意包；**P1** = 明显质量债、真实线上事故概率高；**P2** = 打磨项。
> 确定性：**已证实** = 读码可复现；**疑似** = 依赖运行条件/第三方行为。

### P0（3 条）

#### B-P0-1 · 激活码 + VIP Token 走明文 HTTP，且网络配置全域名允许 cleartext
- **位置**：`VipConfigManager.kt:171-177`（`vipEndpoint` 拼 `http://…/vip/activate`）、`:294`、`:379`；`app/src/main/res/xml/network_security_config.xml:3`（`cleartextTrafficPermitted="true"`，整份配置无 exception 限制）；`NeteaseApi.kt:471`、`KuGouApi.kt:1870` 默认 `http://`；`MainActivity.kt:285-287` 把用户填的 `bff_url` 原样当 base。
- **问题**：激活接口 `GET /vip/activate?code=…&device_id=…` 与 `/vip/config` 的响应 `token`/`userid` 全在 URL 与响应体里，URL 还会进日志；`network_security_config` 又允许所有域名明文 HTTP。用户只要处于公共 Wi-Fi/运营商劫持环境，攻击者即可截获激活码（可转卖）、VIP token（可白嫖/耗尽）并伪造响应（返回自己的 token）。
- **后果**：可被第三方直接"借用"激活码与 token；中间人可让客户端连接到伪 BFF；真实线上安全事故：**已证实**（读码即可）。一旦有公开激活码表（见 P0-2）与被测用户，这是最优先被利用的入口。
- **修复方向**：`network_security_config` 改为 `cleartextTrafficPermitted="false"` + 仅对开发用 `domain-config` 白名单例外；激活接口强制 HTTPS，并在客户端对非 `https://` 的 base 拒绝启动（开发态用 `debug` 变体）；token 改为通过 POST body/头传递，避免进 URL；不默认 `LX_SERVER_URL` 指向 http。

#### B-P0-2 · 激活码/管理员口令/签名与服务器地址以明文与源码同目录存在
- **位置**：仓库根 `keystore.properties`、`release.jks`、`local.properties`、`server_vip_api.js`（均被 .gitignore 忽略，但真实文件在磁盘）；`server_vip_api.js:20-40`（3 个 `LX***` 真实激活码、`VIP_TOKEN` 回退占位）以及 `:200-260` 管理员接口直接 `admin_key !== ADMIN_KEY`。
- **问题**：虽然没提交到 git（合理），但 `release.jks` + `keystore.properties`（`STORE_PASSWORD=***`、`KEY_PASSWORD=***`、`LX_ADMIN_PASSWORD=***`、`LX_BFF_URL=***`）与源码放在一起，任何人拿到这个目录（备份、压缩包、分享）即同时获得**发布签名私钥 + 后端管理口令 + 激活码表**。`server_vip_api.js` 把激活码直接写在源码数组里，管理员 JSON 接口用 `===` 比较口令（无 timingSafeEqual）、`express.json()` 未限 body、`/vip/config` 完全无限流（只有 `/activate` 调用了 `isLimited`）。
- **后果**：拿到目录的人可以签"正版包"覆盖安装、调用 `/status`/`/unbind` 篡改激活状态、无限刷 `/config` 枚举激活码；真实线上事故：**已证实**（文件存在性）+ 被滥用为**疑似**（需要泄露路径）。
- **修复方向**：`keystore.properties`/`release.jks` 移出项目树（或改环境变量注入/CI secret）；`server_vip_api.js` 激活码迁到数据库或至少读环境变量/加密文件；管理接口用 `crypto.timingSafeEqual`、加 IP 白名单与 `/config` 限流；`express.json({limit:'16kb'})` 且 `x-forwarded-for` 仅在可信代理后采信；仓库里只留 `.example`。

#### B-P0-3 · 全部登录态/激活态明文 SharedPreferences + `allowBackup="true"` + 空备份规则
- **位置**：`MainActivity.kt:291-296`（启动把 `auth` prefs 的 token 注入 `KuGouApi.token`）、`:1350-1368`（服务端下发的 `t1`/`vip_token` 等 Cookie **整段 JSON 存进 `settings` prefs 的 `kugou_server_cookies`**）；`NeteaseAuth.kt:12/31-43/73-77`（`netease_auth` 存 `MUSIC_U` cookie）；`VipConfigManager.kt:51-57`（`vip_config` 存激活码、设备号、VIP token、userid）；`AndroidManifest.xml:27` `android:allowBackup="true"`；`res/xml/backup_rules.xml` 与 `data_extraction_rules.xml` 是原样未改的示例（空 include/exclude）。
- **问题**：所有能换钱或能冒用身份的凭据（酷狗 token/t1/vip_token、网易云 MUSIC_U、激活码、VIP token）都是 `MODE_PRIVATE` 明文文件；`allowBackup=true` 且备份规则为空 → 云备份 / `adb backup`（Android 11 及以下）/ 设备迁移会把它们一并复制；应用无 `EncryptedSharedPreferences`、无 Keystore 包装；root/模拟器/设备被检时全部可取。
- **后果**：设备丢失/备份泄露 → 账号被登 + VIP 借号 token 被复用；配合 `/vip/config` 无限流（P0-2）还可以直接用 deviceId 查 token；确定性：**已证实**（读码即可）。
- **修复方向**：`allowBackup="false"` 或至少在两个规则文件里显式 `exclude` 所有含凭据的 prefs（`auth`、`netease_auth`、`vip_config`、`vip_device_identity`、`settings` 里的 `kugou_server_cookies`/`bff_url`）；凭据改 `EncryptedSharedPreferences`（Keystore AES-GCM）或至少用 Keystore 派生密钥 AES；VIP token 不要持久化明文（可按需 refresh）；`kugou_server_cookies` 拆分，服务端 Cookie 不要整段落 `settings`。

#### B-P0-4 · 应用内更新：APK 来自第三方镜像前缀代理 + 无任何完整性/签名校验
- **位置**：`UpdateChecker.kt:52-69/230-248/284-346`，`AppUpdateDialog.kt:302-346`。
- **问题**：`buildMirrorUrls` 把 GitHub 直链包进 5 个第三方代理（`gh-proxy.com`、`ghproxy.net`、`ghfast.top`、`gh.llkk.cc`、`mirror.ghproxy.com`）；`downloadApk` 依次尝试，**下载成功后只检查 `cacheFile.length() > 0` 就直接 `saveToPublicDownload` → `installApk`**；没有 SHA-256、没有 manifest 签名校验、没有对比 `assetSize`、没有 APK 的 `PackageManager` 签名校验；`version.json` 的 `apkMirrors` 字段由服务端任意追加任意 URL（`:254-263`）。`installApk` 直接 `ACTION_VIEW` 拉起 `REQUEST_INSTALL_PACKAGES`，`canRequestPackageInstalls` 未检查（无权限会 toast/SecurityException，且 `AppUpdateDialog` 的 catch 静默）。
- **后果**：AT 者只要能控制任一中间镜像（代理前缀域名本身就是第三方）或服务端返回的 `apkMirrors`，即可让用户装上任意重签/篡改的 APK；确定性：**已证实**（无校验）；实际利用为**疑似**（需要镜像或服务端被控 / HTTPS 代理被劫持）。
- **修复方向**：更新清单（version.json / GitHub release）必须带对 APK 的 SHA-256（或 ed25519 签名，公钥内置），下载后本地校验，不通过即删并回退下一个源；不要信任清单内任意 `apkMirrors`（只允许 HTTPS + 已知 host 白名单，或仅在应用内固定镜像）；安装前用 `PackageManager.getPackageArchiveInfo(..., GET_SIGNING_CERTIFICATES)` 比对当前包签名证书；校验失败/权限不足给明确 UI 反馈；安装前检查 `canRequestPackageInstalls()`。

### P1（15 条）

#### B-P1-1 · `KuGouApi` / 网易云默认地址与 `your-server` 占位值写死；`bffUrl` 不校验 scheme
- **位置**：`KuGouApi.kt:1870`，`NeteaseApi.kt:471/556/559/562`，`MainActivity.kt:285-287`，`BffApi.kt:38-42`，`SettingsPage.kt:2346`（只校验"以 http/https 开头"）。
- **问题**：默认值 `http://your-server:3000/` 会进 release 二进制（`BuildConfig.LX_SERVER_URL` 有值才会覆盖）；`bffInterceptor` 直接 `URI(bff)` 取 scheme/host，用户填 `http://` 或带 path 的 URL 都会把**所有**接口（含带 `X-Kugou-Token` 头的请求）发出去；`NeteaseApi.deriveDefaultBaseUrl()` 复制了 4 份占位串。
- **后果**：安装开源构建未配后端时所有网络请求打向 `your-server` 并等待超时（首屏卡 10-15s）；用户被钓鱼把 `bff_url` 指向攻击者时会交出全部请求头凭据（`BffApi.authHeaders` 带 `X-Kugou-Token`/`X-Kugou-Owner-Token`/`X-Vip-Code`）。确定性：**已证实**。
- **修复方向**：空默认值 + "未配置后端则禁用在线功能并引导设置"；`bffUrl` 只允许 `https://`（debug 例外）且只取 scheme+host+port；`NeteaseApi` 复用同一 `deriveHost` 函数，消除 4 份字面量。

#### B-P1-2 · 凭据与应用日志泄露（release 仍打 `Log.*`）
- **位置**：`VipConfigManager.kt:300`（激活响应 body，含 token/userid）、`:385`（refresh 响应 body）、`:462`、`LoginPage.kt:268`（`token=$token`）、`PlaylistPage.kt:66`、`SongDataSource.kt:353`（`ownerToken.take(10)`/`token.take(10)`）、`LoginTokenKeeper.kt:90`（异常响应 body）、`MainActivity.kt:1408`；`SettingsPage.kt:155/162`（把整个 `theme_presets` JSON 打印）。
- **问题**：`Log.*` 不受 `BuildConfig.DEBUG` 门控；第三方 ROM 的日志采集、用户反馈时导出的 logcat 会把 token/激活结果带出；`KuGouApi.kt:2796-2804` 的 `bodyLogInterceptor` 仅按 URL 含 `song/url` 打印 4KB 响应体，不带 DEBUG 判断（虽不含 token，但属同类 debug 残留）。
- **后果**：用户把日志发给他人/截图时泄露登录态与 VIP token；确定性：**已证实**。
- **修复方向**：加一个 `AppLog` 封装（release 级别 NONE 或仅 error 且统一打码）；删除会打印 body/token 的 `Log`；`HttpLoggingInterceptor` 的 redact 也加在 KuGou 侧；`bodyLogInterceptor` 门控到 DEBUG。

#### B-P1-3 · Release 构建 `isMinifyEnabled = false`，包名示例化
- **位置**：`app/build.gradle.kts:27`（`applicationId = "com.example.lxmusic"`）、`:74`（`isMinifyEnabled = false`）、`proguard` 段注释说"发布启用混淆"但未启。
- **问题**：不混淆 → 反编译近乎源码（`KuGouApi`、`VipConfigManager`、解密/签名常量、全部 URL 路由可直接读），配合 P1-2 日志与 P0 明文凭据更容易被逆向做 "去激活版"；`com.example.lxmusic` 示例包名与系统冲突、商店上架被拒；`versionCode` 12 与 `versionName` 3.7.65 无单一版本源（`publish/version.json` 另写一份）。
- **后果**：逆向成本≈0，任何会 Kotlin 的人都可改 `ActivationState.canUseVip` 或拼伪造后端；确定性：**已证实**（已在 build 文件里）。
- **修复方向**：启用 R8（`isMinifyEnabled=true` + `isShrinkResources=true` + 维护规则），改正式 `applicationId`，版本号从单一源（gradle 属性或 version catalog）注入，并让 `UpdateChecker`/`publish/version.json` 共用。

#### B-P1-4 · `UpdateChecker` 版本比较与更新源列表的健壮性/信任问题
- **位置**：`UpdateChecker.kt:88-105`（`isNewerVersion` 按 `split('.')` + `takeWhile(isDigit)`，`3.7.65` vs `3.7.9` 数值比较正确，但预发布后缀 `-beta.2` 被截掉、`v3.7.65.1` 可绕过、任一 `remoteParts` 元素为 null 会被 `mapNotNull` 缩位对齐）、`:129-223`（`checkForUpdate` 在 `withContext(IO)` 里异步循环 8 个 URL，每台 10s，最坏 ~80s 才返回 null，启动时若触发则卡；`:141/196` 对响应 `JSONObject(bodyStr)` 无 try-catch 包裹在 `try` 内但仅 log，不崩溃）、`:254-263`（信任 `apkMirrors` 任意 URL）。
- **后果**：预发布/畸形版本号误判升级/不升级；启动时网络差导致更新检查长期挂起；`apkMirrors` 被恶意服务端用作 P0-4 的跳板；确定性：**已证实**（读码/手算），线上影响为**疑似**。
- **修复方向**：用 SemVer 比较，预发布后缀显式处理；检查更新设总超时（如 8s）并合并源并发/短路；`apkMirrors` 只接受 HTTPS 且不在白名单 host 的直接丢弃（或整体删除，仅保留内置镜像）。

#### B-P1-5 · `server_vip_api.js` 安全面：无限流接口、明文激活码、非原子写、权限比较
- **位置**：`server_vip_api.js:60-80`（`rateLimit` 仅 `/activate` 使用，`isLimited` 基于 `x-forwarded-for` 首段直接采信）、`:90-100`（`loadData` JSON.parse 失败返回空对象 → **下一次写入清空所有人激活状态**）、`:104-112`（`writeFileSync` 无临时文件+rename，崩溃可写半截 JSON）、`:157/:210-218`（`admin_key !== ADMIN_KEY` 非恒定时间，`ADMIN_KEY` 为空时 `!ADMIN_KEY` 拒绝，正确）、`/config` 无任何限流、`express.json()` 未限体。
- **后果**：任何人可无限请求 `/config`（带枚举的 code+device_id）或刷 `/activate` 触发 `x-forwarded-for` 伪造绕过限流；`vip_activations.json` 写入中断 → 全部激活丢失；确定性：**已证实**（代码逻辑），线上影响取决于是否公网暴露 = **疑似**。
- **修复方向**：所有 `/vip/*` 加统一限流（按真实 remoteAddr 且仅在 `trust proxy` 配置后取 XFF）；`saveData` 写临时文件后 `fs.renameSync` 原子替换；启动时 JSON 解析失败要拒绝启动或从备份恢复，不能静默返回空；管理 key 比较用 `timingSafeEqual`；`/config` 加限流；激活码迁出源码。

#### B-P1-6 · `SongDataSource`：在 Media3 `DataSource.open()` 内 `runBlocking` + 静态全局可变状态
- **位置**：`SongDataSource.kt:76/126/152/199/253/294`（6 个 `runBlocking`），`:92/164/210/261/328-330` 直接写 `KuGouApi.lastBitRate/lastExtName/lastTimeLength`（全局 `companion` 变量），`:302/:306` 的 `bff.bitRate!!`/`bff.url!!`，`:376-384` 本地文件用 `object : DataSource` 包装但 `open` 不判断 `dataSpec.position`（resume 时文件数据源仍需自行 seek，`FileDataSource.open` 本身支持 position 传入，此处是原样透传 DataSpec，问题不大）。
- **问题**：`open()` 可能被 Media3 的 Loading 线程调用，但插件解析又可能回调主线程（`PluginSourceProvider.resolveMusicUrl` 里 `runBlocking` 等 QuickJS 的 `CompletableFuture.get`，若 JS 回调需要主线程则死锁）；`runBlocking` 把整个 Loader 线程挂到 5-12s 超时（`pluginBudgetMs`）；音频全局 lastBitRate/lastExtName 被并发歌曲互相覆盖（Quick 切歌显示错位）。`?: return@runBlocking null` → 拿到 null 再 `IOException`，UI 只表现为"播放失败"，无原因透传。
- **后果**：切歌/弱网时 UI 看似"卡住播放"（Loader 线程阻塞），并可能 ANR（若 open 被主线程触发）；插件预算 12s 时用户以为失灵；确定性：**已证实**（阻塞式 API 用在热点路径）。
- **修复方向**：`DataSource` 的 `open` 本身就在 IO 线程，不需要 `runBlocking`——把上层 API 改成非挂起/在内部用 `withContext` 不现实，应改为 `callback` 式或预解析：在 `DataSource.Factory.createDataSource` 前先由 `PlayerViewModel`/`PluginSourceProvider` 挂起解析出 URL 再交给 `DefaultHttpDataSource`（Media3 官方推荐 `ResolvingDataSource`）；全局 lastBitRate 改为按 `MediaItem`/播放器实例持有；删除 `!!`。

#### B-P1-7 · 插件运行时把任意 URL 的 HTTP（带 Cookie 注入）与 RSA/AES 原语暴露给导入的 JS
- **位置**：`LxPluginRuntime.kt:601-640`（`doHttp`：JS 里任何 `lx.request(url, ...)` 都由宿主 OkHttp 代发，无域名白名单、无超时校验、**无 `BuildConfig.DEBUG`** 打 `body=${bodyText.take(240)}`）、`:234-309`（注册 `__lx_md5/__lx_sha1/__lx_sha256/__lx_random_b64/__lx_buf_from/__lx_aes_encrypt/__lx_aes_decrypt` 到全局 `context`；这些方法与 `lx.request` 同处一个 JS 全局——**插件 A 的脚本可以读/调所有宿主 helper，包括其它插件通过 `globalThis` 留下的内容**）、`PluginStore.kt:43-58`（`import`/`setEnabled` 的读写无并发锁；`cachedIndex` 为 `@Volatile List` 但 `load()` 是读-改-写非原子）、`LxPluginRuntime.kt:276`（`SecureRandom()` 每次 new）。
- **问题**：插件就是第三方 JS 代码（用户从外部导入落雪源），宿主对它的能力限制≈无：它能读取任意网络响应、代发带任意 header 的请求（插件可把 `KuGouApi` 的 token 作为 header 读走吗？JS 拿不到 `KuGouApi` 对象，但 `doHttp` 日志与请求都会代理；更关键的是 `__lx_http` 会把响应 body 完整回传给 JS，而 `PluginSourceProvider` 让插件在解析播放 URL 时得到 `musicInfo` 与请求能力——插件可把用户信息/请求内容外传到任意域）、请求头是逐项 `builder.header()`，插件可伪造 `Cookie`/`Host`；`LxPluginRuntime.kt:75-76` 的 `lateinit var quickJs/context` 在 `start()` 失败/并发时未初始化即被 `request()`/`close()` 访问（`start()` 只在 `started` 为 false 时执行，`request()` 先 `if (!started) start()`，但 `callApi` 同样；`close()` 若 `quickJs` 未 init 会抛 `UninitializedPropertyAccessException`）。
- **后果**：恶意插件可以外泄"用户的播放请求与搜索词"，也可以因并发/未 init 让 `close()`/`request()` 抛异常崩 Playback 链；`body=` 日志把插件音源响应（可能含签名/临时 token）写入 logcat。确定性：**已证实**（代码路径），实际利用为**疑似**（需用户导入未审查的插件）。
- **修复方向**：插件 HTTP 加域名白名单/仅允许 http(s) 且禁止设置 `Cookie`/`Host`/`X-*` 敏感头；`doHttp` 日志门控 DEBUG 且截断+去 body；每个插件一个独立 JS 上下文（现在每个 plugin 一个 runtime，已经是独立 context，但 host bridge 注册在 `context` 上没问题——要点是限制 `doHttp` 能力）；`close()` 用 `::quickJs.isInitialized` 保护，`start` 失败也要 `started=false` 后置；`PluginStore` 的 `load/save` 加互斥（`synchronized` 或 `Mutex`）；随机数用全局 `SecureRandom` 单例。

#### B-P1-8 · `MainActivity`/`AppScaffold` 3,357 行 + 条件 Composable 调用 + 全量重组
- **位置**：`MainActivity.kt:655-4011`（`AppScaffold` 3,357 行）、`:798`（`val scope = rememberCoroutineScope()` 在 `if (isLoggedIn)` 内，条件 Composable 调用）、`:940/:1000`（链式 `onlineLyrics!!` 断言）、`:3195/:3206`（`showPublicPlaylist!!`/`showPublicAlbum!!`）、`:1278`（148 行 `LaunchedEffect(Unit)` 里启动应用全部初始化：VIP 恢复、cookie 恢复、registerDev、登录保活、网易云校验全在一个 effect 里，IO 在主线程触发？其内 `scope.launch(Dispatchers.IO)` + `KuGouApi.service.registerDev()` 是 suspend retrofit 在 effect 默认 Main 上下文——**`registerDev()` 在主线程调用而 Retrofit suspend 的实现会把实际网络放 IO 线程，但 `settingsPrefs.edit().putString(...).apply()` 等主线程写 prefs 都在这条 effect 里**）、`:879`（119 行歌词 LaunchedEffect 内嵌 `coroutineScope { launch(IO) ... }` 三通路）。
- **后果**：任何状态变化（比如每 500ms 更新的播放进度/歌词）都在这个超大作用域里比对；`rememberCoroutineScope` 条件调用会在登录/退出时错位；`!!` 在重组间隙中断言 → 潜在崩溃；初始化 effect 里把 registerDev/登录保活/刷新 VIP 串成一条链，任何一步慢都会拖慢启动流程且无独立超时。确定性：**已证实**（结构），崩为**疑似**（重组时序）。
- **修复方向**：按页面拆 `AppScaffold` 为 `HomeShell`/`OverlayHost`/`NavController`（`androidx.navigation` compose 或自建 `BackStack`），每个页面自己的状态放在自己 Composable/ViewModel；顶层仅留 `selectedTab` 与 overlay 枚举；登录/初始化移到 `ViewModel.init` 或 `Application`（`LxMusicApplication` 已有，应是它做）；删除 `!!`（用 `?.let`/`when`）；移除条件 `rememberCoroutineScope`。

#### B-P1-9 · `SettingsPage.kt` 4,305 行 / `SettingsUsbContent` 942 行 / 条件调用 remember 与主线程 IO
- **位置**：`SettingsPage.kt:491-1094`（`SettingsPage` 461 行）、`:1628-2250`（`SettingsGeneralContent` 606 行）、`:3084-3776`（`SettingsPlayerStageContent` 620 行）、`:798`（条件 `rememberCoroutineScope`）、`:857`（空 catch 包 `clearKugouAccountData`）、`:153-173` `loadThemePresets`（注释里写着 FATAL ERROR，但查无调用者——**未被引用的死代码 + 每次进入都打日志**）、`:2252-2690`（`SettingsProxyContent` 437 行）。
- **后果**：设置页任何一处改动都触发 4,000 行作用域重组；`loadThemePresets` 是死代码；空 catch 使退出登录清理失败无感知；条件 `rememberCoroutineScope` 会闪烁/错位；确定性：**已证实**（读码）。
- **修复方向**：按"通用/外观/播放/USB/代理/关于"拆文件并拆 SubPage 路由；`rememberCoroutineScope` 提到 Composable 顶层；空 catch 至少 `Log.w`；删除死代码 `loadThemePresets/saveThemePresets`（或接线）。

#### B-P1-10 · 单例 `MusicScanner`/`SongContextMenuActions` 每次新建不可取消 `CoroutineScope`
- **位置**：`MusicScanner.kt:18/32/92`（`CoroutineScope(Dispatchers.IO).launch { ... }` 新建、无引用、无 `cancel`、无 `Job` 跟踪）、`SongContextMenuActions.kt:687`（`CoroutineScope(SupervisorJob() + Dispatchers.IO).launch(block = block)` 一次性）、`RecordShelfPreview.kt:33`/`RecordShelfView.kt:120`（`CoroutineScope` 作为字段在 Compose 里 `remember`? 需查，若每次重组新建则泄漏）。
- **后果**：扫描被触发 N 次 → N 个并发 IO 同时写同一个本地库/状态；取消生命周期无从谈起；确定性：**已证实**（代码直接 `CoroutineScope(...).launch` 丢弃引用）。
- **修复方向**：`MusicScanner` 用单例 scope（或 `withContext(Dispatchers.IO)` 在调用方 suspend 函数里做，返回 `Flow`）；Composable 内一律用 `rememberCoroutineScope()`；长任务用 `Job` 存储并 `cancel` 旧任务（`discover` 已有类似去重，应一致）。

#### B-P1-11 · 大量 `catch` 后 3 行内未使用变量/空 catch，错误在关键路径被静默
- **位置**：35 处 catch 变量未用（含 `MainActivity.kt:576/589/1381`、`NeteaseApi.kt:561`、`backup/BackupStorage.kt:68`、`LyricRepository.kt:197/371`、`PluginStore.kt:78`）；空 catch 31 处;`AppUpdateDialog.kt:357`（安装失败/权限异常被吞，用户无提示）；`SettingsPage.kt:857`（清库失败无感知）。
- **后果**：`registerDev` 失败被静默→`dfid` 为空→后续所有接口返回奇怪结果；`LyricRepository` 写缓存失败→每次播放都重拉；更新安装失败→点了安装没反应；这些正好是"看起来能用，偶尔莫名坏"的来源；确定性：**已证实**（读码）。
- **修复方向**：统一 `runCatching{...}.onFailure { Log.w(tag, it) }` 并至少区分"可恢复/不可恢复"，关键路径（激活、更新、注册设备、退出清理）必须向 UI 暴露失败提示；用 lint rule `EmptyCatchBlock` 兜底（当前即便 IDE 警告也被 30+ 处无视）。

#### B-P1-12 · `MODE_PRIVATE` 的 `settings` prefs 被 32 个文件随意读写，键常量不集中、`bff_url` 与 `kugou_server_cookies` 在 `settings` 里
- **位置**：`getSharedPreferences("settings", ...)` 出现 32 次（`MainActivity.kt:285/1233/1540`；`PlayerService.kt:154/162/236/656/794/811/977/1055`；`BffApi.kt:19`；`SettingsPage.kt` 多处），键名字符串字面量 50+；`bff_url` 散落 4 次；`usb_exclusive_*` 等 9 次；且 `settings` 同一文件里同时存了 UI 偏好和 `kugou_server_cookies` 这种凭据。
- **后果**：改任何一个键名/语义要靠全局搜索；`settings` 清了就把凭据也清了/反之；测试无法隔离；确定性：**已证实**。
- **修复方向**：抽 `SettingsStore`（强类型 dataclass 或 `DataStore<Preferences>`），每个键只在一处定义；凭据放独立 `CredentialStore`（见 P0-3）；`PlayerService` 避免在 `onCreate` 多次零散读。

#### B-P1-13 · `NeteaseApi` / `KuGouApi` 的 `baseUrl` 可变全局 + BFF 总是改写不校验 http/https，`retrofit` 无超时期
- **位置**：`KuGouApi.kt:1872-1873`（`@Volatile var baseUrl`）、`:1991-2019`（`bffInterceptor` 用 `URI(bff).scheme ?: "http"`，且 `bff` 为空时直连 `baseUrl` 不校验是否 https）、`:2806-2814`/`:2856-2861`（两个 OkHttpClient 无 `connectTimeout`/`readTimeout`/`writeTimeout` 任何设置，只有 Retrofit 默认 10s? 实际 OkHttp 默认 10s connect/read——约 10s 但无显式上限，易"感觉卡死"）、`NeteaseApi.kt:702-707` 同样无 timeout；`rebuildService()` 只是把 `_cookieStore` 置 null 但 holder 仍被旧 client 引用，**旧 client 的调用线程不被打断**。
- **后果**：`rebuildService` 后同时存在两套 `cookieStore`，`onServerCookiesChanged` 仍持有旧数据 → 重建后 Cookie 丢失（登录态需重启恢复）；无显式超时时弱网上单请求卡 10s。确定性：**疑似**（并发时序）。
- **修复方向**：`OkHttpClient` 加显式 connect/read/write timeout；`bffInterceptor` 拒绝非 http(s)；`baseUrl` 的变更应通过单例 `NetworkModule` 统一持有并取消旧连接池；不依赖全局可变单例。

#### B-P1-14 · `UsbExclusiveAudioSink` / `UsbExclusiveSessionController` 复杂度 3,000 行，`postDelayed`/轮询 + 3s 路由刷新 + 700ms 软重启靠"调参"维持正确性
- **位置**：`UsbExclusiveAudioSink.kt:60-114`（30+ 个调参常量：`SHORT_FOCUS_NATIVE_FAILURE_HOLD_MS=700L`、`NATIVE_BACKPRESSURE_SOFT_RESTART_MAX_ATTEMPTS=2`、`FIRST_COMPLETION_STALL_RECOVERY_MIN_MS=220L`…）、`:1065-1072`（park 用 `LockSupport.parkNanos`）+ `:1148-1155` `sleepQuietly(Thread.sleep)`、`PlayerService.kt:642-652`（播放中每 **3s** `while(true)` 轮询 `refreshUsbRouteForExclusiveState()` 与 `updateBackgroundAnchor()`）、`:246-248/:306-308` `postDelayed(400ms)` 刷新路由，`UsbExclusiveSessionController.kt:128-139` 两个专用 `Executors` 线程池（`newFixedThreadPool`/`newCachedThreadPool`）无显式 shutdown。
- **后果**：3s 轮询期间每轮都会调用 `UsbExclusiveSessionController` + 重新构造 `UsbRoutingAudioSink` 检查 → 播放中持续耗电（虽不巨大但长期）；`Thread.sleep` 若在渲染线程（`sleepQuietly` 调用点未限线程）会掉缓冲；大量魔数让"何时重开"依赖机型；线程池不 shutdown → 服务销毁后线程常驻（daemon? 查 `Thread(runnable, ...).apply { isDaemon = true }` 是 daemon，OK 不阻止退出，但仍是资源）。确定性：**已证实（存在轮询/线程池/魔数）**，影响为**疑似**（取决于 ROM/USB 设备）。
- **修复方向**：轮询改事件驱动（USB 无关变化时通知，或降频到 10s 并只在 `usbExclusiveActive` 为 true）；调参集中成配置表并对每项写单测；线程池在 `onDestroy` 显式 `shutdownNow`；`sleepQuietly` 加调用线程断言（仅非主线程）。

#### B-P1-15 · 关键链路失败/边界：`KuGouApi.fetchSpecialPlaylistSongs` 递归 `findSongArray` 可被恶意/畸形响应拖垮
- **位置**：`KuGouApi.kt:2686-2715`（`findSongArray` 对 `JsonElement` 全树深度优先递归，**无深度/规模上限**；每层对每个 key 再 `obj.get(key)`）、`KuGouApi.kt:2717-2737`（`findTotalCount` 同递归）、`:2624-2633`（`bodyStr.contains("{")` 才解析，畸形大 JSON 仍会进入）。
- **后果**：一个恶意/异常响应（深层嵌套 JSON 或超大树）会让主线程/IO 线程栈溢出（`StackOverflowError` 不能 `catch (Exception)` 捕到）→ 直接崩溃；且递归前把整个 body 读进内存（`response.body?.string()` 无大小限制）。
- **修复方向**：用迭代 BFS + 深度/节点数上限（如 200 深度、10k 节点），`StackOverflowError` 不能外泄；响应体读取前按 `Content-Length` 或流式累计上限截断；`findSongArray` 改用结构化路径或只读已知键。

### P2（打磨项）

| ID | 位置 | 问题 | 后果/确定性 | 修复方向 |
|---|---|---|---|---|
| B-P2-1 | `KuGouApi.kt:2740-2749` vs `NeteaseApi.kt:686-700` | DEBUG 下 `HttpLoggingInterceptor` KuGou 侧未 `redactHeader("Cookie")`，网易侧 redact 得比较完整 | DEBUG 包把登录 Cookie 打进 logcat；**已证实** | 两侧统一用同一个 `redactingLogging()` builder |
| B-P2-2 | `MainActivity.kt:1593/3186/3214/3241/3268` | 背景 painter 5 份重复，每处 `rememberAsyncImagePainter(Uri.parse(uri))` 各自解析、各自缓存 | 内存/CPU 重复；**已证实** | 抽 `AppBackground(uri)` Composable，`remember(uri) { ImageRequest... }` 一次 |
| B-P2-3 | `PlaylistManagerPage.kt`(521行) 与 `PlaylistManagePage.kt`(512行) | 两个几乎同名文件、同功能（歌单管理）并存 | 改一处漏另一处；**已证实**（文件名/行数/目录） | 合并为一个，删除冗余 |
| B-P2-4 | `SettingsPage.kt:153-186` | `loadThemePresets/saveThemePresets` 无调用者（FATAL ERROR 日志为装饰），代码腐烂 | 死代码误导维护者；**已证实** | 删除或接线到"主题预设"真实功能 |
| B-P2-5 | `MainActivity.kt:1012-1013` 等 | `showPublicPlaylist/showPublicAlbum/showRankDetail` 等 10+ 个 `remember { mutableStateOf }` 与 `rememberSaveable` 混用，部分覆盖层未进保存状态 | 进程重建/旋转后弹层丢失；**已证实** | 页面路由统一进 `rememberSaveable`（或 navigation 的 back stack） |
| B-P2-6 | `KuGouApi.kt:2800`、`SongDataSource.kt:353` | 日志打印 4096 字节 `song/url` 响应；`token.take(10)` | 日志噪音/少量泄露；**已证实** | DEBUG 门控 + 打码 |
| B-P2-7 | `LyricRepository.kt:164-184` `getCachedLyric` | 同步磁盘读在调用线程（包括首帧） | 小抖动；**疑似** | 改 suspend 或只在 IO 线程调用 |
| B-P2-8 | `UsbExclusiveAudioSink.kt:1151` | `Thread.sleep(ms)` 无调用线程限制（`sleepQuietly`） | 若在渲染线程则卡 buffer；**疑似** | 改 `LockSupport.parkNanos` 或加主线程/渲染线程断言 |
| B-P2-9 | `MainActivity.kt:940/1000` 等 38 处 `!!` | 大量 `!!` 与 `isNullOrBlank && (...)` 链写法；IDE 可检 | 潜在 NPE；**疑似** | 用 `val x = ...; if (x != null && isX(x))` 或 `?.let` |
| B-P2-10 | `MainActivity.kt:879-997` 歌词三通路 | 两条 `launch(Dispatchers.IO)` 并发写同一 `onlineLyrics` 状态，无先后保证（B 通路可能先写整行、A 通路后到还会判条件覆盖，已有注释但逻辑仍脆弱） | 偶发把逐字歌词被整行覆盖（`LyricRepository` 有兜底，但内存态仍有竞态）；**疑似** | 聚合在一个 `awaitAll` 后按优先级决策，避免多 writer 写同一 state |
| B-P2-11 | `SettingsPage.kt:798` / `AppScaffold` 内 `rememberCoroutineScope` | 条件调用（见 P1-8）已在 P1 列，此为具体行 | — | 移出分支 |
| B-P2-12 | `MusicDatabase.kt` DAO | 检查 `delete`/`update` 未在事务里批量执行；未见迁移测试（`schemas/5..9.json` 存在但 `test` 仅 4 个文件） | 历史升级可能丢表；**疑似** | 补 Room migration test，关键写操作 `@Transaction` |
| B-P2-13 | `BackupStorage.kt` / `AutoBackupWorker.kt` | 备份 JSON 未加密，自动备份写外部目录？ | 本地备份可读；**疑似** | 备份文件加密（与 P0-3 同源） |
| B-P2-14 | `app/build.gradle.kts` | 无 `testOptions.unitTests.isReturnDefaultValues = true`，单测只 4 个（`:app/src/test`）与大量依赖 Android 的代码无法 JVM 单测 | 回归靠手测；**已证实** | 给纯逻辑（解析/版本比较/设备号）补 JVM 单测，把 Android 依赖抽接口 |

---

## ④ 最差设计模式 Top 5

1. **"超级 Composable + 全量引擎"：`AppScaffold` 3,357 行 + `MainActivity.onCreate` 里的 148 行 `LaunchedEffect(Unit)` 初始化链**
   - 整个 App 是一个 Composable，页面切换靠 `when(selectedTab)` + 一堆并列 `remember` 布尔/对象来"模拟路由"；没有 ViewModel/Navigation/状态机。
   - 真实代价：首帧全量组合 → 花名册（`HomePage`/`DiscoverPage`/`SearchPage` 各 1,000+ 行）即使不显示也在同一作用域；任一状态变化触发大范围重组；`!!` 在重组窗口 NPE；初始化链把 `registerDev → VIP 恢复 → 登录保活 → 网易云校验` 串成一条、主线程写 prefs。
   - 期望：按页面拆独立 Composable + 每页 `ViewModel`；顶层只留 `NavHost`/`selectedTab`；初始化放 `LxMusicApplication`/`AppStartup` 并发 `awaitAll`。

2. **"全局 object 当状态容器"：`KuGouApi`(2869 行 object, 20+ `@Volatile var`)、`NeteaseApi`、`BffApi`、`VipConfigManager`(object)、`SettingsRepository`、`MusicDatabase` 都是全局单例**
   - `KuGouApi.token/ownerToken/ownerUserid/dfid/audioQuality/lastBitRate/lastExtName/baseUrl/bffUrl` 是进程级全局可变状态；`BffApi.vipCode/vipDevice/onlineAllowed` 同理；`VipConfigManager` 把 prefs 读写混进 `synchronized`。
   - 代价：并发下谁改谁负责（已有 `createOwnerService` 隔离的补丁这说明曾因全局开关串号），无法多账号/多实例；测试只能靠重置全局；`lastBitRate` 并发切歌被覆盖。
   - 期望：`SessionStore`（不可变快照 `StateFlow`）持有身份，网络层以显式参数接收；去掉 `lastXxx` 全局，由 `Player`/`PlaybackState` 承载。

3. **"静默吞异常 + 空 catch"为常态（152 个 catch 中 35 个连变量都不用、31 个空 catch）**
   - 项目里 `runCatching{}.getOrNull()`、`try { ... } catch (_: Exception) {}` 是主要"错误处理"手段；关键链路（`registerDev`、激活刷新、更新安装、退出清库、插件初始化）都可能在无提示下失败。
   - 代价：故障现场只有一句"播放失败/点了没反应"，无法区分"未激活/没网/插件臭/后端 502"；代码评审时无法判断哪些是"有意降级"哪些是"忘了"。
   - 期望：引入 `Result`/sealed `AppError` + 统一日志（release 不打印敏感信息）+ 关键操作在 UI 给可行动的错误；骗人的 `catch(_: Exception){}` 改 `onFailure { Logger.w(...) }`。

4. **"信任边界外置"：把凭证和信任决策全放在客户端**
   - 激活/vip/登录态全部由客户端一句话决定（`ActivationState.canUseVip` 一个 Compose 布尔；`BffApi.onlineAllowed` 一个 `@Volatile Boolean`；`KuGouApi.ownerToken` 全局 token），服务端只做一次 `code→device_id` 校验；客户端还把 `vipCode`/`vipDevice` 当 HTTP 头明文带给 BFF，`bffInterceptor` 无条件把请求改写到 `bffUrl` 指向的任意 host。
   - 代价：改一个 `var canUseVip`（或跳过 `syncBffCredential`）即"免费解锁"；`ownerToken`/`t1`/`MUSIC_U` 明文可提取即"全功能"；客户端可被指向任意后端。
   - 期望：把"是否允许访问某接口"交由服务端按 token 判定（客户端只负责携带凭据与展示错误），不依赖客户端本地标志做安全决策；`bffUrl` 只允许内置白名单/HTTPS，不在运行时由用户任意填。

5. **"用轮询与魔数维护正确性"：USB 独占、歌词并发、睡眠定时、更新探测全是 sleep/poll + 硬编码阈值**
   - `PlayerService.kt:642` 播放中每 3s 轮询路由；`:700` 6 个 `postDelayed`；`UsbExclusiveAudioSink` 30+ 调参常量与 `LockSupport.parkNanos`；`UpdateChecker` 串行探 8 个 URL；`MainActivity` 歌词通路 3 个并发写入同一 state。
   - 代价：耗电（常驻 500ms 计时循环、3s 轮询）+ 机型相关行为不可预测 + 无法单测（阈值是魔法数）。
   - 期望：事件驱动（`AudioDeviceCallback`/`UsbManager` 广播/`Player.Listener`）替代轮询；把阈值抽成有名字的配置并配单测；并发写同一状态改为"单 writer + 优先级合并"。

---

## ⑤ 「必改 10 处」清单（如果只能改 10 处）

| # | 改哪里 | 为什么（最核心理由） | 期望改动方向 |
|---|---|---|---|
| 1 | **P0-4 更新完整性** `UpdateChecker.kt:230-248/284-346` + `AppUpdateDialog.kt` | 更新是唯一能装"新代码"的入口，现在来自 5 个第三方代理且零校验 → 一条链路即可投毒全量用户 | 清单带 SHA-256/签名（公钥内置），下载后本地校验，失败删除并回退；镜像 host 白名单；安装前校验 APK 签名证书；权限不足给 UI 提示 |
| 2 | **P0-3 凭据明文 + 备份** `AndroidManifest.xml:27`、`backup_rules.xml`、`data_extraction_rules.xml`、`MainActivity.kt:291/1355`、`NeteaseAuth.kt`、`VipConfigManager.kt:51-57` | 全部登录/Cookie/VIP token 明文且允许云备份 → 设备/备份/root 即失守 | `allowBackup=false` + 规则显式排除；凭据走 `EncryptedSharedPreferences`/Keystore；`kugou_server_cookies` 移出 `settings` |
| 3 | **P0-1 明文传输 + Cleartext** `network_security_config.xml`、`VipConfigManager.kt:171-177/294/379`、`KuGouApi.kt:1870`、`NeteaseApi.kt:471` | 激活码/Token 走 HTTP 且全域名允许 cleartext → 公共网络可截获/伪造 | `cleartextTrafficPermitted="false"`（仅 debug 白名单例外）；激活与 BFF 强制 https；非 https 拒绝启动；token 不走 URL |
| 4 | **P0-2 密钥/激活码治理** `release.jks`、`keystore.properties`、`server_vip_api.js:20-40/90-112/157-260` | 签名私钥+管理员口令+激活码同目录明文、后端无限流/非恒定比较/非原子写 → 可伪装发布、可枚举激活、可清空激活库 | 密钥移出项目树/CI secret；激活码迁库或 env；全接口限流+`timingSafeEqual`；`saveData` 原子写；JSON 损坏不静默清库 |
| 5 | **P1-3 Release 混淆与包名** `app/build.gradle.kts:27/74` | 不混淆+示例包名 → 逆向 0 成本、改一个布尔即解锁，根本谈不上"能上线" | 启用 R8 + shrinkResources + 善后规则；改正式 `applicationId`；版本号单一来源 |
| 6 | **P1-6 播放解析的 `runBlocking` + 全局状态** `SongDataSource.kt:76/126/152/199/253/294`、`:302/306` | 6 个阻塞点位于 ExoPlayer 加载热点 + `!!` + 全局 `lastBitRate` → 卡播放/ANR/并发错乱 | 改为 `ResolvingDataSource` 或在 `PlayerViewModel` 预解析；删除 `!!`；每曲状态随 `MediaItem`/`PlaybackState` 下发 |
| 7 | **P1-8/9 大文件与状态结构** `MainActivity.kt:655`（`AppScaffold` 3,357 行）、`SettingsPage.kt` 4,305 行、`SettingsPage.kt:798` 条件 `rememberCoroutineScope` | 单函数比很多 App 全量大、条件 Composable 调用违反 Compose 规则、重组范围失控 | 拆 `NavHost`/每页 ViewModel；设置页拆 SubPage 文件；`rememberCoroutineScope` 顶层化；删除死代码 `loadThemePresets` |
| 8 | **P1-2 日志泄露** `VipConfigManager.kt:300/385`、`LoginPage.kt:268`、`PlaylistPage.kt:66`、`SongDataSource.kt:353`、`LoginTokenKeeper.kt:90`、`LxPluginRuntime.kt:623` | release 仍打印 token/bili body；用户反馈日志即泄露 | 统一 `AppLog`（release 关 debug、统一脱敏）；删 body/token 日志；`HttpLoggingInterceptor` 两侧都 redact |
| 9 | **P1-7 插件信任边界** `LxPluginRuntime.kt:234-309/601-640`、`PluginStore.kt:43-58`、`LxPluginRuntime.kt:75-76` | 导入的第三方 JS 能代理任意 HTTP（含任意 Header）且跨上下文共享宿主全局；`lateinit` 未保护；`PluginStore` 并发读写非原子 | `doHttp` 白名单 host + 禁 `Cookie/Host` + DEBUG 日志截断；`close()`/`request()` 对 `isInitialized` 判空；`PluginStore.load/save` 加锁；随机数改全局 `SecureRandom` |
| 10 | **P1-11/12 错误处理与配置治理** 全项目 35 处未用 catch + 31 处空 catch；`SharedPreferences("settings")` 32 处散读 | "偶尔莫名坏"的根源：静默吞异常 + 键名散落 + 凭据与 UI 偏好同文件 | 统一 `runCatching{...}.onFailure{Log.w}` + 关键路径回传错误到 UI；抽 `SettingsStore`/`DataStore` + `CredentialStore` 强类型；加 lint `EmptyCatchBlock` 阻挡 |

---

### 附：建议的验收基线（专业开源级的最低线，不改代码前先立标准）
- **安全检查**：release 包 `aapt2 dump badging` 无 cleartext 放行、`apkanalyzer` 不见 `your-server`；`strings` release dex 中无 token/激活码字面量。
- **并发/正确性**：播放相关路径禁止 `runBlocking`；每个 `CoroutineScope(...)` 都有明确 owner 与 `cancel()`；空 catch 在 lint 层不通过。
- **Compose 规则**：无「条件调用 `remember*`/Composable」；单 Composable 函数 ≤ 300 行；单文件 ≤ 800 行（`SettingsPage`/`MainActivity` 先达标）。
- **发布**：`isMinifyEnabled=true`、`allowBackup=false`、签名/口令走 CI secret、APK 更新有签名校验与单测的版本比较。
