# 小颖工具：所有 AI / 开发者的共同约定

本文件是跨工具的唯一规则入口。DeepSeek Harness、Codex、Claude Code、Gemini CLI、Cursor、GitHub Copilot 等都应先读这里；工具专用文件只负责指向本文件。

## 接手前必须做

1. 依次阅读 [`README.md`](README.md)、[`docs/HANDOFF.md`](docs/HANDOFF.md)、[`docs/ROADMAP.md`](docs/ROADMAP.md) 和 [`docs/TESTING.md`](docs/TESTING.md)；按任务再读相关源码与文档。
2. 检查 `git status`、最近几次提交和当前分支；不要覆盖他人未提交的改动。
3. 明确区分三种信息：**本轮已验证**、**上一轮留下的历史证据**、**尚未验收的推测**。只能按证据等级陈述，不得把“构建通过”说成“手机实测通过”。
4. 范围不明确时，先说明你理解的目标、要改的文件和验证方法；选择 `docs/ROADMAP.md` 中一项可交付的小任务，不要顺手重写整个应用。

## 不能破坏的产品行为

- 应用名「小颖工具」，中文界面，底部 Dock 保持「刷新率」「字体」两个独立页面，不能挤成一页。
- 保留玻璃视觉、按压回弹与短暂流光反馈。当前只是视觉玻璃效果，没有实时背景模糊。
- 固定档为 60 / 120 / 144 / 165 Hz；动态组合为 60–120、60–144、60–165、120–144、120–165、144–165 Hz。
- 动态模式是 APK 前台服务根据交互时间主动调度，不是改硬件 LTPO，也不能在说明里这样宣传。
- 当前刷新率直切只适配 Xiaomi M332BF / Android 17。SurfaceFlinger 模式 ID 要在运行时解析，不能写死映射顺序。
- 字体优先 TTF / OTF / TTC 首字面；首次应用前备份，保持“仅首次备份不被覆盖”，支持恢复。不要把局部字形抽查说成完整字库覆盖。
- “停止并释放”可能仍留下灵活调度；完整恢复小米原策略可能需手动重启。不能把 `release()` 返回成功当成恢复出厂策略。

## 真机与安全边界

- 纯源码、构建或文档改动不得自动改动真实手机的刷新率、Root 设置或主题字体。
- 任何会写设备状态的操作必须先得到用户明确同意；先读代码、保留原始状态、记录恢复方法。不要拿用户现有字体做无关测试。
- 不把 Settings 上限、`cmd display` 首选模式、`Parcel(NULL)` 单独当作实际生效证据。刷新率要看 SurfaceFlinger 的 activeMode / physical 范围并记录时间点。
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
