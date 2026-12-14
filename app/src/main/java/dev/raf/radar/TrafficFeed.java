package dev.raf.radar;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParserFactory;
import org.xml.sax.Attributes;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/** Verify the city, numeric score and the source's timestamp before showing anything. */
final class TrafficFeed {
  static final String REGION = "56";
  static final long MAX_AGE_MS = 12 * 60_000L;
  private static final long MAX_FUTURE_MS = 60_000L;
  private static final int MAX_BYTES = 16_384;

  static final class Reading {
    final int level;
    final long timeMs;
    Reading(int level, long timeMs) { this.level = level; this.timeMs = timeMs; }
    Integer fresh(long nowMs) {
      return timeMs >= nowMs - MAX_AGE_MS && timeMs <= nowMs + MAX_FUTURE_MS ? level : null;
    }
  }

  private TrafficFeed() {}

  static Reading parse(InputStream input) throws IOException {
    var bytes = new ByteArrayOutputStream();
    byte[] buffer = new byte[2048];
    for (int count; (count = input.read(buffer)) != -1;) {
      if (count > MAX_BYTES - bytes.size()) return null;
      bytes.write(buffer, 0, count);
    }
    String xml = new String(bytes.toByteArray(), StandardCharsets.UTF_8);
    if (xml.startsWith("\uFEFF")) xml = xml.substring(1);
    // This export has no DTD. Never allow the parser to resolve external resources.
    if (xml.contains("<!DOCTYPE")) return null;
    Handler data = new Handler();
    try {
      var reader = SAXParserFactory.newInstance().newSAXParser().getXMLReader();
      reader.setEntityResolver((publicId, systemId) -> { throw new SAXException("Unexpected entity"); });
      reader.setContentHandler(data);
      reader.setErrorHandler(data);
      reader.parse(new InputSource(new StringReader(xml)));
    } catch (ParserConfigurationException | SAXException | NumberFormatException badData) {
      return null;
    }
    if (data.regions != 1 || data.level == null || data.seconds == null || data.malformed
        || data.level < 0 || data.level > 10 || data.seconds <= 0 || data.seconds > Long.MAX_VALUE / 1000) return null;
    return new Reading(data.level, data.seconds * 1000);
  }

  private static final class Handler extends DefaultHandler {
    int depth, regions;
    boolean info, traffic, city, malformed;
    String field;
    StringBuilder value;
    Integer level;
    Long seconds;

    @Override public void startElement(String uri, String local, String tag, Attributes attributes) {
      ++depth;
      switch (depth) {
        case 1: info = "info".equals(tag); break;
        case 2: traffic = info && "traffic".equals(tag) && REGION.equals(attributes.getValue("region")); break;
        case 3:
          city = traffic && "region".equals(tag) && REGION.equals(attributes.getValue("id"));
          if (city) regions++;
          break;
        case 4:
          if (city && ("level".equals(tag) || "timestamp".equals(tag))) {
            field = tag;
            value = new StringBuilder();
          }
          break;
        default: if (field != null) malformed = true;
      }
    }

    @Override public void characters(char[] chars, int start, int length) {
      if (field != null && depth == 4) {
        if (value.length() + length > 24) malformed = true;
        else value.append(chars, start, length);
      }
    }

    @Override public void endElement(String uri, String local, String tag) {
      if (depth == 4 && field != null) {
        String text = value.toString().trim();
        if (!text.matches("[0-9]{1,19}")) malformed = true;
        else if ("level".equals(field)) {
          if (level != null) malformed = true;
          else level = Integer.parseInt(text);
        } else {
          if (seconds != null) malformed = true;
          else seconds = Long.parseLong(text);
        }
        field = null;
        value = null;
      }
      --depth;
    }
  }
}
