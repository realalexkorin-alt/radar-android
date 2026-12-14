package dev.raf.radar;

public final class RadarApplication extends android.app.Application {
  @Override public void onCreate() {
    super.onCreate();
    getSharedPreferences("radar",0).edit().putBoolean("diagnosticMode",false).apply();
    Diagnostics.init(this);
    DiagnosticMode.set(this,false);
  }
}
