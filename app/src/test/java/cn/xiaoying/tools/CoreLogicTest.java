package cn.xiaoying.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** JVM-only checks for parsing helpers. These do not exercise device or display behavior. */
public class CoreLogicTest {
  private static final String ACTIVE_120 =
      "  activeMode=Display.Mode{id=3, width=1280, height=2772, vsyncRate=120.00 Hz}";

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
  public void forcedRecognizesFixedPolicyMarkers() {
    assertTrue(Engine.forced("debugDisplayModeSetByDebugEnhance=true"));
    assertTrue(Engine.forced("flag=SetByBackdoor=true"));
    assertTrue(Engine.forced("physical=[144.00 Hz, 144.00 Hz]"));
    assertFalse(Engine.forced("physical=[60.00 Hz, 120.00 Hz]"));
    assertFalse(Engine.forced("overridePolicy=DisplayManagerPolicy{defaultMode=1}"));
  }

  @Test
  public void describeDistinguishesFlexibleAndFixedPolicies() throws Exception {
    assertEquals("120 Hz  ·  系统灵活调度", Engine.describe(ACTIVE_120 + "\n overridePolicy={}"));
    assertEquals("120 Hz  ·  固定策略", Engine.describe(ACTIVE_120 + "\nSetByDebugEnhance=true"));
    assertEquals("120 Hz  ·  系统调度", Engine.describe(ACTIVE_120));
  }

  @Test
  public void policyQueryKeepsTheFourSpaceIndent() {
    assertTrue(Engine.POLICY.contains("|^    (overridePolicy|displayManagerPolicy|activeMode)="));
  }

  @Test
  public void keyUsesAnEnDashForDynamicRanges() {
    assertEquals("120", RateService.key(120, 120));
    assertEquals("60–165", RateService.key(60, 165));
  }

  @Test
  public void shellQuoteEscapesSingleQuotes() {
    assertEquals("'plain'", Root.quote("plain"));
    assertEquals("'a'\\''b'", Root.quote("a'b"));
  }
}
