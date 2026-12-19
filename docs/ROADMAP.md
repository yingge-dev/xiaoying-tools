# 开发路线图

> 快照：2026-12-19，应用 1.1.1。按“先让工具在目标机上可靠、可恢复、可安全更新”，再扩功能排序。
>
> 用法：一次选一个任务，在 issue/PR 写明编号；完成标准不只是“代码写完”，而是对应证据齐全。未经真机测试的勾选必须改成“待验收”。复审后可修改优先级。

## P0：先补齐可靠性与发布闭环

### XY-01 完成 APK 前台服务端到端验收

- **现状**：引擎探针和一次启动记录存在；服务完整生命周期未验收。
- **涉及**：`RateService.java`、`Engine.java`、`MainActivity.java`（通知/权限/停止）。
- **验收**：在目标机记录固定四档、六组动态、快速连点、停止再开、锁屏/省电/严重热、游戏和手动例外进出、通知权限拒绝、强停/进程被杀；每项有 SurfaceFlinger 到点读数、APK SHA-256 和恢复结果。
- **注意**：热状态很难按需触发，不能伪造；至少列出未覆盖项。可能需要重启手机才能清理 SF 标记，重启前征求同意。

### XY-02 研究并验证更可靠的显示策略恢复

- **现状**：`release()` 可能留下 `DebugEnhance`，最后转入灵活调度；完整原生策略可能需重启。
- **涉及**：`Engine.release()` 与目标 HyperOS 的 SurfaceFlinger 行为。
- **验收**：用只读采集和可恢复的小实验，对比重启前后 `debugDisplayModeSetBy*`、`overridePolicy`、`displayManagerPolicy`、`activeMode`、`physical`；若找不到无需重启的清除方法，就把“需要重启”做成明确、可验证的 UI 提示与测试记录，不要只返回成功。

### XY-03 验证并加固字体备份、应用、恢复事务

- **现状**：1.1 修复临时文件前缀并固定在线哈希；真实替换/恢复全链路仍未验收。
- **涉及**：`Fonts.java`、`MainActivity.java` 的确认流程。
- **验收**：先在临时目录测试首次备份不被覆盖、校验失败时目标未变、SELinux 上下文/属主/权限正确、重启后的系统与应用效果、恢复后原始哈希一致；至少覆盖 TTF、OTF、TTC 首字面、损坏/截断、缺中文字形和 >80 MB。真实覆盖用户字体前明确确认。

### XY-04 完成 release 签名与首个正式包

- **现状**：已有 `release.yml` 与 Gradle 环境变量签名支持；仓库没有密钥，还未实际发布。
- **涉及**：`docs/RELEASING.md`、`app/build.gradle.kts`、GitHub Secrets。
- **验收**：所有者离线保存密钥与密码；四个 Secrets 配置齐全；标签触发 `Release signed APK` 成功；`apksigner verify`、`versionName`/`versionCode`、SHA-256 和 Release 资产一致；确认能否从原测试包迁移（签名不同需卸载重装）。

### XY-05 验证 CI 与发布工作流本身

- **现状（2026-12-19）**：`Android CI` 已在 `main` 通过（run 50413330048）；7 个 JVM 测试通过、lint 0 error / 7 warning，已下载 debug artifact 核对 SHA-256。首次远端运行在 `setup-android@v3` 的 `sdkmanager tools` 失败，已合并 v4 修复并更新主要 actions 版本。发布工作流只做了本地签名构建验证，尚未在 Actions 上实际执行。
- **剩余验收**：配置所有者签名 Secrets 后，对 `Release signed APK` 做一次真实（或临时私有仓库的）端到端运行，核对签名、APK 哈希、Release 资产和标签。不要把此次 CI 通过外推为 release 工作流已跑通。

## P1：正确性与可维护性

### XY-06 统一刷新率读数的来源和时间点

- **现状**：顶部数字每 450 ms 读 framework `Display.Mode`；“核验读数”是独立的 SF 快照，可能不同。
- **验收**：明确显示读数的来源和时间戳，避免把“上次核验”当实时；验证动态切档时不会误导。先确认 framework 与 SF 不一致是否故意展示，再改 UI。

### XY-07 审阅并测试 Engine 子进程超时和清理

- **现状**：`Engine.run()` 的 `poll(wait)` 是每行等待而非整条命令总时限；EOF/超时后 reader/队列/进程状态没有覆盖测试；`Root.run()` 读取线程 join 2 秒。
- **验收**：针对超时、截断、命令卡住、重复 close 写可重复的 JVM/可模拟测试或在目标机的记录；修复要有边界，不改变固定内部命令集合。避免为“更优雅”重写整个 Root 通道。

### XY-08 压力测试 RateService 的请求/停止/销毁竞态

- **现状**：单线程静态队列、`request` 版本号、递归 `schedule` 与 `onDestroy()` 的清理路径较紧；旧错误回调可能走 `finish()` 释放共享 Engine；`stop` 在无 Engine 时也先创建/校验 Root shell。
- **验收**：压力验证快速 `start → start → stop → start`、失败分支、强制销毁、Activity 杀死重开；确认只有当前请求可改变最终状态，旧 Engine 不泄漏、不错误清除新配置。暴露的问题按复现逐个修，不凭想象重写。

### XY-09 让版本名只有一个来源

- **现状**：`MainActivity` 顶部版本号写死（当前 `HyperOS / 1.1.1`），Gradle `versionName`、文档和 CHANGELOG 另有值。
- **验收**：构建时从单一配置生成 UI 版本（注意 AGP BuildConfig 默认关闭），避免为取版本引入大依赖；保留中文界面。新增测试或构建断言保证 `versionName` 一改即同步。

### XY-10 提升游戏与前台应用识别的可解释性

- **现状**：合并 `CATEGORY_GAME`、旧 `FLAG_IS_GAME` 与少量硬编码包名；手动例外由用户选。没有实际游戏进出回归记录。
- **验收**：在目标机验证已识别的游戏及手动例外；对未标记游戏明确提示“需手动加入”；考虑把内置包名表与识别来源集中，便于更新，不承诺覆盖所有游戏。

### XY-11 用适配层明确设备边界（仅在有真实需求时）

- **现状**：型号、SDK、分辨率、fps 集合、字体通道都写死。
- **验收**：先只读采集另一台真机的 `dumpsys display/SurfaceFlinger` 与可恢复路径，再抽象机型适配表；新设备必须有独立恢复与字体路径验证，未验证前 UI 明示不支持，不能只删掉型号检查。

## P2：工程质量与体验

### XY-12 将可测试纯逻辑拆分并扩充测试

- **现状**：7 个 JVM 测试固定在解析辅助逻辑；`Engine` 构造器与 Android 环境耦合，服务/字体无自动化测试。
- **验收**：优先提取无副作用的小块（策略判定、字体头校验、版本/档位校验等），为真实边界与回归写测试；不为了覆盖率大拆类导致行为漂移。

### XY-13 处理非阻断 lint 警告与无障碍

- **现状**：本地 6 个 warning：`DataExtractionRules`、3 个绘制期间分配对象（`DrawAllocation`）、自定义 `ViewConstructor`、`Button.onTouchEvent` 未实现/调用 `performClick`（`ClickableViewAccessibility`）。CI 因 SDK 仓库更新多 1 个 `OldTargetApi`（targetSdk 35）；更新 targetSdk 要单独做回归，不应为了清零警告顺手改。
- **验收**：逐项处理或有理由抑制；确保回弹/流光仍正常。`performClick` 可改善无障碍，但改按钮触控后需人工 UI 验证。不要用全局关闭 lint 代替。

### XY-14 固定在线字体到明确上游提交并完善许可说明

- **现状**：从 `google/fonts` 的 `main` 拉文件并用固定 SHA-256 校验；哈希变化时会拒绝下载。
- **验收**：在合规许可下选一个稳定引用，记录提交或版本、SHA-256、OFL/TTF 许可获取方式；保留哈希失败提示，不往仓库提交字体二进制。

### XY-15 完善发布证据与维护自动更新

- **现状**：历史证据只有一个 txt；Actions 构建保留 14 天；Dependabot 月更。
- **验收**：为每次发布保留标签、APK SHA-256、签名证书指纹、CI URL 与真机结果索引；Dependabot PR 仍按最低门禁构建并人工评估 AGP/Gradle/JDK 兼容性，别盲目合并大版本。

## 每次选任务时

- 在 PR/提交中写 `Closes #...` 或引用 issue；保持 diff 小，先更新测试/证据再改行为。
- 不要同时做“重构 + 新功能 + 改设备策略”；否则无法判断回归来源。
- 若任务需要写真实手机而当前无设备或用户未授权，选择可离线验证的任务，并把阻塞写清楚。
