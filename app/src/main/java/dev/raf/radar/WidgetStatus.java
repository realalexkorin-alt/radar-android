package dev.raf.radar;

/** The round overlay and PiP share the same freshness and fallback semantics. */
final class WidgetStatus {
  final boolean stale;
  final String label;
  final String description;

  private WidgetStatus(boolean stale, String label, String description) {
    this.stale=stale;
    this.label=label;
    this.description=description;
  }

  static WidgetStatus from(long updated,long now,boolean readingCurrent,boolean showTime,String issue) {
    boolean stale=updated<=0||!readingCurrent||!issue.isEmpty();
    long seconds=updated>0?Math.max(0,(now-updated)/1000):0;
    String label="";
    if(stale){
      String reason=issue.startsWith("Нет GPS")?"GPS":issue.startsWith("Нет сети")?"Сеть":
          issue.startsWith("Нужен")?"Вход":issue.startsWith("Пауза")?"429":"";
      String age=updated<=0?"":seconds<60?seconds+"с":seconds<3600?seconds/60+"м":
          seconds<86400?seconds/3600+"ч":seconds/86400+"д";
      label=age.isEmpty()?reason:reason.isEmpty()?age:age+" · "+reason;
      if(label.isEmpty())label="—";
    }else if(showTime)label=Long.toString(seconds);
    String suffix=!issue.isEmpty()?", "+issue:stale&&updated>0?", данные устарели":"";
    return new WidgetStatus(stale,label,ReadingAge.label(updated,now)+suffix);
  }
}
