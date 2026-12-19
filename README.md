# 小颖工具 / Xiaoying Tools

[![Android CI](https://github.com/yingge-dev/xiaoying-tools/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/yingge-dev/xiaoying-tools/actions/workflows/ci.yml)
[![MIT License](https://img.shields.io/badge/license-MIT-2ea44f.svg)](LICENSE)

面向 Android 的 Root 工具：自动探测本机刷新率并按需固定或随触摸升降，备份、替换和恢复系统主题字体，并提供双栏文件管理与 `.sh` 脚本终端。刷新率已在 Xiaomi M332BF / Android 17 上实测；字体目前仍只适配 M332BF / HyperOS 的主题字体通道。原生 Java Android 应用，无第三方运行时库，底部 Dock 分为「刷新率」「文件管理」「终端」「字体」四页。

> [!IMPORTANT]
> 当前版本为 **1.4.1（versionCode 12）**。刷新率档位从当前设备实时读取，但跨品牌/SurfaceFlinger 兼容性仍未逐机验证；字体仍限定 M332BF / HyperOS。标准 Gradle 构建通过不等于全部真机行为已经验收；请先读[当前状态](#当前状态)。

## 当前状态

| 范围 | 已知状态 |
| --- | --- |
| 源码与构建 | 标准 Gradle Wrapper 构建、19 个纯 JVM 单元测试（解析、策略判断、刷新率选项、Keeper 边界、在线字体源校验）与 Android lint 通过；提交 `db82128` 的 [Android CI 50441260691](https://github.com/yingge-dev/xiaoying-tools/actions/runs/50441260691) 成功。 |
| 正式发布 | [v1.4.1 正式签名版](https://github.com/yingge-dev/xiaoying-tools/releases/tag/v1.4.1) 已发布，[Release 工作流 50441413643](https://github.com/yingge-dev/xiaoying-tools/actions/runs/50441413643) 成功；APK 的版本、签名证书与 SHA-256 已下载核对，并已安装到手机。 |
| 刷新率引擎 | 四个固定档、六组动态范围在目标机上有历史 `Engine` 探针实测记录，见 [`docs/refresh-range-evidence.txt`](docs/refresh-range-evidence.txt)。 |
| 固定档保持 | 1.2.0 验证了息屏/亮屏、锁屏、模拟省电 ON、模拟 SEVERE 热状态和外部改档自愈；1.2.1 增加 Keeper，可从最近任务划掉后自动拉起服务；1.2.2 新增 **右滑/返回隐藏到后台（移出最近任务，不杀进程）后锁屏 3 秒，亮屏首个采样约 140 ms 仍 fixed 165/165**；点通知栏回 App。详见[1.2.2 记录](docs/evidence/2026-12-19-M332BF-v1.2.2-hide-to-background.md)。 |
| 前台服务 | 1.2.1 增加 root shell Keeper。1.2.2 起，**右滑返回或点「隐藏到后台」会把界面隐藏到后台并移出最近任务，刷新率继续；通知栏的「打开小颖工具」或点通知正文可回来**。如果从最近任务划掉 App，MIUI 仍会杀进程，Keeper 自动恢复不能保证锁屏瞬间完全无感；请使用隐藏入口。长时间运行、快速切档、游戏/手动例外、通知权限拒绝等仍需更完整实机回归。 |
| 字体 | 选择只切换预览，必须点「应用当前预览字体…」并确认才写入系统；OTF/CFF、斜体、异常行高度量字体只能预览；移除「超粗黑体」OTF 源，保留 4 个 TTF 源。**1.3.3 修复电话 App 闪退：写入/恢复后把 `/data/system/theme/fonts` 设为 0755，解决 contacts 无法列目录的 NPE。** 1.3.1 有软重启与 BootReceiver。详见[1.3.3 记录](docs/evidence/2026-12-19-M332BF-v1.3.3-dialer-font-permission.md)。 |
| 恢复 | SurfaceFlinger 的 `DebugEnhance` 标记可能残留；“停止”不保证等于恢复出厂策略，彻底恢复可能需手动重启。 |

完整证据分层与已知风险见 [`docs/HANDOFF.md`](docs/HANDOFF.md)，待办见 [`docs/ROADMAP.md`](docs/ROADMAP.md)。

## 功能

- 自动读取当前显示器和当前分辨率支持的刷新率档位；M332BF 上为固定 60、120、144、165 Hz 与六组动态组合。
- 动态组合由本机实际支持的档位两两生成（60–120、60–144、60–165、120–144、120–165、144–165 Hz 是 M332BF 的结果）。
- APK 前台服务按交互时间切换（约 2.2 秒无操作回落），支持已识别游戏及用户手动添加的应用例外。
- **退出 App 仍保持**：返回键退出、从最近任务划掉 App 后，Root 守护进程会保住刷新率；只有点“停止并释放”或系统“强制停止”才停止。1.3.1 起有 BootReceiver：重启/软重启并解锁后会按已保存档位自动恢复服务。
- **右滑隐藏到后台**：在刷新率页从屏幕边缘右滑（系统返回手势）或点「隐藏到后台」，界面会移出最近任务但前台服务不停止；通知栏「打开小颖工具」或点通知正文可回到 App。这个入口不会触发 MIUI 的进程清理，锁屏再亮屏仍保持固定档。
- 锁屏、息屏、省电模式和热状态不再自动释放固定档位；外部改档会自动恢复。前台例外仍会让出强制切档，退出后自动恢复；通知栏提供“停止并释放”。
- 导入 TTF / OTF / TTC（含 OTC 首字面）、本地字体库保存并可随时切换预览；选字体只预览，应用前必须明确确认。**能写入系统主题的只有 TrueType（glyf）字体；OTF/CFF、斜体或行高度量异常者仅预览**，避免错位/空白。
- 在线下载 Noto Sans SC / Noto Serif SC / 鸿蒙粗体 / 鸿蒙特粗，并校验固定 SHA-256。
- 首次应用前备份当前主题字体并支持恢复；备份是“应用前”主题字体，不保证等于出厂字体；首次备份不会被后续应用覆盖。
- 「立即生效（软重启界面）…」：确认后执行 `setprop ctl.restart zygote` 重载系统与所有 App（黑屏几秒、需重新解锁，不关电源）；系统恢复并解锁后 BootReceiver 自动恢复已保存的固定刷新率/服务/Keeper。
- 在线字体：Noto Sans SC（黑体）、Noto Serif SC（宋体）、鸿蒙粗体、鸿蒙特粗。不提供无明确再分发许可的保时捷相关字体在线下载。
- 中文 Dock（v1.4.0 起四页：刷新率、文件管理、终端、字体）、玻璃拟态薄纱卡片、动态六角雪花背景、按钮回弹与短暂流光反馈。
- **v1.4.0 文件/终端**：底部四页 Dock 为「刷新率｜文件管理｜终端｜字体」。文件管理是全屏双栏：左栏固定内部存储，有 Root 时右栏根目录，无 Root 时右栏也内部存储；可进入目录/上级/切换栏/刷新。终端独立一页，可选 `.sh` 执行、实时看输出、停止、清屏和输入命令；Root 时脚本扫描整个根目录，支持「＋ 添加 .sh 脚本…」导入或新建。详见[1.4.0 记录](docs/evidence/2026-12-19-M332BF-v1.4.0-file-terminal.md)。
- **v1.4.1**：`从文件管理选择…` 可把右栏定位 `/data/adb`，点 `.sh` →「设为当前脚本」/「运行」；测试脚本改名为 `扫描脚本.sh` 并排在扫描列表首位；刷新率页改名为「按应用暂停切档」「选择应用…」等直白文案。详见[1.4.1 记录](docs/evidence/2026-12-19-M332BF-v1.4.1-file-terminal-tweaks.md)。

动态模式是 **APK 前台服务按触摸交互主动切换**，不是更改面板的 LTPO 硬件能力。v1.2.1 为抵抗小米的最近任务清理增加了 root shell 守护进程 `Keeper`（位于 `/data/local/tmp/xy-keep`，每秒轮询，会增加少量耗电）；这不是 Magisk 模块，也不随开机启动。锁屏、省电或发热时不自动取消固定档位；固定高刷仍会增加耗电和发热。v1.3.0 界面使用半透明薄纱玻璃卡片和会动的六角雪花背景；仍是绘制效果，不是真实的背景模糊。

## 安装包与签名

- **正式签名版（推荐）：** [XiaoyingTools-1.4.1.apk](https://github.com/yingge-dev/xiaoying-tools/releases/download/v1.4.1/XiaoyingTools-1.4.1.apk) · [SHA256SUMS.txt](https://github.com/yingge-dev/xiaoying-tools/releases/download/v1.4.1/SHA256SUMS.txt) · [Release 页面](https://github.com/yingge-dev/xiaoying-tools/releases/tag/v1.4.1)。APK SHA-256：`38b05f89ff14406fc1d15b17de6c5d0eb19da77ff23d6d865ad2c577a5aeb0df`；签名证书：`CN=Yingge, O=Xiaoying Tools, C=CN`，证书 SHA-256：`5b68eafd2e137f9887c11dbed7d51e25e75dbab213ba6a14724b6ae108b20a21`。这是以后覆盖更新必须保持的正式签名线，`versionName=1.4.1`、`versionCode=12`。从 `v1.4.0 / v1.3.3 / v1.3.2 / v1.3.1 / v1.3.0 / v1.2.2 / v1.2.1 / v1.2.0` 可直接升级。
- [`artifacts/XiaoyingTools-1.1-local-test.apk`](artifacts/XiaoyingTools-1.1-local-test.apk) 是上一轮留下的本机测试原包，未在本轮重写。SHA-256：`33f3cb893c7ebcb9f2e0019d9adbf76a2e84dc5f9538e8b4079e2f9585a49ae1`；可用 [`artifacts/SHA256SUMS`](artifacts/SHA256SUMS) 核验。
- 原测试包使用一枚临时本机证书（`CN=Xiaoying Local Test`），**对应私钥没有随交接提供**。它、CI 的 debug APK 与正式 1.1.1 的证书都不同，彼此不能覆盖安装。
- 若要从原测试包切到其他签名版本：先**恢复已更换的主题字体**，保存需要的文件，再卸载旧测试包并全新安装。debug APK 只用于测试；长期更新必须使用固定的 release 签名，见 [`docs/RELEASING.md`](docs/RELEASING.md)。

## 用任意 AI 继续开发

先让 AI 阅读 [`AGENTS.md`](AGENTS.md)、[`docs/HANDOFF.md`](docs/HANDOFF.md)、[`docs/ROADMAP.md`](docs/ROADMAP.md) 和 [`docs/TESTING.md`](docs/TESTING.md)。这些入口已覆盖常见工具：

| 工具 | 自动/首先读取的入口 |
| --- | --- |
| DeepSeek Harness、Codex 等 | [`AGENTS.md`](AGENTS.md) |
| Claude Code | [`CLAUDE.md`](CLAUDE.md) → `AGENTS.md` |
| Gemini CLI | [`GEMINI.md`](GEMINI.md) → `AGENTS.md` |
| GitHub Copilot | [`.github/copilot-instructions.md`](.github/copilot-instructions.md) → `AGENTS.md` |
| Cursor | [`.cursor/rules/xiaoying-tools.mdc`](.cursor/rules/xiaoying-tools.mdc) → `AGENTS.md` |

可以直接把下面这段发给新的 AI（也可以换掉最后一句，指定一个任务）：

```text
请接手维护「小颖工具」。先完整阅读 AGENTS.md、README.md、docs/HANDOFF.md、docs/ROADMAP.md 和 docs/TESTING.md，再检查 git status 与最近提交。请先概述：当前哪些已实测、哪些未验收、下一步最值得做什么；然后从 docs/ROADMAP.md 选一个小任务完成。不要自动修改真实手机的刷新率、Root 或主题字体，也不要把构建成功当作实机验证成功。完成后运行文档规定的测试并如实汇报。
```

[`docs/AI-WORKFLOW.md`](docs/AI-WORKFLOW.md) 提供更完整的提示词、工作循环和交接模板。人类贡献者请读 [`CONTRIBUTING.md`](CONTRIBUTING.md)。

## 本地构建

需要 JDK 17、Android SDK 35。仓库自带 Gradle 8.9 Wrapper，无需预装 Gradle；依赖版本和 SHA-256 已固定。

```sh
# Linux / macOS（确保 JAVA_HOME、ANDROID_HOME 指向 JDK 17 与 Android SDK）
./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug :app:lintDebug
```

```powershell
# Windows PowerShell
.\gradlew.bat --no-daemon :app:testDebugUnitTest :app:assembleDebug :app:lintDebug
```

产物为 `app/build/outputs/apk/debug/app-debug.apk`。GitHub Actions 的 `Android CI` 会运行同一条验证命令，并上传 14 天有效的 debug APK、校验和、测试与 lint 报告。

> **Windows 中文路径提示**：项目已启用 `android.overridePathCheck=true`，可在中文路径下编译和 lint；但本机实测中，测试工作进程从中文路径加载测试类会报 `ClassNotFoundException`。请在纯 ASCII 路径（或指向同一目录的 ASCII junction）中运行单元测试，详见 [`docs/BUILD.md`](docs/BUILD.md)。

环境、常见问题、签名构建见 [`docs/BUILD.md`](docs/BUILD.md)；真机验收步骤见 [`docs/TESTING.md`](docs/TESTING.md)。

## 项目结构

| 路径 | 作用 |
| --- | --- |
| [`app/src/main/java/cn/xiaoying/tools/MainActivity.java`](app/src/main/java/cn/xiaoying/tools/MainActivity.java) | 双页界面、档位选择、例外、下载与字体预览 |
| [`app/src/main/java/cn/xiaoying/tools/RateService.java`](app/src/main/java/cn/xiaoying/tools/RateService.java) | 前台服务、档位持久化、自动恢复/重试与通知 |
| [`app/src/main/java/cn/xiaoying/tools/Keeper.java`](app/src/main/java/cn/xiaoying/tools/Keeper.java) | Root 侧轮询守护：退出/被划掉后按保存选择重启前台服务，尊重停止与系统强制停止 |
| [`app/src/main/java/cn/xiaoying/tools/Engine.java`](app/src/main/java/cn/xiaoying/tools/Engine.java) | Root shell、SurfaceFlinger 模式解析、切档、核验与释放 |
| [`app/src/main/java/cn/xiaoying/tools/Fonts.java`](app/src/main/java/cn/xiaoying/tools/Fonts.java) | 字体校验、本地保存、备份、替换与恢复 |
| [`app/src/main/java/cn/xiaoying/tools/OnlineFonts.java`](app/src/main/java/cn/xiaoying/tools/OnlineFonts.java) | 5 个在线字体源、显示名、HTTPS URL 与固定 SHA-256 |
| [`app/src/main/java/cn/xiaoying/tools/Root.java`](app/src/main/java/cn/xiaoying/tools/Root.java) | 一次性 Root 命令与超时 |
| [`app/src/main/java/cn/xiaoying/tools/Glass.java`](app/src/main/java/cn/xiaoying/tools/Glass.java) | 薄纱玻璃卡片、动态六角雪花背景、按钮回弹和流光绘制 |
| [`app/src/test/java/cn/xiaoying/tools/CoreLogicTest.java`](app/src/test/java/cn/xiaoying/tools/CoreLogicTest.java) | 纯 JVM 的解析、策略识别、引用、键名和 Keeper 边界测试 |
| [`app/src/test/java/cn/xiaoying/tools/RefreshOptionsTest.java`](app/src/test/java/cn/xiaoying/tools/RefreshOptionsTest.java) | 按设备刷新率列表生成固定/动态档位的测试 |
| [`tools/device-tests/Probe.java`](tools/device-tests/Probe.java) | 历史的主动实机探针，不在 APK 内，不是单元测试 |
| [`docs/`](docs/) | 交接、路线图、构建、测试、发布、来源与证据 |
| [`artifacts/`](artifacts/) | 1.1 本机测试原包及 SHA-256 |

## 发布与版本

- 当前正式版本为 [`v1.4.1`](https://github.com/yingge-dev/xiaoying-tools/releases/tag/v1.4.1)，由固定发布密钥签名并已通过 Release 工作流验签；从 v1.4.0 / v1.3.3 / v1.3.2 / v1.3.1 / v1.3.0 / v1.2.2 / v1.2.1 / v1.2.0 / v1.1.1 正式版可直接升级。后续正式版必须沿用该签名线并递增 `versionCode`。
- 推送 `main` 或 PR 时运行 `Android CI`，只产出临时 debug 包。
- 推送形如 `v1.2` 的标签（必须等于 `v` + `versionName`）会运行 `Release signed APK`，使用四个已配置的仓库 Secrets 构建、验签并创建 GitHub Release。
- 签名密钥不进仓库。密钥生成、备份、GitHub Secrets、版本号和回滚步骤见 [`docs/RELEASING.md`](docs/RELEASING.md)。

## 许可证与资料

项目源码采用 [MIT License](LICENSE)，Copyright (c) 2026 yingge-dev。第三方参考资料、字体来源及其自身许可证见 [`docs/SOURCES.md`](docs/SOURCES.md)；Google Fonts 字体在用户下载时从上游获取，不包含在本仓库的 MIT 授权范围内。仓库不含字体二进制、签名私钥、用户字体、私有应用数据或反编译系统包。
