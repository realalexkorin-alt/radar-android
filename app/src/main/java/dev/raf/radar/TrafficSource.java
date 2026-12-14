package dev.raf.radar;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Experimental public export. A separate worker never touches the fare queue or credentials. */
final class TrafficSource {
  private static final String EXPORT = "https://export.yandex.ru/bar/reginfo.xml?region=" + TrafficFeed.REGION;
  private static final int POLL_MS = 180_000;
  private static volatile TrafficSource active;
  private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor();
  private volatile TrafficFeed.Reading latest;

  TrafficSource() {
    active = this;
    worker.execute(this::poll);
  }

  private void poll() {
    long delayMs = POLL_MS;
    HttpURLConnection request = null;
    try {
      request = (HttpURLConnection) new URL(EXPORT).openConnection();
      request.setConnectTimeout(5_000);
      request.setReadTimeout(5_000);
      request.setInstanceFollowRedirects(false);
      request.setRequestProperty("Accept", "application/xml, text/xml");
      request.setRequestProperty("User-Agent", "SensePRO/Traffic");
      int status = request.getResponseCode();
      if (status == HttpURLConnection.HTTP_OK) {
        try (InputStream input = request.getInputStream()) {
          TrafficFeed.Reading received = TrafficFeed.parse(input);
          if (received != null && received.fresh(System.currentTimeMillis()) != null) latest = received;
        }
      } else if (status == 429 || status == HttpURLConnection.HTTP_FORBIDDEN || status == 503) {
        delayMs = 900_000;
        String retryAfter = request.getHeaderField("Retry-After");
        if (retryAfter != null) {
          try { delayMs = Math.max(delayMs, TimeUnit.SECONDS.toMillis(Long.parseLong(retryAfter))); }
          catch (NumberFormatException ignored) {}
        }
      }
    } catch (IOException ignored) {
      // Only a still-fresh previously validated reading can survive an outage.
    } finally {
      if (request != null) request.disconnect();
      try { worker.schedule(this::poll, delayMs, TimeUnit.MILLISECONDS); }
      catch (RejectedExecutionException stopped) { /* opt-out or monitor stopped during I/O */ }
    }
  }

  static Integer score() {
    TrafficSource source = active;
    TrafficFeed.Reading reading = source == null ? null : source.latest;
    return reading == null ? null : reading.fresh(System.currentTimeMillis());
  }

  void close() {
    if (active == this) active = null;
    worker.shutdownNow();
  }
}
