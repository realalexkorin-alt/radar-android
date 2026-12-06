package dev.raf.radar;
import android.content.*;import android.os.SystemClock;import androidx.test.core.app.ActivityScenario;import androidx.test.platform.app.InstrumentationRegistry;import org.junit.*;import static org.junit.Assert.*;import java.util.*;
public class PipWidgetTest {
 Context c;Store store;
 @Before public void setup(){c=InstrumentationRegistry.getInstrumentation().getTargetContext();ScreenTest.grantAccess();store=new Store(c);store.prefs.edit().clear().putBoolean("economyOnlyV1",true).putBoolean("pipEnabled",true).putBoolean("autoUpdate",false).putInt("accountId",1).putString("profileName","Fixture").putBoolean("sounds",false).commit();store.readings("me",Collections.singletonList(new Store.Reading("econom",180,null,System.currentTimeMillis()-60000,"fixture")));MonitorService.running=true;}
 @After public void cleanup(){MonitorService.running=false;PipActivity.active=false;}
 void waitPip(ActivityScenario<MainActivity> a){long end=SystemClock.elapsedRealtime()+7000;boolean[] ok={false};while(SystemClock.elapsedRealtime()<end){a.onActivity(x->ok[0]=x.isInPictureInPictureMode());if(ok[0]&&PipActivity.active)return;SystemClock.sleep(100);}fail("Automatic PiP was not entered");}
 @Test public void automaticallyEntersAndSurvivesOverlayBlockingScreen()throws Exception{
  assertTrue(PipActivity.supported(c));
  try(ActivityScenario<MainActivity> a=ActivityScenario.launch(MainActivity.class)){
   a.onActivity(x->{x.showTab(2);x.rebuildSettings();assertEquals(3,x.navigation.getChildCount());assertTrue(x.pipToggle.isChecked());assertFalse(x.overlayToggle.isChecked());x.overlayToggle.performClick();assertTrue(store.prefs.getBoolean("overlay",false));assertFalse(store.prefs.getBoolean("pipEnabled",true));x.pipToggle.performClick();assertTrue(store.prefs.getBoolean("pipEnabled",false));assertFalse(store.prefs.getBoolean("overlay",true));assertFalse(contains(x.settingsPanel,"Диагностика"));assertFalse(contains(x.settingsPanel,"Прогнозирование"));assertFalse(contains(x.settingsPanel,"Статистика (экспериментальная)"));});
   ScreenTest.capture("widget-mode-settings");
   ScreenTest.shell("input keyevent KEYCODE_HOME");waitPip(a);
   long resizeEnd=SystemClock.elapsedRealtime()+5000;boolean[] compact={false};while(SystemClock.elapsedRealtime()<resizeEnd){a.onActivity(x->{int w=x.getWindow().getDecorView().getWidth(),h=x.getWindow().getDecorView().getHeight();compact[0]=w>0&&h>0&&w<=x.dp(120)&&h<=x.dp(120)&&Math.abs(w-h)<=2;});if(compact[0])break;SystemClock.sleep(100);}assertTrue("Fresh PiP must enter as a small square",compact[0]);
   a.onActivity(x->{assertEquals(android.view.View.GONE,x.root.getVisibility());assertNotNull(x.pipFace);assertEquals(0,store.prefs.getLong("viewingUntil",0));});
   try(ActivityScenario<PipBlockerActivity> blocker=ActivityScenario.launch(new Intent(c,PipBlockerActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))){
    for(String theme:new String[]{Appearance.STANDARD,Appearance.LINEAGE}){store.prefs.edit().putString(Appearance.KEY,theme).commit();a.onActivity(x->{assertTrue(x.isInPictureInPictureMode());x.pipFace.invalidate();});SystemClock.sleep(400);ScreenTest.capture("pip-compact-"+theme);}
   }
  }
 }
 static boolean contains(android.view.View v,String label){if(v instanceof android.widget.TextView&&label.contentEquals(((android.widget.TextView)v).getText()))return true;if(v instanceof android.view.ViewGroup){android.view.ViewGroup g=(android.view.ViewGroup)v;for(int i=0;i<g.getChildCount();i++)if(contains(g.getChildAt(i),label))return true;}return false;}
 @Test public void stoppingMonitorClosesAutomaticPip()throws Exception{try(ActivityScenario<MainActivity> a=ActivityScenario.launch(MainActivity.class)){ScreenTest.shell("input keyevent KEYCODE_HOME");waitPip(a);MonitorService.running=false;long end=SystemClock.elapsedRealtime()+5000;while(a.getState()!=androidx.lifecycle.Lifecycle.State.DESTROYED&&SystemClock.elapsedRealtime()<end)SystemClock.sleep(100);assertEquals(androidx.lifecycle.Lifecycle.State.DESTROYED,a.getState());}}
}
