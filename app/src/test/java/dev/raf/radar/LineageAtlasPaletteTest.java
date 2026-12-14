package dev.raf.radar;

import org.junit.Test;
import static org.junit.Assert.*;

public class LineageAtlasPaletteTest {
  @Test public void captionTextAndStateColorsContrastEvenOverWhiteTiles() {
    int plate=composite(LineageAtlasPalette.PLATE,0xFFFFFFFF);
    for(int foreground:new int[]{LineageAtlasPalette.TEXT,LineageAtlasPalette.SUBTEXT,LineageAtlasPalette.OWN,
        LineageAtlasPalette.FRIEND,LineageAtlasPalette.STALE,LineageAtlasPalette.ON,LineageAtlasPalette.OFF}){
      assertTrue("Readable small text: "+Integer.toHexString(foreground),ratio(foreground,plate)>=4.5);
    }
  }

  private static int composite(int foreground,int background) {
    double alpha=(foreground>>>24)/255.0;
    int rgb=0;
    for(int shift:new int[]{0,8,16}){
      int a=(foreground>>>shift)&255,b=(background>>>shift)&255;
      rgb|=((int)Math.round(a*alpha+b*(1-alpha)))<<shift;
    }
    return rgb;
  }

  private static double channel(int value) {
    double normalized=value/255.0;
    return normalized<=.04045?normalized/12.92:Math.pow((normalized+.055)/1.055,2.4);
  }

  private static double luminance(int color) {
    return .2126*channel((color>>>16)&255)+.7152*channel((color>>>8)&255)+.0722*channel(color&255);
  }

  private static double ratio(int a,int b) {
    double x=luminance(a),y=luminance(b);
    return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);
  }
}
