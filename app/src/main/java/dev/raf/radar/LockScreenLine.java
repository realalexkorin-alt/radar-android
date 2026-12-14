package dev.raf.radar;

/** Compact, opt-in content for the existing foreground-service notification. */
final class LockScreenLine {
  static final String ENABLED="lockScreenMonitorLine";
  static final String SETTING="На экране блокировки";

  private LockScreenLine() {}

  static String format(Integer rub, boolean current, Integer traffic) {
    String fare=current&&rub!=null?"Надбавка "+rub+" ₽":"Надбавка —";
    Integer score=TrafficBadge.score(true,traffic);
    if(score==null)return fare+" · Пробки —";
    String unit=score==1?"балл":score>=2&&score<=4?"балла":"баллов";
    return fare+" · Пробки "+score+" "+unit;
  }

  static boolean needsTraffic(boolean lockScreen,boolean widgetTraffic,boolean overlay,boolean pip) {
    return lockScreen || (widgetTraffic && (overlay || pip));
  }
}
