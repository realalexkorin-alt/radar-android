package dev.raf.radar;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.location.*;
import android.os.*;
import java.util.*;
import java.util.concurrent.*;

public final class MonitorService extends Service implements LocationListener {
  public static volatile boolean running = false;
  private Store store;
  private ScheduledExecutorService queue;
  private LocationManager locations;
  private Overlay overlay;
  private TrafficSource traffic;
  static final int MONITOR_NOTIFICATION_ID=1;
  static final int LOCK_SCREEN_NOTIFICATION_ID=2;
  static final String LOCK_SCREEN_CHANNEL="monitor_lock_screen";
  private static final String MONITOR_CHANNEL="monitor";
  private NotificationManager notifications;
  private String lastLockScreenLine;
  private final Runnable lockScreenRefresh=this::refreshLockScreenNotification;
  private void syncTraffic() {
    if (store == null || !running || stopping) return;
    boolean needed=LockScreenLine.needsTraffic(store.prefs.getBoolean(LockScreenLine.ENABLED,false),
        store.prefs.getBoolean(TrafficBadge.ENABLED,false),store.prefs.getBoolean("overlay",false),
        store.prefs.getBoolean("pipEnabled",false));
    if (needed && traffic == null) traffic = new TrafficSource();
    if (!needed && traffic != null) { traffic.close(); traffic = null; }
  }
  private android.net.ConnectivityManager connectivity;
  private android.net.ConnectivityManager.NetworkCallback networkCallback;
  private final List<CancellationSignal> currentFixes=new ArrayList<>();
  private boolean wasOnline;
  private boolean networkRegistered;
  private volatile String lastAvailability="";
  private void runSoon(Runnable action) {
    ScheduledExecutorService worker=queue;
    if(worker==null||stopping)return;
    try{worker.execute(()->{if(!stopping)action.run();});}
    catch(RejectedExecutionException stopped) { /* service already stopped */ }
  }
  // Connectivity callbacks are serialized on the main handler. Do not enqueue on every capability change.
  private void networkChanged(){
    if(store==null||stopping)return;
    boolean online=FareConnection.online(this);
    if(online==wasOnline)return;
    wasOnline=online;
    broadcast();
    runSoon(()->{
      if(online&&FareConnection.online(this)){
        BrowserFare.networkRestored(this);
        Diagnostics.info("network","monitor_connection_restored");
      }
      tick();
    });
  }
  private boolean available(){
    long pause=FareConnection.remaining(this);
    String state=!FareConnection.online(this)?"Нет сети · ожидаем подключения":pause>0?"Яндекс ограничил запросы · повтор через "+((pause+999)/1000)+" с":FareConnection.needsLogin(this)?"Требуется вход в Яндекс":"";
    if(!state.equals(lastAvailability)){
      lastAvailability=state;
      store.prefs.edit().putString("status",state.isEmpty()?"Ждём обновления надбавки":state)
          .putLong("diagPauseUntil",pause>0?System.currentTimeMillis()+pause:0).apply();
      broadcast();
    }
    if(!state.isEmpty()){store.prefs.edit().putLong("diagPauseUntil",pause>0?System.currentTimeMillis()+pause:0).apply();return false;}
    return true;
  }
  private final LivePollPlanner planner = new LivePollPlanner();
  private final android.os.Handler cueHandler=new android.os.Handler(android.os.Looper.getMainLooper());
  private static final Set<String> OVERLAY_KEYS = new HashSet<>(Arrays.asList(
      Appearance.KEY,"scale","textScale","opacity","pipWindowActive","widgetUpdateTime",
      "widgetShowPlus","overlay","points",TrafficBadge.ENABLED));
  private final SharedPreferences.OnSharedPreferenceChangeListener appearanceListener=(prefs,key)->{
    if("yandexProbeOk".equals(key)||("yandexVerifiedAt".equals(key)&&!lastAvailability.isEmpty()))runSoon(()->{
      long pause=FareConnection.remaining(this);
      store.prefs.edit().putLong("diagPauseUntil",pause>0?System.currentTimeMillis()+pause:0).apply();
      Diagnostics.info("monitor","authorization_restored");
      tick();broadcast();
    });
    if(LockScreenLine.ENABLED.equals(key)||TrafficBadge.ENABLED.equals(key)||"pipEnabled".equals(key)||"overlay".equals(key))
      cueHandler.post(()->{syncTraffic();if(LockScreenLine.ENABLED.equals(key))refreshLockScreenNotification();});
    if(OVERLAY_KEYS.contains(key)) cueHandler.post(this::refreshOverlay);
    if("points".equals(key)||"overlay".equals(key)) runSoon(this::tick);
  };
  private long lastGpsSubscribe,lastQueueDiagnostic;
  private final Runnable gpsWatchdog=new Runnable(){public void run(){if(!running||stopping)return;if(!LocationState.fresh(store)){requestFreshGps();if(SystemClock.elapsedRealtime()-lastGpsSubscribe>=120000)subscribeGps();}cueHandler.postDelayed(this,30000);}};
  private boolean announced;
  private volatile boolean stopping;
  private final BroadcastReceiver manual =
      new BroadcastReceiver() {
        public void onReceive(Context c, Intent i) {
          runSoon(MonitorService.this::tick);
        }
      };

  @Override
  public void onCreate() {
    super.onCreate();
    if (!Access.monitorReady(this)) { Diagnostics.once("permissions","monitor_unavailable",true); stopSelf(); return; }
    store = new Store(this);
    notifications=getSystemService(NotificationManager.class);
    notifications.createNotificationChannel(new NotificationChannel(MONITOR_CHANNEL,"Мониторинг",NotificationManager.IMPORTANCE_LOW));
    notifications.createNotificationChannel(new NotificationChannel("alerts","Надбавки",NotificationManager.IMPORTANCE_DEFAULT));
    startForeground(MONITOR_NOTIFICATION_ID,monitorNotification());
    running = true;
    store.prefs.edit().putBoolean("diagMonitorExpected",true).putLong("diagMonitorSince",System.currentTimeMillis()).putLong("diagTickAt",System.currentTimeMillis()).apply();
    Diagnostics.info("monitor","started");
    PresenceClient.start(this);
    IntentFilter requests = new IntentFilter("dev.raf.radar.MANUAL");
    requests.addAction("dev.raf.radar.VIEWING");
    androidx.core.content.ContextCompat.registerReceiver(
        this,
        manual,
        requests,
        androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED);
    locations = (LocationManager) getSystemService(LOCATION_SERVICE);
    subscribeGps();
    cueHandler.postDelayed(gpsWatchdog,30000);
    overlay = new Overlay(this, store);
    store.prefs.registerOnSharedPreferenceChangeListener(appearanceListener);
    queue = Executors.newSingleThreadScheduledExecutor();
    queue.scheduleWithFixedDelay(this::tick, 1, 1, TimeUnit.SECONDS);
    connectivity=getSystemService(android.net.ConnectivityManager.class);wasOnline=FareConnection.online(this);
    networkCallback=new android.net.ConnectivityManager.NetworkCallback(){
      @Override public void onAvailable(android.net.Network n){networkChanged();}
      @Override public void onLost(android.net.Network n){networkChanged();}
      @Override public void onCapabilitiesChanged(android.net.Network n,android.net.NetworkCapabilities c){networkChanged();}
    };
    if(connectivity!=null)try{
      connectivity.registerDefaultNetworkCallback(networkCallback,cueHandler);networkRegistered=true;
    }catch(RuntimeException unavailable){Diagnostics.error("network","monitor_callback_unavailable",unavailable,0,-1,-1,null);}
  }

  private String currentLockScreenLine() {
    if(!store.prefs.getBoolean(LockScreenLine.ENABLED,false))return null;
    Store.Reading reading=store.lastWidgetReading();
    return LockScreenLine.format(reading==null?null:reading.rub,store.widgetCurrent(reading),TrafficSource.score());
  }

  private Notification monitorNotification() {
    Intent stop=new Intent(this,MonitorService.class).setAction("stop");
    Notification.Builder builder=new Notification.Builder(this,MONITOR_CHANNEL)
        .setSmallIcon(R.drawable.ic_radar)
        .setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false)
        .setVisibility(Notification.VISIBILITY_PRIVATE)
        .setContentTitle("Sense PRO · мониторинг включён")
        .setContentIntent(PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE))
        .addAction(new Notification.Action.Builder(null,"Остановить",
            PendingIntent.getService(this,0,stop,PendingIntent.FLAG_IMMUTABLE)).build());
    if(Build.VERSION.SDK_INT>=31)builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
    return builder.build();
  }

  private Notification lockScreenNotification(String line) {
    NotificationChannel channel=new NotificationChannel(LOCK_SCREEN_CHANNEL,
        "Экран блокировки",NotificationManager.IMPORTANCE_DEFAULT);
    channel.setSound(null,null);
    channel.enableVibration(false);
    channel.setShowBadge(false);
    channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
    notifications.createNotificationChannel(channel);
    return new Notification.Builder(this,LOCK_SCREEN_CHANNEL)
        .setSmallIcon(R.drawable.ic_radar)
        .setContentTitle(line)
        .setOnlyAlertOnce(true).setShowWhen(false)
        .setVisibility(Notification.VISIBILITY_PUBLIC)
        .setContentIntent(PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE))
        .build();
  }

  private void refreshLockScreenNotification() {
    cueHandler.removeCallbacks(lockScreenRefresh);
    if(!running||stopping||store==null)return;
    String line=currentLockScreenLine();
    if(!Objects.equals(lastLockScreenLine,line)){
      if(line==null)notifications.cancel(LOCK_SCREEN_NOTIFICATION_ID);
      else notifications.notify(LOCK_SCREEN_NOTIFICATION_ID,lockScreenNotification(line));
      lastLockScreenLine=line;
    }
    // Clear stale values even when the network is down or no location callback arrives.
    if(line!=null)cueHandler.postDelayed(lockScreenRefresh,5000);
  }

  @Override
  public int onStartCommand(Intent i, int flags, int id) {
    if (store == null || !Access.monitorReady(this)) { stopSelf(); return START_NOT_STICKY; }
    if (i != null && "stop".equals(i.getAction())) {
      // A newer queued start wins over an earlier stop from rapid button presses.
      stopping=true;store.prefs.edit().putBoolean("diagMonitorExpected",false).apply();Diagnostics.info("monitor","user_stop");AppSounds.stopMonitor();stopSelf(id);
      return START_NOT_STICKY;
    }
    stopping=false;
    syncTraffic();
    refreshLockScreenNotification();
    if (overlay != null) overlay.refresh();
    if(i!=null&&"user_start".equals(i.getAction())&&!announced){announced=true;cueHandler.post(()->{if(running&&!stopping)AppSounds.play(this,AppSounds.Event.MONITOR_READY);});}
    sendBroadcast(new Intent("dev.raf.radar.REFRESH").setPackage(getPackageName()));
    return START_NOT_STICKY;
  }

  private void tick() {
    String attempted=null;long requestStarted=0;boolean requestSuccess=false;int requestHttp=0;
    try {
      if (!Access.monitorReady(this)) { Diagnostics.once("permissions","monitor_unavailable",true); stopSelf(); return; }
      long now = System.currentTimeMillis();
      if(stopping)return;
      store.prefs.edit().putLong("diagTickAt",now).apply();
      if(!available())return;
      List<Point> a = store.points();
      List<String> eligible = new ArrayList<>();
      boolean browsing = MapVisibility.visible(store);
      if(!browsing)planner.mapHidden();
      for (Point q : a) {
        if (!LivePollPlanner.needed(q, browsing)) continue;
        if (q.dynamic) {
          long age = now - store.prefs.getLong("gpsAt", 0);
          if (age < 0 || age > 120000) {Diagnostics.once("gps","own_point_waiting_fix",false);store.prefs.edit().putString("status","Нет свежей геопозиции · запрашиваем GPS").apply();continue;}
          q.lat = Double.longBitsToDouble(store.prefs.getLong("lat", 0));
          q.lon = Double.longBitsToDouble(store.prefs.getLong("lon", 0));
        }
        eligible.add(q.id);
      }
      if(Diagnostics.verbose()&&SystemClock.elapsedRealtime()-lastQueueDiagnostic>=15000){lastQueueDiagnostic=SystemClock.elapsedRealtime();Diagnostics.detail("monitor","queue_state",planner.diagnosticState(eligible,lastQueueDiagnostic));}
      String id = planner.next(eligible,SystemClock.elapsedRealtime());
      if (id == null) {Diagnostics.once("monitor","queue_wait",false);return;}
      Point p = null;
      for (Point q : a)
        if (q.id.equals(id)) {
          p = q;
          break;
        }
      if (p == null) return;
      attempted=p.id;requestStarted=SystemClock.elapsedRealtime();int trace=Diagnostics.sequence.incrementAndGet();Diagnostics.request.set(trace);
      Diagnostics.detail(Diagnostics.pointArea(p.id),"request_started","requestId",trace,"ageMs",Math.max(0,now-store.prefs.getLong("diagPointSuccess:"+p.id,now)));
      Point request=Point.from(p.json());
      request.tariffs=TariffSelection.ALL;
      store.prefs.edit().putLong("diagAttemptAt",now).putLong("diagPointAttempt:"+p.id,now).apply();
      Diagnostics.info(Diagnostics.pointArea(p.id),"request");
      Diagnostics.record("taxi","request","info",null,0,-1,-1,p.dynamic?"own":"saved");
      if(!p.dynamic&&!MapVisibility.visible(store))return;
      List<Store.Reading> readings = new TaxiClient(this).fetch(request,!p.dynamic);requestHttp=200;
      if (p.dynamic) {
        float[] distance = new float[1];
        Location.distanceBetween(
            p.lat,
            p.lon,
            Double.longBitsToDouble(store.prefs.getLong("lat", 0)),
            Double.longBitsToDouble(store.prefs.getLong("lon", 0)),
            distance);
        if (distance[0] > 250) {
          Diagnostics.info("taxi","result_discarded_moved");
          Diagnostics.detail(Diagnostics.pointArea(p.id),"result_discarded","reason","moved");
          return;
        }
      }
      Point current = null;
      for (Point candidate : store.points()) if (candidate.id.equals(p.id)) current = candidate;
      if (current == null || !current.enabled || (!p.dynamic && (current.lat != p.lat || current.lon != p.lon))){Diagnostics.detail(Diagnostics.pointArea(p.id),"result_discarded","reason",current==null||!current.enabled?"disabled":"changed");return;}
      p.notify = current.notify; p.threshold = current.threshold;
      if(stopping||Thread.currentThread().isInterrupted())return;
      store.readings(p.id, readings,Double.doubleToLongBits(request.lat),Double.doubleToLongBits(request.lon));
      long finished=System.currentTimeMillis();
      FareOutcome outcome=FareOutcome.from(readings,current.tariffs,finished);
      requestSuccess=outcome.best!=null;requestHttp=200;
      if(outcome.best!=null){
        store.prefs.edit().putString("status","Обновлено · "+p.name).putLong("diagSuccessAt",finished)
            .putLong("diagPointSuccess:"+p.id,finished).putLong("diagPauseUntil",0).apply();
        Diagnostics.info("taxi","surcharge_updated");Diagnostics.info(Diagnostics.pointArea(p.id),"surcharge_updated");
        alert(p,outcome.best);
      }else{
        SharedPreferences.Editor issue=store.prefs.edit().putString("status",outcome.failureLabel()+" · "+p.name);
        if(p.dynamic)issue.putLong("widgetFailureAt",finished);
        issue.apply();
        Diagnostics.error("taxi",outcome.noBase?"missing_base_price":"missing_ruble_surcharge",null,0,-1,-1,p.dynamic?"own":"saved");
      }
      broadcast();
    } catch (java.util.concurrent.CancellationException e) {
      Diagnostics.info("monitor","map_request_cancelled");
    } catch (TaxiClient.ApiException e) {
      requestHttp=e.status;failedPoint(attempted,e.status,e);
    } catch (Exception e) {
      failedPoint(attempted,0,e);
    } finally {if(requestStarted>0){long elapsed=SystemClock.elapsedRealtime()-requestStarted;Diagnostics.load.completed(SystemClock.elapsedRealtime(),elapsed,requestSuccess);store.prefs.edit().putLong("diagFinishedAt",System.currentTimeMillis()).apply();Diagnostics.detail(Diagnostics.pointArea(attempted),"request_finished","requestId",Diagnostics.request.get(),"rttMs",elapsed,"http",requestHttp,"successes",requestSuccess?1:0,"failures",requestSuccess?0:1);}}
  }

  private void failedPoint(String id,int status,Exception error){
    if(stopping)return;
    if(id!=null){boolean active=false;for(Point point:store.points())if(point.id.equals(id)&&point.enabled)active=true;if(!active)return;}
    if("me".equals(id))store.prefs.edit().putLong("widgetFailureAt",System.currentTimeMillis()).apply();
    long elapsed=SystemClock.elapsedRealtime();
    long global=FareConnection.remaining(this);
    long pause=status==429?global:id==null?0:planner.remainingForPoint(id,elapsed);
    store.prefs.edit().putLong("diagPauseUntil",global>0?System.currentTimeMillis()+global:0).apply();
    Diagnostics.error("taxi",status==0?"request_failed":"http_backoff",error,status,-1,pause/1000,null);
    if(id!=null)Diagnostics.error(Diagnostics.pointArea(id),"retry_scheduled",error,status,-1,pause/1000,null);
    store.prefs.edit().putString("status",status==429?"Яндекс ограничил запросы · ожидаем повтор":status==401||status==403?"Требуется вход в Яндекс":!FareConnection.online(this)?"Нет сети · ожидаем подключения":global>10000?"Сервис недоступен · повтор позже":"Ошибка точки · остальные обновляются").apply();
    broadcast();
  }

  private void subscribeGps(){
    if(locations==null||stopping||!Access.location(this))return;
    lastGpsSubscribe=SystemClock.elapsedRealtime();
    try{locations.removeUpdates(this);}catch(RuntimeException e){Diagnostics.error("gps","unsubscribe_failed",e,0,-1,-1,null);}
    int subscribed=0;
    for(String provider:locations.getAllProviders()){
      if(LocationManager.PASSIVE_PROVIDER.equals(provider))continue;
      try{
        locations.requestLocationUpdates(provider,3000,0,this,Looper.getMainLooper());
        subscribed++;
        Location last=locations.getLastKnownLocation(provider);if(last!=null)onLocationChanged(last);
      }catch(SecurityException e){Diagnostics.error("gps","permission_denied",e,0,-1,-1,null);}
      catch(RuntimeException e){Diagnostics.error("gps","subscribe_failed",e,0,-1,-1,null);}
    }
    requestFreshGps();
    Diagnostics.once("gps",subscribed==0?"no_providers":"subscriptions_refreshed",subscribed==0);
  }

  private void requestFreshGps(){
    if(locations==null||stopping||!Access.location(this))return;
    for(CancellationSignal signal:currentFixes)signal.cancel();currentFixes.clear();
    if(Build.VERSION.SDK_INT>=30)for(String provider:locations.getProviders(true)){
      if(LocationManager.PASSIVE_PROVIDER.equals(provider))continue;
      CancellationSignal signal=new CancellationSignal();currentFixes.add(signal);
      try{locations.getCurrentLocation(provider,signal,getMainExecutor(),fix->{if(running&&!stopping&&fix!=null)onLocationChanged(fix);});}
      catch(SecurityException e){Diagnostics.error("gps","permission_denied",e,0,-1,-1,null);}
      catch(RuntimeException e){Diagnostics.error("gps","current_fix_failed",e,0,-1,-1,null);}
      cueHandler.postDelayed(signal::cancel,20000);
    }
    Diagnostics.once("gps","current_fix_requested",false);
  }

  private void alert(Point p, Store.Reading r) {
    String key = p.id;
    long now = System.currentTimeMillis();
    if (!AlertPolicy.shouldNotify(
        p.notify,
        p.threshold,
        r.rub,
        r.fresh(),
        now,
        store.prefs.getLong("alertAt:" + key, 0),
        store.prefs.getInt("alertRub:" + key, 0))) return;
    Notification n =
        new Notification.Builder(this, Appearance.notificationChannel(this,"alerts","Надбавки"))
            .setSmallIcon(R.drawable.ic_radar)
            .setContentTitle(p.name + " · " + Point.label(r.tariff))
            .setContentText("Надбавка " + r.value())
            .setAutoCancel(true)
            .setContentIntent(
                PendingIntent.getActivity(
                    this,
                    key.hashCode(),
                    new Intent(this, MainActivity.class).putExtra("point", p.id),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE))
            .build();
    if (Build.VERSION.SDK_INT < 33
        || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            == PackageManager.PERMISSION_GRANTED) {
      getSystemService(NotificationManager.class)
          .notify(100 + Math.abs(key.hashCode() % 100000), n);
      store.prefs.edit().putLong("alertAt:" + key, now).putInt("alertRub:" + key, r.rub).apply();
    }
  }

  private void refreshOverlay() {
    if(!stopping&&overlay!=null)overlay.refresh();
  }

  private void broadcast() {
    sendBroadcast(new Intent("dev.raf.radar.REFRESH").setPackage(getPackageName()));
    cueHandler.post(()->{
      refreshOverlay();
      if(store!=null&&store.prefs.getBoolean(LockScreenLine.ENABLED,false))refreshLockScreenNotification();
    });
  }

  @Override
  public void onLocationChanged(Location l) {
    if (!stopping&&LocationState.accept(store,l)) {
      Diagnostics.once("gps","fix_accepted",false);
      broadcast();
    }
  }

  @Override
  public void onProviderEnabled(String p) {Diagnostics.once("gps","provider_enabled",false);if(!stopping)subscribeGps();}

  @Override
  public void onProviderDisabled(String p) {Diagnostics.once("gps","provider_disabled",true);}

  @Override
  public void onStatusChanged(String p, int s, Bundle b) {}

  @Override
  public void onDestroy() {
    if(store!=null&&store.prefs.getBoolean("diagMonitorExpected",false))Diagnostics.error("monitor","unexpected_stop",null,0,-1,-1,null);
    else Diagnostics.info("monitor","stopped");
    stopping=true;running = false;cueHandler.removeCallbacksAndMessages(null);
    if(notifications!=null){
      notifications.cancel(LOCK_SCREEN_NOTIFICATION_ID);
      stopForeground(STOP_FOREGROUND_REMOVE);
    }
    for(CancellationSignal signal:currentFixes)signal.cancel();currentFixes.clear();
    if(networkRegistered)try{connectivity.unregisterNetworkCallback(networkCallback);}
    catch(IllegalArgumentException alreadyRemoved){/* callback no longer registered */}
    AppSounds.stopMonitor();
    PresenceClient.stop(this);
    sendBroadcast(new Intent("dev.raf.radar.REFRESH").setPackage(getPackageName()));
    if(store!=null)store.prefs.unregisterOnSharedPreferenceChangeListener(appearanceListener);
    try {
      unregisterReceiver(manual);
    } catch (Exception ignored) {
    }
    if (queue != null) queue.shutdownNow();
    if (locations != null) locations.removeUpdates(this);
    if (traffic != null) { traffic.close(); traffic = null; }
    if (overlay != null) { overlay.close(); overlay=null; }
    BrowserFare.releaseIfIdle();
    super.onDestroy();
  }

  @Override
  public IBinder onBind(Intent i) {
    return null;
  }
}

