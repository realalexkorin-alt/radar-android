package dev.raf.radar;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PointF;
import android.graphics.Typeface;
import android.text.TextPaint;
import android.text.TextUtils;

/** High-contrast name plates above/below a map anchor without moving the real marker. */
final class LineageMapLabel {
  private static final Typeface NAME=Typeface.create("sans-serif-medium",Typeface.NORMAL);
  private final TextPaint paint=new TextPaint(Paint.ANTI_ALIAS_FLAG);

  void draw(Canvas canvas,PointF anchor,String name,String status,boolean above,int accent,float d) {
    if(name==null||name.isEmpty()||!Float.isFinite(anchor.x)||!Float.isFinite(anchor.y)
        ||anchor.x<0||anchor.y<0||anchor.x>canvas.getWidth()||anchor.y>canvas.getHeight())return;
    boolean two=status!=null&&!status.isEmpty();
    float inset=5*d,pad=8*d,available=Math.min(152*d,canvas.getWidth()-2*(inset+pad));
    float height=(two?35:22)*d;
    if(available<32*d||canvas.getHeight()<height+2*inset)return;
    paint.setTextAlign(Paint.Align.CENTER);
    paint.setTypeface(NAME);paint.setTextSize(12*d);
    String first=TextUtils.ellipsize(name,paint,available,TextUtils.TruncateAt.END).toString();
    float firstWidth=paint.measureText(first);
    paint.setTypeface(Typeface.DEFAULT);paint.setTextSize(10*d);
    String second=two?TextUtils.ellipsize(status,paint,available,TextUtils.TruncateAt.END).toString():"";
    float width=Math.max(26*d,Math.max(firstWidth,paint.measureText(second))+2*pad);
    float left=Math.max(inset,Math.min(anchor.x-width/2,canvas.getWidth()-width-inset));
    float desired=above?anchor.y-18*d-height:anchor.y+18*d;
    float top=Math.max(inset,Math.min(desired,canvas.getHeight()-height-inset));
    float center=left+width/2;
    paint.setColor(0x80000000);canvas.drawRect(left,top+d,left+width,top+height+d,paint);
    paint.setColor(0xFF9B8C73);canvas.drawRect(left,top,left+width,top+height,paint);
    paint.setColor(LineageAtlasPalette.PLATE);canvas.drawRect(left+d,top+d,left+width-d,top+height-d,paint);
    paint.setColor(0xFF273B50);canvas.drawRect(left+d,top+d,left+width-d,top+19*d,paint);
    paint.setColor(accent);canvas.drawRect(left+3*d,top+4*d,left+5*d,top+height-4*d,paint);
    paint.setTypeface(NAME);paint.setTextSize(12*d);paint.setColor(LineageAtlasPalette.TEXT);
    canvas.drawText(first,center,top+15*d,paint);
    if(two){paint.setTypeface(Typeface.DEFAULT);paint.setTextSize(10*d);paint.setColor(LineageAtlasPalette.SUBTEXT);canvas.drawText(second,center,top+28*d,paint);}
  }
}
