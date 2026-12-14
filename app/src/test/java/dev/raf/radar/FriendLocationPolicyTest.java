package dev.raf.radar;

import org.junit.Test;
import org.json.JSONObject;
import static org.junit.Assert.*;

public class FriendLocationPolicyTest {
  private static final long NOW=FriendLocationPolicy.WITHDRAWAL_CUTOVER_MS+3*24*60*60_000L;

  @Test public void activeAccountDoesNotMakeAnOldCoordinateLive(){
    assertFalse(FriendLocationPolicy.live(false,NOW,NOW-61_000,NOW));
    assertFalse(FriendLocationPolicy.live(true,NOW,NOW-2_000,NOW));
    assertTrue(FriendLocationPolicy.live(false,NOW,NOW-2_000,NOW));
  }

  @Test public void lastKnownPositionStaysVisibleForConfirmedFriendsButNotOldArchives() throws Exception {
    PresenceClient.Peer old=peer(55,61,NOW-36*60*60_000);
    assertTrue(old.retained());assertTrue(old.mapVisible(NOW));assertFalse(old.liveOnMap(NOW));
    assertTrue(old.positionStatus(NOW).startsWith("Последняя точка: "));
    PresenceClient.Peer archive=peer(55,61,FriendLocationPolicy.WITHDRAWAL_CUTOVER_MS-1);
    assertTrue(archive.retained());assertFalse(archive.mapVisible(NOW));
    assertFalse(FriendLocationPolicy.showLastPosition(false,true,NOW-901_000,NOW));
    assertFalse(peer(94,61,NOW).mapVisible(NOW));
    assertFalse(peer(55,61,NOW+5_001).mapVisible(NOW));
    PresenceClient.Peer empty=new PresenceClient.Peer(new JSONObject().put("id","2").put("private",true).put("hasLocation",true));
    assertFalse(empty.hasLocation);assertTrue(empty.retained());
    PresenceClient.Peer stale=peer(55,61,NOW-70_000);
    assertTrue(stale.mapVisible(NOW));assertFalse(stale.liveOnMap(NOW));
    assertTrue(stale.positionStatus(NOW).startsWith("Последняя точка"));
  }

  @Test public void accuracySurvivesCacheRoundTripAndWithdrawnCoordinatesDoNot() throws Exception {
    PresenceClient.Peer original=peer(55,61,NOW);
    assertEquals(24.0,new PresenceClient.Peer(original.json()).accuracy,0.01);
    JSONObject withdrawn=original.json().put("hasLocation",false);
    PresenceClient.Peer cleared=new PresenceClient.Peer(withdrawn);
    assertFalse(cleared.json().has("lat"));
    assertFalse(cleared.mapVisible(NOW));
    assertTrue(FriendLocationPolicy.clearApplies(7,7));
    assertFalse(FriendLocationPolicy.clearApplies(8,7));
    assertFalse(FriendLocationPolicy.clearApplies(0,0));
  }

  @Test public void publishesOnlyNewFixesAndSavesRequestsWhenStationary(){
    assertTrue(FriendLocationPolicy.shouldSend(-1,500,0,NOW,0,20,20));
    assertFalse(FriendLocationPolicy.shouldSend(1_000,20_000,NOW,NOW,200,30,30));
    assertFalse(FriendLocationPolicy.shouldSend(1_000,10_999,NOW,NOW+1_000,80,30,30));
    assertTrue(FriendLocationPolicy.shouldSend(1_000,11_000,NOW,NOW+1_000,80,30,30));
    assertFalse(FriendLocationPolicy.shouldSend(1_000,25_000,NOW,NOW+1_000,14,30,30));
    assertTrue(FriendLocationPolicy.shouldSend(1_000,31_000,NOW,NOW+1_000,14,30,30));
  }

  private static PresenceClient.Peer peer(double lat,double lon,long time) throws Exception {
    return new PresenceClient.Peer(new JSONObject().put("id","1").put("private",true)
        .put("lat",lat).put("lon",lon).put("accuracy",24).put("observedAt",time).put("lastSeen",NOW));
  }
}
