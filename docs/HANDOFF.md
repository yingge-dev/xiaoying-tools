# 给后续 AI / 开发者的交接

> **交接快照**：应用 `1.4.0` / `versionCode 11`；最后验证日期 2026-12-19。
>
> 公开仓库：<https://github.com/yingge-dev/xiaoying-tools>
>
> 当前正式发布：[小颖工具 v1.3.3](https://github.com/yingge-dev/xiaoying-tools/releases/tag/v1.3.3)
>
> 本文回答“现在有什么、哪些证据是真的、哪些还不能宣称”。工作优先级在 [`ROADMAP.md`](ROADMAP.md)，验证步骤在 [`TESTING.md`](TESTING.md)，本轮真机明细在 [`evidence/2026-12-19-M332BF-v1.4.0-file-terminal.md`](evidence/2026-12-19-M332BF-v1.4.0-file-terminal.md)。

## 一分钟结论

- 刷新率不再写死 Xiaomi M332BF：1.2.0 从系统显示模式实时读取本机支持的刷新率，界面生成对应固定档与动态组合；`Engine` 从 `dumpsys SurfaceFlinger` 解析当前分辨率的模式 ID。**仅 M332BF / Android 17 已实机验证**；其他手机/系统需要在保留 SurfaceFlinger 固定模式接口的前提下自动探测，尚未逐机验证。
- **固定档保持已修复（M332BF 真机）**：固定 165 Hz 后，息屏/亮屏、亮屏后仍在锁屏界面、系统 Battery Saver ON、模拟 SEVERE 热状态、外部强制改为 60 Hz 后，均保持或自动恢复到 165 Hz 固定范围。服务不再因锁屏、省电、温控而释放；外部改档会被自动纠回。
- **退出 App 后也要保持（1.2.1 新增，用户随后明确的要求）**：按 Back 到桌面、从最近任务划掉 App 后，固定 165 Hz 仍要生效，不能以“重新打开 App 自动恢复”代替。1.2.1 新增 root 侧 Keeper 守护进程：MIUI 用 `SwipeUpClean` 杀进程后约 3.5 秒内自动拉起服务并重新核验 165/165；再息屏/亮屏仍是 165/165。“停止并释放”和系统强制停止后不再复活。
- **1.2.2 推荐的保持方式**：从 App 内右滑（系统返回手势）、按返回键，或点 Hero 区「隐藏到后台」按钮，会 `finishAndRemoveTask()` 把界面移出最近任务但**不杀进程**；通知栏新增「打开小颖工具」action，点通知正文也能返回。实测隐藏后锁屏 3 秒再唤醒，140–2578 ms 的 18 个采样全部是 fixed 165/165。通知栏入口见用户建议。
- 选中档位写入 `SharedPreferences` 的 `activeLow` / `activeHigh`。1.2.0 只能“强杀后重开 App 恢复”；1.2.1 增加 Keeper 自动拉起，但**从最近任务划掉后立刻锁屏**的过渡仍不稳定。1.2.2 的新「隐藏到后台」是已实测稳定的路径；不要把“划掉最近任务”当作推荐退出方式。
- **1.3.0 字体与界面**：字体工作流改为“选字体只预览；点「应用当前预览字体…」并确认才写系统”，并区分“已应用/尚未应用”；在线字体新增鸿蒙粗体、鸿蒙特粗、超粗黑体（来源均为官方 GitHub 仓库，下载有 SHA-256 校验）；没有上线无明确许可的“保时捷超粗体”，用户本地已有的 Porsche 字体保留。界面改成可透视的薄纱玻璃卡片 + 动态六角雪花背景（`Glass.silk`、`Glass.Backdrop`）。
- **1.3.1 软重启与字重提示**：新增 `MainActivity「立即生效（软重启界面）…」`→ `setprop ctl.restart zygote`，及 `BootReceiver`（BOOT_COMPLETED）按已保存档位自动重启 RateService。软重启实测后系统重启，解锁后 BOOT_COMPLETED 使服务/Keeper/165 自动恢复；之前 v1.3.0 无 BootReceiver 时软重启会掉到 120。
- **1.3.2 字体排版事故与守卫**：用户进一步报告应用超粗黑体后“好多错位、字体歪了、大块空白”。已立即从应用前备份恢复 Porsche（hash 49c8…）并软重启；用户确认字体正常，解锁后 BootReceiver 恢复 165/165。最可疑根因是 1.3.0 新加的超粗黑体 NotoSansCJKsc-Black.otf：唯一 OTF/CFF 源，hhea ascender 1.16em、glyph 数 65535。1.3.2 移除该在线源，并新增 `Fonts.themeBlocker()`：OTF/CFF、非 TrueType glyf、斜体、hhea 行高度量异常者只可预览、不能写系统；实测本地已下载 OTF 被标“不能应用”，点应用只提示，系统 hash 保持 49c8…。
- 字体功能**仍只适配** M332BF / 当前 HyperOS 主题字体通道。不要把刷新率的通用化理解为字体也通用。
- 1.1.1 Release 和 1.2.0 候选包均由同一把正式 release key 签名（证书 SHA-256 `5b68eafd2e137f9887c11dbed7d51e25e75dbab213ba6a14724b6ae108b20a21`）。密钥与密码只在仓库外本地备份和 GitHub Secrets，不在仓库。

## 用户确认的需求

原始需求：应用名「小颖工具」，Root APK；固定 60/120/144/165 Hz（M332BF）与多组动态上下限；桌面与第三方应用（尤其视频）滑动生效，游戏/手动例外可排除；本地/在线字体、预览、备份、替换、恢复；毛玻璃视觉、按压回弹/流光和结果反馈；底部 Dock 的「刷新率」「字体」两页独立。

2026-12-19 新增要求：

- 固定刷新率不能因锁屏再亮屏而恢复成系统默认；锁屏、省电、发热也不能让设置失效。
- 底部说明不要叫“关于调度”，改为“刷新率说明”。
- 刷新率适配要扩展到其他系统/手机，不能只支持 M332BF。
- 已实机验证的策略：锁屏/息屏、省电模式、SEVERE 热状态不再自动取消固定档位；前台例外仍可按既有产品逻辑让出，退出后恢复。
- **后续明确纠正**：“设置了固定 165 然后我把软件退出了，还是可以保持，而不是会失效。” 这里“退出”包括返回键/从最近任务划掉，不是“下次打开 App 恢复”；1.2.1 已按此实现并实测。
- **再次反馈（1.2.2 来源）**：退出 App 后锁屏再打开仍会掉档，体验不好；用户建议“选好刷新率后右滑隐藏到后台，通知栏显示，点通知栏回到软件”。1.2.2 按此做了隐藏入口、通知返回和文案。
- **1.3.0 来源**：刷新率暂不更新，要求修复字体板块：导入 TTF/其他格式、本地字体库保存并随时切换、必须自己手动应用而不是选择即应用；在线字体希望有鸿蒙粗体、保时捷超粗体等；随后又要求界面是玻璃拟态薄纱透明感、动态下雪背景且“雪是雪花那种”。已完成字体手动流程、鸿蒙粗体/鸿蒙特粗/超粗黑体与六角雪花背景；保时捷字体未上在线源（原因见下）。
- **1.3.1 来源**：重启后反馈“字体好像有问题”（大多数界面字重怪/可能缺字方块），并问能否免整机重启应用全局字体。已确认用户接受软重启；加入软重启按钮、BootReceiver恢复刷新率与字重提示。用户已解锁配合验证；没有自行将已应用字体切回其它字体。
- **1.3.2 来源**：用户补充“好多错位、字体歪了、大块空白”，要求先彻底修复字体。已先恢复 Porsche、验证解锁后 165；再加字体安全守卫并下架问题 OTF。

## 设备与适配边界

- 已实测目标机：Xiaomi M332BF / `warsaw`，Android 17 / API 37，HyperOS `OS4.0.11.0.XHPCNXM`。
- 历史观察：SF 模式 ID 与 Android `Display.Mode` ID 不同（SF 60=0、165=1、144=2、120=3），所以必须运行时解析，不能假设顺序。1.2.0 仍遵守。
- 1.2.0 `Engine` 不再检查型号/SDK/分辨率/165 档位白名单；它解析首个 `activeMode={id=… resolution=WxH …}` 与 `displayModes` 中同分辨率的条目，并兼容 `vsyncRate=` / `refreshRate=` 两种字段。模式列表至少要有 1 个可用值。
- 刷新率切换/恢复仍使用 AOSP SurfaceFlinger 1035（固定 mode）/1036（override policy）接口，需要 Root。Android 17 AOSP 参考仍保留这两个 backdoor；部分 OEM/非 AOSP 系统可能修改或移除接口，目前只会给出错误并重试，没有专用 OEM 适配器。
- 字体路径与 `Fonts.GUARD` 仍写死 M332BF、`/data/system/theme/fonts/Roboto-Regular.ttf` 与 `MiSansVF_Overlay.ttf` 解析关系；其他机型必须先只读采集，不可直接放宽。
- UI 顶部标签改为 `Android / 1.3.2`，不再称 HyperOS，以匹配刷新率跨系统定位。

## 源码地图与运行机制

| 文件 | 职责 / 1.3.x 要点 |
| --- | --- |
| `MainActivity.java` | 双页界面；动态刷新率档位与 Hero 三按钮；字体页 `select()` 只预览并在 1.3.2 用 `Fonts.themeBlocker()` 设置 `ready`（不兼容者不能应用）；需确认框才 `Fonts.change()`；「立即生效」调用软重启；在线字体由 `OnlineFonts.ALL` 生成；持有 `snow`。 |
| `RateService.java` | 前台服务：选择持久化到 `xPrefs`；`START_STICKY`；空 Intent 或 `RESUME` action 读取已保存选择恢复；显式 STOP 同步清理 `activeLow/activeHigh` 并停 Keeper；错误关闭 Engine、报告并带退避重试；只在前台例外时 release。 |
| `Keeper.java` | 1.2.1：root shell 守护脚本 `/data/local/tmp/xy-keep/keep.sh`；App 进程不在且仍有活动选择时，用 `am start-foreground-service -a cn.xiaoying.tools.RESUME` 拉起服务。识别 `SwipeUpClean` 与真正强制停止；偏好多写后由 `Context.getDataDir()` 构造路径。 |
| `BootReceiver.java` | 1.3.1：BOOT_COMPLETED 接收器；有 activeLow/High 时以 RESUME 启动 RateService。软重启/重启后恢复刷新率、Keeper；解锁前普通应用还不收广播，所以会等到解锁后。 |
| `Engine.java` | 持久 `su` 根 shell；`parseModes` 运行时发现模式；`lock()` 用 1035、`release()` 尽量清理；`policyConfirmed` 校验固定范围，`confirmed` 再校验 activeMode；`tick` 根据排除应用与交互时间给目标。 |
| `RefreshOptions.java` | 纯 JVM：排序去重/过滤 30–360 Hz、按当前值兜底、生成所有两两动态组合。 |
| `Fonts.java` | M332BF 字体事务；`themeHash()` 识别“已应用”；1.3.2 新增 `themeBlocker()` 拒 OTF/CFF、非 glyf、斜体、异常 hhea 行高度量。 |
| `OnlineFonts.java` | 1.3.2：4 个在线字体源（Noto Sans SC、Noto Serif SC、鸿蒙粗体、鸿蒙特粗）；已移除超粗黑体 Noto CJK OTF。 |
| `Root.java` | 一次性 `su -c`、30 秒超时和 shell 单引号转义。 |
| `Glass.java` | 1.3.0：`silk()` 薄纱玻璃卡片（低 alpha 渐层、细白边、顶部光泽）；`Backdrop` 为渐变夜空 + 动态六角雪花（主枝/侧枝/旋转，约 33ms 重绘，pause 时停止）；按钮回弹/流光保留。 |
| `Probe.java` | 历史主动实机探针，已随 `Engine.tick(checkApp,games)` 新签名更新；只能由人明确执行。 |

### 刷新率流程（1.2.2）

1. 用户点档位：`MainActivity.start(low,high)` → `startForegroundService`，并把 `activeLow/activeHigh` 写入 `xPrefs`。UI 档位按钮由当前显示器的同分辨率模式生成。
2. `RateService.onStartCommand` 持久化选择（同步 commit，供 root 守护直接读 XML）、`startForeground`，并回到 `START_STICKY`。显式停止（action `…STOP`）清两个 active 键、调用 `Keeper.stop`；系统空 Intent 或 Keeper 的 `RESUME` action 重启时读取保存的键继续。
3. `begin/cycle` 只根据排除列表收集前台包名；**不再读取 `isPowerSaveMode()`、`getCurrentThermalStatus()` 或锁屏状态来 pause/release**。`isInteractive()` 仅用于决定息屏时是否只校验固定 policy，不用于取消选择。
4. `Engine.tick` 计算目标（固定=high；动态按 `lastUserActivityTime` 在 low/high 间切换），需要时 `lock` 调用 1036 0 + 1035 modeId。`lock` 等待 `policyConfirmed`（无 overridePolicy 且 physical 范围等于目标）；亮屏状态由 `RateService` 再核对 `activeMode`。
5. 固定档每 1 秒、动态每 5 秒读取一次 `dumpsys SurfaceFlinger` 的 activeMode/policy。如果系统在息屏、解锁或外部操作后改了模式，`engine.invalidate()` 会把 `last=-1`，下一轮自动重新 `lock`；息屏时 activeMode 由厂商临时置为 120 不算失败，因为 policy 仍固定 165。
6. 普通锁定/更新失败进入指数退避重试（1→10 秒），不丢保存的档位；错误会显示在界面/通知。停止并释放会清空选择、退出 Keeper 并尽力恢复系统控制，可能留下灵活模式。
7. **退出保持**：`begin` 对活动选择调用 `Keeper.ensure(engine, this)` 写脚本并确保守护进程存在（检查 `/proc/$pid/cmdline`，不重复起）。Keeper 每 1 秒读 `xPrefs.xml`；只要 `activeLow` 在、包仍安装，就在 app 进程消失时拉服务。MIUI `SwipeUpClean` 会把包 set `stopped=true`，所以不能一概见 stopped 就退出：要读 `dumpsys activity exit-info` 最新 description，只有包含 `SwipeUpClean` 才允许复活；真正的 `am force-stop` 其 description 不是它，则 Keeper 退出。选择清除/数据清除/卸载后 Keeper 也会退出。
8. 关键调试教训：Keeper 的 `ensure` 命令经持久 Root shell 执行，里面**绝不能**在“已有 Keeper”分支 `exit 0`；会退掉 Engine shell，看起来像 Root 授权失败。现在只用 `if/else` 和 `echo XY_KEEPER_*` 标记。曾因此增加 `Log.e("XiaoyingRate", …)` 定位；错误日志保留。
9. **右滑隐藏（1.2.2）**：`MainActivity.onBackPressed()` 走 `hideToBackground()`；manifest 显式 `android:enableOnBackInvokedCallback="false"`（API 33+ 属性，lint 局部 ignore），所以系统右滑返回仍派发到旧回调，进而 `finishAndRemoveTask()`。Activity.onDestroy 只关掉 `worker`，不影响 FGS、Keeper、xPrefs。通知 `PendingIntent` 带 `SINGLE_TOP|CLEAR_TOP`，Activity 不在时重建；通知 actions 为「打开小颖工具」和「停止并释放」。
10. **不要添加未经验证的亮屏强刷**：1.2.2 开发时试过 `SCREEN_ON`/`USER_PRESENT` 动态广播 invalidation，未稳定解决“最近任务划掉+立刻锁屏”的回落，而且 `SCREEN_ON` 会让稳定的隐藏流程出现约半秒 policy 灵活区间；最终撤回，发布版没有这些 receiver/retryFuture。

### 字体（1.3.0 改交互与在线来源）

- 导入/下载经 `Fonts.save` 流式写 `files/fonts` 并校验 SHA-256；现有本地字体文件名和标签保持不变。TTF/OTF/TTC（含 OTC，首字面）可导入预览。1.3.2 的下载列表只有 4 个 TTF：Noto Sans SC（`a304…`）、Noto Serif SC（`0500…`）、鸿蒙粗体（HarmonyOS Sans SC Bold，`9aa37f5e…3b6c61`，固定上游提交 `58f1bfa2…a66`）、鸿蒙特粗（SC Black，`18a0245e…14d54a`）。超粗黑体 Noto Sans CJK Black OTF 已在 1.3.2 移除；本地已有文件仍可预览但会被 `themeBlocker` 阻止应用。
- **系统主题应用白名单（1.3.2）**：只接受 TrueType glyf；`Fonts.themeBlocker()` 拒 OTF/CFF、非 glyf、斜体/倾斜、hhea ascender>1.05em、|descender|>0.42em、lineGap>0.3em。`select()` 设 `ready=false` 并显示原因，`confirm()` 只 toast；OTF 等仍可导入、预览和进入本地库，但不能 `Fonts.change`。不要把这一层守卫删掉。
- **选择/导入/下载只会 `select()` 预览，不改系统字体。** 需点「应用当前预览字体…」和确认框「确认应用」才调用 `Fonts.change(file,false)`。`select()` 通过 `Fonts.themeHash()` 读取当前主题字体 SHA-256：与预览文件名哈希相同显示“已应用”，否则显示“仅预览，尚未应用”。所有相关按钮和说明已同步。
- 原来的“首次备份”改称“应用前备份”：`Fonts.change` 首次真正应用前若没有备份，会备份**当时的主题字体**（可能是用户之前手动设置的字体，不一定出厂）。首次备份不被覆盖；`恢复应用前备份` 是唯一的恢复入口。当前测试机备份是手动应用前主题字体 Porsche-Sans-Ultra（49c8…），不是出厂原字体。不要把它写成出厂备份。
- HarmonyOS Sans 字体按 HarmonyOS Sans Fonts License Agreement 使用（未修改、保留版权/许可提示、在 UI 在线字体卡片显示声明），官方来源与许可在 `docs/SOURCES.md`；“保时捷超粗体”没有可核实的官方免费再分发许可，**未加入在线源**。不要私自添加第三方搬运字体。
- 视觉：`MainActivity.card`/Dock 用 `Glass.silk`；`Glass.Backdrop` 动画画出 52 个远景雪点、56 个中景雪花、18 个近景雪花（六条主枝+侧枝、旋转、轻微闪烁）。Activity.onPause 暂停，onResume 继续；30fps 左右。它为绘制效果，并非真实背景模糊。

## 已有证据：按来源分层

### 0. 本轮 v1.4.0 全屏文件管理与独立终端（2026-12-19，已授权 M332BF）

完整记录见 [`evidence/2026-12-19-M332BF-v1.4.0-file-terminal.md`](evidence/2026-12-19-M332BF-v1.4.0-file-terminal.md)。要点：

- 按用户反馈把界面改为四页 Dock：`刷新率｜文件管理｜终端｜字体`；文件管理、终端各自独立全高页面，隐藏顶部品牌栏，消除了原来的固定高度小窗/大片留白。
- 文件管理左栏固定内部存储，有 Root 时右栏根目录；无 Root 时两栏内部存储。Root 时 `su ls -1Ap` 读取任意目录，无 Root 时只允许 `/storage/emulated/0`，申请 `MANAGE_EXTERNAL_STORAGE`。两栏独立滚动、路径/计数/大小时间、↑上级/⇄切换栏/⟳刷新；点 `.sh` 可直接到终端运行。最初“内部存储/根目录”整页切换已移除。
- 终端独立第2页：`root · M332BF`，选择 `.sh`、＋添加(.sh)、执行/停止/清屏、输出区、命令输入。Root 脚本扫描整个根目录（find maxdepth5 排除 proc/sys/dev，head200）+ 私有脚本；无 Root 只扫内部存储（walk 深度4）+私有。＋添加 可 ACTION_OPEN_DOCUMENT 导入（≤2MB）到 `files/scripts` 或新建文件；同名自动 `-2.sh`。执行用 `su -c`/`sh -c`，实时输出剥 ANSI，支持停止；停止显示 `[已停止]`，异常不再当错误。键盘 IME insets/adjustResize 已加。
- 实测：四页 Dock 正确；文件管理左右为 `/storage/emulated/0` 与 `/`；终端选择列表可见 /data/adb/... 根目录脚本；`xy-test.sh` 与 `my-first-script.sh` 执行输出成功/退出码0；命令输入 echo XY_INPUT_OK 成功；sleep30后停止正常；新建脚本保存并执行成功。未测无 Root 分支、文件选择器完整流程及键盘截图。
- 候选 hash `515521699058020bc0bbcfdf6f46b429803417c9a74557503b619de53dae5c82`（1.4.0/code11），19 JVM tests、lint 0/6旧warning。安装后字体仍 Porsche，刷新率165/165，电话正常。

### 0.1 v1.3.3 电话 App 闪退：字体目录权限修复（2026-12-19，已授权 M332BF）

完整记录见 [`evidence/2026-12-19-M332BF-v1.3.3-dialer-font-permission.md`](evidence/2026-12-19-M332BF-v1.3.3-dialer-font-permission.md)。要点：

- 电话 App（com.android.contacts，电话包）/ `FontUtil.b()` 读取 `/data/system/theme/fonts/` 的 `File.list()` 返回 null 后直接 `array-length` → NPE。目录是 0771 system:system，contacts uid 10140 无读权限。`chmod 0755` 后电话立即能打开（首次引导弹窗）；3秒后、安装新版后进程仍存活，无新 FATAL；主题 hash 49c8…、165/165 不变。
- MimosaFramework = NeoHyper（com.neohyper.steeings / hook.neohyper.settings）的 Mimosa hooks；日志里无 font/contacts 相关记录，设置中可见“显示”开关均关（总开关“启用修改”开）。没有证据是它导致也没有动它。
- `Fonts.change()` 在 mv/cmp 后增加 `chmod 0755 /data/system/theme/fonts`；`versionName=1.3.3`、`versionCode=10`，候选 hash `f01349798993926f4c364c4490082eb3744e32c3dc7410a68e36cdf26fa34f0b`；19 JVM tests、lint 6旧 warning。
- 正式发布：tag `v1.3.3`（提交 `2708d1e`），CI run 50438457299 / Release run 50438595424 成功；`XiaoyingTools-1.3.3.apk` 87,860 字节，SHA-256 `866a7e666baf7f28e0b8bf39e4a3b5b2c159dbfd4964be57a1f65d1c6f01141d`，证书 `5b68…`，已安装到手机。电话 App 仍可运行、权限 0755、字体 Porsche、SF 165/165。尚未验证重启后权限是否会被厂商重置。

### 0.1 v1.3.2 字体排版修复（2026-12-19，已授权 M332BF）

完整记录见 [`evidence/2026-12-19-M332BF-v1.3.2-font-safety.md`](evidence/2026-12-19-M332BF-v1.3.2-font-safety.md)。要点：

- 从备份恢复 Porsche：主题 hash 49c8…，备份仍 49c8…，权限 0444/system:system/`theme_data_file`；软重启后用户解锁，BootReceiver 自动拉起服务/Keeper，SF active=165、policy=165/165。用户确认字体显示正常。
- 坏字为 Noto Sans CJK SC Black OTF（CFF、hhea 1160/-288、65535 glyphs）；正常 Porsche 与 HarmonyOS 均为 TrueType，hhea 0.957/0.928em。1.3.2 `themeBlocker()` 阻止 OTF/CFF、非 glyf、斜体/倾斜、hhea ascender>1.05em、|descender|>0.42em、lineGap>0.3em。在线源减为 4 个，移除超粗黑体。本地已下载 2267 OTF 仍可选预览但 `ready=false`；实测点击应用不弹确认框、系统 hash 仍 49c8…。
- 正式发布：tag `v1.3.2`（提交 `c46b6fc`），CI run 50432152779 / Release run 50432281297 成功；`XiaoyingTools-1.3.2.apk` 87,824 字节，SHA-256 `e7730701ca667b17d064c4661f56b5144e1e89ca2472e8c518e7b5854c05f8f8`，证书 `5b68…`，已安装到手机。候选 hash `9bfbf5c7509c57eb4d630d82c2ccc1de4a8c56b50453ee56bee3621ba6db5cdb`；19 JVM 测试、lint 6 旧 warning。还修复本地字体库弹窗 setMessage+setItems 列表不显示的 bug；实测可看到字体列表并选回 Porsche，显示“当前系统主题字体就是这个字体 · 已应用”。
- 1.3.1 已正式发布（[Release](https://github.com/yingge-dev/xiaoying-tools/releases/tag/v1.3.1)，run 50430471773，APK 86,536 bytes，SHA-256 `91c42bec0dfab22093f19bd7b96fa7fa89cb59b9bfc3ce43e135984b1c70bdd2`，CI 50430327056）。

### A. 本轮 v1.3.1 软重启生效与字重反馈（2026-12-19，已授权 M332BF）

完整记录见 [`evidence/2026-12-19-M332BF-v1.3.1-soft-restart.md`](evidence/2026-12-19-M332BF-v1.3.1-soft-restart.md)。要点：

- 用户重启后反馈大多界面字重怪。文件 hash 仍 2267…（超粗黑体）、备份仍 49c8…（Porsche）；桌面/设置能正常显示中文。**Noto Sans CJK SC Black 是 900 字重，全局正文会过重；这是选择超粗字重的观感，不是文件损坏证据。** 未获取到“缺字/方块”的页面截图。UI 已提示全局正文选常规/Medium 或鸿蒙粗体，觉得怪可先「恢复应用前备份」；未擅自改回用户字体。
- v1.3.1（versionCode 8，候选 hash `ecab63bde5b0021f7961450a8de37244f998e51ba068871ff7cd225fab5b97d7`）新增「立即生效（软重启界面）…」按钮→确认→`setprop ctl.restart zygote`；实机测得 system_server 新 PID、boot_progress 事件重来、kernel uptime 未清零。**UI 按钮本身未点过，用同命令 adb root 验证。**
- v1.3.0 无 BootReceiver 时，软重启把旧 Keeper 清掉、刷新率回 120、App PID 空。v1.3.1 新增 `BootReceiver` 后再次软重启：解锁前没有服务（普通应用 BOOT_COMPLETED 延后到解锁）；用户解锁后 `dumpsys activity services` 显示 RateService intent=RESUME、`infoAllowStartForeground` 附 `BOOT_COMPLETED`（callingUid=1000，时长 20000ms），新 PID 14006、Keeper 14217、SF active/policy=165/165、通知“固定 165 Hz · 已核验 165 Hz”。解锁后未打开小颖工具（前台是抖音）也恢复成功。
- 没有验证软重启后新字体立即显示：两次软重启之间字体文件没改；需要用户实际换一次字体再验。真正硬重启的 BootReceiver 路径亦未在 v1.3.1 复测。

### B. v1.3.0 字体工作流、在线字体与雪花界面（2026-12-19，已授权 M332BF）

完整记录见 [`evidence/2026-12-19-M332BF-v1.3.0-fonts-snow.md`](evidence/2026-12-19-M332BF-v1.3.0-fonts-snow.md)。要点：

- **正式发布与构建**：`versionName=1.3.0`、`versionCode=7`，提交 `a7a5a9a` 的 tag `v1.3.0`；[Android CI run 50428649673](https://github.com/yingge-dev/xiaoying-tools/actions/runs/50428649673) 与 [Release signed APK run 50428734495](https://github.com/yingge-dev/xiaoying-tools/actions/runs/50428734495) 成功。Release 下载的 `XiaoyingTools-1.3.0.apk`（83,976 字节）SHA-256 `a81e9d9d9b814c64d80ce61a4019793cac2e5ef45ce24ccb5cbfc88ffc1bcdc4` 与 `SHA256SUMS.txt` 一致；`aapt2` 读到 versionCode 7 / versionName 1.3.0，`apksigner` v2 通过且证书仍为 `5b68…`。已用 root `pm install -r` 安装到手机；主题字体 hash 与备份未变，刷新率仍 165/165。
- 候选 `versionName=1.3.0`、`versionCode=7`，最终候选 SHA-256 `80a9f2dea0bac7d0baddde121a44fef2c0bba5addc4c91f388e2402fb6e1ccdf`；19 个 JVM 测试全过，lint 0 error / 6 旧 warning。
- 旧本地字库 3 个字体都保留。在线按钮下载 **鸿蒙粗体** 成功：`files/fonts/9aa37f…font` 8,158,924 字节、SHA-256 匹配；xPrefs selected 与名字指向“鸿蒙粗体（HarmonyOS Sans SC Bold）”；界面状态是“仅预览，尚未应用”。系统主题文件 hash 当时仍为 `2267…`（没有被自动改成鸿蒙粗体）。
- **手动应用**：通过 1.3.0 UI 下载并手动确认应用超粗黑体后，`/data/system/theme/fonts/Roboto-Regular.ttf` 哈希变成 `2267c4a0…883b4`（17,797,908 字节，system:system，0444，SELinux `theme_data_file`）；生成 `.xiaoying-original-Roboto-Regular.ttf`，hash `49c8b6…`（应用前主题字体 Porsche-Sans-Ultra）。应用重开后状态显示“当前系统主题字体就是这个字体 · 已应用”。没有执行重启后的逐应用视觉验收或恢复备份操作。
- 薄纱玻璃与雪花：两张间隔的 1280×2772 截图有 99,182 个像素变化；雪花是六条主枝+侧枝的六角形（中/近景）并缓慢旋转，远景是雪点。卡片/Dock 用 `Glass.silk`，雪片能透过半透明背景看到。Activity 暂停时停止重绘。
- **保时捷超粗体**没有上线：未找到可再分发的官方免费许可，Porsche 官方字体为厂商专有，社区搬运/改名版本也无可核实授权；保留手机本地 Porsche 文件（49c8…），仍可预览或手动应用。上线的是合法来源的 HarmonyOS Bold/Black 与 Noto Sans CJK SC Black。

### C. v1.2.2 右滑隐藏真机（2026-12-19，已授权 M332BF）

完整记录见 [`evidence/2026-12-19-M332BF-v1.2.2-hide-to-background.md`](evidence/2026-12-19-M332BF-v1.2.2-hide-to-background.md)。要点：

- **正式发布与构建**：`versionName=1.2.2`、`versionCode=6`，提交 `582b64e` 的 tag `v1.2.2`；[Android CI run 50426531404](https://github.com/yingge-dev/xiaoying-tools/actions/runs/50426531404) 与 [Release signed APK run 50426688509](https://github.com/yingge-dev/xiaoying-tools/actions/runs/50426688509) 成功。Release 下载的 `XiaoyingTools-1.2.2.apk`（76,496 字节）SHA-256 `161e4188c1a59580b0a29d8b81c1d74ee9da4ab5366790c936d6cc36fb007d4e` 与 `SHA256SUMS.txt` 一致；`aapt2` 读到 versionCode 6 / versionName 1.2.2，`apksigner` v2 通过且证书仍为 `5b68…`。已用 root `pm install -r` 安装到手机，正式包上再次右滑隐藏成功，仍为 fixed 165/165。
- **候选**：`versionName=1.2.2`、`versionCode=6`，最终候选 SHA-256 `9096e3e053cdebcbc555bb86e74b3683e38dd1f4ba58fbe4d95a27c91a3a7f39`（正式 Release 重构建另见发布页）；18 个 JVM 测试通过，lint 0 error / 6 旧 warning。
- **右滑返回手势**：App 前台时左边缘右滑；焦点回桌面，最近任务无 `cn.xiaoying.tools`；同一 PID 仍在，服务 `isForeground=true`、`startRequested=true`，通知固定 165 已核验且有「打开小颖工具」「停止并释放」；SF 165/165。Hero 按钮「隐藏到后台」同样通过。
- **通知返回**：展开通知栏点正文，`notification_clicked` 后 `mCurrentFocus=cn.xiaoying.tools/.MainActivity`，仍 165/165。
- **隐藏后锁屏/亮屏**：最终候选右滑隐藏 → 息屏 3 秒 → `measure_wake.py`；140–2578 ms 全部 active=165/policy=165/165 fixed，无灵活区间；随后 `showing=true` 锁屏。PID 未变，不依赖 Keeper 重拉。
- **已知未解决**：从最近任务划掉 App 会触发 MIUI `SwipeUpClean` 杀进程；1.2.2 调试中多次复现“划掉后立刻锁屏，亮屏后短时/直到解锁才回到 165”。尝试亮屏广播未解决且撤回了，**不要推荐划掉最近任务**。Keeper 自动恢复仍保留，停止/强制停止行为同 1.2.1。

### D. v1.2.1 退出保持真机与构建（2026-12-19，已授权 M332BF）

完整记录见 [`evidence/2026-12-19-M332BF-v1.2.1-exit-persistence.md`](evidence/2026-12-19-M332BF-v1.2.1-exit-persistence.md)。要点：

- **正式发布与构建**：`versionName=1.2.1`、`versionCode=5`，提交 `41a0756` 的 tag `v1.2.1`；[Android CI run 50423226374](https://github.com/yingge-dev/xiaoying-tools/actions/runs/50423226374) 与 [Release signed APK run 50423415366](https://github.com/yingge-dev/xiaoying-tools/actions/runs/50423415366) 成功。Release 下载的 `XiaoyingTools-1.2.1.apk`（75,748 字节）SHA-256 `55eecf86417dd04d19de17d022d5636af514d00b4bb9e908178af7e30d1eb546` 与 `SHA256SUMS.txt` 一致；`aapt2` 读到 versionCode 5 / versionName 1.2.1，`apksigner` v2 通过且证书指纹为 `5b68…`。已用 root `pm install -r` 把 Release 包覆盖安装到手机，数据/UID/Keeper 保持，仍为 fixed 165/165；并对正式 Release 包复测了一次最近任务划掉 → Keeper 拉起 → 通知“已核验 165 Hz” → 桌面。
- 候选 `versionName=1.2.1`、`versionCode=5`，正式发布密钥；候选 APK SHA-256 `8099d1dbb23d2d40c642e4d7d5d8a5c2e3d08587c5465b995f2c5c9f0e8b4bf5`（Release 重构建哈希见发布页）。本地完整门禁通过：18 个 JVM 测试（`CoreLogicTest` 15 + `RefreshOptionsTest` 3）0 失败；lint 0 error / 6 旧 warning。
- **Back 退出**：Activity 回桌面后进程仍在、前台服务与 Keeper 继续，通知“固定 165 Hz · 已核验 165 Hz”，SF active/policy=165/165。
- **最近任务划掉**：实际手势打开 Recents 上滑卡片，日志 `am_kill … due to SwipeUpClean`、任务消失；Keeper（PPID=1）存活，约 3.5 秒内新进程拉起，服务 `intent=…RESUME`、`isForeground=true`，通知“固定 165 Hz · 已核验 165 Hz”，policy 仍 165/165。全程没重新打开 App 或人工授权。
- **再息屏/亮屏**：上一步后在无 Activity 的锁屏界面唤醒（`showing=true`），700ms/3.7s 均为 active 165、policy 165/165，无 override。
- **停止并释放**：点击按钮 3 秒和 8 秒后：xPrefs 无 active 键、Keeper 进程无、无 RateService、active 60 + overridePolicy 灵活；8 秒没有复活。重新点 165 后新 Keeper、偏好、165/165 恢复。
- **系统强制停止**：`am force-stop` 后 4 秒和 8 秒：无 app PID、无 Keeper、`stopped=true`，偏好仍保留但不会自动重启；再开 App 才恢复 165/165。这说明 Keeper 没有无视真正的强制停止。
- **最终候选复测**：用 Context 派生 prefs 路径、清理 lint 后再安装，重测 Back 与 Recents 划掉并保持 165 成功。手机当前已退出到桌面，固定 165，服务+root Keeper 在运行。
- 本轮还确认了 1.2.0 的旧边界：正常 `kill -9`/重开 App 的恢复不是“退出仍保持”；MIUI 的 SwipeUpClean 不是普通 START_STICKY 能恢复的。并验证了 `am force-stop` 与 SwipeUpClean 的 `stopped=true` 可通过 exit-info description 区分。

### E. v1.2.0 真机与构建（2026-12-19）

完整记录见 [`evidence/2026-12-19-M332BF-v1.2.0.md`](evidence/2026-12-19-M332BF-v1.2.0.md)。要点：

- **正式发布与构建**：`versionName=1.2.0`、`versionCode=4`，提交 `e6ac42b` 的 tag `v1.2.0`；[Android CI run 50419631491](https://github.com/yingge-dev/xiaoying-tools/actions/runs/50419631491) 与 [Release signed APK run 50419834064](https://github.com/yingge-dev/xiaoying-tools/actions/runs/50419834064) 成功。GitHub Release 下载的 `XiaoyingTools-1.2.0.apk`（72,044 字节）SHA-256 `523e63eb32fdb8e006dfde6d727455f88a121dc574a7e31db42445c60852e267` 与 `SHA256SUMS.txt` 一致；`aapt2` 读到 versionCode 4 / versionName 1.2.0，`apksigner` v2 通过且证书指纹为 `5b68…`。本地验证用的构建哈希为 `6ee0402f00645ddf613a1b5ae68fb00cc3f45d318bbb57f68352a4bd1d9db736`（同一源码、同一正式密钥；构建元数据不同所以非同一文件）。本机已用 root 将正式 Release APK 覆盖安装到手机上，仍是 active/policy 165/165。本地 `:app:testDebugUnitTest :app:assembleDebug :app:lintDebug :app:assembleRelease` 通过；16 个 JVM 测试（`CoreLogicTest` 13、`RefreshOptionsTest` 3）0 失败，lint 0 error / 6 既有 warning。
- **旧→新安装**：旧 1.1（versionCode 2，旧 test 证书）先备份 44,195,840 字节 app data 到仓库外，再卸载、装新签名 1.2.0，恢复字体库与 `xPrefs.xml`、修正新 UID 属主。MIUI USB 安装报 `INSTALL_FAILED_USER_RESTRICTED`，通过 Root `pm install -r` 成功。
- **Root 迁移**：卸载重装后 UID 从 10279 变 10315，KernelSU 旧授权不继承，服务报 `Cannot run program "su": error=13` 并重试；所有者在 Root 管理器重新授权后，重开 App 即恢复 165/165。
- **UI**：自动检测到固定 60/120/144/165 与六组动态组合；顶部 `Android / 1.2.0`；底部卡片“刷新率说明”；点击固定 165 后 `activeLow=activeHigh=165` 写入。
- **锁屏/亮屏**：熄屏 3 秒时 `activeMode` 曾被厂商改为 120 Hz，但 policy 保持 `physical=[165,165]`、无 override、DebugEnhance=true；亮屏首个采样约 110 ms 已为 active 165/policy 165，且 `dumpsys window policy showing=true` 的锁屏界面也保持；激活前后服务保持前台。
- **省电**：模拟拔电（`dumpsys battery set ac/usb/wireless 0`）后 `cmd power set-mode 1`，系统显示 `Battery Saver is currently: ON`；165/165 保持。随后恢复 `set-mode 0` 和 `dumpsys battery reset`。
- **温控**：`cmd thermalservice override-status 3` 返回 Thermal Status 3（SEVERE），165/165 保持；`cmd thermalservice reset` 回 0。**模拟状态，不等同真实发烫**。
- **外部改档**：Root 直接 `service call SurfaceFlinger 1035 i32 0` 切到 60/60；服务约 1.36 秒自动恢复 165/165。
- **动态**：60–165 静止 3 秒为 60/60，触摸滑动后约 350 ms 到 165/165，静止 4 秒回 60/60。
- **停止/恢复/强杀**：停止并释放清掉 active prefs 并退出固定（到灵活模式/60Hz）；重新选 165 恢复。`kill -9` 应用进程后等 15 秒 MIUI 没自动重启，但 active prefs 保留，重开 App 自动恢复服务与 165/165。**没有设备重启测试和长时间全生命周期压力测试**。
- 修复过程中还发现：旧候选把“息屏 activeMode 暂时读 120”误判为失败而 `retry→release()`，留下 override；已拆成 `policyConfirmed`（policy 必须固定）与 `confirmed`（交互时还要求 active==目标）并用真机复测通过。

### F. v1.1.x 仓库/发布证据（保留）

- 原始 APK 与交接 zip 内 `artifacts/XiaoyingTools-1.1-local-test.apk` 相同，SHA-256 `33f3cb893c7ebcb9f2e0019d9adbf76a2e84dc5f9538e8b4079e2f9585a49ae1`；旧 test 证书 `CN=Xiaoying Local Test`，私钥未提供。1.1.1 起不能与旧 1.1 测试包互相覆盖。
- v1.1.1 正式 Release：<https://github.com/yingge-dev/xiaoying-tools/releases/tag/v1.1.1>，tag `v1.1.1` 指向提交 `a3ffcc4`；Release run 50416069708 成功；APK SHA-256 `fa14fa4b0198048b1e8eb7c05162cc99b7b01bd938e90608200ff1674f761ef9`；`apksigner` 通过，证书同上 `CN=Yingge, O=Xiaoying Tools, C=CN` / `5b68…`。
- Android CI 在 `a3ffcc4`（run 50415879126）和其后的文档提交（run 50416332989）通过；首次远端 CI 暴露 `setup-android@v3` 的 `sdkmanager tools` 失败，升级 `@v4` 及主要 actions 后稳定。
- v1.1 初始仓库整理：本地 `:app:testDebugUnitTest :app:assembleDebug :app:lintDebug` 通过；原交接 zip 的 SHA-256 `559b3a5b83bbccb24e1948aa4819cdc80d899011ae50839a0393beadcebf3734`；初始 ZIP 无 `.git`、私钥或用户数据。

### G. 上轮交接的历史实机证据（没有在本轮重跑）

- 目标机仅写 Settings 上限 165 时实际交互仍被限制 120；`service call SurfaceFlinger 1035 i32 <SF_MODE_ID>` 历史切四档成功；`refresh-range-evidence.txt` 六组范围均下限→滑动峰值上限→静止下限通过。
- APK 1.0/1.1 曾安装启动、1.1 DEX 曾核对；这些都是上一轮陈述，本轮只复核原包哈希/签名及新版本的真机行为。
- 原记录：最终 APK 后台长时间、游戏例外、视频应用覆盖以及字体替换/恢复未完整验收。1.2.0 的固定档+锁屏/省电/热覆盖只完成上述 A 节范围，不能替代全部验收。

## 已知风险与不要误判

- 息屏时 `activeMode` 可能被厂商显示为 120 Hz，而 policy 仍固定 165；不要把静息状态下单个 active 字段当成“未生效”。亮屏可交互时必须以 activeMode + physical 范围双重核对。
- “固定档在省电/热状态不自动取消”是按用户明确要求实现；这不会关闭 SoC 硬件温控，也不能防止真实过热。长时间 165 Hz 可能增加耗电与发热，UI 已保留提示。模拟 thermal override 不等于真实发热测试。
- 其他机型/系统仍属未验证：没有白名单不代表所有 OEM 都保留 1035/1036；失败时 UI 会持续重试并显示原因。不要把“自动探测”宣称为通用兼容。
- 1.2.1 之前/若 Keeper 被 root 管理器或用户杀掉：仍只是“选择还在，重开 App 恢复”；不能宣称任何进程死亡都能自动复活。Boot 后没有自动恢复（无 BootReceiver、Keeper 不跨重启）；`START_STICKY` 仍只是系统愿意重启时的兜底。
- Keeper 是 root 权限常驻轮询（每秒一次）并调用 `am start-foreground-service`；会增加少量耗电。它按 `SwipeUpClean` 的 exit-info description 区分系统正常强制停止；其他 OEM 的 recents 清理 reason/描述不同，不能假定。没有验证设置里“强制停止”按钮（本轮用 `am force-stop`）和重启后行为。
- “从最近任务划掉 + 立刻锁屏”在 1.2.2 仍有过渡风险（短时 active=120/policy 0–120，或解锁后才恢复）；Keeper 可在稍后重新锁定。若要保持，用户应在 App 内右滑/返回/点「隐藏到后台」，不要划最近任务。`finishAndRemoveTask()` 后任务不在最近任务里，不会被误划。
- 字体路径、字体写入、下载哈希仍限定 M332BF；`Fonts.covers` 只是小样本。不要把刷新率跨机型能力扩大到字体。
- 字体“应用前备份”保存的是**第一次手动应用之前的主题字体**；测试机同一时期是 Porsche（用户以前手动设过），不是出厂原字体。应用前备份不会被覆盖。`恢复应用前备份` 本次没有实际操作；重启后的全局字形也没有逐应用验收。不要把文件哈希替换成功写成所有 App 已切换字体。
- 1.3.1 的字体重载走「立即生效（软重启界面）…」按钮：确认框说明黑屏/所有 App 关闭/重新解锁，然后 `Root.run("setprop ctl.restart zygote")`。`BootReceiver` 在 `BOOT_COMPLETED` 且 active prefs 有效时 `startForegroundService(RateService.RESUME)`；解锁后才收到普通广播。软重启前 Keeper 会被清掉，BootReceiver 起服务后由 begin 重新建立。UI 按钮、硬重启的 BOOT_COMPLETED 路径都还没完整实测；不要自动触发软重启。
- OnlineFonts 的 HarmonyOS 字体源依赖 GitHub raw，当前网络下 8 MB 下载约一分钟；下载无断点续传，哈希不匹配会被 `Fonts.save` 拒绝。“保时捷超粗体”因没有可核实的免费再分发许可不上线；本地已有的 Porsche 字体仍能预览/手动应用。不要往在线列表塞第三方搬运文件。
- 动态雪花是自绘 30fps 左右动画（33ms 重绘），没有测长期耗电、持续帧率或低端机表现；Activity 暂停时已停止。玻璃是半透明绘层+顶部光泽，**不是**真实背景模糊。
- 顶部数字仍是 framework `Display.Mode` 每 450 ms 读取；`核验读数` 是 SF 快照，可能瞬时不一致。动态/固定状态消息在息屏时写“息屏保持”，交互后写“已核验”。
- `onDestroy` 不清理 active prefs；显式停止才清。`queue` 静态与 `request` 版本号仍是并发边界，已加空 Intent 恢复和失败重试，但未做全生命周期压力测试；不要凭猜重写。

## 设备状态与本地材料（本轮测试结束时）

- 手机已安装 `cn.xiaoying.tools` 1.3.3 **正式 Release**（versionCode 10，root `pm install -r` 覆盖；数据、UID、Root 授权保持）。**系统主题字体保持 Porsche（hash 49c8…），应用前备份同样为 49c8…；字体页预览为 Porsche-Sans-Ultra.ttf 并显示“已应用”。** 电话 App 闪退已修：`/data/system/theme/fonts` 权限从 0771 改为 0755，com.android.contacts PID 17112 存活并可打开首次引导弹窗。刷新率 fixed 165/165，服务/Keeper 正常。本地字库 6 个标签，超粗黑体 OTF 被拦截。
- 1.2.1 前临时测试过系统设置 `min_refresh_rate/peak_refresh_rate/is_smart_fps/miui_refresh_rate/user_refresh_rate` 全设 165：初次仍 active60，息屏/亮屏后变 120，说明原生设置不足以保持；已把 5 个设置恢复为原值（min 60.0、peak 165.0、smart 1、miui 120、user 120），未留在设备上。
- 本轮安装迁移前 app data 备份在仓库外 `E:\deepseek\_toolchains\xiaoying\phone-backup-pre-1.2.0-appdata.tar`（含字体库/偏好，**不要提交**）；恢复时新 UID 为 10315。旧测试包仍保存在 `artifacts/`，未重写。
- 正式密钥备份在仓库外 `C:\Users\Colorful\Documents\xiaoying-tools-signing`（`.p12`、明文 password 文件、PEM、README；目录仅用户/系统/管理员 ACL）。**所有者还未确认已把备份复制到离线介质；请继续提醒。** 不要读进输出、不要复制到仓库或聊天。
- 工作目录 `E:\deepseek\小颖工具` 的 Git 本地配置含 `http.curloptResolve` 以绕过本网络到 github.com 的 DNS 不通；若 IP 变化，用 `git -c http.curloptResolve=github.com:443:<可用IP> ...`。

## 建议下一步

1. 在其他系统/手机上按 `TESTING.md` 只读采集并反馈模式 dump；如果 OEM 不保留 1035/1036，再评估标准 `cmd display`/Settings 的兜底适配层（目前未实现，也不宣称可用）。
2. 继续原有 P0：真实耗时热压力、字体事务、长时间服务/快速切换压力测试。不要把本轮的模拟省电/热状态写成真实极限条件已通过。
