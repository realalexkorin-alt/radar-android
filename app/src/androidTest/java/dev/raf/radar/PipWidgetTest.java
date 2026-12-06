package dev.raf.radar;
import android.content.*;import android.os.SystemClock;import android.widget.*;import androidx.test.core.app.ActivityScenario;import androidx.test.platform.app.InstrumentationRegistry;import org.junit.*;import static org.junit.Assert.*;import java.util.*;
public class PipWidgetTest {
 Context c;Store store;
 @Before public void setup(){c=InstrumentationRegistry.getInstrumentation().getTargetContext();ScreenTest.grantAccess();store=new Store(c);store.prefs.edit().clear().putBoolean("economyOnlyV1",true).putBoolean("overlay",true).putBoolean("sounds",false).commit();store.readings("me",Collections.singletonList(new Store.Reading("econom",180,null,System.currentTimeMillis()-60000,"fixture")));MonitorService.running=true;}
 @After public void cleanup(){MonitorService.running=false;PipActivity.active=false;}
 void waitPip(ActivityScenario<PipActivity> a){long end=SystemClock.elapsedRealtime()+7000;boolean[] ok={false};while(SystemClock.elapsedRealtime()<end){a.onActivity(x->ok[0]=x.isInPictureInPictureMode());if(ok[0])return;SystemClock.sleep(100);}fail("PiP was not entered");}
 @Test public void pipSurvivesOverlayBlockingScreenAndRestoresClassicWindow()throws Exception{
  assertTrue(PipActivity.supported(c));Overlay[] overlay={null};InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{overlay[0]=new Overlay(c,store);overlay[0].refresh();});
  try(ActivityScenario<PipActivity> a=ActivityScenario.launch(new Intent(c,PipActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))){
   a.onActivity(x->{android.view.ViewGroup root=(android.view.ViewGroup)((android.view.ViewGroup)x.findViewById(android.R.id.content)).getChildAt(0);LinearLayout controls=(LinearLayout)root.getChildAt(1);((Button)controls.getChildAt(1)).performClick();});waitPip(a);assertTrue(PipActivity.active);
   InstrumentationRegistry.getInstrumentation().runOnMainSync(()->overlay[0].refresh());assertNull(WidgetAgeTest.root(overlay[0]));
   try(ActivityScenario<PipBlockerActivity> blocker=ActivityScenario.launch(new Intent(c,PipBlockerActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))){
    SystemClock.sleep(600);a.onActivity(x->{assertTrue(x.isInPictureInPictureMode());assertTrue(x.findViewById(android.R.id.content).getContentDescription()==null);});
    ScreenTest.capture("pip-above-overlay-blocker");
    for(String theme:new String[]{Appearance.STANDARD,Appearance.LINEAGE}){store.prefs.edit().putString(Appearance.KEY,theme).commit();a.onActivity(x->x.getWindow().getDecorView().invalidate());}
   }
  }finally{InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{overlay[0].refresh();assertNotNull(WidgetAgeTest.root(overlay[0]));overlay[0].close();});}
  assertFalse(PipActivity.active);
 }
 @Test public void stoppingMonitorClosesPipScreen(){try(ActivityScenario<PipActivity> a=ActivityScenario.launch(new Intent(c,PipActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))){MonitorService.running=false;c.sendBroadcast(new Intent("dev.raf.radar.REFRESH").setPackage(c.getPackageName()));long end=SystemClock.elapsedRealtime()+5000;while(a.getState()!=androidx.lifecycle.Lifecycle.State.DESTROYED&&SystemClock.elapsedRealtime()<end)SystemClock.sleep(100);assertEquals(androidx.lifecycle.Lifecycle.State.DESTROYED,a.getState());}}
}
