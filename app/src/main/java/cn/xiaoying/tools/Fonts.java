package cn.xiaoying.tools;

import android.content.*;
import android.graphics.*;
import android.graphics.fonts.Font;
import android.graphics.text.*;
import java.io.*;
import java.net.*;
import java.security.*;
import java.util.*;

final class Fonts {
  static final String TARGET = "/data/system/theme/fonts/Roboto-Regular.ttf";
  static final String BACKUP = "/data/system/theme/fonts/.xiaoying-original-Roboto-Regular.ttf";
  static final String GUARD =
      "set -e; [ \"$(id -u)\" = 0 ]; [ \"$(getprop ro.product.model)\" = M332BF ]; f="
          + TARGET
          + "; b="
          + BACKUP
          + "; [ -f $f ] && [ ! -L $f ] && [ ! -L $b ] && [ \"$(readlink -f $f)\" = \"$f\" ] && ["
          + " \"$(readlink -f /system/fonts/MiSansVF_Overlay.ttf)\" = \"$f\" ] || { echo"
          + " '当前主题字体路径不匹配'; exit 2; }; ";

  static String check() throws Exception {
    return Root.run(
            GUARD
                + "if [ -s $b ]; then echo '已找到应用前备份'; "
                + "else echo '主题字体已就绪；首次应用前会备份当前主题字体（不一定是出厂字体）'; fi")
        .trim();
  }

  /** Current theme font hash, or empty if it cannot be read. Read-only. */
  static String themeHash() {
    try {
      String s = Root.run("sha256sum " + TARGET + " 2>/dev/null").trim();
      int cut = s.indexOf(' ');
      if (cut > 0) s = s.substring(0, cut);
      return s.matches("[0-9a-f]{64}") ? s : "";
    } catch (Exception ignored) {
      return "";
    }
  }

  static Typeface load(File file) throws Exception {
    if (!file.isFile() || file.length() < 1024 || file.length() > 83886080)
      throw new IOException("请选择有效字体，文件上限 80 MB");
    try (RandomAccessFile in = new RandomAccessFile(file, "r")) {
      int head = in.readInt();
      if (head == 0x74746366) {
        in.seek(12);
        in.seek(Integer.toUnsignedLong(in.readInt()));
        head = in.readInt();
      }
      if (head != 65536 && head != 0x4f54544f)
        throw new IOException("请选择 TTF、OTF 或 TTC（含 OTC）字体文件");
      int n = in.readUnsignedShort();
      in.skipBytes(6);
      boolean cmap = false;
      if (n < 1 || n > 512) throw new IOException("字体目录异常");
      for (int i = 0; i < n; i++) {
        int tag = in.readInt();
        in.readInt();
        long offset = Integer.toUnsignedLong(in.readInt()),
            size = Integer.toUnsignedLong(in.readInt());
        if (offset + size > file.length()) throw new IOException("文件不完整");
        if (tag == 0x636d6170) cmap = true;
      }
      if (!cmap) throw new IOException("字体缺少字符映射");
    }
    Font font = new Font.Builder(file).setTtcIndex(0).build();
    return new Typeface.CustomFallbackBuilder(
            new android.graphics.fonts.FontFamily.Builder(font).build())
        .build();
  }

  static boolean covers(File file, Typeface tf) {
    Paint p = new Paint();
    p.setTypeface(tf);
    p.setTextSize(48);
    String s = "中国文字系统设置时间小工具ABCabc0123456789";
    PositionedGlyphs gs =
        TextRunShaper.shapeTextRun(s, 0, s.length(), 0, s.length(), 0, 0, false, p);
    if (gs.glyphCount() == 0) return false;
    for (int i = 0; i < gs.glyphCount(); i++)
      if (gs.getGlyphId(i) == 0 || !file.equals(gs.getFont(i).getFile())) return false;
    return true;
  }

  static File save(
      Context c, InputStream input, String expected, java.util.function.IntConsumer progress)
      throws Exception {
    File dir = new File(c.getFilesDir(), "fonts");
    if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("字体库创建失败");
    File f = File.createTempFile("xyfont-", ".part", dir);
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      try (FileOutputStream out = new FileOutputStream(f)) {
        int n, total = 0, last = 0;
        byte[] buf = new byte[65536];
        while ((n = input.read(buf)) != -1) {
          total += n;
          if (total > 83886080) throw new IOException("文件超过 80 MB");
          out.write(buf, 0, n);
          digest.update(buf, 0, n);
          if (total - last > 524288) {
            progress.accept(total);
            last = total;
          }
        }
        out.getFD().sync();
      }
      StringBuilder hash = new StringBuilder();
      for (byte b : digest.digest()) hash.append(String.format(Locale.ROOT, "%02x", b & 255));
      if (expected != null && !expected.equals(hash.toString()))
        throw new IOException("下载的字体未通过完整性校验，请重新下载或从本地导入");
      load(f);
      File dest = new File(dir, hash.toString() + ".font");
      if (!f.renameTo(dest)) throw new IOException("字体保存失败");
      return dest;
    } finally {
      f.delete();
    }
  }

  static String change(File file, boolean restore) throws Exception {
    String cmd =
        GUARD
            + "umask 077; t=$(mktemp /data/system/theme/fonts/.xy.XXXXXXXX); trap 'rm -f \"$t\"'"
            + " EXIT; ";
    if (restore) cmd += "[ -s $b ] || { echo '尚无备份'; exit 3; }; src=$b; ";
    else {
      if (!file.getName().matches("[a-f0-9]{64}\\.font") || !covers(file, load(file)))
        throw new IOException("字形样本未通过，仅供预览。建议选完整的中英文字体");
      cmd +=
          "src="
              + Root.quote(file.getCanonicalPath())
              + "; [ \"$(sha256sum \"$src\" | cut -d' ' -f1)\" = "
              + file.getName().substring(0, 64)
              + " ] || exit 4; if [ ! -e $b ]; then cp -p $f $t; cmp $t $f; mv $t $b; t=$(mktemp"
              + " /data/system/theme/fonts/.xy.XXXXXXXX); fi; [ -s $b ]; ";
    }
    cmd +=
        "cp \"$src\" $t; cmp $t \"$src\"; chown system:system $t; chmod 0444 $t; restorecon $t; ls"
            + " -Z $t | grep -q theme_data_file; mv -f $t $f; cmp $f \"$src\"; echo XY_OK";
    if (!Root.run(cmd).contains("XY_OK")) throw new IOException("文件校验未通过");
    return (restore ? "应用前备份已恢复" : "主题字体已写入并核验；尚未自动重启") + "。请手动重启手机后查看新字形。";
  }
}
