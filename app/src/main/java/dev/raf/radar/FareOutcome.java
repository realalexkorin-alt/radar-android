package dev.raf.radar;

import java.util.Collection;

/** A successful HTTP response is not a successful surcharge unless it contains a fresh price. */
final class FareOutcome {
  final Store.Reading best;
  final boolean noBase;

  private FareOutcome(Store.Reading best,boolean noBase) { this.best=best;this.noBase=noBase; }

  static FareOutcome from(Collection<Store.Reading> readings,Collection<String> tariffs,long now) {
    Store.Reading best=null;
    boolean noBase=false;
    for(Store.Reading r:readings){
      if(!tariffs.contains(r.tariff)||!r.freshAt(now))continue;
      if(r.rub!=null&&(best==null||r.rub>best.rub))best=r;
      if(r.status!=null&&r.status.startsWith("Нет базовой цены"))noBase=true;
    }
    return new FareOutcome(best,noBase);
  }

  String failureLabel() { return noBase?"Нет базовой цены":"Нет расчётной надбавки"; }
}
