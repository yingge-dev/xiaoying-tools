# 参考资料

本项目使用原生 Java 实现；以下开源项目曾用于检查方案，未将其完整代码或资产复制到主应用。

- akiHz（MIT）：https://github.com/anlaki-py/akihz ，检查提交 `3874eb17e13aeb3d8e847b4eccde8afb2621e092`。其刷新率实现以厂商 Settings 键为主。
- Typeface Droplet（MIT）：https://github.com/nercone-labs/typeface-droplet ，检查提交 `353ca3d97f42c914bae8879c9ddbcac92e9af2f7`。该项目的 Rust 字体配置/挂载引擎没有合入当前应用；当前仅适配本机既有 HyperOS 主题字体文件。
- Benimaru：https://github.com/Benimaru-x1k/Benimaru ，参考其公开功能说明，未取得其对应完整源码进行验证。
- LineageOS/AOSP SurfaceFlinger：https://github.com/LineageOS/android_frameworks_native ，用于比对1035固定显示模式与1036灵活策略。厂商ROM与上游行为有差异，以实测为准。
- GrapheneOS / AOSP Android 17 SurfaceFlinger 参考（检查 `17` 分支）：https://github.com/GrapheneOS/platform_frameworks_native/blob/17/services/surfaceflinger/SurfaceFlinger.cpp 。仅用于确认 AOSP 仍保留 1035/1036 backdoor 的返回与权限行为，未复制代码；实际 ROM 可能有删改。
- Google Fonts：https://github.com/google/fonts/tree/main/ofl/notosanssc 和 https://github.com/google/fonts/tree/main/ofl/notoserifsc 。字体采用 SIL Open Font License，具体条款查看各目录的 `OFL.txt`。仓库没有附带字体二进制；APK在用户点击下载时访问这些公开来源。

下载期望SHA-256：

| 字体 | SHA-256 |
| --- | --- |
| NotoSansSC[wght].ttf | `a3041811a78c361b1de50f953c805e0244951c21c5bd412f7232ef0d899af0da` |
| NotoSerifSC[wght].ttf | `050080d9255a86808f2945bffac582b31ef32bc36411ce29563b4961670c66f9` |

上游默认分支若更新字体，应用会拒绝哈希不同的下载；后续应固定到具体上游commit并提供许可证入口。
