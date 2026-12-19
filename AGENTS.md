# 小颖工具：所有 AI / 开发者的共同约定

本文件是跨工具的唯一规则入口。DeepSeek Harness、Codex、Claude Code、Gemini CLI、Cursor、GitHub Copilot 等都应先读这里；工具专用文件只负责指向本文件。

## 接手前必须做

1. 依次阅读 [`README.md`](README.md)、[`docs/HANDOFF.md`](docs/HANDOFF.md)、[`docs/ROADMAP.md`](docs/ROADMAP.md) 和 [`docs/TESTING.md`](docs/TESTING.md)；按任务再读相关源码与文档。
2. 检查 `git status`、最近几次提交和当前分支；不要覆盖他人未提交的改动。
3. 明确区分三种信息：**本轮已验证**、**上一轮留下的历史证据**、**尚未验收的推测**。只能按证据等级陈述，不得把“构建通过”说成“手机实测通过”。
4. 范围不明确时，先说明你理解的目标、要改的文件和验证方法；选择 `docs/ROADMAP.md` 中一项可交付的小任务，不要顺手重写整个应用。

## 不能破坏的产品行为

- 应用名「小颖工具」，中文界面，底部 Dock 从 1.4.0 起是「刷新率」「文件管理」「终端」「字体」四个独立页面，不能挤成一页；文件管理/终端各自全高、终端不得嵌回文件页。
- 保留玻璃视觉、按压回弹与短暂流光反馈。当前只是视觉玻璃效果，没有实时背景模糊。
- 刷新率档位从当前设备的显示模式自动读取；M332BF 上固定档为 60 / 120 / 144 / 165 Hz，动态组合为 60–120、60–144、60–165、120–144、120–165、144–165 Hz。不要把某个机型的档位重新写死。
- 动态模式是 APK 前台服务根据交互时间主动切档，不是改硬件 LTPO，也不能在说明里这样宣传。
- 固定档启用后，锁屏、息屏、亮屏、省电模式和热状态**不得自动取消、暂停或释放**；系统在息屏时临时显示低 activeMode 但 policy 仍固定时，不得误判失败。只有前台例外、显式“停止并释放”或权限/接口真失败才走释放/重试。
- **退出 App 后固定档仍要保持**：按 Back 回到桌面、从最近任务划掉 App（MIUI 可能发 `SwipeUpClean` 杀整个进程并设 `stopped=true`）都不能让设置失效；不能把“重新打开 App 后恢复”当成满足要求。1.2.1 用 root Keeper 在 App 进程死亡后拉起服务，但真正的系统强制停止、清除数据、卸载与“停止并释放”必须尊重；不要把 `stopped=true` 一概当成 SwipeUpClean 重启。
- **1.2.2 的推荐保持入口**：App 内右滑返回（系统返回手势）、按返回键或点「隐藏到后台」必须只 `finishAndRemoveTask()` 隐藏界面并移出最近任务，**不得停止** FGS/Engine/Keeper；通知栏必须有「打开小颖工具」action 且点正文可重建/回到 `MainActivity`。从最近任务划掉 App 仍可能触发 MIUI 杀进程及短暂回落，不能把它宣传为稳定入口。不要用 `SCREEN_ON` 广播强制 invalidate 来“修复”，会引入额外的模式切换区间（已撤回）。
- 刷新率交互已改为运行时解析 SurfaceFlinger 模式，目标是自动适配保留标准固定模式接口的 Root Android；仅 M332BF / Android 17 已实机验证，其他品牌不能默认声称通过。字体仍只适配 M332BF / 当前 HyperOS 主题字体路径。
- 字体优先 TTF / OTF / TTC 首字面；应用前备份，保持“仅首次备份不被覆盖”，支持恢复。不要把局部字形抽查说成完整字库覆盖。
- **字体必须手动应用**：选择/导入/下载字体只能保存到本地字库并切换预览，**不得自动调用 `Fonts.change`**；必须点「应用当前预览字体…」并再次确认。界面应区分“已应用/仅预览”，备份文案叫“应用前备份（不一定等于出厂字体）”。在线字体只能加许可明确且固定 SHA-256 的源；HarmonyOS Sans 需要保留版权/许可声明且不得修改字体；不要加入许可不明的“保时捷超粗体”或第三方搬运字体。
- 1.3.0 的视觉是薄纱玻璃 + 动态六角雪花（不是圆点粒子，也不是真实背景模糊）；保持文字可读、滚动跟手、动画在 Activity 暂停时停止。不要把雪花改回纯圆点，也不要因为换视觉改动刷新率/服务逻辑。
- 1.3.1 的「立即生效（软重启界面）…」是重量级操作，必须二次确认并说明会黑屏、关闭所有 App、需重新解锁；不得自动触发。它执行 `setprop ctl.restart zygote`，不是整机重启。`BootReceiver` 在 BOOT_COMPLETED 且有 activeLow/High 时以 RESUME 启动 RateService，确保软重启/重启后固定刷新率与 Keeper 恢复；不要破坏这个恢复路径。全局正文用超粗/Black 字重要提示可能过重；不要把它写成“字体坏了”。
- **1.3.2 字体排版安全**：只有 TrueType（glyf）字体可写入系统主题；OTF/CFF、非 glyf、斜体/倾斜、hhea 异常行高度量（ascender>1.05em、|descender|>0.42em、lineGap>0.3em）只能预览。不得删除 `Fonts.themeBlocker` 或在 `ready=false` 时允许 `Fonts.change`。不要重新加入 NotoSansCJKsc-Black.otf（已在实机导致错位/大块空白）；在线源只有 4 个 TTF。若字体事故，优先「恢复应用前备份」。
- **1.3.3 电话闪退根因**：com.android.contacts 的 `FontUtil.b` 会直接对 `/data/system/theme/fonts/` 的 `File.list()` 做 `array-length`；目录必须可读（当前修为 0755，原来 0771 导致 NPE）。不要删掉 `Fonts.change` 里写入/恢复后的 `chmod 0755 /data/system/theme/fonts`，也不要重置成 771。MimosaFramework 是 NeoHyper 的 hook 模块；当前无证据与 contacts/字体闪退有关。
- **1.4.0 文件/终端**：Dock 顺序是刷新率、文件管理、终端、字体，文件与终端各自独立全高页，不要合回一页或压成小窗。文件管理左栏固定内部存储、右栏有 Root 显示根、无 Root 时两栏都是内部存储；不要重新加“整页切换根目录”的 button。终端有 Root 时脚本扫描要覆盖整个 `/`（排除 proc/sys/dev，限深度/数量）+ 内部存储 + 私有 `files/scripts`；无 Root 只能内部存储。`＋ 添加 .sh 脚本` 含文件导入（<=2MB）和新建私有脚本。停止长命令应显示 `[已停止]` 不是错误。终端/文件操作不得影响刷新率、字体与电话。
- “停止并释放”可能仍留下灵活模式；完整恢复厂商原策略可能需手动重启。不能把 `release()` 返回成功当成恢复出厂策略。

## 真机与安全边界

- 纯源码、构建或文档改动不得自动改动真实手机的刷新率、Root 设置或主题字体。
- 任何会写设备状态的操作必须先得到用户明确同意；先读代码、保留原始状态、记录恢复方法。不要拿用户现有字体做无关测试。
- 不把 Settings 上限、`cmd display` 首选模式、`Parcel(NULL)` 单独当作实际生效证据。刷新率要看 SurfaceFlinger 的 activeMode / physical 范围并记录时间点。
- 息屏时厂商可能把 activeMode 临时降为 120 Hz，而固定 policy 仍是目标；验证亮屏体验要在唤醒后取样并记录 keyguard/active/policy。不要把只读 `dumpsys` 的单个字段当全部结论。
- `tools/device-tests/Probe.java` 会主动切档并注入滑动，不是普通单元测试。只允许在用户知情、设备处于允许的页面时由人执行。
- 不要声称验证过没有实际观察到的设备、系统版本或结果。证据不足就写“未验证”及缺口。

## 不得提交

- 签名密钥（`.jks` / `.keystore` 等）、密码、token、`.env`、本机 `local.properties`。
- 应用私有数据、用户主题字体、下载的字体二进制、反编译系统包或工具链。
- 安装包、构建目录和日志默认不入库；只有 `artifacts/` 中带出处与校验和的历史测试包属于受控例外。

## 最低完成标准

在仓库根目录运行（GitHub Actions 用 Linux 命令；Windows 用 `gradlew.bat`）：

```sh
./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug :app:lintDebug
```

- 单元测试只覆盖纯 JVM 解析/辅助逻辑，不代表 Android 服务或刷新率已经验证。至少跑通上条命令；若工具或依赖变化，以新的验证结果为准。
- 如果 Windows 检出路径含中文，`assembleDebug` / `lintDebug` 可用，但测试工作进程可能报 `ClassNotFoundException`；把项目放在纯 ASCII 路径，或用指向同一目录的 ASCII junction 后重跑，不能把失败归咎于测试本身。
- 改了刷新率、服务、Root 或字体路径时，必须更新 [`docs/TESTING.md`](docs/TESTING.md) 的实机检查项，写明设备、系统、APK SHA-256、步骤、观察结果和未覆盖项。没有真机证据就明确标成待验收。
- 行为或验证状态变化时，同步更新 `README.md`、`docs/HANDOFF.md`、`docs/ROADMAP.md`；发布时更新 `CHANGELOG.md` 和版本号（`versionName` 与 `versionCode` 同步递增）。
- 提交前检查 `git diff --check` 与 `git diff --cached`；不要带入密钥、日志、构建产物或无关格式化。未经人类明确要求，不 force-push、不改写共享历史、不直接打发布标签。

## 交接格式

结束一次工作时，用简短中文说明：改了什么、运行了哪些检查及结果、仍未经真机验证的风险、建议下一步。若无法完成，保留可复现的命令和失败信息，不要只写“已优化”。
