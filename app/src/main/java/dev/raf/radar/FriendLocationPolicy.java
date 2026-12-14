package dev.raf.radar;

/** Account presence and coordinate freshness are independent. */
final class FriendLocationPolicy {
  static final long MAP_POLL_MS = 15_000, BACKGROUND_POLL_MS = 30_000;
  static final long POSITION_LIVE_MS = 60_000, POSITION_VISIBLE_MS = 15 * 60_000;
  static final long MOVING_SEND_MS = 10_000, STILL_SEND_MS = 30_000;
  private static final long FUTURE_TOLERANCE_MS = 5_000;

  private FriendLocationPolicy() {}

  static boolean valid(double lat,double lon) {
    return Double.isFinite(lat)&&Double.isFinite(lon)&&Math.abs(lat)<=90&&Math.abs(lon)<=180;
  }

  static boolean recent(long timestamp,long now,long limit) {
    return timestamp>0&&timestamp>=now-limit&&timestamp<=now+FUTURE_TOLERANCE_MS;
  }

  static boolean live(boolean offline,long seenAt,long observedAt,long now) {
    return !offline&&recent(seenAt,now,120_000)&&recent(observedAt,now,POSITION_LIVE_MS);
  }

  static boolean shouldSend(long attemptedAt,long elapsedNow,long sentFixAt,long fixAt,
      double movedMeters,float oldAccuracy,float accuracy) {
    if(fixAt<=sentFixAt)return false;
    double threshold=Math.max(20,Math.min(80,Math.max(oldAccuracy,accuracy)*0.5));
    long interval=sentFixAt==0||movedMeters>=threshold?MOVING_SEND_MS:STILL_SEND_MS;
    return attemptedAt<0||elapsedNow-attemptedAt>=interval;
  }

  static boolean clearApplies(int account,int pendingOwner) {
    return account>0&&pendingOwner==account;
  }
}
