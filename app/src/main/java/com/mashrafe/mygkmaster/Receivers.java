package com.mashrafe.mygkmaster;
import android.content.*;
import android.util.JsonReader;
import android.util.JsonToken;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;

/**
 * Background receivers.
 * - Boot: clear stale pending update, re-arm every alarm, deliver
 *   anything already due.
 * - Update: 15-minute app-update check (existing behaviour).
 * - Daily: fixed 9:00 pm Asia/Dhaka new-info notification. Fetches
 *   daily-updates.json (ETag, streaming, size-capped), discovers items
 *   newer than the known serial, and notifies exactly once per date
 *   with the exact added count; tapping opens that day's popup.
 *   Old backfill dates never notify; first run only seeds.
 * - Revision: 3/7-day reminder delivery; due entries are deleted
 *   only after the notification truly goes out.
 */
public class Receivers{
 public static class Boot extends BroadcastReceiver{
  public void onReceive(Context c,Intent i){
   // After boot / this app being replaced by its update: drop any
   // stale pending version (+ its notification) so the same version
   // is never offered again, then re-arm every alarm.
   UpdateChecker.pendingVersion(c);
   Prefs.scheduleAll(c);
   final PendingResult pr=goAsync();
   final Context app=c.getApplicationContext();
   new Thread(()->{try{
     deliverRevision(app);
     deliverDaily(app,true);
    }catch(Exception ignored){}
    finally{Prefs.scheduleAll(app);
     try{pr.finish();}catch(Exception ignored){}}},
    "bg-boot").start();}}
 public static class Update extends BroadcastReceiver{
  public void onReceive(Context c,Intent i){
   final PendingResult pr=goAsync();final Context app=c.getApplicationContext();
   Prefs.sp(app).edit().remove("next_update_alarm").apply();
   new Thread(()->{try{UpdateChecker.checkSync(app,false,null);}
     catch(Exception ignored){}
     finally{Prefs.scheduleUpdate(app,true);
      try{pr.finish();}catch(Exception ignored){}}},"bg-update").start();}}
 public static class Daily extends BroadcastReceiver{
  public void onReceive(Context c,Intent i){
   final PendingResult pr=goAsync();final Context app=c.getApplicationContext();
   new Thread(()->{try{deliverDaily(app,true);}
     catch(Exception ignored){}
     finally{Prefs.scheduleDaily(app);
      try{pr.finish();}catch(Exception ignored){}}},"bg-daily").start();}}
 /** Silent 9:00 pm automatic backup (no notification), then
  *  re-arm for tomorrow night. Runs with the app closed. */
 public static class AutoBackup extends BroadcastReceiver{
  public void onReceive(Context c,Intent i){
   final PendingResult pr=goAsync();final Context app=c.getApplicationContext();
   new Thread(()->{try{Backup.writeBackup(app,true);}
     catch(Exception ignored){}
     finally{Prefs.scheduleBackup(app);
      try{pr.finish();}catch(Exception ignored){}}},"bg-backup").start();}}
 public static class Revision extends BroadcastReceiver{
  public void onReceive(Context c,Intent i){
   final PendingResult pr=goAsync();final Context app=c.getApplicationContext();
   new Thread(()->{try{deliverRevision(app);}
     catch(Exception ignored){}
     finally{Prefs.scheduleRevision(app);
      try{pr.finish();}catch(Exception ignored){}}},"bg-revision").start();}}

 // ---------- shared pref-set helpers (same format as MainActivity) ----------
 static Set<String> prefSet(Context c,String key){
  Set<String> r=new HashSet<>();
  try{JSONArray a=new JSONArray(Prefs.sp(c).getString(key,"[]"));
   for(int i=0;i<a.length();i++)r.add(a.getString(i));}
  catch(Exception ignored){}
  return r;}
 static void savePrefSet(Context c,String key,Set<String> set){
  Prefs.sp(c).edit().putString(key,
   new JSONArray(new ArrayList<>(set)).toString()).commit();}
 static String bdDateStr(long offsetDays){
  SimpleDateFormat f=new SimpleDateFormat("yyyy-MM-dd",Locale.US);
  f.setTimeZone(TimeZone.getTimeZone("Asia/Dhaka"));
  return f.format(new Date(System.currentTimeMillis()
   +offsetDays*86400000L));}
 static String dateLabel(Context c,String iso){
  try{SimpleDateFormat in=new SimpleDateFormat("yyyy-MM-dd",Locale.US);
   in.setTimeZone(Prefs.dhaka());
   SimpleDateFormat out=new SimpleDateFormat("d MMMM yyyy",
    Prefs.bn(c)?new Locale("bn","BD"):Locale.ENGLISH);
   out.setTimeZone(Prefs.dhaka());
   return Prefs.num(c,out.format(in.parse(iso)));}
  catch(Exception e){return iso;}}

 // ---------- revision delivery ----------
 static void deliverRevision(Context app){
  SharedPreferences sp=Prefs.sp(app);
  if(!sp.getBoolean("intro_done",false))return;
  if(!sp.getBoolean("revision_reminders",true))return;
  if(!Prefs.notifications(app))return; // keep queue for later
  JSONArray a;try{a=new JSONArray(sp.getString("revision_queue","[]"));}
  catch(Exception e){return;}
  long now=System.currentTimeMillis();
  int wrong=0,mark=0,daily=0,dueCount=0;
  StringBuilder hashKey=new StringBuilder();
  for(int i=0;i<a.length();i++){JSONObject e=a.optJSONObject(i);
   if(e==null||e.optLong("due")<=0||e.optLong("due")>now)continue;
   dueCount++;String ty=e.optString("type");
   if(ty.equals("wrong"))wrong++;
   else if(ty.equals("bookmark"))mark++;else daily++;
   hashKey.append(ty).append(':').append(e.optString("ref"))
    .append(':').append(e.optInt("stage")).append(';');}
  if(dueCount==0)return;
  long bdDay=Prefs.bdDay(now);
  String action="revision:"+bdDay+":"+Math.abs(hashKey.toString().hashCode());
  String titleBn="🔔 Revision-এর সময় হয়েছে — "+dueCount+"টি";
  String titleEn="🔔 Revision time — "+dueCount+" item(s)";
  String bodyBn="ভুল প্রশ্ন "+wrong+"টি • Bookmark "+mark
   +"টি • প্রতিদিনের তথ্য "+daily
   +"টি। চাপ দিলে Revision খুলবে, সেখান থেকে অনুশীলন করুন।";
  String bodyEn=wrong+" wrong • "+mark+" bookmarks • "+daily
   +" daily items. Tap to open Revision and practise.";
  boolean inApp=Prefs.addInAppNotif(app,"revision",action,
   titleBn,titleEn,bodyBn,bodyEn);
  boolean sent=inApp&&Prefs.notify(app,Prefs.CH_GENERAL,
   Prefs.notifId("revision",action),
   Prefs.bn(app)?titleBn:titleEn,Prefs.bn(app)?bodyBn:bodyEn,"revision");
  if(!sent)return; // keep due entries; retry next alarm/open
  JSONArray na=new JSONArray();
  for(int i=0;i<a.length();i++){JSONObject e=a.optJSONObject(i);
   if(e!=null&&e.optLong("due")>now)na.put(e);}
  sp.edit().putString("revision_queue",na.toString()).commit();}

 // ---------- daily 9:00 pm delivery ----------
 static void deliverDaily(Context app,boolean fetch){
  SharedPreferences sp=Prefs.sp(app);
  if(!sp.getBoolean("intro_done",false))return;
  if(!Prefs.notifications(app))return;
  if(fetch)fetchDailyMeta(app);
  deliverPendingDaily(app);}
 /** Notify every pending batch whose 9:00 pm has passed, once per date. */
 static void deliverPendingDaily(Context app){
  SharedPreferences sp=Prefs.sp(app);
  JSONArray pend;try{pend=new JSONArray(
   sp.getString("daily_pending_notif","[]"));}
  catch(Exception e){return;}
  if(pend.length()==0)return;
  long now=System.currentTimeMillis();
  JSONArray keep=new JSONArray();
  Set<String> done=prefSet(app,"daily_notif_batches");
  Set<String> notifiedDates=prefSet(app,"daily_notif_dates");
  for(int i=0;i<pend.length();i++){JSONObject o=pend.optJSONObject(i);
   if(o==null)continue;
   String key=o.optString("key"),date=o.optString("date");
   int count=o.optInt("count");
   if(done.contains(key)||notifiedDates.contains(date))continue;
   if(now<Prefs.daily21ForDate(date)){keep.put(o);continue;}
   JSONArray ids=o.optJSONArray("ids");
   String spec=(ids!=null&&ids.length()>0&&ids.length()<=60)
    ?key:"daily_new:"+date+":";
   String titleBn="🗞️ "+count+"টি নতুন তথ্য যোগ হয়েছে";
   String titleEn="🗞️ "+count+" new info items added";
   String bodyBn=dateLabel(app,date)+" • "+count
    +"টি নতুন তথ্য/MCQ যোগ হয়েছে। চাপ দিলে ওই দিনের নতুন তথ্যগুলো popup-এ দেখাবে।";
   String bodyEn=dateLabel(app,date)+" • "+count
    +" new info/MCQs added. Tap to see that day's new items in a popup.";
   boolean inApp=Prefs.addInAppNotif(app,"daily_update",key,
    titleBn,titleEn,bodyBn,bodyEn);
   boolean sent=inApp&&Prefs.notify(app,Prefs.CH_DAILY,
    Prefs.notifId("daily_update",key),
    Prefs.bn(app)?titleBn:titleEn,Prefs.bn(app)?bodyBn:bodyEn,spec);
   if(sent){done.add(key);notifiedDates.add(date);}
   else keep.put(o);}
  savePrefSet(app,"daily_notif_batches",done);
  savePrefSet(app,"daily_notif_dates",notifiedDates);
  sp.edit().putString("daily_pending_notif",keep.toString()).commit();}
 /** Fetch daily-updates.json, queue newly-seen recent items for the
  *  9:00 pm notification, and refresh the app cache atomically. */
 static void fetchDailyMeta(Context app){
  SharedPreferences sp=Prefs.sp(app);
  File tmp=new File(app.getFilesDir(),"daily_bg_tmp.json");
  try{
   HttpURLConnection c=null;int code=0;
   for(int attempt=0;attempt<2;attempt++){
    c=(HttpURLConnection)new URL(
     "https://raw.githubusercontent.com/Mashrafe0274/MyGKMaster/main/daily-updates.json")
     .openConnection();
    c.setConnectTimeout(8000);c.setReadTimeout(20000);
    c.setUseCaches(false);
    c.setRequestProperty("User-Agent","MyGKMaster");
    c.setRequestProperty("Cache-Control","no-cache");
    String etag=attempt==0?sp.getString("daily_etag",""):"";
    File cacheF=new File(app.getFilesDir(),"daily_cache.json");
    if(!etag.isEmpty()&&cacheF.isFile()&&cacheF.length()>0)
     c.setRequestProperty("If-None-Match",etag);
    code=c.getResponseCode();
    if(code==304&&cacheF.isFile()&&cacheF.length()>0)return;
    if(code==304){sp.edit().remove("daily_etag").commit();continue;}
    break;}
   if(code!=200)return;
   InputStream in=c.getInputStream();
   FileOutputStream o=new FileOutputStream(tmp);
   byte[] buf=new byte[32768];int n;long total=0;
   while((n=in.read(buf))>0){total+=n;
    if(total>20*1024*1024){o.close();in.close();tmp.delete();return;}
    o.write(buf,0,n);}
   o.close();in.close();
   // Streaming scan: only id/date/serial per item.
   Map<String,List<String>> byDate=new LinkedHashMap<>();
   int maxSerial=0,count=0;
   boolean knownSet=sp.contains("daily_known_max_serial");
   int known=sp.getInt("daily_known_max_serial",0);
   String cutoff=bdDateStr(-1);
   JsonReader r=new JsonReader(new InputStreamReader(
    new FileInputStream(tmp),StandardCharsets.UTF_8));
   r.beginObject();
   while(r.hasNext()){String name=r.nextName();
    if(!name.equals("items")){r.skipValue();continue;}
    r.beginArray();
    while(r.hasNext()){
     String id="",date="";int serial=0;
     r.beginObject();
     while(r.hasNext()){String k=r.nextName();
      if(k.equals("id")&&r.peek()==JsonToken.STRING)id=r.nextString();
      else if(k.equals("date")&&r.peek()==JsonToken.STRING)date=r.nextString();
      else if(k.equals("serial")&&r.peek()==JsonToken.NUMBER)serial=r.nextInt();
      else r.skipValue();}
     r.endObject();count++;
     if(serial>maxSerial)maxSerial=serial;
     if(knownSet&&serial>known&&!id.isEmpty()
       &&date.compareTo(cutoff)>=0){
      List<String> g=byDate.get(date);
      if(g==null){g=new ArrayList<>();byDate.put(date,g);}
      g.add(id);}}
    r.endArray();}
   r.endObject();r.close();
   if(count==0||maxSerial<known){tmp.delete();return;} // regressed body
   File cache=new File(app.getFilesDir(),"daily_cache.json");
   boolean moved=tmp.renameTo(cache);
   if(!moved){cache.delete();moved=tmp.renameTo(cache);}
   if(moved){
    SharedPreferences.Editor e=sp.edit();
    try{e.putInt("daily_cache_appcode",app.getPackageManager()
      .getPackageInfo(app.getPackageName(),0).versionCode);}
    catch(Exception ignored){}
    String ne=c.getHeaderField("ETag");
    if(ne!=null&&!ne.isEmpty())e.putString("daily_etag",ne);
    else e.remove("daily_etag");
    e.commit();}
   if(!knownSet){
    // First run: seed only — bundled/backfill items never spam.
    sp.edit().putInt("daily_known_max_serial",maxSerial).commit();
    return;}
   if(maxSerial>known)
    sp.edit().putInt("daily_known_max_serial",maxSerial).commit();
   Set<String> notifiedDates=prefSet(app,"daily_notif_dates");
   for(Map.Entry<String,List<String>> e:byDate.entrySet()){
    if(notifiedDates.contains(e.getKey()))continue;
    List<String> ids=e.getValue();Collections.sort(ids);
    queuePendingDaily(app,e.getKey(),ids);}
  }catch(Exception ignored){}
  finally{tmp.delete();}}
 static void queuePendingDaily(Context app,String date,List<String> ids){
  SharedPreferences sp=Prefs.sp(app);
  try{
   JSONArray pend=new JSONArray(sp.getString("daily_pending_notif","[]"));
   for(int i=0;i<pend.length();i++){JSONObject o=pend.optJSONObject(i);
    if(o!=null&&date.equals(o.optString("date"))){
     Set<String> merged=new HashSet<>(ids);
     JSONArray old=o.optJSONArray("ids");
     if(old!=null)for(int j=0;j<old.length();j++)merged.add(old.optString(j));
     List<String> mids=new ArrayList<>(merged);Collections.sort(mids);
     o.put("ids",new JSONArray(mids));o.put("count",mids.size());
     o.put("key","daily_new:"+date+":"+String.join(",",mids));
     sp.edit().putString("daily_pending_notif",pend.toString()).commit();
     return;}}
   JSONObject o=new JSONObject();
   o.put("key","daily_new:"+date+":"+String.join(",",ids));
   o.put("date",date);o.put("ids",new JSONArray(ids));
   o.put("count",ids.size());pend.put(o);
   sp.edit().putString("daily_pending_notif",pend.toString()).commit();
  }catch(Exception ignored){}}
}
