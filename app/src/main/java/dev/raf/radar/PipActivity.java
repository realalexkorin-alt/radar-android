package dev.raf.radar;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.*;
import android.os.*;
import android.provider.Settings;
import android.util.Rational;
import android.view.*;
import android.widget.*;

/** A system-managed, read-only window. It never issues fare or location requests. */
public final class PipActivity extends Activity {
  static volatile boolean active;
  private Store store;
  private FareView fare;
  private LinearLayout controls;
  private TextView message;
  private boolean registered, entering;
  private final Handler handler=new Handler(Looper.getMainLooper());
  private final Runnable tick=new Runnable(){public void run(){
    if(isFinishing()||isDestroyed())return;
    if(!MonitorService.running){finish();return;}
    fare.invalidate();handler.postDelayed(this,1000);
  }};
  private final BroadcastReceiver changes=new BroadcastReceiver(){public void onReceive(Context c,Intent i){
    if(!MonitorService.running)finish();else fare.invalidate();
  }};
  static boolean supported(Context c){return c.getPackageManager().hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE);}
  @Override public void onCreate(Bundle state){
    super.onCreate(state);store=new Store(this);
    LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(0xFF0C0D0F);
    fare=new FareView();root.addView(fare,new LinearLayout.LayoutParams(-1,0,1));
    controls=new LinearLayout(this);controls.setOrientation(LinearLayout.VERTICAL);controls.setPadding(24,12,24,24);
    message=new TextView(this);message.setTextColor(Color.WHITE);message.setText("Надбавка из мониторинга. Сверните окно, затем откройте Яндекс Про. Размер и положение PiP задаёт Android.");controls.addView(message);
    Button enter=new Button(this);enter.setText("Свернуть в PiP");enter.setOnClickListener(v->enter());controls.addView(enter);
    Button permission=new Button(this);permission.setText("Настройки PiP");permission.setOnClickListener(v->{try{startActivity(new Intent("android.settings.PICTURE_IN_PICTURE_SETTINGS",android.net.Uri.parse("package:"+getPackageName())));}catch(ActivityNotFoundException e){startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+getPackageName())));}});controls.addView(permission);
    Button close=new Button(this);close.setText("Вернуться в Sense PRO");close.setOnClickListener(v->{finish();startActivity(new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP));});controls.addView(close);
    root.addView(controls);setContentView(root);
    if(!supported(this)){message.setText("На этом устройстве режим PiP недоступен.");enter.setEnabled(false);}
    androidx.core.content.ContextCompat.registerReceiver(this,changes,new IntentFilter("dev.raf.radar.REFRESH"),androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED);registered=true;
  }
  private void enter(){
    if(isInPictureInPictureMode()||entering)return;
    if(!MonitorService.running){message.setText("Сначала включите мониторинг в Sense PRO.");return;}
    if(!supported(this))return;
    entering=true;
    try{boolean accepted=enterPictureInPictureMode(new PictureInPictureParams.Builder().setAspectRatio(new Rational(1,1)).build());
      if(!accepted)message.setText("Android не разрешил PiP. Проверьте настройки PiP и повторите.");
    }catch(RuntimeException e){Diagnostics.error("widget","pip_entry_failed",e,0,-1,-1,null);message.setText("Не удалось открыть PiP. Проверьте разрешение в настройках Android.");}
    finally{entering=false;}
  }
  private void publish(boolean value){active=value;store.prefs.edit().putBoolean("pipWindowActive",value).apply();}
  @Override public void onPictureInPictureModeChanged(boolean pip,Configuration config){super.onPictureInPictureModeChanged(pip,config);publish(pip);controls.setVisibility(pip?View.GONE:View.VISIBLE);fare.invalidate();}
  @Override protected void onStart(){super.onStart();handler.removeCallbacks(tick);handler.post(tick);}
  @Override protected void onStop(){super.onStop();handler.removeCallbacks(tick);if(!isInPictureInPictureMode())finish();}
  @Override protected void onDestroy(){handler.removeCallbacksAndMessages(null);if(store!=null)publish(false);if(registered)unregisterReceiver(changes);super.onDestroy();}
  final class FareView extends View {
    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    FareView(){super(PipActivity.this);setContentDescription("Надбавка в окне PiP");}
    @Override protected void onDraw(Canvas c){
      super.onDraw(c);float w=getWidth(),h=getHeight(),size=Math.min(w,h);boolean lineage=Appearance.lineage(PipActivity.this);
      c.drawColor(lineage?0xFF071F2D:0xFF0C0D0F);Store.Reading r=store.lastWidgetReading();String issue=FareConnection.issue(PipActivity.this,store);boolean stale=!store.widgetCurrent(r)||!issue.isEmpty();
      paint.setTextAlign(Paint.Align.CENTER);paint.setColor(lineage?0xFFD4B474:0xFFB7BAC2);paint.setAlpha(255);paint.setTextSize(size*.075f);c.drawText("SENSE PRO",w/2,h/2-size*.28f,paint);
      String value=r==null||r.rub==null?"—":Integer.toString(r.rub);paint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));paint.setTextSize(size*.34f);paint.setColor(Color.WHITE);paint.setAlpha(stale?115:255);float fit=(w*.88f)/Math.max(1,paint.measureText(value));if(fit<1)paint.setTextSize(paint.getTextSize()*fit);Paint.FontMetrics fm=paint.getFontMetrics();c.drawText(value,w/2,h/2-(fm.ascent+fm.descent)/2,paint);
      String age=r==null?"Нет данных":ReadingAge.label(r.time,System.currentTimeMillis());String caption=issue.isEmpty()?(stale?"Устарело · ":"")+age:issue+" · "+age;
      paint.setAlpha(255);paint.setTypeface(Typeface.DEFAULT);paint.setTextSize(size*.07f);paint.setColor(0xFFB7BAC2);fit=w*.9f/Math.max(1,paint.measureText(caption));if(fit<1)paint.setTextSize(paint.getTextSize()*fit);c.drawText(caption,w/2,h/2+size*.28f,paint);
      setContentDescription("Надбавка "+value+", "+caption);
    }
  }
}
