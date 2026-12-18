package cn.xiaoying.tools;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.os.*;
import java.util.*;
import java.util.concurrent.*;

public final class RateService extends Service {
  static final String CHANNEL = "xy.rate", STOP = "cn.xiaoying.tools.STOP";
  static final ScheduledExecutorService queue = Executors.newSingleThreadScheduledExecutor();
  static volatile String message = "选择档位后开始调度", selection = "";
  static volatile int actual;
  static volatile boolean active;
  static volatile long revision;
  volatile int request;
  Engine engine;
  Set<String> games;
  int previous = -2;
  long checkAt;
  NotificationManager nm;

  @Override
  public void onCreate() {
    super.onCreate();
    nm = getSystemService(NotificationManager.class);
    nm.createNotificationChannel(
        new NotificationChannel(CHANNEL, "刷新率调度", NotificationManager.IMPORTANCE_LOW));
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
            this, 2, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
    return new Notification.Builder(this, CHANNEL)
        .setSmallIcon(R.drawable.icon)
        .setContentTitle("小颖工具  ·  刷新率")
        .setContentText(msg)
        .setContentIntent(view)
        .setOnlyAlertOnce(true)
        .setShowWhen(false)
        .addAction(
            new Notification.Action.Builder((android.graphics.drawable.Icon) null, "停止调度", stop)
                .build())
        .setOngoing(true)
        .build();
  }

  void report(String s) {
    message = s;
    revision++;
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

  @Override
  public int onStartCommand(Intent i, int flags, int id) {
    request = id;
    boolean stop = i == null || STOP.equals(i.getAction());
    int lo = stop ? 0 : i.getIntExtra("low", 0), hi = stop ? 0 : i.getIntExtra("high", 0);
    startForeground(21, note(stop ? "正在解除固定" : "正在校验屏幕模式"));
    active = true;
    report("正在连接显示服务…");
    queue.execute(
        () -> {
          if (request != id) return;
          try {
            if (engine == null) engine = new Engine(true);
            if (stop) {
              finish(id, null, true);
              return;
            }
            games = gameList();
            engine.select(lo, hi);
            previous = -2;
            checkAt = 0;
            cycle(id);
          } catch (Exception ex) {
            finish(id, ex, false);
          }
        });
    return START_NOT_STICKY;
  }

  void cycle(int id) {
    if (request != id) return;
    try {
      PowerManager power = getSystemService(PowerManager.class);
      boolean pause =
          !power.isInteractive()
              || power.isPowerSaveMode()
              || power.getCurrentThermalStatus() >= PowerManager.THERMAL_STATUS_SEVERE
              || getSystemService(KeyguardManager.class).isKeyguardLocked();
      SharedPreferences p = getSharedPreferences("xPrefs", 0);
      Set<String> excluded = new HashSet<>(p.getStringSet("extra", Collections.emptySet()));
      if (p.getBoolean("excludeGames", true)) excluded.addAll(games);
      int hz = engine.tick(!excluded.isEmpty() && !pause, excluded, pause);
      if (request != id) return;
      long now = SystemClock.elapsedRealtime();
      boolean updated = previous != hz;
      if (updated || now >= checkAt) {
        String raw = engine.run(Engine.POLICY);
        actual = Engine.measured(raw);
        if (hz > 0 && (actual != hz || raw.contains("overridePolicy=")))
          throw new java.io.IOException("目标 " + hz + "，屏幕读数 " + actual + " Hz，已停止调度");
        checkAt = now + 5000;
      }
      selection = key(engine.low, engine.high);
      if (updated) {
        previous = hz;
        String msg =
            hz == 0
                ? (pause ? "已暂停 · 锁屏、省电或温控" : "已暂停 · 前台例外或切换中")
                : ((engine.low == engine.high ? "固定 " : "动态 ")
                    + selection
                    + " Hz  ·  已核验 "
                    + actual
                    + " Hz");
        report(msg);
        nm.notify(21, note(msg));
      }
      queue.schedule(
          () -> cycle(id),
          pause ? 1000 : hz == 0 || engine.low == engine.high ? 550 : 240,
          TimeUnit.MILLISECONDS);
    } catch (Exception e) {
      finish(id, e, false);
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
    report((error == null ? "" : ("调度失败 · " + error.getMessage() + " ")) + result);
    stopSelfResult(id);
  }

  @Override
  public void onDestroy() {
    request = -1;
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
