# 验证清单

验证结果按强度记录：**静态检查 / JVM 单元测试 / APK 构建与签名核验 / 真机只读观察 / 真机主动操作**。低一级的结果不能替代高一级。每次真机测试前先确认手机、系统、Root 管理器、APK 版本与 SHA-256，并取得设备持有者同意。

## 1. 每次代码改动的最低门禁

```sh
./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug :app:lintDebug
```

Windows 用 `.\gradlew.bat`；若在含中文的路径下测试器报 `ClassNotFoundException`，按 [`BUILD.md`](BUILD.md) 换 ASCII 路径或 junction 再跑。

通过标准：

- `testDebugUnitTest` 全部通过（当前 7 个纯 JVM 测试）。
- `assembleDebug` 成功生成 `app/build/outputs/apk/debug/app-debug.apk`。
- `lintDebug` 0 error；warning 数量和新增项要有意识，不要静默忽视新增 error/warning。
- 检查 `git diff --check`；确认没有改动真实手机的脚本被自动执行。

## 2. 历史 APK 和构建产物核验

历史原包的 `artifacts/SHA256SUMS` 记录：

```sh
(cd artifacts && sha256sum -c SHA256SUMS)
```

PowerShell：

```powershell
Get-FileHash -Algorithm SHA256 artifacts\XiaoyingTools-1.1-local-test.apk
# 应等于 33f3cb893c7ebcb9f2e0019d9adbf76a2e84dc5f9538e8b4079e2f9585a49ae1
```

新构建的 APK：

```sh
aapt2 dump badging app/build/outputs/apk/debug/app-debug.apk
apksigner verify --verbose --print-certs app/build/outputs/apk/debug/app-debug.apk
sha256sum app/build/outputs/apk/debug/app-debug.apk
```

用 Windows SDK 时把 `aapt2` / `apksigner` 写为 `$env:ANDROID_HOME\build-tools\35.0.0\` 下的 `.exe` / `.bat`，校验和用 `Get-FileHash -Algorithm SHA256`。检查包名、versionCode/versionName、min/target SDK、签名证书和 SHA-256。Debug 签名与原测试包的签名不同，不能拿 debug 包覆盖更新原包。

## 3. 应用 UI（不需要 Root 的部分）

- 应用名为「小颖工具」，启动后底部 Dock 同时可见「刷新率」「字体」两项。
- 点「刷新率」只展示刷新率页，点「字体」只展示字体页；两页不挤在一起，旋转/重建后当前页保持。
- 卡片、渐变背景正常，底部 Dock 不遮内容；不同屏幕缩放下可滚动。
- 按钮按下有回弹、选中态和短暂流光，点击后有文字反馈；选择某个档位后对应高亮。
- 字体页：字形预览、导入、本地字体库、Noto 下载、首次应用、检查备份、恢复入口均可见可点；无字体时点击应用应提示先选择字体。
- 权限拒绝、无网络、文件不存在、字体损坏等错误要出现中文提示，不应静默失败。

这些项目需要安装到目标机或可用的 Android 环境人工确认；当前仓库没有 UI 自动化测试。

## 4. Root 实机：刷新率（会改变设备状态）

> 只允许在用户明确同意、了解恢复方法、保存好工作后执行。先记录现状。不要用日常主力使用时机做破坏性试验。

### 4.1 只读基线

1. 记录手机型号、Android/HyperOS 版本、Root 管理器和授权状态。
2. 通过 Root 读取并保存 `dumpsys SurfaceFlinger`（至少 `activeMode`、`physical=[...]`、`debugDisplayModeSetBy*`、`overridePolicy`、`displayManagerPolicy`）、`dumpsys display` 的显示模式记录、相关 Settings 值。
3. 若运行 `tools/device-tests/Probe.java`，确认它不在 APK 内、会主动切档并滑动，只可在允许的页面执行。
4. 记录起始 APK 的 SHA-256 和开始时间；不要将 Settings 值当成实际模式。

### 4.2 固定档与动态范围

1. 固定 60 / 120 / 144 / 165，各用 `dumpsys SurfaceFlinger` 确认 `activeMode`、`vsyncRate` 和 `physical`，每个档位至少稳定观察几秒，而不只看 Settings 或顶部数字。
2. 六组动态范围（60–120、60–144、60–165、120–144、120–165、144–165）分别做：静止至少 3 秒 → 滑动并采样 → 再静止至少 3 秒。记录闲置→交互→闲置的切换和目标 `physical` 范围。
3. 在桌面、非视频列表、视频详情页的播放与滑动评论分别验证；视频源 fps 与屏幕 Hz 分开记录。
4. 连续快速点不同档位或停止/再启动，确认只有一个有效调度、最终状态对应用户最后一次请求，不出现旧回调抢占。
5. 停止、强停、进程被杀后重新读取 SF 与 Settings；记录残留标记。完整清除 DebugEnhance 可能必须重启手机，**重启前先告知设备持有者**。
6. 如需核对原测试包与新的 APK：不覆盖安装（签名不同），先恢复已更换字体并保存数据，再卸载旧测试包、安装新包。

历史参考记录：[`refresh-range-evidence.txt`](refresh-range-evidence.txt) 只覆盖引擎探针六组范围；不能代替本节全部项目。

### 4.3 暂停、例外与通知

1. 自动识别游戏及手动例外应用：进入时暂停强制切档，退出后自动恢复；分别记录最终读数与前台包名。没有游戏安装时标记“未覆盖”，不要臆测。
2. 锁屏、省电模式、SEVERE 及以上热状态时暂停，解除后恢复；热状态不可人为制造时只记录实际可测部分。
3. 拒绝通知权限后仍检查前台服务和操作反馈；授予权限后检查通知栏“停止调度”可用。
4. 强杀应用、从最近任务移除、服务系统回收后检查是否残留调度或策略标记。

## 5. Root 实机：字体

> 字体写入会改变真实系统主题文件。不要拿用户现有字体做无关测试；先在临时路径或用户明确同意并已有备份的情况下做。

### 5.1 导入与预览

1. 有效 TTF、OTF、TTC 首字面、损坏或截断文件、缺少中文字形的字体、>80 MB 文件、<1 KB 文件。
2. 重复导入同一字体、从本地库选择、取消文件选择、无网络、下载中断、在线源哈希变化；在线失败不得留下伪成功或损坏字体。
3. 1.0 的 `Prefix string too short` 应不再出现（1.1 把临时前缀改为 `xyfont-`），但必须实际跑过下载→保存→预览→字形检查才算验证。
4. 抽查通过不等于全字库覆盖；缺字时显示“仅预览”，不可应用。

### 5.2 备份、应用与恢复

1. 先在临时目录验证事务：首次应用时备份不被后续应用覆盖；失败时目标字体不变；临时文件清理；正确处理权限/属主/SELinux 上下文。
2. 真实替换前确认当前主题字体通道符合 `GUARD`，记录原始文件哈希、属主、权限、SELinux 上下文和备份位置/哈希。
3. 经用户明确确认后应用字体：核对当前目标与所选字体 `cmp` 一致，`system:system`、`0444`、`theme_data_file` 上下文。
4. 重启后检查系统界面与第三方应用；并非每个应用都使用全局主题字体，不能宣传“所有应用必然变化”。记录实际观察到的应用和例外。
5. 选择“恢复首次备份”：再次核对哈希、权限、上下文、重启效果，确认原始字体回到原状态。
6. 若中途失败或权限/上下文不符，记录原始输出并恢复；不要继续覆盖。

## 6. 压力与回归场景

- 动态切档时同时锁屏/解锁、切换前台应用、打开省电模式、拔插充电线（按实际触发情况）。
- `start → start → stop → start` 高速重复；服务失败后再次启用。
- 下载大字体时旋转、切后台、返回，再检查是否能恢复；Activity 销毁后旧任务不得崩溃。
- 重新启动手机或升级系统后，重新运行只读基线并确认适配仍成立；不要假定 HyperOS 升级前后行为一致。

## 7. 结果记录模板

放在 issue、PR 或新的 `docs/evidence/` 文件中；不要修改历史记录冒充新证据。

```text
日期/时间（带时区）：
提交/版本/APK SHA-256：
设备型号 / codename / Android / API / HyperOS：
Root 管理器及版本：
起始状态（SF 字段、Settings、字体哈希）：
执行步骤和命令（原样）：
观察结果（带时间点的输出、截图路径）：
与期望的差异：
恢复动作与最终状态：
未覆盖/无法验证的内容：
执行人是否确认可以重启手机：
```

只有实际观测到的结果才能写进“已验证”；测试失败就留下失败输出与复现步骤。
