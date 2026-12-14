package dev.raf.radar;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class TariffSelectionTest {
  @Test public void economyIsTheOnlySupportedTariff(){
    assertEquals(Collections.singletonList("econom"),TariffSelection.ALL);
    assertEquals(Collections.singletonList("econom"),TariffSelection.ordered(Arrays.asList("vip","econom")));
    assertTrue(TariffSelection.ordered(Arrays.asList("vip","business")).isEmpty());
  }
  @Test public void persistedPointKeepsPropertiesAndMovesToEconomy() throws Exception {
    Point point=new Point("p","Дом",55,61,false);point.tariffs=Collections.singletonList("vip");point.address="Адрес";point.threshold=350;point.notify=true;point.enabled=false;
    Point restored=Point.from(point.json());assertEquals(Collections.singletonList("econom"),restored.tariffs);
    assertEquals("Дом",restored.name);assertEquals("Адрес",restored.address);assertEquals(350,restored.threshold);assertTrue(restored.notify);assertFalse(restored.enabled);
  }
}
