package dev.raf.radar;

import android.content.Context;

/** Keep ordinary builds independent of the licensed traffic SDK. */
final class TrafficSource {
  TrafficSource(Context context) {}
  static boolean available(Context context) { return false; }
  static Integer score() { return null; }
  void close() {}
}
