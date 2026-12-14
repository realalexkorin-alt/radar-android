package dev.raf.radar;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.PointF;
import android.os.SystemClock;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.maplibre.android.camera.CameraUpdateFactory;
import org.maplibre.android.geometry.LatLng;
import static org.junit.Assert.*;

public class LineageAtlasTest {
  @Test public void longLabelFitsAtEdgesAndKeepsGoldAccent() {
    Bitmap image=Bitmap.createBitmap(240,150,Bitmap.Config.ARGB_8888);
    Canvas canvas=new Canvas(image);
    LineageMapLabel labels=new LineageMapLabel();
    labels.draw(canvas,new PointF(1,38),"Очень длинное имя, не помещающееся в одну строку","GPS 2 с назад",true,LineageAtlasPalette.OWN,1);
    int gold=0,painted=0;
    for(int y=0;y<image.getHeight();y++){
      for(int x=0;x<image.getWidth();x++){
        int pixel=image.getPixel(x,y);
        if(pixel==LineageAtlasPalette.OWN)gold++;
        if(Color.alpha(pixel)>0){painted++;assertTrue(x>=5&&x<235);}
      }
    }
    assertTrue(painted>100&&gold>5);
    image.recycle();
  }

  @Test public void chromeTracksSelectionAndRestoresStandardSurface() throws Exception {
    Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
    InterludeChrome tab=InterludeChrome.of(c,InterludeChrome.Role.TAB);
    Bitmap bitmap=Bitmap.createBitmap(150,66,Bitmap.Config.ARGB_8888);
    tab.setBounds(0,0,150,66);
    tab.setState(new int[]{android.R.attr.state_enabled});tab.draw(new Canvas(bitmap));
    int idle=bitmap.getPixel(75,22);
    tab.setState(new int[]{android.R.attr.state_enabled,android.R.attr.state_selected});tab.draw(new Canvas(bitmap));
    assertNotEquals(idle,bitmap.getPixel(75,22));
    InterludeChrome frame=InterludeChrome.of(c,InterludeChrome.Role.FRAME);
    bitmap.eraseColor(Color.TRANSPARENT);frame.setBounds(0,0,150,66);frame.draw(new Canvas(bitmap));
    assertEquals(Color.TRANSPARENT,bitmap.getPixel(75,33));
    assertNotEquals(Color.TRANSPARENT,bitmap.getPixel(1,1));
    bitmap.recycle();
  }

  @Test public void atlasWithFixturePositionsCapturesMapAndCards() throws Exception {
    Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
    c.stopService(new Intent(c,MonitorService.class));
    ScreenTest.grantAccess();
    Store s=new Store(c);
    s.prefs.edit().clear().putBoolean("autoUpdate",false).putBoolean("sounds",false)
        .putBoolean("lineageSounds",false).putBoolean("widgetTrafficOfferedV1",true)
        .putBoolean("mapPointUpdateTime",true).putInt("accountId",1)
        .putString("profileName","Вы").putString(Appearance.KEY,Appearance.LINEAGE)
        .putLong("lat",Double.doubleToLongBits(55.16)).putLong("lon",Double.doubleToLongBits(61.40))
        .putLong("gpsAt",System.currentTimeMillis()).putFloat("accuracy",20).commit();
    Point p=new Point("demo-station","Вокзал",55.152,61.408,false);p.address="Демонстрационная точка";
    s.update(p);s.readings(p.id,java.util.Collections.singletonList(new Store.Reading("econom",180,null,System.currentTimeMillis(),"fixture")));
    long now=System.currentTimeMillis();
    final JSONObject response=new JSONObject().put("user",new JSONObject().put("id",1).put("name","Вы"))
        .put("friends",new JSONArray().put(friend(2,"Дмитрий",55.165,61.407,now))
            .put(friend(3,"Алексей",55.158,61.389,now-90_000)));
    AccountClient.Transport transport=AccountClient.transport;
    try{
      AccountClient.transport=(body,token)->response;
      PresenceClient.cache(s,AccountClient.peers(response));
      try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
        MainActivity[] ref={null};scenario.onActivity(a->ref[0]=a);
        EconomyPatchTest.waitFor(()->ref[0].map!=null);
        scenario.onActivity(a->{
          assertTrue(Appearance.lineage(a));
          assertTrue(a.mapFrame.getForeground() instanceof InterludeChrome);
          assertTrue(((android.widget.ImageView)((android.widget.LinearLayout)a.navigation.getChildAt(0)).getChildAt(0)).getDrawable() instanceof InterludeIcon);
          assertEquals(android.view.View.VISIBLE,a.interludeHud.getVisibility());
          a.map.moveCamera(CameraUpdateFactory.newLatLngZoom(new LatLng(55.16,61.40),13.3));
          a.refreshMarkers();
          assertEquals(2,a.peers.size());
          assertFalse(a.store.prefs.getBoolean("shareLocation",false));
        });
        SystemClock.sleep(1200);ScreenTest.capture("lineage-atlas-map");
        scenario.onActivity(a->a.showFriends());ScreenTest.capture("lineage-atlas-friends");
        scenario.onActivity(a->{a.friendsDialog.dismiss();a.showTab(1);});ScreenTest.capture("lineage-atlas-points");
        scenario.onActivity(a->a.showTab(2));ScreenTest.capture("lineage-interlude-settings");
        scenario.onActivity(a->{a.selectTheme(Appearance.STANDARD);assertNull(a.mapFrame.getForeground());
          assertEquals(android.view.View.GONE,a.interludeHud.getVisibility());});
      }
      AccountClient.worker.submit(()->{}).get(5,java.util.concurrent.TimeUnit.SECONDS);
      InstrumentationRegistry.getInstrumentation().waitForIdleSync();
    }finally{AccountClient.transport=transport;AccountClient.clear(s);}
  }

  private static JSONObject friend(int id,String name,double lat,double lon,long time) throws Exception {
    return new JSONObject().put("id",id).put("name",name).put("lat",lat).put("lon",lon)
        .put("accuracy",20).put("lastSeen",time).put("observedAt",time).put("hasLocation",true);
  }
}
