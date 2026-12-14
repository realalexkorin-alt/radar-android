package dev.raf.radar;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.service.notification.StatusBarNotification;
import android.view.View;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;

public class LockScreenLineTestDevice {
  private static Notification monitor(Context c) {
    for(StatusBarNotification posted:c.getSystemService(NotificationManager.class).getActiveNotifications())
      if(posted.getId()==MonitorService.MONITOR_NOTIFICATION_ID)return posted.getNotification();
    return null;
  }

  private static boolean visibility(Context c,int value) {
    Notification n=monitor(c);
    return n!=null&&n.visibility==value;
  }

  @Test public void settingUpdatesOneOngoingNotificationAndStoppingRemovesIt() throws Exception {
    Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
    Intent service=new Intent(c,MonitorService.class);
    c.stopService(service);
    EconomyPatchTest.waitFor(()->!MonitorService.running&&monitor(c)==null);
    ScreenTest.grantAccess();
    Store s=new Store(c);
    s.prefs.edit().clear().putBoolean("autoUpdate",false)
        .putBoolean(TrafficBadge.OFFERED,true).putBoolean("sounds",false)
        .putBoolean("timedPolling67",true).putLong("fareRateUntil",System.currentTimeMillis()+300_000).commit();
    try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)) {
      scenario.onActivity(a->{
        a.showTab(2);
        View display=EconomyPatchTest.find(a.settingsPanel,LockScreenLine.SETTING);
        assertTrue(display instanceof RadarUi.Toggle);
        assertFalse(((RadarUi.Toggle)display).isChecked());
        assertTrue(a.monitorToggle.performClick());
      });
      EconomyPatchTest.waitFor(()->MonitorService.running&&visibility(c,Notification.VISIBILITY_PRIVATE));
      scenario.onActivity(a->{
        View display=EconomyPatchTest.find(a.settingsPanel,LockScreenLine.SETTING);
        assertTrue(display.performClick());
        assertFalse(s.prefs.getBoolean("overlay",false));
        assertFalse(s.prefs.getBoolean("pipEnabled",false));
        assertFalse(s.prefs.getBoolean(TrafficBadge.ENABLED,false));
      });
      EconomyPatchTest.waitFor(()->visibility(c,Notification.VISIBILITY_PUBLIC));
      Notification n=monitor(c);
      assertNotNull(n);
      assertTrue((n.flags&Notification.FLAG_ONGOING_EVENT)!=0);
      assertTrue(n.extras.getCharSequence(Notification.EXTRA_TITLE).toString().startsWith("Надбавка — · Пробки "));
      assertEquals(1,c.getSystemService(NotificationManager.class).getActiveNotifications().length);
      scenario.onActivity(a->assertTrue(EconomyPatchTest.find(a.settingsPanel,LockScreenLine.SETTING).performClick()));
      EconomyPatchTest.waitFor(()->visibility(c,Notification.VISIBILITY_PRIVATE));
      assertFalse(monitor(c).extras.getCharSequence(Notification.EXTRA_TITLE).toString().startsWith("Надбавка —"));
      scenario.onActivity(a->assertTrue(EconomyPatchTest.find(a.settingsPanel,LockScreenLine.SETTING).performClick()));
      EconomyPatchTest.waitFor(()->visibility(c,Notification.VISIBILITY_PUBLIC));
      scenario.onActivity(MainActivity::stopMonitor);
      EconomyPatchTest.waitFor(()->!MonitorService.running&&monitor(c)==null);
    } finally {
      c.stopService(service);
      s.prefs.edit().clear().commit();
    }
  }
}
