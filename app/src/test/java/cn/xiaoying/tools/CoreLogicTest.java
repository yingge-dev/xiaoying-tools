package cn.xiaoying.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Map;
import org.junit.Test;

/** JVM-only checks for parsing helpers. These do not exercise device or display behavior. */
public class CoreLogicTest {
  private static final String ACTIVE_120 =
      "  activeMode={id=3, hwcId=3, resolution=1280x2772, vsyncRate=120.00 Hz, dpi=447.21x447.04}";
  private static final String FIXED_120 =
      "activeMode={id=1, hwcId=1, resolution=1280x2772, vsyncRate=120.00 Hz, dpi=447.21x447.04}\n"
          + "displayManagerPolicy={defaultModeId=1, allowGroupSwitching=false, "
          + "primaryRanges={physical=[120.00 Hz, 120.00 Hz], render=[120.00 Hz, 120.00 Hz]}}\n"
          + "debugDisplayModeSetByBackdoor=true";
  private static final String SF_DUMP =
      "Pacesetter Display 101\n"
          + "    renderRate=165.00 Hz\n"
          + "    activeMode={id=1, hwcId=1, resolution=1280x2772, vsyncRate=165.00 Hz,"
          + " dpi=447.21x447.04}\n"
          + "    displayModes=\n"
          + "        {id=0, hwcId=0, resolution=1280x2772, vsyncRate=60.00 Hz, dpi=447.21x447.04}\n"
          + "        {id=1, hwcId=1, resolution=1280x2772, vsyncRate=165.00 Hz,"
          + " dpi=447.21x447.04}\n"
          + "        {id=2, hwcId=2, resolution=1280x2772, vsyncRate=144.00 Hz,"
          + " dpi=447.21x447.04}\n"
          + "        {id=3, hwcId=3, resolution=1280x2772, vsyncRate=120.00 Hz,"
          + " dpi=447.21x447.04}\n"
          + "        {id=4, hwcId=4, resolution=1440x3200, vsyncRate=90.00 Hz, dpi=447.21x447.04}\n"
          + "    displayManagerPolicy={defaultModeId=1, allowGroupSwitching=false}\n";

  @Test
  public void measuredReadsTheActiveVsyncRate() throws Exception {
    assertEquals(120, Engine.measured(ACTIVE_120));
    assertEquals(165, Engine.measured(ACTIVE_120.replace("120.00", "165.00")));
  }

  @Test(expected = java.io.IOException.class)
  public void measuredRejectsOutputWithoutAnActiveMode() throws Exception {
    Engine.measured("activeMode=unknown");
  }

  @Test
  public void parseModesUsesRuntimeIdsAndCurrentResolution() throws Exception {
    Map<Integer, Integer> modes = Engine.parseModes(SF_DUMP);
    assertEquals(Arrays.asList(60, 120, 144, 165), Arrays.asList(modes.keySet().toArray()));
    assertEquals(Integer.valueOf(0), modes.get(60));
    assertEquals(Integer.valueOf(1), modes.get(165));
    assertEquals(Integer.valueOf(2), modes.get(144));
    assertEquals(Integer.valueOf(3), modes.get(120));
    assertFalse(modes.containsKey(90));
  }

  @Test
  public void parseModesAcceptsAnotherRefreshRateSet() throws Exception {
    String other =
        "activeMode={id=0, hwcId=0, resolution=1080x2400, vsyncRate=60.00 Hz}\n"
            + "displayModes=\n"
            + " {id=0, hwcId=0, resolution=1080x2400, vsyncRate=60.00 Hz}\n"
            + " {id=1, hwcId=1, resolution=1080x2400, vsyncRate=90.00 Hz}\n"
            + " {id=2, hwcId=2, resolution=1080x2400, vsyncRate=120.00 Hz}\n"
            + "displayManagerPolicy={defaultModeId=0}\n";
    Map<Integer, Integer> modes = Engine.parseModes(other);
    assertEquals(Arrays.asList(60, 90, 120), Arrays.asList(modes.keySet().toArray()));
    assertEquals(Integer.valueOf(1), modes.get(90));
    assertEquals(Integer.valueOf(2), modes.get(120));
  }

  @Test
  public void parseModesAcceptsLegacyRefreshRateField() throws Exception {
    String legacy =
        "activeMode={id=0, hwcId=0, resolution=1080x2400, refreshRate=60.00 Hz}\n"
            + "displayModes=\n"
            + " {id=0, hwcId=0, resolution=1080x2400, refreshRate=60.00 Hz}\n"
            + " {id=1, hwcId=1, resolution=1080x2400, refreshRate=120.00 Hz}\n"
            + "displayManagerPolicy={defaultModeId=0}\n";
    Map<Integer, Integer> modes = Engine.parseModes(legacy);
    assertEquals(Arrays.asList(60, 120), Arrays.asList(modes.keySet().toArray()));
    assertEquals(60, Engine.measured(legacy));
  }

  @Test
  public void forcedRecognizesFixedPolicyMarkersAndRanges() {
    assertTrue(Engine.forced("debugDisplayModeSetByDebugEnhance=true"));
    assertTrue(Engine.forced("debugDisplayModeSetByBackdoor = true"));
    assertTrue(Engine.forced("physical=[144.00 Hz, 144.00 Hz]"));
    assertFalse(Engine.forced("physical=[60.00 Hz, 120.00 Hz]"));
    assertFalse(Engine.forced("overridePolicy=DisplayManagerPolicy{defaultMode=1}"));
  }

  @Test
  public void confirmedRequiresActiveFixedRangeWithoutOverride() throws Exception {
    assertTrue(Engine.confirmed(FIXED_120, 120));
    assertFalse(Engine.confirmed(FIXED_120, 165));
    assertFalse(Engine.confirmed(FIXED_120 + "\noverridePolicy={}", 120));
    assertFalse(
        Engine.confirmed(
            FIXED_120.replace(
                "physical=[120.00 Hz, 120.00 Hz], render=[120.00 Hz, 120.00 Hz]",
                "physical=[60.00 Hz, 120.00 Hz], render=[120.00 Hz, 120.00 Hz]"),
            120));
  }

  @Test
  public void screenOffPolicyCanHoldWhileActiveModeReportsIdle() throws Exception {
    String off =
        FIXED_120.replace(
            "activeMode={id=1, hwcId=1, resolution=1280x2772, vsyncRate=120.00 Hz",
            "activeMode={id=3, hwcId=3, resolution=1280x2772, vsyncRate=60.00 Hz");
    assertFalse(Engine.confirmed(off, 120));
    assertTrue(Engine.policyConfirmed(off, 120));
  }

  @Test
  public void fixedRangeHandlesDecimalRatesByRounding() {
    assertTrue(Engine.fixedRange("physical=[119.88 Hz, 119.88 Hz]", 120));
    assertFalse(Engine.fixedRange("physical=[60.00 Hz, 119.88 Hz]", 120));
  }

  @Test
  public void describeDistinguishesFlexibleAndFixedPolicies() throws Exception {
    assertEquals("120 Hz  ·  灵活模式", Engine.describe(ACTIVE_120 + "\n overridePolicy={}"));
    assertEquals(
        "120 Hz  ·  固定档位", Engine.describe(ACTIVE_120 + "\ndebugDisplayModeSetByBackdoor=true"));
    assertEquals("120 Hz  ·  系统自动", Engine.describe(ACTIVE_120));
  }

  @Test
  public void policyQueryKeepsTheFieldsNeededForCrossDeviceChecks() {
    assertTrue(Engine.POLICY.contains("overridePolicy="));
    assertTrue(Engine.POLICY.contains("displayManagerPolicy="));
    assertTrue(Engine.POLICY.contains("activeMode="));
    assertTrue(Engine.POLICY.contains("^debugDisplayModeSetBy"));
  }

  @Test
  public void keyUsesAnEnDashForDynamicRanges() {
    assertEquals("120", RateService.key(120, 120));
    assertEquals("60–165", RateService.key(60, 165));
  }

  @Test
  public void keeperOnlyRestartsWhileSelectionExistsAndNotForceStopped() {
    String script = Keeper.script("/example/xPrefs.xml");
    assertTrue(script.contains("name=\"activeLow\""));
    assertTrue(script.contains("stopped=true"));
    assertTrue(script.contains("SwipeUpClean"));
    assertTrue(script.contains("pm path"));
    assertTrue(script.contains(Keeper.RESUME));
    assertTrue(script.contains("am start-foreground-service"));
    assertTrue(script.contains("/data/local/tmp/xy-keep"));
  }

  @Test
  public void resumeActionIsDistinctFromStop() {
    assertEquals("cn.xiaoying.tools.RESUME", RateService.RESUME);
    assertFalse(RateService.RESUME.equals(RateService.STOP));
  }

  @Test
  public void shellQuoteEscapesSingleQuotes() {
    assertEquals("'plain'", Root.quote("plain"));
    assertEquals("'a'\\''b'", Root.quote("a'b"));
  }

  @Test
  public void onlineFontSourcesArePinnedHttpsWithUniqueHashes() {
    assertEquals(4, OnlineFonts.ALL.length);
    java.util.Set<String> hashes = new java.util.HashSet<>();
    for (OnlineFonts.Source s : OnlineFonts.ALL) {
      assertTrue(s.url.startsWith("https://"));
      assertTrue(s.sha256.matches("[0-9a-f]{64}"));
      assertTrue(s.fileName.endsWith(".ttf") || s.fileName.endsWith(".otf"));
      assertTrue(hashes.add(s.sha256));
    }
    assertTrue(OnlineFonts.HARMONY_BOLD.label.contains("鸿蒙粗体"));
    assertTrue(OnlineFonts.HARMONY_BLACK.label.contains("鸿蒙特粗"));
  }

  @Test
  public void updaterComparesReleaseVersions() {
    assertTrue(Updater.compareVersion("1.5.0", "1.4.2") > 0);
    assertTrue(Updater.compareVersion("v1.4.10", "1.4.9") > 0);
    assertEquals(0, Updater.compareVersion("v1.4.2", "1.4.2"));
    assertTrue(Updater.compareVersion("1.3.3", "1.4.0") < 0);
  }
}
