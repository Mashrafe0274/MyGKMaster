package com.mashrafe.mygkmaster;
import android.app.*;import android.content.*;import android.content.res.Configuration;import android.os.Build;
import java.text.SimpleDateFormat;import java.util.*;
public class Prefs{
 public static SharedPreferences sp(Context c){return c.getSharedPreferences("settings",Context.MODE_PRIVATE);}
 public static boolean bn(Context c){return sp(c).getBoolean("bn",true);}
 public static String themeRaw(Context c){String t=sp(c).getString("theme","dark");
  return ("dark".equals(t)||"mid".equals(t)||"light".equals(t)
   ||"system".equals(t))?t:"dark";}
 public static String theme(Context c){String t=themeRaw(c);
  if("system".equals(t)){int night=c.getResources().getConfiguration().uiMode
    &Configuration.UI_MODE_NIGHT_MASK;
   return night==Configuration.UI_MODE_NIGHT_YES?"dark":"light";}
  return t;}
 // Clamped: a restored/corrupt accent value can never crash the UI.
 public static int accent(Context c){
  return Math.max(0,Math.min(5,sp(c).getInt("accent",0)));}
 public static boolean autoUpdate(Context c){return sp(c).getBoolean("auto_update",true);}
 public static boolean notifications(Context c){return sp(c).getBoolean("notifications",true);}
 private static final String[] D={"০","১","২","৩","৪","৫","৬","৭","৮","৯"};
 public static String num(Context c,String s){if(!bn(c)||s==null)return s;StringBuilder b=new StringBuilder();for(char ch:s.toCharArray())b.append(ch>='0'&&ch<='9'?D[ch-'0']:String.valueOf(ch));return b.toString();}
 public static String fmt(Context c,long v){return num(c,String.format(Locale.US,"%,d",v));}
 public static TimeZone dhaka(){return TimeZone.getTimeZone("Asia/Dhaka");}
 public static Calendar dhakaCal(long ms){Calendar cal=Calendar.getInstance(dhaka());cal.setTimeInMillis(ms);return cal;}
 public static long bdDay(long ms){Calendar cal=dhakaCal(ms);
  cal.set(Calendar.HOUR_OF_DAY,12);cal.set(Calendar.MINUTE,0);
  cal.set(Calendar.SECOND,0);cal.set(Calendar.MILLISECOND,0);
  return Math.floorDiv(cal.getTimeInMillis()+6*3600000L,86400000L);}
 public static int notifId(String type,String action){
  int base="daily_update".equals(type)?20000:"revision".equals(type)?30000
   :"update".equals(type)?7401:40000;
  if(base==7401)return base;
  return base+((type+"|"+action).hashCode()&0x1fff);}
 public static String timeLabel(Context c,long ms){if(ms<=0)return bn(c)?"কখনো নয়":"never";SimpleDateFormat f=new SimpleDateFormat("d MMM yyyy, h:mm a",bn(c)?new Locale("bn","BD"):Locale.ENGLISH);f.setTimeZone(dhaka());return num(c,f.format(new Date(ms)));}
 // Distinct channels: App Update vs Daily Update vs everything else,
 // so the two are never confused in the notification shade/settings.
 public static final String CH_UPDATES="app_updates_silent";
 public static final String CH_DAILY="daily_updates_silent";
 public static final String CH_GENERAL="general_silent";
 public static void ensureChannels(Context c){NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);if(nm==null)return;try{nm.deleteNotificationChannel("app_updates");}catch(Exception ignored){}
  String[][] chans={{CH_UPDATES,"⬆️ App Update"},
   {CH_DAILY,bn(c)?"🗞️ প্রতিদিনের আপডেট (Daily Update)":"🗞️ Daily Update"},
   {CH_GENERAL,bn(c)?"Notification":"Notifications"}};
  for(String[] e:chans){NotificationChannel ch=new NotificationChannel(e[0],e[1],NotificationManager.IMPORTANCE_LOW);ch.setSound(null,null);ch.enableVibration(false);nm.createNotificationChannel(ch);}}
 public static boolean canNotify(Context c){if(!notifications(c))return false;if(Build.VERSION.SDK_INT<33)return true;return c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==android.content.pm.PackageManager.PERMISSION_GRANTED;}
 public static boolean notify(Context c,String channel,int id,String title,String body){return notify(c,channel,id,title,body,null);}
 public static boolean notify(Context c,String channel,int id,String title,String body,String screen){if(!canNotify(c))return false;try{ensureChannels(c);Intent open=new Intent(c,MainActivity.class);if(screen!=null&&!screen.isEmpty())open.putExtra("open_screen",screen);open.setData(android.net.Uri.parse("mygkmaster://open/"+(screen==null?"home":screen)+"/"+id));open.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);PendingIntent pi=PendingIntent.getActivity(c,id,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);Notification n=new Notification.Builder(c,channel).setSmallIcon(android.R.drawable.stat_notify_sync).setContentTitle(title).setContentText(body).setStyle(new Notification.BigTextStyle().bigText(body)).setContentIntent(pi).setAutoCancel(true).setSound(null).setOnlyAlertOnce(true).build();NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);if(nm==null)return false;nm.notify(id,n);return true;}catch(Exception ignored){return false;}}
 public static void cancelNotification(Context c,int id){try{NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);if(nm!=null)nm.cancel(id);}catch(Exception ignored){}}
 public static void scheduleAll(Context c){
  scheduleUpdate(c);scheduleDaily(c);scheduleRevision(c);scheduleBackup(c);}
 // Exact-ish alarm: exact when the user granted SCHEDULE_EXACT_ALARM,
 // otherwise a 15-minute window (never a crash, never silent loss).
 static void setAlarm(Context c,long at,PendingIntent pi){
  AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
  if(am==null)return;
  try{
   if(Build.VERSION.SDK_INT>=31&&am.canScheduleExactAlarms())
    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi);
   else if(Build.VERSION.SDK_INT>=31)
    am.setWindow(AlarmManager.RTC_WAKEUP,at,15*60000L,pi);
   else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi);
  }catch(Exception e){
   try{am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi);}
   catch(Exception ignored){}}}
 static PendingIntent dailyPi(Context c){
  return PendingIntent.getBroadcast(c,7103,
   new Intent(c,Receivers.Daily.class),
   PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
 static PendingIntent backupPi(Context c){
  return PendingIntent.getBroadcast(c,7105,
   new Intent(c,Receivers.AutoBackup.class),
   PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
 /** Silent automatic backup every night 9:00 pm Asia/Dhaka, app open
  *  or closed (alarm + boot re-arm). No notification. If tonight's
  *  9:00 pm was missed (phone off / app updated), one catch-up run is
  *  armed a minute from now, unless an attempt already happened. */
 public static void scheduleBackup(Context c){
  AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
  if(am==null)return;
  if(sp(c).getString("backup_folder_uri","").isEmpty()){
   am.cancel(backupPi(c));return;}
  long now=System.currentTimeMillis();
  long at=nextDaily21(now);
  Calendar cal=Calendar.getInstance(dhaka());cal.setTimeInMillis(now);
  cal.set(Calendar.HOUR_OF_DAY,21);cal.set(Calendar.MINUTE,0);
  cal.set(Calendar.SECOND,0);cal.set(Calendar.MILLISECOND,0);
  long today21=cal.getTimeInMillis();
  long lastTry=Math.max(sp(c).getLong("backup_last_ms",0),
   sp(c).getLong("backup_last_error_ms",0));
  if(today21<=now&&lastTry<today21)at=now+60000L; // missed: catch up
  setAlarm(c,at,backupPi(c));}
 static PendingIntent revisionPi(Context c){
  return PendingIntent.getBroadcast(c,7104,
   new Intent(c,Receivers.Revision.class),
   PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
 /** Next fixed 9:00 pm Asia/Dhaka (no setting — standing rule). */
 public static long nextDaily21(long now){
  Calendar cal=Calendar.getInstance(TimeZone.getTimeZone("Asia/Dhaka"));
  cal.setTimeInMillis(now);
  cal.set(Calendar.HOUR_OF_DAY,21);cal.set(Calendar.MINUTE,0);
  cal.set(Calendar.SECOND,0);cal.set(Calendar.MILLISECOND,0);
  if(cal.getTimeInMillis()<=now)cal.add(Calendar.DAY_OF_YEAR,1);
  return cal.getTimeInMillis();}
 public static long daily21ForDate(String date){
  try{SimpleDateFormat f=new SimpleDateFormat("yyyy-MM-dd HH:mm",Locale.US);
   f.setTimeZone(TimeZone.getTimeZone("Asia/Dhaka"));
   return f.parse(date+" 21:00").getTime();}
  catch(Exception e){return 0;}}
 public static void scheduleDaily(Context c){
  AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
  if(am==null)return;
  if(!notifications(c)||!sp(c).getBoolean("intro_done",false)){
   am.cancel(dailyPi(c));return;}
  long now=System.currentTimeMillis();
  long at=nextDaily21(now);
  // A pending batch whose 9:00 pm already passed delivers promptly;
  // a future pending batch pulls the alarm to its own 9:00 pm.
  try{org.json.JSONArray pend=new org.json.JSONArray(
    sp(c).getString("daily_pending_notif","[]"));
   for(int i=0;i<pend.length();i++){
    org.json.JSONObject o=pend.optJSONObject(i);if(o==null)continue;
    long due=daily21ForDate(o.optString("date"));
    if(due>0&&due<=now)at=Math.min(at,now+(canNotify(c)?30000L:6*3600000L));
    else if(due>now)at=Math.min(at,due);}
  }catch(Exception ignored){}
  setAlarm(c,at,dailyPi(c));}
 public static void scheduleRevision(Context c){
  AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
  if(am==null)return;
  if(!notifications(c)||!sp(c).getBoolean("revision_reminders",true)
    ||!sp(c).getBoolean("intro_done",false)){
   am.cancel(revisionPi(c));return;}
  long now=System.currentTimeMillis();long next=Long.MAX_VALUE;
  try{org.json.JSONArray a=new org.json.JSONArray(
    sp(c).getString("revision_queue","[]"));
   for(int i=0;i<a.length();i++){
    org.json.JSONObject e=a.optJSONObject(i);if(e==null)continue;
    long due=e.optLong("due");
    if(due>0&&due<next)next=due;}
  }catch(Exception ignored){}
  if(next==Long.MAX_VALUE){am.cancel(revisionPi(c));return;}
  setAlarm(c,next<=now?now+(canNotify(c)?30000L:6*3600000L):next,revisionPi(c));}
 /** Append an in-app notification entry (dedupe by action).
  *  Returns true if the entry exists after the call. */
 public static boolean addInAppNotif(Context c,String type,String action,
   String titleBn,String titleEn,String bodyBn,String bodyEn){
  if(!notifications(c))return false;
  try{
   org.json.JSONArray del=new org.json.JSONArray(
    sp(c).getString("notif_deleted","[]"));
   for(int i=0;i<del.length();i++)
    if(action!=null&&action.equals(del.optString(i)))return true;
   org.json.JSONArray a=new org.json.JSONArray(
    sp(c).getString("notif_list","[]"));
   for(int i=0;i<a.length();i++){
    org.json.JSONObject o=a.optJSONObject(i);
    if(o!=null&&action!=null&&action.equals(o.optString("action")))
     return true;}
   org.json.JSONObject o=new org.json.JSONObject();
   o.put("id",System.currentTimeMillis());
   o.put("ts",System.currentTimeMillis());
   o.put("type",type);o.put("action",action==null?"":action);
   o.put("titleBn",titleBn);o.put("titleEn",titleEn);
   o.put("bodyBn",bodyBn);o.put("bodyEn",bodyEn);o.put("read",false);
   org.json.JSONArray na=new org.json.JSONArray();na.put(o);
   for(int i=0;i<Math.min(99,a.length());i++)na.put(a.get(i));
   sp(c).edit().putString("notif_list",na.toString()).commit();
   return true;
  }catch(Exception e){return false;}}
 public static void scheduleUpdate(Context c){scheduleUpdate(c,false);}
 public static void scheduleUpdate(Context c,boolean force){
  AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);if(am==null)return;
  PendingIntent pi=PendingIntent.getBroadcast(c,7102,new Intent(c,Receivers.Update.class),
   PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  if(!autoUpdate(c)){am.cancel(pi);sp(c).edit().remove("next_update_alarm").apply();return;}
  long now=System.currentTimeMillis();
  long existing=sp(c).getLong("next_update_alarm",0);
  // Do not push the alarm forward on every app open, or it would never fire.
  if(!force&&existing>now+30000&&existing<now+20*60000L)return;
  long at=now+15*60000L;
  sp(c).edit().putLong("next_update_alarm",at).apply();
  try{am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi);}
  catch(Exception e){try{am.set(AlarmManager.RTC_WAKEUP,at,pi);}catch(Exception ignored){}}}
}
