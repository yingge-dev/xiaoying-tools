# 给后续 AI / 开发者的交接

> **交接快照**：应用 `1.1.1` / `versionCode 3`；仓库整理与正式签名日期 2026-12-19。
>
> 公开仓库：<https://github.com/yingge-dev/xiaoying-tools>
>
> 本文回答“现在有什么、哪些证据是真的、哪些还不能宣称”。工作优先级在 [`ROADMAP.md`](ROADMAP.md)，验证步骤在 [`TESTING.md`](TESTING.md)。

## 一分钟结论

- 这是一个原生 Java 的 Root Android 工具，只为 Xiaomi M332BF / Android 17（API 37）写死了刷新率适配；`minSdk 31` 只表示可以安装，不表示别的手机可用。
- 刷新率引擎的六组历史探针结果在 [`refresh-range-evidence.txt`](refresh-range-evidence.txt)。它证明了当时的引擎切档，不等于所有前台服务路径已验收。
- 字体功能已修复 1.0 的临时文件前缀问题；1.1 的下载、预览、真实替换和恢复尚未完成全链路实机验收。不要覆盖用户现有字体做无关测试。
- 标准 Gradle 工程、Gradle Wrapper、本地单元测试、lint 和 GitHub Actions 已补齐。本地与远端 `Android CI` 均通过；这不验证刷新率、Root 或字体的真实行为。
- 原 1.1 本机测试包的签名私钥未提供；正式版从 `1.1.1` 起使用新的固定签名线，不能覆盖旧测试包，旧测试包也不能覆盖正式版。CI debug 包同样不能用于长期升级。详见 [`RELEASING.md`](RELEASING.md)。

## 用户确认的需求

- 应用名「小颖工具」，Root APK。
- 固定 60 / 120 / 144 / 165 Hz，支持六组动态上下限。
- 面向桌面与第三方应用（尤其视频类应用的滑动场景）；游戏可排除。
- 本地导入 / 在线下载字体后更换系统全局主题字体，备份并恢复。
- 毛玻璃风格、按钮按压发光 / 流光及结果反馈。
- 底部 Dock 的独立刷新率页与字体页，禁止把功能挤在一个页面。

## 设备与适配边界

- 已知目标机：Xiaomi M332BF / `warsaw`，Android 17 / API 37，HyperOS `OS4.0.11.0.XHPCNXM`（上一轮记录）。
- SurfaceFlinger 模式 ID 与 Android `Display.Mode` ID 不同：历史观察为 SF 60=0、165=1、144=2、120=3。必须在运行时从 `dumpsys display` 解析，不能假设顺序。
- `Engine` 仅接受型号 `M332BF` 与 SDK `37`，并要求显示模式集合恰为 `{60,120,144,165}`。界面支持范围广于实际适配范围，不要据此宣传通用性。
- 字体路径写死为 `/data/system/theme/fonts/Roboto-Regular.ttf`，并要求 `/system/fonts/MiSansVF_Overlay.ttf` 解析到它。其他 HyperOS 版本、主题通道或机型必须先只读检查，不得直接放宽 `GUARD`。

## 源码地图与运行机制

| 文件 | 职责 / 关键点 |
| --- | --- |
| `MainActivity.java` | 构建两个页面；档位来自固定数组；保存 `xPrefs`；管理例外、字体导入/下载/预览。`task()` 用单线程 executor，`busy` 防并发。 |
| `RateService.java` | 前台服务；静态单线程 `queue` 串行化所有工作；`request` 是最近一次启动请求的 ID；周期用 `schedule` 递归；锁屏/省电/SEVERE 热状态/前台例外时暂停；失败时尝试释放。 |
| `Engine.java` | 持久 `su` shell；解析模式；1036 控制灵活策略、1035 切固定模式；`lock()` 后读 `dumpsys SurfaceFlinger` 核验实际模式；`release()` 尽力释放。 |
| `Fonts.java` | 字体容器头与表校验、首字面加载、字形抽查、按 SHA-256 存到 `files/fonts/<hash>.font`；通过 `su` 备份/替换主题字体，`cmp`/`chown`/`chmod`/`restorecon` 校验。 |
| `Root.java` | 一次性 `su -c`，30 秒超时、输出上限约 1 MB、shell 单引号转义。 |
| `Glass.java` | 背景径向渐变、卡片、按钮回弹/流光、装饰波形。只做绘制，不是模糊。 |
| `Probe.java` | 历史主动实机探针，`Engine(false)` 假定以 `app_process` 的 Root 身份运行；会切档并注入 `input swipe`，不在 APK 中。 |

### 刷新率数据流

1. 用户在 `MainActivity` 点某个档位，`startForegroundService` 把 `low`、`high` 传给 `RateService`。
2. `RateService` 在静态单线程队列里构造或复用 `Engine`，调用 `select()`，再由 `cycle()` 周期执行 `tick()`。
3. `Engine.tick()` 用 `dumpsys activity top-resumed` 取前台包名，并依据 `dumpsys power` 的 `lastUserActivityTime` 在上下限之间切换；需要时调用 `lock()`。
4. `lock()` 调用 `service call SurfaceFlinger 1035`，随后要求观测到非 `overridePolicy` 状态、正确 `vsyncRate` 和 `physical=[hz,hz]`。
5. 暂停或例外时调用 `release()`：尝试 1035 -1、1036 0，再看是否还有强制标记；残留时退到 1036 1 灵活策略并在界面说明“完整复原请重启手机”。

### 字体数据流

1. 本地导入或在线下载经 `Fonts.save()` 流式写入 `files/fonts`，同时算 SHA-256；在线下载有两款固定摘要。保存前会 `Fonts.load()` 检查容器。
2. `Fonts.covers()` 只抽查少量中英文和数字，不是完整 cmap 覆盖保证；未通过的字体只能预览，`Fonts.change()` 会再次拒绝。
3. 应用时要求已有 64 位小写十六进制文件名并验证文件哈希。若首次备份不存在，先复制原字体为 `.xiaoying-original-Roboto-Regular.ttf`；之后用临时文件复制、`cmp`、`chown system:system`、`chmod 0444`、`restorecon` 并要求上下文包含 `theme_data_file`，最后替换并 `cmp`。
4. 恢复只从首次备份复制回去，不删除备份。主题切换后字体通道可能不同；卸载工具或切换主题前先恢复。

## 已有证据：按来源分层

### A. 本轮仓库整理已执行（2026-12-19，Windows 11）

- 用户给的 APK 与交接 zip 内 `artifacts/XiaoyingTools-1.1-local-test.apk` SHA-256 一致：
  `33f3cb893c7ebcb9f2e0019d9adbf76a2e84dc5f9538e8b4079e2f9585a49ae1`。
- 解包后的原始交接 zip SHA-256：
  `559b3a5b83bbccb24e1948aa4819cdc80d899011ae50839a0393beadcebf3734`。zip 内没有 `.git`、签名密钥或用户数据；主应用源码未发现 token。
- 标准 Gradle 8.9 Wrapper + AGP 8.7.3 + JDK 17 + Android SDK 35 本地运行
  `:app:testDebugUnitTest :app:assembleDebug :app:lintDebug`：成功；7 个 JVM 测试通过，lint 0 error（保留 6 条非阻断 warning：`DataExtractionRules`、3 条 `DrawAllocation`、`ViewConstructor`、`ClickableViewAccessibility`）。
- 新增的测试只验证 `Engine.measured/forced/describe` 的解析、策略查询串保留 4 个空格、`RateService.key` 和 `Root.quote`，**没有连接手机**。
- 1.1 仓库整理时的 `app-debug.apk` 元数据为 `cn.xiaoying.tools`、`versionCode=2`、`versionName=1.1`、`minSdk=31`、`targetSdk=35`；是本机 Gradle 生成的 debug 签名包（v2；证书 `CN=Android Debug`，SHA-256 `e8ad32372dab8e53020773b46c2d397003ca3fdefd4e68b57348b9e7e13a710c`），**没有安装到手机**。
- Release 签名配置已用仓库外的一次性测试密钥实际跑通：`clean :app:assembleRelease` 成功，`apksigner verify` 通过，证书 `CN=Xiaoying Release Test Only`（SHA-256 `1168d43b367bc7163eabeff879913fdd05fdb7d86281b89f0351dd35c6b79322`）。这是测试用临时密钥，**不是项目发布密钥，也未用于任何 Release**；未配置变量时未签名包可正常生成。
- **远端 GitHub Actions 已通过**：公开仓库 `yingge-dev/xiaoying-tools`，`main` 提交 `97ed2b9` 的 [Android CI run 50413330048](https://github.com/yingge-dev/xiaoying-tools/actions/runs/50413330048) 成功。下载的 `XiaoyingTools-97ed2b9-debug.apk` SHA-256 为 `0dd3669ddd5c118f4736527fe5c17bf7a2f49d2ad330a06795fae189517f3fa5`，与 `SHA256SUMS.txt` 一致；产物报告 7 个 JVM 测试全通过、lint 0 error / 7 warning（多出的 `OldTargetApi` 是 runner 的 SDK 仓库更新所致）。下载的 CI APK 是 v2 debug 签名（`CN=Android Debug`，每次 runner 证书不同），**未安装到手机**。首次 run 50412301085 因 `android-actions/setup-android@v3` 调用已不存在的 `sdkmanager tools` 失败；改用 `@v4` 并更新 checkout/setup-java/upload-artifact/gradle-actions 的主版本后稳定通过。AGP 与 Gradle Wrapper 是联动工具链，Dependabot 对它们的自动 PR（如 8.13.2 / 8.14.9）已关闭并配置忽略，须另行做迁移验证。
- **正式签名 Release 已发布并复核（1.1.1）**：标签 [`v1.1.1`](https://github.com/yingge-dev/xiaoying-tools/releases/tag/v1.1.1) 指向提交 `a3ffcc4`；[Release signed APK run 50416069708](https://github.com/yingge-dev/xiaoying-tools/actions/runs/50416069708) 全步骤成功；同提交的 [Android CI run 50415879126](https://github.com/yingge-dev/xiaoying-tools/actions/runs/50415879126) 也成功。从 Release 下载的 `XiaoyingTools-1.1.1.apk`（67,924 字节）SHA-256 为 `fa14fa4b0198048b1e8eb7c05162cc99b7b01bd938e90608200ff1674f761ef9`，与 Release 的 `SHA256SUMS.txt` 一致；`aapt2` 读到包名 `cn.xiaoying.tools`、`versionCode=3`、`versionName=1.1.1`、`minSdk=31`；`apksigner` 验证通过（v2；1 个签名者；`CN=Yingge, O=Xiaoying Tools, C=CN`；证书 SHA-256 `5b68eafd2e137f9887c11dbed7d51e25e75dbab213ba6a14724b6ae108b20a21`），与本机导出的正式证书指纹一致。正式密钥在仓库外由所有者账户目录保管、Secrets 未进仓库；旧 1.1 测试包/CI debug/正式版互不同签名。**发布包未安装到真机，真机验收仍未完成。**
- 原历史 APK 仍通过 `apksigner verify`；它是 v3 签名，证书 `CN=Xiaoying Local Test`，SHA-256 `4d538ed969b078c874c7e4b77046334d4dcd25de6d6face4a846a0b471dd3c3f`。它和本次 debug 包签名不同，不能覆盖更新。
- 源码做了 Google Java Format 2.0 不能运行（需更新 JDK），改用 1.28.0 纯格式化；修复 5 个 lint `WrongConstant`：`Typeface.NORMAL`、`LinearLayout.VERTICAL/HORIZONTAL`、`PackageManager.PERMISSION_GRANTED`，值与原先数字一致。没有改刷新率/字体逻辑。格式化只重排空白与长字符串拼接，单元测试里已断言策略查询串。
- 所有者确认公开仓库并选择 MIT 源码许可证（`Copyright (c) 2026 yingge-dev`）；第三方参考资料和 Google Fonts 字体仍按其本身许可说明，见 `SOURCES.md`。
- Android 测试工作进程在含中文的 Windows 路径下 `ClassNotFoundException`；经 ASCII junction 运行同一目录后测试通过。`gradle.properties` 的 `android.overridePathCheck=true` 让 assemble/lint 在中文路径也跑通，但不要把它理解成测试问题已消失。本地 lint 6 个 warning；GitHub 上多一个 `OldTargetApi`，共 7 个。

### B. 上轮交接的实机证据（原始记录，本轮未重跑）

- 仅写 Settings 的上限 165 时，普通交互仍被厂商策略限制 120；`settings get peak_refresh_rate=165` 不证明实际 165。
- 在该机用 `service call SurfaceFlinger 1035 i32 <SF_MODE_ID>` 成功切四档；过程中要求读到固定的 `vsyncRate` 与 `physical=[hz,hz]`。
- `refresh-range-evidence.txt` 记录六组范围均按`下限 → 滑动峰值上限 → 静止下限`通过，随后报告转入灵活调度。
- APK 1.0 双页切换、安装、启动曾通过；1.1 编译、签名、安装、启动通过；其 DEX 曾与本地编译输出核对一致。这些是上一轮陈述，本轮只复核了文件哈希和签名。
- 上一轮仍明确标注：最终 APK 的后台持续运行、游戏例外、视频应用覆盖（具体视频页）、字体替换与恢复都没有完整验收。

## 已知风险与不要误判

- `peak_refresh_rate=165`、`cmd display set-user-preferred-display-mode`、`service call` 返回 `Parcel(NULL)`，都不等于屏幕实际生效；以到点的 SurfaceFlinger 观测为准。
- 顶部大数字是每 450 ms 读取的 framework `Display.Mode`；`核验读数` 是一次 SurfaceFlinger 快照，可能瞬时不等于顶部。两者不是同一个来源，仍需统一。
- `Fonts.covers()` 仅是样本抽查；没有覆盖全字库、所有应用嵌入字体或所有系统页面。
- `release()` 成功可能只代表转到灵活调度；残留 DebugEnhance 标记可能需手动重启手机。不要在未告知用户时重启。
- 动态模式是 APK 前台服务调度，不是硬件 LTPO 配置。
- `RateService` 的静态队列、过期回调、`finish()`/`onDestroy()` 和快速更换请求的竞态尚未经系统压力测试；`onStartCommand(stop)` 在无 Engine 时也会先初始化 Root，属于待审阅点。代码审阅未证明线上崩溃，不要凭猜测直接重写。
- 字体 `GUARD` 依赖固定的图片/符号链接路径；写操作会在临时目录、属主、权限、SELinux 上下文不符时拒绝。新增机型前先只读采集信息。
- 源码中顶部版本号是写死的值（当前 `1.1.1`），与 Gradle `versionName`、文档、CHANGELOG 可能漂移；改版本时三处同步（或先修成单一来源）。

## 设备状态（历史记录，不是当前实时状态）

上轮交接时没有运行小颖工具调度服务；系统设置保留 `min=60`、`peak=165`、`is_smart_fps=1`、`secure user/miui=120`；SF 可能还有灵活覆盖与 DebugEnhance 标记。此前读到的主题字体 SHA-256 为 `49c8b6be086c3ad78d9bebcbae3b15a229ed7603b56a161e7970f2bb081cc09c`。这些都必须在下一次设备测试前重新读取，不能当作当前事实。

仓库没有私钥、密码、token、用户字体、主题文件、应用数据或反编译系统包。若用户提供新的实机结果，请保留原始日志/APK 哈希并标明是哪个版本。

## 立即继续的建议

1. 若要做功能/修 bug：先在 [`ROADMAP.md`](ROADMAP.md) 选一个 P0 或与用户目标一致的小项，按 [`TESTING.md`](TESTING.md) 做最低验证。
2. 若只有构建环境：先确认 CI 和本地最低门禁都过，再只做静态/单元测试能证明的改动，不要称设备已验证。
3. 若准备发版：先按 [`RELEASING.md`](RELEASING.md) 配置并离线备份同一把 release key，再递增 `versionCode`/`versionName`、写 CHANGELOG、打 `v<versionName>` 标签并核对 Actions 的签名与 SHA-256。
