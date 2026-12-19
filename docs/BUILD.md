# 构建与本地检查

## 版本矩阵

| 组件 | 版本 |
| --- | --- |
| JDK | 17（GitHub Actions 用 Temurin） |
| Gradle Wrapper | 8.9，发行包 SHA-256 固定在 `gradle/wrapper/gradle-wrapper.properties` |
| Android Gradle Plugin | 8.7.3 |
| compileSdk / targetSdk | 35 |
| minSdk | 31 |
| Build Tools | 35.0.0 |
| 运行时依赖 | 无第三方库 |
| 测试库 | JUnit 4.13.2（仅 JVM 单元测试） |

仓库带有 `gradlew` / `gradlew.bat` 和 `gradle-wrapper.jar`，不需要全局安装 Gradle。Android Studio 可以直接打开仓库根目录；命令行和 CI 是等价的。

## 一次性环境配置

需要 JDK 17、Android SDK Platform 35、Build Tools 35.0.0。通过 SDK Manager 或 Android Studio 安装：

```sh
sdkmanager 'platforms;android-35' 'build-tools;35.0.0'
```

Linux / macOS：

```sh
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/android-sdk
export ANDROID_SDK_ROOT="$ANDROID_HOME"
```

Windows PowerShell：

```powershell
$env:JAVA_HOME = 'C:\path\to\jdk-17'
$env:ANDROID_HOME = 'C:\path\to\android-sdk'
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
```

也可以创建被 `.gitignore` 忽略的 `local.properties`，写入 `sdk.dir=...`。不要提交本机路径、SDK 或 JDK。

## 最低验证命令

```sh
# Linux / macOS
./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug :app:lintDebug
```

```powershell
# Windows PowerShell
.\gradlew.bat --no-daemon :app:testDebugUnitTest :app:assembleDebug :app:lintDebug
```

含义：

- `testDebugUnitTest`：运行 JVM 测试（当前 19 个，覆盖模式/范围解析、策略、字符串辅助、刷新率选项生成、Keeper 脚本边界和在线字体源校验，不是 Android 真机测试）。
- `assembleDebug`：生成 `app/build/outputs/apk/debug/app-debug.apk`。
- `lintDebug`：Android lint；当前要求 0 error。非阻断 warning 见下（本地 6 条，GitHub 上 7 条）。

清理后重建：

```sh
./gradlew --no-daemon clean :app:testDebugUnitTest :app:assembleDebug :app:lintDebug
```

报告通常位于 `app/build/reports/lint-results-debug.html` 和 `app/build/reports/tests/testDebugUnitTest/index.html`。`app/build/` 永不入库。

## Windows 与中文路径

本仓库的原始工作目录在含中文的路径。AGP 对非 ASCII 路径有单独检查；[`gradle.properties`](../gradle.properties) 已设置 `android.overridePathCheck=true`，在本机实测 `assembleDebug` 和 `lintDebug` 可成功。

但 **Gradle 测试工作进程从中文路径加载测试类可能报 `ClassNotFoundException: cn.xiaoying.tools.CoreLogicTest`**，这不是测试失败。选一个办法重跑：

1. 推荐：把仓库 clone 到纯 ASCII 路径（例如 `C:\src\xiaoying-tools`）再执行上述命令。
2. 或不复制文件，建一个指向同一工作树的 ASCII junction（Windows；创建 junction 通常不需管理员权限）：

   ```powershell
   New-Item -ItemType Junction -Path C:\src\xiaoying-tools -Target 'E:\deepseek\小颖工具'
   Set-Location C:\src\xiaoying-tools
   .\gradlew.bat --no-daemon :app:testDebugUnitTest :app:assembleDebug :app:lintDebug
   ```

   核实 `Target` 确为想构建的目录；删除 junction 只删链接，不删目标文件。GitHub Actions 的 Linux 路径没有此问题。

`local.properties`、`.gradle/`、`**/build/`、日志和工具链目录均在 `.gitignore` 中；不要在提交里补这些文件。

## 当前 lint 状态

2026-12-19 本地整理时，已把 5 个 `WrongConstant` 改为符号常量，`lintDebug` 通过，本地剩余 6 个 warning：

- `DataExtractionRules`：`allowBackup="false"` 在 Android 12+ 的补充规则。
- 3 个 `DrawAllocation`：`Glass.Button.onDraw` 的渐变/数组和 `Glass.Wave.onDraw` 的渐变。
- `ViewConstructor`：自绘 `Glass.Button` 只有 `(Context, String, int)` 构造器。
- `ClickableViewAccessibility`：`Glass.Button` 覆盖 `onTouchEvent` 但未实现/调用 `performClick()`。

GitHub Actions 的 Ubuntu runner 使用更新的 Android SDK 仓库，还会多报 1 条 `OldTargetApi`（`targetSdk 35` 已非当前最新）；所以 2026-12-19 远端 `lintDebug` 是 **0 errors / 7 warnings**，仍通过。升级 targetSdk 涉及行为回归，应按路线图单独评估，不要为了消除 warning 直接改。

这些警告不阻断当前构建；如需处理，按 [`ROADMAP.md`](ROADMAP.md) 的 XY-13 做并人工确认按钮行为。不要简单全局关闭 lint。

## 构建产物核验

安装到真机前至少做静态核验（把路径替换为本机 SDK Build Tools 35.0.0）：

```sh
aapt2 dump badging app/build/outputs/apk/debug/app-debug.apk
apksigner verify --verbose --print-certs app/build/outputs/apk/debug/app-debug.apk
sha256sum app/build/outputs/apk/debug/app-debug.apk
```

PowerShell 对应命令：

```powershell
& "$env:ANDROID_HOME\build-tools\35.0.0\aapt2.exe" dump badging app\build\outputs\apk\debug\app-debug.apk
& "$env:ANDROID_HOME\build-tools\35.0.0\apksigner.bat" verify --verbose --print-certs app\build\outputs\apk\debug\app-debug.apk
Get-FileHash -Algorithm SHA256 app\build\outputs\apk\debug\app-debug.apk
```

确认包名 `cn.xiaoying.tools`、版本和签名符合预期。CI debug 包是由当次临时 debug key 签名，仅适合测试，不保证跨构建升级。

## 签名构建

未配置任何签名环境变量时，`:app:assembleRelease` 产出未签名包 `app-release-unsigned.apk`，不能直接安装。发布签名只从环境变量读取四个值（不要用命令行明文传密码）：

```sh
ANDROID_KEYSTORE_PATH=/secure/path/xiaoying-release.p12
ANDROID_STORE_PASSWORD=...      # 仅放在受保护环境/CI Secret
ANDROID_KEY_ALIAS=xiaoying
ANDROID_KEY_PASSWORD=...        # 仅放在受保护环境/CI Secret
```

本项目用 PKCS12 密钥库：`ANDROID_STORE_PASSWORD` 与 `ANDROID_KEY_PASSWORD` 填同一个密码（JDK 的 PKCS12 不支持单独的 key 密码）。

四项要么全部提供，要么全部不提供；缺项时 Gradle 配置阶段直接报错。四个变量齐全时 `app/build.gradle.kts` 自动创建 `release` 签名配置，`./gradlew :app:assembleRelease` 生成 `app/build/outputs/apk/release/app-release.apk`。

GitHub 发布流程、密钥生成/备份和 Secrets 名称见 [`RELEASING.md`](RELEASING.md)。**不要把 `.jks`、密码、base64 版本或 `.env` 放到仓库、issue、日志或聊天截图中。**

## 常见问题

| 现象 | 处理 |
| --- | --- |
| `SDK location not found` | 设置 `ANDROID_HOME` 或 `local.properties`；确认装了 `platforms;android-35`。 |
| 下载 Gradle/依赖失败 | 确认可访问 Gradle 分发、Maven Central/Google Maven；不要改 Wrapper 校验和绕过安全失败。 |
| `ClassNotFoundException: ...CoreLogicTest`（Windows 中文路径） | 见上文 ASCII 路径/junction，不是测试失败。 |
| lint 报错 `WrongConstant` 等 | 用符号常量并补测试；不要改回数字或关闭检查。 |
| `Release signing requires all of...` | 补齐四个签名环境变量或全部清空做未签名构建；不要混用本地/CI 密钥。 |
| 安装提示签名不一致 | 不是覆盖构建问题：原测试包、debug 包、release 包签名不同。先恢复字体并备份数据，再卸载旧包。 |

## 历史手工构建

原始 1.1 本机测试包由前一位 AI 用 Android 设备上的 AAPT2、zipalign、Linux JDK 17、R8 8.6.27、apksig 8.6.1 手工构建；现在标准 Gradle 工程已基于同一份源码建立，并在本轮成功构建。历史混合工具链路径、下载缓存和测试私钥没有进仓库。原包和来源见 [`PROVENANCE.md`](PROVENANCE.md)。
