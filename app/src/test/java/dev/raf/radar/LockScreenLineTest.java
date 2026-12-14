package dev.raf.radar;

import org.junit.Test;
import static org.junit.Assert.*;

public class LockScreenLineTest {
  @Test public void showsLowTrafficScoresAndRealZero() {
    assertEquals("Надбавка 40 ₽ · Пробки 4 балла",LockScreenLine.format(40,true,4));
    assertEquals("Надбавка 0 ₽ · Пробки 0 баллов",LockScreenLine.format(0,true,0));
    assertEquals("Надбавка — · Пробки 1 балл",LockScreenLine.format(null,false,1));
  }

  @Test public void doesNotInventStaleOrMissingReadings() {
    assertEquals("Надбавка — · Пробки —",LockScreenLine.format(40,false,null));
    assertEquals("Надбавка 40 ₽ · Пробки —",LockScreenLine.format(40,true,11));
  }

  @Test public void lockScreenNeedsTheSharedTrafficFeedIndependently() {
    assertTrue(LockScreenLine.needsTraffic(true,false,false,false));
    assertFalse(LockScreenLine.needsTraffic(false,true,false,false));
    assertFalse(LockScreenLine.needsTraffic(false,false,true,true));
    assertTrue(LockScreenLine.needsTraffic(false,true,true,false));
    assertTrue(LockScreenLine.needsTraffic(false,true,false,true));
  }
}
