package dev.raf.radar;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import java.io.IOException;
import java.io.InputStream;
import kotlin.Unit;
import ru.dgis.sdk.DGis;
import ru.dgis.sdk.PersonalDataCollectionConsent;
import ru.dgis.sdk.coordinates.GeoPoint;
import ru.dgis.sdk.coordinates.Latitude;
import ru.dgis.sdk.coordinates.Longitude;
import ru.dgis.sdk.map.GlobalMapOptions;
import ru.dgis.sdk.platform.HttpOptions;
import ru.dgis.sdk.platform.KeyFromAsset;
import ru.dgis.sdk.platform.KeySource;
import ru.dgis.sdk.platform.LogLevel;
import ru.dgis.sdk.platform.LogOptions;
import ru.dgis.sdk.platform.StorageOptions;
import ru.dgis.sdk.platform.VendorConfig;
import ru.dgis.sdk.traffic.TrafficScore;
import ru.dgis.sdk.traffic.TrafficScoreProvider;
import ru.dgis.sdk.traffic.TrafficScoreState;

/** One independent subscription at a fixed point in Chelyabinsk, not the driver's GPS. */
final class TrafficSource {
  private static final String KEY = "dgissdk.key";
  private static ru.dgis.sdk.Context sdk;
  private static volatile Integer currentScore;
  private boolean closed;
  private TrafficScoreProvider provider;
  private AutoCloseable subscription;

  static boolean available(Context context) {
    try (InputStream input = context.getAssets().open(KEY)) {
      return input.read() != -1;
    } catch (IOException unavailable) { return false; }
  }

  TrafficSource(Context context) {
    Handler main = new Handler(Looper.getMainLooper());
    try {
      if (sdk == null) sdk = DGis.initialize(context.getApplicationContext(), new HttpOptions(),
          new LogOptions(LogLevel.WARNING, LogLevel.OFF, null), new VendorConfig(),
          new KeySource(new KeyFromAsset(KEY)), PersonalDataCollectionConsent.DENIED,
          null, null, new GlobalMapOptions(), new StorageOptions());
      provider = new TrafficScoreProvider(sdk, new GeoPoint(new Latitude(55.1604), new Longitude(61.4026)));
      subscription = provider.getScoreChannel().connect(main::post, reading -> {
        if (!closed) accept(reading);
        return Unit.INSTANCE;
      });
      accept(provider.getScore());
    } catch (RuntimeException | LinkageError unavailable) {
      close();
      android.util.Log.w("SenseTraffic", "Traffic source unavailable");
    }
  }

  private static void accept(TrafficScore reading) {
    currentScore = TrafficBadge.score(true,
        reading != null && reading.getState() == TrafficScoreState.VALID ? reading.getValue() : null);
  }

  static Integer score() { return currentScore; }

  void close() {
    closed = true;
    currentScore = null;
    if (subscription != null) try { subscription.close(); } catch (Exception ignored) {}
    if (provider != null) try { provider.close(); } catch (RuntimeException ignored) {}
    subscription = null;
    provider = null;
  }
}
