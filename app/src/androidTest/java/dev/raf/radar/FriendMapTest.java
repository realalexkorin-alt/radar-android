package dev.raf.radar;

import android.content.Context;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class FriendMapTest {
  @Test public void friendListDistinguishesLiveOldAndMissingPositions() throws Exception {
    ScreenTest.grantAccess();
    Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
    Store store=new Store(context);
    store.prefs.edit().clear().putInt("accountId",1).putString("profileName","Я")
        .putBoolean("widgetTrafficOfferedV1",true).putBoolean("autoUpdate",false)
        .putBoolean("sounds",false).commit();
    AccountClient.Transport original=AccountClient.transport;
    try{
      long now=System.currentTimeMillis();
      JSONObject state=new JSONObject().put("user",new JSONObject().put("id",1).put("name","Я"))
          .put("friends",new JSONArray().put(friend(2,"Рядом",now,now))
              .put(friend(3,"Точка офлайн",now,now-90_000).put("offline",true))
              .put(new JSONObject().put("id",4).put("name","Без GPS").put("lastSeen",now).put("hasLocation",false)));
      AccountClient.transport=(body,token)->state;
      PresenceClient.cache(store,AccountClient.peers(state));
      try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
        scenario.onActivity(a->{
          a.showFriends();
          assertTrue(hasDescription(a.friendsRows,"Рядом, В сети · GPS"));
          assertTrue(hasDescription(a.friendsRows,"Точка офлайн, Был в сети"));
          PresenceClient.Peer offline=a.friends.stream().filter(p->p.id.equals("3")).findFirst().orElseThrow(AssertionError::new);
          assertTrue(offline.mapVisible(now+4*60*60_000L));assertFalse(offline.liveOnMap(now));
          assertTrue(offline.positionStatus(now).startsWith("Последняя точка: "));
          assertTrue(hasDescription(a.friendsRows,"Без GPS, В сети · Нет геопозиции"));
          a.friendsDialog.dismiss();
        });
      }
      // Drain the fixture's queued account requests before restoring the real transport.
      AccountClient.worker.submit(()->{}).get(5,java.util.concurrent.TimeUnit.SECONDS);
      InstrumentationRegistry.getInstrumentation().waitForIdleSync();
    } finally {AccountClient.transport=original;store.prefs.edit().clear().commit();}
  }

  private static JSONObject friend(int id,String name,long seen,long time)throws Exception{
    return new JSONObject().put("id",id).put("name",name).put("lat",55.16).put("lon",61.40)
        .put("accuracy",20).put("lastSeen",seen).put("observedAt",time).put("hasLocation",true);
  }

  private static boolean hasDescription(android.view.ViewGroup view,String expected) {
    for(int i=0;i<view.getChildCount();i++){
      CharSequence description=view.getChildAt(i).getContentDescription();
      if(description!=null&&description.toString().startsWith(expected))return true;
    }
    return false;
  }
}
