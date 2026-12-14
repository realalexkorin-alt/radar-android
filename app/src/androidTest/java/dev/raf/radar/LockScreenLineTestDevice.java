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
  private static Notification notification(Context c,int id) {
    for(StatusBarNotification posted:c.getSystemService(NotificationManager.class).getActiveNotifications())
      if(posted.getId()==id)return posted.getNotification();
    return null;
  }

  private static Notification monitor(Context c){return notification(c,MonitorService.MONITOR_NOTIFICATION_ID);}
  private static Notification lockScreen(Context c){return notification(c,MonitorService.LOCK_SCREEN_NOTIFICATION_ID);}

  private static void toggleLockScreen(MainActivity a,Store s,boolean enabled) {
    View toggle=EconomyPatchTest.find(a.settingsPanel,LockScreenLine.SETTING);
    assertTrue(toggle instanceof RadarUi.Toggle);
    // CompoundButton changes its value even when performClick returns false (no OnClickListener).
    toggle.performClick();
    assertEquals(enabled,((RadarUi.Toggle)toggle).isChecked());
    assertEquals(enabled,s.prefs.getBoolean(LockScreenLine.ENABLED,false));
  }

  @Test public void settingPostsSeparatePublicNotificationAndStoppingRemovesBoth() throws Exception {
    Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
    Intent service=new Intent(c,MonitorService.class);
    c.stopService(service);
    EconomyPatchTest.waitFor(()->!MonitorService.running&&monitor(c)==null&&lockScreen(c)==null);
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
        a.monitorToggle.performClick();
      });
      EconomyPatchTest.waitFor(()->MonitorService.running&&monitor(c)!=null&&lockScreen(c)==null);
      scenario.onActivity(a->{
        toggleLockScreen(a,s,true);
        assertFalse(s.prefs.getBoolean("overlay",false));
        assertFalse(s.prefs.getBoolean("pipEnabled",false));
        assertFalse(s.prefs.getBoolean(TrafficBadge.ENABLED,false));
      });
      EconomyPatchTest.waitFor(()->lockScreen(c)!=null);
      Notification n=lockScreen(c);
      assertNotNull(n);
      assertEquals(Notification.VISIBILITY_PUBLIC,n.visibility);
      assertEquals(0,n.flags&(Notification.FLAG_ONGOING_EVENT|Notification.FLAG_FOREGROUND_SERVICE));
      assertEquals(Notification.VISIBILITY_PRIVATE,monitor(c).visibility);
      android.app.NotificationChannel channel=c.getSystemService(NotificationManager.class).getNotificationChannel(n.getChannelId());
      assertEquals(NotificationManager.IMPORTANCE_DEFAULT,channel.getImportance());
      assertNull(channel.getSound());
      assertFalse(channel.shouldVibrate());
      assertTrue(n.extras.getCharSequence(Notification.EXTRA_TITLE).toString().startsWith("Надбавка — · Пробки "));
      int monitorCount=0;
      for(StatusBarNotification posted:c.getSystemService(NotificationManager.class).getActiveNotifications())
        if(n.getChannelId().equals(posted.getNotification().getChannelId()))monitorCount++;
      assertEquals(1,monitorCount);
      scenario.onActivity(a->toggleLockScreen(a,s,false));
      EconomyPatchTest.waitFor(()->lockScreen(c)==null&&monitor(c)!=null);
      assertFalse(monitor(c).extras.getCharSequence(Notification.EXTRA_TITLE).toString().startsWith("Надбавка —"));
      scenario.onActivity(a->toggleLockScreen(a,s,true));
      EconomyPatchTest.waitFor(()->lockScreen(c)!=null);
      scenario.onActivity(MainActivity::stopMonitor);
      EconomyPatchTest.waitFor(()->!MonitorService.running&&monitor(c)==null&&lockScreen(c)==null);
    } finally {
      c.stopService(service);
      s.prefs.edit().clear().commit();
    }
  }
}
