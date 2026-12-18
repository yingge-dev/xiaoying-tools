package cn.xiaoying.tools;

import java.io.*;
import java.util.concurrent.*;

public final class Root {
  public static String quote(String s) {
    return "'" + s.replace("'", "'\\''") + "'";
  }

  public static String run(String command) throws Exception {
    Process p = new ProcessBuilder("su", "-c", command).redirectErrorStream(true).start();
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    Thread reader =
        new Thread(
            () -> {
              try {
                byte[] b = new byte[8192];
                int n;
                while ((n = p.getInputStream().read(b)) != -1) {
                  if (out.size() < 1048576) out.write(b, 0, n);
                }
              } catch (Exception ignored) {
              }
            });
    reader.start();
    if (!p.waitFor(30, TimeUnit.SECONDS)) {
      p.destroyForcibly();
      throw new IOException("Root 操作超时，请检查授权");
    }
    reader.join(2000);
    String result = out.toString("UTF-8");
    if (p.exitValue() != 0) throw new IOException(result);
    return result;
  }
}
