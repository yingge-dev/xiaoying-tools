package cn.xiaoying.tools;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
  static final int INK = 0xfff5faff, MUTED = 0xffcad6ea, MINT = 0xff98f4de;
  final ExecutorService worker = Executors.newSingleThreadExecutor();
  final ExecutorService updateExec = Executors.newSingleThreadExecutor();
  final Handler h = new Handler(Looper.getMainLooper());
  final Map<String, Glass.Button> choices = new LinkedHashMap<>();
  final View[] pages = new View[4];
  final Glass.Button[] tabs = new Glass.Button[4];
  SharedPreferences prefs;
  TextView rate, detail, preview, name, fontStatus;
  LinearLayout content;
  LinearLayout topBar;
  Glass.Backdrop snow;
  ToolsPanel tools;
  int page;
  long revision = -1;
  boolean busy;
  boolean updateChecking;
  File selected;
  boolean ready;

  int dp(float x) {
    return Glass.dp(this, x);
  }

  LinearLayout box(boolean vertical) {
    LinearLayout l = new LinearLayout(this);
    l.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
    l.setGravity(Gravity.CENTER_VERTICAL);
    return l;
  }

  LinearLayout.LayoutParams lp(int width, int height, float weight, int margin) {
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(width, height, weight);
    p.setMargins(dp(margin), dp(margin), dp(margin), dp(margin));
    return p;
  }

  TextView txt(String s, int size, int col) {
    TextView v = new TextView(this);
    v.setText(s);
    v.setTextSize(size);
    v.setTextColor(col);
    v.setIncludeFontPadding(false);
    v.setLineSpacing(dp(3), 1);
    return v;
  }

  TextView bold(String s, int sz) {
    TextView t = txt(s, sz, INK);
    t.setTypeface(Typeface.DEFAULT_BOLD);
    return t;
  }

  LinearLayout card(String title, String subtitle) {
    LinearLayout c = box(true);
    c.setPadding(dp(15), dp(14), dp(15), dp(14));
    c.setBackground(Glass.silk(this, 23));
    LinearLayout.LayoutParams p = lp(-1, -2, 0, 0);
    p.bottomMargin = dp(12);
    content.addView(c, p);
    c.addView(bold(title, 17));
    if (subtitle != null) {
      TextView t = txt(subtitle, 12, MUTED);
      t.setPadding(0, dp(5), 0, dp(7));
      c.addView(t);
    }
    return c;
  }

  Glass.Button btn(LinearLayout row, String text, Runnable click) {
    Glass.Button v = new Glass.Button(this, text, 15);
    boolean stack = row.getOrientation() == LinearLayout.VERTICAL;
    row.addView(v, lp(stack ? -1 : 0, dp(46), stack ? 0 : 1, 3));
    v.setOnClickListener(w -> click.run());
    v.setTooltipText(text);
    return v;
  }

  @Override
  public void onCreate(Bundle state) {
    super.onCreate(state);
    prefs = getSharedPreferences("xPrefs", 0);
    getWindow().setDecorFitsSystemWindows(false);
    FrameLayout root = new FrameLayout(this);
    snow = new Glass.Backdrop(this);
    root.addView(snow);
    LinearLayout outer = box(true);
    root.addView(outer, new FrameLayout.LayoutParams(-1, -1));
    outer.setOnApplyWindowInsetsListener(
        (v, wi) -> {
          Insets in =
              wi.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
          int bottom = Math.max(in.bottom, wi.getInsets(WindowInsets.Type.ime()).bottom);
          v.setPadding(dp(16) + in.left, in.top + dp(8), dp(16) + in.right, dp(10) + bottom);
          return wi;
        });
    topBar = box(false);
    LinearLayout top = topBar;
    outer.addView(top, lp(-1, dp(52), 0, 0));
    ImageView icon = new ImageView(this);
    icon.setImageResource(R.drawable.icon);
    top.addView(icon, lp(dp(34), dp(34), 0, 3));
    TextView title = bold("  小颖工具", 22);
    top.addView(title, lp(0, -2, 1, 0));
    TextView version =
        txt(
            String.format(Locale.CHINA, "Android  /  %s  ·  检查更新", Updater.currentVersion(this)),
            11,
            MUTED);
    version.setOnClickListener(v -> checkForUpdate(true));
    top.addView(version);
    FrameLayout body = new FrameLayout(this);
    outer.addView(body, lp(-1, 0, 1, 0));
    LinearLayout dock = box(false);
    dock.setBackground(Glass.silk(this, 26));
    dock.setPadding(dp(4), dp(3), dp(4), dp(3));
    outer.addView(dock, lp(-1, -2, 0, 0));
    for (int i = 0; i < 4; i++) {
      final int n = i;
      if (i == 1 || i == 2) {
        LinearLayout pageRoot = box(true);
        pageRoot.setGravity(Gravity.TOP);
        pageRoot.setPadding(0, dp(6), 0, 0);
        pages[i] = pageRoot;
        body.addView(pageRoot);
        if (i == 1) {
          tools = new ToolsPanel(this);
          tools.buildFile(pageRoot);
        } else tools.buildTerminal(pageRoot);
      } else {
        ScrollView page = new ScrollView(this);
        page.setVerticalScrollBarEnabled(false);
        content = box(true);
        content.setGravity(Gravity.TOP);
        content.setPadding(0, dp(8), 0, dp(4));
        page.addView(content);
        pages[i] = page;
        body.addView(page);
        if (i == 0) rates();
        else fonts();
      }
      tabs[i] =
          btn(
              dock,
              i == 0 ? "◉ 刷新率" : i == 1 ? "▤ 文件管理" : i == 2 ? ">_ 终端" : "Aa 字体",
              () -> show(n));
    }
    setContentView(root);
    show(state == null ? 0 : state.getInt("page"));
    int savedLow = prefs.getInt(RateService.ACTIVE_LOW, 0);
    int savedHigh = prefs.getInt(RateService.ACTIVE_HIGH, 0);
    if (savedLow > 0 && savedHigh >= savedLow && !RateService.active) start(savedLow, savedHigh);
    String path = prefs.getString("selected", "");
    if (!path.isEmpty()) load(new File(path), prefs.getString(path, "字体"));
    h.postDelayed(
        () -> {
          if (!isDestroyed()) checkForUpdate(false);
        },
        1500);
  }

  void show(int n) {
    if (n < 0 || n > 3) n = 0;
    page = n;
    for (int i = 0; i < 4; i++) {
      tabs[i].style(n == i);
      pages[i].setVisibility(n == i ? View.VISIBLE : View.GONE);
    }
    if ((n == 1 || n == 2) && tools != null) tools.onShown(n);
    if (topBar != null) topBar.setVisibility(n == 1 || n == 2 ? View.GONE : View.VISIBLE);
    pages[n].setAlpha(.55f);
    pages[n].animate().alpha(1).setDuration(180).start();
  }

  protected void onSaveInstanceState(Bundle b) {
    super.onSaveInstanceState(b);
    b.putInt("page", page);
  }

  void rates() {
    LinearLayout hero = card("屏幕刷新率", null);
    LinearLayout row = box(false);
    hero.addView(row);
    rate = bold("— Hz", 43);
    row.addView(rate, lp(0, dp(65), 1, 0));
    row.addView(new Glass.Wave(this), lp(dp(106), dp(46), 0, 2));
    detail = txt(RateService.message, 13, MINT);
    hero.addView(detail);
    row = box(false);
    hero.addView(row);
    btn(row, "隐藏到后台", this::hideToBackground);
    btn(
        row,
        "核验读数",
        () ->
            task(
                false,
                () -> {
                  try (Engine e = new Engine(true)) {
                    return "上次核验  ·  " + Engine.describe(e.run(Engine.POLICY));
                  }
                }));
    btn(row, "停止并释放", () -> start(0, 0));
    int[] rates = refreshRates();
    LinearLayout fixed = card("固定档位", "选择全局屏幕刷新率，单位 Hz（自动读取本机档位）");
    for (int i = 0; i < rates.length; i++) {
      if (i % 4 == 0) {
        row = box(false);
        fixed.addView(row);
      }
      choice(row, rates[i], rates[i]);
    }
    List<int[]> pairs = RefreshOptions.pairs(rates);
    if (!pairs.isEmpty()) {
      LinearLayout dyn = card("动态刷新率", "交互时升档，约 2.2 秒无操作后回落");
      for (int i = 0; i < pairs.size(); i++) {
        if (i % 2 == 0) {
          row = box(false);
          dyn.addView(row);
        }
        int[] pair = pairs.get(i);
        choice(row, pair[0], pair[1]);
      }
    }
    LinearLayout x = card("按应用暂停切档", "选中的应用打开时暂停强制切档，退出后自动恢复");
    Switch toggle = new Switch(this);
    toggle.setText("已识别的游戏自动暂停");
    toggle.setTextColor(INK);
    toggle.setTextSize(14);
    toggle.setChecked(prefs.getBoolean("excludeGames", true));
    toggle.setOnCheckedChangeListener((b, v) -> prefs.edit().putBoolean("excludeGames", v).apply());
    x.addView(toggle, lp(-1, dp(42), 0, 2));
    btn(x, "选择应用…", this::exceptions);
    card(
        "刷新率说明",
        "自动读取本机支持的刷新率。固定档位由前台服务持续保持，锁屏、省电或发热时不会自动取消；动态档位在触摸时升档，约"
            + " 2.2 秒后回落。停止后若系统仍保留强制范围，可能需手动重启才能完全复原。顶部显示系统报告的刷新率，核验读数由"
            + " SurfaceFlinger 提供。右滑返回或按返回键会把界面隐藏到后台并移出最近任务，刷新率继续生效；点通知栏可重新打开。");
  }

  void hideToBackground() {
    finishAndRemoveTask();
    toast("已隐藏到后台，刷新率继续；点通知栏可返回");
  }

  @Override
  public void onBackPressed() {
    hideToBackground();
  }

  int[] refreshRates() {
    Display display = getWindowManager().getDefaultDisplay();
    Display.Mode current = display.getMode();
    Display.Mode[] modes = display.getSupportedModes();
    float[] sameResolution = new float[modes == null ? 0 : modes.length];
    int n = 0;
    if (modes != null)
      for (Display.Mode mode : modes)
        if (mode.getPhysicalWidth() == current.getPhysicalWidth()
            && mode.getPhysicalHeight() == current.getPhysicalHeight())
          sameResolution[n++] = mode.getRefreshRate();
    return RefreshOptions.rates(current.getRefreshRate(), Arrays.copyOf(sameResolution, n));
  }

  void choice(LinearLayout row, int a, int b) {
    String k = RateService.key(a, b);
    Glass.Button btn = btn(row, k, () -> start(a, b));
    btn.setTooltipText(a == b ? "固定在 " + a + " Hz" : "静止 " + a + " Hz，交互 " + b + " Hz");
    choices.put(k, btn);
  }

  void exceptions() {
    android.content.pm.PackageManager pm = getPackageManager();
    Map<String, String> apps = new TreeMap<>();
    for (android.content.pm.ResolveInfo r :
        pm.queryIntentActivities(
            new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0))
      apps.put(r.activityInfo.packageName, r.loadLabel(pm).toString());
    List<String> keys = new ArrayList<>(apps.keySet());
    keys.sort((a, b) -> apps.get(a).compareTo(apps.get(b)));
    Set<String> list = new HashSet<>(prefs.getStringSet("extra", Collections.emptySet()));
    String[] labels = new String[keys.size()];
    boolean[] checks = new boolean[keys.size()];
    int i = 0;
    for (String k : keys) {
      labels[i] = apps.get(k) + "\n" + k;
      checks[i++] = list.contains(k);
    }
    new AlertDialog.Builder(this)
        .setTitle("选择要暂停切档的应用")
        .setMultiChoiceItems(
            labels,
            checks,
            (d, j, on) -> {
              if (on) list.add(keys.get(j));
              else list.remove(keys.get(j));
            })
        .setPositiveButton(
            "保存",
            (d, w) -> {
              prefs.edit().putStringSet("extra", list).apply();
              toast("已选择 " + list.size() + " 个应用");
            })
        .setNegativeButton("取消", null)
        .show();
  }

  void start(int a, int b) {
    if (a > 0 && !prefs.getBoolean("informed", false)) {
      new AlertDialog.Builder(this)
          .setTitle("开启 Root 刷新率保持")
          .setMessage(
              "服务会在后台读取交互时间和前台应用，并保持所选刷新率。锁屏、省电模式或发热时不会自动取消固定档位；固定高刷会增加耗电和发热，请自行留意。停止后可能转回系统控制，完整恢复厂商原策略可能需要手动重启。请先在"
                  + " Root 管理器授权小颖工具。")
          .setNegativeButton("取消", null)
          .setPositiveButton(
              "继续",
              (d, w) -> {
                prefs.edit().putBoolean("informed", true).apply();
                start(a, b);
              })
          .show();
      return;
    }
    try {
      if (a > 0
          && Build.VERSION.SDK_INT >= 33
          && checkSelfPermission("android.permission.POST_NOTIFICATIONS")
              != PackageManager.PERMISSION_GRANTED
          && prefs.getInt("notificationAskedUid", -1) != android.os.Process.myUid()) {
        prefs.edit().putInt("notificationAskedUid", android.os.Process.myUid()).apply();
        requestPermissions(new String[] {"android.permission.POST_NOTIFICATIONS"}, 3);
      }
      Intent i = new Intent(this, RateService.class).putExtra("low", a).putExtra("high", b);
      if (a == 0) i.setAction(RateService.STOP);
      startForegroundService(i);
      detail.setText("正在提交请求…");
    } catch (Exception ex) {
      error(ex);
    }
  }

  final Runnable tick =
      new Runnable() {
        public void run() {
          if (page == 0) {
            int hz = Math.round(getWindowManager().getDefaultDisplay().getMode().getRefreshRate());
            String s = hz + " Hz";
            if (!s.contentEquals(rate.getText())) rate.setText(s);
            if (revision != RateService.revision) {
              revision = RateService.revision;
              detail.setText(RateService.message);
              for (Map.Entry<String, Glass.Button> e : choices.entrySet())
                e.getValue().style(e.getKey().equals(RateService.selection));
            }
          }
          h.postDelayed(this, 450);
        }
      };

  protected void onResume() {
    super.onResume();
    if (snow != null) snow.setPaused(false);
    if (tools != null) tools.onResume();
    h.post(tick);
  }

  protected void onPause() {
    if (snow != null) snow.setPaused(true);
    h.removeCallbacks(tick);
    super.onPause();
  }

  void toast(String msg) {
    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
  }

  void error(Exception ex) {
    String s = ex.getMessage();
    if (s == null || s.trim().isEmpty()) s = "请检查 Root 授权、主题字体路径及文件权限";
    new AlertDialog.Builder(this)
        .setTitle("操作未完成")
        .setMessage(s)
        .setPositiveButton("知道了", null)
        .show();
  }

  void task(boolean font, Callable<String> action) {
    if (busy) {
      toast("请等待当前任务结束");
      return;
    }
    busy = true;
    TextView info = font ? fontStatus : detail;
    info.setText("正在处理…");
    worker.execute(
        () -> {
          try {
            String result = action.call();
            h.post(
                () -> {
                  busy = false;
                  if (isDestroyed()) return;
                  info.setText(result);
                  toast(result);
                });
          } catch (Exception ex) {
            h.post(
                () -> {
                  busy = false;
                  if (isDestroyed()) return;
                  info.setText("操作未完成");
                  error(ex);
                });
          }
        });
  }

  void fonts() {
    LinearLayout c = card("字形预览", null);
    name = txt("当前预览 · 系统默认样式", 13, MINT);
    name.setPadding(0, dp(8), 0, dp(10));
    c.addView(name);
    preview = txt("风吹过山野，星光落在湖面。\nAa Bb  0123  ·  小颖工具", 20, INK);
    c.addView(preview);
    fontStatus = txt("先导入或下载字体；这里只做预览，不会自动修改系统", 12, MUTED);
    fontStatus.setPadding(0, dp(10), 0, dp(5));
    c.addView(fontStatus);
    LinearLayout row = box(false);
    c.addView(row);
    btn(
            row,
            "＋  导入 TTF/OTF/TTC",
            () ->
                startActivityForResult(
                    new Intent(Intent.ACTION_OPEN_DOCUMENT)
                        .setType("*/*")
                        .addCategory(Intent.CATEGORY_OPENABLE),
                    42))
        .style(true);
    btn(row, "本地字体库", this::library);
    btn(c, "应用当前预览字体…", () -> confirm(false));
    TextView applyHint =
        txt("选择、导入或下载只会保存到本地字体库并切换预览，不会自动应用。" + "只有点「应用当前预览字体…」并再次确认后，才会写入系统主题字体。", 11, MUTED);
    applyHint.setPadding(0, dp(8), 0, dp(2));
    c.addView(applyHint);
    c = card("在线字体", "Google Fonts / OpenHarmony · 下载后进入本地字体库，仅预览，不会自动应用");
    for (OnlineFonts.Source f : OnlineFonts.ALL) btn(c, f.button, () -> download(f));
    TextView licenseHint =
        txt(
            "HarmonyOS Sans 字体版权归 Huawei Device Co., Ltd.，按 HarmonyOS Sans Fonts"
                + " License Agreement 使用，未修改。保时捷相关字体没有明确再分发许可，不提供在线下载；"
                + "已导入的本地文件仍可使用。",
            11,
            MUTED);
    licenseHint.setPadding(0, dp(8), 0, dp(2));
    c.addView(licenseHint);
    c =
        card(
            "系统主题字体（仅 M332BF）",
            "只有在上方点「应用当前预览字体…」并确认后才会写入；写入前会备份当前主题字体" + "（不一定等于出厂字体）。完成后可重启手机，或点下方「立即生效（软重启界面）…」。");
    row = box(false);
    c.addView(row);
    btn(row, "检查备份", () -> task(true, Fonts::check));
    btn(row, "恢复应用前备份", () -> confirm(true));
    btn(c, "立即生效（软重启界面）…", this::confirmSoftRestart);
    TextView weightHint =
        txt(
            "提示：全局正文建议用常规/Medium 字重；超粗/Black 字重会让小字显得过重。"
                + "若觉得字重怪，先点「恢复应用前备份」。软重启不用重新开机，但会黑屏几秒、"
                + "关闭所有 App 并需要重新解锁。",
            11,
            MUTED);
    weightHint.setPadding(0, dp(7), 0, dp(2));
    c.addView(weightHint);
    card(
        "导入说明",
        "支持 TTF、OTF、TTC（首个字面，含 OTC）预览。只有 TrueType（glyf、通常为 TTF）字体"
            + "可以应用到系统主题；OTF/CFF、斜体或行高度量异常的字体仅支持预览，避免系统文字错位/"
            + "大块空白。选择、导入或下载不写系统；仅“应用当前预览字体…”并确认后才替换。"
            + "部分应用使用自带字体。请选择可信来源，切换主题或卸载工具前请先恢复备份。");
  }

  void confirm(boolean restore) {
    if (busy) return;
    if (!restore && (!ready || selected == null)) {
      toast("先选择可应用到系统的 TTF/TrueType 字体（OTF/CFF 等仅支持预览）");
      return;
    }
    File file = selected;
    new AlertDialog.Builder(this)
        .setTitle(restore ? "恢复应用前备份？" : "确认应用到系统字体？")
        .setMessage(
            restore
                ? "将用本工具首次应用前保存的备份覆盖当前主题字体。备份不一定等于手机出厂字体。" + "此操作需要你确认；完成后建议手动重启手机。"
                : "当前只是预览，尚未修改系统。\n\n点“确认应用”后才会把「"
                    + name.getText().toString().replaceFirst("^当前预览 · ", "")
                    + "」写入系统主题字体。首次应用前会保存当前主题字体作为备份（不一定等于出厂字体）；"
                    + "完成后需要手动重启手机才能看到新字形。")
        .setNegativeButton("取消", null)
        .setPositiveButton(
            restore ? "恢复" : "确认应用", (d, w) -> task(true, () -> Fonts.change(file, restore)))
        .show();
  }

  void confirmSoftRestart() {
    if (busy) {
      toast("请等待当前任务结束");
      return;
    }
    new AlertDialog.Builder(this)
        .setTitle("立即生效（软重启界面）？")
        .setMessage(
            "将重新启动安卓系统框架（zygote），让系统界面和所有 App 重新加载字体。"
                + "屏幕会黑几秒、所有 App 会关闭、需要重新解锁；不会关闭手机电源。"
                + "保存的固定刷新率会在系统恢复后重新启动。")
        .setNegativeButton("取消", null)
        .setPositiveButton(
            "立即软重启",
            (d, w) ->
                task(
                    true,
                    () -> {
                      Root.run("setprop ctl.restart zygote");
                      return "已请求软重启，请稍候重新解锁";
                    }))
        .show();
  }

  void library() {
    if (busy) return;
    File[] fs = new File(getFilesDir(), "fonts").listFiles(f -> f.getName().endsWith(".font"));
    if (fs == null || fs.length == 0) {
      toast("还没有保存字体");
      return;
    }
    String[] names = new String[fs.length];
    for (int i = 0; i < fs.length; i++)
      names[i] = prefs.getString(fs[i].getPath(), "本地字体 " + (i + 1));
    new AlertDialog.Builder(this)
        .setTitle("本地字体库 · 仅预览")
        .setItems(names, (d, n) -> load(fs[n], names[n]))
        .setNegativeButton("关闭", null)
        .show();
  }

  void load(File f, String title) {
    task(true, () -> select(f, title));
  }

  String select(File f, String title) throws Exception {
    Typeface tf = Fonts.load(f);
    boolean ok = Fonts.covers(f, tf);
    String blocker = ok ? Fonts.themeBlocker(f) : null;
    prefs.edit().putString("selected", f.getPath()).putString(f.getPath(), title).apply();
    h.post(
        () -> {
          if (isDestroyed()) return;
          selected = f;
          ready = ok && blocker == null;
          name.setText(String.format(Locale.CHINA, "当前预览 · %s", title));
          preview.setTypeface(tf);
        });
    if (!ok) return "样本缺字或使用回退字形 · 仅预览，不能应用";
    if (blocker != null) return "已通过字形抽查，但不能应用到系统：" + blocker;
    if (f.getName().equals(Fonts.themeHash() + ".font")) return "当前系统主题字体就是这个字体 · 已应用";
    return "中英文字形抽查通过 · 仅预览，尚未应用（需手动点「应用当前预览字体…」）";
  }

  String store(InputStream in, String label, String expected) throws Exception {
    try (InputStream stream = in) {
      if (in == null) throw new IOException("文件读取失败");
      File f =
          Fonts.save(
              this,
              stream,
              expected,
              n ->
                  h.post(
                      () ->
                          fontStatus.setText(
                              String.format(Locale.CHINA, "正在载入  %.1f MB", n / 1048576f))));
      return select(f, label);
    }
  }

  protected void onActivityResult(int req, int code, Intent data) {
    super.onActivityResult(req, code, data);
    if (tools != null && tools.onActivityResult(req, code, data)) return;
    if (req != 42 || code != RESULT_OK || data == null || data.getData() == null) return;
    Uri uri = data.getData();
    task(
        true,
        () -> {
          String label = "导入字体";
          try (Cursor cur =
              getContentResolver()
                  .query(uri, new String[] {OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cur != null && cur.moveToFirst() && !cur.isNull(0)) label = cur.getString(0);
          }
          return store(getContentResolver().openInputStream(uri), label, null);
        });
  }

  void download(OnlineFonts.Source src) {
    task(
        true,
        () -> {
          File cached = new File(new File(getFilesDir(), "fonts"), src.sha256 + ".font");
          if (cached.isFile()) return select(cached, src.label);
          HttpURLConnection c = (HttpURLConnection) new URL(src.url).openConnection();
          c.setConnectTimeout(15000);
          c.setReadTimeout(30000);
          try {
            if (c.getResponseCode() != 200)
              throw new IOException("下载失败 HTTP " + c.getResponseCode());
            return store(c.getInputStream(), src.label, src.sha256);
          } finally {
            c.disconnect();
          }
        });
  }

  void checkForUpdate(boolean manual) {
    if (updateChecking) {
      if (manual) toast("正在检查更新…");
      return;
    }
    updateChecking = true;
    if (manual) toast("正在检查更新…");
    final String current = Updater.currentVersion(this);
    updateExec.execute(
        () -> {
          try {
            Updater.Info info = Updater.latest();
            boolean newer = Updater.compareVersion(info.version, current) > 0;
            h.post(
                () -> {
                  updateChecking = false;
                  if (isDestroyed()) return;
                  if (newer) {
                    String seen = prefs.getString("lastUpdatePrompt", "");
                    if (manual || !info.version.equals(seen)) {
                      prefs.edit().putString("lastUpdatePrompt", info.version).apply();
                      showUpdateDialog(current, info);
                    }
                  } else if (manual) {
                    new AlertDialog.Builder(this)
                        .setTitle("已是最新版本")
                        .setMessage(
                            "当前版本：v"
                                + current
                                + "\n最新版本：v"
                                + info.version
                                + "\n\n本次更新内容：\n"
                                + notesForDialog(info.notes))
                        .setPositiveButton("知道了", null)
                        .show();
                  }
                });
          } catch (Exception ex) {
            h.post(
                () -> {
                  updateChecking = false;
                  if (isDestroyed()) return;
                  if (manual) {
                    String s = ex.getMessage();
                    new AlertDialog.Builder(this)
                        .setTitle("检查更新失败")
                        .setMessage(
                            "无法读取更新信息"
                                + (s == null || s.trim().isEmpty() ? "" : "：" + s)
                                + "\n请检查网络后重试。")
                        .setPositiveButton("知道了", null)
                        .show();
                  }
                });
          }
        });
  }

  String notesForDialog(String notes) {
    String s = notes == null ? "" : notes.trim();
    if (s.isEmpty()) return "（暂无更新说明）";
    if (s.length() > 6000) s = s.substring(0, 6000) + "\n…";
    return s;
  }

  void showUpdateDialog(String current, Updater.Info info) {
    AlertDialog.Builder b =
        new AlertDialog.Builder(this)
            .setTitle("软件有更新 · v" + info.version)
            .setMessage(
                "当前版本：v"
                    + current
                    + "\n新版本：v"
                    + info.version
                    + "\n\n更新内容：\n"
                    + notesForDialog(info.notes))
            .setNegativeButton(Updater.DOWNLOAD_URL.isEmpty() ? "知道了" : "稍后", null);
    if (!Updater.DOWNLOAD_URL.isEmpty())
      b.setPositiveButton(
          "前往下载",
          (d, w) -> {
            try {
              startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(Updater.DOWNLOAD_URL)));
            } catch (Exception ex) {
              error(ex);
            }
          });
    b.show();
  }

  protected void onDestroy() {
    if (tools != null) tools.destroy();
    updateExec.shutdownNow();
    worker.shutdown();
    super.onDestroy();
  }
}
