package dev.raf.radar;

/** The badge is opt-in and never replaces an unknown score with zero. */
final class TrafficBadge {
  static final String ENABLED = "widgetTrafficEnabled";
  static final String OFFERED = "widgetTrafficOfferedV1";

  private TrafficBadge() {}

  static boolean shouldOffer(boolean offered) { return !offered; }

  static Integer score(boolean enabled, Integer score) {
    return enabled && score != null && score >= 0 && score <= 10 ? score : null;
  }

  static int color(int score) {
    return score >= 7 ? 0xFFFF9292 : score >= 4 ? 0xFFFFD37F : 0xFF91E9AA;
  }

  static String label(int score) { return "Пробки " + score; }

  static String description(Integer score) {
    return score == null ? "" : ", пробки в Челябинске по данным Яндекс Карт: " + score + " из 10";
  }
}
