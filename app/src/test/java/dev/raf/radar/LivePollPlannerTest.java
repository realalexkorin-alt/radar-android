package dev.raf.radar;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class LivePollPlannerTest {
  private static final List<String> OWN = Collections.singletonList("me");

  @Test public void backgroundPollsOwnPointEveryTenSecondsWithoutBurst() {
    LivePollPlanner p = new LivePollPlanner();
    for (long at = 100_000; at < 300_000; at += 10_000) {
      assertEquals("me", p.next(OWN, at));
      assertEquals(9_000, p.remainingForPoint("me", at + 1_000));
      assertNull(p.next(OWN, at + 9_999));
    }
  }

  @Test public void savedPointsFillGapsAndRotateWithoutStealingOwnDeadline() {
    LivePollPlanner p = new LivePollPlanner();
    List<String> ids = Arrays.asList("a","me","b");
    assertEquals("me", p.next(ids, 100_000));
    assertNull(p.next(ids, 100_999));
    assertEquals("a", p.next(ids, 101_000));
    assertNull(p.next(ids, 108_000));
    assertEquals("me", p.next(ids, 110_000));
    assertEquals("b", p.next(ids, 111_000));
    assertEquals("me", p.next(ids, 120_000));
  }

  @Test public void eligibilityOnlyAllowsEnabledEconomyPointsAndRespectsMapVisibility() {
    Point saved = new Point("a","a",55,61,false);
    saved.notify = true;
    assertFalse(LivePollPlanner.needed(saved, false));
    assertTrue(LivePollPlanner.needed(saved, true));
    saved.enabled = false;
    assertFalse(LivePollPlanner.needed(saved, true));
    Point own = new Point("me","me",0,0,true);
    assertTrue(LivePollPlanner.needed(own, false));
    own.tariffs.clear();
    assertFalse(LivePollPlanner.needed(own, true));
  }

  @Test public void hidingMapDropsSavedCycleWithoutResettingOwn() {
    LivePollPlanner p = new LivePollPlanner();
    List<String> ids = Arrays.asList("me","a","b");
    assertEquals("me", p.next(ids, 100_000));
    assertEquals("a", p.next(ids, 101_000));
    p.mapHidden();
    assertNull(p.next(OWN, 102_000));
    assertEquals("me", p.next(ids, 110_000));
    assertEquals("a", p.next(ids, 111_000));
  }

  @Test public void diagnosticsReportActualQueueDeadlines() throws Exception {
    LivePollPlanner p = new LivePollPlanner();
    List<String> ids = Arrays.asList("me","a");
    assertEquals("me", p.next(ids, 100_000));
    assertEquals("a", p.next(ids, 101_000));
    JSONObject state = p.diagnosticState(ids, 103_000);
    assertEquals(2, state.getInt("eligible"));
    assertEquals(7_000, state.getLong("ownWaitMs"));
    assertEquals(8_000, state.getLong("mapWaitMs"));
  }
}
