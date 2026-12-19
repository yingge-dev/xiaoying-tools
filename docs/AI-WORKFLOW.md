# 跨 AI 协作流程

这个仓库不依赖某个 AI 的聊天记忆。代码、规则、证据、待办和发布方法都在 Git 里，因此 DeepSeek Harness、Claude Code、Codex、Gemini CLI、Cursor 或人工维护者都可以从同一状态接手。

## 规则放在哪里

| 文件 | 用途 |
| --- | --- |
| [`AGENTS.md`](../AGENTS.md) | 唯一的跨工具规则源：必读顺序、产品不可破坏项、设备安全、最低验证、提交红线 |
| [`README.md`](../README.md) | 项目概览、状态、下载/签名说明、人类与 AI 的入口 |
| [`docs/HANDOFF.md`](HANDOFF.md) | “现在有什么/什么真验证过/什么还没验证”的交接快照 |
| [`docs/ROADMAP.md`](ROADMAP.md) | 已排序且可验收的待办，编号 XY-01 起 |
| [`docs/TESTING.md`](TESTING.md) | 本地门禁、APK 核验、实机测试步骤与证据模板 |
| [`docs/BUILD.md`](BUILD.md) | 版本、命令、Windows 中文路径问题、签名环境变量 |
| [`docs/RELEASING.md`](RELEASING.md) | 密钥/Secrets、版本、标签、发布与回滚 |
| `CLAUDE.md`、`GEMINI.md`、`.github/copilot-instructions.md`、`.cursor/rules/…` | 各工具入口，只指向 `AGENTS.md`，不要复制另一套规则 |

如果以后要改变共同约束，只改 `AGENTS.md`；工具入口保持短小。

## 可直接复制的提示词

### A. 第一次接手：先盘点，不改代码

```text
你是这个仓库的新维护者。请完整读取 AGENTS.md、README.md、docs/HANDOFF.md、docs/ROADMAP.md、docs/TESTING.md，然后运行 git status、git log -5 --oneline，浏览 app/src/main/java/cn/xiaoying/tools 下的源码。
请用中文汇报：
1. 项目目标、当前版本、实际适配的设备边界；
2. 哪些结论有本轮/历史/待验收证据，哪些不能宣称；
3. 你现在认为最优先的 3 项工作及原因（引用 ROADMAP 编号）；
4. 本次不要修改任何文件或真实手机状态。若文档有疑点，列出来等我决定。
```

### B. 完成一个小任务

```text
请按 AGENTS.md 的规则，完成 docs/ROADMAP.md 中 [XY-编号 + 名称]。
先复述验收标准和可能影响的行为；阅读相关代码与已有测试；再做一个范围小、可审查的改动。
不要自动修改真实手机的刷新率、Root 或主题字体。需要真机验证的部分标注为待验收，并给出精确步骤。
完成后运行 ./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug :app:lintDebug（若在 Windows 中文路径，按 docs/BUILD.md 处理测试工作进程），检查 git diff --check。
最后写：改了什么、运行了什么及结果、未验证风险、建议下一步；若文档事实变化，同步更新。
```

### C. 代码审查 / 发布前审查

```text
请以严格但务实的代码审查者身份检查当前分支相对 main 的改动。先读 AGENTS.md、docs/HANDOFF.md、docs/TESTING.md 和 docs/RELEASING.md。重点找：破坏双页 UI 或刷新率/字体安全边界、签名/版本不一致、没有证据却声称已验证、Windows 中文路径、CI 工作流失败、泄露秘密或构建产物。
按严重度列问题并附文件和行号；没有发现就明确说没有。不要改文件。不要将纯 lint 通过当成真机通过。
```

### D. 准备发版

```text
请按 docs/RELEASING.md 审查下一次发布：versionCode 是否递增、versionName 与标签是否匹配、CHANGELOG 是否更新、四个签名 Secrets 是否由所有者配置、Release workflow 产物名与 SHA-256、刷新率是否仍为自动探测而字体边界是否仍明确为 M332BF、还有哪些真机项目未验收。
在所有者明确要求前，不要创建标签、推送标签或创建 Release；不要读取或输出任何密钥内容。
```

## 推荐的维护循环

1. **同步**：读规则与交接，检查 `git status`、最近提交，确认没有覆盖未提交改动。跨设备交接前让人类把最新状态 commit/push。
2. **选一项**：从 `ROADMAP.md` 选一个小任务，或在 issue 写清重现与验收。先说明“不做什么”。
3. **复现/定位**：对 bug 先写可重复的 JVM 测试或明确实机步骤；对设备策略先只读采集，不要直接试切档。
4. **改动**：保持 UI、固定命令集合、签名、备份保护等约束；如果改变行为，补相应测试和验收步骤。不要把重构和新功能混在同一个大提交。
5. **本地验证**：运行最低门禁，检查 `git diff --check` 和 `git diff --cached`。需要时用 `android.overridePathCheck` 仅帮助构建，不可掩盖测试环境问题。
6. **真机验证（如果适用）**：人类明确同意后，记录 APK SHA、设备/系统、基线、步骤、输出与未覆盖项。失败也是证据，不要改写成成功。
7. **文档与提交**：更新 `CHANGELOG.md`（用户可见或构建变更）、`HANDOFF.md`（证据/风险变化）、`ROADMAP.md`（完成/新增/重排）；提交信息说明动机与验证。小步提交，不用 force-push 改写共享历史。
8. **集成**：优先 PR + CI；合并后确认 `Android CI` 成功。真正发布交给 [`RELEASING.md`](RELEASING.md) 的标签流程，不把日常 debug Artifact 当正式版。

## 给下一位 AI 的交接

每次结束工作，用以下四行收尾，最好写进 PR 或提交说明：

- **改动**：一句话 + 文件/行为范围。
- **已验证**：运行的命令和结果；真机证据链接/home（含设备、版本、APK SHA）。
- **未验证/风险**：具体缺口，不写空泛的“需进一步测试”。
- **下一步**：一个明确可接手的任务或命令；如果是阻塞，写清需要谁提供什么。

不要依赖“我之前的聊天记录”。如果不写进仓库，下一位 AI 看不到。历史证据与新证据分开放，不覆盖旧文件。
