package com.mashrafe.mygkmaster;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/**
 * Shared backup engine used by the UI and by the silent 9:00 pm
 * (Asia/Dhaka) alarm receiver, so a closed app still backs up.
 *
 * Corruption guard: the JSON carries a SHA-256 checksum of its data
 * keys; a new backup is first written to a temp file in the chosen
 * folder and read back + verified, the previous valid backup is kept
 * as MyGKMaster-backup.prev.json, and only then is the main file
 * replaced and read back + verified again. If the main write fails,
 * the previous valid content is written back. A restore whose
 * checksum does not match is rejected before anything changes.
 * Old flat backups (no checksum) still restore.
 */
public class Backup{
 static final String MAIN="MyGKMaster-backup.json";
 static final String PREV="MyGKMaster-backup.prev.json";
 static final String TMP="MyGKMaster-backup.tmp.json";
 static final int MAX_BYTES=5*1024*1024;
 private static final Object LOCK=new Object();

 public static boolean isTransientKey(String k){
  return k.startsWith("lock_")||k.startsWith("pending_")
   ||k.startsWith("backup_")||k.startsWith("meta_")
   ||k.startsWith("daily_notif_")||k.equals("daily_known_max_serial")
   ||k.equals("daily_pending_notif")||k.equals("notif_deleted")
   ||k.equals("p_photo")
   ||k.startsWith("update_snooze")||k.equals("notified_version")
   ||k.equals("last_update_attempt")||k.equals("last_update_check")
   ||k.equals("next_update_alarm")||k.equals("bank_etag")
   ||k.equals("daily_etag")||k.equals("bank_cache_appcode")
   ||k.equals("daily_cache_appcode");}

 static boolean excluded(String k){
  return isTransientKey(k)||k.equals("p_email")||k.equals("p_phone")
   ||k.equals("p_district")||k.equals("p_bio")||k.startsWith("voice_")
   ||k.startsWith("_");}

 public static JSONObject dataJson(Context c)throws Exception{
  JSONObject o=new JSONObject();
  for(Map.Entry<String,?> e:Prefs.sp(c).getAll().entrySet()){
   if(excluded(e.getKey()))continue;
   Object v=e.getValue();
   if(v instanceof String&&((String)v).length()>2*1024*1024)continue;
   if(v instanceof String||v instanceof Boolean||v instanceof Integer
     ||v instanceof Long||v instanceof Float)o.put(e.getKey(),v);}
  return o;}

 /** Canonical form (sorted keys, meta keys excluded) for checksum. */
 static String canonical(JSONObject o)throws Exception{
  List<String> keys=new ArrayList<>();
  Iterator<String> it=o.keys();
  while(it.hasNext()){String k=it.next();if(!k.startsWith("_"))keys.add(k);}
  Collections.sort(keys);
  StringBuilder b=new StringBuilder();
  for(String k:keys)b.append(k).append('=')
   .append(JSONObject.quote(String.valueOf(o.get(k)))).append('\n');
  return b.toString();}

 public static String sha256(String s)throws Exception{
  StringBuilder h=new StringBuilder();
  for(byte x:MessageDigest.getInstance("SHA-256")
      .digest(s.getBytes(StandardCharsets.UTF_8)))
   h.append(String.format(Locale.US,"%02x",x));
  return h.toString();}

 public static String dataHash(JSONObject data)throws Exception{
  return sha256(canonical(data));}

 public static String backupJson(Context c){
  try{
   JSONObject o=dataJson(c);
   o.put("_backup_app","MyGKMaster");
   o.put("_backup_time",System.currentTimeMillis());
   o.put("_checksum",dataHash(o));
   return o.toString(1);
  }catch(Exception e){return "{}";}}

 /** Validate a backup string; returns the parsed object or throws.
  *  Checks size, shape, known keys, value types and (when present)
  *  the checksum, so a corrupt or foreign file never restores. */
 public static JSONObject validate(String s)throws Exception{
  if(s==null||s.length()>MAX_BYTES)throw new Exception("too large");
  JSONObject o=new JSONObject(s);
  if(o.length()>300)throw new Exception("too many keys");
  String app=o.optString("_backup_app","");
  if(!app.isEmpty()&&!app.equals("MyGKMaster"))
   throw new Exception("other app");
  String sum=o.optString("_checksum","");
  if(!sum.isEmpty()&&!sum.equals(dataHash(o)))
   throw new Exception("checksum mismatch");
  String[] longKeys={"points","last_day","member_since"};
  String[] intKeys={"played","answered","correct_total","best","perfect",
   "streak","accent","quiz_timer_secs","quiz_cut_per","model_count",
   "model_cut_per","model_total_secs","notif_ach_baseline","pdf_exports",
   "weak_practice_done","daily_practice_done","revision_practice_done"};
  String[] boolKeys={"bn","sound","vibrate","notifications","auto_update",
   "intro_done","revision_reminders","revision_seeded_v1"};
  int known=0;
  for(String k:longKeys)if(o.has(k)){known++;
   if(!(o.get(k)instanceof Number)||o.optLong(k,-1)<0)
    throw new Exception("bad "+k);}
  for(String k:intKeys)if(o.has(k)){known++;
   if(!(o.get(k)instanceof Number)||o.optInt(k,-1)<0)
    throw new Exception("bad "+k);}
  for(String k:boolKeys)if(o.has(k)){known++;
   if(!(o.get(k)instanceof Boolean))throw new Exception("bad "+k);}
  if(o.has("p_name")||o.has("cat_stats")||o.has("quiz_history"))known++;
  if(known==0)throw new Exception("not a backup");
  return o;}

 public static boolean folderWritable(Context c){
  String u=Prefs.sp(c).getString("backup_folder_uri","");
  if(u.isEmpty())return false;
  for(UriPermission p:c.getContentResolver().getPersistedUriPermissions())
   if(p.getUri().toString().equals(u)&&p.isWritePermission())return true;
  return false;}

 static Uri fileInFolder(Context c,Uri tree,String name,boolean create)
   throws Exception{
  String treeId=DocumentsContract.getTreeDocumentId(tree);
  Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(
   tree,treeId);
  try(Cursor cur=c.getContentResolver().query(children,new String[]{
    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
    OpenableColumns.DISPLAY_NAME},null,null,null)){
   if(cur!=null)while(cur.moveToNext())
    if(name.equals(cur.getString(1)))
     return DocumentsContract.buildDocumentUriUsingTree(
      tree,cur.getString(0));}
  if(!create)return null;
  Uri parent=DocumentsContract.buildDocumentUriUsingTree(tree,treeId);
  return DocumentsContract.createDocument(c.getContentResolver(),parent,
   "application/json",name);}

 static String readCapped(Context c,Uri u)throws Exception{
  try(InputStream in=c.getContentResolver().openInputStream(u)){
   if(in==null)throw new Exception("cannot open");
   ByteArrayOutputStream out=new ByteArrayOutputStream();
   byte[] buf=new byte[32768];int n;
   while((n=in.read(buf))>0){
    if(out.size()+n>MAX_BYTES)throw new Exception("too large");
    out.write(buf,0,n);}
   return new String(out.toByteArray(),StandardCharsets.UTF_8);}}

 static void writeUri(Context c,Uri u,String text)throws Exception{
  OutputStream o=null;
  try{o=c.getContentResolver().openOutputStream(u,"wt");}
  catch(Exception e){o=null;}
  if(o==null)o=c.getContentResolver().openOutputStream(u,"w");
  if(o==null)throw new Exception("cannot open for write");
  try{o.write(text.getBytes(StandardCharsets.UTF_8));o.flush();}
  finally{o.close();}}

 /** Write the automatic backup now. Silent: never notifies.
  *  Returns true only after the written file is read back valid. */
 public static boolean writeBackup(Context c,boolean force){
  synchronized(LOCK){
   SharedPreferences sp=Prefs.sp(c);
   String folder=sp.getString("backup_folder_uri","");
   if(folder.isEmpty())return false;
   try{
    if(!folderWritable(c))throw new Exception("permission lost");
    JSONObject data=dataJson(c);
    String hash=dataHash(data);
    Uri tree=Uri.parse(folder);
    if(!force&&hash.equals(sp.getString("backup_last_hash",""))
      &&sp.getLong("backup_last_ms",0)>0){
     // Unchanged — but only skip if the file is really still there.
     Uri existing=fileInFolder(c,tree,MAIN,false);
     if(existing!=null)return true;}
    JSONObject o=new JSONObject(data.toString());
    o.put("_backup_app","MyGKMaster");
    o.put("_backup_time",System.currentTimeMillis());
    o.put("_checksum",hash);
    String json=o.toString(1);
    validate(json); // never write something we could not restore
    Uri main=fileInFolder(c,tree,MAIN,true);
    if(main==null)throw new Exception("no backup file");
    String prevContent=null;
    try{String cur=readCapped(c,main);validate(cur);prevContent=cur;}
    catch(Exception ignored){} // first/corrupt main: nothing to keep
    // 1) temp file, read back and verify before touching main
    Uri tmp=fileInFolder(c,tree,TMP,true);
    if(tmp==null)throw new Exception("no temp file");
    writeUri(c,tmp,json);
    JSONObject back=validate(readCapped(c,tmp));
    if(!hash.equals(back.optString("_checksum","")))
     throw new Exception("temp verify failed");
    // 2) keep the previous valid backup beside the new one
    if(prevContent!=null&&!prevContent.equals(json)){
     try{Uri prev=fileInFolder(c,tree,PREV,true);
      if(prev!=null){writeUri(c,prev,prevContent);
       validate(readCapped(c,prev));}}
     catch(Exception ignored){}}
    // 3) replace main, read back and verify; roll back on failure
    try{
     writeUri(c,main,json);
     JSONObject mb=validate(readCapped(c,main));
     if(!hash.equals(mb.optString("_checksum","")))
      throw new Exception("main verify failed");
    }catch(Exception e){
     if(prevContent!=null)
      try{writeUri(c,main,prevContent);}catch(Exception ignored){}
     throw e;}
    try{DocumentsContract.deleteDocument(c.getContentResolver(),tmp);}
    catch(Exception ignored){}
    sp.edit().putString("backup_file_uri",main.toString())
     .putString("backup_last_hash",hash)
     .putLong("backup_last_ms",System.currentTimeMillis())
     .remove("backup_last_error_ms").commit();
    return true;
   }catch(Exception e){
    sp.edit().putLong("backup_last_error_ms",
     System.currentTimeMillis()).commit();
    return false;}}}
}
