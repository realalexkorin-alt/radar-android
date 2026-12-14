package dev.raf.radar;

import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.view.View;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class NavigatorPanelTest {
  @Test public void optedInMapShowsControlAndLeavesOtherModesIntact() throws Exception {
    Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
    c.stopService(new Intent(c,MonitorService.class));
    ScreenTest.grantAccess();
    Store s=new Store(c);
    s.prefs.edit().clear().putBoolean("autoUpdate",false)
        .putBoolean("widgetTrafficOfferedV1",true).putBoolean("sounds",false)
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
        scenario.onActivity(a->{
          ref[0]=a;
          assertFalse(a.navigatorEnabled());assertEquals(View.GONE,a.navigatorBar.getVisibility());
          a.showTab(2);
          View control=a.settingsPanel.findViewWithTag("navigator-trial-toggle");
          assertNotNull(control);control.performClick();a.showTab(0);
          assertEquals(View.VISIBLE,a.navigatorBar.getVisibility());
          assertEquals(View.GONE,a.mapTitle.getVisibility());
          assertEquals("Запустить",a.navigatorAction.getText().toString());
          assertFalse(MonitorService.running);
        });
        EconomyPatchTest.waitFor(()->ref[0].map!=null);
        SystemClock.sleep(900);
        ScreenTest.capture("sense-navigator-stopped");
        scenario.onActivity(a->{
          a.selectTheme(Appearance.LINEAGE);
          assertEquals(View.GONE,a.navigatorBar.getVisibility());
          assertEquals(View.VISIBLE,a.lineageLogo.getVisibility());
          a.selectTheme(Appearance.STANDARD);
          assertEquals(View.VISIBLE,a.navigatorBar.getVisibility());
          assertEquals(91,a.store.prefs.getInt("scale",0));assertEquals(105,a.store.prefs.getInt("textScale",0));
          assertTrue(a.store.prefs.getBoolean("widgetUpdateTime",false));
          assertFalse(MonitorService.running);
        });
      }
      AccountClient.worker.submit(()->{}).get(5,java.util.concurrent.TimeUnit.SECONDS);
    } finally {AccountClient.transport=transport;s.prefs.edit().clear().commit();}
  }
}
