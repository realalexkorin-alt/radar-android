package dev.raf.radar;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Hand-drawn colored shortcuts: parchment, ledger, hammer, lens, compass and party. */
final class InterludeIcon extends Drawable {
  private final String kind;
  private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Path shape=new Path();
  InterludeIcon(String kind){this.kind=kind;}
  private void poly(Canvas c,int color,float... xy){
    shape.reset();shape.moveTo(xy[0],xy[1]);
    for(int i=2;i<xy.length;i+=2)shape.lineTo(xy[i],xy[i+1]);
    shape.close();p.setColor(color);p.setStyle(Paint.Style.FILL);c.drawPath(shape,p);
  }
  private void stroke(Canvas c,int color,float width,float x,float y,float a,float b){
    p.setColor(color);p.setStrokeWidth(width);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,a,b,p);
  }
  private void disc(Canvas c,int color,float x,float y,float radius){
    p.setColor(color);p.setStyle(Paint.Style.FILL);c.drawCircle(x,y,radius,p);
  }
  @Override public void draw(Canvas c){
    Rect b=getBounds();c.save();c.translate(b.left,b.top);c.scale(b.width()/32f,b.height()/32f);
    int gold=0xFFE2C18A,cream=0xFFFFEDB8,shadow=0xFF33241C,blue=0xFF58AED7;
    int env;
    switch(kind){case "list":env=0xFF754521;break;case "person":env=0xFF5D3433;break;
      case "settings":env=0xFF454E64;break;case "map":env=0xFF34534A;break;default:env=0xFF254664;break;}
    p.setShader(new LinearGradient(2,2,28,30,env,0xFF101417,Shader.TileMode.CLAMP));
    c.drawRect(0,0,32,32,p);p.setShader(null);
    stroke(c,0x608B9FAB,1,1,1,31,1);stroke(c,0xFF181515,1,31,2,31,31);
    switch(kind){
      case "map":
        poly(c,shadow,2,10,9,5,17,8,27,5,30,25,22,29,14,25,5,29);
        poly(c,gold,4,10,10,7,17,10,26,7,28,24,22,27,14,23,6,27);
        poly(c,0xFF8A965D,6,14,10,11,13,16,19,15,16,21,9,24);
        stroke(c,0xFF577F88,2,7,20,22,12);stroke(c,cream,1,10,8,14,22);stroke(c,shadow,1,17,11,22,26);
        disc(c,0xFF902E26,23,13,2.1f);disc(c,cream,22.5f,12.5f,0.7f);break;
      case "list":
        poly(c,shadow,5,6,24,3,28,26,10,30,5,24);
        poly(c,0xFF925B32,7,6,23,5,26,25,10,28,7,23);
        poly(c,gold,10,8,21,7,24,23,11,26);stroke(c,cream,1.4f,11,9,21,8);
        for(int i=0;i<3;i++)stroke(c,0xFF6D482C,1,13+i*.5f,13+i*4,20+i*.5f,12+i*4);break;
      case "settings":
        stroke(c,shadow,6,7,27,20,13);stroke(c,0xFFAA7144,3.8f,7,26,20,13);
        stroke(c,gold,1,7,24,18,14);
        poly(c,0xFF758A99,13,9,21,4,29,13,21,19);
        poly(c,0xFFCCD6D8,13,9,21,4,23,7,16,12);
        poly(c,0xFF394553,21,19,29,13,27,11,19,16);break;
      case "search":
        stroke(c,shadow,6,20,20,28,28);stroke(c,gold,3.5f,19,19,27,27);
        disc(c,shadow,12,12,9.5f);disc(c,gold,12,12,8.4f);
        disc(c,0xFF335D79,12,12,6);stroke(c,0xFFC6E6E7,1.4f,8,12,11,8);break;
      case "locate":
        disc(c,shadow,16,16,12);disc(c,gold,16,16,11);disc(c,0xFF18304B,16,16,9);
        poly(c,cream,16,3,20,16,16,29,12,16);poly(c,0xFF688B9E,16,16,20,16,16,29,12,16);
        disc(c,blue,16,16,2);break;
      case "person":
        disc(c,0xFFA96D4E,21,11,4.7f);disc(c,cream,12,10,5.3f);
        poly(c,0xFF8A603F,20,16,26,16,30,25,16,25);
        poly(c,shadow,5,17,18,16,23,28,3,28);
        poly(c,gold,7,18,17,18,20,26,5,26);stroke(c,cream,1.5f,8,18,12,21);break;
      default:
        disc(c,shadow,16,16,11);disc(c,0xFF3B6C72,16,16,9);stroke(c,cream,2,9,16,23,16);stroke(c,cream,2,16,9,16,23);
    }
    c.restore();
  }
  @Override public void setAlpha(int a){p.setAlpha(a);}
  @Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);}
  @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
