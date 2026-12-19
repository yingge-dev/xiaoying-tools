package cn.xiaoying.tools;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

/** JVM tests for building refresh options from arbitrary display mode lists. */
public class RefreshOptionsTest {
  @Test
  public void ratesAreDistinctSortedAndFilteredToPhoneRefreshRanges() {
    int[] rates = RefreshOptions.rates(120f, 120f, 60f, 59.94f, 90f, 165f, 10f, 480f, 144f);
    assertArrayEquals(new int[] {60, 90, 120, 144, 165}, rates);
  }

  @Test
  public void anotherPhoneCanExposeItsOwnThreeRates() {
    int[] rates = RefreshOptions.rates(60f, 60f, 90f, 120f);
    assertArrayEquals(new int[] {60, 90, 120}, rates);
    List<int[]> pairs = RefreshOptions.pairs(rates);
    assertEquals(3, pairs.size());
    assertArrayEquals(new int[] {60, 90}, pairs.get(0));
    assertArrayEquals(new int[] {60, 120}, pairs.get(1));
    assertArrayEquals(new int[] {90, 120}, pairs.get(2));
  }

  @Test
  public void currentRateIsFallbackWhenModeListIsUnusable() {
    assertArrayEquals(new int[] {120}, RefreshOptions.rates(119.88f));
    assertTrue(RefreshOptions.pairs(new int[] {120}).isEmpty());
  }
}
