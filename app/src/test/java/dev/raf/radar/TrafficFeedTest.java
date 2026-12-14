package dev.raf.radar;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import org.junit.Test;
import static org.junit.Assert.*;

public class TrafficFeedTest {
  private static final long SOURCE_SECONDS = 1797218910L;
  private static final long SOURCE_MS = SOURCE_SECONDS * 1000;

  private static String feed(String city, String inside) {
    return "<info><region id='56'><title>Челябинск</title></region><traffic region='" + city
        + "'><region id='" + city + "'>" + inside + "</region></traffic></info>";
  }

  private static TrafficFeed.Reading read(String xml) throws Exception {
    return TrafficFeed.parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
  }

  @Test public void acceptsOnlyLiveScoresIncludingZeroAndTen() throws Exception {
    for (int level : new int[]{0, 3, 6, 8, 10}) {
      TrafficFeed.Reading result = read(feed("56", "<level>" + level + "</level><timestamp>"
          + SOURCE_SECONDS + "</timestamp>"));
      assertNotNull(result);
      assertEquals(Integer.valueOf(level), result.fresh(SOURCE_MS + 60_000));
      assertNull(result.fresh(SOURCE_MS - 60_001));
      assertNull(result.fresh(SOURCE_MS + TrafficFeed.MAX_AGE_MS + 1));
    }
  }

  @Test public void rejectsWrongCityAndInvalidOrIncompleteReadings() throws Exception {
    String suffix = "</level><timestamp>" + SOURCE_SECONDS + "</timestamp>";
    assertNull(read(feed("54", "<level>8" + suffix)));
    assertNull(read(feed("56", "<level>11" + suffix)));
    assertNull(read(feed("56", "<level>-1" + suffix)));
    assertNull(read(feed("56", "<level>6</level>")));
    assertNull(read(feed("56", "<level>3</level><level>8" + suffix)));
    assertNull(read(feed("56", "<level><nested/>8" + suffix)));
    assertNull(read(feed("56", "<level>8</level><timestamp>9999999999999999999</timestamp>")));
  }

  @Test public void rejectsErrorPagesMalformedXmlAndExternalDeclarations() throws Exception {
    assertNull(read("<html>Blocked</html>"));
    assertNull(read("<info><traffic region='56'>"));
    assertNull(read("<!DOCTYPE info SYSTEM 'https://example.invalid/resource'>" + feed("56", "<level>4</level>")));
    assertNull(read(" ".repeat(17_000)));
  }
}
