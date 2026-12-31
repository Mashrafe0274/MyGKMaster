package com.mashrafe.mygkmaster;
import android.app.*;import android.content.*;import android.graphics.*;import android.graphics.drawable.*;
import android.media.*;import android.net.Uri;import android.os.*;import android.provider.Settings;
import android.text.*;import android.view.*;import android.widget.*;
import android.window.OnBackInvokedDispatcher;
import org.json.*;import java.io.*;import java.net.*;import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;import java.text.SimpleDateFormat;import java.util.*;

public class MainActivity extends Activity{
 // ---------- palette ----------
 int BG,CARD,CARD2,TEXT,MUTED,ACCENT,ONACC,BORDER,GOOD,BAD;
 static final int[] ACCENTS={0xFFD4AF37,0xFF10B981,0xFF14B8A6,0xFF8B5CF6,0xFFEC4899,0xFF38BDF8};
 static final String[] ACCENT_NAMES={"Amber","Emerald","Teal","Purple","Pink","Sky"};
 void palette(){String th=Prefs.theme(this);ACCENT=ACCENTS[Math.min(ACCENTS.length-1,Math.max(0,Prefs.accent(this)))];ONACC=0xFF1A1405;
  if(th.equals("light")){BG=0xFFFFF8E7;CARD=0xFFFFFFFF;CARD2=0xFFFFF1CF;TEXT=0xFF123524;MUTED=0xFF5C6B5A;BORDER=0xFFD9C58A;}
  else if(th.equals("mid")){BG=0xFF14352A;CARD=0xFF1C4636;CARD2=0xFF24543F;TEXT=0xFFFFF8E7;MUTED=0xFFC9D6C5;BORDER=0xFF3E7A5C;}
  else{BG=0xFF02140C;CARD=0xFF07301E;CARD2=0xFF0B4229;TEXT=0xFFFFF8E7;MUTED=0xFFC9BFA3;BORDER=0xFF1E5C3F;}
  GOOD=0xFF22C55E;BAD=0xFFEF4444;}
 boolean bn(){return Prefs.bn(this);}
 String t(String b,String e){return bn()?b:e;}
 String num(long v){return Prefs.fmt(this,v);}
 SharedPreferences sp(){return Prefs.sp(this);}
 int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+0.5f);}

 // ---------- questions ----------
 static class Q{String catBn,catEn,qBn,qEn,exp,expEn;String[] bn,en;
  Q(JSONObject o)throws Exception{catBn=o.getString("catBn");catEn=o.optString("catEn",catBn);
   qBn=o.getString("qBn");qEn=o.optString("qEn",qBn);exp=o.optString("exp","");expEn=o.optString("expEn","");
   bn=arr(o.getJSONArray("bn"));en=o.has("en")?arr(o.getJSONArray("en")):bn;}
  static String[] arr(JSONArray a)throws Exception{String[] r=new String[a.length()];
   for(int i=0;i<a.length();i++)r[i]=a.getString(i);return r;}
  String exp(boolean b){return b?exp:(expEn.isEmpty()?exp:expEn);}
  String cat(boolean b){return b?catBn:catEn;} String q(boolean b){return b?qBn:qEn;}
  String[] opts(boolean b){return b?bn:en;}}
 static final String[][] CATS={
  {"বাংলাদেশ","Bangladesh","🇧🇩"},{"বিশ্ব","World","🌍"},{"বিজ্ঞান","Science","🔬"},
  {"খেলা","Sports","⚽"},{"ইতিহাস","History","🏛️"},{"সাহিত্য","Literature","📚"},
  {"সাধারণ","General","🧠"},{"ইসলাম","Islam","🕌"},{"সাম্প্রতিক বাংলাদেশ","Recent Bangladesh","🔥"},
  {"সাম্প্রতিক বিশ্ব","Recent World","🌐"},{"প্রযুক্তি","Technology","💻"},
  {"কঠিন বিজ্ঞান","Hard Science","🧪"},{"বিশ্ব ভূগোল","World Geography","🗺️"},
  {"কঠিন সাহিত্য","Hard Literature","📖"},{"কঠিন সাধারণ","Hard General","🏆"},
  {"বাংলা","Bangla Language","অ"},{"English","English","🔤"},
  {"গণিত","Mathematics","➗"},{"ICT","ICT","🖥️"}};
 List<Q> allQ=new ArrayList<>(); boolean bankLoaded=false; long lastBankFetch=0;
 void loadBank(){if(bankLoaded)return;bankLoaded=true;
  try{InputStream in=getAssets().open("quiz-bank.json");parseBank(readAll(in));}catch(Exception ignored){}
  try{File f=new File(getFilesDir(),"quiz_bank_cache.json");
   if(f.exists())parseBank(readAll(new FileInputStream(f)));}catch(Exception ignored){}}
 String readAll(InputStream in)throws Exception{ByteArrayOutputStream b=new ByteArrayOutputStream();
  byte[] buf=new byte[16384];int n;while((n=in.read(buf))>0)b.write(buf,0,n);in.close();
  return b.toString("UTF-8");}
 synchronized void parseBank(String s){try{JSONArray a=new JSONObject(s).getJSONArray("questions");
  Map<String,Integer> idx=new HashMap<>();
  for(int i=0;i<allQ.size();i++){Q q=allQ.get(i);idx.put(q.qBn.trim()+"|"+q.qEn.trim().toLowerCase(Locale.US),i);}
  for(int i=0;i<a.length();i++){try{Q q=new Q(a.getJSONObject(i));
   if(q.bn.length!=4||q.en.length!=4||q.qBn.trim().isEmpty())continue;
   String k=q.qBn.trim()+"|"+q.qEn.trim().toLowerCase(Locale.US);
   if(idx.containsKey(k))allQ.set(idx.get(k),q); // remote correction wins
   else{idx.put(k,allQ.size());allQ.add(q);}}catch(Exception ignored){}}}catch(Exception ignored){}}
 synchronized List<Q> qSnapshot(){return new ArrayList<>(allQ);}
 interface BankCb{void done(boolean ok);}
 void fetchBank(){fetchBank(false,null);}
 void fetchBank(boolean force,BankCb cb){long now=System.currentTimeMillis();
  if(!force&&now-lastBankFetch<4*60*1000L)return;lastBankFetch=now;
  new Thread(()->{boolean ok=false;int before=allQ.size();
   try{HttpURLConnection c=(HttpURLConnection)new URL(
    "https://raw.githubusercontent.com/Mashrafe0274/MyGKMaster/main/quiz-bank.json").openConnection();
    c.setConnectTimeout(8000);c.setReadTimeout(12000);c.setRequestProperty("User-Agent","MyGKMaster");
    if(c.getResponseCode()==200){String body=readAll(c.getInputStream());
     JSONArray qa=new JSONObject(body).getJSONArray("questions");
     int valid=0;for(int i=0;i<qa.length();i++){try{Q q=new Q(qa.getJSONObject(i));
       if(q.bn.length==4&&q.en.length==4)valid++;}catch(Exception ignored){}}
     if(valid>0&&valid>=qa.length()/2){parseBank(body);
      FileOutputStream o=new FileOutputStream(new File(getFilesDir(),"quiz_bank_cache.json"));
      o.write(body.getBytes(StandardCharsets.UTF_8));o.close();ok=true;}}
   }catch(Exception ignored){}
   if(!ok)lastBankFetch=0;
   final boolean fok=ok;
   runOnUiThread(()->{int added=allQ.size()-before;
    if(fok&&added>0)onNewQuestions(added,true);
    if(cb!=null)cb.done(fok);
    else if(allQ.size()>before&&(screen.equals("home")||screen.equals("cats")))show(screen);});
  }).start();}
 List<Q> catQ(String catBn){List<Q> r=new ArrayList<>();
  for(Q q:qSnapshot())if(q.catBn.equals(catBn))r.add(q);return r;}
 // ---------- category multi-select (Model Test / Quiz) ----------
 List<Q> catsQ(Set<String> cats){List<Q> r=new ArrayList<>();
  for(Q q:qSnapshot())if(cats.contains(q.catBn))r.add(q);return r;}
 Set<String> allCatKeys(){Set<String> r=new LinkedHashSet<>();
  for(String[] c:CATS)r.add(c[0]);return r;}
 boolean isAllCats(Set<String> cats){return cats.size()>=CATS.length
  &&cats.containsAll(allCatKeys());}
 String catsLabel(Set<String> cats){
  if(cats.isEmpty())return t("কোনো Category নয়","No category");
  if(isAllCats(cats))return t("সব Category","All Categories");
  List<String> names=new ArrayList<>();
  for(String[] c:CATS)if(cats.contains(c[0]))names.add(bn()?c[0]:c[1]);
  if(names.size()<=3)return String.join(" + ",names);
  return names.get(0)+" + "+names.get(1)+t(" + আরো "," + ")+num(names.size()-2)
   +t("টি Category"," more categories");}
 Set<String> savedCats(String key,String legacyKey){
  if(sp().contains(key)){Set<String> r=new LinkedHashSet<>();
   for(String[] c:CATS)if(prefSet(key).contains(c[0]))r.add(c[0]);return r;}
  String legacy=legacyKey==null?"":sp().getString(legacyKey,"");
  if(legacy==null||legacy.isEmpty())return allCatKeys();
  Set<String> r=new LinkedHashSet<>();r.add(legacy);return r;}
 String catsJson(Set<String> cats){
  List<String> ordered=new ArrayList<>();
  for(String[] c:CATS)if(cats.contains(c[0]))ordered.add(c[0]);
  return new JSONArray(ordered).toString();}
 // Checkbox grid: All Categories + Select All / Deselect All + one
 // checkbox per category (with its question count). onChange re-renders
 // the caller's summary; this box re-renders itself.
 void fillCatPicker(LinearLayout box,Set<String> selected,Runnable onChange){
  box.removeAllViews();
  LinearLayout top=row();
  top.addView(chip((isAllCats(selected)?"☑ ":"☐ ")
   +t("সব Category","All Categories"),isAllCats(selected),
   ()->{selected.clear();selected.addAll(allCatKeys());
    fillCatPicker(box,selected,onChange);onChange.run();}));
  box.addView(top);
  LinearLayout acts=row();
  acts.addView(chip(t("☑ সব Select","☑ Select All"),false,
   ()->{selected.clear();selected.addAll(allCatKeys());
    fillCatPicker(box,selected,onChange);onChange.run();}));
  acts.addView(chip(t("☐ সব বাদ","☐ Deselect All"),false,
   ()->{selected.clear();fillCatPicker(box,selected,onChange);onChange.run();}));
  box.addView(acts);
  for(int i=0;i<CATS.length;i+=2){LinearLayout r=row();
   for(int j=i;j<Math.min(i+2,CATS.length);j++){String[] c=CATS[j];
    boolean sel=selected.contains(c[0]);
    r.addView(chip((sel?"☑ ":"☐ ")+c[2]+" "+(bn()?c[0]:c[1])
     +" ("+num(catQ(c[0]).size())+")",sel,
     ()->{if(selected.contains(c[0]))selected.remove(c[0]);
      else selected.add(c[0]);
      fillCatPicker(box,selected,onChange);onChange.run();}));}
   if(r.getChildCount()<2){View spc=new View(this);
    spc.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));r.addView(spc);}
   box.addView(r);}}

 // ---------- daily updates ----------
 static class DItem{String id,date,catBn,catEn,titleBn,titleEn,qBn,qEn,aBn,aEn,
   detailBn,detailEn,source;String[] bn,en;int serial;
  DItem(JSONObject o)throws Exception{id=o.getString("id");date=o.getString("date");
   serial=o.optInt("serial",0);
   catBn=o.optString("catBn","সাম্প্রতিক বাংলাদেশ");catEn=o.optString("catEn","Recent Bangladesh");
   titleBn=o.optString("titleBn",o.optString("qBn",""));titleEn=o.optString("titleEn",titleBn);
   qBn=o.optString("qBn",titleBn);qEn=o.optString("qEn",qBn);
   bn=o.has("bn")?Q.arr(o.getJSONArray("bn")):new String[0];
   en=o.has("en")?Q.arr(o.getJSONArray("en")):bn;
   aBn=o.optString("aBn","");if(aBn.isEmpty()&&bn.length>0)aBn=bn[0];
   aEn=o.optString("aEn","");if(aEn.isEmpty()&&en.length>0)aEn=en[0];if(aEn.isEmpty())aEn=aBn;
   detailBn=o.optString("detailBn","");detailEn=o.optString("detailEn",detailBn);
   source=o.optString("source","");}
  String title(boolean b){return b?titleBn:titleEn;}
  String q(boolean b){return b?qBn:qEn;} String a(boolean b){return b?aBn:aEn;}
  String detail(boolean b){return b?detailBn:detailEn;}
  String cat(boolean b){return b?catBn:catEn;}}
 List<DItem> dailyItems=new ArrayList<>();boolean dailyLoaded=false;long lastDailyFetch=0;
 void loadDaily(){if(dailyLoaded)return;dailyLoaded=true;
  try{parseDaily(readAll(getAssets().open("daily-updates.json")));}catch(Exception ignored){}
  try{File f=new File(getFilesDir(),"daily_cache.json");
   if(f.exists())parseDaily(readAll(new FileInputStream(f)));}catch(Exception ignored){}
  sortDaily();}
 void sortDaily(){assignSerials();
  Collections.sort(dailyItems,(a,b)->a.serial!=b.serial
   ?Integer.compare(b.serial,a.serial):b.date.compareTo(a.date));}
 // Serial: oldest item = 1 at the bottom, newest on top; each new day's
 // batch continues the serial. Items without a serial (older cache or a
 // batch that forgot it) get the next serials in date order.
 void assignSerials(){int max=0;List<DItem> missing=new ArrayList<>();
  for(DItem d:dailyItems){if(d.serial>max)max=d.serial;if(d.serial<=0)missing.add(d);}
  Collections.sort(missing,(a,b)->a.date.compareTo(b.date));
  for(DItem d:missing)d.serial=++max;}
 int dailyMaxSerial(){int m=0;for(DItem d:dailyItems)if(d.serial>m)m=d.serial;return m;}
 synchronized int parseDaily(String s){int added=0;try{
  JSONArray a=new JSONObject(s).getJSONArray("items");
  Map<String,Integer> idx=new HashMap<>();
  for(int i=0;i<dailyItems.size();i++)idx.put(dailyItems.get(i).id,i);
  for(int i=0;i<a.length();i++){try{DItem d=new DItem(a.getJSONObject(i));
   if(d.id.isEmpty()||!d.date.matches("\\d{4}-\\d{2}-\\d{2}"))continue;
   if(idx.containsKey(d.id)){DItem old=dailyItems.get(idx.get(d.id));
    if(d.serial<=0)d.serial=old.serial;dailyItems.set(idx.get(d.id),d);}
   else{idx.put(d.id,dailyItems.size());dailyItems.add(d);added++;}}catch(Exception ignored){}}
  sortDaily();}catch(Exception ignored){}return added;}
 String latestDailyDate(){String m="";synchronized(this){
  for(DItem d:dailyItems)if(d.date.compareTo(m)>0)m=d.date;}return m;}
 long bdDay(){return (System.currentTimeMillis()+6*3600000L)/86400000L;}
 interface DailyCb{void done(boolean ok,int added);}
 void fetchDaily(){fetchDaily(false,null);}
 void fetchDaily(boolean force,DailyCb cb){long now=System.currentTimeMillis();
  if(!force&&now-lastDailyFetch<4*60*1000L){if(cb!=null)cb.done(true,0);return;}
  lastDailyFetch=now;
  new Thread(()->{boolean ok=false;int added=0;
   try{HttpURLConnection c=(HttpURLConnection)new URL(
    "https://raw.githubusercontent.com/Mashrafe0274/MyGKMaster/main/daily-updates.json").openConnection();
    c.setConnectTimeout(8000);c.setReadTimeout(12000);
    c.setRequestProperty("User-Agent","MyGKMaster");
    if(c.getResponseCode()==200){String body=readAll(c.getInputStream());
     JSONArray ia=new JSONObject(body).getJSONArray("items");
     int valid=0;for(int i=0;i<ia.length();i++){try{DItem d=new DItem(ia.getJSONObject(i));
       if(!d.id.isEmpty()&&d.date.matches("\\d{4}-\\d{2}-\\d{2}"))valid++;}catch(Exception ignored){}}
     if(valid>0&&valid>=ia.length()/2){added=parseDaily(body);
      FileOutputStream o=new FileOutputStream(new File(getFilesDir(),"daily_cache.json"));
      o.write(body.getBytes(StandardCharsets.UTF_8));o.close();ok=true;}}
   }catch(Exception ignored){}
   if(!ok)lastDailyFetch=0;
   final boolean fok=ok;final int fadded=added;
   runOnUiThread(()->{if(fok&&fadded>0)onNewDaily(fadded);
    if(cb!=null)cb.done(fok,fadded);
    else if(fadded>0&&(screen.equals("home")||screen.equals("daily")))show(screen);});
  }).start();}
 void onNewDaily(int added){int top=dailyMaxSerial();
  addNotif("daily_update","daily:"+dailyItems.size(),
   "🗞️ +"+added+"টি নতুন তথ্য যোগ হয়েছে","🗞️ +"+added+" new info items added",
   "নং "+Math.max(1,top-added+1)+"–"+top+" • মোট "+dailyItems.size()+
    "টি তথ্য। চাপ দিলে নতুন তথ্যগুলো উপরে দেখাবে।",
   "No. "+Math.max(1,top-added+1)+"–"+top+" • "+dailyItems.size()+
    " items in total. Tap to see the new items on top.",true);}
 Set<String> prefSet(String key){Set<String> r=new HashSet<>();
  try{JSONArray a=new JSONArray(sp().getString(key,"[]"));
   for(int i=0;i<a.length();i++)r.add(a.getString(i));}catch(Exception ignored){}
  return r;}
 void savePrefSet(String key,Set<String> set){
  sp().edit().putString(key,new JSONArray(new ArrayList<>(set)).toString()).apply();}
 int dailyUnread(){Set<String> read=prefSet("daily_read");int n=0;
  for(DItem d:dailyItems)if(!read.contains(d.id))n++;return n;}

 // ---------- ui helpers ----------
 LinearLayout root,content;FrameLayout frame;String screen="home";boolean unlocked=false;
 // Back navigation: history of previous screens. Back always returns to
 // the exact previous screen (tabs and Home included); the app exits
 // only when Back is pressed on Home with an empty history.
 ArrayDeque<String> backStack=new ArrayDeque<>();boolean backNav=false;int introPage=0;
 int resCorrect=0,resTotal=0,resScore=0,resWrong=0,resBlank=0,resCutPer=0,resLevel=1;
 List<String> resReview=new ArrayList<>();boolean hasResult=false;
 TextView bannerTv;Views.PullScrollView mainScroll;boolean refreshing=false;int refreshSeq=0;
 Views.PullSpinner pullSpinner;
 TextView tv(String s,float sp,int col,boolean bold){TextView v=new TextView(this);v.setText(s);
  v.setTextSize(sp);v.setTextColor(col);if(bold)v.setTypeface(Typeface.DEFAULT_BOLD);
  v.setIncludeFontPadding(true);v.setLineSpacing(dp(2),1.15f);return v;}
 TextView tv(String s,float sp,int col){return tv(s,sp,col,false);}
 GradientDrawable gd(int fill,int stroke,float rad){GradientDrawable g=new GradientDrawable();
  g.setColor(fill);g.setCornerRadius(dp(rad));if(stroke!=0)g.setStroke(dp(1),stroke);return g;}
 LinearLayout card(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);
  l.setBackground(gd(CARD,BORDER,15));l.setPadding(dp(13),dp(12),dp(13),dp(12));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
  lp.setMargins(dp(14),dp(6),dp(14),dp(6));l.setLayoutParams(lp);return l;}
 Button btn(String s,int fill,int fg){Button b=new Button(this);b.setText(s);b.setTextColor(fg);
  b.setTextSize(14.5f);b.setTypeface(Typeface.DEFAULT_BOLD);b.setAllCaps(false);
  b.setMinHeight(dp(48));b.setMinimumHeight(dp(48));b.setMinWidth(0);b.setMinimumWidth(0);
  b.setBackground(gd(fill,fill==CARD?BORDER:0,13));b.setPadding(dp(12),dp(9),dp(12),dp(9));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
  lp.setMargins(dp(0),dp(4),dp(0),dp(4));b.setLayoutParams(lp);return b;}
 LinearLayout setupSection(LinearLayout parent,String title){
  LinearLayout sec=new LinearLayout(this);sec.setOrientation(LinearLayout.VERTICAL);
  sec.setBackground(gd(CARD2,BORDER,14));sec.setPadding(dp(12),dp(10),dp(12),dp(10));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
  lp.setMargins(0,dp(5),0,dp(5));sec.setLayoutParams(lp);
  TextView h=tv(title,14.5f,ACCENT,true);h.setPadding(0,0,0,dp(5));sec.addView(h);
  parent.addView(sec);return sec;}
 LinearLayout summaryCard(LinearLayout parent,TextView main,TextView sub){
  LinearLayout sec=new LinearLayout(this);sec.setOrientation(LinearLayout.VERTICAL);
  sec.setBackground(gd(CARD,ACCENT,14));sec.setPadding(dp(13),dp(10),dp(13),dp(10));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
  lp.setMargins(0,dp(6),0,dp(5));sec.setLayoutParams(lp);
  sec.addView(main);sec.addView(sub);parent.addView(sec);return sec;}
 Button accentBtn(String s){return btn(s,ACCENT,ONACC);}
 Button ghostBtn(String s){return btn(s,CARD,TEXT);}
 void addBtn(LinearLayout p,String s,boolean primary,Runnable r){Button b=primary?accentBtn(s):ghostBtn(s);
  b.setOnClickListener(v->r.run());p.addView(b);}
 LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);
  l.setGravity(Gravity.CENTER_VERTICAL);return l;}
 TextView arrowView(){TextView a=tv("›",18,MUTED,true);a.setGravity(Gravity.CENTER);
  a.setLayoutParams(new LinearLayout.LayoutParams(dp(24),-2));return a;}
 TextView rowIcon(String icon,float size){TextView i=tv(icon,size,TEXT);
  i.setGravity(Gravity.CENTER);i.setLayoutParams(new LinearLayout.LayoutParams(dp(32),-2));return i;}
 LinearLayout.LayoutParams fullRow(){return new LinearLayout.LayoutParams(-1,-2);}
 void section(LinearLayout p,String s){TextView v=tv(s,16,TEXT,true);
  v.setPadding(dp(16),dp(14),dp(16),dp(4));p.addView(v);}
 EditText input(String hint,boolean password){EditText e=new EditText(this);e.setHint(hint);
  e.setTextColor(TEXT);e.setHintTextColor(MUTED);e.setTextSize(14);e.setMinHeight(0);
  e.setBackground(gd(CARD,BORDER,12));e.setPadding(dp(11),dp(8),dp(11),dp(8));
  if(password)e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
  lp.setMargins(0,dp(5),0,dp(5));e.setLayoutParams(lp);return e;}
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 Dialog dialog(View body){Dialog d=new Dialog(this);
  ScrollView sv=new ScrollView(this);LinearLayout box=new LinearLayout(this);
  box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(16),dp(14),dp(16),dp(14));
  box.setBackground(gd(CARD,ACCENT,20));box.addView(body);sv.addView(box);
  d.setContentView(sv);if(d.getWindow()!=null){d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
   d.getWindow().setLayout((int)(getResources().getDisplayMetrics().widthPixels*0.94),-2);}
  return d;}
 void confirm(String title,String msg,Runnable yes){LinearLayout b=new LinearLayout(this);
  b.setOrientation(LinearLayout.VERTICAL);b.addView(tv(title,18,TEXT,true));
  TextView m=tv(msg,15,MUTED);m.setPadding(0,dp(8),0,dp(6));b.addView(m);
  Dialog d=dialog(b);LinearLayout r=row();
  Button no=ghostBtn(t("বাতিল","Cancel"));no.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
  no.setOnClickListener(v->d.dismiss());r.addView(no);
  Button y=accentBtn(t("হ্যাঁ","Yes"));y.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
  y.setOnClickListener(v->{d.dismiss();yes.run();});r.addView(y);b.addView(r);d.show();}
 void info(String title,String msg){LinearLayout b=new LinearLayout(this);
  b.setOrientation(LinearLayout.VERTICAL);b.addView(tv(title,18,TEXT,true));
  TextView m=tv(msg,15,TEXT);m.setPadding(0,dp(8),0,dp(6));b.addView(m);
  Dialog d=dialog(b);addBtn(b,t("বন্ধ করুন","Close"),true,d::dismiss);d.show();}

 // ---------- lifecycle ----------
 Handler handler=new Handler(Looper.getMainLooper());
 Runnable bankTick=new Runnable(){public void run(){fetchBank();fetchDaily();handler.postDelayed(this,5*60*1000L);}};
 protected void onCreate(Bundle s){super.onCreate(s);palette();loadBank();loadDaily();
  // Predictive back (Android 13+): route the system back gesture/button
  // through the same onBackPressed() history logic below.
  if(Build.VERSION.SDK_INT>=33)getOnBackInvokedDispatcher()
   .registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT,
    ()->onBackPressed());
  Prefs.ensureChannels(this);Prefs.scheduleAll(this);
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
    !=android.content.pm.PackageManager.PERMISSION_GRANTED)
   requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},7);
  buildScaffold();ensureDailyNotifications();
  String open=getIntent()==null?null:getIntent().getStringExtra("open_screen");
  if(open!=null&&!open.isEmpty())pendingOpen=open;
  if(!sp().getBoolean("intro_done",false))showIntro(0);
  else if(hasLock()&&!unlocked)showLock();
  else openPendingOrHome();
  showSplash();}
 boolean splashShowing=false;Runnable splashTick=null;View splashView=null;
 void showSplash(){if(frame==null||splashShowing)return;splashShowing=true;
  LinearLayout ov=new LinearLayout(this);splashView=ov;ov.setOrientation(LinearLayout.VERTICAL);
  ov.setGravity(Gravity.CENTER);ov.setBackgroundColor(BG);ov.setPadding(dp(32),dp(32),dp(32),dp(32));
  ov.setClickable(true);ov.setFocusable(true);
  ov.setContentDescription(t("Welcome — এগিয়ে যেতে tap করুন","Welcome — tap to continue"));
  Views.Logo logo=new Views.Logo(this,ACCENT);
  LinearLayout.LayoutParams llp=new LinearLayout.LayoutParams(dp(104),dp(104));
  llp.gravity=Gravity.CENTER_HORIZONTAL;logo.setLayoutParams(llp);ov.addView(logo);
  TextView name=tv("My GK Master",30,ACCENT,true);name.setGravity(Gravity.CENTER);
  name.setPadding(0,dp(16),0,dp(2));ov.addView(name);
  TextView wel=tv(t("স্বাগতম!","Welcome!"),18,TEXT,true);wel.setGravity(Gravity.CENTER);ov.addView(wel);
  TextView tag=tv(t("জ্ঞান বাড়ান, Master হোন","Grow knowledge, be a Master"),14,MUTED);
  tag.setGravity(Gravity.CENTER);tag.setPadding(0,dp(4),0,dp(26));ov.addView(tag);
  FrameLayout track=new FrameLayout(this);track.setBackground(gd(CARD2,BORDER,3));
  LinearLayout.LayoutParams tlp=new LinearLayout.LayoutParams(dp(220),dp(6));
  tlp.gravity=Gravity.CENTER_HORIZONTAL;track.setLayoutParams(tlp);
  View fill=new View(this);fill.setBackground(gd(ACCENT,0,3));
  fill.setLayoutParams(new FrameLayout.LayoutParams(0,-1));track.addView(fill);ov.addView(track);
  TextView skip=tv(t("এগিয়ে যেতে tap করুন","Tap to continue"),12.5f,MUTED);
  skip.setGravity(Gravity.CENTER);skip.setPadding(0,dp(16),0,0);ov.addView(skip);
  frame.addView(ov,new FrameLayout.LayoutParams(-1,-1));
  logo.setAlpha(0f);logo.setScaleX(0.82f);logo.setScaleY(0.82f);
  logo.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(650).start();
  name.setAlpha(0f);name.setTranslationY(dp(14));
  name.animate().alpha(1f).translationY(0).setStartDelay(180).setDuration(550).start();
  wel.setAlpha(0f);wel.animate().alpha(1f).setStartDelay(380).setDuration(550).start();
  final long start=System.currentTimeMillis();final long dur=4500;
  Runnable[] tick=new Runnable[1];
  tick[0]=()->{if(!splashShowing)return;
   float f=Math.min(1f,(System.currentTimeMillis()-start)/(float)dur);
   FrameLayout.LayoutParams flp=(FrameLayout.LayoutParams)fill.getLayoutParams();
   flp.width=Math.round(dp(220)*f);fill.setLayoutParams(flp);
   if(f>=1f)finishSplash(ov);else handler.postDelayed(tick[0],45);};
  splashTick=tick[0];handler.postDelayed(tick[0],45);
  ov.setOnClickListener(v->finishSplash(ov));}
 void finishSplash(View ov){if(!splashShowing)return;splashShowing=false;splashView=null;
  if(splashTick!=null)handler.removeCallbacks(splashTick);
  ov.animate().alpha(0f).scaleX(1.04f).scaleY(1.04f).setDuration(320)
   .withEndAction(()->{if(frame!=null)frame.removeView(ov);maybeUpdatePopup();}).start();}
 String pendingOpen=null;
 void openPendingOrHome(){String o=pendingOpen;pendingOpen=null;
  if(o==null||o.isEmpty()){show("home");return;}
  // App-update notification tap: home + the update popup at once
  // (force: the user tapped it, so it shows even if auto-check is off).
  if(o.equals("app_update")){show("home");
   handler.postDelayed(()->{updatePopupShown=false;maybeUpdatePopup(true);},350);
   return;}
  if(o.equals("daily")){dailyFilter="unread";dailyQuery="";}
  show(o);}
 protected void onNewIntent(android.content.Intent i){super.onNewIntent(i);setIntent(i);
  String open=i==null?null:i.getStringExtra("open_screen");
  if(open!=null&&!open.isEmpty()){pendingOpen=open;
   if(sp().getBoolean("intro_done",false)&&(!hasLock()||unlocked))openPendingOrHome();}}
 protected void onResume(){super.onResume();fetchBank();fetchDaily();
  ensureDailyNotifications();
  String pend=UpdateChecker.pendingVersion(this);
  if(!pend.isEmpty())onUpdateAvailable(pend);
  // Entering/resuming: a known newer version pops up IMMEDIATELY
  // (no waiting for the network, no snooze — Cancel only closes it
  // for this visit). The fresh check runs right behind it; a 45s
  // throttle only stops rapid foreground/background flips from
  // hammering GitHub into its rate limit.
  updatePopupShown=false;
  if(sp().getBoolean("auto_update",true)&&sp().getBoolean("intro_done",false)&&(!hasLock()||unlocked)){
   maybeUpdatePopup();
   if(System.currentTimeMillis()-sp().getLong("last_update_attempt",0)>45000L)
    UpdateChecker.check(this,false,(st,msg)->runOnUiThread(this::maybeUpdatePopup));}
  if(quizActive&&screen.equals("quiz")&&pausedAt>0){long el=(System.currentTimeMillis()-pausedAt)/1000;
   if(modelMode)modelSecsLeft=(int)Math.max(0,modelSecsLeft-el);
   else if(!answered)timeLeft=(int)Math.max(0,timeLeft-el);
   resumedQuestion=!answered;startTimer();}
  pausedAt=0;handler.removeCallbacks(bankTick);handler.postDelayed(bankTick,5*60*1000L);}
 long pausedAt=0;
 protected void onPause(){super.onPause();handler.removeCallbacks(bankTick);
  pausedAt=System.currentTimeMillis();stopTimer();saveQuizState();}
 protected void onStart(){super.onStart();
  if(pausedAt>0&&hasLock()&&unlocked&&System.currentTimeMillis()-pausedAt>60000){
   unlocked=false;if(sp().getBoolean("intro_done",false))showLock();}}
 // Record where we came from so Back can return to the exact previous
 // screen — for every destination, Home and bottom tabs included.
 // Going Home never clears history; only Back on Home with an empty
 // history exits. Lock/intro are never a previous screen: they map to
 // Home only when the destination is not Home itself (deep link after
 // unlock backs to Home, then exits).
 void pushBack(String from,String to){
  if(backNav||from==null||to==null)return;
  String f=(from.equals("lock")||from.equals("intro"))?"home":from;
  if(f.equals(to))return; // refresh / filter / same-screen re-render
  if(!backStack.isEmpty()&&backStack.peek().equals(f))return; // dedupe
  backStack.push(f);
  while(backStack.size()>50)backStack.removeLast();}
 void goBackScreen(String s){backNav=true;try{show(s);}finally{backNav=false;}}
 public void onBackPressed(){
  if(splashShowing&&splashView!=null){finishSplash(splashView);return;}
  if(drawerOpen){closeDrawer();return;}
  if(screen.equals("lock"))return; // lock cannot be bypassed, never exits
  if(screen.equals("intro")){if(introPage>0)showIntro(introPage-1);return;}
  if(screen.equals("quiz")){saveQuizState();stopTimer();}
  while(!backStack.isEmpty()){
   String prev=backStack.pop();
   if(prev.equals(screen)||prev.equals("lock")||prev.equals("intro"))continue;
   if(prev.equals("quiz")&&!quizActive&&!sp().contains("saved_quiz"))continue;
   if(prev.equals("practice")&&practiceQ==null)continue;
   if(prev.equals("result")&&!hasResult)continue;
   goBackScreen(prev);return;}
  // History empty: exit only from Home; from any other screen go
  // straight Home (no history pushed), so the next Back exits.
  if(screen.equals("home"))super.onBackPressed();
  else goBackScreen("home");}

 void buildScaffold(){palette();root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
  root.setBackgroundColor(BG);
  LinearLayout top=row();top.setPadding(dp(10),dp(10),dp(10),dp(6));
  boolean gatedTop=screen.equals("intro")||screen.equals("lock");
  if(!gatedTop){TextView menu=tv("☰",19,TEXT,true);menu.setGravity(Gravity.CENTER);
   menu.setBackground(gd(CARD,BORDER,12));menu.setClickable(true);menu.setFocusable(true);
   menu.setContentDescription(t("Menu — সব Feature","Menu — all features"));
   LinearLayout.LayoutParams mlp=new LinearLayout.LayoutParams(dp(36),dp(36));
   mlp.setMargins(0,0,dp(6),0);menu.setLayoutParams(mlp);
   menu.setOnClickListener(v->openDrawer());top.addView(menu);}
  Views.Logo logo=new Views.Logo(this,ACCENT);logo.setLayoutParams(new LinearLayout.LayoutParams(dp(32),dp(32)));
  top.addView(logo);
  LinearLayout tt=new LinearLayout(this);tt.setOrientation(LinearLayout.VERTICAL);
  tt.setPadding(dp(7),0,dp(2),0);
  TextView appTitle=tv("My GK Master",15,TEXT,true);
  appTitle.setSingleLine(true);appTitle.setEllipsize(TextUtils.TruncateAt.END);
  tt.addView(appTitle);
  TextView appSub=tv(t("জ্ঞান বাড়ান, Master হোন","Grow knowledge, be a Master"),10.5f,MUTED);
  appSub.setSingleLine(true);appSub.setEllipsize(TextUtils.TruncateAt.END);
  tt.addView(appSub);
  top.addView(tt,new LinearLayout.LayoutParams(0,-2,1));
  boolean gated=screen.equals("intro")||screen.equals("lock");
  if(!gated){
   top.addView(topIcon("🔍",t("Search — প্রশ্ন ও category খুঁজুন","Search questions and categories"),
    ()->show("search")));
   top.addView(topIcon("🔔",t("Notification — নতুন প্রশ্ন, update ও reminder",
    "Notifications — new questions, updates and reminders"),()->show("notifications")));
   FrameLayout prof=avatarView(34,CARD,TEXT);
   prof.setContentDescription(t("Profile খুলুন","Open Profile"));
   prof.setOnClickListener(v->show("profile"));
   LinearLayout.LayoutParams plp=new LinearLayout.LayoutParams(dp(34),dp(34));
   plp.setMargins(dp(5),0,0,0);prof.setLayoutParams(plp);top.addView(prof);}
  root.addView(top);
  bannerTv=tv("",13,ONACC,true);bannerTv.setGravity(Gravity.CENTER);
  bannerTv.setBackgroundColor(ACCENT);bannerTv.setPadding(dp(12),dp(7),dp(12),dp(7));
  bannerTv.setVisibility(View.GONE);root.addView(bannerTv);
  Views.PullScrollView sv=new Views.PullScrollView(this);mainScroll=sv;
  sv.pullEnabled=screen.equals("home")||screen.equals("cats")||screen.equals("daily");
  sv.setPullListener((dy,release)->onPull(dy,release));
  content=new LinearLayout(this);
  content.setOrientation(LinearLayout.VERTICAL);content.setPadding(0,dp(4),0,dp(16));
  sv.addView(content);
  FrameLayout wrap=new FrameLayout(this);
  wrap.addView(sv,new FrameLayout.LayoutParams(-1,-1));
  pullSpinner=new Views.PullSpinner(this,CARD,ACCENT,BORDER);
  FrameLayout.LayoutParams slp=new FrameLayout.LayoutParams(dp(44),dp(44));
  slp.gravity=Gravity.TOP|Gravity.CENTER_HORIZONTAL;slp.topMargin=dp(6);
  pullSpinner.setLayoutParams(slp);
  pullSpinner.setContentDescription(t("Refresh হচ্ছে","Refreshing"));
  if(refreshing){pullSpinner.setAlpha(1f);pullSpinner.setTranslationY(dp(14));
   pullSpinner.setSpinning(true);}
  else{pullSpinner.setAlpha(0f);pullSpinner.setTranslationY(-dp(56));
   pullSpinner.setVisibility(View.INVISIBLE);}
  wrap.addView(pullSpinner);
  root.addView(wrap,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout nav=row();nav.setBackground(gd(CARD,BORDER,0));nav.setPadding(dp(6),0,dp(6),0);
  nav.setClipChildren(false);nav.setClipToPadding(false);
  root.setClipChildren(false);root.setClipToPadding(false);
  String[][] items={{"home","🏠",t("হোম","Home")},{"daily","🗞️",t("আপডেট","Update")},
   {"exam","🎓",t("পরীক্ষা","Exam")},
   {"stats","📊",t("পরিসংখ্যান","Stats")},{"profile","👤",t("প্রোফাইল","Profile")}};
  for(String[] it:items){
   boolean sel=screen.equals(it[0])||(it[0].equals("exam")&&(screen.equals("cats")||screen.equals("quiz")||screen.equals("study")||screen.equals("saved")||screen.equals("history")||screen.equals("pdf")||screen.equals("result")))||(it[0].equals("profile")&&screen.equals("settings"));
   if(it[0].equals("exam")){
    // Centre Exam tab: raised circular highlighted button above the bar,
    // label clear underneath, whole column tappable.
    FrameLayout c=new FrameLayout(this);c.setClipChildren(false);c.setClipToPadding(false);
    c.setContentDescription(it[2]);c.setClickable(true);c.setFocusable(true);
    FrameLayout circle=new FrameLayout(this);
    circle.setBackground(gd(ACCENT,sel?ONACC:BORDER,27));
    circle.setElevation(dp(8));
    TextView ic=tv(it[1],24,ONACC);ic.setGravity(Gravity.CENTER);
    circle.addView(ic,new FrameLayout.LayoutParams(-1,-1));
    FrameLayout.LayoutParams clp=new FrameLayout.LayoutParams(dp(54),dp(54));
    clp.gravity=Gravity.TOP|Gravity.CENTER_HORIZONTAL;circle.setLayoutParams(clp);
    circle.setTranslationY(-dp(18));c.addView(circle);
    TextView lb=tv(it[2],11,ACCENT,true);lb.setSingleLine(true);lb.setGravity(Gravity.CENTER);
    FrameLayout.LayoutParams llp=new FrameLayout.LayoutParams(-1,-2);
    llp.gravity=Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL;llp.bottomMargin=dp(7);
    lb.setLayoutParams(llp);c.addView(lb);
    View ind=new View(this);ind.setBackground(gd(sel?ACCENT:0x00000000,0,2));
    FrameLayout.LayoutParams ilp=new FrameLayout.LayoutParams(dp(22),dp(3));
    ilp.gravity=Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL;ilp.bottomMargin=dp(2);
    ind.setLayoutParams(ilp);c.addView(ind);
    c.setOnClickListener(v->show(it[0]));
    nav.addView(c,new LinearLayout.LayoutParams(0,dp(64),1));
   }else{
    LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.VERTICAL);
    c.setGravity(Gravity.CENTER);c.setPadding(dp(2),dp(4),dp(2),dp(4));
    c.setContentDescription(it[2]);
    if(sel)c.setBackground(gd(ACCENT,0,14));
    TextView ic=tv(it[1],16,sel?ONACC:TEXT);ic.setGravity(Gravity.CENTER);c.addView(ic);
    TextView lb=tv(it[2],10.5f,sel?ONACC:MUTED,true);lb.setSingleLine(true);lb.setGravity(Gravity.CENTER);c.addView(lb);
    c.setOnClickListener(v->show(it[0]));
    nav.addView(c,new LinearLayout.LayoutParams(0,dp(64),1));}}
  if(!gated)root.addView(nav,new LinearLayout.LayoutParams(-1,dp(64)));
  frame=new FrameLayout(this);frame.setClipChildren(false);frame.setClipToPadding(false);
  frame.addView(root,new FrameLayout.LayoutParams(-1,-1));setContentView(frame);}
 FrameLayout topIcon(String icon,String desc,Runnable r){
  FrameLayout f=new FrameLayout(this);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(36),dp(36));
  lp.setMargins(dp(5),0,0,0);f.setLayoutParams(lp);
  f.setBackground(gd(CARD,BORDER,18));f.setContentDescription(desc);
  f.setClickable(true);f.setFocusable(true);
  TextView ic=tv(icon,17,TEXT);ic.setGravity(Gravity.CENTER);
  f.addView(ic,new FrameLayout.LayoutParams(-1,-1));
  if(icon.equals("🔔")){int unread=unreadNotifs();
   if(unread>0){TextView badge=tv(unread>9?"9+":num(unread),10,0xFFFFFFFF,true);
    badge.setGravity(Gravity.CENTER);badge.setBackground(gd(BAD,0,10));
    badge.setPadding(dp(4),0,dp(4),0);
    FrameLayout.LayoutParams blp=new FrameLayout.LayoutParams(-2,dp(16));
    blp.gravity=Gravity.TOP|Gravity.END;f.addView(badge,blp);}}
  f.setOnClickListener(v->r.run());return f;}
 boolean drawerOpen=false;View drawerOverlay=null;
 void closeDrawer(){if(frame!=null&&drawerOverlay!=null)frame.removeView(drawerOverlay);drawerOverlay=null;drawerOpen=false;}
 void drawerItem(LinearLayout p,String icon,String label,Runnable r,View overlay){
  LinearLayout row=row();row.setPadding(dp(14),dp(9),dp(10),dp(9));
  row.addView(rowIcon(icon,16));
  TextView l=tv(label,14.5f,TEXT);l.setPadding(dp(6),0,dp(4),0);
  row.addView(l,new LinearLayout.LayoutParams(0,-2,1));
  row.setClickable(true);
  row.setOnClickListener(v->{closeDrawer();r.run();});
  p.addView(row,fullRow());}
 void drawerSection(LinearLayout p,String icon,String title,boolean expanded,
   String[][] items,Runnable[] actions,View overlay){
  LinearLayout head=row();head.setPadding(dp(10),dp(11),dp(10),dp(11));
  head.addView(rowIcon(icon,17));
  TextView l=tv(title,15.5f,ACCENT,true);l.setPadding(dp(6),0,dp(4),0);
  head.addView(l,new LinearLayout.LayoutParams(0,-2,1));
  TextView chev=tv(expanded?"▾":"▸",16,MUTED,true);chev.setGravity(Gravity.CENTER);
  chev.setLayoutParams(new LinearLayout.LayoutParams(dp(24),-2));head.addView(chev);
  LinearLayout kids=col();kids.setVisibility(expanded?View.VISIBLE:View.GONE);
  for(int i=0;i<items.length;i++)drawerItem(kids,items[i][0],items[i][1],actions[i],overlay);
  // Sections start collapsed; only tapping the arrow/sign expands/collapses.
  chev.setClickable(true);chev.setPadding(dp(8),dp(4),dp(8),dp(4));
  chev.setContentDescription(t("Sub-menu খুলুন/বন্ধ করুন","Expand/collapse sub-menu"));
  chev.setOnClickListener(v->{boolean open=kids.getVisibility()==View.VISIBLE;
   kids.setVisibility(open?View.GONE:View.VISIBLE);chev.setText(open?"▸":"▾");});
  p.addView(head,fullRow());p.addView(kids,fullRow());}
 void openDrawer(){if(frame==null||drawerOpen)return;drawerOpen=true;
  FrameLayout overlay=new FrameLayout(this);drawerOverlay=overlay;
  View scrim=new View(this);scrim.setBackgroundColor(0x99000000);
  scrim.setOnClickListener(v->closeDrawer());
  overlay.addView(scrim,new FrameLayout.LayoutParams(-1,-1));
  LinearLayout panel=col();panel.setBackground(gd(CARD,BORDER,0));
  panel.setPadding(dp(8),dp(14),dp(8),dp(16));
  LinearLayout head=row();head.setPadding(dp(8),0,dp(4),dp(6));
  LinearLayout ht=col();
  ht.addView(tv("My GK Master",17,TEXT,true));
  ht.addView(tv(t("সব Feature — tap করলেই সেখানে যাবেন","All features — tap to go there"),12,MUTED));
  head.addView(ht,new LinearLayout.LayoutParams(0,-2,1));
  TextView close=tv("✕",17,MUTED,true);close.setGravity(Gravity.CENTER);
  close.setLayoutParams(new LinearLayout.LayoutParams(dp(36),dp(36)));
  close.setContentDescription(t("Menu বন্ধ করুন","Close menu"));
  close.setOnClickListener(v->closeDrawer());head.addView(close);
  panel.addView(head,fullRow());
  ScrollView sv=new ScrollView(this);LinearLayout list=col();
  drawerSection(list,"🏠",t("হোম","Home"),false,
   new String[][]{{"🏠",t("হোম","Home")},{"📅",t("আজকের Quiz","Today's Quiz")},
    {"🔍",t("Search","Search")},{"🔔",t("Notification","Notifications")}},
   new Runnable[]{()->show("home"),this::startDaily,()->show("search"),()->show("notifications")},overlay);
  drawerSection(list,"🗞️",t("প্রতিদিনের আপডেট","Daily Update"),false,
   new String[][]{{"🗞️",t("প্রতিদিনের আপডেট","Daily Update")},
    {"📄",t("PDF Note Download","Download PDF Notes")}},
   new Runnable[]{()->show("daily"),this::pdfMenu},overlay);
  drawerSection(list,"🎓",t("পরীক্ষা","Exam"),false,
   new String[][]{{"🎓",t("পরীক্ষা বিভাগ","Exam Section")},
    {"🧠",t("MCQ — সব ক্যাটাগরি","MCQ — All Categories")},
    {"📚",t("বিষয়ভিত্তিক পড়া (Study)","Subject-wise Study")},
    {"📝",t("Model Test","Model Test")},
    {"🔁",t("সাপ্তাহিক Revision Test","Weekly Revision Test")},
    {"🗓️",t("মাসিক Revision Test","Monthly Revision Test")},
    {"🔖",t("Bookmark ও ভুল প্রশ্ন","Bookmarks & Wrong Questions")},
    {"🕌",t("ইসলামিক GK","Islamic GK")},{"🕘",t("History","History")},
    {"📄",t("PDF Note Download","Download PDF Notes")}},
   new Runnable[]{()->show("exam"),()->show("cats"),()->show("study"),this::modelTestSetup,()->revisionTest(7),()->revisionTest(30),
    ()->show("saved"),()->quizSetup(new String[]{"ইসলাম","Islam","🕌"}),
    ()->show("history"),this::pdfMenu},overlay);
  drawerSection(list,"📊",t("পরিসংখ্যান","Statistics"),false,
   new String[][]{{"📊",t("পরিসংখ্যান ও Achievements","Statistics & Achievements")},
    {"🕘",t("History","History")}},
   new Runnable[]{()->show("stats"),()->show("history")},overlay);
  drawerSection(list,"👤",t("প্রোফাইল ও সেটিংস","Profile & Settings"),false,
   new String[][]{{"👤",t("প্রোফাইল","Profile")},{"⚙️",t("সেটিংস","Settings")},
    {"🌟",t("সব Feature","All Features")},{"💾",t("Backup / Restore","Backup / Restore")},
    {"⬆️",t("App Update","App Update")},{"👨‍💻",t("Developer Info","Developer Info")},
    {"🐞",t("Bug Report","Bug Report")}},
   new Runnable[]{()->show("profile"),()->show("settings"),this::allFeatures,
    this::backupMenu,this::showUpdate,this::devInfo,this::bugReport},overlay);
  sv.addView(list);panel.addView(sv,new LinearLayout.LayoutParams(-1,0,1));
  int w=Math.min(dp(330),(int)(getResources().getDisplayMetrics().widthPixels*0.86));
  FrameLayout.LayoutParams plp=new FrameLayout.LayoutParams(w,-1);
  plp.gravity=Gravity.START;overlay.addView(panel,plp);
  frame.addView(overlay,new FrameLayout.LayoutParams(-1,-1));
  panel.setTranslationX(-w);panel.animate().translationX(0f).setDuration(220).start();}
 void show(String s){if(hasLock()&&!unlocked&&!s.equals("lock")){showLock();return;}if(quizActive&&!s.equals("quiz")){saveQuizState();stopTimer();}
  pushBack(screen,s); // Home/tab destinations record previous too
  screen=s;buildScaffold();content.removeAllViews();
  content.setAlpha(0f);content.setTranslationY(dp(10));
  content.animate().alpha(1f).translationY(0f).setDuration(220)
   .setInterpolator(new android.view.animation.DecelerateInterpolator(1.5f)).start();
  switch(s){case "cats":screenCats();break;case "stats":screenStats();break;
   case "profile":screenProfile();break;case "settings":screenSettings();break;
   case "search":screenSearch();break;
   case "notifications":screenNotifications();break;
   case "daily":screenDaily();break;
   case "history":screenHistory();break;
   case "exam":screenExam();break;
   case "study":screenStudy();break;
   case "saved":screenSaved();break;
   case "pdf":screenPdfList();break;
   case "quiz":restoreQuiz();break;
   case "practice":practiceAnswered=false;renderPractice();break;
   case "result":renderResult();break;default:screenHome();}
  // A check that finished during a quiz/lock/splash still pops up
  // the moment the user lands back on Home.
  if(s.equals("home"))handler.postDelayed(this::maybeUpdatePopup,350);}
 long points(){Object v=sp().getAll().get("points");return v instanceof Number?((Number)v).longValue():0;}
 int level(){return (int)(points()/500)+1;}

 // ---------- home ----------
 void statCard(LinearLayout r,String icon,String label,String val){
  LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.VERTICAL);
  c.setGravity(Gravity.CENTER);c.setBackground(gd(CARD,BORDER,16));c.setPadding(dp(6),dp(10),dp(6),dp(10));
  c.addView(tv(icon,17,TEXT));TextView v=tv(val,15,ACCENT,true);v.setGravity(Gravity.CENTER);c.addView(v);
  TextView l=tv(label,12,MUTED);l.setGravity(Gravity.CENTER);c.addView(l);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
  lp.setMargins(dp(5),dp(4),dp(5),dp(4));r.addView(c,lp);}
 void screenHome(){String name=sp().getString("p_name","");
  LinearLayout grow=row();grow.setPadding(dp(16),dp(8),dp(14),dp(2));
  TextView g=tv(name.isEmpty()?t("স্বাগতম! 👋","Welcome! 👋"):t("স্বাগতম, ","Welcome, ")+name+" 👋",18,TEXT,true);
  grow.addView(g,new LinearLayout.LayoutParams(0,-2,1));
  Button rf=btn(refreshing?t("🔄 হচ্ছে…","🔄 Refreshing…"):t("🔄 Refresh","🔄 Refresh"),ACCENT,ONACC);
  rf.setTextSize(13.5f);rf.setPadding(dp(12),dp(6),dp(12),dp(6));
  rf.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
  rf.setEnabled(!refreshing);rf.setAlpha(refreshing?0.6f:1f);
  rf.setOnClickListener(v->refreshHome());grow.addView(rf);content.addView(grow);
  TextView pullHint=tv(t("⬇ নিচে টেনেও Refresh করা যায়","⬇ Pull down to refresh too"),11.5f,MUTED);
  pullHint.setPadding(dp(16),0,dp(16),dp(2));content.addView(pullHint);
  LinearLayout r=row();r.setPadding(dp(10),0,dp(10),0);
  statCard(r,"⭐",t("Points","Points"),num(points()));
  statCard(r,"🎚️",t("Level","Level"),num(level()));
  statCard(r,"🔥",t("Streak (দিন)","Streak (days)"),num(sp().getInt("streak",0)));
  content.addView(r);
  LinearLayout hero=card();
  GradientDrawable hg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
   new int[]{0xFF0B4229,0xFF052E1B,0xFF02140C});
  hg.setCornerRadius(dp(18));hg.setStroke(dp(1),0xFFD4AF37);hero.setBackground(hg);
  hero.setElevation(dp(6));
  hero.addView(tv(t("🎯 গ্রেড ১০–২০ চাকরির MCQ প্রস্তুতি","🎯 Grade 10–20 Job MCQ Preparation"),16,0xFFFFD700,true));
  hero.addView(tv(t("প্রতিদিনের আপডেট পড়ুন, তারপর সেই তথ্য থেকে MCQ অনুশীলন করুন।",
   "Read the Daily Update, then practise MCQs from that info."),13.5f,0xFFE8DCC0));
  content.addView(hero);
  LinearLayout du=card();
  LinearLayout dur=row();
  dur.addView(rowIcon("🗞️",19));
  LinearLayout dut=col();dut.setPadding(dp(8),0,dp(6),0);
  dut.addView(tv(t("প্রতিদিনের আপডেট","Daily Update"),16,TEXT,true));
  dut.addView(tv(dailyItems.isEmpty()?t("নতুন তথ্য আসছে…","New info coming…")
   :t("সর্বশেষ: ","Latest: ")+dailyDateLabel(latestDailyDate())+" • "+
    num(dailyItems.size())+t("টি তথ্য (নং ১–"," items (No. 1–")+
    num(dailyMaxSerial())+")"+
    (dailyUnread()>0?t(" • "," • ")+num(dailyUnread())+t("টি পড়া হয়নি"," unread"):""),12.5f,MUTED));
  dur.addView(dut,new LinearLayout.LayoutParams(0,-2,1));
  dur.addView(arrowView());du.addView(dur,fullRow());
  if(!dailyItems.isEmpty()){DItem latest=dailyItems.get(0);for(DItem d:dailyItems)if(d.date.compareTo(latest.date)>0)latest=d;
   TextView lt=tv(latest.title(bn()),14,ACCENT,true);lt.setPadding(0,dp(7),0,0);du.addView(lt);}
  du.setOnClickListener(v->show("daily"));content.addView(du);
  LinearLayout feat=card();
  feat.addView(tv(t("🎓 পরীক্ষা","🎓 Exam"),16,ACCENT,true));
  menuRow(feat,"🎓",t("পরীক্ষা বিভাগ","Exam Section"),
   t("MCQ, Model Test, Revision, Bookmark, Islamic GK, History, PDF — সব এক জায়গায়",
     "MCQ, Model Test, Revision, Bookmarks, Islamic GK, History, PDF — all in one place"),
   ()->show("exam"));
  content.addView(feat);
  weakCard(content);
  LinearLayout daily=card();
  daily.addView(tv(t("📅 আজকের Quiz","📅 Today's Quiz"),16,ACCENT,true));
  daily.addView(tv(t("প্রতিদিন নতুন ১০টি প্রশ্ন — সব category মিলিয়ে।","10 fresh questions daily — mixed categories."),14,MUTED));
  addBtn(daily,t("▶ আজকের Quiz খেলুন","▶ Play Today's Quiz"),true,()->startDaily());
  content.addView(daily);
  if(sp().contains("saved_quiz")){LinearLayout c=card();
   c.addView(tv(t("⏸ মাঝপথে Quiz আছে","⏸ Quiz in progress"),16,TEXT,true));
   addBtn(c,t("▶ Continue Game","▶ Continue Game"),true,()->resumeSaved());
   addBtn(c,t("🆕 New Game","🆕 New Game"),false,()->{sp().edit().remove("saved_quiz").apply();show("home");});
   content.addView(c);}
  section(content,t("🧠 ক্যাটাগরি","🧠 Categories"));
  catGrid(content);
  LinearLayout info=card();
  info.addView(tv(t("মোট প্রশ্ন: ","Total questions: ")+num(allQ.size())+
   t("টি • প্রতি category-তে minimum ২,০০০ সঠিক প্রশ্নের লক্ষ্যে batch অনুযায়ী যোগ হচ্ছে, সাম্প্রতিক GK সঙ্গে সঙ্গে।",
     " • Growing in batches toward minimum 2,000 correct per category, current GK added immediately."),13,MUTED));
  content.addView(info);
  LinearLayout sc=card();
  menuRow(sc,"⚙️",t("সেটিংস","Settings"),
   t("ভাষা, Theme, Notification, Backup, সব Feature","Language, theme, notifications, backup, all features"),
   ()->show("settings"));
  content.addView(sc);}
 void screenExam(){section(content,t("🎓 পরীক্ষা","🎓 Exam"));
  LinearLayout intro=card();
  intro.addView(tv(t("পরীক্ষার সব প্রস্তুতি এক জায়গায় — MCQ, Model Test, Revision, Bookmark ও ভুল প্রশ্ন, Islamic GK, History আর PDF Note।",
   "All exam preparation in one place — MCQ, Model Test, Revision, bookmarks & wrong questions, Islamic GK, History and PDF notes."),13.5f,MUTED));
  content.addView(intro);
  LinearLayout mcq=card();
  mcq.addView(tv(t("🧠 MCQ","🧠 MCQ"),16,ACCENT,true));
  mcq.addView(tv(t("একটি বা একাধিক Category select করে Quiz খেলুন, বা সব Category বেছে নিন — প্রশ্ন শুধু select করা Category থেকেই আসবে।",
   "Select one or more categories, or All Categories — questions come only from the selected categories."),13.5f,MUTED));
  menuRow(mcq,"🧠",t("MCQ — Category select করে Quiz","MCQ — Quiz with category selection"),
   num(allQ.size())+t("টি প্রশ্ন • ১৯টি Category"," questions • 19 categories"),()->show("cats"));
  menuRow(mcq,"📚",t("বিষয়ভিত্তিক পড়া (Study)","Subject-wise Study"),
   t("উত্তর লুকানো, চাপ দিলে দেখা যায়","Tap to reveal answers"),()->show("study"));
  content.addView(mcq);
  section(content,t("🧠 ক্যাটাগরি বেছে Quiz","🧠 Choose a Category"));
  catGrid(content);
  LinearLayout feat=card();
  feat.addView(tv(t("🎓 পরীক্ষার প্রস্তুতি","🎓 Exam Preparation"),16,ACCENT,true));
  menuRow(feat,"📝",t("Model Test","Model Test"),
   t("Minimum ১০০ MCQ • ১০০ MCQ = ১ ঘণ্টা","Minimum 100 MCQs • 100 MCQs = 1 hour"),this::modelTestSetup);
  menuRow(feat,"🔁",t("সাপ্তাহিক Revision Test","Weekly Revision Test"),
   t("শেষ ৭ দিনের তথ্য থেকে","From the last 7 days of info"),()->revisionTest(7));
  menuRow(feat,"🗓️",t("মাসিক Revision Test","Monthly Revision Test"),
   t("শেষ ৩০ দিনের তথ্য থেকে","From the last 30 days of info"),()->revisionTest(30));
  menuRow(feat,"🔖",t("Bookmark ও ভুল প্রশ্ন","Bookmarks & Wrong Questions"),
   num(prefSet("q_bookmarks").size())+t("টি Bookmark • "," bookmarks • ")+
   num(prefSet("q_wrong").size())+t("টি ভুল প্রশ্ন"," wrong questions"),()->show("saved"));
  menuRow(feat,"🕌",t("ইসলামিক GK","Islamic GK"),
   num(catQ("ইসলাম").size())+t("টি প্রশ্ন"," questions"),
   ()->quizSetup(new String[]{"ইসলাম","Islam","🕌"}));
  menuRow(feat,"🕘",t("History","History"),
   t("কী কী যোগ হলো ও আপনার সম্পন্ন কাজ — date অনুযায়ী",
     "What was added and what you completed — date-wise"),()->show("history"));
  menuRow(feat,"📄",t("PDF Note Download","Download PDF Notes"),
   t("প্রতিদিনের আপডেট / Bookmark থেকে PDF","PDF from Daily Update / bookmarks"),this::pdfMenu);
  content.addView(feat);
  weakCard(content);}
 // ---------- home refresh (pull + button) ----------
 void showBanner(String msg,boolean autoHide){if(bannerTv==null)return;
  bannerTv.setText(msg);bannerTv.setVisibility(View.VISIBLE);
  if(autoHide)handler.postDelayed(()->{if(!refreshing&&bannerTv!=null)
   bannerTv.setVisibility(View.GONE);},2600);}
 void hideBanner(){if(bannerTv!=null)bannerTv.setVisibility(View.GONE);}
 void onPull(float dy,boolean release){
  if(!(screen.equals("home")||screen.equals("cats")||screen.equals("daily"))||refreshing||pullSpinner==null)return;
  float th=dp(80);float prog=Math.min(1f,dy/th);
  if(!release){pullSpinner.setVisibility(View.VISIBLE);
   pullSpinner.setAlpha(prog);
   float follow=-dp(56)+Math.min(dy*0.75f,dp(70)+Math.max(0,dy-th)*0.25f);
   pullSpinner.setTranslationY(follow);
   pullSpinner.setPull(prog,-90+prog*270);}
  else if(dy>=th)refreshHome();
  else{Views.PullSpinner sp=pullSpinner;
   sp.animate().translationY(-dp(56)).alpha(0f).setDuration(200)
    .withEndAction(()->sp.setVisibility(View.INVISIBLE)).start();}}
 void startSpinner(){if(pullSpinner==null)return;
  pullSpinner.setVisibility(View.VISIBLE);pullSpinner.setSpinning(true);
  pullSpinner.animate().translationY(dp(14)).alpha(1f).setDuration(200).start();}
 Map<String,Integer> catCounts(){Map<String,Integer> m=new HashMap<>();
  for(String[] c:CATS)m.put(c[0],0);
  for(Q q:allQ)if(m.containsKey(q.catBn))m.put(q.catBn,m.get(q.catBn)+1);return m;}
 void refreshHome(){if(refreshing)return;refreshing=true;final int seq=++refreshSeq;
  hideBanner();startSpinner();
  if(screen.equals("home")||screen.equals("cats")||screen.equals("daily"))show(screen);
  final Map<String,Integer> before=catCounts();final int beforeTotal=allQ.size();
  final boolean[] bankDone={false},updDone={false},bankOk={false},dailyDone={false},dailyOk={false};
  final int[] dailyAdded={0};
  final String[] updStatus={""};
  final Runnable[] finish=new Runnable[1];
  finish[0]=()->{if(bankDone[0]&&updDone[0]&&dailyDone[0])
   finishRefresh(seq,before,beforeTotal,bankOk[0]&&dailyOk[0],updStatus[0],dailyAdded[0]);};
  fetchBank(true,ok->{bankOk[0]=ok;bankDone[0]=true;finish[0].run();});
  fetchDaily(true,(ok,added)->{dailyOk[0]=ok;dailyAdded[0]=added;dailyDone[0]=true;finish[0].run();});
  UpdateChecker.check(this,true,(st,msg)->runOnUiThread(()->{
   updStatus[0]=st==null?"":st;updDone[0]=true;finish[0].run();}));
  handler.postDelayed(()->{if(refreshing&&seq==refreshSeq){
   if(!bankDone[0]){bankDone[0]=true;bankOk[0]=false;}
   if(!dailyDone[0]){dailyDone[0]=true;}
   if(!updDone[0]){updDone[0]=true;updStatus[0]="error";}
   finish[0].run();}},30000);}
 void finishRefresh(int seq,Map<String,Integer> before,int beforeTotal,
   boolean bankOk,String updStatus,int dailyAdded){
  if(!refreshing||seq!=refreshSeq)return;refreshing=false;
  Map<String,Integer> after=catCounts();int totalNew=allQ.size()-beforeTotal;
  List<String> changes=new ArrayList<>();
  for(String[] c:CATS){int d=after.get(c[0])-before.get(c[0]);
   if(d>0)changes.add(c[2]+" "+(bn()?c[0]:c[1])+": +"+num(d)+
    t(" (মোট "," (total ")+num(after.get(c[0]))+")");}
  String pending=UpdateChecker.pendingVersion(this);
  boolean hasUpdate=!pending.isEmpty()||"update".equals(updStatus);
  if(hasUpdate&&!pending.isEmpty())onUpdateAvailable(pending);
  boolean failed=!bankOk||"error".equals(updStatus);
  if(pullSpinner!=null){Views.PullSpinner sp=pullSpinner;sp.setSpinning(false);
   sp.animate().translationY(-dp(56)).alpha(0f).setDuration(260)
    .withEndAction(()->sp.setVisibility(View.INVISIBLE)).start();}
  handler.postDelayed(()->completeRefreshUi(totalNew,changes,pending,hasUpdate,failed,bankOk,dailyAdded),280);}
 void completeRefreshUi(int totalNew,List<String> changes,String pending,
   boolean hasUpdate,boolean failed,boolean bankOk,int dailyAdded){
  if(screen.equals("home")||screen.equals("cats")||screen.equals("daily"))show(screen);
  if(totalNew<=0&&dailyAdded<=0&&!hasUpdate){
   if(failed)showBanner(t("⚠️ Internet পাওয়া যায়নি — আবার চেষ্টা করুন",
    "⚠️ No internet — please try again"),true);
   else showBanner(t("✅ সব হালনাগাদ আছে","✅ Everything is up to date"),true);
   return;}
  hideBanner();
  if(screen.equals("quiz")||screen.equals("intro")||screen.equals("lock")){
   toast(totalNew>0?t("✨ +","✨ +")+num(totalNew)+t("টি নতুন প্রশ্ন এসেছে"," new questions")
    :t("⬆️ নতুন App Update এসেছে v","⬆️ New app update v")+pending);return;}
  LinearLayout b=new LinearLayout(this);b.setOrientation(LinearLayout.VERTICAL);
  b.addView(tv(t("✨ নতুন কিছু এসেছে!","✨ Something new!"),18,ACCENT,true));
  if(dailyAdded>0){TextView dh=tv("🗞️ +"+num(dailyAdded)+
    t("টি নতুন প্রতিদিনের আপডেট তথ্য এসেছে (মোট "," new Daily Update items (total ")+
    num(dailyItems.size())+")",15,TEXT,true);dh.setPadding(0,dp(8),0,dp(2));b.addView(dh);}
  if(totalNew>0){TextView h=tv("🧠 +"+num(totalNew)+
    t("টি নতুন প্রশ্ন যোগ হয়েছে (মোট "," new questions added (total ")+
    num(allQ.size())+")",15,TEXT,true);h.setPadding(0,dp(8),0,dp(2));b.addView(h);
   for(String ch:changes)b.addView(tv("• "+ch,14,TEXT));}
  if(hasUpdate){TextView u=tv(t("⬆️ নতুন App Update এসেছে — v","⬆️ New app update available — v")+
    pending,15,TEXT,true);u.setPadding(0,dp(10),0,dp(2));b.addView(u);
}
  if(failed&&!bankOk)b.addView(tv(t("⚠️ প্রশ্নের server-এ পৌঁছানো যায়নি, তাই প্রশ্নের খবর অসম্পূর্ণ।",
   "⚠️ Could not reach the question server, so question news may be incomplete."),13,MUTED));
  Dialog d=dialog(b);
  if(dailyAdded>0)addBtn(b,t("🗞️ প্রতিদিনের আপডেট দেখুন","🗞️ View Daily Update"),true,
   ()->{d.dismiss();show("daily");});
  if(hasUpdate)addBtn(b,t("⬆️ Update করুন","⬆️ Update now"),true,()->{d.dismiss();
   updatePopupShown=false;maybeUpdatePopup(true);});
  addBtn(b,t("বন্ধ করুন","Close"),!hasUpdate,d::dismiss);d.show();}
 void catGrid(LinearLayout p){LinearLayout r=null;
  for(int i=0;i<CATS.length;i++){if(i%2==0){r=row();r.setPadding(dp(10),0,dp(10),0);p.addView(r);}
   String[] c=CATS[i];LinearLayout cell=new LinearLayout(this);
   cell.setOrientation(LinearLayout.VERTICAL);cell.setBackground(gd(CARD,BORDER,16));
   cell.setPadding(dp(12),dp(10),dp(12),dp(10));
   cell.addView(tv(c[2],19,TEXT));
   cell.addView(tv(bn()?c[0]:c[1],14,TEXT,true));
   cell.addView(tv(num(catQ(c[0]).size())+t("টি প্রশ্ন"," questions"),12,MUTED));
   cell.setOnClickListener(v->quizSetup(c));
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
   lp.setMargins(dp(5),dp(5),dp(5),dp(5));r.addView(cell,lp);}
  if(CATS.length%2==1&&r!=null){View sp2=new View(this);
   r.addView(sp2,new LinearLayout.LayoutParams(0,1,1));}}
 void screenCats(){section(content,t("🧠 সব ক্যাটাগরি","🧠 All Categories"));
  TextView pullHint=tv(t("⬇ নিচে টেনে Refresh করুন — নতুন প্রশ্ন ও Update যাচাই হবে",
   "⬇ Pull down to refresh — checks new questions and updates"),11.5f,MUTED);
  pullHint.setPadding(dp(16),0,dp(16),dp(2));content.addView(pullHint);
  catGrid(content);}

 // ---------- daily update page ----------
 String dailyQuery="";String dailyFilter="all";int dailyLimit=60;Set<String> dailyExpanded=new HashSet<>();Set<String> dailyPinned=new HashSet<>();Set<String> dailyDateExpanded=new HashSet<>();
 String dailyDateLabel(String iso){try{
   java.text.SimpleDateFormat in=new java.text.SimpleDateFormat("yyyy-MM-dd",Locale.US);
   java.text.SimpleDateFormat out=new java.text.SimpleDateFormat("d MMMM yyyy",
    bn()?new Locale("bn","BD"):Locale.ENGLISH);
   return Prefs.num(this,out.format(in.parse(iso)));}catch(Exception e){return iso;}}
 void screenDaily(){fetchDaily();
  section(content,t("🗞️ প্রতিদিনের আপডেট","🗞️ Daily Update"));
  TextView sub=tv(t("প্রতিদিন সকাল ৯:০০ am আগের ২৪ ঘণ্টার সব পরীক্ষায় আসার মতো ঘটনা/তথ্য (একটা নয়, অনেকগুলো) উপরে যোগ হয়। নিচে নং ১ থেকে শুরু, সবচেয়ে নতুন তথ্য সবার উপরে — প্রতিদিনের batch একই serial ধরে বাড়ে।",
   "ALL exam-relevant events/info of the last 24 hours (many per day, not just one) are added on top every day at 9:00 am. Serial starts at No. 1 at the bottom, newest on top — each day's batch continues the serial."),
   12.5f,MUTED);
  sub.setPadding(dp(16),0,dp(16),dp(2));content.addView(sub);
  LinearLayout sc=card();LinearLayout sr=row();
  EditText in=input(t("তথ্য খুঁজুন…","Search info…"),false);in.setSingleLine(true);
  in.setText(dailyQuery);in.setSelection(dailyQuery.length());
  in.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));sr.addView(in);
  Button rf=ghostBtn(refreshing?"🔄…":"🔄 Refresh");
  rf.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
  rf.setEnabled(!refreshing);rf.setOnClickListener(v->refreshHome());sr.addView(rf);
  sc.addView(sr);
  HorizontalScrollView hs=new HorizontalScrollView(this);
  hs.setHorizontalScrollBarEnabled(false);
  LinearLayout chips=row();chips.setPadding(0,dp(6),0,0);
  String[][] filters={{"all",t("সব","All")},{"unread",t("পড়া হয়নি","Unread")},
   {"bookmark",t("🔖 Bookmark","🔖 Bookmarks")},
   {"সাম্প্রতিক বাংলাদেশ",t("🇧🇩 বাংলাদেশ","🇧🇩 Bangladesh")},
   {"সাম্প্রতিক বিশ্ব",t("🌍 বিশ্ব","🌍 World")}};
  for(String[] f:filters){boolean sel=dailyFilter.equals(f[0]);
   Button chip=btn(f[1],sel?ACCENT:CARD,sel?ONACC:TEXT);chip.setTextSize(13);
   chip.setPadding(dp(12),dp(6),dp(12),dp(6));
   LinearLayout.LayoutParams clp=new LinearLayout.LayoutParams(-2,-2);
   clp.setMargins(dp(3),0,dp(3),0);chip.setLayoutParams(clp);
   chip.setOnClickListener(v->{dailyPinned.clear();dailyFilter=f[0];dailyLimit=60;show("daily");});chips.addView(chip);}
  hs.addView(chips);sc.addView(hs);
  sc.addView(tv(t("মোট ","Total ")+num(dailyItems.size())+
   t("টি তথ্য (নং ১–"," items (No. 1–")+num(dailyMaxSerial())+") • "+
   num(dailyUnread())+t("টি পড়া হয়নি • ⬇ নিচে টেনে Refresh"," unread • ⬇ Pull down to refresh"),
   12,MUTED));
  content.addView(sc);
  LinearLayout list=col();content.addView(list);
  Runnable[] render=new Runnable[1];
  render[0]=()->{list.removeAllViews();
   Set<String> read=prefSet("daily_read"),marks=prefSet("daily_bookmarks");
   String q=dailyQuery.trim();int shown=0;
   // group filtered items by date (order preserved); a day may have many events
   java.util.LinkedHashMap<String,List<DItem>> byDate=new java.util.LinkedHashMap<>();
   for(DItem d:dailyItems){
    if(dailyFilter.equals("unread")&&read.contains(d.id)&&!dailyPinned.contains(d.id))continue;
    if(dailyFilter.equals("bookmark")&&!marks.contains(d.id)&&!dailyPinned.contains(d.id))continue;
    if(!dailyFilter.equals("all")&&!dailyFilter.equals("unread")&&
      !dailyFilter.equals("bookmark")&&!dailyFilter.equals(d.catBn))continue;
    if(!q.isEmpty()&&!matches(q,d.titleBn,d.titleEn,d.qBn,d.qEn,d.aBn,d.aEn,
      d.detailBn,d.detailEn,d.catBn,d.catEn,d.date,
      String.valueOf(d.serial),"নং "+d.serial,"#"+d.serial))continue;
    List<DItem> g=byDate.get(d.date);
    if(g==null){g=new ArrayList<>();byDate.put(d.date,g);}g.add(d);}
   int groupsShown=0;for(java.util.Map.Entry<String,List<DItem>> e:byDate.entrySet()){if(++groupsShown>dailyLimit)break;
    String date=e.getKey();List<DItem> g=e.getValue();int total=g.size();
    boolean open=dailyDateExpanded.contains(date)||!q.isEmpty();
    LinearLayout dhr=row();dhr.setPadding(dp(16),dp(14),dp(16),dp(2));
    TextView dot=tv("●",13,ACCENT,true);dhr.addView(dot);
    TextView dh=tv("  📅 "+dailyDateLabel(date)+" • "+num(total)+
     t("টি তথ্য"," items"),14,ACCENT,true);
    dhr.addView(dh,new LinearLayout.LayoutParams(0,-2,1));
    View line=new View(this);line.setBackgroundColor(BORDER);
    dhr.addView(line,new LinearLayout.LayoutParams(dp(28),dp(1)));
    if(total>1&&q.isEmpty()){
     Button more=ghostBtn(open?t("কম দেখুন ▲","See Less ▲")
      :t("আরো দেখুন (","See More (")+"+"+num(total-1)+") ▼");
     more.setTextSize(12.5f);more.setPadding(dp(10),dp(4),dp(10),dp(4));
     LinearLayout.LayoutParams mlp=new LinearLayout.LayoutParams(-2,-2);
     mlp.setMargins(dp(8),0,0,0);more.setLayoutParams(mlp);
     more.setOnClickListener(v->{if(dailyDateExpanded.contains(date))
       dailyDateExpanded.remove(date);else dailyDateExpanded.add(date);
      render[0].run();});
     dhr.addView(more);}
    list.addView(dhr);
    int limit=open?total:1;
    for(int i=0;i<limit;i++){shown++;list.addView(dailyCard(g.get(i),read,marks,render));}}
   if(byDate.size()>dailyLimit){LinearLayout mc=card();addBtn(mc,t("⬇ আরো দেখুন","⬇ Load more"),false,()->{dailyLimit+=60;render[0].run();});list.addView(mc);}
   if(shown==0){LinearLayout c=card();c.setGravity(Gravity.CENTER_HORIZONTAL);
    TextView e=tv("🗞️",28,TEXT);e.setGravity(Gravity.CENTER);c.addView(e);
    TextView m=tv(dailyItems.isEmpty()
     ?t("এখনো তথ্য আসেনি — Refresh করুন, Internet থাকলে নতুন তথ্য আসবে।",
       "No info yet — refresh with internet to load it.")
     :t("এই খোঁজে কিছু পাওয়া যায়নি।","Nothing found for this search."),14,MUTED);
    m.setGravity(Gravity.CENTER);c.addView(m);list.addView(c);}};
  in.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence s,int a,int b,int cc){}
   public void onTextChanged(CharSequence s,int a,int b,int cc){}
   public void afterTextChanged(Editable s){dailyQuery=s.toString();dailyLimit=60;render[0].run();}});
  render[0].run();}
 LinearLayout dailyCard(DItem d,Set<String> read,Set<String> marks,Runnable[] render){
  boolean isRead=read.contains(d.id),marked=marks.contains(d.id);
  boolean expanded=dailyExpanded.contains(d.id);if(expanded)dailyPinned.add(d.id);
  LinearLayout c=card();c.setPadding(dp(13),dp(10),dp(13),dp(10));
  LinearLayout top=row();
  TextView ser=tv(t("নং ","No. ")+num(d.serial),12,0xFF1A1200,true);
  ser.setBackground(gd(0xFFD4AF37,0,9));ser.setPadding(dp(8),dp(3),dp(8),dp(3));
  top.addView(ser);
  TextView tag=tv(d.cat(bn()),11,ONACC,true);tag.setBackground(gd(ACCENT,0,9));
  LinearLayout.LayoutParams tagLp=new LinearLayout.LayoutParams(-2,-2);
  tagLp.setMargins(dp(6),0,0,0);tag.setLayoutParams(tagLp);
  tag.setPadding(dp(8),dp(3),dp(8),dp(3));top.addView(tag);
  TextView st=tv(isRead?t("✅ পড়া হয়েছে","✅ Read"):t("● নতুন","● New"),11.5f,
   isRead?MUTED:ACCENT,true);st.setPadding(dp(8),0,0,0);
  top.addView(st,new LinearLayout.LayoutParams(0,-2,1));
  TextView bm=tv(marked?"🔖":"☆",17,marked?ACCENT:MUTED,true);
  bm.setPadding(dp(10),0,dp(2),0);
  bm.setContentDescription(marked?t("Bookmark সরান","Remove bookmark")
   :t("Bookmark করুন","Bookmark"));
  bm.setOnClickListener(v->{Set<String> m=prefSet("daily_bookmarks");
   if(m.contains(d.id))m.remove(d.id);else m.add(d.id);
   savePrefSet("daily_bookmarks",m);render[0].run();});
  top.addView(bm);c.addView(top);
  TextView title=tv(d.title(bn()),15,TEXT,true);title.setPadding(0,dp(6),0,0);c.addView(title);
  TextView qa=tv(t("প্রশ্ন: ","Q: ")+d.q(bn()),14,TEXT);
  qa.setPadding(0,dp(4),0,0);c.addView(qa);
  TextView ans=tv(t("✅ উত্তর: ","✅ Answer: ")+d.a(bn()),14,ACCENT,true);
  ans.setPadding(0,dp(3),0,0);c.addView(ans);
  if(expanded){
   if(!d.detail(bn()).isEmpty()){TextView det=tv(d.detail(bn()),13.5f,MUTED);
    det.setPadding(0,dp(6),0,0);c.addView(det);}
   if(!d.source.isEmpty()){TextView src=tv(t("Source: ","Source: ")+d.source,12,MUTED,true);
    src.setPadding(0,dp(6),0,0);c.addView(src);}
   LinearLayout br=row();br.setPadding(0,dp(6),0,0);
   Button mcq=accentBtn(t("🎯 MCQ Practice","🎯 MCQ Practice"));
   mcq.setTextSize(13.5f);mcq.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
   mcq.setOnClickListener(v->practiceDaily(d));br.addView(mcq);
   Button rd=ghostBtn(isRead?t("↩ পড়া হয়নি করুন","↩ Mark unread")
    :t("✅ পড়া হয়েছে","✅ Mark read"));
   rd.setTextSize(13.5f);rd.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
   rd.setOnClickListener(v->{Set<String> r=prefSet("daily_read");
    if(r.contains(d.id))r.remove(d.id);else r.add(d.id);
    savePrefSet("daily_read",r);render[0].run();});
   br.addView(rd);c.addView(br);}
  TextView more=tv(expanded?t("▲ কম দেখুন","▲ Show less")
   :t("▼ বিস্তারিত দেখুন","▼ Show details"),12,ACCENT,true);
  more.setPadding(0,dp(6),0,0);c.addView(more);
  View.OnClickListener toggle=v->{
   if(dailyExpanded.contains(d.id))dailyExpanded.remove(d.id);
   else{dailyExpanded.add(d.id);
    Set<String> r=prefSet("daily_read");
    if(r.add(d.id))savePrefSet("daily_read",r);}
   render[0].run();};
  title.setOnClickListener(toggle);qa.setOnClickListener(toggle);ans.setOnClickListener(toggle);
  more.setOnClickListener(toggle);
  return c;}
 void practiceDaily(DItem d){
  if(d.bn.length<4){toast(t("এই তথ্যের MCQ এখনো তৈরি হয়নি","MCQ not ready for this item"));return;}
  try{JSONObject o=new JSONObject();
   o.put("catBn",d.catBn);o.put("catEn",d.catEn);o.put("qBn",d.qBn);o.put("qEn",d.qEn);
   o.put("bn",new JSONArray(Arrays.asList(d.bn)));
   o.put("en",new JSONArray(Arrays.asList(d.en)));
   o.put("exp",(bn()?d.detailBn:d.detailEn)+
    (d.source.isEmpty()?"":"\nSource: "+d.source));
   startPractice(new Q(o));}catch(Exception e){
   toast(t("MCQ খোলা যায়নি","Could not open MCQ"));}}

 // ---------- exam prep features ----------
 void weakCard(LinearLayout parent){
  String[] weak=null;int weakAcc=101,weakAns=0;
  try{JSONObject cs=new JSONObject(sp().getString("cat_stats","{}"));
   for(String[] cat:CATS){JSONObject one=cs.optJSONObject(cat[0]);
    if(one==null||one.optInt("answered")<5)continue;
    int a=one.optInt("correct")*100/one.optInt("answered");
    if(a<weakAcc){weakAcc=a;weak=cat;weakAns=one.optInt("answered");}}
  }catch(Exception ignored){}
  LinearLayout c=card();
  if(weak==null||weakAcc>=80){c.addView(tv(weak!=null?t("💡 সব Category-তেই ভালো করছেন, আলহামদুলিল্লাহ — এভাবেই চালিয়ে যান।","💡 Doing well in all categories, alhamdulillah — keep it up."):t("💡 দুর্বল Category পরামর্শ: কয়েকটি Quiz খেললেই কোন Category-তে বেশি অনুশীলন দরকার তা এখানে দেখাবে।",
   "💡 Weak category suggestion: play a few quizzes and this will show where to practise more."),13.5f,MUTED));}
  else{final String[] w=weak;
   c.addView(tv(t("💡 দুর্বল Category: ","💡 Weak Category: ")+w[2]+" "+
    (bn()?w[0]:w[1])+" — "+num(weakAcc)+"% ("+num(weakAns)+t("টি উত্তর"," answers")+")",
    15,TEXT,true));
   c.addView(tv(t("এই Category-তে বেশি অনুশীলন করলে নম্বর বাড়বে ইনশাআল্লাহ।",
    "More practice here will raise your marks, in sha Allah."),13,MUTED));
   LinearLayout br=row();
   Button q=accentBtn(t("🎯 অনুশীলন করুন","🎯 Practise"));q.setTextSize(13.5f);
   q.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
   q.setOnClickListener(v->quizSetup(w));br.addView(q);
   Button st=ghostBtn(t("📖 পড়ুন","📖 Study"));st.setTextSize(13.5f);
   st.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
   st.setOnClickListener(v->{studyCat=w;show("study");});br.addView(st);
   c.addView(br);}
  parent.addView(c);}
 String[] studyCat=null;String studyQuery="";
 void screenStudy(){if(studyCat==null)studyCat=CATS[0];
  section(content,t("📖 বিষয়ভিত্তিক পড়া","📖 Subject-wise Study"));
  HorizontalScrollView hs=new HorizontalScrollView(this);
  hs.setHorizontalScrollBarEnabled(false);
  LinearLayout chips=row();chips.setPadding(dp(12),dp(2),dp(12),dp(4));
  for(String[] c:CATS){boolean sel=c[0].equals(studyCat[0]);
   Button chip=btn(c[2]+" "+(bn()?c[0]:c[1]),sel?ACCENT:CARD,sel?ONACC:TEXT);
   chip.setTextSize(13);chip.setPadding(dp(12),dp(6),dp(12),dp(6));
   LinearLayout.LayoutParams clp=new LinearLayout.LayoutParams(-2,-2);
   clp.setMargins(dp(3),0,dp(3),0);chip.setLayoutParams(clp);
   chip.setOnClickListener(v->{studyCat=c;studyQuery="";show("study");});chips.addView(chip);}
  hs.addView(chips);content.addView(hs);
  LinearLayout sc=card();LinearLayout sr=row();
  EditText in=input(t("এই বিষয়ে খুঁজুন…","Search this subject…"),false);
  in.setSingleLine(true);in.setText(studyQuery);in.setSelection(studyQuery.length());
  in.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));sr.addView(in);
  Button qz=accentBtn(t("🎯 Quiz","🎯 Quiz"));qz.setTextSize(13.5f);
  qz.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
  final String[] catNow=studyCat;
  qz.setOnClickListener(v->quizSetup(catNow));sr.addView(qz);sc.addView(sr);
  content.addView(sc);
  LinearLayout list=col();content.addView(list);
  Runnable[] render=new Runnable[1];
  render[0]=()->{list.removeAllViews();int shown=0;
   for(Q q:catQ(studyCat[0])){if(shown>=80)break;
    if(!studyQuery.trim().isEmpty()&&!matches(studyQuery,q.qBn,q.qEn,
      q.bn[0],q.en[0]))continue;
    shown++;LinearLayout c=card();c.setPadding(dp(13),dp(10),dp(13),dp(10));
    c.addView(tv(q.q(bn()),15,TEXT,true));
    TextView ans=tv(t("👁 উত্তর দেখতে চাপ দিন","👁 Tap to reveal answer"),13,ACCENT,true);
    ans.setPadding(0,dp(6),0,0);
    final boolean[] shownAns={false};
    ans.setOnClickListener(v->{shownAns[0]=!shownAns[0];
     ans.setText(shownAns[0]?t("✅ উত্তর: ","✅ Answer: ")+q.opts(bn())[0]+
       (q.exp(bn()).isEmpty()?"":"\n"+q.exp(bn()))
      :t("👁 উত্তর দেখতে চাপ দিন","👁 Tap to reveal answer"));});
    c.addView(ans);list.addView(c);}
   if(shown==0){LinearLayout c=card();
    c.addView(tv(t("কিছু পাওয়া যায়নি।","Nothing found."),14,MUTED));list.addView(c);}};
  in.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence s,int a,int b,int cc){}
   public void onTextChanged(CharSequence s,int a,int b,int cc){}
   public void afterTextChanged(Editable s){studyQuery=s.toString();render[0].run();}});
  render[0].run();}
 void screenSaved(){section(content,t("🔖 Bookmark ও ভুল প্রশ্ন","🔖 Bookmarks & Wrong Questions"));
  savedSection(t("🔖 Bookmark করা প্রশ্ন","🔖 Bookmarked Questions"),"q_bookmarks");
  savedSection(t("❌ ভুল করা প্রশ্ন","❌ Wrong Questions"),"q_wrong");}
 void savedSection(String title,String key){section(content,title);
  Set<String> keys=prefSet(key);
  List<Q> pool=new ArrayList<>();
  for(Q q:allQ)if(keys.contains(q.qBn))pool.add(q);
  if(pool.isEmpty()){LinearLayout c=card();
   c.addView(tv(key.equals("q_bookmarks")
    ?t("এখনো Bookmark নেই — Quiz/Practice-এ 🔖 চাপ দিলে এখানে জমবে।",
      "No bookmarks yet — tap 🔖 in a quiz/practice to save here.")
    :t("ভুল প্রশ্ন নেই, আলহামদুলিল্লাহ — ভুল হলে এখানে জমবে অনুশীলনের জন্য।",
      "No wrong questions, alhamdulillah — mistakes will collect here for practice."),14,MUTED));
   content.addView(c);return;}
  LinearLayout bc=card();
  addBtn(bc,t("🎯 সবগুলো অনুশীলন করুন (","🎯 Practise all (")+num(pool.size())+")",true,
   ()->{modelMode=false;beginQuiz(title,new ArrayList<>(pool));});
  addBtn(bc,t("🗑️ সব মুছুন","🗑️ Clear all"),false,()->confirm(title,
   t("সব মুছে যাবে।","All will be deleted."),
   ()->{sp().edit().remove(key).apply();show("saved");}));
  content.addView(bc);
  for(Q q:pool){LinearLayout c=card();c.setPadding(dp(13),dp(10),dp(13),dp(10));
   LinearLayout r=row();
   r.addView(tv(q.cat(bn()),12,ACCENT,true));
   TextView del=tv("✕",16,MUTED,true);del.setPadding(dp(10),0,dp(2),0);
   del.setContentDescription(t("মুছুন","Remove"));
   del.setOnClickListener(v->{Set<String> k=prefSet(key);k.remove(q.qBn);
    savePrefSet(key,k);show("saved");});
   LinearLayout spc=col();r.addView(spc,new LinearLayout.LayoutParams(0,-2,1));
   r.addView(del);c.addView(r);
   c.addView(tv(q.q(bn()),15,TEXT,true));
   c.addView(tv(t("✅ উত্তর: ","✅ Answer: ")+q.opts(bn())[0],13.5f,MUTED));
   c.setOnClickListener(v->startPractice(q));content.addView(c);}}
 boolean modelMode=false;int modelSecsLeft=0,modelTotalSecs=0;
 int parseNum(String x){if(x==null)return -1;String tx=x.trim();
  if(tx.contains("-")||tx.contains(".")||tx.contains("−"))return -1;
  try{StringBuilder b=new StringBuilder();
   for(char ch:x.trim().toCharArray()){
    if(ch>='0'&&ch<='9')b.append(ch);
    else if(ch>='০'&&ch<='৯')b.append((char)('0'+ch-'০'));}
   return b.length()==0?-1:Integer.parseInt(b.toString());}catch(Exception e){return -1;}}
 String durationLabel(int secs){int h=secs/3600,m=(secs%3600)/60,sec=secs%60;
  StringBuilder r=new StringBuilder();
  if(h>0)r.append(num(h)).append(t(" ঘণ্টা"," hour"+(h==1?"":"s")));
  if(m>0){if(r.length()>0)r.append(" ");r.append(num(m)).append(t(" মিনিট"," min"));}
  if(sec>0||r.length()==0){if(r.length()>0)r.append(" ");
   r.append(num(sec)).append(t(" সেকেন্ড"," sec"));}
  return r.toString();}
 Button chip(String label,boolean selected,Runnable r){Button b=selected?accentBtn(label):ghostBtn(label);
  b.setTextSize(12.5f);b.setPadding(dp(5),dp(7),dp(5),dp(7));
  b.setGravity(Gravity.CENTER);b.setMaxLines(2);b.setEllipsize(TextUtils.TruncateAt.END);
  b.setLineSpacing(0,1.05f);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
  lp.setMargins(dp(3),dp(3),dp(3),dp(3));b.setLayoutParams(lp);
  b.setOnClickListener(v->r.run());return b;}
 String cutChipLabel(int per){if(per<=0)return t("Cut নেই","No cut");
  if(per==2)return t("Half −০.৫","Half −0.5");
  if(per==4)return t("Quarter −০.২৫","Quarter −0.25");
  return num(per)+t(" ভুল = −১"," wrong = −1");}
 String cutLabel(int per){if(per<=0)return t("Cut Mark নেই","No cut mark");
  if(per==2)return t("Half Mark — প্রতি ভুলে −০.৫ (২ ভুল = −১)","Half mark — −0.5 per wrong (2 wrong = −1)");
  if(per==4)return t("Quarter Mark — প্রতি ভুলে −০.২৫ (৪ ভুল = −১)","Quarter mark — −0.25 per wrong (4 wrong = −1)");
  return num(per)+t(" ভুল = −১"," wrong = −1");}
 String fmtMark(double v){String x=String.format(Locale.US,"%.2f",v)
   .replaceAll("0+$","").replaceAll("\\.$","");
  return bn()?Prefs.num(this,x):x;}
 void modelTestSetup(){LinearLayout b=col();
  b.addView(tv(t("📝 Model Test","📝 Model Test"),19,TEXT,true));
  b.addView(tv(t("১০০ MCQ = মোট ১ ঘণ্টা • সময় শেষে auto submit • মাঝে সঠিক/ভুল দেখাবে না",
   "100 MCQs = 1 hour total • auto-submits at time up • no right/wrong during"),13,MUTED));
  final int[] count={Math.max(100,sp().getInt("model_count",100))};
  final Set<String> cats=savedCats("model_cats","model_cat");
  TextView summary=tv("",16,ACCENT,true);
  TextView summarySub=tv("",13,MUTED);
  summaryCard(b,summary,summarySub);
  LinearLayout countSec=setupSection(b,t("১. কয়টি MCQ? (minimum ১০০)","1. How many MCQs? (minimum 100)"));
  LinearLayout countRow=row();countSec.addView(countRow);
  EditText customCount=input(t("Custom সংখ্যা (minimum ১০০)","Custom count (minimum 100)"),false);
  customCount.setInputType(InputType.TYPE_CLASS_NUMBER);countSec.addView(customCount);
  LinearLayout cutSec=setupSection(b,t("২. ✂️ Cut Mark (Negative Marking)","2. ✂️ Cut Mark (negative marking)"));
  LinearLayout cutRow=row();cutSec.addView(cutRow);
  cutSec.addView(tv(t("Half: ২ ভুল = −১ • Quarter: ৪ ভুল = −১","Half: 2 wrong = −1 • Quarter: 4 wrong = −1"),12,MUTED));
  EditText customCut=input(t("Custom — কয় ভুলে −১? (যেমন ৩)","Custom — how many wrong = −1? (e.g. 3)"),false);
  customCut.setInputType(InputType.TYPE_CLASS_NUMBER);cutSec.addView(customCut);
  LinearLayout catSec=setupSection(b,t("৩. Category বেছে নিন (একটি / একাধিক / সব)","3. Choose categories (one / several / all)"));
  LinearLayout catBox=col();catSec.addView(catBox);
  final int[] cutPer={sp().getInt("model_cut_per",0)};
  Runnable[] refresh=new Runnable[1];
  refresh[0]=()->{int pool=catsQ(cats).size();
   summary.setText("📝 "+num(count[0])+" MCQ • ⏱️ "+durationLabel(count[0]*36));
   summarySub.setText(cutLabel(cutPer[0])+"\n"+catsLabel(cats)+
    " • "+num(pool)+t("টি প্রশ্ন আছে"," questions available"));
   countRow.removeAllViews();
   for(int n:new int[]{100,120,150,200}){final int nn=n;
    countRow.addView(chip(num(nn),count[0]==nn,
     ()->{count[0]=nn;customCount.setText("");refresh[0].run();}));}
   cutRow.removeAllViews();
   for(int per:new int[]{0,2,4}){final int pp=per;
    cutRow.addView(chip(cutChipLabel(pp),cutPer[0]==pp,
     ()->{cutPer[0]=pp;customCut.setText("");refresh[0].run();}));}
   fillCatPicker(catBox,cats,()->refresh[0].run());};
  TextWatcher tw=new TextWatcher(){public void beforeTextChanged(CharSequence a,int b1,int c,int d1){}
   public void onTextChanged(CharSequence a,int b1,int c,int d1){}
   public void afterTextChanged(Editable a){int v=parseNum(customCount.getText().toString());
    if(v>0)count[0]=v;int cv=parseNum(customCut.getText().toString());if(cv>0)cutPer[0]=cv;
    summary.setText("📝 "+num(count[0])+" MCQ • ⏱️ "+durationLabel(count[0]*36));
    summarySub.setText(cutLabel(cutPer[0])+"\n"+catsLabel(cats)+" • "+
     num(catsQ(cats).size())+t("টি প্রশ্ন আছে"," questions available"));}};
  customCount.addTextChangedListener(tw);customCut.addTextChangedListener(tw);
  Dialog d=dialog(b);refresh[0].run();
  addBtn(b,t("▶ Model Test শুরু করুন","▶ Start Model Test"),true,()->{
   int cc=parseNum(customCount.getText().toString());if(cc>0)count[0]=cc;
   if(cats.isEmpty()){toast(t("অন্তত একটি Category select করুন",
    "Select at least one category"));return;}
   int pool=catsQ(cats).size();
   if(count[0]<100){toast(t("Model Test-এ minimum ১০০ MCQ লাগবে",
    "Model Test needs minimum 100 MCQs"));return;}
   if(count[0]>pool){toast(t("Select করা Category-তে মাত্র ","Only ")+num(pool)+
    t("টি প্রশ্ন আছে — সংখ্যা কমান বা আরো Category / সব Category select করুন",
     " questions in the selected categories — lower the count or select more / all categories"));return;}
   int ccut=parseNum(customCut.getText().toString());if(ccut>0)cutPer[0]=ccut;
   if(cutPer[0]<0||cutPer[0]==1||cutPer[0]>20){toast(t("Cut Mark: কয় ভুলে −১ তা ২–২০-এর মধ্যে দিন",
    "Cut mark: wrong-per-minus must be 2–20"));return;}
   sp().edit().putInt("model_count",count[0])
    .putString("model_cats",catsJson(cats))
    .putString("model_cat",isAllCats(cats)?""
     :cats.size()==1?cats.iterator().next():"")
    .putInt("model_cut_per",cutPer[0])
    .putInt("model_total_secs",count[0]*36).apply();
   d.dismiss();startModel(count[0],new LinkedHashSet<>(cats));});
  addBtn(b,t("✕ বাতিল (Cancel)","✕ Cancel"),false,d::dismiss);d.show();}
 void startModel(int n,Set<String> cats){List<Q> pool=catsQ(cats);
  Collections.shuffle(pool);
  modelMode=true;modelTotalSecs=n*36;modelSecsLeft=modelTotalSecs;
  beginQuiz(t("Model Test — ","Model Test — ")+catsLabel(cats),
   pool.subList(0,Math.min(n,pool.size())));}
 Q dailyToQ(DItem d){try{JSONObject o=new JSONObject();
   o.put("catBn",d.catBn);o.put("catEn",d.catEn);o.put("qBn",d.qBn);o.put("qEn",d.qEn);
   o.put("bn",new JSONArray(Arrays.asList(d.bn)));
   o.put("en",new JSONArray(Arrays.asList(d.en)));
   o.put("exp",d.detailBn);o.put("expEn",d.detailEn);return new Q(o);}catch(Exception e){return null;}}
 void revisionTest(int days){
  List<Q> pool=new ArrayList<>();
  if(!dailyItems.isEmpty()){
   try{java.text.SimpleDateFormat f=new java.text.SimpleDateFormat("yyyy-MM-dd",Locale.US);
    f.setTimeZone(TimeZone.getTimeZone("Asia/Dhaka"));
    long todayMs=f.parse(f.format(new Date())).getTime();
    long cut=todayMs-(days-1)*86400000L;
    for(DItem d:dailyItems){long dm=f.parse(d.date).getTime();
     if(dm>=cut&&dm<=todayMs){
     Q q=dailyToQ(d);if(q!=null)pool.add(q);}}
   }catch(Exception ignored){}}
  Set<String> wrong=prefSet("q_wrong"),marks=prefSet("q_bookmarks");
  for(Q q:allQ)if(wrong.contains(q.qBn)||marks.contains(q.qBn))pool.add(q);
  // dedupe + top up from recent categories so a test is always possible
  Map<String,Q> uniq=new LinkedHashMap<>();
  for(Q q:pool)uniq.put(q.qBn,q);pool=new ArrayList<>(uniq.values());
  if(pool.size()<10){List<Q> extra=new ArrayList<>();
   extra.addAll(catQ("সাম্প্রতিক বাংলাদেশ"));extra.addAll(catQ("সাম্প্রতিক বিশ্ব"));
   Collections.shuffle(extra);
   for(Q q:extra){if(pool.size()>=20)break;
    if(!uniq.containsKey(q.qBn))pool.add(q);}}
  Collections.shuffle(pool);
  modelMode=false;
  beginQuiz(days==7?t("সাপ্তাহিক Revision","Weekly Revision")
   :t("মাসিক Revision","Monthly Revision"),
   pool.subList(0,Math.min(20,pool.size())));}
 // ---------- PDF notes (one perfect PDF per year) ----------
 byte[] pendingPdf=null;boolean pdfBookmarksOnly=false;
 Set<String> pdfSelectedYears=new HashSet<>();
 void pdfMenu(){LinearLayout b=col();
  b.addView(tv(t("📄 PDF Note Download","📄 Download PDF Notes"),18,TEXT,true));
  b.addView(tv(t("প্রতি বছরের সব তথ্য একটাই PDF — কোনটা নেবেন?",
   "One PDF for each whole year — which one?"),14,MUTED));
  Dialog d=dialog(b);
  addBtn(b,t("🗞️ প্রতিদিনের আপডেট (সব ","🗞️ Daily Update (all ")+
   num(dailyItems.size())+t("টি)"," items)"),true,
   ()->{d.dismiss();pdfBookmarksOnly=false;pdfSelectedYears.clear();show("pdf");});
  addBtn(b,t("🔖 Bookmark করা তথ্য","🔖 Bookmarked info"),false,
   ()->{d.dismiss();pdfBookmarksOnly=true;pdfSelectedYears.clear();show("pdf");});
  addBtn(b,t("✕ বাতিল (Cancel)","✕ Cancel"),false,d::dismiss);d.show();}
 List<DItem> pdfSource(){Set<String> marks=prefSet("daily_bookmarks");
  List<DItem> src=new ArrayList<>();
  for(DItem d:dailyItems)if(!pdfBookmarksOnly||marks.contains(d.id))src.add(d);
  return src;}
 String pdfYear(DItem d){return d.date!=null&&d.date.length()>=4
  ?d.date.substring(0,4):t("অন্যান্য","Other");}
 // year -> items, newest year first for the list
 LinkedHashMap<String,List<DItem>> pdfByYear(List<DItem> src){
  TreeMap<String,List<DItem>> sorted=new TreeMap<>(Collections.reverseOrder());
  for(DItem d:src){List<DItem> g=sorted.get(pdfYear(d));
   if(g==null){g=new ArrayList<>();sorted.put(pdfYear(d),g);}g.add(d);}
  return new LinkedHashMap<>(sorted);}
 List<DItem> pdfYearItems(LinkedHashMap<String,List<DItem>> byYear,
   Collection<String> years){List<DItem> out=new ArrayList<>();
  for(String y:years){List<DItem> g=byYear.get(y);if(g!=null)out.addAll(g);}
  return out;}
 String pdfYearTitle(String year){return pdfBookmarksOnly
  ?t("Bookmark PDF — ","Bookmark PDF — ")+numYear(year)
  :t("প্রতিদিনের আপডেট PDF — ","Daily Update PDF — ")+numYear(year);}
 String numYear(String year){try{return num(Long.parseLong(year));}
  catch(Exception e){return year;}}
 String pdfYearFile(String year){return "MyGKMaster-"+
  (pdfBookmarksOnly?"Bookmarks-":"")+year+".pdf";}
 void screenPdfList(){fetchDaily();
  section(content,pdfBookmarksOnly?t("📄 Bookmark PDF (বছর অনুযায়ী)",
    "📄 Bookmark PDF (by year)")
   :t("📄 প্রতিদিনের আপডেট PDF (বছর অনুযায়ী)",
    "📄 Daily Update PDF (by year)"));
  List<DItem> src=pdfSource();
  LinkedHashMap<String,List<DItem>> byYear=pdfByYear(src);
  pdfSelectedYears.retainAll(byYear.keySet());
  TextView sub=tv(t("প্রতি বছরের সব তথ্য একটাই PDF-তে — যেমন ২০২৫ সালের PDF, ২০২৬ সালের PDF। একটা একটা করে Download করতে হবে না। PDF-তে শুধু serial নং, প্রশ্ন ও উত্তর compactভাবে থাকবে। বছর select করে কয়েক বছর একসঙ্গেও নেওয়া যাবে।",
   "All info of each year in one PDF — e.g. the 2025 PDF, the 2026 PDF. No need to download item by item. The PDF contains only serial number, question and answer, compactly. Select years to combine several years too."),
   12.5f,MUTED);
  sub.setPadding(dp(16),0,dp(16),dp(2));content.addView(sub);
  LinearLayout bar=card();
  bar.addView(tv(t("মোট ","Total ")+num(src.size())+t("টি তথ্য • "," items • ")+
   num(byYear.size())+t("টি বছর • "," years • ")+
   num(pdfSelectedYears.size())+t("টি বছর select করা"," years selected"),
   14,TEXT,true));
  LinearLayout r1=row();
  Button all=accentBtn(t("⬇ সব বছর Download","⬇ Download All Years"));
  all.setTextSize(13f);all.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
  all.setOnClickListener(v->exportPdfItems(src,
   pdfBookmarksOnly?"MyGKMaster-Bookmarks-AllYears.pdf"
    :"MyGKMaster-DailyUpdate-AllYears.pdf",
   pdfBookmarksOnly?t("Bookmark PDF — সব বছর","Bookmark PDF — All Years")
    :t("প্রতিদিনের আপডেট PDF — সব বছর","Daily Update PDF — All Years")));
  r1.addView(all);
  Button sel=accentBtn(t("⬇ Select করা বছর","⬇ Selected Years"));
  sel.setTextSize(13f);sel.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
  sel.setOnClickListener(v->{if(pdfSelectedYears.isEmpty()){
    toast(t("আগে ☑ দিয়ে বছর select করুন","Select some years first"));return;}
   List<String> years=new ArrayList<>(pdfSelectedYears);
   Collections.sort(years);
   exportPdfItems(pdfYearItems(byYear,years),
    "MyGKMaster-SelectedYears.pdf",
    t("PDF — select করা বছর (","PDF — Selected Years (")+
     String.join(", ",years)+")");});
  r1.addView(sel);bar.addView(r1);
  LinearLayout r2=row();
  Button sa=ghostBtn(t("☑ সব বছর Select","☑ Select All Years"));
  sa.setTextSize(13f);sa.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
  sa.setOnClickListener(v->{pdfSelectedYears.addAll(byYear.keySet());show("pdf");});
  r2.addView(sa);
  Button da=ghostBtn(t("☐ সব Deselect","☐ Deselect All"));
  da.setTextSize(13f);da.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
  da.setOnClickListener(v->{pdfSelectedYears.clear();show("pdf");});r2.addView(da);
  bar.addView(r2);
  Button back=ghostBtn(t("⬅ ফিরে যান","⬅ Back"));
  back.setTextSize(13f);back.setOnClickListener(v->onBackPressed());bar.addView(back);
  content.addView(bar);
  if(src.isEmpty()){LinearLayout c=card();c.setGravity(Gravity.CENTER_HORIZONTAL);
   c.addView(tv(pdfBookmarksOnly?t("এখনো Bookmark করা তথ্য নেই — আগে Bookmark করুন।",
    "No bookmarked info yet — bookmark some first.")
    :t("এখনো তথ্য আসেনি — Refresh করুন।","No info yet — refresh first."),14,MUTED));
   content.addView(c);return;}
  for(Map.Entry<String,List<DItem>> e:byYear.entrySet()){
   final String year=e.getKey();final List<DItem> items=e.getValue();
   int lo=Integer.MAX_VALUE,hi=0;String first=null,last=null;
   for(DItem d:items){lo=Math.min(lo,d.serial);hi=Math.max(hi,d.serial);
    if(first==null||d.date.compareTo(first)<0)first=d.date;
    if(last==null||d.date.compareTo(last)>0)last=d.date;}
   LinearLayout c=card();c.setPadding(dp(13),dp(11),dp(13),dp(11));
   LinearLayout r=row();
   boolean checked=pdfSelectedYears.contains(year);
   TextView box=tv(checked?"☑":"☐",22,checked?ACCENT:MUTED,true);
   box.setPadding(dp(2),0,dp(9),0);
   box.setContentDescription(checked?t("Deselect করুন","Deselect")
    :t("Select করুন","Select"));
   Runnable toggle=()->{if(pdfSelectedYears.contains(year))
     pdfSelectedYears.remove(year);else pdfSelectedYears.add(year);show("pdf");};
   box.setOnClickListener(v->toggle.run());r.addView(box);
   LinearLayout tx=col();
   tx.addView(tv("📕 "+numYear(year)+t(" সালের PDF"," PDF"),17,TEXT,true));
   tx.addView(tv(num(items.size())+t("টি তথ্য"," items")+" • "+
    t("নং ","No. ")+num(lo)+"–"+num(hi)+" • "+
    dailyDateLabel(first)+" — "+dailyDateLabel(last),12,MUTED));
   tx.setOnClickListener(v->toggle.run());
   r.addView(tx,new LinearLayout.LayoutParams(0,-2,1));c.addView(r);
   LinearLayout br=row();br.setPadding(0,dp(9),0,0);
   Button open=ghostBtn(t("👁 খুলুন (Open)","👁 Open"));
   open.setTextSize(13.5f);open.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
   open.setOnClickListener(v->openPdfItems(items,pdfYearFile(year),
    pdfYearTitle(year)));br.addView(open);
   Button dl=accentBtn(t("⬇ Download","⬇ Download"));
   dl.setTextSize(13.5f);
   LinearLayout.LayoutParams dlp=new LinearLayout.LayoutParams(0,-2,1);
   dlp.setMargins(dp(8),0,0,0);dl.setLayoutParams(dlp);
   dl.setOnClickListener(v->exportPdfItems(items,pdfYearFile(year),
    pdfYearTitle(year)));br.addView(dl);
   c.addView(br);content.addView(c);}}
 void exportPdfItems(List<DItem> src,String fileName,String title){
  if(src.isEmpty()){toast(t("PDF বানানোর মতো তথ্য নেই",
   "Nothing to export"));return;}
  toast(t("PDF তৈরি হচ্ছে…","Creating PDF…"));
  new Thread(()->{try{byte[] pdf=buildPdf(src,title);
   runOnUiThread(()->{pendingPdf=pdf;
   Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);
   i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("application/pdf");
   i.putExtra(Intent.EXTRA_TITLE,fileName);
   try{startActivityForResult(i,53);}catch(Exception e){pendingPdf=null;
    toast(t("PDF বানানো যায়নি","Could not create PDF"));}});
  }catch(Exception e){runOnUiThread(()->toast(t("PDF বানানো যায়নি","Could not create PDF")));}}).start();}
 void openPdfItems(List<DItem> src,String fileName,String title){
  if(src.isEmpty()){toast(t("PDF বানানোর মতো তথ্য নেই",
   "Nothing to export"));return;}
  toast(t("PDF তৈরি হচ্ছে…","Creating PDF…"));
  new Thread(()->{try{File f=new File(getCacheDir(),
   System.currentTimeMillis()+"-"+fileName);
   FileOutputStream o=new FileOutputStream(f);
   o.write(buildPdf(src,title));o.close();runOnUiThread(()->{try{
   Intent i=new Intent(Intent.ACTION_VIEW);
   i.setDataAndType(ShareProvider.uriFor(this,f),"application/pdf");
   i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
   i.setClipData(ClipData.newUri(getContentResolver(),fileName,i.getData()));
   startActivity(Intent.createChooser(i,title));
  }catch(ActivityNotFoundException e){
   toast(t("PDF খোলার app পাওয়া যায়নি — Download করে খুলুন",
    "No PDF viewer found — download it instead"));
  }catch(Exception e){toast(t("PDF খোলা যায়নি","Could not open PDF"));}});}
  catch(Exception e){runOnUiThread(()->toast(t("PDF খোলা যায়নি","Could not open PDF")));}}).start();}
 // Compact yearly PDF: ONLY serial number, question and answer,
 // many entries per page, chronological (serial ascending).
 byte[] buildPdf(List<DItem> src,String title)throws Exception{
  List<DItem> items=new ArrayList<>(src);
  Collections.sort(items,(a,b)->a.serial!=b.serial
   ?Integer.compare(a.serial,b.serial):a.date.compareTo(b.date));
  android.graphics.pdf.PdfDocument doc=new android.graphics.pdf.PdfDocument();
  final int W=595,H=842,margin=36,top=76,bottom=H-42;
  Paint head=new Paint(Paint.ANTI_ALIAS_FLAG);head.setTextSize(16);
  head.setTypeface(Typeface.DEFAULT_BOLD);head.setColor(0xFF07301E);
  Paint sub=new Paint(Paint.ANTI_ALIAS_FLAG);sub.setTextSize(9.5f);
  sub.setColor(0xFF666666);
  Paint qPaint=new Paint(Paint.ANTI_ALIAS_FLAG);qPaint.setTextSize(10.5f);
  qPaint.setColor(0xFF1A1A1A);
  Paint aPaint=new Paint(Paint.ANTI_ALIAS_FLAG);aPaint.setTextSize(10.5f);
  aPaint.setTypeface(Typeface.DEFAULT_BOLD);aPaint.setColor(0xFF0B5A34);
  Paint linePaint=new Paint();linePaint.setColor(0xFFD4AF37);
  linePaint.setStrokeWidth(1.6f);
  int pageNo=0;android.graphics.pdf.PdfDocument.Page page=null;Canvas cv=null;
  int y=top;
  for(DItem d:items){
   List<String> qLines=wrapText(t("নং ","No. ")+num(d.serial)+". "+
    t("প্রশ্ন: ","Q: ")+d.q(bn()),qPaint,W-margin*2);
   List<String> aLines=wrapText(t("উত্তর: ","A: ")+d.a(bn()),
    aPaint,W-margin*2-14);
   int need=qLines.size()*14+aLines.size()*14+7;
   if(page==null||(y+need>bottom&&need<bottom-top)){
    if(page!=null){drawPdfFooter(cv,W,H,margin,pageNo,sub);doc.finishPage(page);}
    pageNo++;
    page=doc.startPage(new android.graphics.pdf.PdfDocument.PageInfo
     .Builder(W,H,pageNo).create());
    cv=page.getCanvas();y=top;
    drawPdfBranding(cv,W,H,margin,title,items.size(),pageNo,head,sub,linePaint);}
   for(String ln:qLines){cv.drawText(ln,margin,y,qPaint);y+=14;}
   for(String ln:aLines){cv.drawText(ln,margin+14,y,aPaint);y+=14;}
   y+=7;}
  if(page!=null){drawPdfFooter(cv,W,H,margin,pageNo,sub);doc.finishPage(page);}
  ByteArrayOutputStream out=new ByteArrayOutputStream();
  doc.writeTo(out);doc.close();return out.toByteArray();}
 // App-promotion branding on every PDF page: header band, light diagonal
 // watermark and footer. App name/tagline only — never personal information.
 void drawPdfBranding(Canvas cv,int W,int H,int margin,String title,int total,
   int pageNo,Paint head,Paint sub,Paint linePaint){
  Paint band=new Paint();band.setColor(0xFF07301E);
  cv.drawRect(0,0,W,58,band);
  Paint brand=new Paint(head);brand.setColor(0xFFFFFFFF);brand.setTextSize(17);
  cv.drawText("My GK Master",margin,27,brand);
  Paint tag=new Paint(sub);tag.setColor(0xFFF2C94C);tag.setTextSize(9.5f);
  String tagline=t("জ্ঞান বাড়ান, Master হোন","Grow your knowledge, become a Master");
  cv.drawText(tagline,W-margin-tag.measureText(tagline),27,tag);
  Paint ttl=new Paint(sub);ttl.setColor(0xFFD9EADF);ttl.setTextSize(9.5f);
  String line=title+" • "+num(total)+t("টি তথ্য"," items");
  cv.drawText(line,margin,46,ttl);
  cv.drawLine(0,58,W,58,linePaint);
  Paint wm=new Paint(Paint.ANTI_ALIAS_FLAG);wm.setColor(0xFF0B5A34);
  wm.setAlpha(18);wm.setTextSize(54);wm.setTypeface(Typeface.DEFAULT_BOLD);
  String w="My GK Master";cv.save();cv.rotate(-30,W/2f,H/2f);
  cv.drawText(w,(W-wm.measureText(w))/2f,H/2f,wm);cv.restore();}
 void drawPdfFooter(Canvas cv,int W,int H,int margin,int pageNo,Paint sub){
  Paint line=new Paint();line.setColor(0xFFD4AF37);line.setStrokeWidth(1.2f);
  cv.drawLine(margin,H-34,W-margin,H-34,line);
  String s="My GK Master • "+t("প্রতিদিন MCQ অনুশীলন করুন","Practice MCQs every day")
   +" • "+t("পৃষ্ঠা ","Page ")+num(pageNo);
  cv.drawText(s,(W-sub.measureText(s))/2f,H-19,sub);}
 List<String> wrapText(String text,Paint paint,float maxW){
  List<String> out=new ArrayList<>();StringBuilder cur=new StringBuilder();
  for(String word:text.split(" ")){
   String trial=cur.length()==0?word:cur+" "+word;
   if(paint.measureText(trial)>maxW&&cur.length()>0){
    out.add(cur.toString());cur=new StringBuilder(word);}
   else cur=new StringBuilder(trial);
   while(paint.measureText(cur.toString())>maxW&&cur.length()>1){
    int cut=cur.length()-1;
    while(cut>1&&paint.measureText(cur.substring(0,cut))>maxW)cut--;
    out.add(cur.substring(0,cut));
    cur=new StringBuilder(cur.substring(cut));}}
  if(cur.length()>0)out.add(cur.toString());
  if(out.isEmpty())out.add("");return out;}

 // ---------- quiz ----------
 List<Q> quizQs=new ArrayList<>();int qIdx=0,qScore=0,qCorrect=0,qWrong=0,cutPer=0,hintsLeft=3,fiftyLeft=2;
 String quizCat="";List<String> review=new ArrayList<>();boolean answered=false;
 int timeLeft=30,quizTimerSecs=30,qBlank=0;boolean hintUsed=false,fiftyUsed=false,resumedQuestion=false;
 JSONObject pendingCatStats=new JSONObject();Runnable timerRun;List<Button> optBtns=new ArrayList<>();int correctPos=0;
 TextView timerTv,feedbackTv;boolean quizActive=false;
 int savedQuizTimer(){int v=sp().getInt("quiz_timer_secs",30);
  return v==0?0:Math.max(1,Math.min(3600,v));}
 String quizTimerLabel(int secs){return secs==0?t("Timer নেই","No timer")
  :num(secs)+t(" সেকেন্ড"," seconds");}
 void quizSetup(String[] c){fetchBank();
  if(sp().contains("saved_quiz")){LinearLayout b=new LinearLayout(this);
   b.setOrientation(LinearLayout.VERTICAL);
   b.addView(tv(c[2]+" "+(bn()?c[0]:c[1]),18,TEXT,true));
   TextView m=tv(t("আগের Quiz মাঝপথে আছে। আগের জায়গা থেকে চালিয়ে যাবেন, নাকি নতুন শুরু করবেন?",
    "A quiz is in progress. Continue it or start new?"),15,MUTED);
   m.setPadding(0,dp(8),0,dp(6));b.addView(m);Dialog d=dialog(b);
   addBtn(b,t("▶ Continue Game","▶ Continue Game"),true,()->{d.dismiss();resumeSaved();});
   addBtn(b,t("🆕 New Game","🆕 New Game"),false,()->{d.dismiss();
    sp().edit().remove("saved_quiz").apply();quizSetup(c);});
   addBtn(b,t("✕ বাতিল (Cancel)","✕ Cancel"),false,d::dismiss);d.show();return;}
  LinearLayout b=col();
  b.addView(tv(c[2]+" "+(bn()?c[0]:c[1]),19,TEXT,true));
  b.addView(tv(t("Category, প্রশ্ন, Timer ও Cut Mark বেছে Quiz শুরু করুন",
   "Choose categories, questions, timer and cut mark, then start"),13,MUTED));
  final Set<String> cats=savedCats("quiz_cats",null);
  if(!sp().contains("quiz_cats")||!cats.contains(c[0])){
   cats.clear();cats.add(c[0]);}
  final int[] count={10};final int[] timer={savedQuizTimer()};
  TextView summary=tv("",16,ACCENT,true);
  TextView summarySub=tv("",13,MUTED);
  summaryCard(b,summary,summarySub);
  LinearLayout countSec=setupSection(b,t("১. কয়টি প্রশ্ন?","1. How many questions?"));
  LinearLayout countRow=row();countSec.addView(countRow);
  LinearLayout timerSec=setupSection(b,t("২. ⏱️ প্রতি প্রশ্নে Timer","2. ⏱️ Timer per question"));
  LinearLayout timerRow1=row(),timerRow2=row();
  timerSec.addView(timerRow1);timerSec.addView(timerRow2);
  EditText custom=input(t("Custom Timer — সেকেন্ড","Custom timer — seconds"),false);
  custom.setInputType(InputType.TYPE_CLASS_NUMBER);timerSec.addView(custom);
  LinearLayout cutSec=setupSection(b,t("৩. ✂️ Cut Mark (Negative Marking)","3. ✂️ Cut Mark (negative marking)"));
  LinearLayout cutRow=row();cutSec.addView(cutRow);
  cutSec.addView(tv(t("Half: ২ ভুল = −১ • Quarter: ৪ ভুল = −১","Half: 2 wrong = −1 • Quarter: 4 wrong = −1"),12,MUTED));
  EditText customCut=input(t("Custom — কয় ভুলে −১? (যেমন ৩)","Custom — how many wrong = −1? (e.g. 3)"),false);
  customCut.setInputType(InputType.TYPE_CLASS_NUMBER);cutSec.addView(customCut);
  LinearLayout catSec=setupSection(b,t("৪. Category বেছে নিন (একটি / একাধিক / সব)","4. Choose categories (one / several / all)"));
  LinearLayout catBox=col();catSec.addView(catBox);
  final int[] qCut={sp().getInt("quiz_cut_per",0)};
  Runnable[] refresh=new Runnable[1];
  refresh[0]=()->{summary.setText("🧠 "+num(count[0])+t(" প্রশ্ন • ⏱️ "," questions • ⏱️ ")+
    quizTimerLabel(timer[0]));
   summarySub.setText(cutLabel(qCut[0])+"\n"+catsLabel(cats)+
    " • "+num(catsQ(cats).size())+t("টি প্রশ্ন আছে"," questions available"));
   fillCatPicker(catBox,cats,()->refresh[0].run());
   countRow.removeAllViews();
   for(int n:new int[]{5,10,15,20,30}){final int nn=n;
    countRow.addView(chip(num(nn),count[0]==nn,()->{count[0]=nn;refresh[0].run();}));}
   timerRow1.removeAllViews();timerRow2.removeAllViews();
   int[] secs={5,10,15,20,30};
   for(int i=0;i<secs.length;i++){final int sec=secs[i];
    (i<3?timerRow1:timerRow2).addView(chip(num(sec)+t(" সে."," sec"),timer[0]==sec,
     ()->{timer[0]=sec;custom.setText("");refresh[0].run();}));}
   timerRow2.addView(chip(t("Timer নেই","No timer"),timer[0]==0,
    ()->{timer[0]=0;custom.setText("");refresh[0].run();}));
   cutRow.removeAllViews();
   for(int per:new int[]{0,2,4}){final int pp=per;
    cutRow.addView(chip(cutChipLabel(pp),qCut[0]==pp,
     ()->{qCut[0]=pp;customCut.setText("");refresh[0].run();}));}};
  b.addView(tv(t("💡 Hint ৩টি, 50/50 ২টি প্রতি Quiz-এ। পছন্দ মনে রাখা হবে।",
   "💡 3 hints, 2 fifty-fifty per quiz. Choices are remembered."),12.5f,MUTED));
  Dialog d=dialog(b);refresh[0].run();
  addBtn(b,t("▶ Quiz শুরু করুন","▶ Start Quiz"),true,()->{
   int cv=parseNum(custom.getText().toString());if(cv>0)timer[0]=cv;
   if(timer[0]<0||timer[0]>3600){toast(t("Custom Timer ১–৩৬০০ সেকেন্ডের মধ্যে দিন",
    "Custom timer must be 1–3600 seconds"));return;}
   int ccut=parseNum(customCut.getText().toString());if(ccut>0)qCut[0]=ccut;
   if(qCut[0]<0||qCut[0]==1||qCut[0]>20){toast(t("Cut Mark: কয় ভুলে −১ তা ২–২০-এর মধ্যে দিন",
    "Cut mark: wrong-per-minus must be 2–20"));return;}
   if(cats.isEmpty()){toast(t("অন্তত একটি Category select করুন",
    "Select at least one category"));return;}
   int pool=catsQ(cats).size();
   if(count[0]>pool){toast(t("Select করা Category-তে মাত্র ","Only ")+num(pool)+
    t("টি প্রশ্ন আছে — প্রশ্ন কমান বা আরো Category / সব Category select করুন",
     " questions in the selected categories — fewer questions or select more / all categories"));return;}
   sp().edit().putInt("quiz_timer_secs",timer[0]).putInt("quiz_cut_per",qCut[0])
    .putString("quiz_cats",catsJson(cats)).apply();
   d.dismiss();startQuizCats(new LinkedHashSet<>(cats),count[0]);});
  final String[] catStudy=c;
  LinearLayout actRow=row();
  Button study=ghostBtn(t("📖 Study করুন","📖 Study"));
  study.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
  study.setOnClickListener(v->{d.dismiss();studyCat=catStudy;show("study");});
  actRow.addView(study);
  Button cancel=ghostBtn(t("✕ বাতিল","✕ Cancel"));
  cancel.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
  cancel.setOnClickListener(v->d.dismiss());actRow.addView(cancel);
  b.addView(actRow);d.show();}
 void startDaily(){modelMode=false;List<Q> pool=new ArrayList<>(allQ);
  long seed=bdDay();
  Collections.shuffle(pool,new Random(seed));
  beginQuiz(t("আজকের Quiz","Today's Quiz"),pool.subList(0,Math.min(10,pool.size())));}
 void startQuiz(String catBn,int n){modelMode=false;List<Q> pool=catQ(catBn);
  Collections.shuffle(pool);beginQuiz(catBn,pool.subList(0,Math.min(n,pool.size())));}
 void startQuizCats(Set<String> cats,int n){modelMode=false;
  List<Q> pool=catsQ(cats);Collections.shuffle(pool);
  String label=cats.size()==1?cats.iterator().next():catsLabel(cats);
  beginQuiz(label,pool.subList(0,Math.min(n,pool.size())));}
 void beginQuiz(String cat,List<Q> qs){
  if(!quizActive&&sp().contains("saved_quiz")){
   confirm(t("⏸ মাঝপথে Quiz আছে","⏸ Quiz in progress"),
    t("আগের Quiz বাদ দিয়ে নতুন শুরু করবেন?","Discard the saved quiz and start new?"),
    ()->{sp().edit().remove("saved_quiz").apply();beginQuiz(cat,qs);});return;}
  pushBack(screen,"quiz");
  quizCat=cat;quizQs=new ArrayList<>(qs);pendingCatStats=new JSONObject();qBlank=0;
  quizTimerSecs=modelMode?0:savedQuizTimer();
  cutPer=sp().getInt(modelMode?"model_cut_per":"quiz_cut_per",0);
  qIdx=0;qScore=0;qCorrect=0;qWrong=0;hintsLeft=3;fiftyLeft=2;review.clear();quizActive=true;
  screen="quiz";buildScaffold();showQuestion();}
 void showQuestion(){content.removeAllViews();answered=false;if(!resumedQuestion){hintUsed=false;fiftyUsed=false;}optBtns.clear();
  if(qIdx>=quizQs.size()){finishQuiz();return;}
  Q q=quizQs.get(qIdx);
  LinearLayout head=card();
  head.addView(tv(quizCat+" • "+t("প্রশ্ন ","Question ")+num(qIdx+1)+"/"+num(quizQs.size())+
   (modelMode?"":" • ⭐ "+num(qScore)),14,ACCENT,true));
  timerTv=tv(modelMode?"⏱️ "+t("মোট বাকি ","Total left ")+num(modelSecsLeft/60)+":"+
   Prefs.num(this,String.format(Locale.US,"%02d",modelSecsLeft%60))
   :quizTimerSecs==0?"⏱️ "+t("Timer নেই","No timer"):"⏱️ "+num(quizTimerSecs),16,TEXT,true);
  head.addView(timerTv);
  content.addView(head);
  LinearLayout qc=card();qc.addView(tv(q.q(bn()),17,TEXT,true));content.addView(qc);
  List<Integer> order=new ArrayList<>(Arrays.asList(0,1,2,3));Collections.shuffle(order);
  correctPos=order.indexOf(0);
  String[] opts=q.opts(bn());
  for(int i=0;i<4;i++){int oi=order.get(i);
   Button b=ghostBtn("ABCD".charAt(i)+". "+opts[oi]);b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
   lp.setMargins(dp(14),dp(4),dp(14),dp(4));b.setLayoutParams(lp);
   final int pos=i;b.setOnClickListener(v->answer(pos));optBtns.add(b);content.addView(b);}
  feedbackTv=tv("",15,TEXT,true);feedbackTv.setPadding(dp(16),dp(8),dp(16),dp(4));
  content.addView(feedbackTv);
  LinearLayout r=row();r.setPadding(dp(10),0,dp(10),0);
  Button bm=ghostBtn(prefSet("q_bookmarks").contains(q.qBn)?"🔖":"☆ Bookmark");
  bm.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
  bm.setOnClickListener(v->{Set<String> k=prefSet("q_bookmarks");
   if(k.contains(q.qBn)){k.remove(q.qBn);bm.setText("☆ Bookmark");}
   else{k.add(q.qBn);bm.setText("🔖");}
   savePrefSet("q_bookmarks",k);});
  r.addView(bm);
  Button hint=ghostBtn("💡 Hint ("+num(hintsLeft)+")");
  hint.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
  hint.setOnClickListener(v->useHint(hint));if(!modelMode)r.addView(hint);
  Button ff=ghostBtn("50/50 ("+num(fiftyLeft)+")");
  ff.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
  ff.setOnClickListener(v->useFifty(ff));if(!modelMode)r.addView(ff);
  if(modelMode){Button skip=ghostBtn(t("⏭ Skip (blank রাখুন)","⏭ Skip (leave blank)"));
   skip.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
   skip.setOnClickListener(v->answer(-2));r.addView(skip);}
  content.addView(r);
  startTimer();}
 void startTimer(){stopTimer();
  if(!modelMode&&quizTimerSecs==0){timeLeft=0;return;}
  if(!modelMode){if(resumedQuestion)resumedQuestion=false;else timeLeft=quizTimerSecs;}
  timerRun=new Runnable(){public void run(){if(!quizActive)return;
   if(modelMode){modelSecsLeft--;
    if(timerTv!=null){timerTv.setText("⏱️ "+t("মোট বাকি ","Total left ")+
      num(Math.max(0,modelSecsLeft/60))+":"+
      Prefs.num(MainActivity.this,String.format(Locale.US,"%02d",Math.max(0,modelSecsLeft%60))));
     timerTv.setTextColor(modelSecsLeft<=10?BAD:TEXT);}
    if(modelSecsLeft<=0){modelTimeUp();return;}}
   else{if(answered)return;timeLeft--;
    if(timerTv!=null){timerTv.setText("⏱️ "+num(Math.max(0,timeLeft)));
     timerTv.setTextColor(timeLeft<=5?BAD:TEXT);}
    if(timeLeft<=0){answer(-1);return;}}
   handler.postDelayed(this,1000);}};
  handler.postDelayed(timerRun,1000);}
 void stopTimer(){if(timerRun!=null)handler.removeCallbacks(timerRun);}
 void modelTimeUp(){if(!quizActive||!modelMode)return;stopTimer();
  int start=answered?qIdx+1:qIdx;
  Set<String> w=prefSet("q_wrong");boolean changed=false;
  for(int i=start;i<quizQs.size();i++){Q q=quizQs.get(i);
   if(w.add(q.qBn))changed=true;
   review.add("⏰ "+q.q(bn())+"\n"+t("সময় শেষ — উত্তর দেওয়া হয়নি। সঠিক উত্তর: ",
    "Time up — not answered. Correct answer: ")+q.opts(bn())[0]);}
  if(changed)savePrefSet("q_wrong",w);
  qBlank+=Math.max(0,quizQs.size()-start);
  qIdx=quizQs.size();answered=true;
  toast(t("⏰ মোট সময় শেষ — Auto Submit হয়েছে","⏰ Total time up — auto-submitted"));
  finishQuiz();}
 void useHint(Button b){if(answered||hintUsed)return;hintUsed=true;b.setEnabled(false);b.setAlpha(0.5f);
  if(hintsLeft<=0){toast(t("Hint শেষ","No hints left"));return;}
  hintsLeft--;b.setText("💡 Hint ("+num(hintsLeft)+")");
  Q q=quizQs.get(qIdx);String ans=q.opts(bn())[0];
  String first=ans.isEmpty()?"":ans.substring(0,Math.min(1,ans.length()));
  feedbackTv.setText(t("💡 সঠিক উত্তরের প্রথম অক্ষর: ","💡 First letter of correct answer: ")+first+
   " • "+q.cat(bn()));sound(880,80);}
 void useFifty(Button b){if(answered||fiftyUsed)return;fiftyUsed=true;b.setEnabled(false);b.setAlpha(0.5f);
  if(fiftyLeft<=0){toast(t("50/50 শেষ","No fifty-fifty left"));return;}
  fiftyLeft--;b.setText("50/50 ("+num(fiftyLeft)+")");
  List<Integer> wrong=new ArrayList<>();
  for(int i=0;i<4;i++)if(i!=correctPos&&optBtns.get(i).isEnabled())wrong.add(i);
  Collections.shuffle(wrong);
  for(int i=0;i<Math.min(2,wrong.size());i++){Button wb=optBtns.get(wrong.get(i));
   wb.setEnabled(false);wb.setAlpha(0.35f);}sound(660,80);}
 void answer(int pos){if(answered)return;answered=true;if(!modelMode)stopTimer();
  Q q=quizQs.get(qIdx);boolean ok=pos==correctPos;
  if(pos<0)qBlank++;else if(!ok)qWrong++;
  try{JSONObject one=pendingCatStats.optJSONObject(q.catBn);
   if(one==null)one=new JSONObject();
   one.put("answered",one.optInt("answered")+1);
   if(ok)one.put("correct",one.optInt("correct")+1);
   pendingCatStats.put(q.catBn,one);}catch(Exception ignored){}
  if(!ok){Set<String> w=prefSet("q_wrong");
   if(w.add(q.qBn))savePrefSet("q_wrong",w);}
  else{Set<String> w=prefSet("q_wrong");
   if(w.remove(q.qBn))savePrefSet("q_wrong",w);}
  for(int i=0;i<4;i++){Button b=optBtns.get(i);b.setEnabled(false);
   if(modelMode){if(i==pos)b.setBackground(gd(ACCENT,0,14));}
   else if(i==correctPos)b.setBackground(gd(GOOD,0,14));
   else if(i==pos)b.setBackground(gd(BAD,0,14));}
  int gained=0;
  if(ok){gained=modelMode||quizTimerSecs==0?10:10+Math.min(10,Math.max(0,timeLeft/3));qScore+=gained;qCorrect++;
  try{JSONObject one=pendingCatStats.optJSONObject(q.catBn);if(one!=null){one.put("score",one.optInt("score")+gained);pendingCatStats.put(q.catBn,one);}}catch(Exception ignored){}}
  String correct=q.opts(bn())[0];
  feedbackTv.setText(modelMode?t("উত্তর নেওয়া হয়েছে — পরের প্রশ্নে যান।",
     "Answer recorded — go to the next question.")
   :(ok?t("✅ সঠিক! +","✅ Correct! +")+num(gained)
    :pos==-2?t("⏭ Skip করা হয়েছে। সঠিক উত্তর: ","⏭ Skipped. Correct answer: ")+correct
    :pos<0?t("⏰ সময় শেষ! সঠিক উত্তর: ","⏰ Time up! Correct answer: ")+correct
    :t("❌ ভুল। সঠিক উত্তর: ","❌ Wrong. Correct answer: ")+correct)
   +(q.exp(bn()).isEmpty()?"":"\n"+q.exp(bn())));
  review.add((ok?"✅ ":pos==-2?"⏭ ":pos<0?"⏰ ":"❌ ")+q.q(bn())+"\n"+t("সঠিক উত্তর: ","Correct answer: ")+correct);
  sound(modelMode?660:ok?1046:220,modelMode?80:ok?160:220);
  if(sp().getBoolean("vibrate",true))try{((Vibrator)getSystemService(VIBRATOR_SERVICE))
   .vibrate(modelMode?40:ok?40:120);}catch(Exception ignored){}
  Button next=accentBtn(qIdx+1>=quizQs.size()?t("🏁 Result দেখুন","🏁 See Result"):t("▶ পরের প্রশ্ন","▶ Next Question"));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
  lp.setMargins(dp(14),dp(8),dp(14),dp(8));next.setLayoutParams(lp);
  next.setOnClickListener(v->{qIdx++;saveQuizState();showQuestion();});
  content.addView(next);saveQuizState();}
 void finishQuiz(){if(!quizActive)return;stopTimer();quizActive=false;boolean wasModel=modelMode;modelMode=false;sp().edit().remove("saved_quiz").apply();
  int achBefore=achUnlocked(sp().getInt("played",0),sp().getInt("correct_total",0),
   points(),sp().getInt("streak",0),sp().getInt("perfect",0));
  int levelBefore=level(),streakBefore=sp().getInt("streak",0);
  long intoBefore=points()%500,lastDayBefore=sp().getLong("last_day",0);
  long today=bdDay();
  SharedPreferences.Editor e=sp().edit();
  e.putLong("points",points()+qScore);
  e.putInt("played",sp().getInt("played",0)+1);
  e.putInt("answered",sp().getInt("answered",0)+quizQs.size());
  e.putInt("correct_total",sp().getInt("correct_total",0)+qCorrect);
  e.putInt("best",Math.max(sp().getInt("best",0),qScore));
  if(qCorrect==quizQs.size()&&!quizQs.isEmpty())e.putInt("perfect",sp().getInt("perfect",0)+1);
  long last=sp().getLong("last_day",0);
  if(last!=today)e.putInt("streak",last==today-1?sp().getInt("streak",0)+1:1);
  e.putLong("last_day",today);
  try{JSONObject cs=new JSONObject(sp().getString("cat_stats","{}"));
   Iterator<String> kit=pendingCatStats.keys();
   while(kit.hasNext()){String k=kit.next();JSONObject add=pendingCatStats.getJSONObject(k);
    JSONObject one=cs.optJSONObject(k);if(one==null)one=new JSONObject();
    one.put("played",one.optInt("played")+1);
    one.put("correct",one.optInt("correct")+add.optInt("correct"));
    one.put("answered",one.optInt("answered")+add.optInt("answered"));
    one.put("best",Math.max(one.optInt("best"),add.optInt("score")));
    cs.put(k,one);}
   e.putString("cat_stats",cs.toString());}catch(Exception ignored){}
  try{JSONArray hist=new JSONArray(sp().getString("quiz_history","[]"));
   JSONObject item=new JSONObject();item.put("ts",System.currentTimeMillis());
   item.put("cat",quizCat);item.put("correct",qCorrect);
   item.put("total",quizQs.size());item.put("score",qScore);
   item.put("wrong",qWrong);item.put("blank",qBlank);item.put("model",wasModel);
   JSONArray nh=new JSONArray();nh.put(item);
   for(int i=0;i<Math.min(199,hist.length());i++)nh.put(hist.get(i));
   e.putString("quiz_history",nh.toString());}catch(Exception ignored){}
  e.apply();
  int achAfter=achUnlocked(sp().getInt("played",0),sp().getInt("correct_total",0),
   points(),sp().getInt("streak",0),sp().getInt("perfect",0));
  sp().edit().putInt("notif_ach_baseline",achAfter).apply();
  if(achAfter>achBefore)addNotif("achievement","ach:"+achAfter+":"+System.currentTimeMillis(),
   "🏅 নতুন Achievement আনলক হয়েছে!","🏅 New achievement unlocked!",
   "অভিনন্দন! মোট "+achAfter+"টি Achievement আনলক হয়েছে। পরিসংখ্যানে দেখুন।",
   "Congratulations! "+achAfter+" achievements unlocked in total. See Statistics.",true);
  // progress notifications: level / goal / streak (in-app + system)
  int levelAfter=level(),streakAfter=sp().getInt("streak",0);
  long intoAfter=points()%500;
  if(levelAfter>levelBefore)addNotif("progress","level:"+levelAfter,
   "🎚️ Level Up! এখন Level "+levelAfter,"🎚️ Level Up! Now Level "+levelAfter,
   "অভিনন্দন! মোট Points এখন "+points()+"। পরের Level "+(levelAfter+1)+
    "-এর জন্য আর "+(500-intoAfter)+" Points লাগবে।",
   "Congratulations! "+points()+" points in total. "+(500-intoAfter)+
    " more points to Level "+(levelAfter+1)+".",true);
  else if(intoBefore<250&&intoAfter>=250)addNotif("progress",
   "level-progress:"+levelAfter+":50",
   "📈 Level "+(levelAfter+1)+"-এর অর্ধেক পথ হয়ে গেছে!",
   "📈 Halfway to Level "+(levelAfter+1)+"!",
   "এই Level-এ "+intoAfter+"/500 Points হয়েছে। আর "+(500-intoAfter)+
    " Points হলেই Level "+(levelAfter+1)+"।",
   intoAfter+"/500 points in this level. "+(500-intoAfter)+
    " more points to Level "+(levelAfter+1)+".",true);
  else if(intoBefore<400&&intoAfter>=400)addNotif("progress",
   "level-progress:"+levelAfter+":80",
   "📈 Level "+(levelAfter+1)+" প্রায় এসে গেছে!",
   "📈 Almost Level "+(levelAfter+1)+"!",
   "এই Level-এ "+intoAfter+"/500 Points হয়েছে। আর মাত্র "+(500-intoAfter)+
    " Points হলেই Level "+(levelAfter+1)+"।",
   intoAfter+"/500 points in this level. Only "+(500-intoAfter)+
    " more points to Level "+(levelAfter+1)+".",true);
  if(lastDayBefore!=today)addNotif("progress","daily-goal:"+today,
   "🎯 আজকের লক্ষ্য পূরণ হয়েছে!","🎯 Today's goal complete!",
   "আজকের Quiz খেলা হয়েছে। Points এখন "+points()+" • Level "+levelAfter+
    " • Streak "+streakAfter+" দিন।",
   "You played a quiz today. "+points()+" points • Level "+levelAfter+
    " • "+streakAfter+"-day streak.",true);
  if(streakAfter>streakBefore){int nextGoal=0;
   for(int g:new int[]{3,7,14,30,90,180,365})if(g>streakAfter){nextGoal=g;break;}
   addNotif("progress","streak-progress:"+today+":"+streakAfter,
    "🔥 Streak এখন "+streakAfter+" দিন!","🔥 "+streakAfter+"-day streak!",
    nextGoal>0?"আর "+(nextGoal-streakAfter)+" দিন খেললেই "+nextGoal+
      " দিনের Streak লক্ষ্য পূরণ হবে।"
     :"অসাধারণ! Streak ধরে রাখুন, প্রতিদিন Quiz খেলুন।",
    nextGoal>0?(nextGoal-streakAfter)+" more day(s) to reach the "+nextGoal+
      "-day streak goal."
     :"Amazing! Keep the streak going, play a quiz every day.",true);}
  sound(1318,300);
  // Result replaces the quiz in history: Back from Result returns to the
  // screen the quiz was started from, never back into the questions.
  screen="result";hasResult=true;resCorrect=qCorrect;resTotal=quizQs.size();
  resScore=qScore;resWrong=qWrong;resBlank=qBlank;resCutPer=cutPer;
  resLevel=level();resReview=new ArrayList<>(review);
  renderResult();}
 void renderResult(){screen="result";buildScaffold();content.removeAllViews();
  LinearLayout c=card();c.setGravity(Gravity.CENTER_HORIZONTAL);
  TextView big=tv("🏆",34,TEXT);big.setGravity(Gravity.CENTER);c.addView(big);
  TextView sc=tv(num(resCorrect)+"/"+num(resTotal)+t(" সঠিক"," correct"),20,ACCENT,true);
  sc.setGravity(Gravity.CENTER);c.addView(sc);
  TextView pt=tv("⭐ +"+num(resScore)+" Points • Level "+num(resLevel),16,TEXT,true);
  pt.setGravity(Gravity.CENTER);c.addView(pt);
  double cut=resCutPer>0?resWrong/(double)resCutPer:0;
  double totalMark=resCorrect-cut;
  TextView br=tv(t("✅ সঠিক: ","✅ Correct: ")+num(resCorrect)+
   t(" • ❌ ভুল: "," • ❌ Wrong: ")+num(resWrong)+
   t(" • ⏭ blank: "," • ⏭ blank: ")+num(resBlank)+
   (resCutPer>0?t("\n✂️ Cut Mark: −","\n✂️ Cut mark: −")+fmtMark(cut)+
    " ("+cutLabel(resCutPer)+")":"")+
   t("\n🏁 মোট Mark: ","\n🏁 Total mark: ")+fmtMark(totalMark)+
   " / "+num(resTotal),15,TEXT,true);
  br.setGravity(Gravity.CENTER);c.addView(br);content.addView(c);
  section(content,t("📝 Review","📝 Review"));
  for(String r:resReview){LinearLayout rc=card();rc.addView(tv(r,14,TEXT));content.addView(rc);}
  LinearLayout bc=card();
  addBtn(bc,t("🏠 হোমে যান","🏠 Go Home"),true,()->show("home"));
  content.addView(bc);}
 void saveQuizState(){if(!quizActive||quizQs.isEmpty()||qIdx>=quizQs.size())return;
  try{JSONObject o=new JSONObject();o.put("cat",quizCat);o.put("idx",qIdx);
   o.put("score",qScore);o.put("correct",qCorrect);o.put("hints",hintsLeft);o.put("fifty",fiftyLeft);
   o.put("quiz_timer",quizTimerSecs);o.put("model",modelMode);
   o.put("wrong",qWrong);o.put("blank",qBlank);o.put("cut_per",cutPer);
   o.put("answered",answered);o.put("hint_used",hintUsed);o.put("fifty_used",fiftyUsed);o.put("time_left",timeLeft);o.put("saved_at",System.currentTimeMillis());
   o.put("pending_cat",pendingCatStats.toString());
   o.put("model_left",modelSecsLeft);o.put("model_total",modelTotalSecs);
   JSONArray qs=new JSONArray();for(Q q:quizQs){JSONObject qo=new JSONObject();
   qo.put("catBn",q.catBn);qo.put("catEn",q.catEn);qo.put("qBn",q.qBn);qo.put("qEn",q.qEn);
   qo.put("bn",new JSONArray(Arrays.asList(q.bn)));qo.put("en",new JSONArray(Arrays.asList(q.en)));
   qo.put("exp",q.exp);qo.put("expEn",q.expEn);qs.put(qo);}
   o.put("qs",qs);JSONArray rv=new JSONArray();for(String r:review)rv.put(r);o.put("review",rv);
   sp().edit().putString("saved_quiz",o.toString()).apply();}catch(Exception ignored){}}
 void restoreQuiz(){if(sp().contains("saved_quiz")){resumeSaved();return;}
  if(quizActive&&!quizQs.isEmpty()&&qIdx<quizQs.size()){
   screen="quiz";buildScaffold();showQuestion();return;}
  goBackScreen("home");}
 void resumeSaved(){if(!screen.equals("quiz"))pushBack(screen,"quiz");try{JSONObject o=new JSONObject(sp().getString("saved_quiz","{}"));
  JSONArray qs=o.getJSONArray("qs");List<Q> list=new ArrayList<>();
  Map<String,Q> byBn=new HashMap<>();for(Q q:allQ)byBn.put(q.qBn,q);
  for(int i=0;i<qs.length();i++){JSONObject qo=qs.optJSONObject(i);Q q=qo!=null?new Q(qo):byBn.get(qs.optString(i));if(q!=null)list.add(q);}
  if(list.size()!=qs.length()){sp().edit().remove("saved_quiz").apply();show("home");return;}
  quizCat=o.optString("cat","");quizQs=list;
  qIdx=o.optInt("idx")+(o.optBoolean("answered")?1:0);
  if(qIdx>=list.size()){qScore=o.optInt("score");qCorrect=o.optInt("correct");
   qWrong=o.optInt("wrong");qBlank=o.optInt("blank");cutPer=o.optInt("cut_per");
   try{pendingCatStats=new JSONObject(o.optString("pending_cat","{}"));}catch(Exception ignored){}
   review.clear();JSONArray rv0=o.optJSONArray("review");
   if(rv0!=null)for(int i=0;i<rv0.length();i++)review.add(rv0.getString(i));
   modelMode=o.optBoolean("model",false);quizActive=true;finishQuiz();return;}
  qIdx=Math.max(0,qIdx);
  qScore=o.optInt("score");qCorrect=o.optInt("correct");
  hintsLeft=o.optInt("hints",3);fiftyLeft=o.optInt("fifty",2);
  quizTimerSecs=o.optInt("quiz_timer",savedQuizTimer());
  modelMode=o.optBoolean("model",false);modelTotalSecs=o.optInt("model_total",0);
  qWrong=o.optInt("wrong",0);qBlank=o.optInt("blank",0);cutPer=o.optInt("cut_per",0);
  try{pendingCatStats=new JSONObject(o.optString("pending_cat","{}"));}catch(Exception ignored){}
  long elapsed=Math.max(0,(System.currentTimeMillis()-o.optLong("saved_at",System.currentTimeMillis()))/1000);
  timeLeft=Math.max(0,o.optInt("time_left",quizTimerSecs)-(int)Math.min(elapsed,3600));
  modelSecsLeft=Math.max(0,o.optInt("model_left",modelTotalSecs)-(int)Math.min(elapsed,86400));review.clear();
  JSONArray rv=o.optJSONArray("review");
  if(rv!=null)for(int i=0;i<rv.length();i++)review.add(rv.getString(i));
  hintUsed=o.optBoolean("hint_used")&&!o.optBoolean("answered");fiftyUsed=o.optBoolean("fifty_used")&&!o.optBoolean("answered");quizActive=true;resumedQuestion=!o.optBoolean("answered");screen="quiz";buildScaffold();showQuestion();
 }catch(Exception e){show("home");}}
 void sound(int freq,int ms){if(!sp().getBoolean("sound",true)||!quizActive)return;
  new Thread(()->{try{int rate=44100;int n=rate*ms/1000;short[] buf=new short[n];
   for(int i=0;i<n;i++)buf[i]=(short)(Math.sin(2*Math.PI*freq*i/rate)*12000*(1.0-i/(double)n));
   AudioTrack at=new AudioTrack(AudioManager.STREAM_MUSIC,rate,
    AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT,n*2,AudioTrack.MODE_STATIC);
   at.write(buf,0,n);at.play();Thread.sleep(ms+60);at.release();}catch(Exception ignored){}}).start();}

 // ---------- stats & achievements ----------
 LinearLayout progressBar(float ratio,int color){
  LinearLayout bar=row();bar.setBackground(gd(CARD2,BORDER,8));
  bar.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(10)));
  float r=Math.max(0f,Math.min(1f,ratio));
  View fill=new View(this);fill.setBackground(gd(color,0,8));
  fill.setLayoutParams(new LinearLayout.LayoutParams(0,-1,Math.max(0.001f,r)));
  View rest=new View(this);
  rest.setLayoutParams(new LinearLayout.LayoutParams(0,-1,Math.max(0.001f,1-r)));
  bar.addView(fill);bar.addView(rest);return bar;}
 void statTile(LinearLayout r,String icon,String label,String val,String sub){
  LinearLayout c=col();c.setGravity(Gravity.CENTER_HORIZONTAL);
  c.setBackground(gd(CARD,BORDER,16));c.setPadding(dp(5),dp(11),dp(5),dp(11));
  c.setElevation(dp(2));
  TextView ic=tv(icon,18,TEXT);ic.setGravity(Gravity.CENTER);c.addView(ic);
  TextView v=tv(val,17,ACCENT,true);v.setGravity(Gravity.CENTER);c.addView(v);
  TextView l=tv(label,12,TEXT,true);l.setGravity(Gravity.CENTER);c.addView(l);
  if(sub!=null&&!sub.isEmpty()){
   TextView s=tv(sub,10.5f,MUTED);s.setGravity(Gravity.CENTER);c.addView(s);}
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
  lp.setMargins(dp(5),dp(4),dp(5),dp(4));r.addView(c,lp);}
 void legendRow(LinearLayout parent,int color,String label,String val){
  LinearLayout r=row();r.setPadding(0,dp(4),0,dp(4));
  TextView dot=tv("●",13,color,true);dot.setGravity(Gravity.CENTER);
  dot.setLayoutParams(new LinearLayout.LayoutParams(dp(22),-2));r.addView(dot);
  r.addView(tv(label,13.5f,TEXT),new LinearLayout.LayoutParams(0,-2,1));
  r.addView(tv(val,13.5f,TEXT,true));parent.addView(r);}
 boolean statsChartScore=false;
 void screenStats(){section(content,t("📊 পরিসংখ্যান","📊 Statistics"));
  final int played=sp().getInt("played",0),ans=sp().getInt("answered",0),
   cor=sp().getInt("correct_total",0),wrong=Math.max(0,ans-cor);
  final int acc=ans==0?0:Math.round(cor*100f/ans);
  final int streak=sp().getInt("streak",0),perfect=sp().getInt("perfect",0);
  // history-derived: model tests, last-7-days activity, today
  int modelCount=0,todayCount=0;int[] last7=new int[7];
  long todayStart=Calendar.getInstance().getTimeInMillis();
  Calendar cal=Calendar.getInstance();
  cal.set(Calendar.HOUR_OF_DAY,0);cal.set(Calendar.MINUTE,0);
  cal.set(Calendar.SECOND,0);cal.set(Calendar.MILLISECOND,0);
  todayStart=cal.getTimeInMillis();
  try{JSONArray hist=quizHistory();
   for(int i=0;i<hist.length();i++){JSONObject h=hist.optJSONObject(i);
    if(h==null)continue;
    if(h.optBoolean("model"))modelCount++;
    long ts=h.optLong("ts");if(ts<=0)continue;
    Calendar dc=Calendar.getInstance();dc.setTimeInMillis(ts);
    dc.set(Calendar.HOUR_OF_DAY,0);dc.set(Calendar.MINUTE,0);
    dc.set(Calendar.SECOND,0);dc.set(Calendar.MILLISECOND,0);
    long dayDiff=Math.round((todayStart-dc.getTimeInMillis())/86400000.0);
    if(dayDiff==0)todayCount++;
    if(dayDiff>=0&&dayDiff<7)last7[6-(int)dayDiff]++;
   }}catch(Exception ignored){}
  // ---- hero: level, points, streak ----
  LinearLayout hero=card();
  GradientDrawable hg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
   new int[]{0xFF0B4229,0xFF052E1B,0xFF02140C});
  hg.setCornerRadius(dp(18));hg.setStroke(dp(1),0xFFD4AF37);hero.setBackground(hg);
  hero.setElevation(dp(6));
  int cream=0xFFFFF8E7,soft=0xFFE8DCC0,amber=0xFFFFD700;
  LinearLayout hr=row();
  LinearLayout ht=col();
  ht.addView(tv(levelTitle(),15,amber,true));
  ht.addView(tv("⭐ "+num(points())+" Points",22,cream,true));
  ht.addView(tv(t("Level ","Level ")+num(level())+"  •  🔥 "+num(streak)+
   t(" দিনের Streak","-day streak"),13,soft,true));
  hr.addView(ht,new LinearLayout.LayoutParams(0,-2,1));
  TextView medal=tv(acc>=80?"🏆":acc>=60?"🥇":acc>=40?"🥈":"🎯",30,amber);
  medal.setGravity(Gravity.CENTER);
  medal.setLayoutParams(new LinearLayout.LayoutParams(dp(52),dp(52)));
  GradientDrawable mg=new GradientDrawable();mg.setShape(GradientDrawable.OVAL);
  mg.setColor(0x33000000);mg.setStroke(dp(1),0xFFD4AF37);medal.setBackground(mg);
  hr.addView(medal);hero.addView(hr);gap(hero,8);
  long into=points()%500;
  LinearLayout lr=row();
  lr.addView(tv(t("🎚️ Level ","🎚️ Level ")+num(level())+" → "+num(level()+1),
   13,cream,true),new LinearLayout.LayoutParams(0,-2,1));
  lr.addView(tv(num(into)+"/"+num(500),12.5f,soft,true));hero.addView(lr);gap(hero,5);
  LinearLayout bar=row();bar.setBackground(gd(0xFF123524,0xFFD4AF37,8));
  bar.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(10)));
  View fill=new View(this);fill.setBackground(gd(0xFFD4AF37,0,8));
  fill.setLayoutParams(new LinearLayout.LayoutParams(0,-1,
   Math.max(0.001f,into/500f)));
  View rest=new View(this);
  rest.setLayoutParams(new LinearLayout.LayoutParams(0,-1,
   Math.max(0.001f,1-into/500f)));
  bar.addView(fill);bar.addView(rest);hero.addView(bar);gap(hero,4);
  hero.addView(tv(t("আর ","")+num(500-into)+
   t(" Points হলেই Level "," more points to Level ")+num(level()+1),12,soft));
  content.addView(hero);
  // ---- summary tiles ----
  LinearLayout r1=row();r1.setPadding(dp(10),0,dp(10),0);
  statTile(r1,"🎮",t("Quiz খেলা","Quizzes"),num(played),
   t("Model Test ","Model Tests ")+num(modelCount));
  statTile(r1,"🎯",t("সঠিক হার","Accuracy"),num(acc)+"%",
   num(cor)+"/"+num(ans)+t(" উত্তর"," answers"));
  statTile(r1,"🏆",t("সেরা Score","Best Score"),num(sp().getInt("best",0)),
   t("এক Quiz-এ","in one quiz"));
  content.addView(r1);
  LinearLayout r2=row();r2.setPadding(dp(10),0,dp(10),0);
  statTile(r2,"✅",t("সঠিক উত্তর","Correct"),num(cor),
   t("ভুল ","Wrong ")+num(wrong));
  statTile(r2,"🔥",t("Streak","Streak"),num(streak)+t(" দিন"," days"),
   todayCount>0?t("আজ খেলা হয়েছে ✓","Played today ✓")
    :t("আজ এখনো খেলা হয়নি","Not played today yet"));
  statTile(r2,"💯",t("Perfect Quiz","Perfect"),num(perfect),
   t("সব উত্তর সঠিক","all answers correct"));
  content.addView(r2);
  if(played==0){LinearLayout c=card();
   c.addView(tv(t("এখনো কোনো Quiz খেলা হয়নি — প্রথম Quiz খেললেই এখানে আপনার Accuracy, Category ফল ও Achievement দেখাবে ইনশাআল্লাহ।",
    "No quiz played yet — play your first quiz and your accuracy, category results and achievements will show here, in sha Allah."),
    14,MUTED));
   addBtn(c,t("🎓 পরীক্ষা বিভাগে যান","🎓 Go to Exam Section"),true,
    ()->show("exam"));
   content.addView(c);}
  // ---- accuracy ring + legend ----
  section(content,t("🎯 সঠিক হারের হিসাব","🎯 Accuracy Breakdown"));
  LinearLayout ac=card();LinearLayout ar=row();
  ar.addView(new Views.Donut(this,acc,ACCENT,CARD2,TEXT,num(acc)+"%",
   t("সঠিক","correct")));
  LinearLayout legend=col();legend.setPadding(dp(14),0,0,0);
  legendRow(legend,GOOD,t("সঠিক উত্তর","Correct answers"),num(cor));
  legendRow(legend,BAD,t("ভুল / সময় শেষ","Wrong / timed out"),num(wrong));
  legendRow(legend,ACCENT,t("মোট প্রশ্ন","Total questions"),num(ans));
  legendRow(legend,MUTED,t("গড়ে প্রতি Quiz-এ সঠিক","Avg. correct per quiz"),
   played==0?num(0):fmtMark(cor/(double)played));
  ar.addView(legend,new LinearLayout.LayoutParams(0,-2,1));
  ac.addView(ar);content.addView(ac);
  // ---- last 7 days activity ----
  section(content,t("📅 শেষ ৭ দিনের অনুশীলন","📅 Last 7 Days of Practice"));
  LinearLayout lc=card();
  String[] wdBn={"রবি","সোম","মঙ্গল","বুধ","বৃহঃ","শুক্র","শনি"};
  String[] wdEn={"Sun","Mon","Tue","Wed","Thu","Fri","Sat"};
  List<String> dayLabels=new ArrayList<>();List<Integer> dayVals=new ArrayList<>();
  int weekTotal=0,activeDays=0;
  for(int i=0;i<7;i++){Calendar d=Calendar.getInstance();
   d.add(Calendar.DAY_OF_YEAR,i-6);
   dayLabels.add((bn()?wdBn[d.get(Calendar.DAY_OF_WEEK)-1]
     :wdEn[d.get(Calendar.DAY_OF_WEEK)-1])+" "+num(d.get(Calendar.DAY_OF_MONTH)));
   dayVals.add(last7[i]);weekTotal+=last7[i];if(last7[i]>0)activeDays++;}
  lc.addView(tv(t("এই সপ্তাহে ","This week: ")+num(weekTotal)+
   t("টি Quiz • "," quizzes • ")+num(activeDays)+
   t(" দিন অনুশীলন"," active days"),14,TEXT,true));
  lc.addView(Views.scrollableBars(
   new Views.Bars(this,dayLabels,dayVals,ACCENT,TEXT,MUTED,bn())));
  content.addView(lc);
  // ---- category chart (toggle) + breakdown ----
  final List<String[]> playedCats=new ArrayList<>();
  final List<int[]> playedVals=new ArrayList<>(); // acc, best, played, cor, ans
  try{JSONObject cs=new JSONObject(sp().getString("cat_stats","{}"));
   for(String[] cat:CATS){JSONObject one=cs.optJSONObject(cat[0]);
    if(one!=null&&one.optInt("answered")>0){playedCats.add(cat);
     playedVals.add(new int[]{
      Math.round(one.optInt("correct")*100f/one.optInt("answered")),
      one.optInt("best"),one.optInt("played"),one.optInt("correct"),
      one.optInt("answered")});}}
  }catch(Exception ignored){}
  section(content,t("📈 Category অনুযায়ী ফল","📈 Results by Category"));
  LinearLayout gc=card();
  if(playedCats.isEmpty()){
   gc.addView(tv(t("কোনো Category-তে এখনো Quiz খেলা হয়নি।",
    "No category played yet."),14,MUTED));
  }else{
   LinearLayout toggle=row();
   Button bAcc=btn(t("🎯 সঠিক হার %","🎯 Accuracy %"),CARD,TEXT);
   Button bScore=btn(t("🏆 সেরা Score","🏆 Best Score"),CARD,TEXT);
   bAcc.setTextSize(13.5f);bScore.setTextSize(13.5f);
   bAcc.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
   bScore.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
   toggle.addView(bAcc);toggle.addView(bScore);gc.addView(toggle);
   LinearLayout chartBox=col();gc.addView(chartBox);
   Runnable[] refresh=new Runnable[1];
   refresh[0]=()->{chartBox.removeAllViews();
    List<Integer> order=new ArrayList<>();
    for(int i=0;i<playedCats.size();i++)order.add(i);
    final int idx=statsChartScore?1:0;
    Collections.sort(order,(a,b)->Integer.compare(playedVals.get(b)[idx],
     playedVals.get(a)[idx]));
    List<String> labels=new ArrayList<>();List<Integer> vals=new ArrayList<>();
    for(int i:order){labels.add(bn()?playedCats.get(i)[0]:playedCats.get(i)[1]);
     vals.add(playedVals.get(i)[idx]);}
    chartBox.addView(Views.scrollableBars(statsChartScore
     ?new Views.Bars(this,labels,vals,ACCENT,TEXT,MUTED,bn())
     :new Views.Bars(this,labels,vals,ACCENT,TEXT,MUTED,bn(),100,"%")));
    bAcc.setBackground(gd(statsChartScore?CARD:ACCENT,
     statsChartScore?BORDER:0,14));
    bAcc.setTextColor(statsChartScore?TEXT:ONACC);
    bScore.setBackground(gd(statsChartScore?ACCENT:CARD,
     statsChartScore?0:BORDER,14));
    bScore.setTextColor(statsChartScore?ONACC:TEXT);};
   bAcc.setOnClickListener(v->{statsChartScore=false;refresh[0].run();});
   bScore.setOnClickListener(v->{statsChartScore=true;refresh[0].run();});
   refresh[0].run();}
  content.addView(gc);
  if(!playedCats.isEmpty()){
   section(content,t("🗂️ Category Breakdown","🗂️ Category Breakdown"));
   List<Integer> order=new ArrayList<>();
   for(int i=0;i<playedCats.size();i++)order.add(i);
   Collections.sort(order,(a,b)->{
    int c=Integer.compare(playedVals.get(b)[0],playedVals.get(a)[0]);
    return c!=0?c:Integer.compare(playedVals.get(b)[4],playedVals.get(a)[4]);});
   LinearLayout bc=card();
   for(int oi=0;oi<order.size();oi++){int i=order.get(oi);
    final String[] cat=playedCats.get(i);int[] v=playedVals.get(i);
    LinearLayout item=col();item.setPadding(0,dp(7),0,dp(7));
    LinearLayout top=row();
    top.addView(rowIcon(cat[2],16));
    top.addView(tv(bn()?cat[0]:cat[1],14.5f,TEXT,true),
     new LinearLayout.LayoutParams(0,-2,1));
    top.addView(tv(num(v[0])+"%",15,
     v[0]>=70?GOOD:v[0]>=40?ACCENT:BAD,true));
    item.addView(top);gap(item,4);
    item.addView(progressBar(v[0]/100f,v[0]>=70?GOOD:v[0]>=40?ACCENT:BAD));
    gap(item,3);
    item.addView(tv(t("সঠিক ","Correct ")+num(v[3])+"/"+num(v[4])+
     t(" • খেলা "," • Played ")+num(v[2])+
     t(" • সেরা Score "," • Best ")+num(v[1]),12,MUTED));
    item.setOnClickListener(x->quizSetup(cat));
    bc.addView(item);
    if(oi<order.size()-1){View div=new View(this);
     div.setBackgroundColor(BORDER);
     div.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(1)));
     bc.addView(div);}}
   int notPlayed=CATS.length-playedCats.size();
   if(notPlayed>0){gap(bc,6);
    bc.addView(tv(t("এখনো খেলা হয়নি: ","Not played yet: ")+num(notPlayed)+
     t("টি Category — Category-তে চাপ দিলেই Quiz শুরু করা যাবে।",
      " categories — tap a category to start its quiz."),12.5f,MUTED));}
   content.addView(bc);}
  weakCard(content);
  // ---- achievements ----
  section(content,t("🏅 Achievements","🏅 Achievements"));
  String[][] groups={{"🎮",t("Quiz খেলা","Quizzes Played")},
   {"✅",t("সঠিক উত্তর","Correct Answers")},{"⭐","Points"},
   {"🔥",t("Streak (দিন)","Streak (days)")},
   {"💯",t("Perfect Quiz","Perfect Quizzes")}};
  int[] values={played,cor,(int)Math.min(Integer.MAX_VALUE,points()),streak,perfect};
  int[][] ths={{1,5,10,25,50,100,250},{10,50,100,250,500,1000,2500},
   {100,500,1000,5000,10000,50000,100000},{2,3,7,14,30,90,365},
   {1,3,5,10,25,50,100}};
  int unlocked=0,total=0;String nextText=null;double nextRatio=-1;
  for(int i=0;i<groups.length;i++)for(int th:ths[i]){total++;
   if(values[i]>=th)unlocked++;
   else{double ratio=th==0?0:(double)values[i]/th;
    if(ratio>nextRatio){nextRatio=ratio;
     nextText=groups[i][0]+" "+groups[i][1]+" "+num(th)+
      t(" (এখন "," (now ")+num(values[i])+")";}}}
  LinearLayout sum=card();
  LinearLayout sr=row();
  sr.addView(tv(t("🏅 আনলক হয়েছে ","🏅 Unlocked ")+num(unlocked)+"/"+num(total),
   15,TEXT,true),new LinearLayout.LayoutParams(0,-2,1));
  sr.addView(tv(num(total==0?0:unlocked*100/total)+"%",15,ACCENT,true));
  sum.addView(sr);gap(sum,6);
  sum.addView(progressBar(total==0?0:(float)unlocked/total,ACCENT));gap(sum,4);
  sum.addView(tv(nextText==null?t("🎉 সব Achievement আনলক হয়ে গেছে!",
   "🎉 All achievements unlocked!")
   :t("পরের Achievement: ","Next achievement: ")+nextText,12.5f,MUTED));
  content.addView(sum);
  for(int i=0;i<groups.length;i++)
   achRow(groups[i][0]+" "+groups[i][1],values[i],ths[i]);}
 void achRow(String title,int value,int[] thresholds){
  int nextTh=-1,got=0;
  for(int th:thresholds){if(value>=th)got++;else if(nextTh<0)nextTh=th;}
  LinearLayout head=row();head.setPadding(dp(16),dp(10),dp(16),dp(0));
  head.addView(tv(title,15,TEXT,true),new LinearLayout.LayoutParams(0,-2,1));
  head.addView(tv(num(value),15,ACCENT,true));content.addView(head);
  TextView sub=tv(nextTh<0?t("🎉 এই সারির সব আনলক হয়েছে","🎉 All in this row unlocked")
   :t("পরের লক্ষ্য ","Next goal ")+num(nextTh)+t(" — আর "," — ")+
    num(nextTh-value)+t(" বাকি"," to go")+"  •  "+num(got)+"/"+num(thresholds.length),
   12,MUTED);
  sub.setPadding(dp(16),0,dp(16),dp(2));content.addView(sub);
  HorizontalScrollView hs=new HorizontalScrollView(this);
  hs.setHorizontalScrollBarEnabled(false);
  LinearLayout r=row();r.setPadding(dp(12),dp(4),dp(12),dp(8));
  for(int th:thresholds){boolean has=value>=th,isNext=th==nextTh;
   LinearLayout c=col();c.setGravity(Gravity.CENTER_HORIZONTAL);
   c.setBackground(gd(has?ACCENT:CARD2,has?0:isNext?ACCENT:BORDER,16));
   c.setPadding(dp(8),dp(9),dp(8),dp(9));c.setElevation(has?dp(3):0);
   TextView ic=tv(has?"🏅":isNext?"🎯":"🔒",17,has?ONACC:MUTED);
   ic.setGravity(Gravity.CENTER);c.addView(ic);
   TextView v=tv(num(th),14.5f,has?ONACC:TEXT,true);
   v.setGravity(Gravity.CENTER);c.addView(v);
   TextView l=tv(has?t("আনলক ✓","Unlocked ✓"):isNext?t("পরের লক্ষ্য","Next goal")
    :t("বন্ধ","Locked"),10.5f,has?ONACC:MUTED,true);
   l.setGravity(Gravity.CENTER);c.addView(l);
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(80),-2);
   lp.setMargins(dp(4),0,dp(4),0);r.addView(c,lp);}
  hs.addView(r);content.addView(hs);}

 // ---------- profile ----------
 boolean cardFlipped=false,cardAnimating=false;
 Bitmap cachedProfile=null;String cachedProfileUri="";
 Bitmap profileBitmap(){String uri=sp().getString("p_photo","");
  if(uri.isEmpty()){cachedProfile=null;cachedProfileUri="";return null;}
  if(cachedProfile!=null&&uri.equals(cachedProfileUri))return cachedProfile;
  try{BitmapFactory.Options bounds=new BitmapFactory.Options();
   bounds.inJustDecodeBounds=true;
   InputStream in=getContentResolver().openInputStream(Uri.parse(uri));
   BitmapFactory.decodeStream(in,null,bounds);if(in!=null)in.close();
   int sample=1;while(bounds.outWidth/sample>512||bounds.outHeight/sample>512)sample*=2;
   BitmapFactory.Options opts=new BitmapFactory.Options();opts.inSampleSize=sample;
   in=getContentResolver().openInputStream(Uri.parse(uri));
   Bitmap b=BitmapFactory.decodeStream(in,null,opts);if(in!=null)in.close();
   try{InputStream ein=getContentResolver().openInputStream(Uri.parse(uri));
    android.media.ExifInterface ex=new android.media.ExifInterface(ein);
    int ori=ex.getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION,
     android.media.ExifInterface.ORIENTATION_NORMAL);if(ein!=null)ein.close();
    int deg=ori==android.media.ExifInterface.ORIENTATION_ROTATE_90?90
     :ori==android.media.ExifInterface.ORIENTATION_ROTATE_180?180
     :ori==android.media.ExifInterface.ORIENTATION_ROTATE_270?270:0;
    if(deg!=0&&b!=null){Matrix m=new Matrix();m.postRotate(deg);
     b=Bitmap.createBitmap(b,0,0,b.getWidth(),b.getHeight(),m,true);}}
   catch(Exception ignored){}
   cachedProfile=b;cachedProfileUri=uri;return b;}
  catch(Exception e){return null;}}
 LinearLayout col(){LinearLayout l=new LinearLayout(this);
  l.setOrientation(LinearLayout.VERTICAL);return l;}
 void gap(LinearLayout p,int h){View v=new View(this);
  v.setLayoutParams(new LinearLayout.LayoutParams(1,dp(h)));p.addView(v);}
 String memberId(){String id=sp().getString("member_id","");
  if(id.isEmpty()){Random r=new Random();
   id=String.format(Locale.US,"%04d %04d",1000+r.nextInt(9000),1000+r.nextInt(9000));
   sp().edit().putString("member_id",id).apply();}return id;}
 String levelTitle(){int lv=level();
  if(lv>=20)return t("👑 GK Master","👑 GK Master");
  if(lv>=12)return t("🏆 GK Expert","🏆 GK Expert");
  if(lv>=7)return t("🧠 GK Explorer","🧠 GK Explorer");
  if(lv>=3)return t("📚 জ্ঞানপিপাসু","📚 Knowledge Seeker");
  return t("🌱 নতুন শিক্ষার্থী","🌱 Beginner");}
 FrameLayout avatarView(int size,int bgCol,int fgCol){
  FrameLayout f=new FrameLayout(this);
  f.setLayoutParams(new LinearLayout.LayoutParams(dp(size),dp(size)));
  GradientDrawable ring=new GradientDrawable();ring.setShape(GradientDrawable.OVAL);
  ring.setColor(bgCol);ring.setStroke(dp(2),0xFFD4AF37);f.setBackground(ring);
  Bitmap bmp=profileBitmap();
  if(bmp!=null){ImageView iv=new ImageView(this);iv.setImageBitmap(bmp);
   iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
   GradientDrawable clip=new GradientDrawable();clip.setShape(GradientDrawable.OVAL);
   iv.setBackground(clip);iv.setClipToOutline(true);
   f.addView(iv,new FrameLayout.LayoutParams(-1,-1));}
  else{String name=sp().getString("p_name","").trim();
   TextView tvv=tv(name.isEmpty()?"👤":name.substring(0,1).toUpperCase(Locale.US),
    size>=64?22:18,fgCol,true);tvv.setGravity(Gravity.CENTER);
   f.addView(tvv,new FrameLayout.LayoutParams(-1,-1));}
  f.setContentDescription(t("Profile ছবি — Gallery থেকে বদলাতে চাপ দিন",
   "Profile photo — tap to change from gallery"));
  return f;}
 LinearLayout cardCell(String icon,String value,String label){
  LinearLayout cell=col();cell.setGravity(Gravity.CENTER_HORIZONTAL);
  cell.setPadding(dp(5),dp(7),dp(5),dp(7));
  cell.setBackground(gd(0x33000000,0x66D4AF37,13));
  TextView v=tv(icon+" "+value,15,0xFFFFF8E7,true);v.setGravity(Gravity.CENTER);cell.addView(v);
  TextView l=tv(label,11,0xFFE8DCC0,true);l.setGravity(Gravity.CENTER);cell.addView(l);
  cell.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));return cell;}
 void profileDetailRow(LinearLayout parent,String icon,String label,String value){
  if(value==null||value.trim().isEmpty())return;
  LinearLayout r=row();r.setPadding(dp(4),dp(7),dp(4),dp(7));
  r.addView(tv(icon,16,TEXT));
  LinearLayout lt=col();lt.setPadding(dp(12),0,0,0);
  lt.addView(tv(label,12,MUTED,true));
  lt.addView(tv(value.trim(),15,TEXT,true));
  r.addView(lt,new LinearLayout.LayoutParams(0,-2,1));parent.addView(r);}
 void screenProfile(){
  // Top: photo + user details with small Edit; Member Card below.
  LinearLayout head=row();head.setPadding(dp(16),dp(14),dp(16),dp(2));
  TextView ht=tv(t("👤 প্রোফাইল","👤 Profile"),17,TEXT,true);
  head.addView(ht,new LinearLayout.LayoutParams(0,-2,1));
  Button edit=btn(t("✏️ Edit","✏️ Edit"),ACCENT,ONACC);
  edit.setTextSize(12);edit.setPadding(dp(10),dp(3),dp(10),dp(3));
  edit.setMinHeight(0);edit.setMinimumHeight(0);
  edit.setMinWidth(0);edit.setMinimumWidth(0);
  edit.setBackground(gd(ACCENT,0,10));
  LinearLayout.LayoutParams elp=new LinearLayout.LayoutParams(-2,-2);
  elp.setMargins(0,0,0,0);edit.setLayoutParams(elp);
  edit.setOnClickListener(v->editProfile());head.addView(edit);
  content.addView(head);
  String name=sp().getString("p_name","").trim(),user=sp().getString("p_user","").trim(),
   bio=sp().getString("p_bio","").trim();
  LinearLayout top=card();
  LinearLayout tr=row();
  FrameLayout av=avatarView(72,CARD2,TEXT);
  av.setOnClickListener(v->pickPhoto());tr.addView(av);
  LinearLayout who=col();who.setPadding(dp(14),0,0,0);
  who.addView(tv(name.isEmpty()?t("My GK Member","My GK Member"):name,18,TEXT,true));
  if(!user.isEmpty())who.addView(tv("@"+user,13.5f,ACCENT,true));
  if(!bio.isEmpty())who.addView(tv(bio,13,MUTED));
  who.addView(tv(levelTitle()+"  •  Level "+num(level()),12.5f,MUTED,true));
  tr.addView(who,new LinearLayout.LayoutParams(0,-2,1));top.addView(tr);
  profileDetailRow(top,"📧","Email",sp().getString("p_email",""));
  profileDetailRow(top,"📱",t("Mobile নম্বর","Mobile Number"),sp().getString("p_phone",""));
  profileDetailRow(top,"📍",t("জেলা","District"),sp().getString("p_district",""));
  profileDetailRow(top,"🎯",t("লক্ষ্য (কোন চাকরি)","Goal (target job)"),
   sp().getString("p_goal",""));
  boolean empty=name.isEmpty()&&user.isEmpty()&&bio.isEmpty()&&profileBitmap()==null
   &&sp().getString("p_email","").trim().isEmpty()
   &&sp().getString("p_phone","").trim().isEmpty()
   &&sp().getString("p_district","").trim().isEmpty()
   &&sp().getString("p_goal","").trim().isEmpty();
  if(empty){TextView hint=tv(t("Profile এখনো খালি — উপরের Edit চাপ দিয়ে নিজের তথ্য দিন।",
    "Profile is empty — tap Edit above to add your info."),13,MUTED);
   hint.setPadding(0,dp(8),0,0);top.addView(hint);}
  content.addView(top);
  content.addView(memberCard());
  profileOverview();profileChart();profileAchievements();profileHistory();
  LinearLayout menu=card();
  menuRow(menu,"🗞️",t("প্রতিদিনের আপডেট","Daily Update"),
   num(dailyItems.size())+t("টি তথ্য • "," items • ")+num(dailyUnread())+
   t("টি পড়া হয়নি"," unread"),()->show("daily"));
  menuRow(menu,"🔖",t("Bookmark ও ভুল প্রশ্ন","Bookmarks & Wrong Questions"),
   num(prefSet("q_bookmarks").size())+t("টি Bookmark • "," bookmarks • ")+
   num(prefSet("q_wrong").size())+t("টি ভুল"," wrong"),()->show("saved"));
  menuRow(menu,"📄",t("PDF Note Download","Download PDF Notes"),"",this::pdfMenu);
  menuRow(menu,"⚙️",t("সেটিংস","Settings"),
   t("ভাষা, Theme, Notification, Backup, সব Feature","Language, theme, notifications, backup, all features"),
   ()->show("settings"));
  content.addView(menu);}
 LinearLayout memberCard(){
  // Emerald member card, in-place 3D flip: front identity + points/level,
  // back full record. Empty profile fields stay hidden.
  int cream=0xFFFFF8E7,soft=0xFFE8DCC0,amber=0xFFFFD700;
  LinearLayout c=col();c.setPadding(dp(16),dp(13),dp(16),dp(12));c.setElevation(dp(8));
  GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
   new int[]{0xFF0B4229,0xFF052E1B,0xFF02140C});
  g.setCornerRadius(dp(22));g.setStroke(dp(2),0xFFD4AF37);c.setBackground(g);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
  lp.setMargins(dp(14),dp(6),dp(14),dp(8));c.setLayoutParams(lp);
  LinearLayout top=row();
  Views.Logo logo=new Views.Logo(this,0xFFD4AF37);
  logo.setLayoutParams(new LinearLayout.LayoutParams(dp(32),dp(32)));top.addView(logo);
  LinearLayout titles=col();titles.setPadding(dp(9),0,dp(6),0);
  titles.addView(tv("My GK Master",15.5f,cream,true));
  TextView mc=tv("👑 MEMBER CARD",11.5f,amber,true);mc.setLetterSpacing(0.12f);
  titles.addView(mc);top.addView(titles,new LinearLayout.LayoutParams(0,-2,1));
  TextView seal=tv("👑",18,amber,true);seal.setGravity(Gravity.CENTER);
  GradientDrawable sg=new GradientDrawable();sg.setShape(GradientDrawable.OVAL);
  sg.setColor(0x33000000);sg.setStroke(dp(1),0xFFD4AF37);seal.setBackground(sg);
  seal.setLayoutParams(new LinearLayout.LayoutParams(dp(42),dp(42)));top.addView(seal);
  c.addView(top);gap(c,10);
  FrameLayout flipBox=new FrameLayout(this);
  // ---- front ----
  LinearLayout front=col();
  LinearLayout mid=row();
  FrameLayout av=avatarView(64,0xFF0B4229,cream);
  av.setOnClickListener(v->pickPhoto());mid.addView(av);
  LinearLayout who=col();who.setPadding(dp(12),0,0,0);
  String name=sp().getString("p_name","").trim();
  who.addView(tv(name.isEmpty()?t("My GK Member","My GK Member"):name,18,cream,true));
  String user=sp().getString("p_user","").trim();
  if(!user.isEmpty())who.addView(tv("@"+user,13.5f,amber,true));
  String bio=sp().getString("p_bio","").trim();
  if(!bio.isEmpty())who.addView(tv(bio,12.5f,soft));
  who.addView(tv(levelTitle()+"  •  Level "+num(level()),12.5f,soft,true));
  mid.addView(who,new LinearLayout.LayoutParams(0,-2,1));front.addView(mid);gap(front,10);
  LinearLayout stats=row();
  stats.addView(cardCell("⭐",num(points()),t("Points","Points")));
  View g1=new View(this);g1.setLayoutParams(new LinearLayout.LayoutParams(dp(6),1));
  stats.addView(g1);
  stats.addView(cardCell("🎚️",num(level()),t("Level","Level")));
  View g2=new View(this);g2.setLayoutParams(new LinearLayout.LayoutParams(dp(6),1));
  stats.addView(g2);
  stats.addView(cardCell("🔥",num(sp().getInt("streak",0)),t("Streak (দিন)","Streak (days)")));
  front.addView(stats);gap(front,9);
  LinearLayout foot=row();
  TextView idTv=tv(t("Member ID  ","Member ID  ")+Prefs.num(this,memberId()),12.5f,soft,true);
  foot.addView(idTv,new LinearLayout.LayoutParams(0,-2,1));
  TextView ver=tv("My GK Master v"+UpdateChecker.currentVersion(this),12,soft);
  ver.setGravity(Gravity.END);foot.addView(ver);front.addView(foot);
  // ---- back: record ----
  LinearLayout back=col();
  back.addView(tv(t("📊 আমার Record","📊 My Record"),15.5f,cream,true));gap(back,8);
  int played=sp().getInt("played",0),ans=sp().getInt("answered",0),
   cor=sp().getInt("correct_total",0);
  String acc=num(ans==0?0:cor*100/ans)+"%";
  String[][] cells={{"🎮",num(played),t("Quiz খেলা","Quizzes")},
   {"✅",num(cor)+"/"+num(ans),t("সঠিক উত্তর","Correct")},
   {"🎯",acc,t("সঠিক %","Accuracy")},
   {"🔥",num(sp().getInt("streak",0)),t("Streak (দিন)","Streak (days)")},
   {"🏆",num(sp().getInt("best",0)),t("সেরা Score","Best Score")},
   {"💯",num(sp().getInt("perfect",0)),t("Perfect Quiz","Perfect Quizzes")}};
  for(int rI=0;rI<2;rI++){LinearLayout prow=row();
   for(int cI=0;cI<3;cI++){String[] cell=cells[rI*3+cI];
    prow.addView(cardCell(cell[0],cell[1],cell[2]));
    if(cI<2){View gv=new View(this);
     gv.setLayoutParams(new LinearLayout.LayoutParams(dp(6),1));prow.addView(gv);}}
   back.addView(prow);if(rI==0)gap(back,6);}
  gap(back,9);
  back.addView(tv("⭐ "+num(points())+" Points  •  Level "+num(level())+
   "  •  Member ID "+Prefs.num(this,memberId()),13,cream,true));
  front.setVisibility(cardFlipped?View.INVISIBLE:View.VISIBLE);
  back.setVisibility(cardFlipped?View.VISIBLE:View.INVISIBLE);
  flipBox.addView(front);flipBox.addView(back);c.addView(flipBox);gap(c,8);
  TextView flip=tv(cardFlipped?t("↩ কার্ডের সামনে দেখতে চাপ দিন","↩ Tap to see card front")
   :t("↪ Record দেখতে কার্ডে চাপ দিন","↪ Tap card to see your record"),11.5f,soft,true);
  flip.setGravity(Gravity.CENTER);c.addView(flip);
  c.setClickable(true);c.setFocusable(true);
  c.setContentDescription(t("Member Card — চাপ দিলে উল্টে যাবে","Member Card — tap to flip"));
  c.setCameraDistance(dp(1400)*getResources().getDisplayMetrics().density);
  c.setOnClickListener(v->{if(cardAnimating)return;cardAnimating=true;
   if(sp().getBoolean("vibrate",true))try{((Vibrator)getSystemService(VIBRATOR_SERVICE))
    .vibrate(15);}catch(Exception ignored){}
   // smooth 3D flip: ease-in to edge-on with slight lift/scale/shadow,
   // swap faces at 90 degrees, ease-out back with a soft settle.
   android.view.animation.Interpolator easeIn=
    new android.view.animation.AccelerateInterpolator(1.4f);
   android.view.animation.Interpolator easeOut=
    new android.view.animation.DecelerateInterpolator(1.6f);
   c.animate().rotationY(90f).scaleX(0.96f).scaleY(0.98f)
    .translationY(-dp(6)).setDuration(240).setInterpolator(easeIn)
    .withEndAction(()->{
     cardFlipped=!cardFlipped;
     front.setVisibility(cardFlipped?View.INVISIBLE:View.VISIBLE);
     back.setVisibility(cardFlipped?View.VISIBLE:View.INVISIBLE);
     flip.setText(cardFlipped?t("↩ কার্ডের সামনে দেখতে চাপ দিন","↩ Tap to see card front")
      :t("↪ Record দেখতে কার্ডে চাপ দিন","↪ Tap card to see your record"));
     c.setRotationY(-90f);c.setElevation(dp(16));
     c.animate().rotationY(0f).scaleX(1f).scaleY(1f).translationY(0f)
      .setDuration(300).setInterpolator(easeOut)
      .withEndAction(()->{c.setElevation(dp(8));cardAnimating=false;}).start();
    }).start();});
  return c;}
 void profileOverview(){section(content,t("📈 আমার অগ্রগতি","📈 My Progress"));
  int played=sp().getInt("played",0),ans=sp().getInt("answered",0),
   cor=sp().getInt("correct_total",0);
  LinearLayout r1=row();r1.setPadding(dp(10),0,dp(10),0);
  statCard(r1,"⭐",t("Points","Points"),num(points()));
  statCard(r1,"🎚️",t("Level","Level"),num(level()));
  statCard(r1,"🔥",t("Streak (দিন)","Streak (days)"),num(sp().getInt("streak",0)));
  content.addView(r1);
  LinearLayout r2=row();r2.setPadding(dp(10),0,dp(10),0);
  statCard(r2,"🎯",t("সঠিক %","Accuracy %"),num(ans==0?0:cor*100/ans)+"%");
  statCard(r2,"🎮",t("মোট Quiz","Total Quizzes"),num(played));
  statCard(r2,"✅",t("সঠিক উত্তর","Correct"),num(cor)+"/"+num(ans));
  content.addView(r2);
  LinearLayout lc=card();
  long into=points()%500;
  LinearLayout lr=row();
  TextView lt=tv(t("🎚️ Level ","🎚️ Level ")+num(level())+" → "+num(level()+1),14,TEXT,true);
  lr.addView(lt,new LinearLayout.LayoutParams(0,-2,1));
  lr.addView(tv(num(into)+"/"+num(500),13,MUTED,true));lc.addView(lr);gap(lc,6);
  LinearLayout bar=row();bar.setBackground(gd(CARD2,BORDER,8));
  bar.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(10)));
  View fill=new View(this);fill.setBackground(gd(ACCENT,0,8));
  fill.setLayoutParams(new LinearLayout.LayoutParams(0,-1,Math.max(0.001f,into/500f)));
  View rest=new View(this);
  rest.setLayoutParams(new LinearLayout.LayoutParams(0,-1,Math.max(0.001f,1-into/500f)));
  bar.addView(fill);bar.addView(rest);lc.addView(bar);gap(lc,4);
  lc.addView(tv(t("আর ","")+num(500-into)+
   t(" Points হলে Level "," more points to Level ")+num(level()+1),12.5f,MUTED));
  content.addView(lc);
  // best category from real stored per-category stats
  LinearLayout bc=card();
  String[] bestCat=null;int bestAcc=-1,bestCor=0,bestAns=0,bestScore=0;
  try{JSONObject cs=new JSONObject(sp().getString("cat_stats","{}"));
   for(String[] cat:CATS){JSONObject one=cs.optJSONObject(cat[0]);
    if(one==null||one.optInt("answered")<5)continue;
    int a=one.optInt("correct")*100/one.optInt("answered");
    if(a>bestAcc||(a==bestAcc&&one.optInt("correct")>bestCor)){
     bestCat=cat;bestAcc=a;bestCor=one.optInt("correct");
     bestAns=one.optInt("answered");bestScore=one.optInt("best");}}
  }catch(Exception ignored){}
  if(bestCat==null)bc.addView(tv(t("🏆 সেরা Category: এখনো কোনো Quiz খেলা হয়নি — খেললেই এখানে দেখাবে।",
   "🏆 Best category: no quiz played yet — play one and it will show here."),14,MUTED));
  else{LinearLayout br=row();br.addView(tv(bestCat[2],18,TEXT));
   LinearLayout bt=col();bt.setPadding(dp(10),0,0,0);
   bt.addView(tv(t("🏆 সেরা Category: ","🏆 Best Category: ")+(bn()?bestCat[0]:bestCat[1]),
    15,TEXT,true));
   bt.addView(tv(t("সঠিক ","Correct ")+num(bestCor)+"/"+num(bestAns)+
    t(" • সেরা Score "," • Best Score ")+num(bestScore),12.5f,MUTED));
   br.addView(bt,new LinearLayout.LayoutParams(0,-2,1));
   br.addView(tv(num(bestAcc)+"%",16,ACCENT,true));bc.addView(br);}
  content.addView(bc);}
 boolean profileChartScore=false;
 void profileChart(){section(content,t("📊 Category অনুযায়ী ফল","📊 Results by Category"));
  // played categories only, from real stored stats
  List<String[]> playedCats=new ArrayList<>();List<int[]> playedVals=new ArrayList<>();
  try{JSONObject cs=new JSONObject(sp().getString("cat_stats","{}"));
   for(String[] cat:CATS){JSONObject one=cs.optJSONObject(cat[0]);
    if(one!=null&&one.optInt("answered")>0){playedCats.add(cat);
     playedVals.add(new int[]{one.optInt("correct")*100/one.optInt("answered"),
      one.optInt("best")});}}
  }catch(Exception ignored){}
  LinearLayout c=card();
  if(playedCats.isEmpty()){
   c.addView(tv(t("এখনো কোনো Category-তে Quiz খেলা হয়নি — খেললেই এখানে Accuracy ও Score-এর Graph দেখাবে।",
    "No category played yet — play a quiz and its accuracy and score graph will show here."),
    14,MUTED));
   content.addView(c);return;}
  LinearLayout toggle=row();
  Button bAcc=btn(t("🎯 Accuracy %","🎯 Accuracy %"),CARD,TEXT);
  Button bScore=btn(t("🏆 সেরা Score","🏆 Best Score"),CARD,TEXT);
  bAcc.setTextSize(13.5f);bScore.setTextSize(13.5f);
  bAcc.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
  bScore.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
  toggle.addView(bAcc);toggle.addView(bScore);c.addView(toggle);
  LinearLayout chartBox=col();c.addView(chartBox);
  Runnable[] refresh=new Runnable[1];
  refresh[0]=()->{chartBox.removeAllViews();
   List<Integer> order=new ArrayList<>();
   for(int i=0;i<playedCats.size();i++)order.add(i);
   final int idx=profileChartScore?1:0;
   Collections.sort(order,(a,b)->Integer.compare(playedVals.get(b)[idx],
    playedVals.get(a)[idx]));
   List<String> labels=new ArrayList<>();List<Integer> vals=new ArrayList<>();
   for(int i:order){labels.add(bn()?playedCats.get(i)[0]:playedCats.get(i)[1]);
    vals.add(playedVals.get(i)[idx]);}
   chartBox.addView(Views.scrollableBars(profileChartScore
    ?new Views.Bars(this,labels,vals,ACCENT,TEXT,MUTED,bn())
    :new Views.Bars(this,labels,vals,ACCENT,TEXT,MUTED,bn(),100,"%")));
   bAcc.setBackground(gd(profileChartScore?CARD:ACCENT,
    profileChartScore?BORDER:0,14));
   bAcc.setTextColor(profileChartScore?TEXT:ONACC);
   bScore.setBackground(gd(profileChartScore?ACCENT:CARD,
    profileChartScore?0:BORDER,14));
   bScore.setTextColor(profileChartScore?ONACC:TEXT);};
  bAcc.setOnClickListener(v->{profileChartScore=false;refresh[0].run();});
  bScore.setOnClickListener(v->{profileChartScore=true;refresh[0].run();});
  refresh[0].run();content.addView(c);}
 void profileAchievements(){section(content,t("🏅 Achievements","🏅 Achievements"));
  int played=sp().getInt("played",0),cor=sp().getInt("correct_total",0);
  String[][] groups={{"🎮",t("Quiz খেলা","Quizzes")},{"✅",t("সঠিক উত্তর","Correct")},
   {"⭐","Points"},{"🔥",t("Streak (দিন)","Streak (days)")},
   {"💯",t("Perfect Quiz","Perfect Quizzes")}};
  int[] values={played,cor,(int)Math.min(Integer.MAX_VALUE,points()),
   sp().getInt("streak",0),sp().getInt("perfect",0)};
  int[][] ths={{1,5,10,25,50,100,250},{10,50,100,250,500,1000,2500},
   {100,500,1000,5000,10000,50000,100000},{2,3,7,14,30,90,365},{1,3,5,10,25,50,100}};
  int unlocked=0,total=0;String nextText=null;double nextRatio=-1;
  int[] groupGot=new int[groups.length];
  for(int i=0;i<groups.length;i++)for(int th:ths[i]){total++;
   if(values[i]>=th){unlocked++;groupGot[i]++;}
   else{double ratio=th==0?0:(double)values[i]/th;
    if(ratio>nextRatio){nextRatio=ratio;
     nextText=groups[i][0]+" "+groups[i][1]+" "+num(th)+
      t(" (এখন "," (now ")+num(values[i])+")";}}}
  LinearLayout c=card();
  LinearLayout hr=row();
  TextView ht=tv(t("🏅 আনলক হয়েছে ","🏅 Unlocked ")+num(unlocked)+"/"+num(total),
   15,TEXT,true);
  hr.addView(ht,new LinearLayout.LayoutParams(0,-2,1));
  TextView more=tv(t("সব দেখুন ›","See all ›"),13,ACCENT,true);
  more.setOnClickListener(v->show("stats"));hr.addView(more);c.addView(hr);gap(c,6);
  LinearLayout bar=row();bar.setBackground(gd(CARD2,BORDER,8));
  bar.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(10)));
  View fill=new View(this);fill.setBackground(gd(ACCENT,0,8));
  fill.setLayoutParams(new LinearLayout.LayoutParams(0,-1,
   Math.max(0.001f,(float)unlocked/Math.max(1,total))));
  View rest=new View(this);
  rest.setLayoutParams(new LinearLayout.LayoutParams(0,-1,
   Math.max(0.001f,1-(float)unlocked/Math.max(1,total))));
  bar.addView(fill);bar.addView(rest);c.addView(bar);gap(c,4);
  c.addView(tv(nextText==null?t("🎉 সব Achievement আনলক হয়ে গেছে!",
   "🎉 All achievements unlocked!")
   :t("পরের Achievement: ","Next achievement: ")+nextText,12.5f,MUTED));
  content.addView(c);
  HorizontalScrollView hs=new HorizontalScrollView(this);
  hs.setHorizontalScrollBarEnabled(false);
  LinearLayout r=row();r.setPadding(dp(12),dp(2),dp(12),dp(8));
  for(int i=0;i<groups.length;i++){LinearLayout chip=col();
   chip.setGravity(Gravity.CENTER_HORIZONTAL);
   chip.setBackground(gd(CARD,BORDER,16));chip.setPadding(dp(12),dp(8),dp(12),dp(8));
   TextView ic=tv(groups[i][0],17,TEXT);ic.setGravity(Gravity.CENTER);chip.addView(ic);
   TextView vv=tv(num(values[i]),14,ACCENT,true);vv.setGravity(Gravity.CENTER);chip.addView(vv);
   TextView ll=tv(groups[i][1]+" • "+num(groupGot[i])+"/"+num(ths[i].length),11,MUTED,true);
   ll.setGravity(Gravity.CENTER);chip.addView(ll);
   LinearLayout.LayoutParams clp=new LinearLayout.LayoutParams(-2,-2);
   clp.setMargins(dp(4),0,dp(4),0);chip.setLayoutParams(clp);r.addView(chip);}
  hs.addView(r);content.addView(hs);}
 void profileHistory(){section(content,t("🕘 সাম্প্রতিক Quiz","🕘 Recent Quizzes"));
  LinearLayout c=card();
  JSONArray hist;try{hist=new JSONArray(sp().getString("quiz_history","[]"));}
  catch(Exception e){hist=new JSONArray();}
  if(hist.length()==0){
   c.addView(tv(sp().getInt("played",0)>0
    ?t("আগের Quiz-এর history জমা ছিল না — এখন থেকে প্রতিটি Quiz এখানে দেখাবে।",
      "Past quizzes were not recorded — from now on each quiz will show here.")
    :t("এখনো কোনো Quiz খেলা হয়নি — খেললেই এখানে history দেখাবে।",
      "No quiz played yet — your history will show here."),
    14,MUTED));content.addView(c);return;}
  for(int i=0;i<hist.length();i++){JSONObject h=hist.optJSONObject(i);
   if(h==null)continue;
   if(i>0){View div=new View(this);div.setBackgroundColor(BORDER);
    LinearLayout.LayoutParams dlp=new LinearLayout.LayoutParams(-1,dp(1));
    dlp.setMargins(0,dp(7),0,dp(7));div.setLayoutParams(dlp);c.addView(div);}
   String cat=h.optString("cat","");String icon="🧠",label=cat;
   for(String[] cc:CATS)if(cc[0].equals(cat)){icon=cc[2];label=bn()?cc[0]:cc[1];break;}
   if(label.contains("Quiz")&&icon.equals("🧠"))icon="📅";
   int cor=h.optInt("correct"),tot=h.optInt("total");
   LinearLayout r=row();r.addView(tv(icon,17,TEXT));
   LinearLayout lt=col();lt.setPadding(dp(10),0,0,0);
   lt.addView(tv(label,14.5f,TEXT,true));
   lt.addView(tv(Prefs.timeLabel(this,h.optLong("ts")),12,MUTED));
   r.addView(lt,new LinearLayout.LayoutParams(0,-2,1));
   LinearLayout rt=col();rt.setGravity(Gravity.END);
   TextView sc=tv("⭐ "+num(h.optInt("score")),14.5f,ACCENT,true);
   sc.setGravity(Gravity.END);rt.addView(sc);
   TextView ac=tv(num(cor)+"/"+num(tot)+" • "+num(tot==0?0:cor*100/tot)+"%",12,MUTED);
   ac.setGravity(Gravity.END);rt.addView(ac);r.addView(rt);c.addView(r);}
  content.addView(c);}
 void pickPhoto(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
  i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);
  try{startActivityForResult(Intent.createChooser(i,t("ছবি বেছে নিন","Choose photo")),41);}
  catch(Exception e){toast(t("Gallery খোলা যায়নি","Could not open gallery"));}}
 void editProfile(){LinearLayout b=col();b.setGravity(Gravity.CENTER_HORIZONTAL);
  b.addView(tv(t("✏️ Edit Profile","✏️ Edit Profile"),18,TEXT,true));gap(b,8);
  FrameLayout av=avatarView(80,CARD2,TEXT);
  final Dialog[] dh=new Dialog[1];
  av.setOnClickListener(v->{if(dh[0]!=null)dh[0].dismiss();pickPhoto();});
  b.addView(av);gap(b,4);
  b.addView(tv(t("ছবিতে চাপ দিলে Gallery খুলবে","Tap photo to open gallery"),12,MUTED));
  EditText name=input(t("নাম","Name"),false);name.setText(sp().getString("p_name",""));
  EditText user=input("Username",false);user.setText(sp().getString("p_user",""));
  EditText bio=input("Bio",false);bio.setText(sp().getString("p_bio",""));
  EditText email=input("Email",false);email.setText(sp().getString("p_email",""));
  email.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
  EditText phone=input(t("Mobile নম্বর","Mobile Number"),false);
  phone.setText(sp().getString("p_phone",""));
  phone.setInputType(InputType.TYPE_CLASS_PHONE);
  EditText district=input(t("জেলা","District"),false);
  district.setText(sp().getString("p_district",""));
  EditText goal=input(t("লক্ষ্য (কোন চাকরি)","Goal (target job)"),false);
  goal.setText(sp().getString("p_goal",""));
  b.addView(name);b.addView(user);b.addView(bio);
  b.addView(email);b.addView(phone);b.addView(district);b.addView(goal);
  b.addView(tv(t("খালি রাখলে সেই তথ্য Profile-এ দেখাবে না।",
   "Empty fields stay hidden on your profile."),12,MUTED));
  Dialog d=dialog(b);dh[0]=d;
  addBtn(b,t("🖼️ Gallery থেকে ছবি","🖼️ Photo from Gallery"),false,()->{d.dismiss();pickPhoto();});
  if(!sp().getString("p_photo","").isEmpty())
   addBtn(b,t("🗑️ ছবি সরান","🗑️ Remove photo"),false,()->{
    sp().edit().remove("p_photo").apply();cachedProfile=null;cachedProfileUri="";
    d.dismiss();buildScaffold();show("profile");});
  addBtn(b,t("💾 Save","💾 Save"),true,()->{sp().edit()
   .putString("p_name",name.getText().toString().trim())
   .putString("p_user",user.getText().toString().trim().replace("@",""))
   .putString("p_bio",bio.getText().toString().trim())
   .putString("p_email",email.getText().toString().trim())
   .putString("p_phone",phone.getText().toString().trim())
   .putString("p_district",district.getText().toString().trim())
   .putString("p_goal",goal.getText().toString().trim()).apply();
   toast(t("✅ Profile Save হয়েছে","✅ Profile saved"));
   d.dismiss();buildScaffold();show("profile");});
  addBtn(b,t("✕ বাতিল (Cancel)","✕ Cancel"),false,d::dismiss);d.show();}

 // ---------- search & practice ----------
 String searchQuery="";LinearLayout searchResults;Q practiceQ;boolean practiceAnswered=false;
 String norm(String s){if(s==null)return "";s=java.text.Normalizer.normalize(s,java.text.Normalizer.Form.NFD).replace("\u200c","").replace("\u200d","");StringBuilder b=new StringBuilder();
  for(char ch:s.toLowerCase(Locale.US).toCharArray()){
   if(ch>='০'&&ch<='৯')b.append((char)('0'+(ch-'০')));else b.append(ch);}
  return b.toString().replaceAll("[^\\p{L}\\p{M}\\p{N} ]"," ").replaceAll(" +"," ").trim();}
 boolean matches(String q,String... fields){String nq=norm(q);if(nq.isEmpty())return false;
  StringBuilder all=new StringBuilder();
  for(String f:fields)all.append(norm(f)).append(' ');
  for(String tok:nq.split(" "))if(!tok.isEmpty()&&all.indexOf(tok)<0)return false;
  return true;}
 List<String> recentSearches(){List<String> r=new ArrayList<>();
  try{JSONArray a=new JSONArray(sp().getString("recent_searches","[]"));
   for(int i=0;i<a.length();i++)r.add(a.getString(i));}catch(Exception ignored){}
  return r;}
 void saveRecent(String q0){final String q=q0.trim();if(q.isEmpty())return;
  List<String> r=recentSearches();
  r.removeIf(x->x.equalsIgnoreCase(q));r.add(0,q);
  while(r.size()>8)r.remove(r.size()-1);
  sp().edit().putString("recent_searches",new JSONArray(r).toString()).apply();}
 void screenSearch(){section(content,t("🔍 Search","🔍 Search"));
  LinearLayout c=card();LinearLayout r=row();
  EditText in=input(t("প্রশ্ন, category বা history খুঁজুন…","Search questions, categories or history…"),false);
  in.setSingleLine(true);
  in.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
  in.setText(searchQuery);in.setSelection(searchQuery.length());
  in.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));r.addView(in);
  Button clear=ghostBtn("✕");clear.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
  clear.setContentDescription(t("Search মুছুন","Clear search"));
  clear.setOnClickListener(v->{searchQuery="";in.setText("");});r.addView(clear);
  c.addView(r);
  c.addView(tv(t("বাংলা বা English — দুই ভাষাতেই খোঁজা যায়। প্রশ্নে চাপ দিলে Practice হবে (Points যোগ হবে না)।",
   "Search in Bangla or English. Tap a question to practice (no points added)."),12,MUTED));
  content.addView(c);
  searchResults=new LinearLayout(this);searchResults.setOrientation(LinearLayout.VERTICAL);
  content.addView(searchResults);
  in.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence s,int a,int b,int cc){}
   public void onTextChanged(CharSequence s,int a,int b,int cc){}
   public void afterTextChanged(Editable s){searchQuery=s.toString();renderSearchResults();}});
  in.setOnEditorActionListener((v,actionId,ev)->{saveRecent(searchQuery);
   renderSearchResults();return true;});
  renderSearchResults();
  in.requestFocus();
  handler.postDelayed(()->{try{((android.view.inputmethod.InputMethodManager)
   getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(in,0);}catch(Exception ignored){}},250);}
 void searchCatRow(LinearLayout p,String[] c){
  LinearLayout card=card();LinearLayout r=row();
  r.addView(rowIcon(c[2],18));
  LinearLayout lt=col();lt.setPadding(dp(8),0,dp(6),0);
  lt.addView(tv(bn()?c[0]:c[1],15,TEXT,true));
  lt.addView(tv(num(catQ(c[0]).size())+t("টি প্রশ্ন"," questions"),12,MUTED));
  r.addView(lt,new LinearLayout.LayoutParams(0,-2,1));
  r.addView(arrowView());card.addView(r,fullRow());
  card.setOnClickListener(v->{saveRecent(searchQuery);quizSetup(c);});
  p.addView(card);}
 JSONArray quizHistory(){try{return new JSONArray(sp().getString("quiz_history","[]"));}
  catch(Exception e){return new JSONArray();}}
 void searchHistoryRow(LinearLayout p,JSONObject h){
  String cat=h.optString("cat","");String icon="🧠",label=cat;String[] found=null;
  for(String[] cc:CATS)if(cc[0].equals(cat)){icon=cc[2];label=bn()?cc[0]:cc[1];found=cc;break;}
  if(found==null&&label.contains("Quiz"))icon="📅";
  int cor=h.optInt("correct"),tot=h.optInt("total");
  LinearLayout card=card();LinearLayout r=row();r.addView(tv(icon,17,TEXT));
  LinearLayout lt=col();lt.setPadding(dp(10),0,0,0);
  lt.addView(tv(label,14.5f,TEXT,true));
  lt.addView(tv(Prefs.timeLabel(this,h.optLong("ts")),12,MUTED));
  r.addView(lt,new LinearLayout.LayoutParams(0,-2,1));
  r.addView(tv("⭐ "+num(h.optInt("score"))+" • "+num(cor)+"/"+num(tot),13,ACCENT,true));
  card.addView(r);
  final String[] f=found;
  card.setOnClickListener(v->{saveRecent(searchQuery);
   if(f!=null)quizSetup(f);else show("stats");});
  p.addView(card);}
 void renderSearchResults(){if(searchResults==null)return;
  searchResults.removeAllViews();String q=searchQuery.trim();
  if(q.isEmpty()){
   List<String> recent=recentSearches();
   if(!recent.isEmpty()){section(searchResults,t("🕘 সাম্প্রতিক Search","🕘 Recent Searches"));
    LinearLayout c=card();
    for(String rq:recent){LinearLayout r=row();r.setPadding(dp(4),dp(8),dp(4),dp(8));
     TextView tx=tv("🕘  "+rq,15,TEXT);
     r.addView(tx,new LinearLayout.LayoutParams(0,-2,1));
     TextView del=tv("✕",15,MUTED,true);del.setPadding(dp(10),0,dp(4),0);
     del.setContentDescription(t("মুছুন","Delete"));
     del.setOnClickListener(v->{List<String> l=recentSearches();l.remove(rq);
      sp().edit().putString("recent_searches",new JSONArray(l).toString()).apply();
      renderSearchResults();});
     r.addView(del);
     r.setOnClickListener(v->{searchQuery=rq;show("search");});
     c.addView(r);}
    addBtn(c,t("সব সাম্প্রতিক Search মুছুন","Clear recent searches"),false,()->{
     sp().edit().remove("recent_searches").apply();renderSearchResults();});
    searchResults.addView(c);}
   section(searchResults,t("🗞️ প্রতিদিনের আপডেট","🗞️ Daily Update"));
   LinearLayout dc=card();LinearLayout dr=row();dr.addView(rowIcon("🗞️",18));
   LinearLayout dlt=col();dlt.setPadding(dp(8),0,dp(6),0);
   dlt.addView(tv(t("প্রতিদিনের আপডেট","Daily Update"),15,TEXT,true));
   dlt.addView(tv(num(dailyItems.size())+t("টি তথ্য"," items"),12,MUTED));
   dr.addView(dlt,new LinearLayout.LayoutParams(0,-2,1));
   dr.addView(arrowView());dc.addView(dr,fullRow());
   dc.setOnClickListener(v->show("daily"));searchResults.addView(dc);
   section(searchResults,t("🧠 ক্যাটাগরি","🧠 Categories"));
   for(String[] c:CATS)searchCatRow(searchResults,c);
   JSONArray hist=quizHistory();
   if(hist.length()>0){section(searchResults,t("🕘 সাম্প্রতিক Quiz History","🕘 Recent Quiz History"));
    for(int i=0;i<Math.min(5,hist.length());i++){
     JSONObject h=hist.optJSONObject(i);if(h!=null)searchHistoryRow(searchResults,h);}}
   return;}
  List<String[]> catHits=new ArrayList<>();
  for(String[] c:CATS)if(matches(q,c[0],c[1]))catHits.add(c);
  List<Q> qHits=new ArrayList<>();int qTotal=0;
  for(Q qq:allQ){StringBuilder opts=new StringBuilder();
   for(String o:qq.bn)opts.append(o).append(' ');
   for(String o:qq.en)opts.append(o).append(' ');
   if(matches(q,qq.qBn,qq.qEn,qq.catBn,qq.catEn,opts.toString())){
    qTotal++;if(qHits.size()<50)qHits.add(qq);}}
  List<DItem> dHits=new ArrayList<>();
  for(DItem dd:dailyItems)if(matches(q,dd.titleBn,dd.titleEn,dd.qBn,dd.qEn,
    dd.aBn,dd.aEn,dd.detailBn,dd.detailEn,dd.catBn,dd.catEn,dd.date,dd.source,String.valueOf(dd.serial),"নং "+dd.serial)){if(dHits.size()<50)dHits.add(dd);}
  List<JSONObject> hHits=new ArrayList<>();
  JSONArray hist=quizHistory();
  for(int i=0;i<hist.length();i++){JSONObject h=hist.optJSONObject(i);
   if(h==null)continue;String label=h.optString("cat","");
   for(String[] cc:CATS)if(cc[0].equals(label))label=label+" "+cc[1];
   if(matches(q,label,Prefs.timeLabel(this,h.optLong("ts")),
     String.valueOf(h.optInt("score"))))hHits.add(h);}
  if(catHits.isEmpty()&&qTotal==0&&hHits.isEmpty()&&dHits.isEmpty()){
   LinearLayout c=card();c.setGravity(Gravity.CENTER_HORIZONTAL);
   TextView e=tv("🔍",28,TEXT);e.setGravity(Gravity.CENTER);c.addView(e);
   TextView m=tv(t("“"+q+"” দিয়ে কিছু পাওয়া যায়নি। অন্য শব্দ বা English/Bাংলা বানানে চেষ্টা করুন।",
    "Nothing found for “"+q+"”. Try another word or spelling."),14,MUTED);
   m.setGravity(Gravity.CENTER);c.addView(m);searchResults.addView(c);return;}
  if(!dHits.isEmpty()){section(searchResults,
    t("🗞️ প্রতিদিনের আপডেট (","🗞️ Daily Update (")+num(dHits.size())+")");
   for(DItem dd:dHits){LinearLayout card=card();
    card.addView(tv("📅 "+dailyDateLabel(dd.date)+" • "+dd.cat(bn()),12,ACCENT,true));
    card.addView(tv(dd.title(bn()),15,TEXT,true));
    card.addView(tv(t("উত্তর: ","A: ")+dd.a(bn()),13.5f,MUTED));
    card.setOnClickListener(v->{saveRecent(q);dailyQuery="";
     dailyExpanded.add(dd.id);dailyDateExpanded.add(dd.date);dailyFilter="all";show("daily");});
    searchResults.addView(card);}}
  if(!catHits.isEmpty()){section(searchResults,
    t("🧠 ক্যাটাগরি (","🧠 Categories (")+num(catHits.size())+")");
   for(String[] c:catHits)searchCatRow(searchResults,c);}
  if(qTotal>0){section(searchResults,t("❓ প্রশ্ন (","❓ Questions (")+num(qTotal)+")"+
    (qTotal>qHits.size()?t(" — প্রথম "," — showing first ")+num(qHits.size()):""));
   for(Q qq:qHits){LinearLayout card=card();
    card.addView(tv(qq.cat(bn())+" • "+t("Practice করতে চাপ দিন","Tap to practice"),12,ACCENT,true));
    card.addView(tv(qq.q(bn()),15,TEXT,true));
    card.setOnClickListener(v->{saveRecent(q);startPractice(qq);});
    searchResults.addView(card);}}
  if(!hHits.isEmpty()){section(searchResults,
    t("🕘 History (","🕘 History (")+num(hHits.size())+")");
   for(JSONObject h:hHits)searchHistoryRow(searchResults,h);}}
 void startPractice(Q q){if(quizActive){saveQuizState();stopTimer();quizActive=false;}
  if(!screen.equals("practice"))pushBack(screen,"practice");
  practiceQ=q;practiceAnswered=false;screen="practice";buildScaffold();
  content.removeAllViews();renderPractice();}
 void renderPractice(){section(content,t("🎯 Practice","🎯 Practice"));
  Q q=practiceQ;if(q==null){show("search");return;}
  LinearLayout qc=card();
  qc.addView(tv(q.cat(bn())+t(" • Practice — Points যোগ হবে না"," • Practice — no points"),12,ACCENT,true));
  qc.addView(tv(q.q(bn()),17,TEXT,true));content.addView(qc);
  List<Integer> order=new ArrayList<>(Arrays.asList(0,1,2,3));Collections.shuffle(order);
  int correct=order.indexOf(0);String[] opts=q.opts(bn());
  List<Button> btns=new ArrayList<>();
  TextView fb=tv("",15,TEXT,true);fb.setPadding(dp(16),dp(8),dp(16),dp(4));
  for(int i=0;i<4;i++){Button b=ghostBtn("ABCD".charAt(i)+". "+opts[order.get(i)]);
   b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
   lp.setMargins(dp(14),dp(4),dp(14),dp(4));b.setLayoutParams(lp);
   final int pos=i;
   b.setOnClickListener(v->{if(practiceAnswered)return;practiceAnswered=true;
    boolean ok=pos==correct;
    for(int j=0;j<4;j++){btns.get(j).setEnabled(false);
     if(j==correct)btns.get(j).setBackground(gd(GOOD,0,14));
     else if(j==pos)btns.get(j).setBackground(gd(BAD,0,14));}
    Set<String> w=prefSet("q_wrong");if(ok)w.remove(q.qBn);else w.add(q.qBn);savePrefSet("q_wrong",w);
    fb.setText((ok?t("✅ সঠিক!","✅ Correct!")
      :t("❌ ভুল। সঠিক উত্তর: ","❌ Wrong. Correct answer: ")+opts[0])
     +(q.exp(bn()).isEmpty()?"":"\n"+q.exp(bn())));
    if(sp().getBoolean("vibrate",true))try{((Vibrator)getSystemService(VIBRATOR_SERVICE))
     .vibrate(ok?40:120);}catch(Exception ignored){}});
   btns.add(b);content.addView(b);}
  content.addView(fb);
  LinearLayout bc=card();
  addBtn(bc,t("🔀 এই Category-র আরেকটি প্রশ্ন","🔀 Another question from this category"),true,()->{
   List<Q> pool=catQ(q.catBn);pool.removeIf(x->x.qBn.equals(q.qBn));
   if(!pool.isEmpty())startPractice(pool.get(new Random().nextInt(pool.size())));});
  String[] catArr=null;for(String[] cc:CATS)if(cc[0].equals(q.catBn))catArr=cc;
  if(catArr!=null){final String[] ca=catArr;
   addBtn(bc,t("▶ এই Category-র Quiz খেলুন","▶ Play this category's quiz"),false,()->quizSetup(ca));}
  addBtn(bc,t("🗞️ প্রতিদিনের আপডেটে ফিরুন","🗞️ Back to Daily Update"),false,()->show("daily"));
  addBtn(bc,t("⬅ Search-এ ফিরুন","⬅ Back to Search"),false,()->show("search"));
  content.addView(bc);}

 // ---------- history page ----------
 String dayLabel(long ms){try{
   java.text.SimpleDateFormat out=new java.text.SimpleDateFormat("d MMMM yyyy",
    bn()?new Locale("bn","BD"):Locale.ENGLISH);
   return Prefs.num(this,out.format(new Date(ms)));}catch(Exception e){return "";}}
 void histRow(LinearLayout c,String icon,String title,String sub,String right){
  LinearLayout r=row();r.setPadding(0,dp(5),0,dp(5));
  r.addView(tv(icon,16,TEXT));
  LinearLayout lt=col();lt.setPadding(dp(10),0,0,0);
  lt.addView(tv(title,14,TEXT,true));
  if(sub!=null&&!sub.isEmpty())lt.addView(tv(sub,12.5f,MUTED));
  r.addView(lt,new LinearLayout.LayoutParams(0,-2,1));
  if(right!=null&&!right.isEmpty()){TextView rv=tv(right,13.5f,ACCENT,true);
   rv.setGravity(Gravity.END);r.addView(rv);}
  c.addView(r);}
 void screenHistory(){
  section(content,t("🕘 History","🕘 History"));
  TextView sub=tv(t("কী কী যোগ হয়েছে, কী যোগ হয়নি, আর আপনি কী সম্পন্ন করেছেন — সব date অনুযায়ী।",
   "What was added, what is not added yet, and what you completed — all date-wise."),
   12.5f,MUTED);
  sub.setPadding(dp(16),0,dp(16),dp(2));content.addView(sub);
  // summary
  LinearLayout sum=card();
  sum.addView(tv(t("📊 সারসংক্ষেপ","📊 Summary"),15,ACCENT,true));
  histRow(sum,"🗞️",t("প্রতিদিনের আপডেট তথ্য","Daily Update items"),
   t("নং ১–","No. 1–")+num(dailyMaxSerial())+
   (dailyItems.isEmpty()?"":t(" • সর্বশেষ "," • latest ")+
    dailyDateLabel(latestDailyDate())),num(dailyItems.size()));
  histRow(sum,"🧠",t("মোট MCQ প্রশ্ন","Total MCQ questions"),
   num(CATS.length)+t("টি category • লক্ষ্য প্রতি category ২,০০০ (মোট ",
    " categories • goal 2,000 per category (total ")+num(CATS.length*2000)+")",
   num(allQ.size()));
  histRow(sum,"✅",t("আপনার পড়া তথ্য","Info you have read"),
   num(dailyUnread())+t("টি এখনো পড়া হয়নি"," not read yet"),
   num(dailyItems.size()-dailyUnread()));
  histRow(sum,"🔖",t("Bookmark","Bookmarks"),
   t("তথ্য ","Info ")+num(prefSet("daily_bookmarks").size())+
   t("টি • প্রশ্ন "," • questions ")+num(prefSet("q_bookmarks").size()),
   num(prefSet("daily_bookmarks").size()+prefSet("q_bookmarks").size()));
  histRow(sum,"🎯",t("সম্পন্ন Quiz / Model Test","Completed quizzes / model tests"),
   t("মোট Points ","Total points ")+num(points())+" • Level "+num(level()),
   num(sp().getInt("played",0)));
  content.addView(sum);
  // additions log: daily items grouped by date, newest first
  section(content,t("➕ যোগ হওয়ার History (date অনুযায়ী)",
   "➕ Additions history (date-wise)"));
  LinearLayout add=card();
  if(dailyItems.isEmpty())add.addView(tv(
   t("এখনো কোনো তথ্য যোগ হয়নি — Refresh করলে নতুন তথ্য এখানে date অনুযায়ী দেখাবে।",
     "Nothing added yet — refresh and new info will appear here date-wise."),14,MUTED));
  else{String lastDate=null;int cnt=0,lo=0,hi=0;StringBuilder cats=new StringBuilder();
   List<String[]> groups=new ArrayList<>();
   List<DItem> byDateItems=new ArrayList<>(dailyItems);
   Collections.sort(byDateItems,(a,b)->b.date.compareTo(a.date));
   for(DItem d:byDateItems){
    if(lastDate!=null&&!d.date.equals(lastDate)){
     groups.add(new String[]{lastDate,String.valueOf(cnt),
      String.valueOf(lo),String.valueOf(hi),cats.toString()});
     cnt=0;lo=0;hi=0;cats=new StringBuilder();}
    lastDate=d.date;cnt++;lo=lo==0?d.serial:Math.min(lo,d.serial);
    hi=Math.max(hi,d.serial);
    if(cats.indexOf(d.cat(bn()))<0){if(cats.length()>0)cats.append(", ");
     cats.append(d.cat(bn()));}}
   if(lastDate!=null)groups.add(new String[]{lastDate,String.valueOf(cnt),
    String.valueOf(lo),String.valueOf(hi),cats.toString()});
   int shownG=0;
   for(String[] g:groups){if(++shownG>60)break;
    histRow(add,"🗞️",dailyDateLabel(g[0]),
     t("নং ","No. ")+num(Integer.parseInt(g[2]))+"–"+num(Integer.parseInt(g[3]))+
     " • "+g[4],"+"+num(Integer.parseInt(g[1])));}
   if(groups.size()>60)add.addView(tv(t("…আরো ","…and ")+
    num(groups.size()-60)+t("টি date-এর তথ্য প্রতিদিনের আপডেট page-এ আছে।",
     " more dates are on the Daily Update page."),12.5f,MUTED));}
  content.addView(add);
  // not added yet / remaining
  section(content,t("⏳ এখনো যোগ হয়নি / বাকি","⏳ Not added yet / remaining"));
  LinearLayout rem=card();
  rem.addView(tv(t("প্রতি category-তে ২,০০০ প্রশ্নের লক্ষ্যে এখনো বাকি — batch অনুযায়ী যোগ হচ্ছে, প্রতিদিন সকাল ৯:০০ am ওই দিনের সব পরীক্ষায় আসার মতো তথ্য ও MCQ আসে।",
   "Still short of 2,000 questions per category — added in batches, with ALL exam-relevant info and MCQs of the day added every day at 9:00 am."),
   13,MUTED));
  for(String[] c:CATS){int n=catQ(c[0]).size();
   histRow(rem,c[2],bn()?c[0]:c[1],
    num(n)+"/"+num(2000)+t("টি প্রশ্ন"," questions"),
    n>=2000?t("✅ পূর্ণ","✅ Full"):t("বাকি ","Left ")+num(2000-n));}
  content.addView(rem);
  // App update history/changelog is shown ONLY in the update popup.
  // user completion history date-wise
  section(content,t("🏆 আপনার সম্পন্ন কাজ (date অনুযায়ী)",
   "🏆 What you completed (date-wise)"));
  LinearLayout done=card();
  JSONArray hist=quizHistory();
  if(hist.length()==0&&dailyItems.size()-dailyUnread()==0)
   done.addView(tv(t("এখনো কিছু সম্পন্ন হয়নি — Quiz খেললে বা তথ্য পড়লে এখানে date অনুযায়ী scoreসহ দেখাবে।",
    "Nothing completed yet — play a quiz or read info and it will show here date-wise with scores."),
    14,MUTED));
  else{String lastDay=null;
   for(int i=0;i<hist.length();i++){JSONObject h=hist.optJSONObject(i);
    if(h==null)continue;
    String day=dayLabel(h.optLong("ts"));
    if(!day.equals(lastDay)){lastDay=day;
     TextView dh=tv("📅 "+day,13.5f,ACCENT,true);dh.setPadding(0,dp(8),0,dp(2));
     done.addView(dh);}
    String cat=h.optString("cat","");String icon=h.optBoolean("model")?"📝":"🧠";
    String label=cat;
    for(String[] cc:CATS)if(cc[0].equals(cat)){icon=h.optBoolean("model")?"📝":cc[2];
     label=bn()?cc[0]:cc[1];break;}
    if(cat.contains("Quiz")&&!h.optBoolean("model"))icon="📅";
    int cor=h.optInt("correct"),tot=h.optInt("total");
    histRow(done,icon,(h.optBoolean("model")?t("Model Test — ","Model Test — "):"")+label,
     Prefs.timeLabel(this,h.optLong("ts"))+" • "+num(cor)+"/"+num(tot)+
     t(" সঠিক"," correct")+" • "+num(tot==0?0:cor*100/tot)+"%",
     "⭐ "+num(h.optInt("score")));}
   int readN=dailyItems.size()-dailyUnread();
   if(readN>0){TextView dh=tv(t("🗞️ পড়া তথ্য","🗞️ Info read"),13.5f,ACCENT,true);
    dh.setPadding(0,dp(8),0,dp(2));done.addView(dh);
    histRow(done,"✅",t("প্রতিদিনের আপডেট পড়েছেন","Daily Update items read"),
     num(dailyUnread())+t("টি বাকি"," remaining"),num(readN)+"/"+num(dailyItems.size()));
    histRow(done,"🔖",t("Bookmark করেছেন","Bookmarked"),
     t("তথ্য ","Info ")+num(prefSet("daily_bookmarks").size())+
     t("টি • প্রশ্ন "," • questions ")+num(prefSet("q_bookmarks").size()),
     num(prefSet("daily_bookmarks").size()+prefSet("q_bookmarks").size()));}}
  content.addView(done);}

 // ---------- notifications ----------
 JSONArray notifArray(){try{return new JSONArray(sp().getString("notif_list","[]"));}
  catch(Exception e){return new JSONArray();}}
 void saveNotifArray(JSONArray a){sp().edit().putString("notif_list",a.toString()).apply();}
 int unreadNotifs(){JSONArray a=notifArray();int n=0;
  for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);
   if(o!=null&&!o.optBoolean("read"))n++;}return n;}
 boolean addNotif(String type,String action,String titleBn,String titleEn,
   String bodyBn,String bodyEn,boolean systemNotify){
  if(!sp().getBoolean("notifications",true))return false;
  if(action!=null&&prefSet("notif_deleted").contains(action))return false;
  JSONArray a=notifArray();
  if(action!=null&&!action.isEmpty())
   for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);
    if(o!=null&&action.equals(o.optString("action")))return false;}
  try{JSONObject o=new JSONObject();
   o.put("id",System.currentTimeMillis());o.put("ts",System.currentTimeMillis());
   o.put("type",type);o.put("action",action==null?"":action);
   o.put("titleBn",titleBn);o.put("titleEn",titleEn);
   o.put("bodyBn",bodyBn);o.put("bodyEn",bodyEn);o.put("read",false);
   JSONArray na=new JSONArray();na.put(o);
   for(int i=0;i<Math.min(99,a.length());i++)na.put(a.get(i));
   saveNotifArray(na);}catch(Exception e){return false;}
  // Daily Update and App Update are distinct notifications:
  // separate channels, ids, icons/titles and tap destinations.
  if(systemNotify)Prefs.notify(this,
   type.equals("daily_update")?Prefs.CH_DAILY
    :type.equals("update")?Prefs.CH_UPDATES:Prefs.CH_GENERAL,
   7500+Math.abs((type+"|"+action).hashCode()%400),bn()?titleBn:titleEn,
   bn()?bodyBn:bodyEn,notifScreen(type));
  return true;}
 void onNewQuestions(int added,boolean systemNotify){
  addNotif("new_questions","bank:"+allQ.size(),
   "🧠 +"+added+"টি নতুন প্রশ্ন যোগ হয়েছে","🧠 +"+added+" new questions added",
   "মোট "+allQ.size()+"টি প্রশ্ন — প্রতি category ২,০০০ করে মোট ৩৮,০০০ লক্ষ্যের "+
    (allQ.size()*100/38000)+"%। চাপ দিলে Quiz Category খুলবে।",
   allQ.size()+" questions in total — "+(allQ.size()*100/38000)+
    "% of the 38,000 goal (2,000 per category). Tap to open quiz categories.",
   systemNotify);}
 void onUpdateAvailable(String ver){
  // Real system notification is sent by UpdateChecker; this is the in-app entry.
  addNotif("update","update:"+ver,
   "⬆️ নতুন App Update এসেছে — v"+ver,"⬆️ New app update available — v"+ver,
   "চাপ দিলে কী কী update এলো দেখে app-এর ভেতরেই download ও install করতে পারবেন।",
   "Tap to see what's new and download & install inside the app.",false);}
 int achUnlocked(int played,int cor,long pts,int streak,int perfect){
  int[][] ths={{1,5,10,25,50,100,250},{10,50,100,250,500,1000,2500},
   {100,500,1000,5000,10000,50000,100000},{2,3,7,14,30,90,365},{1,3,5,10,25,50,100}};
  int[] vals={played,cor,(int)Math.min(Integer.MAX_VALUE,pts),streak,perfect};
  int n=0;for(int i=0;i<ths.length;i++)for(int th:ths[i])if(vals[i]>=th)n++;return n;}
 void ensureDailyNotifications(){
  if(!sp().getBoolean("intro_done",false))return;
  if(!sp().contains("notif_ach_baseline"))
   sp().edit().putInt("notif_ach_baseline",achUnlocked(sp().getInt("played",0),
    sp().getInt("correct_total",0),points(),sp().getInt("streak",0),
    sp().getInt("perfect",0))).apply();
  if(!sp().getBoolean("notifications",true))return;
  long today=bdDay();
  long last=sp().getLong("last_day",0);int streak=sp().getInt("streak",0);
  if(last!=today)addNotif("daily","daily:"+today,
   "📅 আজকের Quiz তৈরি!","📅 Today's Quiz is ready!",
   "আজকের ১০টি প্রশ্ন এখনো খেলা হয়নি। চাপ দিলেই শুরু হবে।",
   "Today's 10 questions are not played yet. Tap to start.",false);
  if(streak>0&&last==today-1)addNotif("streak","streak:"+today,
   "🔥 Streak ধরে রাখুন!","🔥 Keep your streak!",
   "আপনার Streak এখন "+streak+" দিন। আজ একটি Quiz খেললেই Streak বাড়বে।",
   "Your streak is "+streak+" days. Play a quiz today to grow it.",false);
  else if(streak>0&&last>0&&last<today-1)addNotif("streak","streak:"+today,
   "🔥 নতুন করে Streak শুরু করুন","🔥 Restart your streak",
   "আগের Streak থেমে গেছে। আজ Quiz খেলে নতুন Streak শুরু করুন।",
   "Your previous streak ended. Play a quiz today to start a new one.",false);}
 String notifScreen(String type){switch(type){
   case "daily_update":return "daily";case "new_questions":return "cats";
   case "achievement":return "stats";case "progress":return "profile";
   case "daily":case "streak":return "home";default:return "notifications";}}
 String notifIcon(String type){
  switch(type){case "new_questions":return "🧠";case "update":return "⬆️";
   case "daily":return "📅";case "streak":return "🔥";
   case "achievement":return "🏅";case "progress":return "📈";
   case "daily_update":return "🗞️";
   default:return "🔔";}}
 void ensureNotifPermission(){if(Build.VERSION.SDK_INT<33)return;
  if(checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==android.content.pm.PackageManager.PERMISSION_GRANTED)return;
  try{requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},7);}catch(Exception ignored){}}
 void screenNotifications(){section(content,t("🔔 Notification","🔔 Notifications"));
  int unread=unreadNotifs();
  if(unread>0){TextView u=tv(t("● ","● ")+num(unread)+
    t("টি নতুন Notification পড়া হয়নি"," unread notification(s)"),13,ACCENT,true);
   u.setPadding(dp(16),0,dp(16),dp(2));content.addView(u);}
  LinearLayout tc=card();LinearLayout tr=row();
  tr.addView(tv("🔔",17,TEXT));
  LinearLayout tt2=col();tt2.setPadding(dp(12),0,0,0);
  tt2.addView(tv(t("Notification চালু রাখুন","Keep notifications on"),15,TEXT,true));
  tt2.addView(tv(sp().getBoolean("notifications",true)
   ?t("নতুন প্রশ্ন (কয়টা যোগ হলো), Update, reminder, Level/Streak/লক্ষ্যের progress ও Achievement এখানে আসবে।",
     "New questions (with count), updates, reminders, level/streak/goal progress and achievements arrive here.")
   :t("বন্ধ আছে — নতুন Notification আসবে না। চালু করলে আবার আসবে।",
     "Off — no new notifications will arrive. Turn on to receive them again."),12,MUTED));
  tr.addView(tt2,new LinearLayout.LayoutParams(0,-2,1));
  Switch sw=new Switch(this);sw.setChecked(sp().getBoolean("notifications",true));
  sw.setOnCheckedChangeListener((v,chk)->{sp().edit().putBoolean("notifications",chk).apply();
   if(chk){ensureNotifPermission();ensureDailyNotifications();}
   else try{((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).cancelAll();}
    catch(Exception ignored){}
   show("notifications");});
  tr.addView(sw);tc.addView(tr);content.addView(tc);
  JSONArray a=notifArray();
  if(a.length()==0){LinearLayout c=card();c.setGravity(Gravity.CENTER_HORIZONTAL);
   TextView e=tv("🔔",28,TEXT);e.setGravity(Gravity.CENTER);c.addView(e);
   TextView m=tv(t("এখনো কোনো Notification নেই। নতুন প্রশ্ন, Update, আজকের Quiz reminder বা Achievement এলে এখানে দেখাবে।",
    "No notifications yet. New questions, updates, daily quiz reminders and achievements will show here."),
    14,MUTED);m.setGravity(Gravity.CENTER);c.addView(m);content.addView(c);return;}
  LinearLayout bc=card();LinearLayout br=row();
  Button markAll=ghostBtn(t("✅ সব পড়া হয়েছে","✅ Mark all read"));
  markAll.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
  markAll.setEnabled(unread>0);markAll.setAlpha(unread>0?1f:0.5f);
  markAll.setOnClickListener(v->{JSONArray arr=notifArray();
   try{for(int i=0;i<arr.length();i++)arr.getJSONObject(i).put("read",true);}catch(Exception ignored){}
   saveNotifArray(arr);show("notifications");});
  br.addView(markAll);
  Button delAll=ghostBtn(t("🗑️ সব মুছুন","🗑️ Delete all"));
  delAll.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
  delAll.setOnClickListener(v->confirm(t("সব Notification মুছবেন?","Delete all notifications?"),
   t("সব Notification মুছে যাবে। নতুন এলে আবার দেখাবে।",
    "All notifications will be deleted. New ones will show again."),
   ()->{Set<String> delSet=prefSet("notif_deleted");
    JSONArray arr=notifArray();
    for(int j=0;j<arr.length();j++){JSONObject x=arr.optJSONObject(j);
     if(x!=null&&!x.optString("action","").isEmpty())delSet.add(x.optString("action"));}
    savePrefSet("notif_deleted",delSet);
    sp().edit().remove("notif_list").apply();show("notifications");}));
  br.addView(delAll);bc.addView(br);content.addView(bc);
  for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o==null)continue;
   boolean read=o.optBoolean("read");
   LinearLayout card=card();LinearLayout r=row();
   r.addView(tv(notifIcon(o.optString("type")),18,TEXT));
   LinearLayout lt=col();lt.setPadding(dp(10),0,0,0);
   lt.addView(tv((read?"":"● ")+(bn()?o.optString("titleBn"):o.optString("titleEn")),
    15,read?MUTED:TEXT,true));
   lt.addView(tv(Prefs.num(this,bn()?o.optString("bodyBn"):o.optString("bodyEn")),13.5f,
    read?MUTED:TEXT));
   lt.addView(tv(Prefs.timeLabel(this,o.optLong("ts")),11.5f,MUTED));
   r.addView(lt,new LinearLayout.LayoutParams(0,-2,1));
   TextView del=tv("✕",16,MUTED,true);del.setPadding(dp(10),dp(2),dp(2),dp(2));
   del.setContentDescription(t("Notification মুছুন","Delete notification"));
   final long id=o.optLong("id");
   del.setOnClickListener(v->{String act=o.optString("action","");
    if(!act.isEmpty()){Set<String> delSet=prefSet("notif_deleted");delSet.add(act);
     savePrefSet("notif_deleted",delSet);}
    JSONArray arr=notifArray();JSONArray na=new JSONArray();
    for(int j=0;j<arr.length();j++){JSONObject x=arr.optJSONObject(j);
     if(x!=null&&x.optLong("id")!=id)na.put(x);}
    saveNotifArray(na);show("notifications");});
   r.addView(del);card.addView(r);
   if(read)card.setAlpha(0.75f);
   card.setOnClickListener(v->{JSONArray arr=notifArray();
    try{for(int j=0;j<arr.length();j++){JSONObject x=arr.getJSONObject(j);
     if(x.optLong("id")==id)x.put("read",true);}}catch(Exception ignored){}
    saveNotifArray(arr);
    switch(o.optString("type")){
     case "update":show("notifications");showUpdate();break;
     case "daily":case "streak":startDaily();break;
     case "new_questions":show("cats");break;
     case "daily_update":dailyFilter="unread";dailyQuery="";show("daily");break;
     case "achievement":show("stats");break;
     case "progress":show("profile");break;
     default:show("notifications");}});
   content.addView(card);}}

 // ---------- settings ----------
 void menuRow(LinearLayout p,String icon,String label,String sub,Runnable r){
  LinearLayout row=row();row.setPadding(dp(2),dp(8),dp(2),dp(8));
  row.addView(rowIcon(icon,16));
  LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.VERTICAL);
  c.setPadding(dp(8),0,dp(6),0);c.addView(tv(label,14.5f,TEXT,true));
  if(sub!=null&&!sub.isEmpty())c.addView(tv(sub,12.5f,MUTED));
  row.addView(c,new LinearLayout.LayoutParams(0,-2,1));
  row.addView(arrowView());row.setOnClickListener(v->r.run());p.addView(row,fullRow());}
 void toggleRow(LinearLayout p,String icon,String label,String key,boolean def){
  LinearLayout row=row();row.setPadding(dp(2),dp(10),dp(2),dp(10));
  row.addView(rowIcon(icon,17));
  TextView l=tv(label,15,TEXT,true);l.setPadding(dp(8),0,dp(6),0);
  row.addView(l,new LinearLayout.LayoutParams(0,-2,1));
  Switch sw=new Switch(this);sw.setChecked(sp().getBoolean(key,def));
  sw.setOnCheckedChangeListener((v,chk)->{sp().edit().putBoolean(key,chk).apply();
   if(key.equals("auto_update"))Prefs.scheduleAll(this);});
  row.addView(sw);p.addView(row,fullRow());}
 void screenSettings(){section(content,t("⚙️ সেটিংস","⚙️ Settings"));
  LinearLayout c=card();
  menuRow(c,"🌐",t("ভাষা (Language)","Language"),bn()?"বাংলা":"English",()->choice(
   t("ভাষা","Language"),new String[]{"বাংলা","English"},bn()?0:1,i->{
    sp().edit().putBoolean("bn",i==0).apply();show("settings");}));
  String[] themes={"dark","mid","light","system"};
  String[] themeNames={t("Dark","Dark"),t("Mid","Mid"),t("Light","Light"),t("System","System")};
  menuRow(c,"🎨",t("Theme","Theme"),themeNames[Math.max(0,Arrays.asList(themes).indexOf(Prefs.themeRaw(this)))],
   ()->choice(t("Theme","Theme"),themeNames,
    Math.max(0,Arrays.asList(themes).indexOf(Prefs.themeRaw(this))),i->{
     sp().edit().putString("theme",themes[i]).apply();show("settings");}));
  menuRow(c,"🖌️",t("Accent রঙ","Accent Color"),ACCENT_NAMES[Prefs.accent(this)],
   ()->choice(t("Accent রঙ","Accent Color"),ACCENT_NAMES,Prefs.accent(this),i->{
    sp().edit().putInt("accent",i).apply();show("settings");}));
  toggleRow(c,"🔊",t("Quiz Sound","Quiz Sound"),"sound",true);
  toggleRow(c,"📳",t("Vibration","Vibration"),"vibrate",true);
  toggleRow(c,"🔔",t("Notification","Notifications"),"notifications",true);
  toggleRow(c,"⬆️",t("Auto Update Check","Auto Update Check"),"auto_update",true);
  content.addView(c);
  LinearLayout c2=card();
  menuRow(c2,"⬆️",t("App Update","App Update"),"v"+UpdateChecker.currentVersion(this)+
   (UpdateChecker.pendingVersion(this).isEmpty()?"":t(" • নতুন v"," • New v")+
    UpdateChecker.pendingVersion(this)+t(" এসেছে!"," available!")),this::showUpdate);
  menuRow(c2,"🔐",t("Password / PIN","Password / PIN"),
   hasLock()?t("চালু আছে","On"):t("No lock","No lock"),this::lockSettings);
  menuRow(c2,"💾",t("Backup / Restore","Backup / Restore"),"",this::backupMenu);
  menuRow(c2,"🌟",t("সব Feature","All Features"),"",this::allFeatures);
  menuRow(c2,"🔒",t("Privacy","Privacy"),"",()->info(t("🔒 Privacy","🔒 Privacy"),
   t("আপনার সব তথ্য (Profile, Points, Record) শুধু এই ফোনেই থাকে। App শুধু GitHub থেকে নতুন প্রশ্ন (quiz-bank.json), প্রতিদিনের আপডেট (daily-updates.json) ও App Update যাচাই করে — কোনো ব্যক্তিগত তথ্য পাঠানো হয় না।",
     "All your data (profile, points, records) stays on this phone. The app only checks GitHub for new questions (quiz-bank.json), Daily Update (daily-updates.json) and app updates — no personal data is sent.")));
  menuRow(c2,"👨‍💻",t("Developer Info","Developer Info"),"Md. Mashrafe Fardoush",this::devInfo);
  menuRow(c2,"🐞",t("Bug Report","Bug Report"),"",this::bugReport);
  content.addView(c2);
  TextView ver=tv("My GK Master v"+UpdateChecker.currentVersion(this),13,MUTED);
  ver.setGravity(Gravity.CENTER);content.addView(ver);}
 interface Pick{void on(int i);}
 void choice(String title,String[] opts,int sel,Pick p){LinearLayout b=new LinearLayout(this);
  b.setOrientation(LinearLayout.VERTICAL);b.addView(tv(title,18,TEXT,true));
  Dialog d=dialog(b);
  for(int i=0;i<opts.length;i++){final int idx=i;
   addBtn(b,(i==sel?"✅ ":"")+opts[i],i==sel,()->{d.dismiss();p.on(idx);});}
  addBtn(b,t("✕ বাতিল (Cancel)","✕ Cancel"),false,d::dismiss);d.show();}
 void allFeatures(){StringBuilder s=new StringBuilder();
  String[] f={t("🧠 ১৯টি Category (বাংলা, English, গণিত, ICTসহ), সব প্রশ্ন সবার জন্য free","🧠 19 categories (incl. Bangla, English, Math, ICT), all questions free for everyone"),
   t("🎓 আলাদা পরীক্ষা বিভাগ (MCQ sectionসহ) ও উপরের ☰ Menu drawer — সব Feature expandable sub-menuসহ (শুরুতে বন্ধ, arrow চাপলেই খোলে), tap করলেই সেখানে যাওয়া যায়","🎓 Separate Exam section (incl. MCQ section) and top ☰ menu drawer — all features in expandable sub-menus starting collapsed (arrow tap expands), tap to navigate"),
   t("☑ Quiz-এও একটি/একাধিক Category বা সব Category select করা যায় (Select All/Deselect All)","☑ Quiz also lets you select one/several categories or All Categories (Select All/Deselect All)"),
   t("📅 আজকের Quiz প্রতিদিন","📅 Daily Today's Quiz"),
   t("⏱️ প্রতি প্রশ্নে Timer বেছে নিন — ৫/১০/১৫/২০/৩০ সেকেন্ড, Custom বা Timer নেই; পছন্দ মনে রাখা হয়","⏱️ Choose timer per question — 5/10/15/20/30 seconds, custom or no timer; choice remembered"),
   t("💡 Hint (প্রতি Quiz ৩টি), 50/50 (২টি)","💡 3 hints & 2 fifty-fifty per quiz"),
   t("✂️ Cut Mark option — Quiz ও Model Test-এ Cut নেই/Half Mark (২ ভুলে −১)/Quarter Mark (৪ ভুলে −১)/Custom, Result-এ সঠিক/ভুল/Cut/মোট Mark","✂️ Cut mark option — in Quiz and Model Test: none / half mark (2 wrong = −1) / quarter mark (4 wrong = −1) / custom, result shows correct/wrong/cut/total mark"),
   t("✅ উত্তরেই সঠিক/ভুল ও সঠিক উত্তর","✅ Instant right/wrong with correct answer"),
   t("⭐ Points, Level, 🔥 Streak, 🏅 Achievements","⭐ Points, Level, 🔥 Streak, 🏅 Achievements"),
   t("📊 পরিসংখ্যান — Level/Points hero, সঠিক হারের ring, শেষ ৭ দিনের Graph, Category chart ও breakdown, Achievements","📊 Statistics — level/points hero, accuracy ring, last-7-days graph, category chart & breakdown, achievements"),
   t("⏸ মাঝপথে ছাড়লে Continue / New Game","⏸ Continue / New Game if left mid-quiz"),
   t("👑 Member Card (flip হয়)","👑 Member Card (flips)"),
   t("🔥 সাম্প্রতিক GK সঙ্গে সঙ্গে যোগ, প্রশ্ন batch অনুযায়ী বাড়ে","🔥 Current GK added immediately, questions grow in batches"),
   t("⬆️ Update popup + notification, app-এর ভেতরে download/install","⬆️ Update popup + notification, in-app download/install"),
   t("🔐 Password/PIN/No lock, 💾 Backup/Restore","🔐 Password/PIN/No lock, 💾 Backup/Restore"),
   t("🌐 বাংলা/English, 🎨 Dark/Mid/Light/System Theme","🌐 Bangla/English, 🎨 Dark/Mid/Light/System themes"),
   t("🔍 Search — প্রশ্ন, category ও history খোঁজা, সাম্প্রতিক search, প্রশ্নে চাপ দিলেই Practice","🔍 Search questions, categories and history, recent searches, tap a question to practice"),
   t("🔔 Notification — নতুন প্রশ্ন কয়টা যোগ হলো, App Update, আজকের Quiz/Streak reminder, Level/Streak/লক্ষ্যের progress ও Achievement, unread সংখ্যা icon-এ","🔔 Notifications — how many new questions were added, app updates, daily quiz/streak reminders, level/streak/goal progress and achievements, unread count on the icon"),
   t("🗞️ প্রতিদিনের আপডেট — serial নং ১ নিচে, নতুন তথ্য উপরে, প্রতিদিন সকাল ৯:০০ am ওই দিনের সব তথ্য একই serial ধরে বাড়ে, search/bookmark/পড়া mark, প্রতিটি তথ্য থেকে MCQ","🗞️ Daily Update — serial No. 1 at the bottom, newest on top, each 9:00 am batch (all of the day's info) continues the serial, search/bookmark/read marks, MCQ from every item"),
   t("📝 Model Test — minimum ১০০ MCQ (১০০/১২০/১৫০/২০০/Custom), ১০০ MCQ = মোট ১ ঘণ্টা হিসাবে আনুপাতিক সময়, সব Category, একটি বা একাধিক Category select (checkbox, Select All/Deselect All) — প্রশ্ন শুধু select করা Category থেকে, পছন্দ মনে থাকে, সময় শেষে auto submit ও Result/Review","📝 Model Test — minimum 100 MCQs (100/120/150/200/custom), proportional total time at 100 MCQs = 1 hour, All Categories or one/several selected categories (checkboxes, Select All/Deselect All) — questions only from selected categories, choice remembered, auto-submit with result/review"),
   t("📖 বিষয়ভিত্তিক পড়া (Study) — উত্তর লুকানো, চাপ দিলে দেখা যায়","📖 Subject-wise study — tap to reveal answers"),
   t("🔖 Bookmark ও ভুল প্রশ্ন অনুশীলন","🔖 Bookmarks and wrong-question practice"),
   t("💡 দুর্বল Category পরামর্শ","💡 Weak category suggestion"),
   t("🔁 সাপ্তাহিক ও মাসিক Revision Test","🔁 Weekly and monthly revision tests"),
   t("📄 PDF Note Download — বছর অনুযায়ী একটাই PDF (২০২৫, ২০২৬…), খুলুন/Download, select করা কয়েক বছর একসঙ্গে বা সব বছর; PDF-তে শুধু serial নং, প্রশ্ন ও উত্তর compactভাবে, প্রতি page-এ My GK Master header/footer/watermark (personal তথ্য নেই)","📄 PDF note download — one PDF per year (2025, 2026…) with Open/Download, selected years combined or all years; PDF contains only serial number, question and answer, compactly, with My GK Master header/footer/watermark on every page and no personal info"),
   t("🕌 ইসলামিক GK আলাদা করে সামনে","🕌 Islamic GK featured prominently"),
   t("🎯 গ্রেড ১০–২০ চাকরির MCQ প্রস্তুতি — হোম, আপডেট, পরীক্ষা (MCQসহ), পরিসংখ্যান, প্রোফাইল","🎯 Grade 10–20 job MCQ preparation — Home, Update, Exam (incl. MCQ), Stats, Profile"),
   t("🕘 History — কী যোগ হলো, কী বাকি, App Update ও আপনার সম্পন্ন Quiz/Model Test date অনুযায়ী scoreসহ","🕘 History — what was added, what remains, app updates and your completed quizzes/model tests date-wise with scores"),
   t("👤 উপরে Profile icon (নিচের menu-তেও আছে)","👤 Profile icon on top (also in the bottom menu)"),
   t("📱 Developer Info-তে আমার অন্য ৮টি App — logo, নাম ও ছোট lineসহ serial অনুযায়ী; Open Now/Play Now চাপলেই GitHub-এর latest download খুলবে","📱 Developer Info shows my other 8 apps in serial order with logo, name and a short line; Open Now/Play Now opens the latest GitHub download")};
  for(String x:f)s.append(x).append("\n\n");
  info(t("🌟 সব Feature","🌟 All Features"),s.toString().trim());}
 void openPromo(String url){try{
   startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));
  }catch(Exception e){toast(t("Download link খোলা যায়নি","Could not open download link"));}}
 LinearLayout promoCard(String serial,String name,String line,String button,
    int logoRes,String url,boolean play){
  LinearLayout cardBox=new LinearLayout(this);cardBox.setOrientation(LinearLayout.VERTICAL);
  GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
   new int[]{0xFF07301E,0xFF02140C});
  bg.setCornerRadius(dp(18));bg.setStroke(dp(1),0xFF1E5C3F);
  cardBox.setBackground(bg);cardBox.setPadding(dp(14),dp(14),dp(14),dp(13));
  LinearLayout.LayoutParams clp=new LinearLayout.LayoutParams(-1,-2);
  clp.setMargins(0,dp(6),0,dp(6));cardBox.setLayoutParams(clp);
  cardBox.setContentDescription(name+" — "+line+" — "+button);
  LinearLayout top=row();top.setGravity(Gravity.CENTER_VERTICAL);
  FrameLayout logoWrap=new FrameLayout(this);
  LinearLayout.LayoutParams llp=new LinearLayout.LayoutParams(dp(58),dp(58));
  llp.setMargins(0,0,dp(13),0);logoWrap.setLayoutParams(llp);
  ImageView logo=new ImageView(this);
  logo.setScaleType(ImageView.ScaleType.CENTER_CROP);
  logo.setBackground(gd(0xFF02140C,0xFF1E5C3F,14));logo.setClipToOutline(true);
  try{logo.setImageResource(logoRes);}catch(Exception ignored){}
  logo.setContentDescription(name+" logo");
  logoWrap.addView(logo,new FrameLayout.LayoutParams(-1,-1));
  TextView ser=tv(serial,10,0xFF032316,true);ser.setGravity(Gravity.CENTER);
  GradientDrawable badgeBg=new GradientDrawable();badgeBg.setShape(GradientDrawable.OVAL);
  badgeBg.setColor(0xFFD4AF37);badgeBg.setStroke(dp(1),0xFF02140C);ser.setBackground(badgeBg);
  FrameLayout.LayoutParams blp2=new FrameLayout.LayoutParams(dp(20),dp(20));
  blp2.gravity=Gravity.TOP|Gravity.START;blp2.setMargins(dp(-4),dp(-4),0,0);
  logoWrap.setClipChildren(false);logoWrap.addView(ser,blp2);top.setClipChildren(false);cardBox.setClipChildren(false);top.addView(logoWrap);
  LinearLayout texts=new LinearLayout(this);texts.setOrientation(LinearLayout.VERTICAL);
  TextView nm=tv(name,18,0xFFF5FAF7,true);nm.setSingleLine(false);texts.addView(nm);
  TextView ln=tv(line,13.5f,0xFF5ED6B2);ln.setSingleLine(false);texts.addView(ln);
  top.addView(texts,new LinearLayout.LayoutParams(0,-2,1));
  cardBox.addView(top);
  Button open=btn(button,play?0xFFD4AF37:0xFF16A34A,play?0xFF032316:0xFFFFFFFF);
  open.setBackground(gd(play?0xFFD4AF37:0xFF16A34A,0,999));
  LinearLayout.LayoutParams blp=new LinearLayout.LayoutParams(-1,dp(48));
  blp.setMargins(0,dp(12),0,0);open.setLayoutParams(blp);
  open.setOnClickListener(v->openPromo(url));cardBox.addView(open);
  cardBox.setOnClickListener(v->openPromo(url));
  return cardBox;}
 void devInfo(){LinearLayout b=new LinearLayout(this);b.setOrientation(LinearLayout.VERTICAL);
  b.setGravity(Gravity.CENTER_HORIZONTAL);
  ImageView iv=new ImageView(this);iv.setLayoutParams(new LinearLayout.LayoutParams(dp(92),dp(92)));
  try{iv.setImageResource(R.drawable.dev_photo);}catch(Exception ignored){}
  iv.setScaleType(ImageView.ScaleType.CENTER_CROP);b.addView(iv);
  TextView a=tv("DESIGNED & DEVELOPED BY",12,MUTED,true);a.setGravity(Gravity.CENTER);b.addView(a);
  TextView n=tv("Md. Mashrafe Fardoush",18,TEXT,true);n.setGravity(Gravity.CENTER);b.addView(n);
  TextView v=tv("My GK Master v"+UpdateChecker.currentVersion(this)+
   "\nBuild 24 • Platform Android\n© 2026",14,MUTED);v.setGravity(Gravity.CENTER);b.addView(v);
  TextView promoTitle=tv(t("📱 আমার অন্য App","📱 My Other Apps"),18,TEXT,true);
  promoTitle.setGravity(Gravity.CENTER);promoTitle.setPadding(0,dp(18),0,dp(2));b.addView(promoTitle);
  TextView promoSub=tv(t("Serial অনুযায়ী — button চাপলেই latest download খুলবে",
   "In serial order — tap a button for the latest download"),12.5f,MUTED);
  promoSub.setGravity(Gravity.CENTER);promoSub.setPadding(0,0,0,dp(4));b.addView(promoSub);
  b.addView(promoCard("1","My Strength Builder","You are stronger than the urge.",
   "Open Now",R.drawable.promo_strength_builder,
   "https://github.com/Mashrafe0274/my-strength-builder-updates/releases/latest/download/My-Strength-Builder.apk",false));
  b.addView(promoCard("2","My Step Counter","Walk daily, stay healthy.",
   "Open Now",R.drawable.promo_step_counter,
   "https://github.com/Mashrafe0274/MyStepCounter/releases/latest/download/MyStepCounter.apk",false));
  b.addView(promoCard("3","My Expense","Track easily, spend wisely.",
   "Open Now",R.drawable.promo_expense,
   "https://github.com/Mashrafe0274/MyExpense/releases/latest/download/MyExpense.apk",false));
  b.addView(promoCard("4","My Social Tracker","All your social followers in one place.",
   "Open Now",R.drawable.promo_social_tracker,
   "https://github.com/Mashrafe0274/MySocialTracker/releases/latest/download/MySocialTracker.apk",false));
  b.addView(promoCard("5","My Gaming App","Play, win, level up.",
   "Play Now",R.drawable.promo_gaming_app,
   "https://github.com/Mashrafe0274/MyGamingApp/releases/latest/download/MyGamingApp.apk",true));
  b.addView(promoCard("7","My Weather App","Weather, alerts and disasters.",
   "Open Now",R.drawable.promo_weather_app,
   "https://github.com/Mashrafe0274/MyWeatherApp/releases/latest/download/MyWeatherApp.apk",false));
  b.addView(promoCard("8","My Calculator Pro","Fast, exact, professional.",
   "Open Now",R.drawable.promo_calculator_pro,
   "https://github.com/Mashrafe0274/MyCalculatorPro/releases/latest/download/MyCalculatorPro.apk",false));
  b.addView(promoCard("9","My Theme","Dark wallpapers, themes and fonts.",
   "Open Now",R.drawable.promo_theme,
   "https://github.com/Mashrafe0274/MyTheme/releases/latest/download/MyTheme.apk",false));
  Dialog d=dialog(b);addBtn(b,t("বন্ধ করুন","Close"),true,d::dismiss);d.show();}
 void bugReport(){String body=t("আসসালামু আলাইকুম,\n\nBug-টা কী: \nকোন screen-এ: \n\n---\nApp: My GK Master v",
   "Assalamu alaikum,\n\nBug: \nScreen: \n\n---\nApp: My GK Master v")+UpdateChecker.currentVersion(this);
  Intent i=new Intent(Intent.ACTION_SENDTO,Uri.parse("mailto:whyitworks.science@gmail.com"));
  i.putExtra(Intent.EXTRA_SUBJECT,"My GK Master Bug Report v"+UpdateChecker.currentVersion(this));
  i.putExtra(Intent.EXTRA_TEXT,body);
  try{startActivity(i);}catch(Exception e){toast(t("Email app পাওয়া যায়নি","No email app found"));}}

 // ---------- lock ----------
 boolean hasLock(){return !sp().getString("lock_hash","").isEmpty();}
 String hash(String salt,String pw){return hash(salt,pw,10000);}
 String hash(String salt,String pw,int rounds){try{byte[] h=(salt+pw).getBytes(StandardCharsets.UTF_8);
  for(int i=0;i<rounds;i++)h=MessageDigest.getInstance("SHA-256").digest(h);
  StringBuilder s=new StringBuilder();for(byte x:h)s.append(String.format("%02x",x));
  return s.toString();}catch(Exception e){return "";}}
 void showLock(){screen="lock";buildScaffold();content.removeAllViews();
  LinearLayout c=card();c.setGravity(Gravity.CENTER_HORIZONTAL);
  c.addView(tv("🔐",32,TEXT));
  c.addView(tv(t("Password / PIN দিন","Enter Password / PIN"),18,TEXT,true));
  EditText pw=input(t("Password / PIN","Password / PIN"),true);c.addView(pw);
  long lockUntil=sp().getLong("lock_until",0);
  if(lockUntil>System.currentTimeMillis())c.addView(tv(t("অনেকবার ভুল হয়েছে — কিছুক্ষণ অপেক্ষা করুন।","Too many wrong tries — wait a while."),13,BAD,true));
  addBtn(c,t("🔓 খুলুন","🔓 Unlock"),true,()->{
   if(sp().getLong("lock_until",0)>System.currentTimeMillis()){
    toast(t("অপেক্ষা করুন","Please wait"));return;}
   String salt=sp().getString("lock_salt",""),stored=sp().getString("lock_hash","");
   String in=pw.getText().toString();
   if(hash(salt,in).equals(stored)||hash(salt,in,1).equals(stored)){
    sp().edit().remove("lock_fails").remove("lock_until").apply();
    unlocked=true;openPendingOrHome();}
   else{int fails=sp().getInt("lock_fails",0)+1;
    SharedPreferences.Editor e=sp().edit().putInt("lock_fails",fails);
    if(fails>=5)e.putLong("lock_until",System.currentTimeMillis()+Math.min(900000L,30000L<<(Math.min(5,fails-5))));
    e.apply();toast(t("ভুল Password/PIN","Wrong password/PIN"));}});
  content.addView(c);}
 void lockSettings(){LinearLayout b=new LinearLayout(this);b.setOrientation(LinearLayout.VERTICAL);
  b.addView(tv(t("🔐 Password / PIN","🔐 Password / PIN"),18,TEXT,true));
  EditText cur=input(t("বর্তমান Password/PIN (থাকলে)","Current password/PIN (if set)"),true);
  EditText nw=input(t("নতুন Password/PIN","New password/PIN"),true);
  EditText cf=input(t("আবার নতুনটা দিন","Repeat new one"),true);
  if(hasLock())b.addView(cur);b.addView(nw);b.addView(cf);
  b.addView(tv(t("ভুলে গেলে App-এর তথ্য ফেরত পাওয়া যাবে না।","If forgotten, app data cannot be recovered."),13,MUTED));
  Dialog d=dialog(b);
  addBtn(b,t("💾 Save","💾 Save"),true,()->{
   if(hasLock()&&!(hash(sp().getString("lock_salt",""),cur.getText().toString()).equals(sp().getString("lock_hash",""))||hash(sp().getString("lock_salt",""),cur.getText().toString(),1).equals(sp().getString("lock_hash","")))){toast(t("বর্তমানটা ভুল","Current is wrong"));return;}
   String p=nw.getText().toString();
   if(p.length()<4){toast(t("কমপক্ষে ৪ অক্ষর দিন","At least 4 characters"));return;}
   if(!p.equals(cf.getText().toString())){toast(t("দুটো মিলছে না","They do not match"));return;}
   String salt=String.valueOf(System.nanoTime());
   sp().edit().putString("lock_salt",salt).putString("lock_hash",hash(salt,p)).apply();
   unlocked=true;d.dismiss();toast(t("✅ Password চালু হয়েছে","✅ Password set"));show("settings");});
  if(hasLock())addBtn(b,t("🔓 No lock (Password বাদ)","🔓 No lock (remove password)"),false,()->{
   if(!(hash(sp().getString("lock_salt",""),cur.getText().toString()).equals(sp().getString("lock_hash",""))||hash(sp().getString("lock_salt",""),cur.getText().toString(),1).equals(sp().getString("lock_hash","")))){toast(t("বর্তমানটা ভুল","Current is wrong"));return;}
   sp().edit().remove("lock_hash").remove("lock_salt").apply();
   d.dismiss();toast(t("✅ No lock চালু","✅ No lock on"));show("settings");});
  addBtn(b,t("✕ বাতিল (Cancel)","✕ Cancel"),false,d::dismiss);d.show();}

 // ---------- intro ----------
 void showIntro(int page){introPage=page;screen="intro";buildScaffold();content.removeAllViews();
  String[][] pages={
   {"🧠",t("My GK Master-এ স্বাগতম!","Welcome to My GK Master!"),
    t("বাংলাদেশ, বিশ্ব, বিজ্ঞান, খেলা, ইসলাম, বাংলা, English, গণিত, ICTসহ ১৯টি category-তে Quiz খেলুন।",
      "Play quizzes in 19 categories — Bangladesh, World, Science, Sports, Islam, Bangla, English, Math, ICT and more.")},
   {"🗞️",t("প্রতিদিনের আপডেট","Daily Update"),
    t("প্রতিদিন সকাল ৯:০০ am গ্রেড ১০–২০ চাকরির পরীক্ষায় আসার মতো ওই দিনের সব ঘটনা/তথ্য (অনেকগুলো), serial অনুযায়ী সাজানো — প্রতিটি তথ্য থেকে MCQ-ও থাকবে।",
      "ALL events/info of the day relevant to grade 10–20 job exams (many per day) every day at 9:00 am, arranged by serial — with an MCQ from every item.")},
   {"🔥",t("সাম্প্রতিক GK সঙ্গে সঙ্গে","Current GK immediately"),
    t("নতুন ঘটনা ঘটলেই প্রশ্ন যোগ হয়। প্রতি category-তে minimum ২,০০০ সঠিক প্রশ্নের লক্ষ্যে batch অনুযায়ী বাড়ছে।",
      "New events become questions right away. Growing in batches toward minimum 2,000 correct per category.")},
   {"🏆",t("Points, Level, Member Card","Points, Level, Member Card"),
    t("সঠিক উত্তরে Points, Level বাড়ান, Streak ধরে রাখুন, Achievements জিতুন — সব feature সবার জন্য free।",
      "Earn points, level up, keep your streak, win achievements — every feature free for everyone.")},
   {"⏱️",t("Timer নিজের মতো","Timer your way"),
    t("Quiz-এ প্রতি প্রশ্নে ৫/১০/১৫/২০/৩০ সেকেন্ড, Custom বা Timer নেই বেছে নিন। Model Test minimum ১০০ MCQ, ১০০ MCQ = মোট ১ ঘণ্টা হিসাবে সময় — শেষে auto submit।",
      "In quizzes choose 5/10/15/20/30 seconds per question, custom or no timer. Model Test is minimum 100 MCQs at 100 MCQs = 1 hour total — auto-submits when it ends.")},
   {"🔍",t("Search ও Notification","Search and Notifications"),
    t("উপরে Search দিয়ে প্রশ্ন/category খুঁজুন, 🔔 Notification-এ নতুন প্রশ্ন, Update ও reminder পাবেন, পাশেই Profile icon।",
      "Search questions and categories from the top, get new-question, update and reminder alerts in 🔔 Notifications, with your Profile icon beside them.")}};
  LinearLayout c=card();c.setGravity(Gravity.CENTER_HORIZONTAL);
  c.addView(tv(pages[page][0],40,TEXT));
  TextView ti=tv(pages[page][1],19,ACCENT,true);ti.setGravity(Gravity.CENTER);c.addView(ti);
  TextView de=tv(pages[page][2],15,TEXT);de.setGravity(Gravity.CENTER);c.addView(de);
  StringBuilder dots=new StringBuilder();
  for(int i=0;i<pages.length;i++)dots.append(i==page?"● ":"○ ");
  TextView dt=tv(dots.toString(),16,ACCENT);dt.setGravity(Gravity.CENTER);c.addView(dt);
  content.addView(c);
  LinearLayout bc=card();
  if(page<pages.length-1){addBtn(bc,t("▶ পরেরটা (Next)","▶ Next"),true,()->showIntro(page+1));
   addBtn(bc,t("Skip","Skip"),false,this::finishIntro);}
  else addBtn(bc,t("🚀 শুরু করুন","🚀 Get Started"),true,this::finishIntro);
  if(page>0)addBtn(bc,t("⬅ Back","⬅ Back"),false,()->showIntro(page-1));
  content.addView(bc);}
 void finishIntro(){sp().edit().putBoolean("intro_done",true).apply();
  ensureDailyNotifications();
  if(hasLock()&&!unlocked)showLock();else show("home");
  UpdateChecker.check(this,false,(st,msg)->runOnUiThread(this::maybeUpdatePopup));}

 // ---------- update ----------
 boolean updatePopupShown=false;Dialog updateDialog=null;
 void maybeUpdatePopup(){maybeUpdatePopup(false);}
 void maybeUpdatePopup(boolean force){String pending=UpdateChecker.pendingVersion(this);
  if(!force&&!sp().getBoolean("auto_update",true))return;
  // No snooze (legacy keys cleared): Cancel closes for this visit
  // only; the popup returns on the next open/resume.
  sp().edit().remove("update_snooze_ver").remove("update_snooze_until").apply();
  if(updateDialog!=null&&updateDialog.isShowing()){updatePopupShown=true;return;}
  if(pending.isEmpty()||updatePopupShown||splashShowing||quizActive||screen.equals("quiz")||screen.equals("result")||screen.equals("intro")||screen.equals("lock"))return;
  onUpdateAvailable(pending);updatePopupShown=true;
  LinearLayout b=new LinearLayout(this);b.setOrientation(LinearLayout.VERTICAL);
  b.addView(tv(t("⬆️ নতুন Update এসেছে! v","⬆️ New Update! v")+pending,18,ACCENT,true));
  b.addView(tv(t("কী কী update এলো:","What's new:"),15,TEXT,true));
  // Serial-numbered Bangla changelog, decoded from the MSC1 block;
  // it is shown ONLY here, never anywhere else in the app.
  List<String> items=UpdateChecker.changelogItems(this);
  LinearLayout listBox=new LinearLayout(this);listBox.setOrientation(LinearLayout.VERTICAL);
  if(items.isEmpty())listBox.addView(tv(num(1)+t(". Bug fix ও উন্নতি",". Bug fixes and improvements"),14,TEXT));
  for(int i=0;i<items.size();i++){
   TextView item=tv(num(i+1)+". "+items.get(i),14,TEXT);
   item.setPadding(0,dp(2),0,dp(2));listBox.addView(item);}
  // Changelog scrolls in its own capped area so the side-by-side
  // Cancel / Update buttons are always visible below it.
  ScrollView listScroll=new ScrollView(this);listScroll.addView(listBox);
  listScroll.setLayoutParams(new LinearLayout.LayoutParams(-1,
   Math.min(dp(240),(int)(getResources().getDisplayMetrics().heightPixels*0.34f))));
  b.addView(listScroll);
  Dialog d=dialog(b);updateDialog=d;
  d.setOnDismissListener(x->{if(updateDialog==d)updateDialog=null;});
  LinearLayout r=row();
  Button cancel=ghostBtn(t("✕ Cancel","✕ Cancel"));
  LinearLayout.LayoutParams clp=new LinearLayout.LayoutParams(0,-2,1);
  clp.setMargins(0,dp(4),dp(5),dp(4));cancel.setLayoutParams(clp);
  cancel.setOnClickListener(v->d.dismiss());r.addView(cancel);
  Button up=accentBtn(t("⬆️ Update","⬆️ Update"));
  LinearLayout.LayoutParams ulp=new LinearLayout.LayoutParams(0,-2,1);
  ulp.setMargins(dp(5),dp(4),0,dp(4));up.setLayoutParams(ulp);
  up.setOnClickListener(v->{d.dismiss();downloadUpdate();});r.addView(up);
  b.addView(r);d.show();}
 void showUpdate(){String pending=UpdateChecker.pendingVersion(this);
  if(!pending.isEmpty()){updatePopupShown=false;maybeUpdatePopup(true);return;}
  toast(t("Update যাচাই হচ্ছে…","Checking for updates…"));
  UpdateChecker.check(this,true,(st,msg)->runOnUiThread(()->{
   if(!UpdateChecker.pendingVersion(this).isEmpty()){updatePopupShown=false;maybeUpdatePopup(true);}
   else toast(msg==null||msg.isEmpty()?t("আপনি সর্বশেষ version-এ আছেন ✅","You are on the latest version ✅"):msg);}));}
 void downloadUpdate(){LinearLayout b=new LinearLayout(this);b.setOrientation(LinearLayout.VERTICAL);
  b.addView(tv(t("⬇️ Update Download হচ্ছে…","⬇️ Downloading update…"),17,TEXT,true));
  ProgressBar pb=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
  pb.setMax(100);b.addView(pb);
  TextView pct=tv("0%",15,ACCENT,true);b.addView(pct);
  Dialog d=dialog(b);d.setCancelable(false);
  addBtn(b,t("✕ Cancel","✕ Cancel"),false,()->{UpdateChecker.cancelDownload();d.dismiss();});
  d.show();
  UpdateChecker.download(this,new UpdateChecker.DownloadCb(){
   public void onProgress(int percent){runOnUiThread(()->{
    if(percent>=0){pb.setProgress(percent);pct.setText(num(percent)+"%");}});}
   public void onDone(File apk,String error){runOnUiThread(()->{d.dismiss();
    if(apk!=null){if(!UpdateChecker.install(MainActivity.this,apk))
      toast(t("Install শুরু করা যায়নি — Settings থেকে অনুমতি দিন","Could not start install — allow in Settings"));}
    else toast(error==null?t("Download ব্যর্থ — আবার চেষ্টা করুন","Download failed — try again"):error);});}});}

 // ---------- backup ----------
 void backupMenu(){LinearLayout b=new LinearLayout(this);b.setOrientation(LinearLayout.VERTICAL);
  b.addView(tv(t("💾 Backup / Restore","💾 Backup / Restore"),18,TEXT,true));
  Dialog d=dialog(b);
  addBtn(b,t("⬆️ Backup Export","⬆️ Export Backup"),true,()->{d.dismiss();
   Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);
   i.setType("application/json");i.putExtra(Intent.EXTRA_TITLE,"MyGKMaster-backup.json");
   try{startActivityForResult(i,51);}catch(Exception e){toast("Export failed");}});
  addBtn(b,t("⬇️ Backup Restore","⬇️ Restore Backup"),false,()->{d.dismiss();
   Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);
   i.setType("*/*");try{startActivityForResult(i,52);}catch(Exception e){toast("Restore failed");}});
  addBtn(b,t("✕ বাতিল (Cancel)","✕ Cancel"),false,d::dismiss);d.show();}
 String backupJson(){try{JSONObject o=new JSONObject();
  for(Map.Entry<String,?> e:sp().getAll().entrySet()){
   if(e.getKey().startsWith("lock_"))continue;o.put(e.getKey(),e.getValue());}
  return o.toString(1);}catch(Exception e){return "{}";}}
 void restoreJson(String s){try{JSONObject o=new JSONObject(s);
  // validate: must look like our backup, known keys with sane types only
  String[] longKeys={"points","last_day","member_since"};
  String[] intKeys={"played","answered","correct_total","best","perfect","streak",
   "accent","quiz_timer_secs","quiz_cut_per","model_count","model_cut_per","model_total_secs"};
  String[] boolKeys={"bn","sound","vibrate","notifications","auto_update","intro_done"};
  int known=0;for(String k:longKeys)if(o.has(k))known++;
  for(String k:intKeys)if(o.has(k))known++;for(String k:boolKeys)if(o.has(k))known++;
  if(o.has("p_name")||o.has("cat_stats")||o.has("quiz_history"))known++;
  if(known==0)throw new Exception("not a backup");
  confirm(t("⬇️ Backup Restore করবেন?","⬇️ Restore this backup?"),
   t("বর্তমান Points, Profile ও Record backup-এর তথ্য দিয়ে বদলে যাবে।",
     "Current points, profile and records will be replaced by the backup."),
   ()->{try{SharedPreferences.Editor e=sp().edit();
    for(String k:longKeys)if(o.has(k))e.putLong(k,o.optLong(k,0));
    for(String k:intKeys)if(o.has(k))e.putInt(k,o.optInt(k,0));
    for(String k:boolKeys)if(o.has(k))e.putBoolean(k,o.optBoolean(k,true));
    Iterator<String> it=o.keys();
    while(it.hasNext()){String k=it.next();
     if(k.startsWith("lock_")||k.startsWith("pending_")
      ||k.startsWith("update_snooze")||k.equals("notified_version")
      ||k.equals("last_update_attempt")||k.equals("last_update_check")
      ||k.equals("next_update_alarm"))continue;
     boolean typed=false;
     for(String x:longKeys)if(x.equals(k))typed=true;
     for(String x:intKeys)if(x.equals(k))typed=true;
     for(String x:boolKeys)if(x.equals(k))typed=true;
     if(typed)continue;
     Object v=o.get(k);
     if(v instanceof String)e.putString(k,(String)v);
     else if(v instanceof Boolean)e.putBoolean(k,(Boolean)v);
     else if(v instanceof Number)e.putString(k,String.valueOf(v));}
    e.apply();toast(t("✅ Restore হয়েছে","✅ Restored"));show("home");
   }catch(Exception ex){toast(t("Backup file ঠিক নয়","Invalid backup file"));}});
 }catch(Exception e){toast(t("Backup file ঠিক নয়","Invalid backup file"));}}
 protected void onActivityResult(int req,int res,Intent data){super.onActivityResult(req,res,data);
  if(res!=RESULT_OK||data==null)return;
  try{if(req==41&&data.getData()!=null){Uri u=data.getData();
    try{getContentResolver().takePersistableUriPermission(u,
     Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}
    sp().edit().putString("p_photo",u.toString()).apply();show("profile");}
   else if(req==51&&data.getData()!=null){
    OutputStream o=getContentResolver().openOutputStream(data.getData());
    o.write(backupJson().getBytes(StandardCharsets.UTF_8));o.close();
    toast(t("✅ Backup হয়েছে","✅ Backup saved"));}
   else if(req==53&&data.getData()!=null&&pendingPdf!=null){
    OutputStream o=getContentResolver().openOutputStream(data.getData());
    o.write(pendingPdf);o.close();pendingPdf=null;
    toast(t("✅ PDF Note Download হয়েছে","✅ PDF notes downloaded"));}
   else if(req==52&&data.getData()!=null){
    restoreJson(readAll(getContentResolver().openInputStream(data.getData())));}
  }catch(Exception e){toast(t("কাজটা হয়নি — আবার চেষ্টা করুন","Failed — try again"));}}
}
