package dev.raf.radar;

import android.content.Context;
import android.content.Intent;
import android.view.View;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class NavigatorPanelTest {
  @Test public void standardAndLineageShareMonitoringWithoutChangingWidgetPreferences() throws Exception {
    Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
    c.stopService(new Intent(c,MonitorService.class));
    EconomyPatchTest.waitFor(()->!MonitorService.running);
    ScreenTest.grantAccess();
    Store s=new Store(c);
    s.prefs.edit().clear().putBoolean("autoUpdate",false)
        .putBoolean("widgetTrafficOfferedV1",true).putBoolean("sounds",false)
        .putBoolean("navigatorMapTrial",false).putBoolean("pipEnabled",true)
        .putBoolean("timedPolling67",true).putLong("fareRateUntil",System.currentTimeMillis()+300_000)
        .putBoolean("lineageSounds",false).putBoolean("widgetUpdateTime",true)
        .putInt("scale",91).putInt("textScale",105)
        .putString("profileName","Демо").putLong("lat",Double.doubleToLongBits(55.16))
        .putLong("lon",Double.doubleToLongBits(61.40)).commit();
    JSONObject response=new JSONObject().put("user",new JSONObject().put("id",1).put("name","Демо"))
        .put("session","a".repeat(64)).put("friends",new JSONArray()).put("incoming",new JSONArray());
    AccountClient.Transport transport=AccountClient.transport;
    try {
      AccountClient.save(s,response);
      AccountClient.transport=(body,token)->response;
      try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)) {
        MainActivity[] ref={null};
        org.maplibre.android.maps.MapView[] originalMap={null};
        scenario.onActivity(a->{
          ref[0]=a;originalMap[0]=a.mapView;
          assertEquals(View.VISIBLE,a.navigatorBar.getVisibility());
          assertEquals(View.GONE,a.mapTitle.getVisibility());
          assertEquals("Запустить",a.navigatorAction.getText().toString());
          assertFalse(MonitorService.running);
          a.showTab(2);
          assertFalse(SettingsPolishTest.contains(a.settingsContents(),"Чёрный навигатор (проба)"));
          a.showTab(0);
        });
        EconomyPatchTest.waitFor(()->ref[0].map!=null);
        scenario.onActivity(a->{
          a.selectTheme(Appearance.LINEAGE);
          assertEquals(View.VISIBLE,a.navigatorBar.getVisibility());
          assertEquals(View.GONE,a.lineageLogo.getVisibility());assertEquals(View.GONE,a.mapTitle.getVisibility());
          assertFalse(a.lineageLogo.isClickable());
          assertTrue(a.navigatorAction.getBackground() instanceof Appearance.MetalFrame);
          assertEquals("Запустить",a.navigatorAction.getText().toString());
          assertTrue(a.navigatorAction.performClick());
        });
        EconomyPatchTest.waitFor(()->MonitorService.running);
        scenario.onActivity(a->{
          a.refreshCards();
          assertEquals("Стоп",a.navigatorAction.getText().toString());
          if(FareConnection.online(a))assertTrue(a.navigatorDetail.getText().toString().startsWith("Пауза запросов"));
          a.selectTheme(Appearance.STANDARD);
          assertTrue(MonitorService.running);
          assertSame(originalMap[0],a.mapView);
          assertEquals(View.VISIBLE,a.navigatorBar.getVisibility());
          assertEquals(View.GONE,a.mapTitle.getVisibility());
          assertFalse(a.navigatorAction.getBackground() instanceof Appearance.MetalFrame);
          assertEquals(91,a.store.prefs.getInt("scale",0));assertEquals(105,a.store.prefs.getInt("textScale",0));
          assertTrue(a.store.prefs.getBoolean("widgetUpdateTime",false));
          assertTrue(a.navigatorAction.performClick());
        });
        EconomyPatchTest.waitFor(()->!MonitorService.running);
        scenario.onActivity(a->{
          a.refreshCards();
          assertEquals("Запустить",a.navigatorAction.getText().toString());
        });
      }
      AccountClient.worker.submit(()->{}).get(5,java.util.concurrent.TimeUnit.SECONDS);
    } finally {c.stopService(new Intent(c,MonitorService.class));AccountClient.transport=transport;s.prefs.edit().clear().commit();}
  }
}
