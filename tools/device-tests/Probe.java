package cn.xiaoying.tools;

import java.util.*;

public class Probe {
  public static void main(String[] args) throws Exception {
    try (Engine e = new Engine(false)) {
      System.out.println("Detected " + e.modes);
      try {
        if (args.length == 0) {
          for (int hz : e.modes.keySet()) {
            e.select(hz, hz);
            e.lock(hz);
            System.out.println(hz + " -> " + Engine.describe(e.run(Engine.POLICY)));
          }
        } else {
          for (int i = 0; i < args.length; i += 2) {
            int a = Integer.parseInt(args[i]), b = Integer.parseInt(args[i + 1]);
            e.select(a, b);
            Thread.sleep(2600);
            int start = e.tick(true, Collections.emptySet(), false);
            System.out.println(
                "before "
                    + e.foreground
                    + " "
                    + a
                    + ".."
                    + b
                    + " "
                    + start
                    + " "
                    + Engine.describe(e.run(Engine.POLICY)));
            if (!e.foreground.equals("com.miui.home")
                && !e.foreground.equals("tv.danmaku.bili")
                && !e.foreground.equals("cn.xiaoying.tools")) break;
            Process p =
                new ProcessBuilder(
                        "input",
                        "swipe",
                        e.foreground.equals("com.miui.home") ? "1000" : "600",
                        e.foreground.equals("com.miui.home") ? "1300" : "2150",
                        "350",
                        e.foreground.equals("com.miui.home") ? "1300" : "1120",
                        "1250")
                    .start();
            Thread.sleep(290);
            int peak = e.tick(true, Collections.emptySet(), false);
            System.out.println("swipe " + peak + " " + Engine.describe(e.run(Engine.POLICY)));
            p.waitFor();
            Thread.sleep(2570);
            int end = e.tick(true, Collections.emptySet(), false);
            System.out.println("idle " + end + " " + Engine.describe(e.run(Engine.POLICY)));
            if (start != a || peak != b || end != a) throw new Exception("range mismatch");
          }
        }
      } finally {
        System.out.println(e.release());
      }
    }
  }
}
