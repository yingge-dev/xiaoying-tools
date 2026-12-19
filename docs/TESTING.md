# 验证清单

验证结果按强度记录：**静态检查 / JVM 单元测试 / APK 构建与签名核验 / 真机只读观察 / 真机主动操作**。低一级的结果不能替代高一级。每次真机测试前先确认手机、系统、Root 管理器、APK 版本与 SHA-256，并取得设备持有者同意。1.2.0 的 M332BF 实测记录见 [`evidence/2026-12-19-M332BF-v1.2.0.md`](evidence/2026-12-19-M332BF-v1.2.0.md)。

## 1. 每次代码改动的最低门禁

```sh
./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug :app:lintDebug
```

Windows 用 `.\gradlew.bat`；若在含中文的路径下测试器报 `ClassNotFoundException`，按 [`BUILD.md`](BUILD.md) 换 ASCII 路径或 junction 再跑。

通过标准：

- `testDebugUnitTest` 全部通过（当前 18 个纯 JVM 测试：模式/范围解析、策略识别、shell 转义、刷新率选项生成、Keeper 脚本边界）；它们**不能**代替 Android 服务/真机验证。
- `assembleDebug` 成功生成 `app/build/outputs/apk/debug/app-debug.apk`。
- `lintDebug` 0 error；当前本地 6 条、GitHub runner 7 条既有 warning（详见 `BUILD.md`），不要静默新增 error。
- 检查 `git diff --check`；确认没有把测试脚本自动执行的写设备命令混进纯构建流程。

## 2. 历史 APK 和构建产物核验

原历史测试包：

```sh
(cd artifacts && sha256sum -c SHA256SUMS)
```

PowerShell：`Get-FileHash -Algorithm SHA256 artifacts\XiaoyingTools-1.1-local-test.apk`，应等于 `33f3cb893c7ebcb9f2e0019d9adbf76a2e84dc5f9538e8b4079e2f9585a49ae1`。

新 APK：

```sh
aapt2 dump badging app/build/outputs/apk/debug/app-debug.apk
apksigner verify --verbose --print-certs app/build/outputs/apk/debug/app-debug.apk
sha256sum app/build/outputs/apk/debug/app-debug.apk
```

Windows SDK 用 `$env:ANDROID_HOME\build-tools\35.0.0\` 下的 `aapt2.exe` / `apksigner.bat`，校验和用 `Get-FileHash -Algorithm SHA256`。核对包名 `cn.xiaoying.tools`、versionCode/versionName、min/target SDK、证书指纹、SHA-256。**原 1.1 local-test、CI debug、正式 1.1.1+/1.2.0 是不同签名线**，不能互相覆盖。正式版本证书应为 `CN=Yingge, O=Xiaoying Tools, C=CN`，SHA-256 `5b68eafd2e137f9887c11dbed7d51e25e75dbab213ba6a14724b6ae108b20a21`。

## 3. 应用 UI（不需要 Root 的部分）

- 应用名「小颖工具」，底部 Dock 同时可见「刷新率」「字体」，点击只切换对应页；旋转/重建后页面保持。
- 刷新率页自动列出当前设备支持的固定档和所有动态组合；M332BF 应看到固定 60/120/144/165 和六组动态；其他机型显示自己的档位，不出现硬编码越权档位。
- 顶部标签 `Android / 版本号`（1.2.0 不再是 HyperOS）；顶部大数字为系统报告的刷新率。
- 底部卡片标题必须是 **「刷新率说明」**，说明应准确写：自动读取本机刷新率、固定档在锁屏/省电/发热时不自动取消、动态随触摸回落、停止释放的恢复边界；不出现“关于调度”或“锁屏/省电/发热时暂停”。
- 卡片、渐变、底部 Dock 不遮内容；按钮有回弹/流光和点击反馈；选中档位高亮。
- 字体页仍可见字形预览、导入、本地库、Noto 下载、备份/应用/恢复入口；无字体时提示先选择；错误显示中文。

## 4. Root 实机：刷新率

> 会改变设备状态。先确认用户明确同意并记录当前设置与恢复方式。

### 4.1 只读基线

记录型号、Android/HyperOS 版本、Root 管理器、当前 APK SHA-256，以及 `dumpsys SurfaceFlinger` 中 `activeMode`、`displayManagerPolicy`/`overridePolicy` 的 `physical=[...]`、`debugDisplayModeSetBy*`。先确认屏幕是否 `showing=true`（锁屏）或 `isInteractive`，别把息屏时的 activeMode 当作亮屏体验。

### 4.2 固定档持久与自动恢复（1.2.x 核心验收）

1. 在界面选固定 165。确认 `xPrefs.xml` 写入 `activeLow=activeHigh=165`；亮屏稳定后 SF `activeMode=165`，policy `physical=[165,165]`、无 `overridePolicy`。
2. **熄屏→亮屏→锁屏**：按电源键熄屏 3–5 秒，记录 SF（厂商可能在 off 时将 active 显示为 120，重点看 policy 是否仍 165、无 override）；再唤醒，在回到锁屏界面时立刻采样并在 0.5–1 秒后再采样。应看到 active=165、policy=165；**锁屏界面不能显示已退回系统默认**。1.2.0 M332BF 候选在亮屏首个采样约 110 ms 已 165/165，`showing=true` 时保持。
3. **Battery Saver**：可在已授权机器模拟：
   ```sh
   adb shell dumpsys battery set ac 0
   adb shell dumpsys battery set usb 0
   adb shell dumpsys battery set wireless 0
   adb shell dumpsys battery set status 3
   adb shell cmd power set-mode 1
   # 观察 "Battery Saver is currently: ON" 与 SF 165/165
   adb shell cmd power set-mode 0
   adb shell dumpsys battery reset
   ```
   测试结束必须恢复。若设备实际关闭充电或拔不掉线，以真正的开关为准，模拟仅证明系统开关状态。
4. **热状态**：仅做可逆的软件覆盖，不制造真实过热：
   ```sh
   adb shell cmd thermalservice override-status 3
   # dumpsys thermalservice -> Thermal Status: 3；SF 应为 165/165
   adb shell cmd thermalservice reset
   ```
   真实发烫/长时间高刷压力仍须单独记录，不要把 override 说成真实热测试。
5. **外部改档自愈**：保持 App 服务在运行，用 *用户明确同意的测试命令* 把模式改为 60（M332BF SF id 0）或别的已存在模式；1.2.0 应在数秒内检测到并恢复固定 165/policy 165（候选约 1.36 s）。随后确认不会无限循环重复 `setDesiredMode`。
6. **进程与偏好**：`kill -9` App 进程后，Keeper 会拉起前台服务并重新核验；用 `ps -A -o PID,PPID,UID,NAME,ARGS | grep xy-keep/keep.sh` 确认 Keeper。注意：**从最近任务划掉后立刻锁屏**的过渡可能回落/延迟，见 4.3 第 4 条；1.2.2 起保持操作推荐用“右滑隐藏到后台”。1.2.0 的历史结果（START_STICKY 不自动重启）已被 1.2.1 取代。显式“停止并释放”会清掉 active prefs 并退出 Keeper，重启 App 不应再自动越权重锁。
7. **停止**：点“停止并释放”后应看到 active prefs 被删、SF 退出固定范围（可能仍为灵活模式，必要时重启复原）；再次选择固定档应能恢复。停止/失败/重试不能留下无人管理的旧 Engine 或把新选择覆盖。
8. **重启手机**尚未自动验收：当前无 boot receiver；重开 App 才会按保存的选择恢复。若未来新增开机恢复，必须单独验证 FGS 限制与恢复动作。

### 4.3 右滑隐藏与退出保持（1.2.2 核心验收）

1. **右滑/返回隐藏到后台**：固定 165，Activity 前台时从屏幕边缘向内右滑（系统返回手势），或按返回键，或点 Hero 区「隐藏到后台」。预期：`mCurrentFocus` 回 launcher；`dumpsys activity recents` **不再有** `cn.xiaoying.tools`；**同一 PID 仍在**，`RateService isForeground=true`、`startRequested=true`；Keeper 进程仍在；通知显示“固定 165 Hz · 已核验 165 Hz”且有「打开小颖工具」「停止并释放」两个 action；SF active/policy=165/165。不要只看“回到桌面”就算通过，必须确认 task 已移出 recents 且进程没被换掉。
2. **通知栏返回**：展开通知栏，点通知正文（或 action「打开小颖工具」）→ `mCurrentFocus=cn.xiaoying.tools/.MainActivity`，仍为 165/165。若 Activity 已被 `finishAndRemoveTask` 销毁应重建。测试完成后再点「隐藏到后台」或右滑把任务移走。
3. **隐藏后锁屏/亮屏**：右滑隐藏（确认进程未死）→ 息屏 3 秒 → 唤醒并每 ~150 ms 采样；1.2.2 最终候选的 18 个采样在 140–2578 ms 全部为 `active=165.00Hz / policy=165–165 fixed`，无灵活区间；锁屏 `showing=true` 时仍是 165/165；通知“息屏保持”。PID 应保持不变（不是 Keeper 重拉的）。
4. **从最近任务划掉（Keeper 自动恢复，不推荐用于保持）**：打开 Activity → Recents → 上滑划掉卡片，日志会出现 `am_kill ... SwipeUpClean`，Recents 无任务。1.2.1 曾验证 Keeper 存活并约 3.5 秒后拉起；但 1.2.2 调试中**多次复现**“划掉后立刻锁屏，亮屏后短时 active=120 / policy 0–120，或解锁后才恢复”。它只能算强制清理后的尽力恢复，不能冒充“无感保持”验收；不要在这里判通过后再宣称用户不会看到回落。
5. **停止并释放必须彻底**：点它后 3 秒与 8 秒后，`activeLow/High` 不存在、Keeper 进程不存在、无 RateService、SF 不再固定（可能灵活/60 Hz）；8 秒内不得自动复活。再点固定 165 应重新创建 Keeper 并恢复。
6. **尊重系统强制停止**：执行前确认已备份偏好；`adb shell am force-stop cn.xiaoying.tools`（或用户从系统设置点强制停止）。4 秒与 8 秒后 app PID 和 Keeper 都应消失，`dumpsys package` 显示 `stopped=true`，且不能自动拉起；此时偏好可能还在，重新打开 App 才恢复 165。**不能只判 `stopped=true` 就重启**（MIUI SwipeUpClean 也 set stopped=true，但 exit-info description 是 SwipeUpClean；真正 force-stop 的 description 不是）。
7. **停止/清理后的守护**：清除应用数据或卸载后 Keeper 应退出（prefs/包路径消失）；重启手机后没有开机自恢复，要另记未验收。不要把 Keeper 当做系统保证。
8. **查看失败日志**：`adb logcat -v time -s XiaoyingRate:E` 应有异常栈；若出现“Root shell 已退出”且栈在 `Keeper.ensure → Engine.run`，优先检查是否在持久 Root shell 的命令里用了 `exit`（见 HANDOFF 的教训）。
9. **不要用亮屏广播强行重核验**：1.2.2 调试曾加 `SCREEN_ON`/`USER_PRESENT` receiver，未稳定解决划掉+锁屏的过渡，且 `SCREEN_ON` invalidate 会让稳定的隐藏流程出现约半秒 policy 0–165；已撤回。复核 UI 隐藏流程时如果看到 policy 0–165/0–120，先查是否又加回了这类重锁逻辑。

### 4.4 动态档、例外与通知

1. 选 60–165（或本机一对低/高档），静止至少 3 秒应走 low，注入触摸/滑动后应升 high，再静止 3 秒回 low；分别记录 SF active/physical，不把 Settings/顶部数字当唯一证据。
2. 已识别游戏/手动例外：进入应 release/让出，退出应自动恢复固定或动态；记录前台包名。无对应游戏则记未覆盖。
3. 通知权限拒绝/授予、通知栏“停止并释放”、锁屏通知、省电/热切换下界面与前台服务状态。1.2.1 只验证了授予权限后的基本通知；通知权限拒绝、从通知动作停止等分支尚未逐一验收。
4. 快速连续点不同档位、停止再开、切换动态/固定、失败重试后仍对应最后一次选择；1.2.x 尚未做完整压力回归。

## 5. 其他机型/系统适配验收

1. 先记录 `getprop ro.product.model`、`ro.build.version.sdk`、厂商 ROM 版本；检查是否有 Root。1.2.0 不再有型号白名单，但**有 root 和有 SurfaceFlinger 接口不是一回事**。
2. 只读采集 `dumpsys SurfaceFlinger`（必须能看到 `activeMode`/`displayModes` 的 resolution 与 vsyncRate/refreshRate）和屏幕实际分辨率；对照 UI 自动列出的固定档是否与系统真实支持一致。
3. 先备份可恢复状态，再仅测试一个固定档和一个动态上下限：用 `dumpsys SurfaceFlinger` 验证 active=165/目标、`physical` 固定范围（或你的系统等效字段）、`overridePolicy` 状态；测试“停止并释放”能回到系统控制。不要在不能恢复的未知 ROM 上直接切高刷。
4. 如果接口不生效：保留 `dumpsys` 输出、`cmd display get-user-preferred-display-mode`、系统 Settings 值与错误提示，提交适配请求；当前没有针对 ColorOS/OriginOS 等的 OEM 适配器，不要假称已支持。
5. 其他机型结果请新建 `docs/evidence/<日期>-<机型>-v<版本>.md`，包含 APK SHA-256、命令输出与未覆盖项，不改历史证据。

## 6. Root 实机：字体（仍限定 M332BF）

> 字体写入改变真实系统主题文件。不要拿用户现有字体做无关测试；先确认备份与路径。

1. 有效 TTF/OTF/TTC 首字面、损坏/截断、缺中文字形、>80 MB、<1 KB；重复导入、取消选择、无网/断网、在线哈希变化。
2. 确认 1.0 的 `Prefix string too short` 不再出现（1.1 改为 `xyfont-` 前缀）；下载→保存→预览→字形抽查都实测后才算通过。
3. 先在临时目录验证首次备份不被覆盖、失败不改目标、权限/属主/SELinux 上下文、失败清理；真实替换前记录原始哈希/属主/权限/上下文与备份。
4. 经用户明确确认后应用：`cmp`/哈希、`system:system`、`0444`、`theme_data_file`；重启后检查系统与各应用；恢复后再次核对原始状态。不是所有应用都会使用全局主题字体。

## 7. 压力与回归场景

- 动态切档时锁屏/解锁、切换前台、打开省电、拔插充电；测试后恢复系统状态。
- 快速 `start → start → stop → start`、服务错误重试、进程被杀再打开、Activity 旋转/销毁。
- 连续锁屏/亮屏 20+ 次观察是否有模式漂移、资源泄漏或 `setDesiredMode` 高频重复；这是 1.2.0 后仍建议做的耐久性测试。
- 系统升级/重启后重新做只读基线，不要假定上一版兼容。

## 8. 结果记录模板

放在 issue、PR 或新的 `docs/evidence/` 文件中；历史证据不覆盖。

```text
日期/时间（带时区）：
提交/版本/APK SHA-256：
设备型号 / codename / Android / API / ROM：
Root 管理器及版本：
初始状态（SF 字段、Settings、字体哈希、screen/keyguard 状态）：
执行步骤和命令（原样）：
观察结果（带时间点的输出、截图路径）：
与期望的差异：
恢复动作与最终状态：
未覆盖/无法验证的内容：
执行人是否确认可以重启手机：
```

只有实际观测写进“已验证”；失败留下输出和复现步骤。
