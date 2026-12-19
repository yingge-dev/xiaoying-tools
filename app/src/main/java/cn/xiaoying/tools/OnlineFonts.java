package cn.xiaoying.tools;

/** Downloadable fonts whose upstream files are pinned by SHA-256. */
final class OnlineFonts {
  static final class Source {
    final String button, label, url, sha256, fileName;

    Source(String button, String label, String url, String sha256, String fileName) {
      this.button = button;
      this.label = label;
      this.url = url;
      this.sha256 = sha256;
      this.fileName = fileName;
    }
  }

  static final Source NOTO_SANS =
      new Source(
          "↓  Noto Sans SC    /    黑体  18 MB",
          "Noto Sans SC（黑体）",
          "https://raw.githubusercontent.com/google/fonts/main/ofl/notosanssc/NotoSansSC%5Bwght%5D.ttf",
          "a3041811a78c361b1de50f953c805e0244951c21c5bd412f7232ef0d899af0da",
          "NotoSansSC[wght].ttf");
  static final Source NOTO_SERIF =
      new Source(
          "↓  Noto Serif SC    /    宋体  25 MB",
          "Noto Serif SC（宋体）",
          "https://raw.githubusercontent.com/google/fonts/main/ofl/notoserifsc/NotoSerifSC%5Bwght%5D.ttf",
          "050080d9255a86808f2945bffac582b31ef32bc36411ce29563b4961670c66f9",
          "NotoSerifSC[wght].ttf");
  static final Source HARMONY_BOLD =
      new Source(
          "↓  鸿蒙粗体    /    HarmonyOS Bold  ·  8 MB",
          "鸿蒙粗体（HarmonyOS Sans SC Bold）",
          "https://raw.githubusercontent.com/openharmony/resources/58f1bfa287d8664b0d12ecfd73666773fe820a66/fonts/HarmonyOS_Sans_SC_Bold.ttf",
          "9aa37f5edd6bf15af8b8b1655b8455753cd61abaf5d53454d4966261923b6c61",
          "HarmonyOS_Sans_SC_Bold.ttf");
  static final Source HARMONY_BLACK =
      new Source(
          "↓  鸿蒙特粗    /    HarmonyOS Black  ·  8 MB",
          "鸿蒙特粗（HarmonyOS Sans SC Black）",
          "https://raw.githubusercontent.com/openharmony/resources/58f1bfa287d8664b0d12ecfd73666773fe820a66/fonts/HarmonyOS_Sans_SC_Black.ttf",
          "18a0245e9cb2e965f5188f4f04cdd2ae3c5970f8fec688c9ab06a42bcf14d54a",
          "HarmonyOS_Sans_SC_Black.ttf");
  static final Source NOTO_BLACK =
      new Source(
          "↓  超粗黑体    /    Noto Sans CJK Black  ·  18 MB",
          "超粗黑体（Noto Sans CJK SC Black）",
          "https://raw.githubusercontent.com/notofonts/noto-cjk/main/Sans/OTF/SimplifiedChinese/NotoSansCJKsc-Black.otf",
          "2267c4a0312d267dff8c0d1609948f7d949a3da8be3e126f5e2690cb9cc883b4",
          "NotoSansCJKsc-Black.otf");

  static final Source[] ALL = {NOTO_SANS, NOTO_SERIF, HARMONY_BOLD, HARMONY_BLACK, NOTO_BLACK};

  private OnlineFonts() {}
}
