package cn.xiaoying.tools;

import java.util.*;

/** Pure helpers that turn the device's display modes into selectable integer refresh rates. */
final class RefreshOptions {
  private static final int MIN_HZ = 30, MAX_HZ = 360;

  private RefreshOptions() {}

  static int[] rates(float current, float... supported) {
    TreeSet<Integer> set = new TreeSet<>();
    for (float hz : supported) {
      int value = Math.round(hz);
      if (value >= MIN_HZ && value <= MAX_HZ) set.add(value);
    }
    if (set.isEmpty()) {
      int fallback = Math.round(current);
      if (fallback > 0) set.add(fallback);
    }
    int[] result = new int[set.size()];
    int index = 0;
    for (int hz : set) result[index++] = hz;
    return result;
  }

  static List<int[]> pairs(int[] rates) {
    List<int[]> result = new ArrayList<>();
    for (int i = 0; i < rates.length; i++)
      for (int j = i + 1; j < rates.length; j++) result.add(new int[] {rates[i], rates[j]});
    return result;
  }
}
