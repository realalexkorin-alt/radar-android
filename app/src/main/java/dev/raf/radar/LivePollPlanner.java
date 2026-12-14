package dev.raf.radar;

import java.util.ArrayList;
import java.util.List;
import org.json.JSONException;
import org.json.JSONObject;

/** Foreground map requests fill gaps; the own-location deadline always wins. */
final class LivePollPlanner {
  private static final long INTERVAL = 10_000;
  private static final long MAP_BUDGET = 5_000;
  private static final long GAP = 1_000;
  static final String OWN_POINT = "me";
  private long ownDue, mapDue, nextRequest;
  private int cursor;

  synchronized String next(List<String> eligible, long now) {
    if (now < nextRequest || eligible.isEmpty()) return null;

    boolean ownEligible = eligible.contains(OWN_POINT);
    if (ownEligible && now >= ownDue) {
      ownDue = now + INTERVAL;
      nextRequest = now + GAP;
      return OWN_POINT;
    }
    if (now < mapDue || (ownEligible && ownDue - now < MAP_BUDGET + GAP)) return null;

    List<String> saved = new ArrayList<>(eligible);
    saved.remove(OWN_POINT);
    if (saved.isEmpty()) return null;

    String id = saved.get(Math.floorMod(cursor++, saved.size()));
    mapDue = now + INTERVAL;
    nextRequest = now + GAP;
    return id;
  }

  static boolean needed(Point point, boolean mapVisible) {
    return point.enabled && !point.tariffs.isEmpty() && (point.dynamic || mapVisible);
  }

  synchronized void mapHidden() {
    cursor = 0;
    mapDue = 0;
  }

  /** For logs only. HTTP cooldown and sign-in state belong to FareConnection. */
  synchronized long remainingForPoint(String id, long now) {
    return Math.max(0, (OWN_POINT.equals(id) ? ownDue : mapDue) - now);
  }

  synchronized JSONObject diagnosticState(List<String> eligible, long now) {
    JSONObject state = new JSONObject();
    try {
      state.put("eligible", eligible.size());
      state.put("ownWaitMs", remainingForPoint(OWN_POINT, now));
      state.put("mapWaitMs", remainingForPoint(null, now));
      state.put("reason", "timed_foreground_map");
    } catch (JSONException ignored) { /* fixed, valid JSON properties */ }
    return state;
  }
}
