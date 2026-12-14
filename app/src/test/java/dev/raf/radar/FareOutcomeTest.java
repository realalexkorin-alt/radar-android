package dev.raf.radar;

import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class FareOutcomeTest {
  private static final long NOW=900_000L;
  private static final List<String> ECONOMY=List.of("econom");
  private static Store.Reading reading(String tariff,Integer rub,long time,String status) {
    return new Store.Reading(tariff,rub,null,time,status);
  }

  @Test public void httpSuccessWithoutRublesIsNotAFreshPrice() {
    FareOutcome missing=FareOutcome.from(List.of(reading("econom",null,NOW,"Нет базовой цены зоны")),ECONOMY,NOW);
    assertNull(missing.best);
    assertEquals("Нет базовой цены",missing.failureLabel());
    assertEquals("Нет расчётной надбавки",FareOutcome.from(List.of(),ECONOMY,NOW).failureLabel());
  }

  @Test public void zeroIsValidButOtherTariffsAndStaleOrFutureResponsesAreNot() {
    FareOutcome outcome=FareOutcome.from(List.of(
        reading("comfort",999,NOW,"ok"),reading("econom",700,NOW-180_001,"ok"),
        reading("econom",500,NOW+1,"ok"),reading("econom",0,NOW,"ok")),ECONOMY,NOW);
    assertNotNull(outcome.best);
    assertEquals(Integer.valueOf(0),outcome.best.rub);
  }
}
