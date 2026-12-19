package cn.xiaoying.tools;

import android.content.Context;
import java.io.File;
import java.io.IOException;

/**
 * Root-side watchdog for the user-facing foreground service. MIUI may kill the app process when the
 * task is swiped away even with a running foreground service; this small root-owned shell process
 * stays outside the app UID and starts the service again with the saved selection.
 */
final class Keeper {
  static final String RESUME = "cn.xiaoying.tools.RESUME";
  static final String DIR = "/data/local/tmp/xy-keep";
  static final String SCRIPT = DIR + "/keep.sh";
  static final String PID = DIR + "/pid";

  private Keeper() {}

  static String script(String prefs) {
    String[] lines = {
      "#!/system/bin/sh",
      "DIR=" + DIR,
      "PREFS=" + prefs,
      "PIDFILE=" + PID,
      "cleanup() {",
      "  p=$(cat \"$PIDFILE\" 2>/dev/null)",
      "  [ \"$p\" = \"$$\" ] && rm -f \"$PIDFILE\"",
      "}",
      "trap cleanup EXIT",
      "trap 'exit 0' TERM INT",
      "while grep -q 'name=\"activeLow\"' \"$PREFS\" 2>/dev/null; do",
      "  if ! pidof cn.xiaoying.tools >/dev/null 2>&1; then",
      "    if ! pm path cn.xiaoying.tools >/dev/null 2>&1; then break; fi",
      "    if dumpsys package cn.xiaoying.tools 2>/dev/null | grep -q 'stopped=true'; then",
      "      last=$(dumpsys activity exit-info cn.xiaoying.tools 2>/dev/null | grep -m1"
          + " 'description=')",
      "      case \"$last\" in *SwipeUpClean*) : ;; *) break ;; esac",
      "    fi",
      "    am start-foreground-service -n cn.xiaoying.tools/.RateService -a "
          + RESUME
          + " >/dev/null 2>&1",
      "    sleep 1",
      "  else",
      "    sleep 1",
      "  fi",
      "done",
      "exit 0"
    };
    return String.join("\n", lines);
  }

  /** Writes the watchdog and starts one only when the original root-verified process is absent. */
  static void ensure(Engine engine, Context context) throws Exception {
    String prefs = new File(context.getDataDir(), "shared_prefs/xPrefs.xml").getAbsolutePath();
    String[] command = {
      "umask 077",
      "if mkdir -p " + DIR + " && chmod 700 " + DIR + " && cat > " + SCRIPT + " <<'XY_KEEPER_EOF'",
      script(prefs),
      "XY_KEEPER_EOF",
      "then",
      "  if chmod 700 " + SCRIPT + "; then",
      "    p=$(cat " + PID + " 2>/dev/null)",
      "    if [ -n \"$p\" ] && grep -aq 'xy-keep/keep.sh' /proc/$p/cmdline 2>/dev/null; then echo"
          + " XY_KEEPER_READY;",
      "    else rm -f "
          + PID
          + "; nohup sh "
          + SCRIPT
          + " >/dev/null 2>&1 </dev/null & echo $! > "
          + PID
          + "; echo XY_KEEPER_READY; fi",
      "  else echo XY_KEEPER_FAILED; fi",
      "else echo XY_KEEPER_FAILED; fi"
    };
    String out = engine.run(String.join("\n", command));
    if (!out.contains("XY_KEEPER_READY")) throw new IOException("后台保持启动失败，请检查 Root 授权");
  }

  static void stop(Engine engine) throws Exception {
    String command =
        "if [ -s "
            + PID
            + " ]; then p=$(cat "
            + PID
            + "); if [ -n \"$p\" ] && grep -aq 'xy-keep/keep.sh' /proc/$p/cmdline 2>/dev/null; "
            + "then kill $p 2>/dev/null; fi; fi; rm -f "
            + PID
            + "; echo XY_KEEPER_STOPPED";
    if (!engine.run(command).contains("XY_KEEPER_STOPPED")) throw new IOException("后台保持未能停止，请重试");
  }
}
