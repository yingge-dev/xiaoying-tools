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
  final Handler h = new Handler(Looper.getMainLooper());
  final Map<String, Glass.Button> choices = new LinkedHashMap<>();
  final ScrollView[] pages = new ScrollView[2];
  final Glass.Button[] tabs = new Glass.Button[2];
  SharedPreferences prefs;
  TextView rate, detail, preview, name, fontStatus;
  LinearLayout content;
  int page;
  long revision = -1;
  boolean busy;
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
    c.setBackground(Glass.panel(this, 23, 0x443d6285, 0x45222242, 0x4da1baff));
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
    root.addView(new Glass.Backdrop(this));
    LinearLayout outer = box(true);
    root.addView(outer, new FrameLayout.LayoutParams(-1, -1));
    outer.setOnApplyWindowInsetsListener(
        (v, wi) -> {
          Insets in =
              wi.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
          v.setPadding(dp(16) + in.left, in.top + dp(8), dp(16) + in.right, dp(10) + in.bottom);
          return wi;
        });
    LinearLayout top = box(false);
    outer.addView(top, lp(-1, dp(52), 0, 0));
    ImageView icon = new ImageView(this);
    icon.setImageResource(R.drawable.icon);
    top.addView(icon, lp(dp(34), dp(34), 0, 3));
    TextView title = bold("  小颖工具", 22);
    top.addView(title, lp(0, -2, 1, 0));
    top.addView(txt("Android   /   1.2.2  ", 12, MUTED));
    FrameLayout body = new FrameLayout(this);
    outer.addView(body, lp(-1, 0, 1, 0));
    LinearLayout dock = box(false);
    dock.setBackground(Glass.panel(this, 26, 0x88527391, 0x78352b60, 0x66bbcfff));
    dock.setPadding(dp(4), dp(3), dp(4), dp(3));
    outer.addView(dock, lp(-1, -2, 0, 0));
    for (int i = 0; i < 2; i++) {
      final int n = i;
      pages[i] = new ScrollView(this);
      pages[i].setVerticalScrollBarEnabled(false);
      content = box(true);
      content.setGravity(Gravity.TOP);
      content.setPadding(0, dp(8), 0, dp(4));
      pages[i].addView(content);
      body.addView(pages[i]);
      if (i == 0) rates();
      else fonts();
      tabs[i] = btn(dock, i == 0 ? "◉   刷新率" : "Aa   字体", () -> show(n));
    }
    setContentView(root);
    show(state == null ? 0 : state.getInt("page"));
    int savedLow = prefs.getInt(RateService.ACTIVE_LOW, 0);
    int savedHigh = prefs.getInt(RateService.ACTIVE_HIGH, 0);
    if (savedLow > 0 && savedHigh >= savedLow && !RateService.active) start(savedLow, savedHigh);
    String path = prefs.getString("selected", "");
    if (!path.isEmpty()) load(new File(path), prefs.getString(path, "字体"));
  }

  void show(int n) {
    page = n;
    for (int i = 0; i < 2; i++) {
      tabs[i].style(n == i);
      pages[i].setVisibility(n == i ? View.VISIBLE : View.GONE);
    }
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
    LinearLayout x = card("应用例外", "进入例外应用时暂停强制切档，退出后自动继续");
    Switch toggle = new Switch(this);
    toggle.setText("排除已识别的游戏");
    toggle.setTextColor(INK);
    toggle.setTextSize(14);
    toggle.setChecked(prefs.getBoolean("excludeGames", true));
    toggle.setOnCheckedChangeListener((b, v) -> prefs.edit().putBoolean("excludeGames", v).apply());
    x.addView(toggle, lp(-1, dp(42), 0, 2));
    btn(x, "管理额外例外", this::exceptions);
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
        .setTitle("勾选额外排除的应用")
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
              toast("额外排除 " + list.size() + " 个应用");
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
    h.post(tick);
  }

  protected void onPause() {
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
    name = txt("系统默认样式", 13, MINT);
    name.setPadding(0, dp(8), 0, dp(10));
    c.addView(name);
    preview = txt("风吹过山野，星光落在湖面。\nAa Bb  0123  ·  小颖工具", 20, INK);
    c.addView(preview);
    fontStatus = txt("先导入或下载字体", 12, MUTED);
    fontStatus.setPadding(0, dp(10), 0, dp(5));
    c.addView(fontStatus);
    LinearLayout row = box(false);
    c.addView(row);
    btn(
            row,
            "＋  导入字体",
            () ->
                startActivityForResult(
                    new Intent(Intent.ACTION_OPEN_DOCUMENT)
                        .setType("*/*")
                        .addCategory(Intent.CATEGORY_OPENABLE),
                    42))
        .style(true);
    btn(row, "本地字体库", this::library);
    c = card("在线字体", "Google Fonts  ·  简体中文  ·  SIL OFL 1.1");
    btn(c, "↓  Noto Sans SC    /    黑体  18 MB", () -> download(false));
    btn(c, "↓  Noto Serif SC   /    宋体  25 MB", () -> download(true));
    c = card("系统主题字体", "适用 HyperOS 已启用的主题字体，首次应用时备份。建议重启后查看全局效果。");
    btn(c, "备份并应用所选字体", () -> confirm(false));
    row = box(false);
    c.addView(row);
    btn(row, "检查备份", () -> task(true, Fonts::check));
    btn(row, "恢复首次备份", () -> confirm(true));
    card("导入说明", "支持 TTF、OTF 和 TTC 首个字面。仅应用通过中英文字形抽查的字体。部分应用使用自带字体。请选择可信来源，切换主题或卸载工具前请先恢复备份。");
  }

  void confirm(boolean restore) {
    if (busy) return;
    if (!restore && (!ready || selected == null)) {
      toast("先选择通过字形检查的字体");
      return;
    }
    File file = selected;
    new AlertDialog.Builder(this)
        .setTitle(restore ? "恢复首次备份？" : "替换主题字体？")
        .setMessage(
            (restore ? "将覆盖当前主题字体。" : "已选 " + name.getText() + "。仅在首次应用时保存原主题字体。")
                + "字形抽查未覆盖全部字符，重启后生效范围取决于系统和应用。请确认来源可信。")
        .setNegativeButton("取消", null)
        .setPositiveButton(
            restore ? "恢复" : "确认应用", (d, w) -> task(true, () -> Fonts.change(file, restore)))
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
        .setTitle("选择预览字体")
        .setItems(names, (d, n) -> load(fs[n], names[n]))
        .show();
  }

  void load(File f, String title) {
    task(true, () -> select(f, title));
  }

  String select(File f, String title) throws Exception {
    Typeface tf = Fonts.load(f);
    boolean ok = Fonts.covers(f, tf);
    prefs.edit().putString("selected", f.getPath()).putString(f.getPath(), title).apply();
    h.post(
        () -> {
          if (isDestroyed()) return;
          selected = f;
          ready = ok;
          name.setText(title);
          preview.setTypeface(tf);
        });
    return ok ? "中英文字形抽查通过 · 可应用" : "样本缺字或使用回退字形 · 仅预览";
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

  void download(boolean serif) {
    task(
        true,
        () -> {
          String dir = serif ? "notoserifsc" : "notosanssc",
              base = serif ? "NotoSerifSC" : "NotoSansSC";
          HttpURLConnection c =
              (HttpURLConnection)
                  new URL(
                          "https://raw.githubusercontent.com/google/fonts/main/ofl/"
                              + dir
                              + "/"
                              + base
                              + "%5Bwght%5D.ttf")
                      .openConnection();
          c.setConnectTimeout(15000);
          c.setReadTimeout(30000);
          try {
            if (c.getResponseCode() != 200)
              throw new IOException("下载失败 HTTP " + c.getResponseCode());
            return store(
                c.getInputStream(),
                base + "[wght].ttf",
                serif
                    ? "050080d9255a86808f2945bffac582b31ef32bc36411ce29563b4961670c66f9"
                    : "a3041811a78c361b1de50f953c805e0244951c21c5bd412f7232ef0d899af0da");
          } finally {
            c.disconnect();
          }
        });
  }

  protected void onDestroy() {
    worker.shutdown();
    super.onDestroy();
  }
}
