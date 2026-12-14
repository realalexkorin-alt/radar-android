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
  final Store store;final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);final Paint trafficPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
  FareView(Context c,Store s){super(c);store=s;setContentDescription("Надбавка и время обновления");}
  @Override protected void onDraw(Canvas c){
   float w=getWidth(),h=getHeight(),d=Math.min(w,h)*.94f,x=w/2,y=h/2;boolean lineage=Appearance.lineage(getContext());
   c.drawColor(lineage?0xFF071F2D:0xFF0C0D0F);
   Store.Reading r=store.lastWidgetReading();String value=r==null||r.rub==null?"—":Integer.toString(r.rub);
   WidgetStatus status=WidgetStatus.from(r==null?0:r.time,System.currentTimeMillis(),store.widgetCurrent(r),
       store.prefs.getBoolean("widgetUpdateTime",false),FareConnection.issue(getContext(),store));
   paint.setTextAlign(Paint.Align.CENTER);paint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));paint.setTextSize(d*.43f);paint.setColor(Color.WHITE);paint.setAlpha(status.stale?115:255);
   float fit=d*.80f/Math.max(1,paint.measureText(value));if(fit<1)paint.setTextSize(paint.getTextSize()*fit);Paint.FontMetrics fm=paint.getFontMetrics();c.drawText(value,x,y-d*.04f-(fm.ascent+fm.descent)/2,paint);
   Integer traffic=TrafficFace.score(store);
   TrafficFace.draw(c,trafficPaint,traffic,x,y-d*.34f,d*.135f,d*.78f);
   String description="Надбавка: "+(r==null||r.rub==null?"нет данных":r.rub+" рублей")
       +", "+status.description+TrafficBadge.description(traffic);
   if (!description.contentEquals(getContentDescription())) setContentDescription(description);
   if (!status.label.isEmpty()) {
    paint.setColor(lineage?Appearance.GOLD:0xFFB7BAC2);paint.setTextSize(d*.16f);paint.setTypeface(Typeface.DEFAULT);
    float textFit=d*.86f/Math.max(1,paint.measureText(status.label));
    if(textFit<1)paint.setTextSize(paint.getTextSize()*textFit);
    c.drawText(status.label,x,y+d*.30f,paint);
   }
  }
 }
}
