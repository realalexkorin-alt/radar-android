package dev.raf.radar;
/** Device-test fixture, excluded from release APKs. */
public final class PipBlockerActivity extends android.app.Activity {
 @Override public void onCreate(android.os.Bundle state){super.onCreate(state);if(android.os.Build.VERSION.SDK_INT>=31)getWindow().setHideOverlayWindows(true);android.widget.TextView t=new android.widget.TextView(this);t.setText("Экран скрывает обычные оверлеи");t.setTextSize(24);setContentView(t);}
}
