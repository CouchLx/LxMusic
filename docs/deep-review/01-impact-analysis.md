# 路线图逐步影响评估（对现有功能的影响 / 具体区别）

> 结论先说：路线图里约一半步骤**对外零影响**（LICENSE、CI、私有文件移出、内部命名、测试）；
> 一部分是**有意改变行为**（砍 VIP 门禁、关明文、关备份、开混淆、换包名）；
> 剩下的高风险重构**原则上功能不变、但回归风险高**（拆 MainActivity/NavHost、设置迁 DataStore、设计系统合并、去 runBlocking）。
> 下面逐步写清楚"改了什么、现在会怎样、改完会怎样、需要注意什么"。

## 一、会影响现有功能 / 用户能感知的（先拍板）

| 步骤 | 现在 | 改完 | 风险/前置条件 |
|---|---|---|---|
| 砍 VIP 门禁（先只改门禁 UI） | 配置了 `bffUrl` 且未激活时进入游客模式：`selectedTab` 强制 11、顶栏/底栏只剩 3 项、搜索源受限、在线功能不可用（`MainActivity.kt:691-717`、`ActivationGate.kt:60`） | 所有人都是完整模式（首页/发现/我的 + 在线），不再弹激活框 | 若同时把 `BffApi`/`bffUrl` 也删了，`KuGouApi`/`NeteaseApi` 的 BFF 拦截器（`KuGouApi.kt:1984`、`NeteaseApi.kt:650`）失效，走直连——代码注释说"开源构建（无 BFF）不做激活门禁"，但直连在线播放/登录是否仍可用必须真机实测后再删服务端 |
| 关 cleartext（`cleartextTrafficPermitted=false`） | 所有 http 请求都放行 | 只允许 https；**所有 `http://mobilecdn.kugou.com` 公开接口（搜索/专辑/排行/歌单，至少 8 处）会直接失败**；`KuGouApi.DEFAULT_BASE_URL` 默认 `http://your-server:3000/`、`NeteaseApi.baseUrl` 默认 `http://your-server:3001/`、用户填的 `bff_url` 若为 http 也会断 | 必须先把这些接口逐个改成 `https://` 并真机验证可用；自建 BFF 上 HTTPS；调试期给 debug 变体留白名单。别先关再修 |
| `allowBackup=false` + 备份规则排除凭据 | 云备份/换机迁移会把 prefs（含主题设置、队列、也含 token/激活码）一起带走 | 凭据不再被备份；**如果一刀切全部排除，换机后主题/设置/队列也丢了** | 建议只排除 `auth`、`netease_auth`、`vip_config`、`vip_device_identity`，并把 `settings` 里的 `kugou_server_cookies` 拆出去（拆分要做兼容读迁移）；`data_extraction_rules.xml` 同步改（Android 12+） |
| 凭据改 EncryptedSharedPreferences | 明文 `MODE_PRIVATE` | 升级后首次需要重新登录一次（旧明文读不到/需迁移）；退回旧版本时旧版读不到加密数据 | 要做一次性迁移（读旧 prefs → 写加密 → 删旧键）；加密主要防备份/静态读取，不防 root |
| 更新 APK 加 SHA-256 / 签名校验 | 下载完只查 `length()>0` 就装 | 校验通过才装，失败删包回退下一个源；**若 version.json 没有 hash 字段则无法更新** | 要同时改发布 CI 把 sha256 写进 version.json；签名比对要求所有已发版本都用同一个 `release.jks`（你一直用同一个则无感；曾用 debug 签名/换过 key 的老用户会被拒装，需卸载重装） |
| 开 R8（`isMinifyEnabled=true`） | 不混淆不压缩 | 包体小 30–50%、冷启动略快、代码不可直接反编译 | 反射/桥接点要 keep：Gson DTO 与队列 JSON、QuickJS Java 桥（按方法名反射）、Media3、USB JNI 回调、主题/插件枚举；缺规则会 release 才崩。必须真机验证 USB 独占/播放/歌词/插件/主题/更新，保留 mapping.txt |
| 改正式 `applicationId` | `com.example.lxmusic` | 改成新包名 = **另一个 App**：老用户不能覆盖安装，必须卸载重装，数据/登录全丢，GitHub 更新通道错位 | 想保留升级连续性：**只改 `namespace` 和 `rootProject.name`，`applicationId` 先不动**；若确定现在用户很少，可趁早改并公告卸载重装 |
| 两套皮肤合并 / 设计系统收口 | 原生/现代化两套 + 4 套设计系统并存 | 同一屏的圆角/字号/颜色会变化：正在用被删那套/非默认 token 的用户界面会变样 | 把两套保留为同一系统的两个 preset；按页迁移、每页前后截图对比；一次只迁一页 |
| 效果预算（最多 2 层 + 省电开关） | 可同时开 Mesh/流体/haze/backdrop/模糊/频谱 | 开了 3 层以上的用户视觉变淡 | 默认值保持现状、只在用户主动开省电时合并；新增冻结即可 |
| `values-en` 国际化 | 所有系统语言都显示中文 | 系统语言为英文的设备界面变英文（中文设备不变） | 可以先只抽 `strings.xml` 不动显示，再加语言切换开关 |
| 队列/位置落库冷启恢复 | 杀后台回来队列/位置不保证还在 | 重启后恢复上次队列与位置 | 只恢复不自动播；旧 `settings` 里的队列 JSON 做一次读迁移，否则升级后队列丢失 |
| 播放热路径去 `runBlocking` | `SongDataSource` 6 处阻塞在 ExoPlayer 加载路径 + `!!` + 全局 `lastBitRate` | 点播不再卡 UI/ANR，切歌更稳；启动解析可能异步多几十毫秒 | 必须完整保留 URL 解析与音质回退链；`lastBitRate/extName` 改随 MediaItem 走后，音质/比特率显示的数据源要同步改，否则显示错乱 |
| 上架 Play / 改分发渠道 | 应用内自更新 | Play 政策禁止应用内装 APK 更新，要换更新方式 | 可选；只做 GitHub/F-Droid 则不受影响 |

## 二、对外零影响（用户完全看不到区别）

| 步骤 | 具体影响 |
|---|---|
| 加 `LICENSE`（GPL-3.0）+ `THIRD-PARTY.md` + 改 README | 纯仓库文件，APK 行为不变 |
| 冻结新功能 2 周 | 只是开发流程公告，无运行影响 |
| CI 加 `lint + testDebugUnitTest + assembleDebug` | 只影响合并/发布时间；对用户无影响 |
| 把 `backups/`、`ui-test-shots/`、大截图移出工作区 | 只让仓库变干净；确认移出不是删除（可挪到项目外） |
| `neri::usb → lx::usb` 改名 | C++ 内部 namespace，纯内部；真正要动的只有 `namespace neri`（55 个 cpp 文件）与注释，**不是**改 `.so`/JNI 符号名（`.so` 本来就叫 `lxmusic_usb`，由 `CMakeLists.txt` 输出）。`crash/native_crash_handler.cpp` 里 `Java_moe_ouom_neriplayer_*` 符号 Kotlin 侧没人调用，可一并改但要一致改 |
| 密钥/`keystore.properties` 移出项目树 | 只影响你的构建环境：改用环境变量/外部路径/CI secret，否则 release 构建会失败或未签名；用户无感 |
| 服务端限流、`timingSafeEqual`、原子写库 | 对用户无感；但要保证老客户端依赖的 `/vip/config` 行为兼容，别把老版本打挂 |
| release 日志脱敏 | 用户无感；**你有感**：以后反馈日志信息更少。建议 debug 全量、release 只留无敏感信息的错误摘要 + 可选脱敏诊断导出 |
| 单测/覆盖率补齐 | 无运行影响，只增加构建耗时与开发时间 |
| C++ `usb_exclusive_bridge.cpp` 拆文件 | 纯结构移动，不动逻辑 = 无功能变化 |

## 三、高风险内部重构（原则上功能不变，但回归风险最高）

| 步骤 | 可能回归的具体点 | 建议顺序 |
|---|---|---|
| 拆 `MainActivity`（4034 行）+ 引入 NavHost | 返回键/返回手势、tab 切换是否记住滚动位置、页面间跳转（歌单详情/搜索/歌词页）、后台恢复后的 tab 还原、通知点开进播放页、`selectedTab 0..19` 与十几个布尔旗标的隐式耦合 | ① 只把 Composable 拆到不同文件、参数不变（近零风险）；② 每页独立 ViewModel、状态上提；③ 最后才换 NavHost |
| 拆 `SettingsPage`（4376 行）/`PlayerStage`（2602 行，70 参数） | 设置项"值+onChange+onPersist"三件套传参漏改、条件 `rememberCoroutineScope` 问题；拆文件应保持参数签名与顺序 | 先纯文件拆分 + 真机对比每个设置项 |
| 设置收敛 + DataStore | 直接换 DataStore 不迁移 = 升级后主题/皮肤/账号/队列全回默认；多个文件仍在读同一 prefs 名时的双写不一致 | 第一步只把读写入口收敛到 `SettingsRepository`、键名与结构不动（零功能变化）；第二步分批迁 DataStore + 一次性迁移代码 |
| `KuGouApi` 拆 client/dto/api + 去全局 object | 全局 `@Volatile` token/dfid/音质状态被显式会话参数替代，漏传一处就登录态/音质/账号切换异常（代码里有过"串号"先例 `KuGouApi.kt:1955-1965`） | 先引入 `SessionStore` 快照并让调用方传参，逐步删全局 var |
| 设计系统合并 | 见上（可见视觉变化） | 每页迁移 + 截图对比 |

## 四、阶段三（新增为主，默认不动现有功能）

| 步骤 | 对现有功能的影响 |
|---|---|
| USB 独占增强（参数枚举/自动回退/热插拔/兼容矩阵） | 以加固为主；"失败自动回退普通输出"是新行为（更好），但要在真机上确认不出现无声/卡住 |
| 歌词引擎抽独立库 | App 内行为应完全不变；抽取时别改解析逻辑（krc/yrc/qrc/TTML/enhanced-LRC 与跨源校验） |
| 主题工坊 schema v1 冻结 | **已有用户自建主题**若字段与 v1 不一致要写迁移/兼容；冻结后不能随意改字段 |
| Widget / 车机 MediaLibraryService / 磁贴 / 均衡器入口 | 纯新增，不影响现有功能 |
| 本地曲库专业化（文件夹/标签/M3U） | 纯新增；改数据库要写 Room 迁移（当前 Room v9） |
| 崩溃上报 + 灰度 | 新增；上报要可关且脱敏，否则与"隐私/合规"目标冲突 |
| R8 全开 + ABI split + 冷启动预算 | 见上；ABI split 只减包体，不影响功能 |
| 上架/分发渠道 | 仅渠道相关；Play 上架需去掉自更新安装逻辑 |

## 五、最容易把现有功能改断的 6 个点（红线）

1. **先关 cleartext**：`http://mobilecdn.kugou.com` 8 处公开接口 + 自建 http BFF 立刻断。先换 https 再关。
2. **改 applicationId**：老用户不能覆盖升级。先只改 namespace / rootProject.name。
3. **连 BFF 一起删**：先只关"门禁 UI"，实测无 BFF 直连在线播放可用后再删后端/拦截器。
4. **换存储不迁移**：主题、设置、登录、队列全丢。先收敛入口，再带迁移迁 DataStore/加密。
5. **开 R8 缺 keep**：Gson、QuickJS 桥、USB JNI、Media3 可能 release 才崩。
6. **一步到位拆 MainActivity / 合并皮肤**：返回键、tab 记忆、视觉都会变。拆文件 → ViewModel → NavHost 三步走；皮肤保留两套 preset；按页迁移。

## 六、建议先做的"零影响批次"

1. `LICENSE` + `THIRD-PARTY.md` + README License 段
2. CI 门禁（lint + test + assembleDebug）
3. `backups/`、`ui-test-shots/` 移出工作区
4. `neri::usb → lx::usb` 内部重命名
5. release 日志脱敏 + `isMinifyEnabled=true` 试跑（真机验证后再发）

以上 5 项对现有功能零影响或仅构建环境变化；做完再动第二类（行为变化）和高风险重构。
