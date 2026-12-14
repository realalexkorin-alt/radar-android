package dev.raf.radar;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;

/** Independent drawing pass: never changes fare size, bounds or layout. */
final class TrafficFace {
  private TrafficFace() {}

  static Integer score(Store store) {
    return TrafficBadge.score(store.prefs.getBoolean(TrafficBadge.ENABLED, false), TrafficSource.score());
  }

  static void draw(Canvas canvas, Paint paint, Integer score, float x, float y, float size, float width) {
    if (score == null || size <= 0 || width <= 0) return;
    String label = TrafficBadge.label(score);
    paint.setTextAlign(Paint.Align.CENTER);
    paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    paint.setColor(TrafficBadge.color(score));
    paint.setTextSize(size);
    float measured = paint.measureText(label);
    if (measured > width) paint.setTextSize(size * width / measured);
    Paint.FontMetrics metrics = paint.getFontMetrics();
    canvas.drawText(label, x, y - (metrics.ascent + metrics.descent) / 2f, paint);
  }
}
