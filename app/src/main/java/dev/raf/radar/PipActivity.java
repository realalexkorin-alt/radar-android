package dev.raf.radar;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.view.View;
/** Presentation only: never fetches fares or position. */
final class PipActivity {
 static volatile boolean active;
 static boolean supported(Context c){return c.getPackageManager().hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE);}
 static final class FareView extends View {
  final Store store;final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
  FareView(Context c,Store s){super(c);store=s;setContentDescription("Надбавка и время обновления");}
  @Override protected void onDraw(Canvas c){
   float w=getWidth(),h=getHeight(),d=Math.min(w,h)*.94f,x=w/2,y=h/2;boolean lineage=Appearance.lineage(getContext());
   c.drawColor(lineage?0xFF051620:0xFF0C0D0F);paint.setAlpha(255);paint.setColor(lineage?0xFF0C364E:0xFF0C0D0F);c.drawCircle(x,y,d/2,paint);
   if(lineage){paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(d*.012f);paint.setColor(Appearance.GOLD);c.drawCircle(x,y,d/2-d*.015f,paint);paint.setStyle(Paint.Style.FILL);}
   Store.Reading r=store.lastWidgetReading();String value=r==null||r.rub==null?"—":Integer.toString(r.rub);
   paint.setTextAlign(Paint.Align.CENTER);paint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));paint.setTextSize(d*.43f);paint.setColor(Color.WHITE);paint.setAlpha(store.widgetCurrent(r)?255:115);
   float fit=d*.80f/Math.max(1,paint.measureText(value));if(fit<1)paint.setTextSize(paint.getTextSize()*fit);Paint.FontMetrics fm=paint.getFontMetrics();c.drawText(value,x,y-d*.04f-(fm.ascent+fm.descent)/2,paint);
   paint.setAlpha(255);paint.setColor(lineage?Appearance.GOLD:0xFFB7BAC2);paint.setTextSize(d*.105f);paint.setTypeface(Typeface.DEFAULT);c.drawText(r==null?"—":ReadingAge.label(r.time,System.currentTimeMillis()).replace("Обновлено ","").replace(" назад",""),x,y+d*.30f,paint);
  }
 }
}
