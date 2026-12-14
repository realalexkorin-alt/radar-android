package dev.raf.radar;

import org.junit.Test;
import static org.junit.Assert.*;

public class TrafficBadgeTest {
  @Test public void showsEveryValidScoreAfterOptIn() {
    assertNull(TrafficBadge.score(false, 8));
    for (int score=0; score<=10; score++) {
      assertEquals(Integer.valueOf(score), TrafficBadge.score(true, score));
    }
  }

  @Test public void missingAndOutOfRangeScoresStayHidden() {
    assertNull(TrafficBadge.score(true, null));
    assertNull(TrafficBadge.score(true, -1));
    assertNull(TrafficBadge.score(true, 11));
  }

  @Test public void usesOneTimeOfferAndEscalatesColorNotVisibility() {
    assertTrue(TrafficBadge.shouldOffer(false));
    assertFalse(TrafficBadge.shouldOffer(true));
    assertEquals("Пробки 6", TrafficBadge.label(6));
    assertNotEquals(TrafficBadge.color(6), TrafficBadge.color(7));
    assertEquals("", TrafficBadge.description(null));
  }
}
