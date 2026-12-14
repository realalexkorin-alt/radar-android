package dev.raf.radar;

import org.junit.Test;
import static org.junit.Assert.*;

public class NavigatorMonitorTest {
  private static final long NOW=100_000;
  @Test public void advertisesStartOnlyWhenStopped() {
    NavigatorMonitor stopped=NavigatorMonitor.from(false,false,false,0,NOW,false,"Нет сети");
    assertEquals("Запустить",stopped.action);
    assertTrue(stopped.starting);
    assertEquals("Мониторинг выключен",stopped.title);
    assertEquals("Отмена",NavigatorMonitor.from(false,true,false,0,NOW,false,"").action);
    assertEquals("Выключаем мониторинг",NavigatorMonitor.from(true,false,true,0,NOW,false,"").title);
  }

  @Test public void usesSuccessfulReadingTimeNotGpsTime() {
    NavigatorMonitor fresh=NavigatorMonitor.from(true,false,false,NOW-8000,NOW,true,"");
    assertEquals("Обновлено 8 с назад",fresh.detail);
    assertEquals("Стоп",fresh.action);
    assertFalse(fresh.warning);
    assertTrue(NavigatorMonitor.from(true,false,false,NOW-31000,NOW,false,"").detail.startsWith("Устарело"));
    assertEquals("Ждём первую надбавку",NavigatorMonitor.from(true,false,false,0,NOW,false,"").detail);
  }

  @Test public void anIssueIsNotAStop() {
    String[][] examples={{"Нет GPS","Ждём GPS"},{"Нет сети","Нет сети"},
        {"Нужен вход","Нужен вход в Яндекс"},{"Пауза 18с","Пауза запросов · 18с"}};
    for(String[] pair:examples){
      NavigatorMonitor state=NavigatorMonitor.from(true,false,false,NOW-5000,NOW,true,pair[0]);
      assertEquals("Мониторинг включён",state.title);
      assertEquals(pair[1],state.detail);
      assertEquals("Стоп",state.action);
      assertTrue(state.warning);
    }
  }
}
