package dev.raf.radar;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.widget.TextView;

/** Redrawn in the manner of the original Interlude window and hotbar, with no imported sprites. */
final class InterludeChrome extends Drawable {
  enum Role { WINDOW, TITLE, BUTTON, TAB, SLOT, FRAME, METER }
  static final int LIGHT=0xFFBBAA82, SHADE=0xFF62543C, BLACK=0xFF090909, CREAM=0xFFEDE0C5;
  final Role role;
  private final float density;
  private final Paint p=new Paint();
  private final Path path=new Path();
  private int opacity=255;
  InterludeChrome(Context c,Role role) {density=c.getResources().getDisplayMetrics().density;this.role=role;}
  static InterludeChrome of(Context c,Role role){return new InterludeChrome(c,role);}
  static void title(TextView t){
    t.setBackground(of(t.getContext(),Role.TITLE));
    t.setTextColor(CREAM);
    t.setAccessibilityHeading(true);
    t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
    t.setPadding(RadarUi.dp(t.getContext(),19),RadarUi.dp(t.getContext(),7),RadarUi.dp(t.getContext(),12),RadarUi.dp(t.getContext(),7));
  }

  private void bar(Canvas c,float l,float t,float r,float b,int color){
    if(r<=l||b<=t)return;
    p.setColor(color);p.setAlpha((Color.alpha(color)*opacity+127)/255);c.drawRect(l,t,r,b,p);
  }
  private void gradient(Canvas c,float l,float t,float r,float b,int[] colors,float[] stops){
    if(r<=l||b<=t)return;
    p.setShader(new LinearGradient(l,t,l,b,colors,stops,Shader.TileMode.CLAMP));
    p.setAlpha(opacity);c.drawRect(l,t,r,b,p);p.setShader(null);
  }
  private void edge(Canvas c,float l,float t,float r,float b,float q,int tl,int br){
    bar(c,l,t,r,t+q,tl);bar(c,l,t+q,l+q,b,tl);
    bar(c,l+q,b-q,r,b,br);bar(c,r-q,t+q,r,b-q,br);
  }
  private void dart(Canvas c,float x,float y,float s){
    p.setAntiAlias(true);
    path.reset();path.moveTo(x,y-s);path.lineTo(x+s,y);path.lineTo(x,y+s);path.close();
    p.setColor(SHADE);c.drawPath(path,p);
    path.reset();path.moveTo(x+1,y-s+2);path.lineTo(x+s-1,y);path.lineTo(x+1,y);path.close();
    p.setColor(0xFFE1D2A9);c.drawPath(path,p);
    p.setAntiAlias(false);
  }
  @Override public void draw(Canvas c){
    Rect b=getBounds();float l=b.left,t=b.top,r=b.right,z=b.bottom;
    float q=Math.max(1,Math.round(density));
    if(r-l<6*q||z-t<6*q)return;
    boolean pressed=false,selected=false,enabled=false,focused=false;
    for(int state:getState()){
      pressed|=state==android.R.attr.state_pressed;
      selected|=state==android.R.attr.state_selected||state==android.R.attr.state_checked;
      enabled|=state==android.R.attr.state_enabled;
      focused|=state==android.R.attr.state_focused;
    }
    boolean active=pressed||selected||focused;
    if(role!=Role.FRAME){
      int[] fill;
      switch(role){
        case TITLE: fill=new int[]{0xFF426182,0xFF233850,0xFF0F1D30,0xFF1F3448};break;
        case BUTTON: fill=pressed?new int[]{0xFF111721,0xFF273749}
            :new int[]{0xFF41546A,0xFF1A2A3F,0xFF121D2C};break;
        case SLOT: fill=new int[]{0xFF32302E,0xFF191917,0xFF101111};break;
        case TAB: fill=active?new int[]{0xFF243B54,0xFF151B23}:new int[]{0xFF292621,0xFF161513};break;
        case METER: fill=selected?new int[]{0xFF15477D,0xFF237FBB,0xFF123B6C}
            :new int[]{0xFF272421,0xFF141313};break;
        default: fill=new int[]{0xF32A2723,0xF2181819,0xFA131315};break;
      }
      gradient(c,l,t,r,z,fill,null);
    }
    int rim=(active||role==Role.TITLE)?LIGHT:0xFF777064;
    if(!enabled&&role==Role.BUTTON)rim=0xFF665C4B;
    edge(c,l,t,r,z,q,role==Role.FRAME?BLACK:rim,BLACK);
    edge(c,l+q,t+q,r-q,z-q,q,role==Role.FRAME?LIGHT:SHADE,0xFF575044);
    if(role==Role.TITLE){
      bar(c,l+2*q,t+2*q,r-2*q,t+3*q,0xFF8095A8);
      bar(c,l+2*q,z-3*q,r-2*q,z-2*q,0xFF476279);
      dart(c,l+3*q,(t+z)/2f,Math.min(5*q,(z-t)/2f-2*q));
    }else if(role==Role.FRAME){
      edge(c,l+2*q,t+2*q,r-2*q,z-2*q,q,SHADE,0xFFB2A38B);
      for(float x:new float[]{l+q,r-5*q})for(float y:new float[]{t+q,z-5*q})
        bar(c,x,y,x+4*q,y+4*q,LIGHT);
    }else if(role==Role.WINDOW){
      edge(c,l+2*q,t+2*q,r-2*q,z-2*q,q,0xFF423F39,0xFF302D28);
    }else if(role==Role.METER&&selected){
      bar(c,l+2*q,t+2*q,r-2*q,t+3*q,0xFF64B1D7);
    }
  }
  @Override public boolean isStateful(){return true;}
  @Override protected boolean onStateChange(int[] state){invalidateSelf();return true;}
  @Override public void setAlpha(int a){opacity=a;invalidateSelf();}
  @Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);invalidateSelf();}
  @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
