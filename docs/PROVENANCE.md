# 来源、快照与证据

## 原始交接材料

用户于 2026-12-19 提供：

| 材料 | 文件名（用户下载目录） | SHA-256 |
| --- | --- | --- |
| 已构建 APK | `小颖工具-1.1.apk` | `33f3cb893c7ebcb9f2e0019d9adbf76a2e84dc5f9538e8b4079e2f9585a49ae1` |
| 源码与 AI 交接 zip | `小颖工具-源码与AI交接(5).zip` | `559b3a5b83bbccb24e1948aa4819cdc80d899011ae50839a0393beadcebf3734` |

zip 解出的根目录为 `xiaoying-tools/`，共 25 个文件和目录条目；没有 `.git` 历史。zip 内 `artifacts/XiaoyingTools-1.1-local-test.apk` 与用户单独提供的 APK 字节完全一致。本仓库以该 zip 的源码与交接资料为初始快照，保留了根目录结构和 `artifacts/` 原包。

原始材料**没有**提供：

- 原 APK 的签名私钥或密码；
- Git 历史、issue、PR；
- 用户字体、主题文件、应用数据；
- 完整实机验收记录（仅有 `refresh-range-evidence.txt` 的引擎探针输出等文字）。

## 初始快照之后的仓库整理

- 新增标准 Gradle Wrapper（8.9，带发行包 SHA-256）、Android 构建验证、JUnit 4 测试、lint 常量修复。
- 用 Google Java Format 1.28.0 对 7 个 Java 文件做纯格式化；不改变算法、命令和资源。5 个数字常量替换为等值 Android 符号常量（`Typeface.NORMAL`、`LinearLayout.VERTICAL/HORIZONTAL`、`PackageManager.PERMISSION_GRANTED`）。
- 补齐 CI、签名 Release 工作流、Dependabot、PR/issue 模板、跨 AI 入口、交接/路线图/测试/发布文档。
- 没有修改原测试 APK、原探针输出 `refresh-range-evidence.txt`、应用图标、布局逻辑、刷新率切换算法或字体写入事务。

## v1.2.0 的本轮改动与证据

- 刷新率服务改为持久保持：选择写入 `activeLow/activeHigh`；锁屏/息屏、省电、热状态不再自动释放；外部改档自动恢复；错误带退避重试；启动时按保存的选择恢复。
- `Engine` 改为运行时探测当前分辨率的显示模式（去掉 M332BF/SDK/1280x2772/固定档位的白名单）；UI 用 `Display.getSupportedModes()` 生成固定档和动态组合，并新增 `RefreshOptions`。字体事务仍限定 M332BF，未改。
- 界面底部改为“刷新率说明”，顶部标签改为 `Android / 1.2.0`。
- JVM 测试从 7 个扩到 16 个；M332BF 真机验证（锁屏/亮屏、省电模拟、热状态模拟、自愈、动态、停止/重选、强杀重开恢复）见 [`evidence/2026-12-19-M332BF-v1.2.0.md`](evidence/2026-12-19-M332BF-v1.2.0.md)。

## v1.2.1 的本轮改动与证据（用户要求“退出 App 后仍保持”）

- 新增 root 侧 `Keeper` 守护：App 进程因返回退出或 MIUI `SwipeUpClean` 消失后，用保存的 `activeLow/activeHigh` 以 `RESUME` 重新拉起前台服务；按 `ApplicationExitInfo` 描述区分 SwipeUpClean 与真正强制停止，并在停止/清数据/卸载/强制停止时退出。
- `RateService` 支持 `RESUME`、同步清除/写入偏好、先停 Keeper 再释放；重装改变 UID 后重新请求通知权限；`Log.e("XiaoyingRate", …)` 保留排错栈。修正 `Keeper.ensure` 在已有守护时误用 `exit` 导致持久 Root shell 退出的自身 bug。
- 测试从 16 个扩到 18 个，lint 仍 0 error / 6 旧 warning。M332BF 真机验证见 [`evidence/2026-12-19-M332BF-v1.2.1-exit-persistence.md`](evidence/2026-12-19-M332BF-v1.2.1-exit-persistence.md)：Back 退出、最近任务划掉后 Keeper 自动恢复 165/165、退出后再息屏/亮屏保持、停止后不复活、am force-stop 后不复活。字体未改。
- 正式 [v1.2.1 Release](https://github.com/yingge-dev/xiaoying-tools/releases/tag/v1.2.1) 的 tag 为 `v1.2.1`（提交 `41a0756`），CI run 50423226374 / Release run 50423415366 成功。`XiaoyingTools-1.2.1.apk` SHA-256 `55eecf86417dd04d19de17d022d5636af514d00b4bb9e908178af7e30d1eb546` 与 `SHA256SUMS.txt` 一致，`aapt2` 为 versionCode 5 / versionName 1.2.1，`apksigner` v2 通过且证书仍为 `5b68…`；已安装到 M332BF 并复测退出保持。

## v1.2.2 的本轮改动与证据（右滑隐藏到后台）

- 用户反馈从 App 退出后锁屏再打开仍会掉档，并建议“选好刷新率后右滑隐藏到后台，通知栏显示，点通知栏进入软件”。
- `MainActivity` 新增「隐藏到后台」按钮，并把 `onBackPressed` 改为 `finishAndRemoveTask()` 隐藏界面并移出最近任务（不杀 FGS/Engine/Keeper）；通知新增「打开小颖工具」action，正文 `contentIntent` 仍可返回。说明卡片补充该入口。
- 调试时发现“从最近任务划掉 + 立刻锁屏”会偶发短暂回落；试过 `SCREEN_ON`/`USER_PRESENT` 广播重核验，未稳定解决且会造成额外重锁区间，最终撤回。发布版的保持入口改为不杀进程的右滑隐藏。
- 最终候选（`9096e3e053cdebcbc555bb86e74b3683e38dd1f4ba58fbe4d95a27c91a3a7f39`）在 M332BF 上验证：右滑隐藏后同一 PID、前台服务、Keeper、通知仍在且 recents 无任务；隐藏后锁屏 3 秒唤醒的 140–2578 ms 18 个采样全为 fixed 165/165；点通知正文回到 App。详见 [`evidence/2026-12-19-M332BF-v1.2.2-hide-to-background.md`](evidence/2026-12-19-M332BF-v1.2.2-hide-to-background.md)。
- 测试 18 个 / lint 0 error / 6 旧 warning。字体、刷新率算法和 Keeper 未改。
- 正式 [v1.2.2 Release](https://github.com/yingge-dev/xiaoying-tools/releases/tag/v1.2.2) 的 tag 为 `v1.2.2`（提交 `582b64e`），CI run 50426531404 / Release run 50426688509 成功。`XiaoyingTools-1.2.2.apk`（76,496 字节）SHA-256 `161e4188c1a59580b0a29d8b81c1d74ee9da4ab5366790c936d6cc36fb007d4e` 与 `SHA256SUMS.txt` 一致，`aapt2` 为 versionCode 6 / versionName 1.2.2，`apksigner` v2 通过且证书仍为 `5b68…`；已安装到 M332BF，正式包上复测右滑隐藏成功。

## v1.3.0 的本轮改动与证据（字体工作流、在线字体、薄纱雪花界面）

- 按用户 1.3.0 反馈：字体选择/导入/下载只预览，应用前须明确点「应用当前预览字体…」并确认；本地字库保留；新增鸿蒙粗体、鸿蒙特粗、超粗黑体下载（README/SOURCES 列明来源与许可）。
- 原“首次备份”改称应用前备份（当前测试机备份为 Porsche，不一定出厂）；`Fonts.themeHash()` 读取主题字体并显示“已应用/仅预览”。没有上线许可不明的保时捷相关字体，手机本地已有 Porsche 文件保留。
- 界面换成 `Glass.silk` 半透明薄纱玻璃卡片 + `Glass.Backdrop` 动态六角雪花动画；未改刷新率逻辑。
- 最终候选 `80a9f2dea0bac7d0baddde121a44fef2c0bba5addc4c91f388e2402fb6e1ccdf`（1.3.0 / versionCode 7）。M332BF 实测：下载鸿蒙粗体入库并只预览、系统主题 hash 不变；通过 UI 手动确认应用超粗黑体后主题 hash 变 2267…、备份为 49c8…（Porsche），重开显示“已应用”。19 个 JVM 测试通过，lint 0 error / 6 旧 warning。详见 [`evidence/2026-12-19-M332BF-v1.3.0-fonts-snow.md`](evidence/2026-12-19-M332BF-v1.3.0-fonts-snow.md)。
- 正式 [v1.3.0 Release](https://github.com/yingge-dev/xiaoying-tools/releases/tag/v1.3.0) 的 tag 为 `v1.3.0`（提交 `a7a5a9a`），CI run 50428649673 / Release run 50428734495 成功。`XiaoyingTools-1.3.0.apk`（83,976 字节）SHA-256 `a81e9d9d9b814c64d80ce61a4019793cac2e5ef45ce24ccb5cbfc88ffc1bcdc4` 与 `SHA256SUMS.txt` 一致，`aapt2` 为 versionCode 7 / versionName 1.3.0，`apksigner` v2 通过且证书仍为 `5b68…`；已安装到 M332BF，主题字体/备份/165 状态保持。

## v1.3.1 的本轮改动与证据（软重启生效、启动恢复、字重反馈）

- 用户重启后反馈大多界面字重怪：系统字体是 Noto Sans CJK SC Black（900 字重），全局正文过重是字体选择所致；未确认缺字/方块。UI 增加筛选提醒，未自动更改用户字体。
- 新增 `MainActivity.confirmSoftRestart` 与系统卡片的「立即生效（软重启界面）…」按钮，确认后执行 `setprop ctl.restart zygote`（不用整机重启；会黑屏几秒、关闭所有 App、解锁）。新增 `BootReceiver`（RECEIVE_BOOT_COMPLETED）以 RESUME 启动 RateService；修复软重启清掉 Keeper、刷新率回 120。
- 最终候选 `ecab63bde5b0021f7961450a8de37244f998e51ba068871ff7cd225fab5b97d7`（1.3.1/versionCode 8）。实测软重启 system_server 新 PID、kernel uptime 不清零；v1.3.0 无 BootReceiver 会掉 120，v1.3.1 解锁后 BOOT_COMPLETED 自动恢复服务/Keeper/165。UI 按钮路径、软重启后实际换字体的字形刷新、真正硬重启的 BootReceiver 路径尚未完整验证。详见 [`evidence/2026-12-19-M332BF-v1.3.1-soft-restart.md`](evidence/2026-12-19-M332BF-v1.3.1-soft-restart.md)。
- 正式 [v1.3.1 Release](https://github.com/yingge-dev/xiaoying-tools/releases/tag/v1.3.1)（提交 `c261c99` / tag `v1.3.1`）CI 50430327056 / Release 50430471773 成功，`XiaoyingTools-1.3.1.apk` 86,536 字节、SHA-256 `91c42bec0dfab22093f19bd7b96fa7fa89cb59b9bfc3ce43e135984b1c70bdd2`。**后续更正**：用户补充了错位/字歪/大块空白，1.3.2 判定问题不是单纯字重，而是 OTF/CFF 字体的排版兼容性，并已恢复 Porsche。上文“字重所致”的初步判断已被 1.3.2 证据修正。

## v1.3.2 的本轮改动与证据（字体排版安全）

- 从备份恢复 Porsche 后用户确认字体正常；BootReceiver 在解锁后恢复服务/Keeper 与 165/165。新增 `Fonts.themeBlocker()`：OTF/CFF、非 TrueType glyf、斜体、hhea ascender>1.05em或|descender|>0.42em或lineGap>0.3em 只能预览；移除 Noto Sans CJK Black OTF 在线源（4 个 TTF 源），已下载本地 OTF 被禁用应用。还修复本地字体库弹窗列表不显示的 bug（去掉与 setItems 冲突的 setMessage）；实测可选回 Porsche 并显示已应用。候选 `9bfbf5c7509c57eb4d630d82c2ccc1de4a8c56b50453ee56bee3621ba6db5cdb`（1.3.2/code9），19 JVM 测试、lint 6旧 warning；真机验证已选 OTF 显示“不能应用”，点击应用无确认框、主题仍 49c8…。详见 [`evidence/2026-12-19-M332BF-v1.3.2-font-safety.md`](evidence/2026-12-19-M332BF-v1.3.2-font-safety.md)。
- 正式 [v1.3.2 Release](https://github.com/yingge-dev/xiaoying-tools/releases/tag/v1.3.2)（提交 `c46b6fc` / tag `v1.3.2`）CI 50432152779 / Release 50432281297 成功，`XiaoyingTools-1.3.2.apk` 87,824 字节，SHA-256 `e7730701ca667b17d064c4661f56b5144e1e89ca2472e8c518e7b5854c05f8f8`；已替换安装到手机，主题保持 Porsche，刷新率 165/165。

## v1.3.3 的本轮改动与证据（电话 App 字体目录权限修复）

- 电话 App（com.android.contacts）在 11:20–11:28 共 12 次闪退；堆栈 `FontUtil.b` line18 对 `File.list()` 结果直接 `array-length`，目录 `/data/system/theme/fonts` 为 0771，contacts uid 10140 无读权限。`chmod 0755` 后电话能打开（首次引导弹窗）、进程 17112 存活、无新 FATAL，主题 hash 49c8…、刷新率 165/165 保持。
- MimosaFramework/NeoHyper hooks 无 contacts/字体相关日志，可见开关均关，未动其设置；没有证据显示与闪退有关。
- `Fonts.change()` 在 mv/cmp 后 `chmod 0755 /data/system/theme/fonts`。`versionName=1.3.3`、`versionCode=10`，候选 SHA-256 `f01349798993926f4c364c4490082eb3744e32c3dc7410a68e36cdf26fa34f0b`，19 JVM tests、lint 6旧 warning。已安装到手机验证。详见 [`evidence/2026-12-19-M332BF-v1.3.3-dialer-font-permission.md`](evidence/2026-12-19-M332BF-v1.3.3-dialer-font-permission.md)。
- 正式 [v1.3.3 Release](https://github.com/yingge-dev/xiaoying-tools/releases/tag/v1.3.3)（提交 `2708d1e` / tag `v1.3.3`）CI 50438457299 / Release 50438595424 成功，`XiaoyingTools-1.3.3.apk` 87,860 字节，SHA-256 `866a7e666baf7f28e0b8bf39e4a3b5b2c159dbfd4964be57a1f65d1c6f01141d`；已安装到手机，电话进程保持运行、字体目录 0755、字体/刷新率不变。

## v1.4.0 的本轮改动与证据（文件管理与终端）

- 按用户把文件管理、终端各自作为独立页，四页 Dock。文件管理左栏固定内部存储，右栏有 Root 时根目录、无 Root 时内部存储；两栏独立浏览，全高占满，不再整页切换根目录。终端有 `.sh` 扫描/选择、执行/停止/清屏、输出、命令输入、＋添加（导入/新建私有 `files/scripts`）；Root 时扫描整个根目录 `/`（maxdepth5、排除 /proc /sys /dev、head200）+ 私有脚本。`ToolsPanel.java` 为新增主要逻辑，MainActivity `pages` 变4个、工具页隐藏 topBar、onActivityResult 路由。
- 实测四页、左右路径、根目录脚本列表、执行脚本与命令、停止 sleep30、新建 my-first-script.sh 并执行成功；字体 Porsche、刷新率165、电话正常。未测无 Root 分支/文件选择器完整流程/键盘状态。候选 SHA-256 `515521699058020bc0bbcfdf6f46b429803417c9a74557503b619de53dae5c82`（1.4.0/code11），19 JVM tests、lint 6旧 warning。证据 [`evidence/2026-12-19-M332BF-v1.4.0-file-terminal.md`](evidence/2026-12-19-M332BF-v1.4.0-file-terminal.md)。

## 证据等级

| 证据 | 位置 | 能证明 | 不能证明 |
| --- | --- | --- | --- |
| 本轮文件/哈希/签名检查 | `docs/HANDOFF.md` A 节 | 两份 APK 一致、原包/新 debug 包证书不同、zip 无密钥 | 任何刷新率/字体实际行为 |
| 本轮标准 Gradle 构建、7 个 JVM 测试、lint | `docs/HANDOFF.md` A 节；CI 日志 | 源码能编译、纯解析逻辑通过、静态检查无 error | 真机服务、UI、Root、字体 |
| 正式签名 `v1.1.1` 与 Release 工作流 | GitHub Release、`HANDOFF.md` A 节；run 50416069708 | 可安装包由固定正式密钥签名，版本/哈希/资产一致 | 真机行为；离线备份是否完成由所有者负责 |
| v1.2.0 真机持久/自愈/动态/停止 | `docs/evidence/2026-12-19-M332BF-v1.2.0.md` | 指定 M332BF / Android 17 候选包上的行为与测量 | 其他机型/系统、实际长时间发热、全部服务生命周期 |
| v1.2.1 退出后保持/停止/force-stop | `docs/evidence/2026-12-19-M332BF-v1.2.1-exit-persistence.md` | M332BF / Android 17 候选包上 Back、最近任务划掉后的 Keeper 恢复与 165/165；停止/force-stop 不复活 | 其他 ROM 的清任务行为、重启后恢复、长时间耗电、字体重测 |
| v1.2.2 右滑隐藏/通知返回/锁屏保持 | `docs/evidence/2026-12-19-M332BF-v1.2.2-hide-to-background.md` | 指定候选上隐藏后同一 PID 保持、140 ms 首采样 fixed 165/165、通知返回 | 划掉最近任务+立刻锁屏的过渡、其他机型返回手势、真实发热、字体重测 |
| v1.3.0 字体手动流程/在线鸿蒙粗体/雪花界面 | `docs/evidence/2026-12-19-M332BF-v1.3.0-fonts-snow.md` | 下载鸿蒙粗体只预览、手动确认应用超粗黑体写主题+备份、界面截图变化与 19 测试 | 重启后逐应用显示、恢复备份、系统文件选择器导入、其他 OEM、长期动画耗电 |
| v1.3.1 软重启与 BOOT_COMPLETED 恢复 | `docs/evidence/2026-12-19-M332BF-v1.3.1-soft-restart.md` | 软重启会重启系统框架，解锁后服务/Keeper/165 自动恢复；v1.3.0 无 BootReceiver 回 120 | 软重启后新字形是否即时显示、UI 按钮实际点击、硬重启、真正缺字 |
| v1.3.2 排版安全守卫 | `docs/evidence/2026-12-19-M332BF-v1.3.2-font-safety.md` | 从备份恢复 Porsche、用户确认字体正常；OTF 已选也不能应用、没有确认框、hash 不变；BootReceiver/165 恢复 | 其他 OTF/TTC 字体回归、软重启后新字形即时刷新、长期风险 |
| 历史 `Engine` 探针输出 | `refresh-range-evidence.txt` | 当时目标机六组范围能按上下限切换 | 最终 APK 的全部服务、字体或长期稳定性 |
| 历史说明 | `HANDOFF.md` B 节 / 原交接文字 | 前一位维护者的观察和陈述 | 本轮未重跑，不能升级为本轮实测 |

## 公开仓库与远端验证

- 仓库：<https://github.com/yingge-dev/xiaoying-tools>（public）。
- 首次远端 `Android CI` run 50412301085 失败于旧版 `setup-android@v3` 的 SDK 安装步骤，不是 Java 编译或测试失败；升级到 `setup-android@v4` 后，run 50412640346 通过。更新主要 actions 版本后，run 50413330048 在提交 `97ed2b9` 通过。
- 远端 run 50413330048 的 debug APK artifact 下载后 SHA-256 与随附 `SHA256SUMS.txt` 一致（`0dd3669ddd5c118f4736527fe5c17bf7a2f49d2ad330a06795fae189517f3fa5`），7 个 JVM 测试通过，lint 0 error / 7 warning。该 CI 结果不包含真机行为。
- 正式签名 Release：[小颖工具 v1.1.1](https://github.com/yingge-dev/xiaoying-tools/releases/tag/v1.1.1)，tag 指向提交 `a3ffcc4`，Release 工作流 run 50416069708 成功。`XiaoyingTools-1.1.1.apk` SHA-256 `fa14fa4b0198048b1e8eb7c05162cc99b7b01bd938e90608200ff1674f761ef9` 与 `SHA256SUMS.txt` 一致；`aapt2` 验证 `versionCode=3` / `versionName=1.1.1`；`apksigner` 验证 v2 签名通过，签名者证书 `CN=Yingge, O=Xiaoying Tools, C=CN`，证书 SHA-256 `5b68eafd2e137f9887c11dbed7d51e25e75dbab213ba6a14724b6ae108b20a21`。
- 正式签名密钥与密码只保存在所有者本地仓库外目录及 GitHub Encrypted Secrets，仓库不包含。该 Release 只是签名发布与构建证据，**没有新增真机验收**。
- v1.2.0 使用同一正式签名线，[Release](https://github.com/yingge-dev/xiaoying-tools/releases/tag/v1.2.0) 的 tag 为 `v1.2.0`（提交 `e6ac42b`）；Release workflow run 50419834064 成功，`XiaoyingTools-1.2.0.apk` SHA-256 `523e63eb32fdb8e006dfde6d727455f88a121dc574a7e31db42445c60852e267`，签名证书指纹仍为 `5b68…`。源码修改与真机验证记录见 `docs/evidence/2026-12-19-M332BF-v1.2.0.md`。
- 原 `setup-android@v3` 失败详情、修复 PR 和后续运行可在仓库 Actions/PR 历史中复查。历史失败不作为当前状态。

## 隐私与安全

仓库不包含原测试签名私钥、token、密码、用户私有数据、用户主题字体、下载字体或反编译系统包。GitHub 发布签名用的密钥由项目所有者另行在仓库外生成和保管，只存为 GitHub Encrypted Secrets。

删除或重命名历史文件前，先确认没有文档/issue/Release 引用；`artifacts/SHA256SUMS` 中的旧文件名可保留，以便核验原始测试包。
