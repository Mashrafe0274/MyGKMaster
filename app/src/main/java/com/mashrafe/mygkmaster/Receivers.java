package com.mashrafe.mygkmaster;
import android.content.*;
public class Receivers{
 public static class Boot extends BroadcastReceiver{public void onReceive(Context c,Intent i){
  // After boot / this app being replaced by its update: drop any
  // stale pending version (+ its notification) so the same version
  // is never offered again, then re-arm the 15-minute check.
  UpdateChecker.pendingVersion(c);Prefs.scheduleAll(c);}}
 public static class Update extends BroadcastReceiver{public void onReceive(Context c,Intent i){
  final PendingResult pr=goAsync();final Context app=c.getApplicationContext();
  Prefs.sp(app).edit().remove("next_update_alarm").apply();
  new Thread(()->{try{UpdateChecker.checkSync(app,false,null);}catch(Exception ignored){}
   finally{Prefs.scheduleUpdate(app,true);try{pr.finish();}catch(Exception ignored){}}},"bg-update").start();}}
}
