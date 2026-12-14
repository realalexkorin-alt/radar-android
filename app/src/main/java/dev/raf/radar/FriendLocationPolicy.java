package dev.raf.radar;

/** Account presence and coordinate freshness are independent. */
final class FriendLocationPolicy {
  static final long MAP_POLL_MS = 15_000, BACKGROUND_POLL_MS = 30_000;
  static final long POSITION_LIVE_MS = 60_000, POSITION_VISIBLE_MS = 15 * 60_000;
  static final long MOVING_SEND_MS = 10_000, STILL_SEND_MS = 30_000;
  private static final long FUTURE_TOLERANCE_MS = 5_000;
  // Do not resurrect old offline positions from releases that did not erase them on opt-out.
  static final long WITHDRAWAL_CUTOVER_MS = 1_797_221_901_000L; // 0.1.74-alpha publication

  private FriendLocationPolicy() {}

  static boolean valid(double lat,double lon) {
    return Double.isFinite(lat)&&Double.isFinite(lon)&&Math.abs(lat)<=90&&Math.abs(lon)<=180;
  }

  static boolean recent(long timestamp,long now,long limit) {
    return timestamp>0&&timestamp>=now-limit&&timestamp<=now+FUTURE_TOLERANCE_MS;
  }

  static boolean showLastPosition(boolean confirmedAccount,boolean hasLocation,long observedAt,long now) {
    if(!hasLocation||observedAt<=0||observedAt>now+FUTURE_TOLERANCE_MS)return false;
    return (confirmedAccount&&observedAt>=WITHDRAWAL_CUTOVER_MS)||recent(observedAt,now,POSITION_VISIBLE_MS);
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
