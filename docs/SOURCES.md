# 参考资料

本项目使用原生 Java 实现；以下开源项目曾用于检查方案，未将其完整代码或资产复制到主应用。

- akiHz（MIT）：https://github.com/anlaki-py/akihz ，检查提交 `3874eb17e13aeb3d8e847b4eccde8afb2621e092`。其刷新率实现以厂商 Settings 键为主。
- Typeface Droplet（MIT）：https://github.com/nercone-labs/typeface-droplet ，检查提交 `353ca3d97f42c914bae8879c9ddbcac92e9af2f7`。该项目的 Rust 字体配置/挂载引擎没有合入当前应用；当前仅适配本机既有 HyperOS 主题字体文件。
- Benimaru：https://github.com/Benimaru-x1k/Benimaru ，参考其公开功能说明，未取得其对应完整源码进行验证。
- LineageOS/AOSP SurfaceFlinger：https://github.com/LineageOS/android_frameworks_native ，用于比对1035固定显示模式与1036灵活策略。厂商ROM与上游行为有差异，以实测为准。
- GrapheneOS / AOSP Android 17 SurfaceFlinger 参考（检查 `17` 分支）：https://github.com/GrapheneOS/platform_frameworks_native/blob/17/services/surfaceflinger/SurfaceFlinger.cpp 。仅用于确认 AOSP 仍保留 1035/1036 backdoor 的返回与权限行为，未复制代码；实际 ROM 可能有删改。
- Google Fonts：https://github.com/google/fonts/tree/main/ofl/notosanssc 和 https://github.com/google/fonts/tree/main/ofl/notoserifsc ，许可 SIL Open Font License（查看各目录 `OFL.txt`）。
- OpenHarmony resources：https://github.com/openharmony/resources/tree/master/fonts 。鸿蒙粗体/鸿蒙特粗来自 `HarmonyOS_Sans_SC_Bold.ttf` / `HarmonyOS_Sans_SC_Black.ttf`，下载 URL 固定到提交 `58f1bfa287d8664b0d12ecfd73666773fe820a66`。版权归 Huawei Device Co., Ltd.，许可是 `HarmonyOS Sans Fonts License Agreement`：https://github.com/openharmony/resources/blob/master/LICENSE_Fonts 。该许可允许未修改的副本被使用/打包/再分发，但要求显著声明、保留版权与协议，不得修改，不得单独作为字体产品销售。应用在线字体卡片显示许可声明，下载文件不修改；仓库/APK 不内置字体二进制。请勿把字体改造成新文件或删掉许可提示。
- notofonts/noto-cjk：https://github.com/notofonts/noto-cjk ，许可 `https://github.com/notofonts/noto-cjk/blob/main/Sans/LICENSE`（SIL Open Font License）。**超粗黑体** `NotoSansCJKsc-Black.otf` 来自 `Sans/OTF/SimplifiedChinese/`。
- **保时捷相关字体（如“保时捷超粗体”）未纳入在线源。** 没有查到可再分发的官方免费许可；官方 Porsche 字体为厂商专有，社区搬运/改名文件没有可核实的授权。用户自行导入其本机合法取得的字体仍属本地功能，项目不提供下载链接。不要为了“名字像”而使用不明来源的字体。

所有在线字体均在用户点击下载时从上述 HTTPS 来源获取，仓库未附带字体二进制。下载以固定 SHA-256 校验，不匹配会拒绝替换本地字体。

下载期望SHA-256：

| 字体 | SHA-256 |
| --- | --- |
| NotoSansSC[wght].ttf | `a3041811a78c361b1de50f953c805e0244951c21c5bd412f7232ef0d899af0da` |
| NotoSerifSC[wght].ttf | `050080d9255a86808f2945bffac582b31ef32bc36411ce29563b4961670c66f9` |
| 鸿蒙粗体 · HarmonyOS_Sans_SC_Bold.ttf | `9aa37f5edd6bf15af8b8b1655b8455753cd61abaf5d53454d4966261923b6c61` |
| 鸿蒙特粗 · HarmonyOS_Sans_SC_Black.ttf | `18a0245e9cb2e965f5188f4f04cdd2ae3c5970f8fec688c9ab06a42bcf14d54a` |
| 超粗黑体 · NotoSansCJKsc-Black.otf | `2267c4a0312d267dff8c0d1609948f7d949a3da8be3e126f5e2690cb9cc883b4` |

上游默认分支（Google Fonts / noto-cjk）若更新字体，应用会拒绝哈希不同的下载；HarmonyOS 两个源已固定提交。完整 URL 与显示名在 `OnlineFonts.java`，测试会检查全部源为 HTTPS、哈希为 64 位小写十六进制且不重复。
