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
      "dumpsys SurfaceFlinger | grep -E '^debugDisplayModeSetBy|overridePolicy=|"
          + "displayManagerPolicy=|activeMode=' | head -40";
  static final String RATE_FIELD = "(?<![A-Za-z])(?:vsyncRate|refreshRate|fps)=([0-9.]+) Hz";
  static final Pattern activeMode =
      Pattern.compile("activeMode=\\{id=(\\d+),.*?resolution=(\\d+)x(\\d+),.*?" + RATE_FIELD);
  static final Pattern modeLine =
      Pattern.compile("\\{id=(\\d+),.*?resolution=(\\d+)x(\\d+),.*?" + RATE_FIELD);
  static final Pattern physicalRange = Pattern.compile("physical=\\[([0-9.]+) Hz, ([0-9.]+) Hz\\]");
  static final Pattern forcedFlag = Pattern.compile("SetBy\\w*\\s*=\\s*true");
  static final Pattern rate = Pattern.compile("activeMode=.*?" + RATE_FIELD);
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
      modes.putAll(parseModes(run("dumpsys SurfaceFlinger")));
      if (modes.isEmpty()) throw new IOException("未读取到本机可用的显示模式");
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
      if (l == null) throw new IOException("Root 未授权或显示服务响应中断（等待响应超时），请检查 Root 管理器");
      if (l.equals("!EOF")) throw new IOException("Root 未授权或显示服务响应中断（Root shell 已退出），请检查 Root 管理器");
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

  /** Reads the primary display's modes from SurfaceFlinger, keeping the current resolution only. */
  static Map<Integer, Integer> parseModes(String dump) throws IOException {
    Matcher active = activeMode.matcher(dump);
    if (!active.find()) throw new IOException("未找到当前显示模式，系统可能未提供 SurfaceFlinger 模式信息");
    int activeId = Integer.parseInt(active.group(1));
    int width = Integer.parseInt(active.group(2)), height = Integer.parseInt(active.group(3));
    int activeHz = Math.round(Float.parseFloat(active.group(4)));
    Map<Integer, Integer> found = new TreeMap<>();
    found.put(activeHz, activeId);
    int end = dump.indexOf("displayManagerPolicy=", active.end());
    if (end < 0) end = Math.min(dump.length(), active.end() + 20000);
    Matcher mode = modeLine.matcher(dump.substring(active.start(), end));
    while (mode.find()) {
      if (Integer.parseInt(mode.group(2)) != width || Integer.parseInt(mode.group(3)) != height)
        continue;
      int hz = Math.round(Float.parseFloat(mode.group(4)));
      found.putIfAbsent(hz, Integer.parseInt(mode.group(1)));
    }
    return found;
  }

  static int measured(String s) throws IOException {
    Matcher m = rate.matcher(s);
    if (!m.find()) throw new IOException("读取屏幕模式失败");
    return Math.round(Float.parseFloat(m.group(1)));
  }

  static boolean fixedRange(String s, int hz) {
    Matcher m = physicalRange.matcher(s);
    while (m.find())
      if (Math.round(Float.parseFloat(m.group(1))) == hz
          && Math.round(Float.parseFloat(m.group(2))) == hz) return true;
    return false;
  }

  static boolean anyFixedRange(String s) {
    Matcher m = physicalRange.matcher(s);
    while (m.find())
      if (Math.round(Float.parseFloat(m.group(1))) == Math.round(Float.parseFloat(m.group(2))))
        return true;
    return false;
  }

  /** Whether this dump describes a fixed/overridden range rather than ordinary system control. */
  static boolean forced(String s) {
    return forcedFlag.matcher(s).find() || anyFixedRange(s);
  }

  /** Confirms both the actual active mode and the fixed range before reporting success. */
  static boolean confirmed(String s, int hz) throws IOException {
    return policyConfirmed(s, hz) && measured(s) == hz;
  }

  /** The range can stay fixed while the display is off even if its active mode reports idle. */
  static boolean policyConfirmed(String s, int hz) {
    return !s.contains("overridePolicy=") && fixedRange(s, hz);
  }

  static String describe(String s) throws IOException {
    return measured(s)
        + " Hz  ·  "
        + (s.contains("overridePolicy=") ? "灵活模式" : forced(s) ? "固定档位" : "系统自动");
  }

  void call(String c) throws Exception {
    String s = run(c);
    if (!s.contains("Parcel(NULL)") || s.contains("Error"))
      throw new IOException("显示服务拒绝切换，请检查 Root 授权与系统刷新率接口");
  }

  void select(int a, int b) throws Exception {
    if (!modes.containsKey(a) || !modes.containsKey(b) || a > b) throw new IOException("不支持该档位");
    low = a;
    high = b;
    last = -1;
    nextCheck = 0;
  }

  void invalidate() {
    last = -1;
  }

  void lock(int hz) throws Exception {
    if (!modes.containsKey(hz)) throw new IOException("无此档位");
    changed = true;
    if (last <= 0) call(NORMAL);
    call(LOCK + modes.get(hz));
    last = hz;
    for (int n = 0; n < 8; n++) {
      Thread.sleep(80);
      if (policyConfirmed(run(POLICY), hz)) return;
    }
    throw new IOException("未验到 " + hz + " Hz 固定范围，将重试");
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
        if (!s.contains("overridePolicy=")) throw new IOException("仍有固定范围，请重启手机解除");
      }
    } else if (s.contains("overridePolicy=")) {
      call(NORMAL);
      s = run(POLICY);
    }
    last = 0;
    changed = false;
    return s.contains("overridePolicy=") ? "已转灵活模式，完整复原请重启手机" : "已交回系统控制";
  }

  int tick(boolean checkApp, Set<String> games) throws Exception {
    long now = System.nanoTime() / 1000000;
    if (checkApp && now >= nextCheck) {
      String s = run("dumpsys activity top-resumed | grep '^packageName=' | head -1");
      Matcher m = Pattern.compile("packageName=([A-Za-z0-9_.]+)").matcher(s);
      foreground = m.find() ? m.group(1) : "";
      nextCheck = now + 650;
    }
    boolean excluded = checkApp && (foreground.isEmpty() || games.contains(foreground));
    if (excluded) {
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
