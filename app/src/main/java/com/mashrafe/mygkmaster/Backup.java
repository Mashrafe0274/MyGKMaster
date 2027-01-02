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
 * ONE file only: MyGKMaster-backup.json in the chosen folder.
 * Every backup (manual Refresh, daily 9:00 pm auto, resume/pause)
 * overwrites that same file in place — no new timestamp file is
 * created and nothing is deleted per backup, so Google Drive does
 * not keep showing upload notifications for new files.
 *
 * Corruption guard inside that single file: format 2 keeps two
 * slots — the newest backup and the previous good backup — each
 * with its own SHA-256 checksum. The new data is fully validated
 * in memory before the file is opened for writing; after writing,
 * the file is read back and verified (active slot checksum + time
 * must match). If the write or the verify fails, the previous
 * file content (kept in memory) is written back, so the previous
 * good backup stays restorable. If the newest slot is ever found
 * corrupt at restore time, the older valid slot is used instead.
 *
 * Migration: old flat backups (with or without checksum, whatever
 * the file name — including old timestamp-named files and the old
 * .prev/.tmp side files) still restore, and their data becomes
 * the previous slot of the single file on the next backup. The
 * old .prev/.tmp side files are removed once, only after the
 * single file has been written and verified, leaving exactly one
 * backup file in the folder.
 */
public class Backup{
 static final String MAIN="MyGKMaster-backup.json";
 // Legacy side files from older versions: read for migration,
 // removed once after a verified single-file write, never created.
 static final String PREV="MyGKMaster-backup.prev.json";
 static final String TMP="MyGKMaster-backup.tmp.json";
 public static final int MAX_BYTES=10*1024*1024;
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

 /** Validate one flat backup object (data keys + meta keys).
  *  Checks shape, known keys, value types and (when present) the
  *  checksum, so a corrupt or foreign backup never restores. */
 static JSONObject validateFlat(JSONObject o)throws Exception{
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

 /** All valid slots in a backup text, newest first, each returned
  *  as a flat object (data + _backup_app/_backup_time/_checksum).
  *  Accepts format 2 (two slots in the single file; a corrupt
  *  newest slot falls back to the older valid slot) and every old
  *  flat backup, whatever its file name was. Throws if no slot
  *  is valid. */
 static List<JSONObject> validSlots(String s)throws Exception{
  if(s==null||s.length()>MAX_BYTES)throw new Exception("too large");
  JSONObject root=new JSONObject(s);
  JSONArray slots=root.optJSONArray("_slots");
  if(slots==null){ // old flat backup (migration / timestamp file)
   List<JSONObject> one=new ArrayList<>();
   one.add(validateFlat(root));
   return one;}
  String app=root.optString("_backup_app","");
  if(!app.isEmpty()&&!app.equals("MyGKMaster"))
   throw new Exception("other app");
  if(slots.length()==0||slots.length()>4)
   throw new Exception("bad slots");
  List<JSONObject> out=new ArrayList<>();
  for(int i=0;i<slots.length();i++){
   try{
    JSONObject slot=slots.getJSONObject(i);
    JSONObject data=slot.getJSONObject("data");
    JSONObject flat=new JSONObject(data.toString());
    flat.put("_backup_app","MyGKMaster");
    flat.put("_backup_time",slot.optLong("_backup_time",0));
    String sum=slot.optString("_checksum","");
    if(sum.isEmpty())throw new Exception("slot has no checksum");
    flat.put("_checksum",sum);
    out.add(validateFlat(flat)); // checksum must match the data
   }catch(Exception ignored){/* corrupt slot: keep the others */}}
  if(out.isEmpty())throw new Exception("no valid slot");
  // The active (newest written) slot first when it is valid,
  // otherwise newest valid slot by time — a corrupt newest slot
  // never hides the previous good backup.
  final String active=root.optString("_active_checksum","");
  Collections.sort(out,(a,b)->{
   boolean aa=active.equals(a.optString("_checksum",""));
   boolean bb=active.equals(b.optString("_checksum",""));
   if(aa!=bb)return aa?-1:1;
   return Long.compare(b.optLong("_backup_time",0),
    a.optLong("_backup_time",0));});
  return out;}

 /** Validate a backup string; returns the newest valid slot as a
  *  flat object, or throws. Old flat/timestamp backups and the
  *  single-file two-slot format both restore through this. */
 public static JSONObject validate(String s)throws Exception{
  return validSlots(s).get(0);}

 /** Build the single-file format-2 text: new slot + previous good
  *  slot (dropped only if the file would exceed the size cap).
  *  The result is validated before it is ever written. */
 static String wrapperJson(JSONObject data,long time,String hash,
   JSONObject prevSlot)throws Exception{
  JSONObject slot=new JSONObject();
  slot.put("_backup_time",time);
  slot.put("_checksum",hash);
  slot.put("data",new JSONObject(data.toString()));
  JSONObject root=new JSONObject();
  root.put("_backup_app","MyGKMaster");
  root.put("_backup_format",2);
  root.put("_backup_time",time);
  root.put("_active_checksum",hash);
  JSONArray slots=new JSONArray();
  slots.put(slot);
  if(prevSlot!=null){
   JSONObject prev=new JSONObject();
   prev.put("_backup_time",prevSlot.optLong("_backup_time",0));
   String ps=prevSlot.optString("_checksum","");
   if(ps.isEmpty())ps=dataHash(prevSlot);
   prev.put("_checksum",ps);
   JSONObject pd=new JSONObject(prevSlot.toString());
   Iterator<String> it=pd.keys();
   List<String> meta=new ArrayList<>();
   while(it.hasNext()){String k=it.next();
    if(k.startsWith("_"))meta.add(k);}
   for(String k:meta)pd.remove(k);
   prev.put("data",pd);
   slots.put(prev);}
  root.put("_slots",slots);
  String json=root.toString(1);
  if(json.length()>MAX_BYTES&&slots.length()>1){
   slots.remove(1);
   json=root.toString(1);}
  // Never write something we could not restore: the active slot
  // of the exact text must validate back to the new data.
  JSONObject back=validate(json);
  if(!hash.equals(back.optString("_checksum",""))
    ||back.optLong("_backup_time",0)!=time)
   throw new Exception("new backup does not validate");
  return json;}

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

 /** Write the automatic backup now, overwriting the one single
  *  backup file in place. Silent: never notifies. Returns true
  *  only after the written file is read back and verified. */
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
    Uri main=fileInFolder(c,tree,MAIN,false);
    if(!force&&hash.equals(sp.getString("backup_last_hash",""))
      &&sp.getLong("backup_last_ms",0)>0
      &&sp.getInt("backup_format",0)==2){
     // Unchanged and already the single-file format — but only
     // skip if the file is really still there. No write at all,
     // so Drive sees no upload.
     if(main!=null)return true;}
    // Read the previous good backup BEFORE touching anything.
    String prevContent=null;   // exact old file text, for rollback
    JSONObject prevSlot=null;  // previous good data, kept in-file
    if(main!=null){
     try{
      String cur=readCapped(c,main);
      List<JSONObject> slots=validSlots(cur);
      prevContent=cur;
      for(JSONObject s:slots)
       if(!hash.equals(s.optString("_checksum",""))){
        prevSlot=s;break;}
      if(prevSlot==null&&slots.size()>1)prevSlot=slots.get(1);
     }catch(Exception ignored){}} // first/corrupt main: see legacy
    // Migration: an old .prev/.tmp side file may hold the only
    // previous good backup. Read-only here; removed once below,
    // after the single file is written and verified.
    Uri legacyPrev=null,legacyTmp=null;
    try{legacyPrev=fileInFolder(c,tree,PREV,false);}
    catch(Exception ignored){}
    try{legacyTmp=fileInFolder(c,tree,TMP,false);}
    catch(Exception ignored){}
    if(prevSlot==null){
     for(Uri legacy:new Uri[]{legacyPrev,legacyTmp}){
      if(legacy==null)continue;
      try{
       for(JSONObject s:validSlots(readCapped(c,legacy)))
        if(!hash.equals(s.optString("_checksum",""))){
         prevSlot=s;break;}
      }catch(Exception ignored){}
      if(prevSlot!=null)break;}}
    // Validate the complete new file text in memory first; if
    // anything is wrong, the existing file is never opened.
    long now=System.currentTimeMillis();
    String json=wrapperJson(data,now,hash,prevSlot);
    if(main==null)main=fileInFolder(c,tree,MAIN,true);
    if(main==null)throw new Exception("no backup file");
    // Overwrite the same file, read back and verify; on any
    // failure write the previous good content back so it stays
    // restorable.
    try{
     writeUri(c,main,json);
     JSONObject mb=validate(readCapped(c,main));
     if(!hash.equals(mb.optString("_checksum",""))
       ||mb.optLong("_backup_time",0)!=now)
      throw new Exception("main verify failed");
    }catch(Exception e){
     if(prevContent!=null)
      try{writeUri(c,main,prevContent);
       validate(readCapped(c,main));}catch(Exception ignored){}
     throw e;}
    // One-time migration cleanup: the single verified file now
    // holds both slots, so the old side files go away and the
    // folder keeps exactly one backup file. Never per backup —
    // once they are gone this does nothing.
    for(Uri legacy:new Uri[]{legacyPrev,legacyTmp})
     if(legacy!=null)
      try{DocumentsContract.deleteDocument(
       c.getContentResolver(),legacy);}catch(Exception ignored){}
    sp.edit().putString("backup_file_uri",main.toString())
     .putString("backup_last_hash",hash)
     .putLong("backup_last_ms",System.currentTimeMillis())
     .putInt("backup_format",2)
     .remove("backup_last_error_ms").commit();
    return true;
   }catch(Exception e){
    sp.edit().putLong("backup_last_error_ms",
     System.currentTimeMillis()).commit();
    return false;}}}
}
