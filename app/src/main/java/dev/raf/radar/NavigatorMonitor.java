package dev.raf.radar;

/** Display-only projection of the existing monitor and the same reading the widget uses. */
final class NavigatorMonitor {
  static final String ENABLED="navigatorMapTrial";
  final String title, detail, action;
  final boolean starting, warning;

  private NavigatorMonitor(String title,String detail,String action,boolean starting,boolean warning) {
    this.title=title;this.detail=detail;this.action=action;this.starting=starting;this.warning=warning;
  }

  static NavigatorMonitor from(boolean running,boolean wantStart,boolean wantStop,
      long updated,long now,boolean readingCurrent,String issue) {
    if(wantStop)return new NavigatorMonitor("Выключаем мониторинг","Завершаем обновления","Стоп",false,false);
    if(wantStart)return new NavigatorMonitor("Запускаем мониторинг","Проверяем доступ и геопозицию","Отмена",false,false);
    if(!running)return new NavigatorMonitor("Мониторинг выключен","Нажмите, чтобы получать надбавку","Запустить",true,false);
    String age=ReadingAge.label(updated,now);
    if(!issue.isEmpty()){
      String message;
      if(issue.startsWith("Нет GPS"))message="Ждём GPS";
      else if(issue.startsWith("Пауза "))message="Пауза запросов · "+issue.substring(6);
      else if(issue.startsWith("Нужен вход"))message="Нужен вход в Яндекс";
      else message=issue;
      return new NavigatorMonitor("Мониторинг включён",message,"Стоп",false,true);
    }
    boolean stale=updated>0&&!readingCurrent;
    return new NavigatorMonitor("Мониторинг включён",
        updated<=0?"Ждём первую надбавку":stale?"Устарело · "+age:age,"Стоп",false,stale);
  }
}
