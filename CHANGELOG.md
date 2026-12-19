# 更新记录

本文件面向使用者和后续维护者。应用内的版本号在 `app/build.gradle.kts` 的 `versionName` / `versionCode`；历史原包见 `artifacts/`。

## 1.4.5 — 文件管理对照优化（2026-12-19）

- 文件管理：顶部储存用量 `储存: 可用/总G`；结构化属性（名称/目录/类型/大小/修改时间/权限含八进制/所有者/用户组/文件与文件夹数）；底部新增 `＋ 新建`（文件夹/空文件）。
- 长按补齐 `多选…`（批量删除/复制/移动到另一栏，二次确认）、`压缩为 tar.gz`、`分享路径`、`加书签`；长按路径栏显示书签。保留原 属性/重命名/复制/移动/删除/运行当前脚本 与 .sh 点击 编辑/运行。
- 参考江南工具箱 2.0.6 的界面，不照搬终端；`versionName=1.4.5`、`versionCode=16`，候选 `4b885f6a6bcdeb4cc380b53cd19fbb8616b25b8e7b3554b11726f3fea4783353`，20 测试，lint 0/6旧 warning；已验证新储存用量与新建按钮显示，其它新菜单未实机全流程验收。

## 1.4.4 — 脚本运行延迟优化（2026-12-19）

- 实测 `sh -c true` 15–16ms、`su -c true` 22–25ms，Root 启动不是主要延迟。
- 切到终端页不再顺带刷新两栏目录（原每次两次 root `ls`）；仅切文件管理时才刷新。终端运行中在副标题显示「运行中」。
- `versionName=1.4.4`、`versionCode=15`，候选 SHA-256 `498e8969dcecfdc2630b3e11c585b5056add4fe5151e599196639cd48018d50d`；20 测试，lint 0/6旧 warning。未做 UI 端到端计时。

## 1.4.3 — 文件长按菜单、脚本编辑与直接运行（2026-12-19）

- 文件管理支持长按：属性、重命名、复制到另一栏、移动到另一栏、删除（二次确认）、运行当前脚本。
- 点击 `.sh` 改为文件操作弹窗（文件名、大小/时间、完整路径），提供「编辑」「运行」「取消」；运行即设为当前脚本并切到终端执行。原“设为当前脚本”的名称改为“运行当前脚本”，点击就运行。
- 编辑保存脚本（Root 用 su cat 回写）；有 Root 时文件操作经 su；`versionName=1.4.3`、`versionCode=14`；候选 SHA-256 `6c80df31eb8fe15a6f42d753a9c4a4feb1d557b3b4e78df4fdf39759d2ba8f34`。20 JVM tests，lint 0 error / 6旧warning。真机验证长按菜单、属性和 `.sh` 点击运行成功；重命名/复制/移动/删除/编辑保存未实际执行。

## 1.4.2 — 应用内更新提醒（2026-12-19）

- 新增 `Updater.java`：读取 GitHub 最新 Release 的 `tag_name`、`body`（更新内容）、`html_url` 与 assets；只读，不下载/安装。版本号动态读取，不再写死。
- 顶部 `Android / 1.4.2 · 检查更新` 可点；`onCreate` 1.5 秒后后台自动检查。发现新版本时弹「软件有更新 · vX」：当前版本、新版本和整段更新说明；每版本只自动提示一次（`lastUpdatePrompt`）。手动检查显示「已是最新版本」及更新说明；失败弹失败原因。
- **下载按钮暂不跳转 GitHub**：`Updater.DOWNLOAD_URL` 为空时不显示「前往下载」，只有「知道了」。等用户提供网盘链接后填入该常量即可让按钮打开网盘；源码里没有 GitHub Release 页面/asset 下载跳转。
- 新增版本比较单元测试；总测试 20 个，lint 0 error / 6 旧 warning。`versionName=1.4.2`、`versionCode=13`；候选 SHA-256 `9ef616716a54075e4eae131b2824fa3913594967c2446ab6759cf44889299fce`。实测：旧版本 1.4.0 可弹「软件有更新 · v1.4.1」显示当前/最新/更新说明、无下载按钮；1.4.2 手动显示已是最新与说明。

## 1.4.1 — 从文件管理选择 /data/adb 脚本、刷新率文案（2026-12-19）

- **正式发布：** [小颖工具 v1.4.1](https://github.com/yingge-dev/xiaoying-tools/releases/tag/v1.4.1)（`versionName=1.4.1`、`versionCode=12`）。[Release 工作流 run 50441413643](https://github.com/yingge-dev/xiaoying-tools/actions/runs/50441413643) 成功；`XiaoyingTools-1.4.1.apk`（117,968 字节）SHA-256 `38b05f89ff14406fc1d15b17de6c5d0eb19da77ff23d6d865ad2c577a5aeb0df`，与 `SHA256SUMS.txt` 一致；Android CI 50441260691 成功；已安装到 M332BF。

- 测试创建的私有脚本改名为 `扫描脚本.sh`；扫描结果把应用私有 scripts 里的自建脚本排在前面。
- `＋ 添加 .sh 脚本…` 菜单新增「从文件管理选择…」：有 Root 时自动切到文件管理并把右栏定位 `/data/adb`，点 `.sh` 后可选「设为当前脚本」或「运行」。无 Root 时在内部存储选择。这就是用软件自己的文件管理选根目录脚本，不依赖系统文件选择器进入 `/data/adb`。
- 刷新率文案去绕口：应用例外 → 按应用暂停切档；管理额外例外 → 选择应用…；排除已识别的游戏 → 已识别的游戏自动暂停；弹窗标题 → 选择要暂停切档的应用；保存提示 → 已选择 N 个应用。
- `versionName=1.4.1`、`versionCode=12`，候选 SHA-256 `41cd050a84566839479622d36a828c9b7adaef11450e648c4d587c984c258b3e`（文档证据另见 `2026-12-19-M332BF-v1.4.1-file-terminal-tweaks.md`）。19 JVM tests、lint 0/6旧 warning。

## 1.4.0 — 全屏双栏文件管理 + 独立交互终端（2026-12-19）

- 四页 Dock：**刷新率｜文件管理｜终端｜字体**，文件/终端页隐藏顶部品牌栏，整页占满屏幕，不再是固定高度小窗。
- **文件管理**：左栏固定内部存储 `/storage/emulated/0`；有 Root 时右栏是根目录 `/`，没有 Root 时右栏也用内部存储。两栏独立滚动、显示路径/文件夹文件数/大小/时间，支持进入目录、上级、切换当前栏、刷新。有 Root 时通过 `su ls` 读取根目录；没有 Root 时只允许内部存储，并提供 `MANAGE_EXTERNAL_STORAGE` 授权入口。
- **终端**（独立页面）：`root · M332BF`；选择 `.sh` 脚本、执行/停止/清屏、实时输出、底部命令输入与发送；有 Root 时脚本扫描**整个根目录**（排除 /proc /sys /dev，最多 5 层/200 条）+ 内部存储、私有脚本库；无 Root 只扫描内部存储；`＋ 添加 .sh 脚本…` 支持从文件导入或新建（保存到私有 `files/scripts`）。
- 停止操作显示 `[已停止]` 而非错误；键盘调整布局高度（IME insets）；`versionName=1.4.0`、`versionCode=11`；19 个 JVM 测试、lint 0 error / 6 旧 warning。
- 实机验证：四页布局、双栏左右路径/浏览、整根目录脚本可见、执行脚本与直接命令、停止 `sleep 30`、新建并执行 `my-first-script.sh` 全通过；字体 Porsche/165 不受影响。最终候选 SHA-256 `515521699058020bc0bbcfdf6f46b429803417c9a74557503b619de53dae5c82`。详见 `docs/evidence/2026-12-19-M332BF-v1.4.0-file-terminal.md`。

## 1.3.3 — 修复电话 App 闪退：确保主题字体目录可读（2026-12-19）

- **正式发布：** [小颖工具 v1.3.3](https://github.com/yingge-dev/xiaoying-tools/releases/tag/v1.3.3)（`versionName=1.3.3`、`versionCode=10`）。[Release 工作流 run 50438595424](https://github.com/yingge-dev/xiaoying-tools/actions/runs/50438595424) 成功；`XiaoyingTools-1.3.3.apk`（87,860 字节）SHA-256 `866a7e666baf7f28e0b8bf39e4a3b5b2c159dbfd4964be57a1f65d1c6f01141d`，与 `SHA256SUMS.txt` 一致；证书仍为 `5b68…`；已安装到 M332BF，电话 App 可正常打开，字体 Porsche、刷新率 165/165。

- 用户反馈“电话打开就闪退”。logcat 显示 com.android.contacts 反复 NPE：`FontUtil.b` 调用 `/data/system/theme/fonts/` 的 `File.list()` 后直接 `array-length`，而目录权限是 `drwxrwx--x system system`（0771），contacts 无法列出 → `null`。
- 修复：`Fonts.change()`（应用字体/恢复备份都走）在 `mv`/`cmp` 之后执行 `chmod 0755 /data/system/theme/fonts`，确保字体目录可读。手机执行 chmod 后电话立即能打开（首次引导弹窗可见，contacts 进程存活），新 FATAL 消失；主题字体仍 Porsche 49c8…、刷新率 165/165。
- MimosaFramework（NeoHyper/Mimosa hook）排查：没有联系人/字体相关 hook 或设置证据；未动它的总开关，闪退直接原因是目录不可列。
- `versionName=1.3.3`、`versionCode=10`；19 JVM tests、lint 0 error / 6 旧 warning。证据：`docs/evidence/2026-12-19-M332BF-v1.3.3-dialer-font-permission.md`。

## 1.3.2 — 修复全局字体错位/大块空白：只允许安全的 TTF 写入系统主题（2026-12-19）

- **正式发布：** [小颖工具 v1.3.2](https://github.com/yingge-dev/xiaoying-tools/releases/tag/v1.3.2)（`versionName=1.3.2`、`versionCode=9`）。[Release 工作流 run 50432281297](https://github.com/yingge-dev/xiaoying-tools/actions/runs/50432281297) 成功；`XiaoyingTools-1.3.2.apk`（87,824 字节）SHA-256 为 `e7730701ca667b17d064c4661f56b5144e1e89ca2472e8c518e7b5854c05f8f8`，与 `SHA256SUMS.txt` 一致；签名校验通过、证书仍为 `5b68…`；已安装到 M332BF，系统字体保持 Porsche（49c8…）、刷新率仍 165/165。

- 用户重启后反馈很多界面错位、字歪、大块空白。**先从应用前备份恢复 Porsche 字体并软重启**，用户确认界面恢复正常；随后检查发现 1.3.0 新加的超粗黑体是 Noto Sans CJK SC Black **OTF/CFF**，hhea ascender 为 1.16em、字形数 65535，与正常 TTF（Porsche 0.957em、HarmonyOS Bold 0.928em）差异明显。
- `Fonts.themeBlocker()` 在应用前检查 SFNT：**OTF/CFF（OTTO）或非 TrueType glyf、斜体/倾斜、hhea 行高度量异常（ascender>1.05em、|descender|>0.42em、lineGap>0.3em）一律仅支持预览，不允许写入系统主题**。`MainActivity` 在选字体时就显示“已通过字形抽查，但不能应用…”；`ready=false` 时点应用只提示、不弹确认框，避免再次造成排版问题。
- 从在线列表移除 **超粗黑体（NotoSansCJKsc-Black.otf）**；现在 4 个源：Noto Sans SC、Noto Serif SC、鸿蒙粗体、鸿蒙特粗（均为 TTF）。已下载到本地字库的那个 OTF 不删除，仍可预览，但界面明确阻止应用。测试断言在线源数量改为 4，仍 19 个 JVM 测试通过；lint 0 error / 6 旧 warning。
- 同时修复「本地字体库」弹窗同时使用 `setMessage` 与 `setItems` 导致只显示说明、**字体列表不出现**的 bug；改为标准列表选择，手机实测可看到并选择「Porsche-Sans-Ultra.ttf」，状态显示“当前系统主题字体就是这个字体 · 已应用”，TTF 通过守卫。
- 实机验证：安装 1.3.2 候选后，已选中的本地 2267… 超粗黑体显示“已通过字形抽查，但不能应用到系统：OpenType/CFF（OTF）字体的系统主题排版不兼容，仅支持预览”；点应用无确认框、不写系统；系统主题 hash 仍为恢复后的 49c8…（Porsche）。`versionName=1.3.2`、`versionCode=9`，候选 SHA-256 `9bfbf5c7509c57eb4d630d82c2ccc1de4a8c56b50453ee56bee3621ba6db5cdb`。
- 证据：`docs/evidence/2026-12-19-M332BF-v1.3.2-font-safety.md`。

## 1.3.1 — 软重启让字体立即生效，重启后自动恢复刷新率（2026-12-19）

- **正式发布：** [小颖工具 v1.3.1](https://github.com/yingge-dev/xiaoying-tools/releases/tag/v1.3.1)（`versionName=1.3.1`、`versionCode=8`）。[Release 工作流 run 50430471773](https://github.com/yingge-dev/xiaoying-tools/actions/runs/50430471773) 成功；`XiaoyingTools-1.3.1.apk`（86,536 字节）SHA-256 为 `91c42bec0dfab22093f19bd7b96fa7fa89cb59b9bfc3ce43e135984b1c70bdd2`；Android CI run 50430327056 成功。

- 字体页「系统主题字体」卡片新增「立即生效（软重启界面）…」按钮与确认提示：执行 `setprop ctl.restart zygote` 重启 Android 系统框架，让新写入的字体被系统和 App 重新加载；不用重启内核/关机，但会黑屏几秒、所有 App 关闭、需要重新解锁。
- 新增 `BootReceiver`（`RECEIVE_BOOT_COMPLETED`）：检测到已保存的 `activeLow/activeHigh` 时以 `RESUME` 启动 RateService。修复软重启会把 Keeper 清掉、刷新率回到 120 的问题；实测软重启解锁后服务、Keeper 和固定 165/165 自动恢复。真正硬重启未在 1.3.1 复测。
- 字体页补充字重提示：当前“超粗黑体”是 Noto Sans CJK SC Black（900），全局用于正文会显得过重/拥挤，建议常规/Medium 或鸿蒙粗体；如字重怪可先「恢复应用前备份」。
- `versionName=1.3.1`，`versionCode=8`；19 个 JVM 测试通过，lint 0 error / 6 旧 warning。证据：`docs/evidence/2026-12-19-M332BF-v1.3.1-soft-restart.md`。

## 1.3.0 — 字体工作流、更多在线字体与动态雪花玻璃界面（2026-12-19）

- **正式发布：** [小颖工具 v1.3.0](https://github.com/yingge-dev/xiaoying-tools/releases/tag/v1.3.0)（`versionName=1.3.0`、`versionCode=7`）。[Release 工作流 run 50428734495](https://github.com/yingge-dev/xiaoying-tools/actions/runs/50428734495) 成功；`XiaoyingTools-1.3.0.apk`（83,976 字节）SHA-256 为 `a81e9d9d9b814c64d80ce61a4019793cac2e5ef45ce24ccb5cbfc88ffc1bcdc4`，与 Release 的 `SHA256SUMS.txt` 一致；`apksigner` v2 通过、证书仍为 `5b68…` 指纹；已用 root 覆盖安装到 M332BF，字体预览/主题与刷新率状态保持。

- 字体页改为明确的手动两步：选择、导入或下载字体只进入本地字体库并切换预览，**不会自动应用**；Hero 区直接放「应用当前预览字体…」按钮，点击后还要在确认对话框点「确认应用」才会写入系统主题字体。
- 重新命名备份语义为“应用前备份（不一定等于出厂字体）”。选字体会读取当前系统主题文件哈希：一致时显示“已应用”，否则显示“仅预览，尚未应用”。本地字体库沿用原有文件，不删不改名；导入继续支持 TTF / OTF / TTC（含 OTC 首字面）。
- 在线字体新增 **鸿蒙粗体**（HarmonyOS Sans SC Bold）、**鸿蒙特粗**（HarmonyOS Sans SC Black）和 **超粗黑体**（Noto Sans CJK SC Black）；保留 Noto Sans SC / Noto Serif SC。每个源都绑定 HTTPS URL + SHA-256；HarmonyOS 字体来自 OpenHarmony 官方仓库并显示许可声明。没有上线无明确再分发许可的「保时捷超粗体」；手机本地已有的 Porsche 字体保留。
- 视觉改为**薄纱玻璃拟态**：卡片与 Dock 使用低透明度蓝白渐层、白色细描边和顶部光泽；背景是**动态六角雪花**（主枝 + 侧枝、缓慢旋转、远近分层，约 33 ms 重绘，页面暂停时停止）。保留按钮回弹和流光。
- `versionName=1.3.0`、`versionCode=7`；测试增至 19 个（在线字体源校验），lint 0 error / 6 旧 warning。
- 实测（M332BF）：下载鸿蒙粗体后文件哈希通过、进入本地字库并只切换预览，系统主题 hash 不变；手动确认应用超粗黑体后主题 hash 改变且创建应用前备份（原 Porsche 字体）；两张间隔截图有 99,182 个像素变化，六角雪花可见。详见 `docs/evidence/2026-12-19-M332BF-v1.3.0-fonts-snow.md`。

## 1.2.2 — 右滑隐藏到后台与通知栏返回（2026-12-19）

- **正式发布：** [小颖工具 v1.2.2](https://github.com/yingge-dev/xiaoying-tools/releases/tag/v1.2.2)（`versionName=1.2.2`、`versionCode=6`）。[Release 工作流 run 50426688509](https://github.com/yingge-dev/xiaoying-tools/actions/runs/50426688509) 成功；`XiaoyingTools-1.2.2.apk` SHA-256 为 `161e4188c1a59580b0a29d8b81c1d74ee9da4ab5366790c936d6cc36fb007d4e`，与 Release 的 `SHA256SUMS.txt` 一致；`apksigner` v2 通过、证书仍为 `5b68…` 指纹；已安装到 M332BF 并复测右滑隐藏后同一进程/前台服务/通知仍在。

- 针对“退出后再锁屏/亮屏仍会掉档”的反馈，按用户建议增加**不杀进程的隐藏入口**：刷新率页从屏幕边缘右滑（系统返回手势）或按返回键会调用 `finishAndRemoveTask()` 隐藏界面并移出最近任务；前台服务、Engine、Keeper 保持运行，165 Hz 继续生效。
- Hero 区新增「隐藏到后台」按钮（与「核验读数」「停止并释放」并排）；不依赖手势也可用。
- 通知新增「打开小颖工具」action，正文点击原本的 contentIntent 仍可回到 `MainActivity`；Activity 被隐藏销毁后从通知重建。刷新率说明卡片补充隐藏/返回说明。
- 顶部版本 `Android / 1.2.2`，`versionCode=6`。字体、刷新率算法、Keeper 未改；测试仍 18 个通过，lint 0 error / 6 个旧 warning。
- 实测（M332BF / Android 17）：右滑隐藏后同一 PID/前台服务/通知仍在、最近任务无小颖工具；隐藏后息屏 3 秒再唤醒，140–2578 ms 的 18 个采样全部 active=165 / policy=165–165 fixed；点通知正文成功回到 App。
- **边界**：如果仍然从最近任务划掉 App，MIUI 会杀进程；Keeper 仍能拉起，但“划掉后立刻锁屏/亮屏”的过渡可能短暂掉落，不能保证完全无感。本轮试过亮屏广播重核验，未稳定解决，已撤回。建议用「右滑隐藏到后台」保持刷新率。

## 1.2.1 — 退出 App 后仍保持固定刷新率（2026-12-19）

- **正式发布：** [小颖工具 v1.2.1](https://github.com/yingge-dev/xiaoying-tools/releases/tag/v1.2.1)（`versionName=1.2.1`、`versionCode=5`）。[Release 工作流 run 50423415366](https://github.com/yingge-dev/xiaoying-tools/actions/runs/50423415366) 成功；`XiaoyingTools-1.2.1.apk` SHA-256 为 `55eecf86417dd04d19de17d022d5636af514d00b4bb9e908178af7e30d1eb546`，与 Release 的 `SHA256SUMS.txt` 一致；`apksigner` v2 通过、证书仍为 `5b68…` 指纹；已从正式 Release 覆盖安装到 M332BF 并复测退出保持。

- 修复“设置固定 165 Hz 后退到桌面或从最近任务划掉 App 就失效”的问题：1.2.0 只保存选择，进程被杀后需重开 App 才恢复；1.2.1 增加 root 侧 `Keeper` 守护进程，App 进程不在时自动以 `RESUME` 拉起前台服务并重新锁回已保存的 165 Hz。
- `Keeper` 在 `/data/local/tmp/xy-keep` 以 root 权限运行，读取生效偏好；识别 MIUI 最近任务清理的 `SwipeUpClean` 退出原因，不把完全相同的 `stopped=true` 一概当成强制停止。系统真正强制停止、清除数据、卸载或点“停止并释放”后，守护进程会退出且不自动复活。
- “停止并释放”改为先同步清除偏好、立即终止 Keeper，再释放刷新率；重新选择 165 会重新建立 Keeper。修复 `Keeper.ensure` 在已有守护时误用 `exit` 导致持久 Root shell 退出的问题。
- 重装后改变 UID 时重新请求通知权限；Service 的选中状态写入同步提交，保证守护脚本能立刻看到变化。失败时 `Log.e("XiaoyingRate", …)` 保留错误栈，Root shell 超时/退出提示更具体。
- 验证：M332BF / Android 17 上固定 165 → 按 Back 退出仍为 165/165 前台服务；从最近任务实际划掉（`SwipeUpClean`）→ Keeper 拉起新进程 → “固定 165 Hz · 已核验 165 Hz” → 再息屏/亮屏仍为 165/165；停止后 8 秒不复活；`am force-stop` 后 8 秒不复活，重开 App 才恢复。
- 测试 18 个 JVM 全过（`CoreLogicTest` 15 + `RefreshOptionsTest` 3），lint 0 error / 6 旧 warning。证据：`docs/evidence/2026-12-19-M332BF-v1.2.1-exit-persistence.md`。

## 1.2.0 — 刷新率持久保持与自动适配（2026-12-19）

- **正式发布：** [小颖工具 v1.2.0](https://github.com/yingge-dev/xiaoying-tools/releases/tag/v1.2.0)（`versionName=1.2.0`、`versionCode=4`）。[Release 工作流 run 50419834064](https://github.com/yingge-dev/xiaoying-tools/actions/runs/50419834064) 成功；`XiaoyingTools-1.2.0.apk` SHA-256 为 `523e63eb32fdb8e006dfde6d727455f88a121dc574a7e31db42445c60852e267`，与 Release 的 `SHA256SUMS.txt` 一致，`apksigner` v2 通过、证书指纹为 `5b68…`；从 v1.1.1 可直接升级。
- 修复固定刷新率在锁屏/息屏再亮屏后被恢复成系统默认的问题：锁屏、省电模式、SEVERE 热状态不再让服务自动取消或释放固定档位；系统改档后会自动重新锁定。
- 修复息屏时厂商显示 activeMode 暂时降低被误判为失败的竞态；固定 policy 仍为 165 Hz 时不再错误释放。亮屏后约 100 ms 级采样即恢复 active=165 / policy=165（M332BF 实测）。
- 选中档位保存到 `SharedPreferences`（`activeLow` / `activeHigh`）；停止并释放会清除选择；应用被回收后重新打开会自动恢复已选档位。`START_STICKY` 仅作系统愿意重启时的兜底，MIUI 强杀后不保证自动复活。
- 权限、接口或临时切档失败改为退避重试，不再把已选档位直接丢掉；`su` 权限报错会转成 Root 授权提示。
- 移除刷新率对 M332BF、1280×2772 与固定四档/六组组合的写死：UI 从本机 `Display.getSupportedModes()` 生成固定档与所有动态组合，Engine 从 `dumpsys SurfaceFlinger` 运行时解析模式和范围；兼容旧的 `refreshRate=` 字段。仅 M332BF / Android 17 已实测，其他机型需保留 SurfaceFlinger 固定模式接口。
- 底部卡片标题由“关于调度”改为“刷新率说明”，文案与菜单/通知中面向用户的措辞同步改成刷新率/保持/释放；顶部标签改为 `Android / 1.2.0`。
- 新增 `RefreshOptions` 及 3 个测试、扩充解析/策略测试到共 16 个 JVM 测试；lint 0 error / 本地 6 个既有 warning。
- 真机验证与安装迁移证据：`docs/evidence/2026-12-19-M332BF-v1.2.0.md`。旧 1.1 测试包、旧字体事务逻辑保持不变。

## 1.1 — 初始交接快照

- 交付仅适配 Xiaomi M332BF / Android 17 的 Root 刷新率与 HyperOS 主题字体工具。
- 刷新率页：60 / 120 / 144 / 165 Hz 固定档，六组动态上下限；APK 前台服务按最近交互时间调度，约 2.2 秒无操作回落。
- 应用例外：已识别游戏与手动选择的额外例外暂停强制切档，退出恢复；锁屏、省电、严重热状态暂停。
- 字体页：TTF/OTF/TTC 首字面导入、本地字体库、预览和局部中英文字形抽查；Noto Sans SC / Noto Serif SC 下载及固定 SHA-256 校验；首次备份、替换、恢复。
- 修复 1.0 字体临时文件前缀 `xy` 过短导致的 `Prefix string too short`，改为 `xyfont-`。
- 保留 `artifacts/XiaoyingTools-1.1-local-test.apk` 原测试包；其签名私钥未提供。
- 已知：前台服务全链路、真实字体替换/恢复等仍待验收；停止调度可能残留 SF 调试标记，完整恢复可能需要重启手机。

## 1.1.1 — 首个正式签名发布（2026-12-19）

- 引入标准 Gradle 8.9 Wrapper、JDK 17 / Android SDK 35 / AGP 8.7.3 的本地可复现构建。
- 新增 7 个纯 JVM 解析/字符串辅助测试；修复 lint 的 5 个 `WrongConstant`（不改变运行时值）。
- 格式化 Java 源码；不改变切换档位、Root 命令集合或字体写入逻辑。
- 新增 `Android CI`（构建、测试、lint、debug APK 与报告）、`Release signed APK`（四 Secrets 签名发布）、Dependabot、PR/issue 模板。
- 首次远端 CI 暴露 `setup-android@v3` 已无法安装 `tools`；升级到 `setup-android@v4` 并更新主要 actions 后，`Android CI` 在 GitHub 通过：7 个 JVM 测试成功、lint 0 error / 7 warning，debug APK artifact 与 SHA-256 已核对。
- Dependabot 忽略 AGP 与 Gradle Wrapper 的自动升级（二者是联动工具链，需成组人工迁移），避免破坏 JDK 17 / SDK 35 构建组合。
- 新增跨 AI 入口（`AGENTS.md` 为规则源，各工具短入口）、交接/路线图/验证/发布/来源文档与签名环境变量支持。
- 项目所有者选定 MIT 源码许可证，新增 `LICENSE`。
- **正式发布：** [小颖工具 v1.1.1](https://github.com/yingge-dev/xiaoying-tools/releases/tag/v1.1.1)（`versionName=1.1.1`、`versionCode=3`）。[Release 工作流 run 50416069708](https://github.com/yingge-dev/xiaoying-tools/actions/runs/50416069708) 成功；`XiaoyingTools-1.1.1.apk` SHA-256 为 `fa14fa4b0198048b1e8eb7c05162cc99b7b01bd938e90608200ff1674f761ef9`，与附带的 `SHA256SUMS.txt` 一致；`apksigner` 验证通过，证书 `CN=Yingge, O=Xiaoying Tools, C=CN`，证书 SHA-256 为 `5b68eafd2e137f9887c11dbed7d51e25e75dbab213ba6a14724b6ae108b20a21`。
- 首次由固定发布密钥签名的正式 GitHub Release；刷新率与字体业务行为相对 1.1 交接源码没有变化，原 1.1 测试包仍保留作历史证据。**新正式签名不能覆盖旧 1.1 测试包**；切换前先恢复主题字体，再卸载旧包并重装。真机未在本轮重新测试。
