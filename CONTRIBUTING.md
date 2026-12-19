# 参与维护

「小颖工具」的刷新率在 Xiaomi M332BF / Android 17 上已实测，1.2.0 起按本机显示模式自动探测，其他机型的 OEM 兼容性需逐机验证；字体仍只适配 M332BF / HyperOS。任何改动都以**不误导、不破坏设备恢复能力、不泄漏密钥**为前提。

## 快速开始

1. 阅读 [`AGENTS.md`](AGENTS.md)（跨 AI 规则）、[`docs/HANDOFF.md`](docs/HANDOFF.md)（证据和现状）、[`docs/ROADMAP.md`](docs/ROADMAP.md)（待办）。
2. 配置 JDK 17 与 Android SDK 35，按 [`docs/BUILD.md`](docs/BUILD.md) 运行：
   ```sh
   ./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug :app:lintDebug
   ```
3. 一次选择一个小任务，在 issue/PR 写清编号、目的、验收方式和未验证项。
4. 涉及真机时按 [`docs/TESTING.md`](docs/TESTING.md) 记录设备、系统、APK SHA-256、步骤、输出和恢复结果；没有真机就明确标为待验收。
5. 提交前检查 `git diff --check`，确保没有签名密钥、密码、token、用户数据、下载字体、构建产物或日志。

## AI 协助开发

可以直接使用 [`docs/AI-WORKFLOW.md`](docs/AI-WORKFLOW.md) 的提示词；规则以 `AGENTS.md` 为唯一来源。新发现的事实写回仓库（交接、路线图、测试记录），不要依赖某个 AI 会话的记忆。

## 发布

不要未经维护者明确要求创建 Release 或推送版本标签。完整签名、Secrets、版本递增与回滚流程见 [`docs/RELEASING.md`](docs/RELEASING.md)。

## 许可

项目源码采用 [`MIT License`](LICENSE)。提交贡献即表示你有权提供该内容，并同意按 MIT 许可证随项目分发；请保留第三方来源与许可证说明，不要把不含许可授权的字体、图片或代码带入仓库。
