package dev.raf.radar;

import android.content.*;
import android.os.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.security.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/** Serialized presence writes ensure a withdrawal follows any in-flight publication. */
final class PresenceClient {
  static final String LEGACY="https://radar-presence.vercel.app/api/presence";
  static final String ENDPOINT="https://radar-presence.vercel.app/api/members";
  private static final ScheduledExecutorService worker=Executors.newSingleThreadScheduledExecutor();
  static final String CLEAR_OWNER="friendPositionClearOwner";
  private static ScheduledFuture<?> publishing;
  private static volatile boolean screenVisible,mapVisible;
  private static boolean syncing,accountPublishing;
  private static long nextDirectorySync,nextClearAttempt;
  private static int activeOwner,attemptGeneration;
  private static long lastAttempt=-1;
  private static LocationState.Fix lastSent;

  static synchronized void start(Context c){
    if(publishing!=null)return;
    Context app=c.getApplicationContext();
    publishing=worker.scheduleWithFixedDelay(()->{
      try{publish(app);syncDirectory(app);}
      catch(RuntimeException e){Diagnostics.error("presence","cycle_failed",e,0,-1,-1,null);}
    },0,5,TimeUnit.SECONDS);
  }
  private static void syncDirectory(Context c){
    Store s=new Store(c);
    int owner=s.prefs.getInt("accountId",0);
    long now=SystemClock.elapsedRealtime();
    if(owner<=0||syncing||now<nextDirectorySync||!FareConnection.online(c))return;
    syncing=true;nextDirectorySync=now+(mapVisible?FriendLocationPolicy.MAP_POLL_MS:FriendLocationPolicy.BACKGROUND_POLL_MS);
    directory(c,result->worker.execute(()->{
      syncing=false;
      if(result!=null&&new Store(c).prefs.getInt("accountId",0)==owner)
        c.sendBroadcast(new Intent("dev.raf.radar.PEERS").setPackage(c.getPackageName()));
    }));
  }
  static void mapVisible(Context c,boolean visible){
    if(mapVisible==visible)return;
    mapVisible=visible;
    if(visible){Context app=c.getApplicationContext();worker.execute(()->{nextDirectorySync=0;syncDirectory(app);});}
  }
  static void screen(Context c,boolean visible){screenVisible=visible;if(visible)start(c);else{mapVisible(c,false);if(!MonitorService.running)stop(c);}}
  static synchronized void stop(Context c){
    if(screenVisible)return;
    if(publishing!=null){publishing.cancel(false);publishing=null;}
    if(new Store(c).prefs.getBoolean("shareLocation",false))offline(c);
  }

  static void sharingChanged(Context c){
    Context app=c.getApplicationContext();
    Store s=new Store(app);int owner=s.prefs.getInt("accountId",0);
    if(!s.prefs.getBoolean("shareLocation",false)&&owner>0){
      s.prefs.edit().putInt(CLEAR_OWNER,owner).apply();
    }
    worker.execute(()->{lastSent=null;lastAttempt=-1;nextClearAttempt=0;publish(app);});
  }

  private static void publish(Context c){
    Store s=new Store(c);int owner=s.prefs.getInt("accountId",0);
    if(owner!=activeOwner){
      activeOwner=owner;attemptGeneration++;accountPublishing=false;
      lastSent=null;lastAttempt=-1;nextClearAttempt=0;nextDirectorySync=0;
    }
    if(owner<=0||accountPublishing||!FareConnection.online(c))return;
    long now=SystemClock.elapsedRealtime();
    if(FriendLocationPolicy.clearApplies(owner,s.prefs.getInt(CLEAR_OWNER,0))){
      if(now<nextClearAttempt)return;
      nextClearAttempt=now+FriendLocationPolicy.BACKGROUND_POLL_MS;
      accountPublishing=true;int generation=attemptGeneration;
      AccountClient.call(c,AccountClient.action("clear-position"),(data,error)->worker.execute(()->{
        if(generation!=attemptGeneration)return;
        accountPublishing=false;
        Store current=new Store(c);
        if(error==null&&current.prefs.getInt("accountId",0)==owner&&current.prefs.getInt(CLEAR_OWNER,0)==owner){
          current.prefs.edit().remove(CLEAR_OWNER).apply();
          if(current.prefs.getBoolean("shareLocation",false))publish(c);
        }
      }));
      return;
    }
    if((!MonitorService.running&&!screenVisible)||!s.prefs.getBoolean("shareLocation",false)||!Access.location(c))return;
    if(s.prefs.getString("profileName","").isEmpty())return;
    LocationState.Fix fix=LocationState.snapshot(s);
    if(!FriendLocationPolicy.valid(fix.lat,fix.lon)||!FriendLocationPolicy.recent(fix.time,System.currentTimeMillis(),120_000))return;
    float[] distance={0};
    if(lastSent!=null)android.location.Location.distanceBetween(lastSent.lat,lastSent.lon,fix.lat,fix.lon,distance);
    if(!FriendLocationPolicy.shouldSend(lastAttempt,now,lastSent==null?0:lastSent.time,fix.time,distance[0],
        lastSent==null?0:lastSent.accuracy,fix.accuracy))return;
    try{
      JSONObject body=AccountClient.action("position").put("lat",fix.lat).put("lon",fix.lon)
          .put("accuracy",fix.accuracy).put("observedAt",fix.time);
      accountPublishing=true;lastAttempt=now;int generation=attemptGeneration;
      AccountClient.call(c,body,(data,error)->worker.execute(()->{
        if(generation!=attemptGeneration)return;
        accountPublishing=false;
        if(error==null)lastSent=fix;
      }));
    }catch(JSONException e){Diagnostics.error("presence","sync_failed",e,0,-1,-1,null);}
  }
  static void profileChanged(Context c){
    Context app=c.getApplicationContext();worker.execute(()->{Store s=new Store(app);try{request("POST",ENDPOINT,new JSONObject().put("revision",revision(s)).put("name",s.prefs.getString("profileName","")),token(s));}catch(Exception ignored){}});
  }
  private static void offline(Context c){
    Store s=new Store(c);
    if(AccountClient.active(s)){
      if(!FriendLocationPolicy.clearApplies(s.prefs.getInt("accountId",0),s.prefs.getInt(CLEAR_OWNER,0)))
        AccountClient.call(c,AccountClient.action("offline"),(data,error)->{});
      return;
    }
    Context app=c.getApplicationContext();worker.execute(()->{Store local=new Store(app);String secret=local.prefs.getString("presenceToken",null);if(secret==null)return;
      try{request("POST",ENDPOINT,new JSONObject().put("revision",revision(local)).put("offline",true),secret);}catch(Exception ignored){}
    });
  }
  static void directory(Context c,Result callback){if(AccountClient.active(new Store(c))){AccountClient.refresh(c,callback);return;}callback.ready(Collections.emptyList());}
  private static long revision(Store s){
    long revision=Math.max(System.currentTimeMillis(),s.prefs.getLong("presenceRevision",0)+1);
    s.prefs.edit().putLong("presenceRevision",revision).commit();return revision;
  }
  private static synchronized String token(Store s){
    String token=s.prefs.getString("presenceToken",null);if(token!=null)return token;
    byte[] bytes=new byte[32];new SecureRandom().nextBytes(bytes);StringBuilder out=new StringBuilder();
    for(byte b:bytes)out.append(String.format(Locale.US,"%02x",b&255));token=out.toString();
    s.prefs.edit().putString("presenceToken",token).commit();return token;
  }
  static String ownId(Store s){
    if(AccountClient.active(s))return String.valueOf(s.prefs.getInt("accountId",0));
    String token=token(s);
    try{StringBuilder result=new StringBuilder();for(byte b:MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)))result.append(String.format(Locale.US,"%02x",b&255));return result.toString();}
    catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}
  }
  static final class Peer {
    final String id,name;
    final double lat,lon,accuracy;
    final long observedAt,lastSeen;
    final boolean offline,hasLocation,privateAccount;
    Peer(JSONObject p)throws JSONException{
      id=p.getString("id");
      lat=p.optDouble("lat",Double.NaN);lon=p.optDouble("lon",Double.NaN);
      observedAt=p.optLong("observedAt",0);
      hasLocation=p.optBoolean("hasLocation",p.has("lat")&&p.has("lon"))&&FriendLocationPolicy.valid(lat,lon)&&observedAt>0;
      accuracy=p.optDouble("accuracy",Double.NaN);
      privateAccount=p.optBoolean("private",false);
      name=p.optString("name","Пользователь "+id.substring(0,Math.min(6,id.length())));
      lastSeen=p.optLong("lastSeen",observedAt);offline=p.optBoolean("offline",false);
    }
    boolean fresh(){return !offline&&FriendLocationPolicy.recent(lastSeen,System.currentTimeMillis(),120_000);}
    boolean retained(){return privateAccount||FriendLocationPolicy.recent(lastSeen,System.currentTimeMillis(),7L*86400000);}
    boolean mapVisible(long now){return FriendLocationPolicy.showLastPosition(privateAccount,hasLocation,observedAt,now);}
    boolean liveOnMap(long now){return hasLocation&&FriendLocationPolicy.live(offline,lastSeen,observedAt,now);}
    String locationAge(){return ReadingAge.label(observedAt,System.currentTimeMillis());}
    private static final DateTimeFormatter POINT_DATE = DateTimeFormatter.ofPattern("dd.MM HH:mm",Locale.ROOT);
    private static final DateTimeFormatter POINT_DATE_WITH_YEAR = DateTimeFormatter.ofPattern("dd.MM.yy HH:mm",Locale.ROOT);
    String positionStatus(long now){
      if(!hasLocation)return "Нет геопозиции";
      if(!mapVisible(now))return "Координаты устарели";
      if(liveOnMap(now)){
        long seconds=Math.max(0,(now-observedAt)/1000);
        String age=seconds<60?seconds+" с":(seconds/60)+" мин";
        return "GPS "+age+" назад";
      }
      ZoneId zone=ZoneId.systemDefault();
      ZonedDateTime observed=Instant.ofEpochMilli(observedAt).atZone(zone);
      int currentYear=Instant.ofEpochMilli(now).atZone(zone).getYear();
      return "Последняя точка: "+(observed.getYear()==currentYear?POINT_DATE:POINT_DATE_WITH_YEAR).format(observed);
    }
    JSONObject json()throws JSONException{
      JSONObject out=new JSONObject().put("id",id).put("name",name).put("lastSeen",lastSeen).put("offline",offline).put("hasLocation",hasLocation).put("private",privateAccount);
      if(hasLocation){out.put("lat",lat).put("lon",lon).put("observedAt",observedAt);if(Double.isFinite(accuracy))out.put("accuracy",accuracy);}
      return out;
    }
    String status(){if(fresh())return "В сети";long age=Math.max(0,(System.currentTimeMillis()-lastSeen)/1000);String unit="с";if(age>=86400){age/=86400;unit="д";}else if(age>=3600){age/=3600;unit="ч";}else if(age>=60){age/=60;unit="м";}return "Был в сети "+age+" "+unit+" назад";}
  }
  static void cache(Store s,List<Peer> peers){
    JSONArray array=new JSONArray();for(Peer p:peers)try{array.put(p.json());}catch(JSONException ignored){}
    s.prefs.edit().putString("peerCache",array.toString()).apply();
  }
  static List<Peer> cached(Store s){
    List<Peer> peers=new ArrayList<>();try{JSONArray array=new JSONArray(s.prefs.getString("peerCache","[]"));
      for(int i=0;i<Math.min(200,array.length());i++)try{Peer p=new Peer(array.getJSONObject(i));if(p.retained())peers.add(p);}catch(JSONException ignored){}
    }catch(JSONException ignored){}return peers;
  }
  interface Result{void ready(List<Peer> peers);}
  static String request(String method,String url,JSONObject body,String secret)throws Exception{
    long started=SystemClock.elapsedRealtime();HttpURLConnection connection=(HttpURLConnection)new URL(url).openConnection();
    connection.setConnectTimeout(15000);connection.setReadTimeout(25000);connection.setInstanceFollowRedirects(false);connection.setRequestMethod(method);
    try{
      if(secret!=null)connection.setRequestProperty("Authorization","Bearer "+secret);
      if(body!=null){connection.setRequestProperty("Content-Type","application/json");connection.setDoOutput(true);
        try(OutputStream output=connection.getOutputStream()){output.write(body.toString().getBytes(StandardCharsets.UTF_8));}}
      int status=connection.getResponseCode();Diagnostics.record("presence","http_response",status==200?"info":"error",null,status,SystemClock.elapsedRealtime()-started,-1,null);if(status!=200)throw new IOException("Presence HTTP "+status);
      try(InputStream input=connection.getInputStream();ByteArrayOutputStream output=new ByteArrayOutputStream()){
        byte[] buffer=new byte[4096];int n,total=0;while((n=input.read(buffer))!=-1){total+=n;if(total>128000)throw new IOException("Response too large");output.write(buffer,0,n);}return output.toString("UTF-8");
      }
    }catch(Exception e){Diagnostics.detail("presence","transport_failed","kind",Diagnostics.cause(e),"rttMs",SystemClock.elapsedRealtime()-started);throw e;}finally{connection.disconnect();}
  }
}

