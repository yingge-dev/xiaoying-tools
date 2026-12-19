package cn.xiaoying.tools;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.text.InputType;
import android.text.TextUtils;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;

/** Middle tab: two-pane file browser and a small root shell/script terminal. */
final class ToolsPanel {
  static final int REQUEST_SCRIPT = 431;
  final MainActivity a;
  final ExecutorService io = Executors.newFixedThreadPool(2);
  final ExecutorService termExec = Executors.newSingleThreadExecutor();
  final String internal = Environment.getExternalStorageDirectory().getAbsolutePath();
  final String[] path = {internal, internal};
  final int[] seq = {0, 0};
  final LinearLayout[] lists = new LinearLayout[2];
  final TextView[] pathLabel = new TextView[2];
  final TextView[] meta = new TextView[2];
  final ScrollView[] listScroll = new ScrollView[2];

  @SuppressWarnings("unchecked")
  final List<Entry>[] currentEntries = new List[2];

  int active;
  boolean rootAccess, rootChecked, rootChecking;
  TextView fmStatus, fmStorage, termSub, termOut;
  Glass.Button grantBtn;
  Glass.Button scriptBtn, termRun, termStop;
  EditText termInput;
  ScrollView termScroll;
  String selectedScript;
  volatile java.lang.Process termProc;
  volatile int termGen;
  volatile boolean termStopping;
  boolean termRunning;
  boolean scanning;

  ToolsPanel(MainActivity activity) {
    a = activity;
  }

  static String bytes(long n) {
    if (n < 1024) return n + " B";
    if (n < 1048576) return String.format(Locale.CHINA, "%.1f KB", n / 1024f);
    return String.format(Locale.CHINA, "%.1f MB", n / 1048576f);
  }

  LinearLayout addCard(LinearLayout parent, String title, String subtitle) {
    LinearLayout c = a.box(true);
    c.setGravity(Gravity.TOP);
    c.setPadding(a.dp(15), a.dp(14), a.dp(15), a.dp(14));
    c.setBackground(Glass.silk(a, 23));
    LinearLayout.LayoutParams p = a.lp(-1, -2, 0, 0);
    p.bottomMargin = a.dp(12);
    parent.addView(c, p);
    c.addView(a.bold(title, 17));
    if (subtitle != null) {
      TextView t = a.txt(subtitle, 12, MainActivity.MUTED);
      t.setPadding(0, a.dp(5), 0, a.dp(7));
      c.addView(t);
    }
    return c;
  }

  void buildFile(LinearLayout parent) {
    LinearLayout c = fullCard(parent, "文件管理");
    fmStatus = a.txt("正在检查 Root 权限…", 12, MainActivity.MINT);
    fmStatus.setPadding(0, a.dp(3), 0, a.dp(5));
    c.addView(fmStatus);
    fmStorage = a.txt("储存: …", 11, MainActivity.MUTED);
    fmStorage.setPadding(0, 0, 0, a.dp(5));
    c.addView(fmStorage);
    LinearLayout cols = a.box(false);
    cols.setBaselineAligned(false);
    for (int i = 0; i < 2; i++) {
      final int p = i;
      LinearLayout col = a.box(true);
      col.setGravity(Gravity.TOP);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1f);
      lp.setMargins(a.dp(2), 0, a.dp(2), 0);
      cols.addView(col, lp);
      pathLabel[p] = a.txt("…", 13, 0xffb9e7ff);
      pathLabel[p].setTypeface(Typeface.DEFAULT_BOLD);
      pathLabel[p].setMaxLines(2);
      pathLabel[p].setEllipsize(TextUtils.TruncateAt.END);
      pathLabel[p].setPadding(a.dp(6), a.dp(6), a.dp(6), a.dp(3));
      pathLabel[p].setOnClickListener(v -> setActive(p));
      pathLabel[p].setOnLongClickListener(
          v -> {
            showBookmarks(p);
            return true;
          });
      col.addView(pathLabel[p]);
      meta[p] = a.txt("文件夹: 0  文件: 0", 10, MainActivity.MUTED);
      meta[p].setPadding(a.dp(6), 0, a.dp(6), a.dp(3));
      col.addView(meta[p]);
      lists[p] = a.box(true);
      lists[p].setGravity(Gravity.TOP);
      listScroll[p] = new ScrollView(a);
      listScroll[p].addView(lists[p]);
      col.addView(listScroll[p], new LinearLayout.LayoutParams(-1, 0, 1f));
    }
    c.addView(cols, new LinearLayout.LayoutParams(-1, 0, 1f));
    grantBtn =
        a.btn(
            c,
            "授予内部存储访问权限…",
            () -> {
              try {
                a.startActivity(
                    new Intent(
                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:" + a.getPackageName())));
              } catch (Exception ex) {
                a.error(ex);
              }
            });
    grantBtn.setVisibility(View.GONE);
    LinearLayout actions = a.box(false);
    c.addView(actions);
    a.btn(actions, "↑ 上级", this::up);
    a.btn(actions, "⇄ 切换栏", () -> setActive(active == 0 ? 1 : 0));
    a.btn(actions, "＋ 新建", this::newEntryDialog);
    a.btn(actions, "⟳ 刷新", this::refreshBoth);
    updateStatus();
  }

  void buildTerminal(LinearLayout parent) {
    LinearLayout c = fullCard(parent, "交互终端");
    termSub = a.txt("普通用户 · 正在检查 Root…", 12, MainActivity.MINT);
    termSub.setPadding(0, a.dp(3), 0, a.dp(5));
    c.addView(termSub);
    scriptBtn = a.btn(c, "选择 .sh 脚本…", this::scanScripts);
    a.btn(c, "＋ 添加 .sh 脚本…", this::addScriptDialog);
    LinearLayout actions = a.box(false);
    c.addView(actions);
    termRun = a.btn(actions, "执行", this::runSelected);
    termStop = a.btn(actions, "停止", this::stopCommand);
    a.btn(actions, "清屏", this::clearTerminal);
    termScroll = new ScrollView(a);
    termScroll.setBackground(Glass.panel(a, 14, 0x59061324, 0x990b1b2a, 0x33ffffff));
    termOut = a.txt("小颖工具 · 终端\nRoot 命令权限很高，只运行可信脚本。\n\n", 13, 0xffe5f6ff);
    termOut.setTypeface(Typeface.MONOSPACE);
    termOut.setLineSpacing(a.dp(2), 1);
    termOut.setTextIsSelectable(true);
    termOut.setPadding(a.dp(11), a.dp(10), a.dp(11), a.dp(10));
    termScroll.addView(termOut);
    c.addView(termScroll, new LinearLayout.LayoutParams(-1, 0, 1f));
    LinearLayout inputRow = a.box(false);
    c.addView(inputRow);
    termInput = new EditText(a);
    termInput.setHint("输入命令，回车发送…");
    termInput.setTextColor(MainActivity.INK);
    termInput.setHintTextColor(MainActivity.MUTED);
    termInput.setTextSize(14);
    termInput.setSingleLine(true);
    termInput.setImeOptions(EditorInfo.IME_ACTION_SEND);
    termInput.setBackground(Glass.panel(a, 12, 0x2bffffff, 0x14ffffff, 0x55ffffff));
    termInput.setPadding(a.dp(12), 0, a.dp(12), 0);
    inputRow.addView(termInput, a.lp(0, a.dp(46), 1, 3));
    termInput.setOnEditorActionListener(
        (v, action, ev) -> {
          if (action == EditorInfo.IME_ACTION_SEND) {
            sendInput();
            return true;
          }
          return false;
        });
    Glass.Button send = new Glass.Button(a, "发送", 15);
    inputRow.addView(send, a.lp(a.dp(72), a.dp(46), 0, 3));
    send.setOnClickListener(v -> sendInput());
    setTermRunning(false);
  }

  LinearLayout fullCard(LinearLayout parent, String title) {
    LinearLayout c = a.box(true);
    c.setGravity(Gravity.TOP);
    c.setPadding(a.dp(11), a.dp(9), a.dp(11), a.dp(8));
    c.setBackground(Glass.silk(a, 23));
    parent.addView(c, new LinearLayout.LayoutParams(-1, -1));
    c.addView(a.bold(title, 20));
    return c;
  }

  void updateStatus() {
    if (fmStatus == null) return;
    if (fmStorage != null) {
      try {
        StatFs sf = new StatFs(internal);
        fmStorage.setText(
            String.format(
                Locale.CHINA,
                "储存: %.2fG/%.2fG",
                sf.getAvailableBytes() / 1073741824.0,
                sf.getTotalBytes() / 1073741824.0));
      } catch (Exception ignored) {
      }
    }
    for (int i = 0; i < 2; i++) {
      if (pathLabel[i] == null) continue;
      pathLabel[i].setBackground(
          Glass.panel(
              a,
              10,
              i == active ? 0x3066d8e8 : 0x0affffff,
              i == active ? 0x2060b8d8 : 0x05ffffff,
              i == active ? 0x99c5f8ff : 0x33ffffff));
      pathLabel[i].setText(path[i]);
    }
    if (!rootChecked) {
      fmStatus.setText(rootChecking ? "正在检查 Root 权限…" : "准备检查 Root…");
    } else if (rootAccess) {
      fmStatus.setText(
          String.format(
              Locale.CHINA, "ROOT · 左: 内部存储 / 右: 根目录 · 当前栏: %s", active == 0 ? "左" : "右"));
    } else {
      fmStatus.setText(
          String.format(
              Locale.CHINA,
              "内部存储 · 双面板 · 当前栏: %s%s",
              active == 0 ? "左" : "右",
              Environment.isExternalStorageManager() ? " · 未获 Root" : " · 未获 Root / 存储权限"));
    }
    if (grantBtn != null) {
      boolean need = rootChecked && !rootAccess && !Environment.isExternalStorageManager();
      grantBtn.setVisibility(need ? View.VISIBLE : View.GONE);
    }
    if (termSub != null) {
      termSub.setText(
          String.format(
                  Locale.CHINA,
                  "%s · %s%s%s",
                  rootChecked ? (rootAccess ? "root" : "普通用户") : "正在检查 Root",
                  Build.MODEL,
                  rootChecked && rootAccess ? "" : rootChecked ? " · 无 Root" : "",
                  termRunning ? " · 运行中" : ""));
    }
  }

  void checkRoot() {
    if (rootChecked || rootChecking) return;
    rootChecking = true;
    updateStatus();
    io.execute(
        () -> {
          boolean ok = false;
          try {
            ok = "0".equals(Root.run("id -u").trim());
          } catch (Exception ignored) {
          }
          final boolean hasRoot = ok;
          a.h.post(
              () -> {
                rootChecking = false;
                rootChecked = true;
                rootAccess = hasRoot;
                if (hasRoot) {
                  path[0] = internal;
                  path[1] = "/";
                } else {
                  ensureInternal();
                }
                updateStatus();
                refreshBoth();
              });
        });
  }

  void ensureInternal() {
    for (int i = 0; i < 2; i++)
      if (path[i] == null || !path[i].startsWith(internal)) path[i] = internal;
  }

  void onShown(int page) {
    if (!rootChecked) checkRoot();
    else {
      updateStatus();
      if (page == 1) refreshBoth();
    }
  }

  void onResume() {
    if (!rootChecked) return;
    if (!rootAccess) refreshBoth();
  }

  void setActive(int p) {
    active = p;
    updateStatus();
  }

  void up() {
    path[active] = parent(active, path[active]);
    refresh(active);
  }

  void newEntryDialog() {
    new AlertDialog.Builder(a)
        .setTitle("新建")
        .setItems(
            new String[] {"新建文件夹…", "新建空文件…"},
            (d, i) -> {
              EditText input = new EditText(a);
              input.setSingleLine(true);
              input.setTextColor(MainActivity.INK);
              input.setHintTextColor(MainActivity.MUTED);
              input.setHint(i == 0 ? "文件夹名" : "文件名");
              input.setPadding(a.dp(18), a.dp(12), a.dp(18), a.dp(12));
              final boolean makeDir = i == 0;
              new AlertDialog.Builder(a)
                  .setTitle(makeDir ? "新建文件夹" : "新建空文件")
                  .setView(input)
                  .setNegativeButton("取消", null)
                  .setPositiveButton(
                      "创建",
                      (dd, w) -> {
                        String name = input.getText().toString().trim();
                        if (name.isEmpty() || name.contains("/") || name.contains("\\")) {
                          a.toast("名称无效");
                          return;
                        }
                        String dest =
                            (path[active].endsWith("/") ? path[active] : path[active] + "/") + name;
                        io.execute(
                            () -> {
                              try {
                                String cmd = (makeDir ? "mkdir " : "touch ") + Root.quote(dest);
                                if (rootAccess)
                                  Root.run("[ -e " + Root.quote(dest) + " ] && exit 9; " + cmd);
                                else {
                                  File f = new File(dest);
                                  if (f.exists()) throw new IOException("同名项目已存在");
                                  if (makeDir ? !f.mkdirs() : !f.createNewFile())
                                    throw new IOException("创建失败");
                                }
                                a.h.post(
                                    () -> {
                                      a.toast("已创建：" + name);
                                      refresh(active);
                                    });
                              } catch (Exception ex) {
                                a.h.post(
                                    () ->
                                        a.toast(
                                            ex.getMessage() == null ? "创建失败" : ex.getMessage()));
                              }
                            });
                      })
                  .show();
            })
        .setNegativeButton("取消", null)
        .show();
  }

  void refreshBoth() {
    refresh(0);
    refresh(1);
  }

  static final class Entry {
    final String name, path;
    final boolean dir;
    final long size, time;

    Entry(String name, String path, boolean dir, long size, long time) {
      this.name = name;
      this.path = path;
      this.dir = dir;
      this.size = size;
      this.time = time;
    }
  }

  void refresh(int p) {
    final String target = path[p];
    final int id = ++seq[p];
    final boolean asRoot = rootAccess;
    pathLabel[p].setText(target);
    io.execute(
        () -> {
          List<Entry> out = new ArrayList<>();
          String err = null;
          try {
            if (asRoot) {
              String listing = Root.run("ls -1Ap " + Root.quote(target));
              for (String line : listing.split("\\r?\\n")) {
                if (line.isEmpty()) continue;
                boolean dir = line.endsWith("/");
                String name = dir ? line.substring(0, line.length() - 1) : line;
                if (name.equals(".") || name.equals("..")) continue;
                String full = target.endsWith("/") ? target + name : target + "/" + name;
                File f = new File(full);
                out.add(new Entry(name, full, dir, f.length(), f.lastModified()));
              }
            } else {
              File d = new File(target);
              File[] fs = d.listFiles();
              if (fs == null) throw new IOException("无法读取目录：未获内部存储权限");
              for (File f : fs)
                out.add(
                    new Entry(
                        f.getName(),
                        f.getAbsolutePath(),
                        f.isDirectory(),
                        f.length(),
                        f.lastModified()));
            }
            out.sort(
                (x, y) -> {
                  if (x.dir != y.dir) return x.dir ? -1 : 1;
                  return x.name.compareToIgnoreCase(y.name);
                });
          } catch (Exception ex) {
            err = ex.getMessage() == null ? ex.toString() : ex.getMessage();
          }
          final String error = err;
          currentEntries[p] = new ArrayList<>(out);
          a.h.post(
              () -> {
                if (id != seq[p] || a.isDestroyed()) return;
                lists[p].removeAllViews();
                int dirs = 0, files = 0;
                for (Entry e : out)
                  if (e.dir) dirs++;
                  else files++;
                if (error != null) {
                  TextView t = a.txt(error, 12, 0xffffb8b8);
                  t.setPadding(a.dp(6), a.dp(8), a.dp(6), a.dp(8));
                  lists[p].addView(t);
                } else {
                  lists[p].addView(
                      row(p, new Entry("..", parent(p, target), true, 0, 0), true),
                      new LinearLayout.LayoutParams(-1, -2));
                  if (out.isEmpty()) {
                    TextView t = a.txt("（空目录）", 12, MainActivity.MUTED);
                    t.setPadding(a.dp(6), a.dp(8), a.dp(6), a.dp(8));
                    lists[p].addView(t);
                  }
                  for (Entry e : out)
                    lists[p].addView(row(p, e, false), new LinearLayout.LayoutParams(-1, -2));
                }
                meta[p].setText(String.format(Locale.CHINA, "文件夹: %d  文件: %d", dirs, files));
              });
        });
  }

  String parent(int pane, String s) {
    String p = new File(s).getParent();
    if (p == null) return s;
    if (!(rootAccess && pane == 1) && !p.startsWith(internal)) return internal;
    return p;
  }

  LinearLayout row(int pane, Entry e, boolean up) {
    LinearLayout r = a.box(false);
    r.setPadding(a.dp(4), a.dp(3), a.dp(4), a.dp(3));
    TextView mark = a.txt(e.dir ? "▸" : "·", 16, e.dir ? 0xff9ddcff : 0xffc9d3e8);
    r.addView(mark, a.lp(a.dp(19), -2, 0, 0));
    LinearLayout text = a.box(true);
    text.setGravity(Gravity.TOP);
    TextView n = a.txt(e.name, 13, MainActivity.INK);
    n.setMaxLines(2);
    text.addView(n);
    if (!up) {
      String sub = e.dir ? "文件夹" : bytes(e.size);
      if (e.time > 0) {
        long now = System.currentTimeMillis();
        if (now - e.time < 31536000000L) {
          sub +=
              " · "
                  + new java.text.SimpleDateFormat("MM-dd HH:mm", Locale.CHINA)
                      .format(new Date(e.time));
        }
      }
      TextView m = a.txt(sub, 10, MainActivity.MUTED);
      m.setMaxLines(1);
      text.addView(m);
    }
    r.addView(text, a.lp(0, -2, 1, 0));
    r.setOnClickListener(v -> onEntry(pane, e, up));
    r.setOnLongClickListener(
        v -> {
          if (!up) fileMenu(pane, e);
          return true;
        });
    return r;
  }

  void fileMenu(int pane, Entry e) {
    active = pane;
    updateStatus();
    final String[] items = {
      "属性", "重命名…", "复制到另一栏", "移动到另一栏", "删除…", "运行当前脚本", "多选…", "压缩为 tar.gz", "分享路径", "加书签"
    };
    new AlertDialog.Builder(a)
        .setTitle(e.name)
        .setItems(
            items,
            (d, i) -> {
              if (i == 0) showProperties(e);
              else if (i == 1) renameDialog(pane, e);
              else if (i == 2) transfer(pane, e, false);
              else if (i == 3) transfer(pane, e, true);
              else if (i == 4) deleteDialog(pane, e);
              else if (i == 5) {
                selectedScript = e.path;
                updateScriptLabel();
                a.show(2);
                runScript();
              } else if (i == 6) multiSelect(pane);
              else if (i == 7) compress(e);
              else if (i == 8) sharePath(e);
              else addBookmark(e);
            })
        .setNegativeButton("取消", null)
        .show();
  }

  void showProperties(Entry e) {
    io.execute(
        () -> {
          String perm = "—", owner = "—", group = "—";
          long size = e.size, epoch = e.time;
          try {
            if (rootAccess) {
              String[] p =
                  Root.run("stat -c '%A|%a|%s|%Y|%U|%G' " + Root.quote(e.path))
                      .trim()
                      .split("\\|", -1);
              if (p.length >= 6) {
                perm = p[0] + " (" + p[1] + ")";
                size = Long.parseLong(p[2]);
                epoch = Long.parseLong(p[3]) * 1000;
                owner = p[4];
                group = p[5];
              } else perm = p.length > 0 ? p[0] : perm;
            }
          } catch (Exception ignored) {
          }
          int dirs = 0, files = 0;
          try {
            if (e.dir) {
              if (rootAccess) {
                for (String s : Root.run("ls -1Ap " + Root.quote(e.path)).split("\\r?\\n")) {
                  if (s.isEmpty()) continue;
                  if (s.endsWith("/")) dirs++;
                  else files++;
                }
              } else {
                File[] fs = new File(e.path).listFiles();
                if (fs != null)
                  for (File f : fs)
                    if (f.isDirectory()) dirs++;
                    else files++;
              }
            }
          } catch (Exception ignored) {
          }
          String parent = new File(e.path).getParent();
          if (parent == null) parent = "/";
          if (!parent.endsWith("/")) parent += "/";
          String date =
              epoch > 0
                  ? new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA)
                      .format(new Date(epoch))
                  : "—";
          final String props =
              "名称\n  "
                  + e.name
                  + "\n目录\n  "
                  + parent
                  + "\n类型\n  "
                  + (e.dir ? "文件夹" : "文件")
                  + "\n大小\n  "
                  + bytes(size)
                  + " ("
                  + size
                  + ")\n修改时间\n  "
                  + date
                  + "\n权限\n  "
                  + perm
                  + "\n所有者\n  "
                  + owner
                  + "\n用户组\n  "
                  + group
                  + (e.dir ? "\n文件数\n  " + files + "\n文件夹数\n  " + dirs : "");
          a.h.post(
              () -> {
                if (a.isDestroyed()) return;
                new AlertDialog.Builder(a)
                    .setTitle("属性")
                    .setMessage(props)
                    .setPositiveButton("关闭", null)
                    .show();
              });
        });
  }

  void compress(Entry e) {
    io.execute(
        () -> {
          String parent = new File(e.path).getParent();
          if (parent == null) parent = "/";
          String dest = e.path + ".tar.gz";
          try {
            if (rootAccess)
              Root.run(
                  "[ -e "
                      + Root.quote(dest)
                      + " ] && { echo 同名压缩包已存在; exit 9; }; tar -czf "
                      + Root.quote(dest)
                      + " -C "
                      + Root.quote(parent)
                      + " "
                      + Root.quote(e.name));
            else {
              if (new File(dest).exists()) throw new IOException("同名压缩包已存在");
              java.lang.Process p =
                  new ProcessBuilder("tar", "-czf", dest, "-C", parent, e.name)
                      .redirectErrorStream(true)
                      .start();
              if (p.waitFor() != 0) throw new IOException("压缩失败");
            }
            a.h.post(
                () -> {
                  if (a.isDestroyed()) return;
                  a.toast("已压缩：" + new File(dest).getName());
                  refresh(active);
                });
          } catch (Exception ex) {
            a.h.post(
                () -> {
                  if (a.isDestroyed()) return;
                  a.toast(ex.getMessage() == null ? "压缩失败" : ex.getMessage());
                });
          }
        });
  }

  void sharePath(Entry e) {
    try {
      Intent i =
          new Intent(Intent.ACTION_SEND)
              .setType("text/plain")
              .putExtra(Intent.EXTRA_SUBJECT, e.name)
              .putExtra(Intent.EXTRA_TEXT, e.path);
      a.startActivity(Intent.createChooser(i, "分享路径"));
    } catch (Exception ex) {
      a.toast("无法打开分享：" + ex.getMessage());
    }
  }

  void addBookmark(Entry e) {
    Set<String> set = new HashSet<>(a.prefs.getStringSet("bookmarks", Collections.emptySet()));
    boolean changed = set.add(e.path);
    if (changed) a.prefs.edit().putStringSet("bookmarks", set).apply();
    a.toast(changed ? "已加书签；长按路径栏可打开" : "已在书签中");
  }

  void showBookmarks(int pane) {
    List<String> list = new ArrayList<>(a.prefs.getStringSet("bookmarks", Collections.emptySet()));
    if (list.isEmpty()) {
      a.toast("还没有书签；长按文件选「加书签」");
      return;
    }
    Collections.sort(list);
    new AlertDialog.Builder(a)
        .setTitle("书签")
        .setItems(
            list.toArray(new String[0]),
            (d, i) -> {
              active = pane;
              path[pane] = list.get(i);
              updateStatus();
              refresh(pane);
            })
        .setNegativeButton("取消", null)
        .show();
  }

  void multiSelect(int pane) {
    List<Entry> es = currentEntries[pane];
    if (es == null || es.isEmpty()) {
      a.toast("当前目录没有可选项目");
      return;
    }
    String[] labels = new String[es.size()];
    boolean[] checked = new boolean[es.size()];
    for (int i = 0; i < es.size(); i++) labels[i] = (es.get(i).dir ? "▸ " : "· ") + es.get(i).name;
    Set<String> chosen = new LinkedHashSet<>();
    new AlertDialog.Builder(a)
        .setTitle("多选")
        .setMultiChoiceItems(
            labels,
            checked,
            (d, i, on) -> {
              if (on) chosen.add(es.get(i).path);
              else chosen.remove(es.get(i).path);
            })
        .setPositiveButton(
            "下一步",
            (d, w) -> {
              if (chosen.isEmpty()) a.toast("没有勾选项目");
              else showBatchMenu(pane, new ArrayList<>(chosen));
            })
        .setNegativeButton("取消", null)
        .show();
  }

  void showBatchMenu(int pane, List<String> chosen) {
    new AlertDialog.Builder(a)
        .setTitle("已选 " + chosen.size() + " 项")
        .setItems(
            new String[] {"删除…", "复制到另一栏", "移动到另一栏"},
            (d, i) -> {
              if (i == 0) batchDelete(chosen);
              else batchTransfer(pane, chosen, i == 2);
            })
        .setNegativeButton("取消", null)
        .show();
  }

  void batchDelete(List<String> chosen) {
    new AlertDialog.Builder(a)
        .setTitle("删除选中的 " + chosen.size() + " 项？")
        .setMessage("将永久删除这些文件/文件夹，无法恢复。")
        .setNegativeButton("取消", null)
        .setPositiveButton(
            "删除",
            (d, w) ->
                io.execute(
                    () -> {
                      try {
                        if (rootAccess) {
                          StringBuilder sb = new StringBuilder("rm -rf");
                          for (String s : chosen) sb.append(' ').append(Root.quote(s));
                          Root.run(sb.toString());
                        } else {
                          List<String> cmd = new ArrayList<>();
                          cmd.add("rm");
                          cmd.add("-rf");
                          cmd.addAll(chosen);
                          if (new ProcessBuilder(cmd).start().waitFor() != 0)
                            throw new IOException("删除失败");
                        }
                        a.h.post(
                            () -> {
                              a.toast("已删除所选项目");
                              refreshBoth();
                            });
                      } catch (Exception ex) {
                        a.h.post(() -> a.toast(ex.getMessage() == null ? "删除失败" : ex.getMessage()));
                      }
                    }))
        .show();
  }

  void batchTransfer(int pane, List<String> chosen, boolean move) {
    final String target = path[1 - pane];
    new AlertDialog.Builder(a)
        .setTitle((move ? "移动到另一栏？" : "复制到另一栏？"))
        .setMessage("已选 " + chosen.size() + " 项\n→ " + target)
        .setPositiveButton(
            move ? "移动" : "复制",
            (d, w) ->
                io.execute(
                    () -> {
                      try {
                        for (String src : chosen) {
                          String dst =
                              (target.endsWith("/") ? target : target + "/")
                                  + new File(src).getName();
                          if (rootAccess) {
                            String exists =
                                Root.run("if [ -e " + Root.quote(dst) + " ]; then echo Y; fi")
                                    .trim();
                            if (!exists.isEmpty()) throw new IOException("目标已有同名项目");
                            Root.run(
                                (move ? "mv " : "cp -r ")
                                    + Root.quote(src)
                                    + " "
                                    + Root.quote(dst));
                          } else {
                            if (new File(dst).exists()) throw new IOException("目标已有同名项目");
                            List<String> cmd = new ArrayList<>();
                            cmd.add("sh");
                            cmd.add("-c");
                            cmd.add(
                                (move ? "mv " : "cp -r ")
                                    + Root.quote(src)
                                    + " "
                                    + Root.quote(dst));
                            if (new ProcessBuilder(cmd).start().waitFor() != 0)
                              throw new IOException("操作失败");
                          }
                        }
                        a.h.post(
                            () -> {
                              a.toast(move ? "已移动所选项目" : "已复制所选项目");
                              refreshBoth();
                            });
                      } catch (Exception ex) {
                        a.h.post(() -> a.toast(ex.getMessage() == null ? "操作失败" : ex.getMessage()));
                      }
                    }))
        .setNegativeButton("取消", null)
        .show();
  }

  void renameDialog(int pane, Entry e) {
    EditText input = new EditText(a);
    input.setSingleLine(true);
    input.setText(e.name);
    input.setSelectAllOnFocus(true);
    input.setTextColor(MainActivity.INK);
    input.setPadding(a.dp(18), a.dp(12), a.dp(18), a.dp(12));
    AlertDialog d =
        new AlertDialog.Builder(a)
            .setTitle("重命名")
            .setView(input)
            .setNegativeButton("取消", null)
            .setPositiveButton("确定", null)
            .create();
    d.show();
    d.getButton(AlertDialog.BUTTON_POSITIVE)
        .setOnClickListener(
            v -> {
              String n = input.getText().toString();
              if (n.isEmpty()
                  || n.equals(".")
                  || n.equals("..")
                  || n.contains("/")
                  || n.contains("\\")) {
                a.toast("文件名无效");
                return;
              }
              if (n.equals(e.name)) {
                d.dismiss();
                return;
              }
              final String dst = e.path.substring(0, e.path.length() - e.name.length()) + n;
              io.execute(
                  () -> {
                    try {
                      if (rootAccess) {
                        String exists =
                            Root.run("if [ -e " + Root.quote(dst) + " ]; then echo exists; fi")
                                .trim();
                        if (!exists.isEmpty()) throw new IOException("同目录已有同名项目");
                        Root.run("mv " + Root.quote(e.path) + " " + Root.quote(dst));
                      } else {
                        File to = new File(dst);
                        if (to.exists()) throw new IOException("同目录已有同名项目");
                        if (!new File(e.path).renameTo(to)) throw new IOException("重命名失败");
                      }
                      a.h.post(
                          () -> {
                            if (a.isDestroyed()) return;
                            a.toast("已重命名：" + n);
                            d.dismiss();
                            refresh(pane);
                          });
                    } catch (Exception ex) {
                      a.h.post(
                          () -> {
                            if (a.isDestroyed()) return;
                            a.toast(ex.getMessage() == null ? "重命名失败" : ex.getMessage());
                          });
                    }
                  });
            });
  }

  void deleteDialog(int pane, Entry e) {
    new AlertDialog.Builder(a)
        .setTitle("删除「" + e.name + "」？")
        .setMessage("将永久删除" + (e.dir ? "这个文件夹及其全部内容" : "这个文件") + "，无法恢复。")
        .setNegativeButton("取消", null)
        .setPositiveButton(
            "删除",
            (d, w) ->
                io.execute(
                    () -> {
                      try {
                        if (rootAccess) Root.run("rm -rf " + Root.quote(e.path));
                        else {
                          java.lang.Process p =
                              new ProcessBuilder("rm", "-rf", e.path)
                                  .redirectErrorStream(true)
                                  .start();
                          if (p.waitFor() != 0) throw new IOException("删除失败");
                        }
                        a.h.post(
                            () -> {
                              if (a.isDestroyed()) return;
                              a.toast("已删除：" + e.name);
                              refresh(pane);
                            });
                      } catch (Exception ex) {
                        a.h.post(
                            () -> {
                              if (a.isDestroyed()) return;
                              a.toast(ex.getMessage() == null ? "删除失败" : ex.getMessage());
                            });
                      }
                    }))
        .show();
  }

  void transfer(int pane, Entry e, boolean move) {
    final int other = 1 - pane;
    final String dir = path[other];
    final String dst = dir.endsWith("/") ? dir + e.name : dir + "/" + e.name;
    new AlertDialog.Builder(a)
        .setTitle((move ? "移动到另一栏？" : "复制到另一栏？"))
        .setMessage(e.path + "\n→ " + dir)
        .setNegativeButton("取消", null)
        .setPositiveButton(
            move ? "移动" : "复制",
            (d, w) ->
                io.execute(
                    () -> {
                      try {
                        String cmd =
                            (move ? "mv " : "cp -r ") + Root.quote(e.path) + " " + Root.quote(dst);
                        if (rootAccess) {
                          Root.run(
                              "if [ -e "
                                  + Root.quote(dst)
                                  + " ]; then echo '目标已有同名项目'; exit 9; fi; "
                                  + cmd);
                        } else {
                          java.lang.Process p =
                              new ProcessBuilder(
                                      "sh",
                                      "-c",
                                      "if [ -e "
                                          + Root.quote(dst)
                                          + " ]; then echo '目标已有同名项目'; exit 9; fi; "
                                          + cmd)
                                  .redirectErrorStream(true)
                                  .start();
                          if (p.waitFor() != 0) throw new IOException("操作失败");
                        }
                        a.h.post(
                            () -> {
                              if (a.isDestroyed()) return;
                              a.toast((move ? "已移动：" : "已复制：") + e.name);
                              refreshBoth();
                            });
                      } catch (Exception ex) {
                        a.h.post(
                            () -> {
                              if (a.isDestroyed()) return;
                              a.toast(
                                  ex.getMessage() == null || ex.getMessage().isEmpty()
                                      ? "操作失败"
                                      : ex.getMessage());
                            });
                      }
                    }))
        .show();
  }

  void onEntry(int pane, Entry e, boolean up) {
    active = pane;
    if (e.dir) {
      path[pane] = up ? parent(pane, path[pane]) : e.path;
      if (!(rootAccess && pane == 1) && !path[pane].startsWith(internal)) path[pane] = internal;
      updateStatus();
      refresh(pane);
      return;
    }
    if (e.name.toLowerCase(Locale.ROOT).endsWith(".sh")) {
      scriptActionDialog(e);
    } else {
      new AlertDialog.Builder(a)
          .setTitle(e.name)
          .setMessage(e.path + "\n" + bytes(e.size))
          .setPositiveButton("知道了", null)
          .show();
    }
  }

  void scriptActionDialog(Entry e) {
    LinearLayout box = a.box(true);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setGravity(Gravity.TOP);
    box.setPadding(a.dp(22), a.dp(18), a.dp(22), a.dp(4));
    box.addView(a.bold(e.name, 20));
    String meta = e.dir ? "文件夹" : bytes(e.size);
    if (e.time > 0)
      meta +=
          " · "
              + new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA)
                  .format(new Date(e.time));
    TextView sub = a.txt(meta + "\n" + e.path, 12, MainActivity.MUTED);
    sub.setPadding(0, a.dp(6), 0, a.dp(12));
    box.addView(sub);
    LinearLayout row = a.box(false);
    box.addView(row);
    Glass.Button edit = new Glass.Button(a, "编辑", 15);
    Glass.Button run = new Glass.Button(a, "运行", 15);
    row.addView(edit, a.lp(0, a.dp(48), 1, 4));
    row.addView(run, a.lp(0, a.dp(48), 1, 4));
    AlertDialog d = new AlertDialog.Builder(a).setView(box).setNegativeButton("取消", null).create();
    d.show();
    edit.setOnClickListener(
        v -> {
          d.dismiss();
          editScript(e);
        });
    run.setOnClickListener(
        v -> {
          d.dismiss();
          selectedScript = e.path;
          updateScriptLabel();
          a.show(2);
          runScript();
        });
  }

  void editScript(Entry e) {
    io.execute(
        () -> {
          try {
            String text;
            if (rootAccess) text = Root.run("cat " + Root.quote(e.path));
            else {
              byte[] b = new byte[(int) Math.min(e.size, 1048576) + 1];
              try (FileInputStream in = new FileInputStream(e.path)) {
                int n = 0, r;
                while ((r = in.read(b, n, b.length - n)) != -1) {
                  n += r;
                  if (n >= 524288) throw new IOException("脚本太大，无法在编辑器打开");
                }
                text = new String(b, 0, n, "UTF-8");
              }
            }
            if (text.length() > 524288) throw new IOException("脚本太大，无法在编辑器打开");
            final String content = text;
            a.h.post(() -> showEditScript(e, content));
          } catch (Exception ex) {
            a.h.post(() -> a.error(ex));
          }
        });
  }

  void showEditScript(Entry e, String text) {
    EditText body = new EditText(a);
    body.setText(text);
    body.setGravity(Gravity.TOP);
    body.setTextSize(13);
    body.setTypeface(Typeface.MONOSPACE);
    body.setTextColor(MainActivity.INK);
    body.setInputType(
        InputType.TYPE_CLASS_TEXT
            | InputType.TYPE_TEXT_FLAG_MULTI_LINE
            | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
    int pad = a.dp(8);
    body.setPadding(a.dp(22), pad, a.dp(22), pad);
    AlertDialog d =
        new AlertDialog.Builder(a)
            .setTitle("编辑 · " + e.name)
            .setView(body)
            .setNegativeButton("取消", null)
            .setPositiveButton("保存", null)
            .create();
    d.show();
    d.getButton(AlertDialog.BUTTON_POSITIVE)
        .setOnClickListener(
            v -> {
              String content = body.getText().toString();
              if (content.length() > 1048576) {
                a.toast("脚本太大");
                return;
              }
              io.execute(
                  () -> {
                    File tmp = new File(a.getCacheDir(), "xy-script-edit.tmp");
                    try {
                      try (FileOutputStream fo = new FileOutputStream(tmp)) {
                        fo.write(content.getBytes("UTF-8"));
                      }
                      if (rootAccess)
                        Root.run(
                            "cat "
                                + Root.quote(tmp.getAbsolutePath())
                                + " > "
                                + Root.quote(e.path));
                      else {
                        try (FileOutputStream fo = new FileOutputStream(e.path)) {
                          fo.write(content.getBytes("UTF-8"));
                        }
                      }
                      tmp.delete();
                      a.h.post(
                          () -> {
                            if (a.isDestroyed()) return;
                            d.dismiss();
                            selectedScript = e.path;
                            updateScriptLabel();
                            a.toast("已保存脚本");
                            refresh(active);
                          });
                    } catch (Exception ex) {
                      a.h.post(
                          () -> {
                            if (a.isDestroyed()) return;
                            a.toast(ex.getMessage() == null ? "保存失败" : ex.getMessage());
                          });
                    }
                  });
            });
  }

  void updateScriptLabel() {
    if (selectedScript == null) scriptBtn.setText(String.format(Locale.CHINA, "%s", "选择 .sh 脚本…"));
    else
      scriptBtn.setText(String.format(Locale.CHINA, "脚本: %s", new File(selectedScript).getName()));
  }

  void walk(File d, int depth, List<String> out) {
    if (out.size() >= 120 || depth > 4) return;
    File[] fs = d.listFiles();
    if (fs == null) return;
    Arrays.sort(fs, Comparator.comparing(File::getName));
    for (File f : fs) {
      if (out.size() >= 120) return;
      if (f.isDirectory()) {
        if (depth < 4 && !f.getName().equals(".thumbnails")) walk(f, depth + 1, out);
      } else if (f.getName().toLowerCase(Locale.ROOT).endsWith(".sh")) out.add(f.getAbsolutePath());
    }
  }

  void scanScripts() {
    if (scanning) return;
    scanning = true;
    scriptBtn.setText(String.format(Locale.CHINA, "%s", "正在扫描 .sh…"));
    scriptBtn.setEnabled(false);
    io.execute(
        () -> {
          List<String> found = new ArrayList<>();
          try {
            if (rootAccess) {
              String out =
                  Root.run(
                      "find / -maxdepth 5 \\( -path /proc -o -path /sys -o -path /dev \\)"
                          + " -prune -o -type f -name '*.sh' -print 2>/dev/null | head -200");
              for (String s : out.split("\\r?\\n")) {
                s = s.trim();
                if (!s.isEmpty() && !found.contains(s)) found.add(s);
              }
            } else walk(new File(internal), 0, found);
            File pdir = new File(a.getFilesDir(), "scripts");
            File[] pf = pdir.listFiles();
            if (pf != null)
              for (File f : pf)
                if (f.isFile()
                    && f.getName().toLowerCase(Locale.ROOT).endsWith(".sh")
                    && !found.contains(f.getAbsolutePath())) found.add(f.getAbsolutePath());
            Collections.sort(found);
            String own = new File(a.getFilesDir(), "scripts").getAbsolutePath();
            List<String> mine = new ArrayList<>();
            for (Iterator<String> it = found.iterator(); it.hasNext(); ) {
              String s = it.next();
              if (s.startsWith(own)) {
                mine.add(s);
                it.remove();
              }
            }
            found.addAll(0, mine);
          } catch (Exception ignored) {
          }
          final List<String> scripts = found;
          a.h.post(
              () -> {
                scanning = false;
                scriptBtn.setEnabled(true);
                updateScriptLabel();
                if (scripts.isEmpty()) {
                  new AlertDialog.Builder(a)
                      .setTitle("没有找到 .sh 脚本")
                      .setMessage("用「＋ 添加 .sh 脚本…」导入或新建，或把 .sh 放到内部存储/根目录后在文件管理中点开。")
                      .setPositiveButton("知道了", null)
                      .show();
                  return;
                }
                new AlertDialog.Builder(a)
                    .setTitle("选择 .sh 脚本")
                    .setItems(
                        scripts.toArray(new String[0]),
                        (d, i) -> {
                          selectedScript = scripts.get(i);
                          updateScriptLabel();
                        })
                    .setNegativeButton("关闭", null)
                    .show();
              });
        });
  }

  void addScriptDialog() {
    new AlertDialog.Builder(a)
        .setTitle("添加 .sh 脚本")
        .setItems(
            new String[] {"从文件管理选择…", "从文件选择…", "新建脚本…"},
            (d, i) -> {
              if (i == 0) chooseScriptFromFiles();
              else if (i == 1) pickScriptFile();
              else newScriptDialog();
            })
        .setNegativeButton("取消", null)
        .show();
  }

  void chooseScriptFromFiles() {
    if (rootAccess) {
      path[1] = "/data/adb";
      active = 1;
      updateStatus();
      a.show(1);
      a.toast("右栏已打开 /data/adb，点 .sh 文件可直接「运行」");
    } else {
      a.show(1);
      a.toast("左栏选择内部存储里的 .sh 文件可直接「运行」");
    }
  }

  void pickScriptFile() {
    try {
      a.startActivityForResult(
          new Intent(Intent.ACTION_OPEN_DOCUMENT)
              .addCategory(Intent.CATEGORY_OPENABLE)
              .setType("*/*")
              .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
          REQUEST_SCRIPT);
    } catch (Exception ex) {
      a.error(ex);
    }
  }

  String scriptDisplayName(Uri uri) {
    String name = null;
    try (Cursor c =
        a.getContentResolver()
            .query(uri, new String[] {OpenableColumns.DISPLAY_NAME}, null, null, null)) {
      if (c != null && c.moveToFirst()) name = c.getString(0);
    } catch (Exception ignored) {
    }
    if (name == null) name = uri.getLastPathSegment();
    if (name == null) name = "imported.sh";
    name = name.replace('/', '_').replace('\\', '_').replace(':', '_');
    if (!name.toLowerCase(Locale.ROOT).endsWith(".sh")) name += ".sh";
    return name;
  }

  boolean onActivityResult(int req, int code, Intent data) {
    if (req != REQUEST_SCRIPT) return false;
    if (code != Activity.RESULT_OK || data == null || data.getData() == null) return true;
    final Uri uri = data.getData();
    io.execute(
        () -> {
          try {
            String name = scriptDisplayName(uri);
            File dir = scriptsDir();
            File out = new File(dir, name);
            int n = 1;
            while (out.exists())
              out = new File(dir, name.replaceFirst("\\.sh$", "-" + (++n) + ".sh"));
            try (InputStream in = a.getContentResolver().openInputStream(uri);
                FileOutputStream fo = new FileOutputStream(out)) {
              if (in == null) throw new IOException("无法读取所选文件");
              byte[] buf = new byte[8192];
              int got, total = 0;
              while ((got = in.read(buf)) != -1) {
                total += got;
                if (total > 2 * 1024 * 1024) throw new IOException("脚本超过 2 MB");
                fo.write(buf, 0, got);
              }
              if (total == 0) throw new IOException("脚本为空");
            }
            final File f = out;
            a.h.post(
                () -> {
                  selectedScript = f.getAbsolutePath();
                  updateScriptLabel();
                  a.show(2);
                  a.toast("已添加 .sh 脚本：" + f.getName());
                });
          } catch (Exception ex) {
            a.h.post(() -> a.error(ex));
          }
        });
    return true;
  }

  File scriptsDir() throws IOException {
    File d = new File(a.getFilesDir(), "scripts");
    if (!d.isDirectory() && !d.mkdirs()) throw new IOException("无法创建脚本目录");
    return d;
  }

  void newScriptDialog() {
    LinearLayout box = a.box(true);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setGravity(Gravity.TOP);
    box.setPadding(a.dp(22), a.dp(8), a.dp(22), 0);
    EditText name = new EditText(a);
    name.setHint("文件名，如 my-script.sh");
    name.setSingleLine(true);
    name.setTextColor(MainActivity.INK);
    name.setHintTextColor(MainActivity.MUTED);
    box.addView(name, new LinearLayout.LayoutParams(-1, -2));
    EditText body = new EditText(a);
    body.setHint("#!/system/bin/sh\necho 你好");
    body.setGravity(Gravity.TOP);
    body.setMinLines(7);
    body.setTextSize(13);
    body.setTypeface(Typeface.MONOSPACE);
    body.setTextColor(MainActivity.INK);
    body.setHintTextColor(MainActivity.MUTED);
    body.setInputType(
        InputType.TYPE_CLASS_TEXT
            | InputType.TYPE_TEXT_FLAG_MULTI_LINE
            | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
    box.addView(body, new LinearLayout.LayoutParams(-1, a.dp(230)));
    AlertDialog d =
        new AlertDialog.Builder(a)
            .setTitle("新建 .sh 脚本")
            .setView(box)
            .setNegativeButton("取消", null)
            .setPositiveButton("保存", null)
            .create();
    d.show();
    d.getButton(AlertDialog.BUTTON_POSITIVE)
        .setOnClickListener(
            v -> {
              try {
                String nm = name.getText().toString().trim();
                if (nm.isEmpty()) throw new IOException("请填写文件名");
                if (nm.contains("/") || nm.contains("\\")) throw new IOException("文件名不能包含斜杠");
                if (!nm.toLowerCase(Locale.ROOT).endsWith(".sh")) nm += ".sh";
                File dir = scriptsDir();
                File out = new File(dir, nm);
                int n = 1;
                while (out.exists())
                  out = new File(dir, nm.replaceFirst("\\.sh$", "-" + (++n) + ".sh"));
                String text = body.getText().toString();
                try (FileOutputStream fo = new FileOutputStream(out)) {
                  if (text.isEmpty()) text = "#!/system/bin/sh\n";
                  fo.write(text.getBytes("UTF-8"));
                }
                final File f = out;
                selectedScript = f.getAbsolutePath();
                updateScriptLabel();
                d.dismiss();
                a.show(2);
                a.toast("已保存 .sh 脚本：" + f.getName());
              } catch (Exception ex) {
                a.toast(ex.getMessage() == null ? "无法保存脚本" : ex.getMessage());
              }
            });
  }

  void setTermRunning(boolean running) {
    termRunning = running;
    if (termStop != null) {
      termStop.setEnabled(running);
      termStop.setAlpha(running ? 1f : .4f);
    }
    if (termSub != null) updateStatus();
  }

  void clearTerminal() {
    termOut.setText("小颖工具 · 终端\n");
  }

  void scrollTerm() {
    termScroll.post(() -> termScroll.fullScroll(View.FOCUS_DOWN));
  }

  void appendOut(String s) {
    String old = termOut.getText().toString();
    String next = old + s;
    if (next.length() > 70000) next = "…（较早输出已省略）…\n" + next.substring(next.length() - 55000);
    termOut.setText(next);
    scrollTerm();
  }

  void sendInput() {
    String cmd = termInput.getText().toString().trim();
    if (cmd.isEmpty()) return;
    termInput.setText("");
    startCommand(cmd, cmd, false);
  }

  void runSelected() {
    if (selectedScript == null) {
      a.toast("先在「选择 .sh 脚本…」里选一个脚本");
      return;
    }
    runScript();
  }

  void runScript() {
    if (selectedScript == null) return;
    File sf = new File(selectedScript);
    String shown = "sh " + sf.getName();
    String cmd = "sh " + Root.quote(selectedScript);
    if (rootAccess) cmd = "cd " + Root.quote(sf.getParent()) + " && " + cmd;
    startCommand(cmd, shown, true);
  }

  void startCommand(String cmd, String shown, boolean script) {
    if (termProc != null) {
      a.toast("已有命令在运行，先点「停止」");
      return;
    }
    final int id = ++termGen;
    termStopping = false;
    appendOut("\n$ " + shown + "\n");
    setTermRunning(true);
    final boolean asRoot = rootAccess;
    final File cwd = script ? null : new File(path[active]);
    termExec.execute(
        () -> {
          try {
            ProcessBuilder pb =
                asRoot ? new ProcessBuilder("su", "-c", cmd) : new ProcessBuilder("sh", "-c", cmd);
            if (!asRoot && cwd != null && cwd.isDirectory()) pb.directory(cwd);
            pb.redirectErrorStream(true);
            pb.environment().put("TERM", "dumb");
            java.lang.Process p = pb.start();
            termProc = p;
            try (BufferedReader r =
                new BufferedReader(new InputStreamReader(p.getInputStream(), "UTF-8"))) {
              String line;
              Pattern ansi = Pattern.compile("\u001B\\[[0-9;?]*[ -/]*[@-~]");
              while ((line = r.readLine()) != null) {
                final String s = ansi.matcher(line).replaceAll("") + "\n";
                a.h.post(() -> appendOut(s));
              }
            }
            int code = p.waitFor();
            final int fcode = code;
            a.h.post(
                () -> {
                  appendOut(termStopping ? "\n[已停止]\n" : "\n[退出码 " + fcode + "]\n");
                  if (termGen == id) {
                    termProc = null;
                    setTermRunning(false);
                  }
                });
          } catch (Exception ex) {
            final String msg = ex.getMessage() == null ? ex.toString() : ex.getMessage();
            a.h.post(
                () -> {
                  appendOut(termStopping ? "\n[已停止]\n" : "\n[错误] " + msg + "\n");
                  if (termGen == id) {
                    termProc = null;
                    setTermRunning(false);
                  }
                });
          }
        });
  }

  void stopCommand() {
    java.lang.Process p = termProc;
    if (p == null) return;
    termStopping = true;
    p.destroyForcibly();
    appendOut("\n[正在停止…]\n");
  }

  void destroy() {
    termGen++;
    java.lang.Process p = termProc;
    if (p != null) p.destroyForcibly();
    termExec.shutdownNow();
    io.shutdownNow();
  }
}
