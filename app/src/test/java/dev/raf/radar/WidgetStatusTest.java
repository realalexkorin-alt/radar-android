package dev.raf.radar;

import org.junit.Test;
import static org.junit.Assert.*;

public class WidgetStatusTest {
  private static final long NOW = 200_000L;

  @Test public void offlineImmediatelyMarksAnOtherwiseFreshPriceAsOld() {
    WidgetStatus status=WidgetStatus.from(NOW-3000,NOW,true,false,"Нет сети");
    assertTrue(status.stale);
    assertEquals("3с · Сеть",status.label);
    assertTrue(status.description.contains("Нет сети"));
  }

  @Test public void cooldownAndMissingGpsRemainVisibleWithTimeTurnedOff() {
    assertEquals("8с · 429", WidgetStatus.from(NOW-8000,NOW,true,false,"Пауза 12с").label);
    assertEquals("GPS", WidgetStatus.from(0,NOW,false,false,"Нет GPS").label);
    assertEquals("Вход", WidgetStatus.from(0,NOW,false,false,"Нужен вход").label);
  }

  @Test public void freshTimeIsOptionalButStaleTimeNeverHidden() {
    assertEquals("",WidgetStatus.from(NOW-3000,NOW,true,false,"").label);
    assertEquals("3",WidgetStatus.from(NOW-3000,NOW,true,true,"").label);
    assertEquals("1м",WidgetStatus.from(NOW-61000,NOW,false,false,"").label);
    assertTrue(WidgetStatus.from(0,NOW,false,false,"").stale);
  }
}
