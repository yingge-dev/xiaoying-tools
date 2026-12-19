# 发布与签名

本项目把日常测试构建和正式发布分开：`Android CI` 只产出一个 14 天有效的 debug 测试包；推送版本标签才触发 `Release signed APK`，用固定的发布密钥签名并创建 GitHub Release。不要拿 debug 包当正式更新。

## 当前发布状态

- 当前正式版：2026-12-19 发布 [`v1.3.0`](https://github.com/yingge-dev/xiaoying-tools/releases/tag/v1.3.0)（`versionCode=7`）：[Release workflow run 50428734495](https://github.com/yingge-dev/xiaoying-tools/actions/runs/50428734495) 成功；[Android CI run 50428649673](https://github.com/yingge-dev/xiaoying-tools/actions/runs/50428649673) 也成功；`XiaoyingTools-1.3.0.apk` SHA-256 `a81e9d9d9b814c64d80ce61a4019793cac2e5ef45ce24ccb5cbfc88ffc1bcdc4` 与 `SHA256SUMS.txt` 一致，`apksigner` 通过，仍为同一 `5b68…` 证书；已通过 root `pm install -r` 安装到 M332BF 真机，从 v1.2.2/v1.2.1/v1.2.0/v1.1.1 可直接升级。
- 上一版：2026-12-19 发布 [`v1.2.2`](https://github.com/yingge-dev/xiaoying-tools/releases/tag/v1.2.2)（`versionCode=6`，[Release workflow run 50426688509](https://github.com/yingge-dev/xiaoying-tools/actions/runs/50426688509) 成功）；更早为 [`v1.2.1`](https://github.com/yingge-dev/xiaoying-tools/releases/tag/v1.2.1)（`versionCode=5`，run 50423415366）、[`v1.2.0`](https://github.com/yingge-dev/xiaoying-tools/releases/tag/v1.2.0)（`versionCode=4`，run 50419834064）、[`v1.1.1`](https://github.com/yingge-dev/xiaoying-tools/releases/tag/v1.1.1)（`versionCode=3`，run 50416069708）。
- 正式签名证书：`CN=Yingge, O=Xiaoying Tools, C=CN`，证书 SHA-256 `5b68eafd2e137f9887c11dbed7d51e25e75dbab213ba6a14724b6ae108b20a21`。后续版本必须沿用同一把密钥；四个 GitHub Secrets 已配置，私钥和密码只在本机仓库外备份及加密 Secrets 中。
- 原 1.1 测试包签名是另一条线，不能与 1.1.1 正式版互相覆盖安装。

## 三条硬规则

1. **同一发布密钥必须一直使用。** Android 只允许相同包名 + 相同签名证书覆盖升级。丢失密钥或换密钥后，老用户无法直接覆盖安装，只能卸载重装（可能丢应用数据；字体要先恢复）。
2. **私钥和密码不进 Git、issue、聊天、截图、Actions 日志。** 只放在所有者控制的密码管理器/离线备份与 GitHub Encrypted Secrets。
3. **版本只能向前。** 新发布必须同时提高 `versionCode`（整数，不可重复）和 `versionName`；标签必须等于 `v` + `versionName`。不要删除或移动已发布的标签来“重发同一个版本”。

## 原 1.1 测试包的签名现状

- `artifacts/XiaoyingTools-1.1-local-test.apk` 是历史本机测试包，v3 签名证书为 `CN=Xiaoying Local Test`，证书 SHA-256：`4d538ed969b078c874c7e4b77046334d4dcd25de6d6face4a846a0b471dd3c3f`。
- 它的私钥没有随交接提供，仓库里也没有。不能继续用它签名，不能伪装成“同签名升级”。
- 从 1.1.1 起正式版用新密钥签名，与它包名相同但签名不同，**不能覆盖安装**。迁移前先恢复主题字体、保存需要的数据，再卸载旧测试包并全新安装新包。
- CI debug 包的签名由每次构建的临时 debug key 生成，同样不能用于长期升级。

## 一次性：生成并备份发布密钥

在受保护的本地目录（**仓库目录之外**）用 JDK 17 的 `keytool` 生成；示例别名 `xiaoying`，可以改成自己的别名但要同时改 Secret：

```sh
keytool -genkeypair -v \
  -keystore xiaoying-release.p12 \
  -storetype PKCS12 \
  -alias xiaoying \
  -keyalg RSA -keysize 3072 -validity 10000
```

按提示设置一个强密码并填写可识别的证书信息。**JDK 使用 PKCS12 格式时只有一个密码**：`-keypass` 若填不同值会被忽略，Android/Gradle 的 `storePassword` 与 `keyPassword` 也要填同一个值。随后：

- 把 `.p12`、密钥库密码、别名各备份两份，放在只有所有者能访问的位置（如密码管理器 + 离线介质）。
- 记录证书指纹供以后核对：`keytool -list -v -keystore xiaoying-release.p12 -alias xiaoying`。
- 确认 `git status` 不包含该文件；`.gitignore` 已忽略 `*.jks` / `*.keystore` / `*.p12` / `*.pass`，但不要只依赖忽略规则，不要把文件放进仓库目录。
- 如果这是第一次建立正式签名线，请明确告诉用户：原测试包需卸载后重装，且要先把主题字体恢复。

> 不要为了“省事”在 CI 里自动生成并长期使用未知密钥；也不要只把密钥存在 GitHub Secrets（secrets 无法读回，失去本地副本就无法迁移或重建）。

## 一次性：配置四个 GitHub Secrets

在 GitHub 仓库 **Settings → Secrets and variables → Actions → New repository secret** 添加以下四项（名字必须一致）：

| Secret | 内容 |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | 密钥库文件（`.p12` / `.jks`）的 base64 编码（不要带解释文字） |
| `ANDROID_STORE_PASSWORD` | 密钥库密码 |
| `ANDROID_KEY_ALIAS` | 密钥别名，例如 `xiaoying` |
| `ANDROID_KEY_PASSWORD` | 密钥密码；PKCS12 下填与 `ANDROID_STORE_PASSWORD` 相同的值 |

base64 示例（在安全终端里，输出文件不要入库）：

```sh
# Linux
base64 -w0 xiaoying-release.p12 > xiaoying-release.p12.b64
# macOS
base64 < xiaoying-release.p12 | tr -d '\n' > xiaoying-release.p12.b64
```

PowerShell：

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes('C:\secure\xiaoying-release.p12')) |
  Set-Content -NoNewline 'C:\secure\xiaoying-release.p12.b64'
```

用 GitHub CLI 写入（先 `gh auth login`；秘密值的输入建议用命令的隐藏提示或网页，不要放进 shell 历史）：

```sh
gh secret set ANDROID_KEYSTORE_BASE64 < xiaoying-release.p12.b64
gh secret set ANDROID_KEY_ALIAS --body xiaoying
gh secret set ANDROID_STORE_PASSWORD
gh secret set ANDROID_KEY_PASSWORD
```

最后两条会隐藏输入密码（有些旧版 gh 提示方式不同，请按 `gh secret set --help`；也可以直接在网页填）。两条都填同一个 PKCS12 密码；不要为了不同而另填一个 `keypass`。上传完删除临时的 `.b64` 文件。不要尝试在 Actions 日志打印 Secrets，GitHub 会遮蔽但也不要主动输出。

Gradle 的本地对应环境变量是 `ANDROID_KEYSTORE_PATH`（指向本地临时解密出的文件）、`ANDROID_STORE_PASSWORD`、`ANDROID_KEY_ALIAS`、`ANDROID_KEY_PASSWORD`。Release 工作流会在 runner 临时目录把 base64 解码为 keystore，再通过 `GITHUB_ENV` 设置路径；该文件只在本次 runner 生命周期存在。四项缺任何一项，`app/build.gradle.kts` 会在配置阶段报错，工作流在构建前也会先检查 Secret。

## 每次发布步骤

1. **确认真机证据与风险。** 对照 `docs/ROADMAP.md` / `docs/HANDOFF.md`，把未验证项写入说明；不要因为 CI 是绿的就说实机全部通过。
2. **更新版本文档。** 在 `app/build.gradle.kts` 递增：
   - `versionCode`：整数，每次发布 +1，不能复用；
   - `versionName`：面向人的版本，例如 `1.2`。
   - 同时更新 `MainActivity.java` 顶部写死的 `Android / <当前版本>` 标签（在 XY-09 完成前必须手改），以及 `CHANGELOG.md` 的版本小节。
3. **运行门禁并提交。**
   ```sh
   ./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug :app:lintDebug
   git diff --check
   git add <changed files>
   git commit -m "release: v1.2"
   git push origin main
   ```
   等 `Android CI` 在此提交通过。
4. **创建并推送带注释的标签**（标签要等于 `v` + `versionName`）：
   ```sh
   git tag -a v1.2 -m "小颖工具 1.2"
   git push origin v1.2
   ```
   也可以在 GitHub Actions 手动运行 `Release signed APK`，在 `tag` 输入一个已存在的正确标签（如 `v1.2`）；workflow 会 checkout 该标签，重新校验版本和 Secrets。
5. **检查 Release。** 工作流步骤：校验标签/版本/Secrets → 解码 keystore → `assembleRelease` → `apksigner verify --print-certs` → 生成 `XiaoyingTools-<versionName>.apk` 与 `SHA256SUMS.txt` → 创建/更新 GitHub Release。
   - Release 资产应只有正式 APK 和 `SHA256SUMS.txt`（以及 GitHub 自动生成的源码包），不要上传 keystore、密码或未签名包。
   - 下载 APK 核对 SHA-256；记录证书指纹、Actions run URL、apk 哈希和已知未验项到 `docs/HANDOFF.md`/Release notes。
6. **发布后验证。** 同签名旧版用户应可覆盖升级；新装用户能安装。若签名不匹配，**不要**让用户盲目卸载，先确认是否还是原 local-test 线，并提醒先恢复字体和备份数据。

## 本地模拟签名构建（不发布）

在仓库外准备好 keystore 后，在当前 PowerShell 会话设置（不要把值写进脚本或提交）：

```powershell
$env:ANDROID_KEYSTORE_PATH = 'C:\secure\xiaoying-release.p12'
$env:ANDROID_STORE_PASSWORD = Read-Host 'Keystore password'
$env:ANDROID_KEY_ALIAS = 'xiaoying'
$env:ANDROID_KEY_PASSWORD = $env:ANDROID_STORE_PASSWORD
.\gradlew.bat --no-daemon :app:assembleRelease
apksigner.bat verify --verbose --print-certs app\build\outputs\apk\release\app-release.apk
```

确认 `CN` 是正式证书、签名验证通过，再在干净会话里清除这些环境变量。未配置任何签名变量时只应产出 `app-release-unsigned.apk`；四项只填了一部分会报配置错误，不要绕过。

## 版本与标签规则

| 改动 | versionCode | versionName | 是否打标签 |
| --- | --- | --- | --- |
| 文档/CI only | 不变 | 不变 | 否 |
| 用户可见行为、bug fix、适配变化 | +1 | 按语义递增 | 准备交付时打 `v<versionName>` |
| 仅测试 debug CI | 不变 | 不变 | 否 |
| 发布后发现严重 bug | 下一次发布继续 +1（不复用旧编号） | 新版本 | 新建 `v<新版本>`；旧标签保留并标记问题 |

若发布工作流失败：先读 Actions 日志定位，不删除已推送的版本标签来掩盖；修正后新版本号+新标签重发。若 Release 已误发布不健康 APK：尽快编辑 Release 说明/转为 draft 或删除危险资产，保留明确公告，然后在新的 `versionCode` 修复发布。

## 不要做的事

- 不把 keystore / 密码 / token 提交，也不在 issue、PR、日志、截图或聊天中贴出。
- 不重用或移动已发布标签；不 force-push `main`。
- 不把 debug 包或未签名包当 Release 资产。
- 不在没有所有者明确确认时创建正式 Release、写 Secrets 或推送版本标签。
