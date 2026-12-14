package dev.raf.radar;

import android.content.Context;
import android.location.*;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Foreground map location; the monitor remains the sole owner when PRO is on. */
final class MapGps implements LocationListener {
  private final Context context;
  private final Store store;
  private final Runnable changed;
  private final Set<String> subscribed=new HashSet<>();
  private final List<CancellationSignal> current=new ArrayList<>();
  private LocationManager manager;
  MapGps(Context context,Store store,Runnable changed){this.context=context;this.store=store;this.changed=changed;}

  void start(){
    if(MonitorService.running||!Access.location(context)){stop();return;}
    manager=context.getSystemService(LocationManager.class);
    if(manager==null)return;
    try{
      Set<String> enabled=new HashSet<>(manager.getProviders(true));
      enabled.remove(LocationManager.PASSIVE_PROVIDER);
      if(subscribed.equals(enabled))return;
      manager.removeUpdates(this);subscribed.clear();
      for(String provider:enabled){
        try{
          Location last=manager.getLastKnownLocation(provider);
          if(last!=null)onLocationChanged(last);
          manager.requestLocationUpdates(provider,LocationManager.GPS_PROVIDER.equals(provider)?3000:5000,0,this);
          subscribed.add(provider);
        }catch(IllegalArgumentException unavailable){/* retry enabled providers on the next map tick */}
      }
    }catch(SecurityException denied){stop();}
  }

  void refresh(){
    start();
    if(Build.VERSION.SDK_INT<30||manager==null||MonitorService.running||!Access.location(context))return;
    cancelRequests();
    for(String provider:subscribed){
      CancellationSignal cancel=new CancellationSignal();
      current.add(cancel);
      try{manager.getCurrentLocation(provider,cancel,context.getMainExecutor(),fix->{
        current.remove(cancel);
        if(!cancel.isCanceled()&&fix!=null&&Access.location(context))onLocationChanged(fix);
      });}catch(IllegalArgumentException|SecurityException unavailable){current.remove(cancel);}
    }
  }

  private void cancelRequests(){for(CancellationSignal request:new ArrayList<>(current))request.cancel();current.clear();}
  void stop(){
    cancelRequests();
    if(manager!=null&&!subscribed.isEmpty())try{manager.removeUpdates(this);}catch(SecurityException revoked){/* already revoked */}
    subscribed.clear();
  }

  public void onLocationChanged(Location location){if(LocationState.accept(store,location)){Diagnostics.once("gps","fix_accepted",false);changed.run();}}
  public void onProviderEnabled(String provider){}
  public void onProviderDisabled(String provider){Diagnostics.once("gps","provider_disabled",true);}
  public void onStatusChanged(String provider,int status,Bundle extras){}
}
