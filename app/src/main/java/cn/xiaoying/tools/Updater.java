package cn.xiaoying.tools;

import android.content.Context;
import android.content.pm.PackageInfo;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.regex.*;
import org.json.*;

/** Reads the latest public GitHub release; never downloads or installs anything itself. */
final class Updater {
  static final String API =
      "https://api.github.com/repos/yingge-dev/xiaoying-tools/releases/latest";

  /**
   * Set to the owner's cloud-drive share link when provided. Empty: no external download button.
   */
  static final String DOWNLOAD_URL = "";

  static final class Info {
    final String version, notes, pageUrl, apkUrl;

    Info(String version, String notes, String pageUrl, String apkUrl) {
      this.version = version;
      this.notes = notes == null ? "" : notes;
      this.pageUrl = pageUrl;
      this.apkUrl = apkUrl;
    }
  }

  static String currentVersion(Context c) {
    try {
      PackageInfo p = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
      return p.versionName == null ? "0" : p.versionName;
    } catch (Exception e) {
      return "0";
    }
  }

  static Info latest() throws Exception {
    HttpURLConnection c = (HttpURLConnection) new URL(API).openConnection();
    c.setConnectTimeout(15000);
    c.setReadTimeout(30000);
    c.setRequestProperty("Accept", "application/vnd.github+json");
    c.setRequestProperty("User-Agent", "XiaoyingTools-Updater");
    try {
      int code = c.getResponseCode();
      if (code != 200) throw new IOException("更新服务器返回 HTTP " + code);
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      try (InputStream in = c.getInputStream()) {
        byte[] b = new byte[8192];
        int n;
        while ((n = in.read(b)) != -1) out.write(b, 0, n);
      }
      JSONObject j = new JSONObject(out.toString("UTF-8"));
      String tag = j.optString("tag_name", "").replaceFirst("^[vV]", "");
      String page = j.optString("html_url", "");
      String apk = page;
      JSONArray assets = j.optJSONArray("assets");
      if (assets != null)
        for (int i = 0; i < assets.length(); i++) {
          JSONObject a = assets.optJSONObject(i);
          if (a != null && a.optString("name", "").endsWith(".apk")) {
            apk = a.optString("browser_download_url", page);
            break;
          }
        }
      return new Info(tag, j.optString("body", ""), page, apk);
    } finally {
      c.disconnect();
    }
  }

  static int compareVersion(String a, String b) {
    List<Integer> x = numbers(a), y = numbers(b);
    for (int i = 0; i < Math.max(x.size(), y.size()); i++) {
      int l = i < x.size() ? x.get(i) : 0;
      int r = i < y.size() ? y.get(i) : 0;
      if (l != r) return Integer.compare(l, r);
    }
    return 0;
  }

  private static List<Integer> numbers(String s) {
    List<Integer> n = new ArrayList<>();
    Matcher m = Pattern.compile("\\d+").matcher(s == null ? "" : s);
    while (m.find()) {
      try {
        n.add(Integer.parseInt(m.group()));
      } catch (NumberFormatException ignored) {
        n.add(0);
      }
    }
    return n;
  }
}
