package cn.xiaoying.tools;

import android.annotation.SuppressLint;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.os.*;
import android.util.Log;
import java.util.*;
import java.util.concurrent.*;

public final class RateService extends Service {
  static final String CHANNEL = "xy.rate", STOP = "cn.xiaoying.tools.STOP";
  static final String RESUME = Keeper.RESUME;
  static final String ACTIVE_LOW = "activeLow", ACTIVE_HIGH = "activeHigh";
  static final ScheduledExecutorService queue = Executors.newSingleThreadScheduledExecutor();
  static volatile String message = "选择档位后开始保持刷新率", selection = "";
  static volatile int actual;
  static volatile boolean active;
  static volatile long revision;
  volatile int request, wantLow, wantHigh;
  volatile boolean wantStop;
  Engine engine;
  Set<String> games;
  int previous = -2, failures;
  long checkAt;
  NotificationManager nm;

  @Override
  public void onCreate() {
    super.onCreate();
    nm = getSystemService(NotificationManager.class);
    nm.createNotificationChannel(
        new NotificationChannel(CHANNEL, "刷新率", NotificationManager.IMPORTANCE_LOW));
  }

  Notification note(String msg) {
    PendingIntent stop =
        PendingIntent.getService(
            this,
            1,
            new Intent(this, RateService.class).setAction(STOP),
            PendingIntent.FLAG_IMMUTABLE);
    PendingIntent view =
        PendingIntent.getActivity(
            this,
            2,
            new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    return new Notification.Builder(this, CHANNEL)
        .setSmallIcon(R.drawable.icon)
        .setContentTitle("小颖工具  ·  刷新率")
        .setContentText(msg)
        .setContentIntent(view)
        .setOnlyAlertOnce(true)
        .setShowWhen(false)
        .addAction(
            new Notification.Action.Builder((android.graphics.drawable.Icon) null, "打开小颖工具", view)
                .build())
        .addAction(
            new Notification.Action.Builder((android.graphics.drawable.Icon) null, "停止并释放", stop)
                .build())
        .setOngoing(true)
        .build();
  }

  void report(String s) {
    message = s;
    revision++;
  }

  void notifyCurrent(String s) {
    try {
      nm.notify(21, note(s));
    } catch (Exception ignored) {
    }
  }

  Set<String> gameList() {
    Set<String> g =
        new HashSet<>(
            Arrays.asList(
                "com.miHoYo.Yuanshen",
                "com.miHoYo.ys.mi",
                "com.tencent.tmgp.sgame",
                "com.tencent.tmgp.pubgmhd",
                "com.tencent.ig",
                "com.netease.hyxd",
                "com.netease.dwrg",
                "com.activision.callofduty.shooter",
                "com.miHoYo.GenshinImpact",
                "com.tencent.tmgp.dfm",
                "com.tencent.tmgp.cf",
                "com.miHoYo.hkrpg",
                "com.miHoYo.Nap"));
    PackageManager pm = getPackageManager();
    for (ResolveInfo r :
        pm.queryIntentActivities(
            new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
      ApplicationInfo a = r.activityInfo.applicationInfo;
      if (a.category == ApplicationInfo.CATEGORY_GAME
          || (a.flags & ApplicationInfo.FLAG_IS_GAME) != 0) g.add(a.packageName);
    }
    return g;
  }

  @SuppressLint("ApplySharedPref")
  @Override
  public int onStartCommand(Intent i, int flags, int id) {
    SharedPreferences p = getSharedPreferences("xPrefs", 0);
    boolean stop;
    int lo, hi;
    if (i == null || RESUME.equals(i.getAction())) {
      // A sticky restart or the root watchdog restart has no low/high extras: use saved state.
      lo = p.getInt(ACTIVE_LOW, 0);
      hi = p.getInt(ACTIVE_HIGH, 0);
      stop = lo <= 0 || hi < lo;
      if (stop) {
        stopSelf();
        return START_NOT_STICKY;
      }
    } else {
      stop = STOP.equals(i.getAction());
      lo = stop ? 0 : i.getIntExtra("low", 0);
      hi = stop ? 0 : i.getIntExtra("high", 0);
      if (!stop && (lo <= 0 || hi < lo)) {
        stopSelf();
        return START_NOT_STICKY;
      }
      // Keeper reads the XML file directly and must see a selection clear immediately.
      if (stop) p.edit().remove(ACTIVE_LOW).remove(ACTIVE_HIGH).commit();
      else p.edit().putInt(ACTIVE_LOW, lo).putInt(ACTIVE_HIGH, hi).commit();
    }
    request = id;
    wantLow = lo;
    wantHigh = hi;
    wantStop = stop;
    active = true;
    failures = 0;
    selection = stop ? "" : key(lo, hi);
    startForeground(21, note(stop ? "正在解除固定" : "正在校验屏幕模式"));
    report(stop ? "正在解除固定…" : "正在连接显示服务…");
    queue.execute(() -> begin(id));
    return START_STICKY;
  }

  void begin(int id) {
    if (request != id) return;
    try {
      if (engine == null) {
        engine = new Engine(true);
        games = gameList();
      }
      if (wantStop) {
        Keeper.stop(engine);
        finish(id, null, true);
        return;
      }
      Keeper.ensure(engine, this);
      engine.select(wantLow, wantHigh);
      previous = -2;
      checkAt = 0;
      cycle(id);
    } catch (Exception ex) {
      if (wantStop) finish(id, ex, false);
      else retry(id, ex);
    }
  }

  void retry(int id, Exception ex) {
    if (request != id) return;
    Log.e("XiaoyingRate", "retry #" + (failures + 1) + " id=" + id, ex);
    failures++;
    if (engine != null) {
      try {
        if (engine.changed) engine.release();
      } catch (Exception ignored) {
      }
      engine.close();
      engine = null;
    }
    previous = -2;
    checkAt = 0;
    String why = ex.getMessage();
    if (why == null || why.trim().isEmpty()) why = "请检查 Root 授权与系统刷新率接口";
    if (why.contains("Cannot run program \"su\"")
        || why.contains("error=13")
        || why.contains("Permission denied")) why = "请在 Root 管理器授权小颖工具";
    String msg = "刷新率暂未生效，正在重试 · " + why;
    report(msg);
    notifyCurrent(msg);
    queue.schedule(
        () -> begin(id), Math.min(10000L, 1000L * Math.max(1, failures)), TimeUnit.MILLISECONDS);
  }

  void cycle(int id) {
    if (request != id) return;
    try {
      SharedPreferences p = getSharedPreferences("xPrefs", 0);
      Set<String> excluded = new HashSet<>(p.getStringSet("extra", Collections.emptySet()));
      if (p.getBoolean("excludeGames", true)) excluded.addAll(games);
      int hz = engine.tick(!excluded.isEmpty(), excluded);
      if (request != id) return;
      boolean interactive = getSystemService(PowerManager.class).isInteractive();
      selection = key(engine.low, engine.high);
      long now = SystemClock.elapsedRealtime();
      boolean updated = previous != hz;
      if (hz == 0) {
        actual = 0;
        checkAt = now + 5000;
      } else if (updated || now >= checkAt) {
        String raw = engine.run(Engine.POLICY);
        actual = Engine.measured(raw);
        boolean verified =
            interactive ? Engine.confirmed(raw, hz) : Engine.policyConfirmed(raw, hz);
        if (!verified) {
          engine.invalidate();
          previous = -2;
          String msg = "检测到刷新率变化，正在恢复 " + selection + " Hz…";
          report(msg);
          notifyCurrent(msg);
          queue.schedule(() -> cycle(id), 250, TimeUnit.MILLISECONDS);
          return;
        }
        checkAt = now + (engine.low == engine.high ? 1000 : 5000);
      }
      if (updated) {
        previous = hz;
        String msg =
            hz == 0
                ? "当前为排除应用，已让出屏幕刷新率"
                : (!interactive
                    ? ((engine.low == engine.high ? "固定 " : "动态 ") + selection + " Hz  ·  息屏保持")
                    : ((engine.low == engine.high ? "固定 " : "动态 ")
                        + selection
                        + " Hz  ·  已核验 "
                        + actual
                        + " Hz"));
        report(msg);
        notifyCurrent(msg);
      }
      failures = 0;
      queue.schedule(
          () -> cycle(id), hz == 0 || engine.low == engine.high ? 550 : 240, TimeUnit.MILLISECONDS);
    } catch (Exception e) {
      retry(id, e);
    }
  }

  static String key(int a, int b) {
    return a == b ? "" + a : a + "–" + b;
  }

  void finish(int id, Exception error, boolean force) {
    String result = "";
    if (engine != null) {
      try {
        if (force || engine.changed) result = engine.release();
      } catch (Exception ex) {
        result = "释放未确认，请重启手机";
      } finally {
        engine.close();
        engine = null;
      }
    }
    if (request != id) return;
    active = false;
    selection = "";
    actual = 0;
    previous = -2;
    checkAt = 0;
    failures = 0;
    String msg =
        force
            ? (result.isEmpty() ? "已停止" : "已停止 · " + result)
            : "刷新率未生效 · " + (error == null ? "" : error.getMessage() + " ") + result;
    report(msg);
    stopSelfResult(id);
  }

  @Override
  public void onDestroy() {
    request = -1;
    active = false;
    selection = "";
    queue.execute(
        () -> {
          if (engine != null) {
            try {
              if (engine.changed) engine.release();
            } catch (Exception ignored) {
            }
            engine.close();
            engine = null;
          }
        });
    super.onDestroy();
  }

  public IBinder onBind(Intent i) {
    return null;
  }
}
