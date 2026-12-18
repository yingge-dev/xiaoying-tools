package cn.xiaoying.tools;

import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;

// Only fixed, internal commands. No input content, coordinates, keycodes or event devices.
final class Engine implements Closeable {
  final Map<Integer, Integer> modes = new TreeMap<>();
  final Process shell;
  final BufferedWriter writer;
  final BlockingQueue<String> lines = new LinkedBlockingQueue<>();
  int last = -1, high, low;
  boolean changed;
  String foreground = "";
  long nextCheck;
  static final String FLEX = "service call SurfaceFlinger 1036 i32 1";
  static final String NORMAL = "service call SurfaceFlinger 1036 i32 0";
  static final String LOCK = "service call SurfaceFlinger 1035 i32 ";
  static final String POLICY =
      "dumpsys SurfaceFlinger | grep -E '^debugDisplayModeSetBy|^   "
          + " (overridePolicy|displayManagerPolicy|activeMode)='";
  static final Pattern mode =
      Pattern.compile(
          "DisplayModeRecord.*?sfModeId=(\\d+).*?width=1280, height=2772, fps=([0-9.]+)");
  static final Pattern rate = Pattern.compile("activeMode=.*?vsyncRate=([0-9.]+) Hz");
  static final Pattern time = Pattern.compile("lastUserActivityTime=\\d+ \\((\\d+) ms ago\\)");

  Engine(boolean viaSu) throws Exception {
    shell = new ProcessBuilder(viaSu ? "su" : "/system/bin/sh").redirectErrorStream(true).start();
    writer = new BufferedWriter(new OutputStreamWriter(shell.getOutputStream()));
    Thread read =
        new Thread(
            () -> {
              try (BufferedReader r =
                  new BufferedReader(new InputStreamReader(shell.getInputStream()))) {
                String line;
                while ((line = r.readLine()) != null) lines.offer(line);
              } catch (Exception ignored) {
              } finally {
                lines.offer("!EOF");
              }
            });
    read.setDaemon(true);
    read.start();
    try {
      if (!run("id -u", 30000).trim().equals("0")) throw new IOException("请在 Root 管理器授权小颖工具");
      if (!run("getprop ro.product.model; getprop ro.build.version.sdk")
          .trim()
          .equals("M332BF\n37")) throw new IOException("直切仅适配 M332BF / Android 17");
      Matcher m = mode.matcher(run("dumpsys display | grep DisplayModeRecord"));
      while (m.find())
        modes.put(Math.round(Float.parseFloat(m.group(2))), Integer.parseInt(m.group(1)));
      if (!modes.keySet().equals(new TreeSet<>(Arrays.asList(60, 120, 144, 165))))
        throw new IOException("显示模式与本机适配表不符，已停止");
    } catch (Exception ex) {
      close();
      throw ex;
    }
  }

  String run(String cmd) throws Exception {
    return run(cmd, 4500);
  }

  String run(String cmd, int wait) throws Exception {
    writer.write(cmd + "\necho __XY_FINISH__\n");
    writer.flush();
    StringBuilder s = new StringBuilder();
    while (true) {
      String l = lines.poll(wait, TimeUnit.MILLISECONDS);
      if (l == null || l.equals("!EOF")) throw new IOException("Root 未获授权或响应中断，请检查 KernelSU");
      if (l.equals("__XY_FINISH__")) return s.toString();
      s.append(l).append('\n');
    }
  }

  public void close() {
    try {
      writer.close();
    } catch (Exception ignored) {
    }
    shell.destroy();
  }

  static int measured(String s) throws IOException {
    Matcher m = rate.matcher(s);
    if (!m.find()) throw new IOException("读取屏幕模式失败");
    return Math.round(Float.parseFloat(m.group(1)));
  }

  static boolean forced(String s) {
    return s.contains("SetByDebugEnhance=true")
        || s.contains("SetByBackdoor=true")
        || s.matches("(?s).*physical=\\[([0-9.]+) Hz, \\1 Hz\\].*");
  }

  static String describe(String s) throws IOException {
    return measured(s)
        + " Hz  ·  "
        + (s.contains("overridePolicy=") ? "系统灵活调度" : forced(s) ? "固定策略" : "系统调度");
  }

  void call(String c) throws Exception {
    String s = run(c);
    if (!s.contains("Parcel(NULL)") || s.contains("Error"))
      throw new IOException("显示服务拒绝切换，请检查 Root 与系统版本");
  }

  void select(int a, int b) throws Exception {
    if (!modes.containsKey(a) || !modes.containsKey(b) || a > b) throw new IOException("不支持该档位");
    low = a;
    high = b;
    last = -1;
    nextCheck = 0;
  }

  void lock(int hz) throws Exception {
    if (!modes.containsKey(hz)) throw new IOException("无此档位");
    changed = true;
    if (last <= 0) call(NORMAL);
    call(LOCK + modes.get(hz));
    last = hz;
    for (int n = 0; n < 4; n++) {
      Thread.sleep(65);
      String s = run(POLICY);
      if (!s.contains("overridePolicy=")
          && measured(s) == hz
          && s.contains("physical=[" + hz + ".00 Hz, " + hz + ".00 Hz]")) return;
    }
    throw new IOException("未验到 " + hz + " Hz 固定范围，已尝试释放");
  }

  String release() throws Exception {
    String s = run(POLICY);
    if (forced(s)) {
      // On this build invalid mode clears only on some firmware. Verify before reporting release.
      run(LOCK + "-1");
      call(NORMAL);
      Thread.sleep(80);
      s = run(POLICY);
      if (forced(s)) {
        call(FLEX);
        s = run(POLICY);
        if (!s.contains("overridePolicy=")) throw new IOException("仍有固定策略，请重启手机解除");
      }
    } else if (s.contains("overridePolicy=")) {
      call(NORMAL);
      s = run(POLICY);
    }
    last = 0;
    changed = false;
    return s.contains("overridePolicy=") ? "已转灵活调度，完整复原请重启手机" : "已交回系统调度";
  }

  int tick(boolean checkApp, Set<String> games, boolean pause) throws Exception {
    long now = System.nanoTime() / 1000000;
    if (checkApp && now >= nextCheck) {
      String s = run("dumpsys activity top-resumed | grep '^packageName=' | head -1");
      Matcher m = Pattern.compile("packageName=([A-Za-z0-9_.]+)").matcher(s);
      foreground = m.find() ? m.group(1) : "";
      nextCheck = now + 650;
    }
    boolean excluded = checkApp && (foreground.isEmpty() || games.contains(foreground));
    if (pause || excluded) {
      if (changed) release();
      last = 0;
      return 0;
    }
    int target = high;
    if (low != high) {
      String s = run("dumpsys power | grep 'lastUserActivityTime=' | head -1");
      Matcher m = time.matcher(s);
      if (!m.find()) throw new IOException("系统未返回交互时间");
      target = Long.parseLong(m.group(1)) < 2200 ? high : low;
    }
    if (last != target) lock(target);
    return target;
  }
}
