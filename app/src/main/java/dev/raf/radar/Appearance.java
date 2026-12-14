package dev.raf.radar;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;

/** Theme selection is presentation only; it never starts or stops monitoring. */
final class Appearance {
  static final String KEY="appearanceTheme", STANDARD="standard", LINEAGE="lineage2";
  static final int GOLD=0xFFD4B474, INK=0xFF151416, PANEL=0xFF252321, TEXT=0xFFF1E8D3, MUTED=0xFFBFB39F;
  static boolean lineage(Context c){return LINEAGE.equals(c.getSharedPreferences("radar",0).getString(KEY,STANDARD));}
  static boolean sounds(Context c){return c.getSharedPreferences("radar",0).getBoolean(lineage(c)?"lineageSounds":"sounds",true);}
  static int accent(Context c){return lineage(c)?GOLD:RadarUi.YELLOW;}
  static int foreground(Context c){return lineage(c)?TEXT:0xFFF5F5F7;}
  static String notificationChannel(Context c,String normal,String label){
    if(!lineage(c))return normal;
    String id=normal+"_lineage_silent";
    NotificationChannel channel=new NotificationChannel(id,label+" · Lineage 2",NotificationManager.IMPORTANCE_DEFAULT);
    channel.setSound(null,null);channel.enableVibration(false);
    c.getSystemService(NotificationManager.class).createNotificationChannel(channel);return id;
  }
  static Drawable frame(Context c,boolean button){return InterludeChrome.of(c,button?InterludeChrome.Role.BUTTON:InterludeChrome.Role.WINDOW);}
  /** Recolour existing native controls without rebuilding the map or resuming the service. */
  static void recolor(View v,boolean oldLineage,boolean nextLineage){
    if(v instanceof TextView){TextView t=(TextView)v;int color=t.getCurrentTextColor();
      int[] classic={0xFFF5F5F7,0xFF92969F,RadarUi.YELLOW},fantasy={TEXT,MUTED,GOLD};
      for(int i=0;i<classic.length;i++)if(color==(oldLineage?fantasy[i]:classic[i])){t.setTextColor(nextLineage?fantasy[i]:classic[i]);break;}
      if(Boolean.TRUE.equals(t.getTag(R.id.theme_heading)))t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
    }
    Object role=v.getTag(R.id.theme_surface);
    if(role instanceof int[]){int[] spec=(int[])role;if(nextLineage)v.setBackground(frame(v.getContext(),spec[3]!=0));else if(spec[3]!=0)RadarUi.touch(v,spec[0],spec[1],spec[2]);else v.setBackground(RadarUi.shape(v.getContext(),spec[0],spec[1],spec[2]));
      if(v instanceof TextView&&spec[0]==RadarUi.YELLOW)((TextView)v).setTextColor(nextLineage?TEXT:Color.BLACK);
    }
    if(v instanceof SeekBar){SeekBar s=(SeekBar)v;s.setProgressTintList(android.content.res.ColorStateList.valueOf(nextLineage?GOLD:RadarUi.YELLOW));}
    if(v instanceof ViewGroup){ViewGroup group=(ViewGroup)v;for(int i=0;i<group.getChildCount();i++)recolor(group.getChildAt(i),oldLineage,nextLineage);}
    v.invalidate();
  }
  static void panel(View v,int classic,int radius){v.setTag(R.id.theme_surface,new int[]{classic,radius,0,0});v.setBackground(lineage(v.getContext())?frame(v.getContext(),false):RadarUi.shape(v.getContext(),classic,radius,0));}
}
