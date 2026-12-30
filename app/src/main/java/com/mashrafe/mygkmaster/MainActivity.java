package com.mashrafe.mygkmaster;
import android.app.*;import android.content.*;import android.graphics.*;import android.graphics.drawable.*;
import android.media.*;import android.net.Uri;import android.os.*;import android.provider.Settings;
import android.text.*;import android.view.*;import android.widget.*;
import org.json.*;import java.io.*;import java.net.*;import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;import java.text.SimpleDateFormat;import java.util.*;

public class MainActivity extends Activity{
 // ---------- palette ----------
 int BG,CARD,CARD2,TEXT,MUTED,ACCENT,ONACC,BORDER,GOOD,BAD;
 static final int[] ACCENTS={0xFFD4AF37,0xFF10B981,0xFF14B8A6,0xFF8B5CF6,0xFFEC4899,0xFF38BDF8};
 static final String[] ACCENT_NAMES={"Gold","Emerald","Teal","Purple","Pink","Sky"};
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
 static class Q{String catBn,catEn,qBn,qEn,exp;String[] bn,en;
  Q(JSONObject o)throws Exception{catBn=o.getString("catBn");catEn=o.optString("catEn",catBn);
   qBn=o.getString("qBn");qEn=o.optString("qEn",qBn);exp=o.optString("exp","");
   bn=arr(o.getJSONArray("bn"));en=o.has("en")?arr(o.getJSONArray("en")):bn;}
  static String[] arr(JSONArray a)throws Exception{String[] r=new String[a.length()];
   for(int i=0;i<a.length();i++)r[i]=a.getString(i);return r;}
  String cat(boolean b){return b?catBn:catEn;} String q(boolean b){return b?qBn:qEn;}
  String[] opts(boolean b){return b?bn:en;}}
 static final String[][] CATS={
  {"বাংলাদেশ","Bangladesh","🇧🇩"},{"বিশ্ব","World","🌍"},{"বিজ্ঞান","Science","🔬"},
  {"খেলা","Sports","⚽"},{"ইতিহাস","History","🏛️"},{"সাহিত্য","Literature","📚"},
  {"সাধারণ","General","🧠"},{"ইসলাম","Islam","🕌"},{"সাম্প্রতিক বাংলাদেশ","Recent Bangladesh","🔥"},
  {"সাম্প্রতিক বিশ্ব","Recent World","🌐"},{"প্রযুক্তি","Technology","💻"},
  {"কঠিন বিজ্ঞান","Hard Science","🧪"},{"বিশ্ব ভূগোল","World Geography","🗺️"},
  {"কঠিন সাহিত্য","Hard Literature","📖"},{"কঠিন সাধারণ","Hard General","🏆"}};
 List<Q> allQ=new ArrayList<>(); boolean bankLoaded=false; long lastBankFetch=0;
 void loadBank(){if(bankLoaded)return;bankLoaded=true;
  try{InputStream in=getAssets().open("quiz-bank.json");parseBank(readAll(in));}catch(Exception ignored){}
  try{File f=new File(getFilesDir(),"quiz_bank_cache.json");
   if(f.exists())parseBank(readAll(new FileInputStream(f)));}catch(Exception ignored){}}
 String readAll(InputStream in)throws Exception{ByteArrayOutputStream b=new ByteArrayOutputStream();
  byte[] buf=new byte[16384];int n;while((n=in.read(buf))>0)b.write(buf,0,n);in.close();
  return b.toString("UTF-8");}
 synchronized void parseBank(String s){try{JSONArray a=new JSONObject(s).getJSONArray("questions");
  Set<String> seen=new HashSet<>();for(Q q:allQ)seen.add(q.qBn.trim()+"|"+q.qEn.trim().toLowerCase(Locale.US));
  for(int i=0;i<a.length();i++){Q q=new Q(a.getJSONObject(i));
   if(q.bn.length<4)continue;
   if(seen.add(q.qBn.trim()+"|"+q.qEn.trim().toLowerCase(Locale.US)))allQ.add(q);}}catch(Exception ignored){}}
 void fetchBank(){long now=System.currentTimeMillis();if(now-lastBankFetch<4*60*1000L)return;lastBankFetch=now;
  new Thread(()->{try{HttpURLConnection c=(HttpURLConnection)new URL(
   "https://raw.githubusercontent.com/Mashrafe0274/MyGKMaster/main/quiz-bank.json").openConnection();
   c.setConnectTimeout(8000);c.setReadTimeout(12000);c.setRequestProperty("User-Agent","MyGKMaster");
   if(c.getResponseCode()!=200)return;String s=readAll(c.getInputStream());
   if(new JSONObject(s).getJSONArray("questions").length()==0)return;
   FileOutputStream o=new FileOutputStream(new File(getFilesDir(),"quiz_bank_cache.json"));
   o.write(s.getBytes(StandardCharsets.UTF_8));o.close();
   int before=allQ.size();parseBank(s);
   if(allQ.size()>before)runOnUiThread(()->{if(screen.equals("home")||screen.equals("cats"))show(screen);});
  }catch(Exception ignored){}}).start();}
 List<Q> catQ(String catBn){List<Q> r=new ArrayList<>();
  for(Q q:allQ)if(q.catBn.equals(catBn))r.add(q);return r;}

 // ---------- ui helpers ----------
 LinearLayout root,content;String screen="home";boolean unlocked=false;
 TextView tv(String s,float sp,int col,boolean bold){TextView v=new TextView(this);v.setText(s);
  v.setTextSize(sp);v.setTextColor(col);if(bold)v.setTypeface(Typeface.DEFAULT_BOLD);
  v.setLineSpacing(0,1.12f);return v;}
 TextView tv(String s,float sp,int col){return tv(s,sp,col,false);}
 GradientDrawable gd(int fill,int stroke,float rad){GradientDrawable g=new GradientDrawable();
  g.setColor(fill);g.setCornerRadius(dp(rad));if(stroke!=0)g.setStroke(dp(1),stroke);return g;}
 LinearLayout card(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);
  l.setBackground(gd(CARD,BORDER,16));l.setPadding(dp(14),dp(12),dp(14),dp(12));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
  lp.setMargins(dp(14),dp(6),dp(14),dp(6));l.setLayoutParams(lp);return l;}
 Button btn(String s,int fill,int fg){Button b=new Button(this);b.setText(s);b.setTextColor(fg);
  b.setTextSize(15);b.setTypeface(Typeface.DEFAULT_BOLD);b.setAllCaps(false);
  b.setBackground(gd(fill,fill==CARD?BORDER:0,14));b.setPadding(dp(14),dp(10),dp(14),dp(10));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
  lp.setMargins(dp(0),dp(5),dp(0),dp(5));b.setLayoutParams(lp);return b;}
 Button goldBtn(String s){return btn(s,ACCENT,ONACC);}
 Button ghostBtn(String s){return btn(s,CARD,TEXT);}
 void addBtn(LinearLayout p,String s,boolean gold,Runnable r){Button b=gold?goldBtn(s):ghostBtn(s);
  b.setOnClickListener(v->r.run());p.addView(b);}
 LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);
  l.setGravity(Gravity.CENTER_VERTICAL);return l;}
 void section(LinearLayout p,String s){TextView v=tv(s,17,TEXT,true);
  v.setPadding(dp(16),dp(14),dp(16),dp(4));p.addView(v);}
 EditText input(String hint,boolean password){EditText e=new EditText(this);e.setHint(hint);
  e.setTextColor(TEXT);e.setHintTextColor(MUTED);e.setTextSize(15);
  e.setBackground(gd(CARD2,BORDER,12));e.setPadding(dp(12),dp(10),dp(12),dp(10));
  if(password)e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
  lp.setMargins(0,dp(5),0,dp(5));e.setLayoutParams(lp);return e;}
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 Dialog dialog(View body){Dialog d=new Dialog(this);
  ScrollView sv=new ScrollView(this);LinearLayout box=new LinearLayout(this);
  box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(18),dp(16),dp(18),dp(16));
  box.setBackground(gd(CARD,ACCENT,20));box.addView(body);sv.addView(box);
  d.setContentView(sv);if(d.getWindow()!=null){d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
   d.getWindow().setLayout((int)(getResources().getDisplayMetrics().widthPixels*0.92),-2);}
  return d;}
 void confirm(String title,String msg,Runnable yes){LinearLayout b=new LinearLayout(this);
  b.setOrientation(LinearLayout.VERTICAL);b.addView(tv(title,18,TEXT,true));
  TextView m=tv(msg,15,MUTED);m.setPadding(0,dp(8),0,dp(6));b.addView(m);
  Dialog d=dialog(b);LinearLayout r=row();
  Button no=ghostBtn(t("বাতিল","Cancel"));no.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
  no.setOnClickListener(v->d.dismiss());r.addView(no);
  Button y=goldBtn(t("হ্যাঁ","Yes"));y.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
  y.setOnClickListener(v->{d.dismiss();yes.run();});r.addView(y);b.addView(r);d.show();}
 void info(String title,String msg){LinearLayout b=new LinearLayout(this);
  b.setOrientation(LinearLayout.VERTICAL);b.addView(tv(title,18,TEXT,true));
  TextView m=tv(msg,15,TEXT);m.setPadding(0,dp(8),0,dp(6));b.addView(m);
  Dialog d=dialog(b);addBtn(b,t("বন্ধ করুন","Close"),true,d::dismiss);d.show();}

 // ---------- lifecycle ----------
 Handler handler=new Handler(Looper.getMainLooper());
 Runnable bankTick=new Runnable(){public void run(){fetchBank();handler.postDelayed(this,5*60*1000L);}};
 protected void onCreate(Bundle s){super.onCreate(s);palette();loadBank();
  Prefs.ensureChannels(this);Prefs.scheduleAll(this);
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
    !=android.content.pm.PackageManager.PERMISSION_GRANTED)
   requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},7);
  buildScaffold();
  if(!sp().getBoolean("intro_done",false))showIntro(0);
  else if(hasLock()&&!unlocked)showLock();
  else show("home");}
 protected void onResume(){super.onResume();fetchBank();
  if(sp().getBoolean("intro_done",false)&&(!hasLock()||unlocked)){
   UpdateChecker.check(this,false,(st,msg)->runOnUiThread(this::maybeUpdatePopup));}
  handler.removeCallbacks(bankTick);handler.postDelayed(bankTick,5*60*1000L);}
 protected void onPause(){super.onPause();handler.removeCallbacks(bankTick);saveQuizState();}
 public void onBackPressed(){if(screen.equals("quiz")){saveQuizState();show("cats");}
  else if(!screen.equals("home"))show("home");else super.onBackPressed();}

 void buildScaffold(){palette();root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
  root.setBackgroundColor(BG);
  LinearLayout top=row();top.setPadding(dp(14),dp(10),dp(14),dp(6));
  Views.Logo logo=new Views.Logo(this,ACCENT);logo.setLayoutParams(new LinearLayout.LayoutParams(dp(42),dp(42)));
  top.addView(logo);
  LinearLayout tt=new LinearLayout(this);tt.setOrientation(LinearLayout.VERTICAL);
  tt.setPadding(dp(10),0,0,0);tt.addView(tv("My GK Master",19,TEXT,true));
  tt.addView(tv(t("জ্ঞান বাড়ান, Master হোন","Grow knowledge, be a Master"),12,MUTED));
  top.addView(tt,new LinearLayout.LayoutParams(0,-2,1));
  TextView pts=tv("⭐ "+num(points()),15,ACCENT,true);pts.setBackground(gd(CARD,BORDER,20));
  pts.setPadding(dp(12),dp(6),dp(12),dp(6));top.addView(pts);
  root.addView(top);
  ScrollView sv=new ScrollView(this);content=new LinearLayout(this);
  content.setOrientation(LinearLayout.VERTICAL);content.setPadding(0,dp(4),0,dp(16));
  sv.addView(content);root.addView(sv,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout nav=row();nav.setBackground(gd(CARD,BORDER,0));nav.setPadding(dp(6),dp(6),dp(6),dp(8));
  String[][] items={{"home","🏠",t("হোম","Home")},{"cats","🧠",t("ক্যাটাগরি","Categories")},
   {"stats","📊",t("পরিসংখ্যান","Stats")},{"profile","👤",t("প্রোফাইল","Profile")},
   {"settings","⚙️",t("সেটিংস","Settings")}};
  for(String[] it:items){LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.VERTICAL);
   c.setGravity(Gravity.CENTER);c.setPadding(dp(2),dp(4),dp(2),dp(4));
   boolean sel=screen.equals(it[0])||(it[0].equals("cats")&&screen.equals("quiz"));
   if(sel)c.setBackground(gd(ACCENT,0,14));
   TextView ic=tv(it[1],18,sel?ONACC:TEXT);ic.setGravity(Gravity.CENTER);c.addView(ic);
   TextView lb=tv(it[2],11,sel?ONACC:MUTED,true);lb.setGravity(Gravity.CENTER);c.addView(lb);
   c.setOnClickListener(v->show(it[0]));
   nav.addView(c,new LinearLayout.LayoutParams(0,-2,1));}
  root.addView(nav);setContentView(root);}
 void show(String s){screen=s;buildScaffold();content.removeAllViews();
  switch(s){case "cats":screenCats();break;case "stats":screenStats();break;
   case "profile":screenProfile();break;case "settings":screenSettings();break;
   case "quiz":break;default:screenHome();}}
 long points(){return sp().getLong("points",0);}
 int level(){return (int)(points()/500)+1;}

 // ---------- home ----------
 void statCard(LinearLayout r,String icon,String label,String val){
  LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.VERTICAL);
  c.setGravity(Gravity.CENTER);c.setBackground(gd(CARD,BORDER,16));c.setPadding(dp(6),dp(10),dp(6),dp(10));
  c.addView(tv(icon,20,TEXT));TextView v=tv(val,17,ACCENT,true);v.setGravity(Gravity.CENTER);c.addView(v);
  TextView l=tv(label,12,MUTED);l.setGravity(Gravity.CENTER);c.addView(l);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
  lp.setMargins(dp(5),dp(4),dp(5),dp(4));r.addView(c,lp);}
 void screenHome(){String name=sp().getString("p_name","");
  TextView g=tv(name.isEmpty()?t("স্বাগতম! 👋","Welcome! 👋"):t("স্বাগতম, ","Welcome, ")+name+" 👋",20,TEXT,true);
  g.setPadding(dp(16),dp(8),dp(16),dp(2));content.addView(g);
  LinearLayout r=row();r.setPadding(dp(10),0,dp(10),0);
  statCard(r,"⭐",t("Points","Points"),num(points()));
  statCard(r,"🎚️",t("Level","Level"),num(level()));
  statCard(r,"🔥",t("Streak (দিন)","Streak (days)"),num(sp().getInt("streak",0)));
  content.addView(r);
  LinearLayout daily=card();
  daily.addView(tv(t("📅 আজকের Quiz","📅 Today's Quiz"),18,ACCENT,true));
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
  content.addView(info);}
 void catGrid(LinearLayout p){LinearLayout r=null;
  for(int i=0;i<CATS.length;i++){if(i%2==0){r=row();r.setPadding(dp(10),0,dp(10),0);p.addView(r);}
   String[] c=CATS[i];LinearLayout cell=new LinearLayout(this);
   cell.setOrientation(LinearLayout.VERTICAL);cell.setBackground(gd(CARD,BORDER,16));
   cell.setPadding(dp(12),dp(10),dp(12),dp(10));
   cell.addView(tv(c[2],22,TEXT));
   cell.addView(tv(bn()?c[0]:c[1],15,TEXT,true));
   cell.addView(tv(num(catQ(c[0]).size())+t("টি প্রশ্ন"," questions"),12,MUTED));
   cell.setOnClickListener(v->quizSetup(c));
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
   lp.setMargins(dp(5),dp(5),dp(5),dp(5));r.addView(cell,lp);}
  if(CATS.length%2==1&&r!=null){View sp2=new View(this);
   r.addView(sp2,new LinearLayout.LayoutParams(0,1,1));}}
 void screenCats(){section(content,t("🧠 সব ক্যাটাগরি","🧠 All Categories"));catGrid(content);}

 // ---------- quiz ----------
 List<Q> quizQs=new ArrayList<>();int qIdx=0,qScore=0,qCorrect=0,hintsLeft=3,fiftyLeft=2;
 String quizCat="";List<String> review=new ArrayList<>();boolean answered=false;
 int timeLeft=30;Runnable timerRun;List<Button> optBtns=new ArrayList<>();int correctPos=0;
 TextView timerTv,feedbackTv;boolean quizActive=false;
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
  LinearLayout b=new LinearLayout(this);b.setOrientation(LinearLayout.VERTICAL);
  b.addView(tv(c[2]+" "+(bn()?c[0]:c[1]),18,TEXT,true));
  b.addView(tv(num(catQ(c[0]).size())+t("টি প্রশ্ন আছে। কয়টি প্রশ্ন খেলবেন?"," questions. How many to play?"),14,MUTED));
  Dialog d=dialog(b);
  LinearLayout r=row();
  for(int n:new int[]{5,10,15,20,30}){Button bt=ghostBtn(num(n));
   bt.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
   bt.setOnClickListener(v->{d.dismiss();startQuiz(c[0],n);});r.addView(bt);}
  b.addView(r);
  b.addView(tv(t("💡 Hint প্রতি Quiz-এ ৩টি, 50/50 ২টি — সবার জন্য একই। প্রতি প্রশ্নে ৩০ সেকেন্ড।",
   "💡 3 hints and 2 fifty-fifty per quiz — same for everyone. 30 seconds per question."),13,MUTED));
  addBtn(b,t("✕ বাতিল (Cancel)","✕ Cancel"),false,d::dismiss);d.show();}
 void startDaily(){List<Q> pool=new ArrayList<>(allQ);
  long seed=System.currentTimeMillis()/86400000L;
  Collections.shuffle(pool,new Random(seed));
  beginQuiz(t("আজকের Quiz","Today's Quiz"),pool.subList(0,Math.min(10,pool.size())));}
 void startQuiz(String catBn,int n){List<Q> pool=catQ(catBn);
  Collections.shuffle(pool);beginQuiz(catBn,pool.subList(0,Math.min(n,pool.size())));}
 void beginQuiz(String cat,List<Q> qs){quizCat=cat;quizQs=new ArrayList<>(qs);
  qIdx=0;qScore=0;qCorrect=0;hintsLeft=3;fiftyLeft=2;review.clear();quizActive=true;
  screen="quiz";buildScaffold();showQuestion();}
 void showQuestion(){content.removeAllViews();answered=false;optBtns.clear();
  if(qIdx>=quizQs.size()){finishQuiz();return;}
  Q q=quizQs.get(qIdx);
  LinearLayout head=card();
  head.addView(tv(quizCat+" • "+t("প্রশ্ন ","Question ")+num(qIdx+1)+"/"+num(quizQs.size())+
   " • ⭐ "+num(qScore),14,ACCENT,true));
  timerTv=tv("⏱️ "+num(30),15,TEXT,true);head.addView(timerTv);
  content.addView(head);
  LinearLayout qc=card();qc.addView(tv(q.q(bn()),19,TEXT,true));content.addView(qc);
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
  Button hint=ghostBtn("💡 Hint ("+num(hintsLeft)+")");
  hint.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
  hint.setOnClickListener(v->useHint(hint));r.addView(hint);
  Button ff=ghostBtn("50/50 ("+num(fiftyLeft)+")");
  ff.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
  ff.setOnClickListener(v->useFifty(ff));r.addView(ff);
  content.addView(r);
  startTimer();}
 void startTimer(){stopTimer();timeLeft=30;
  timerRun=new Runnable(){public void run(){if(answered||!quizActive)return;
   timeLeft--;if(timerTv!=null)timerTv.setText("⏱️ "+num(Math.max(0,timeLeft)));
   if(timeLeft<=0){answer(-1);return;}handler.postDelayed(this,1000);}};
  handler.postDelayed(timerRun,1000);}
 void stopTimer(){if(timerRun!=null)handler.removeCallbacks(timerRun);}
 void useHint(Button b){if(answered)return;
  if(hintsLeft<=0){toast(t("Hint শেষ","No hints left"));return;}
  hintsLeft--;b.setText("💡 Hint ("+num(hintsLeft)+")");
  Q q=quizQs.get(qIdx);String ans=q.opts(bn())[0];
  String first=ans.isEmpty()?"":ans.substring(0,Math.min(1,ans.length()));
  feedbackTv.setText(t("💡 সঠিক উত্তরের প্রথম অক্ষর: ","💡 First letter of correct answer: ")+first+
   " • "+q.cat(bn()));sound(880,80);}
 void useFifty(Button b){if(answered)return;
  if(fiftyLeft<=0){toast(t("50/50 শেষ","No fifty-fifty left"));return;}
  fiftyLeft--;b.setText("50/50 ("+num(fiftyLeft)+")");
  List<Integer> wrong=new ArrayList<>();
  for(int i=0;i<4;i++)if(i!=correctPos&&optBtns.get(i).isEnabled())wrong.add(i);
  Collections.shuffle(wrong);
  for(int i=0;i<Math.min(2,wrong.size());i++){Button wb=optBtns.get(wrong.get(i));
   wb.setEnabled(false);wb.setAlpha(0.35f);}sound(660,80);}
 void answer(int pos){if(answered)return;answered=true;stopTimer();
  Q q=quizQs.get(qIdx);boolean ok=pos==correctPos;
  for(int i=0;i<4;i++){Button b=optBtns.get(i);b.setEnabled(false);
   if(i==correctPos)b.setBackground(gd(GOOD,0,14));
   else if(i==pos)b.setBackground(gd(BAD,0,14));}
  int gained=0;
  if(ok){gained=10+Math.max(0,timeLeft/3);qScore+=gained;qCorrect++;}
  String correct=q.opts(bn())[0];
  feedbackTv.setText((ok?t("✅ সঠিক! +","✅ Correct! +")+num(gained)
    :pos<0?t("⏰ সময় শেষ! সঠিক উত্তর: ","⏰ Time up! Correct answer: ")+correct
    :t("❌ ভুল। সঠিক উত্তর: ","❌ Wrong. Correct answer: ")+correct)
   +(q.exp.isEmpty()?"":"\n"+q.exp));
  review.add((ok?"✅ ":"❌ ")+q.q(bn())+"\n"+t("সঠিক উত্তর: ","Correct answer: ")+correct);
  sound(ok?1046:220,ok?160:220);
  if(sp().getBoolean("vibrate",true))try{((Vibrator)getSystemService(VIBRATOR_SERVICE))
   .vibrate(ok?40:120);}catch(Exception ignored){}
  Button next=goldBtn(qIdx+1>=quizQs.size()?t("🏁 Result দেখুন","🏁 See Result"):t("▶ পরের প্রশ্ন","▶ Next Question"));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
  lp.setMargins(dp(14),dp(8),dp(14),dp(8));next.setLayoutParams(lp);
  next.setOnClickListener(v->{qIdx++;saveQuizState();showQuestion();});
  content.addView(next);saveQuizState();}
 void finishQuiz(){quizActive=false;sp().edit().remove("saved_quiz").apply();
  long today=System.currentTimeMillis()/86400000L;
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
   JSONObject one=cs.optJSONObject(quizCat);if(one==null)one=new JSONObject();
   one.put("played",one.optInt("played")+1);
   one.put("correct",one.optInt("correct")+qCorrect);
   one.put("answered",one.optInt("answered")+quizQs.size());
   one.put("best",Math.max(one.optInt("best"),qScore));
   cs.put(quizCat,one);e.putString("cat_stats",cs.toString());}catch(Exception ignored){}
  e.apply();sound(1318,300);
  buildScaffold();content.removeAllViews();
  LinearLayout c=card();c.setGravity(Gravity.CENTER_HORIZONTAL);
  TextView big=tv("🏆",44,TEXT);big.setGravity(Gravity.CENTER);c.addView(big);
  TextView sc=tv(num(qCorrect)+"/"+num(quizQs.size())+t(" সঠিক"," correct"),24,ACCENT,true);
  sc.setGravity(Gravity.CENTER);c.addView(sc);
  TextView pt=tv("⭐ +"+num(qScore)+" Points • Level "+num(level()),16,TEXT,true);
  pt.setGravity(Gravity.CENTER);c.addView(pt);content.addView(c);
  section(content,t("📝 Review","📝 Review"));
  for(String r:review){LinearLayout rc=card();rc.addView(tv(r,14,TEXT));content.addView(rc);}
  LinearLayout bc=card();
  addBtn(bc,t("🏠 হোমে যান","🏠 Go Home"),true,()->show("home"));
  content.addView(bc);}
 void saveQuizState(){if(!quizActive||quizQs.isEmpty()||qIdx>=quizQs.size())return;
  try{JSONObject o=new JSONObject();o.put("cat",quizCat);o.put("idx",qIdx);
   o.put("score",qScore);o.put("correct",qCorrect);o.put("hints",hintsLeft);o.put("fifty",fiftyLeft);
   JSONArray qs=new JSONArray();for(Q q:quizQs)qs.put(q.qBn);
   o.put("qs",qs);JSONArray rv=new JSONArray();for(String r:review)rv.put(r);o.put("review",rv);
   sp().edit().putString("saved_quiz",o.toString()).apply();}catch(Exception ignored){}}
 void resumeSaved(){try{JSONObject o=new JSONObject(sp().getString("saved_quiz","{}"));
  JSONArray qs=o.getJSONArray("qs");List<Q> list=new ArrayList<>();
  Map<String,Q> byBn=new HashMap<>();for(Q q:allQ)byBn.put(q.qBn,q);
  for(int i=0;i<qs.length();i++){Q q=byBn.get(qs.getString(i));if(q!=null)list.add(q);}
  if(list.isEmpty()){sp().edit().remove("saved_quiz").apply();show("home");return;}
  quizCat=o.optString("cat","");quizQs=list;qIdx=Math.min(o.optInt("idx"),list.size()-1);
  qScore=o.optInt("score");qCorrect=o.optInt("correct");
  hintsLeft=o.optInt("hints",3);fiftyLeft=o.optInt("fifty",2);review.clear();
  JSONArray rv=o.optJSONArray("review");
  if(rv!=null)for(int i=0;i<rv.length();i++)review.add(rv.getString(i));
  quizActive=true;screen="quiz";buildScaffold();showQuestion();
 }catch(Exception e){show("home");}}
 void sound(int freq,int ms){if(!sp().getBoolean("sound",true)||!quizActive)return;
  new Thread(()->{try{int rate=44100;int n=rate*ms/1000;short[] buf=new short[n];
   for(int i=0;i<n;i++)buf[i]=(short)(Math.sin(2*Math.PI*freq*i/rate)*12000*(1.0-i/(double)n));
   AudioTrack at=new AudioTrack(AudioManager.STREAM_MUSIC,rate,
    AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT,n*2,AudioTrack.MODE_STATIC);
   at.write(buf,0,n);at.play();Thread.sleep(ms+60);at.release();}catch(Exception ignored){}}).start();}

 // ---------- stats & achievements ----------
 void screenStats(){section(content,t("📊 পরিসংখ্যান","📊 Statistics"));
  int played=sp().getInt("played",0),ans=sp().getInt("answered",0),cor=sp().getInt("correct_total",0);
  LinearLayout r=row();r.setPadding(dp(10),0,dp(10),0);
  statCard(r,"🎮",t("Quiz খেলা","Quizzes"),num(played));
  statCard(r,"✅",t("সঠিক %","Accuracy %"),num(ans==0?0:cor*100/ans));
  statCard(r,"🏆",t("সেরা Score","Best Score"),num(sp().getInt("best",0)));
  content.addView(r);
  section(content,t("📈 Category অনুযায়ী সেরা Score","📈 Best Score by Category"));
  List<String> labels=new ArrayList<>();List<Integer> vals=new ArrayList<>();
  try{JSONObject cs=new JSONObject(sp().getString("cat_stats","{}"));
   for(String[] c:CATS){labels.add((bn()?c[0]:c[1]));
    JSONObject one=cs.optJSONObject(c[0]);vals.add(one==null?0:one.optInt("best"));}
  }catch(Exception ignored){}
  LinearLayout gc=card();
  gc.addView(new Views.Bars(this,labels,vals,ACCENT,TEXT,MUTED,bn()));
  content.addView(gc);
  section(content,t("🏅 Achievements","🏅 Achievements"));
  achRow(t("🎮 Quiz খেলা","🎮 Quizzes Played"),played,new int[]{1,5,10,25,50,100,250});
  achRow(t("✅ সঠিক উত্তর","✅ Correct Answers"),cor,new int[]{10,50,100,250,500,1000,2500});
  achRow("⭐ Points",(int)Math.min(Integer.MAX_VALUE,points()),
   new int[]{100,500,1000,5000,10000,50000,100000});
  achRow(t("🔥 Streak (দিন)","🔥 Streak (days)"),sp().getInt("streak",0),
   new int[]{2,3,7,14,30,90,365});
  achRow(t("💯 Perfect Quiz","💯 Perfect Quizzes"),sp().getInt("perfect",0),
   new int[]{1,3,5,10,25,50,100});}
 void achRow(String title,int value,int[] thresholds){
  TextView h=tv(title+" • "+num(value),15,TEXT,true);
  h.setPadding(dp(16),dp(10),dp(16),dp(2));content.addView(h);
  HorizontalScrollView hs=new HorizontalScrollView(this);hs.setHorizontalScrollBarEnabled(false);
  LinearLayout r=row();r.setPadding(dp(12),dp(4),dp(12),dp(8));
  for(int th:thresholds){boolean got=value>=th;
   LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.VERTICAL);
   c.setGravity(Gravity.CENTER);c.setBackground(gd(got?ACCENT:CARD,got?0:BORDER,16));
   c.setPadding(dp(14),dp(10),dp(14),dp(10));
   TextView ic=tv(got?"🏅":"🔒",22,got?ONACC:MUTED);ic.setGravity(Gravity.CENTER);c.addView(ic);
   TextView v=tv(num(th),15,got?ONACC:TEXT,true);v.setGravity(Gravity.CENTER);c.addView(v);
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(84),-2);
   lp.setMargins(dp(4),0,dp(4),0);r.addView(c,lp);}
  hs.addView(r);content.addView(hs);}

 // ---------- profile ----------
 boolean cardFlipped=false;
 Bitmap profileBitmap(){String uri=sp().getString("p_photo","");
  if(uri.isEmpty())return null;
  try{InputStream in=getContentResolver().openInputStream(Uri.parse(uri));
   Bitmap b=BitmapFactory.decodeStream(in);if(in!=null)in.close();return b;}
  catch(Exception e){return null;}}
 void screenProfile(){section(content,t("👤 প্রোফাইল","👤 Profile"));
  LinearLayout c=card();c.setGravity(Gravity.CENTER_HORIZONTAL);
  Bitmap bmp=profileBitmap();
  ImageView iv=new ImageView(this);iv.setLayoutParams(new LinearLayout.LayoutParams(dp(96),dp(96)));
  if(bmp!=null){iv.setImageBitmap(bmp);iv.setScaleType(ImageView.ScaleType.CENTER_CROP);}
  else iv.setImageResource(android.R.drawable.sym_def_app_icon);
  iv.setBackground(gd(CARD2,ACCENT,48));iv.setClipToOutline(true);
  iv.setOnClickListener(v->pickPhoto());c.addView(iv);
  String name=sp().getString("p_name",""),user=sp().getString("p_user",""),bio=sp().getString("p_bio","");
  if(!name.isEmpty()){TextView n=tv(name,20,TEXT,true);n.setGravity(Gravity.CENTER);c.addView(n);}
  if(!user.isEmpty()){TextView u=tv("@"+user,14,ACCENT,true);u.setGravity(Gravity.CENTER);c.addView(u);}
  if(!bio.isEmpty()){TextView b=tv(bio,14,MUTED);b.setGravity(Gravity.CENTER);c.addView(b);}
  if(name.isEmpty()&&user.isEmpty()&&bio.isEmpty())
   c.addView(tv(t("Profile এখনো খালি — Edit করে নিজের তথ্য দিন।","Profile is empty — tap Edit to add your info."),14,MUTED));
  addBtn(c,t("✏️ Edit Profile","✏️ Edit Profile"),false,this::editProfile);
  content.addView(c);
  memberCard();}
 void memberCard(){LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.VERTICAL);
  GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
   new int[]{0xFF0B4229,0xFF032116,0xFF3A2A05});
  g.setCornerRadius(dp(20));g.setStroke(dp(2),0xFFD4AF37);c.setBackground(g);
  c.setPadding(dp(18),dp(16),dp(18),dp(16));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
  lp.setMargins(dp(14),dp(8),dp(14),dp(8));c.setLayoutParams(lp);
  c.setOnClickListener(v->{cardFlipped=!cardFlipped;
   c.animate().rotationY(90).setDuration(160).withEndAction(()->{
    show("profile");}).start();});
  if(!cardFlipped){
   c.addView(tv("👑 MEMBER CARD",15,0xFFD4AF37,true));
   String name=sp().getString("p_name","");
   c.addView(tv(name.isEmpty()?"My GK Master":name,22,0xFFFFF8E7,true));
   String user=sp().getString("p_user","");
   if(!user.isEmpty())c.addView(tv("@"+user,14,0xFFC9BFA3));
   c.addView(tv("⭐ "+num(points())+" Points • Level "+num(level())+" • 🔥 "+num(sp().getInt("streak",0)),14,0xFFFFF8E7,true));
   c.addView(tv(t("Tap করলে উল্টে যাবে","Tap to flip"),12,0xFFC9BFA3));
  }else{
   c.addView(tv(t("📊 আমার Record","📊 My Record"),15,0xFFD4AF37,true));
   int ans=sp().getInt("answered",0),cor=sp().getInt("correct_total",0);
   c.addView(tv(t("Quiz খেলা: ","Quizzes: ")+num(sp().getInt("played",0))+
    t(" • সঠিক: "," • Accuracy: ")+num(ans==0?0:cor*100/ans)+"%",15,0xFFFFF8E7));
   c.addView(tv(t("সেরা Score: ","Best Score: ")+num(sp().getInt("best",0))+
    t(" • Perfect: "," • Perfect: ")+num(sp().getInt("perfect",0)),15,0xFFFFF8E7));
   c.addView(tv("My GK Master • v"+UpdateChecker.currentVersion(this),12,0xFFC9BFA3));
  }
  content.addView(c);}
 void pickPhoto(){Intent i=new Intent(Intent.ACTION_GET_CONTENT);
  i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);
  try{startActivityForResult(Intent.createChooser(i,t("ছবি বেছে নিন","Choose photo")),41);}
  catch(Exception e){toast(t("Gallery খোলা যায়নি","Could not open gallery"));}}
 void editProfile(){LinearLayout b=new LinearLayout(this);b.setOrientation(LinearLayout.VERTICAL);
  b.addView(tv(t("✏️ Edit Profile","✏️ Edit Profile"),18,TEXT,true));
  EditText name=input(t("নাম","Name"),false);name.setText(sp().getString("p_name",""));
  EditText user=input("Username",false);user.setText(sp().getString("p_user",""));
  EditText bio=input("Bio",false);bio.setText(sp().getString("p_bio",""));
  b.addView(name);b.addView(user);b.addView(bio);
  Dialog d=dialog(b);
  addBtn(b,t("🖼️ Gallery থেকে ছবি","🖼️ Photo from Gallery"),false,()->{d.dismiss();pickPhoto();});
  addBtn(b,t("💾 Save","💾 Save"),true,()->{sp().edit()
   .putString("p_name",name.getText().toString().trim())
   .putString("p_user",user.getText().toString().trim().replace("@",""))
   .putString("p_bio",bio.getText().toString().trim()).apply();
   d.dismiss();buildScaffold();show("profile");});
  addBtn(b,t("✕ বাতিল (Cancel)","✕ Cancel"),false,d::dismiss);d.show();}

 // ---------- settings ----------
 void menuRow(LinearLayout p,String icon,String label,String sub,Runnable r){
  LinearLayout row=row();row.setPadding(dp(4),dp(10),dp(4),dp(10));
  row.addView(tv(icon,20,TEXT));
  LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.VERTICAL);
  c.setPadding(dp(12),0,0,0);c.addView(tv(label,16,TEXT,true));
  if(sub!=null&&!sub.isEmpty())c.addView(tv(sub,13,MUTED));
  row.addView(c,new LinearLayout.LayoutParams(0,-2,1));
  row.addView(tv("›",20,MUTED));row.setOnClickListener(v->r.run());p.addView(row);}
 void toggleRow(LinearLayout p,String icon,String label,String key,boolean def){
  LinearLayout row=row();row.setPadding(dp(4),dp(10),dp(4),dp(10));
  row.addView(tv(icon,20,TEXT));
  TextView l=tv(label,16,TEXT,true);l.setPadding(dp(12),0,0,0);
  row.addView(l,new LinearLayout.LayoutParams(0,-2,1));
  Switch sw=new Switch(this);sw.setChecked(sp().getBoolean(key,def));
  sw.setOnCheckedChangeListener((v,chk)->{sp().edit().putBoolean(key,chk).apply();
   if(key.equals("auto_update"))Prefs.scheduleAll(this);});
  row.addView(sw);p.addView(row);}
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
   t("আপনার সব তথ্য (Profile, Points, Record) শুধু এই ফোনেই থাকে। App শুধু GitHub থেকে নতুন প্রশ্ন (quiz-bank.json) ও App Update যাচাই করে — কোনো ব্যক্তিগত তথ্য পাঠানো হয় না।",
     "All your data (profile, points, records) stays on this phone. The app only checks GitHub for new questions (quiz-bank.json) and app updates — no personal data is sent.")));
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
  String[] f={t("🧠 ১৫টি Category, সব প্রশ্ন সবার জন্য free","🧠 15 categories, all questions free for everyone"),
   t("📅 আজকের Quiz প্রতিদিন","📅 Daily Today's Quiz"),
   t("⏱️ Timer, 💡 Hint (প্রতি Quiz ৩টি), 50/50 (২টি)","⏱️ Timer, 💡 3 hints & 2 fifty-fifty per quiz"),
   t("✅ উত্তরেই সঠিক/ভুল ও সঠিক উত্তর","✅ Instant right/wrong with correct answer"),
   t("⭐ Points, Level, 🔥 Streak, 🏅 Achievements","⭐ Points, Level, 🔥 Streak, 🏅 Achievements"),
   t("📊 Statistics ও proper Graph","📊 Statistics with proper graph"),
   t("⏸ মাঝপথে ছাড়লে Continue / New Game","⏸ Continue / New Game if left mid-quiz"),
   t("👑 Member Card (flip হয়)","👑 Member Card (flips)"),
   t("🔥 সাম্প্রতিক GK সঙ্গে সঙ্গে যোগ, প্রশ্ন batch অনুযায়ী বাড়ে","🔥 Current GK added immediately, questions grow in batches"),
   t("⬆️ Update popup + notification, app-এর ভেতরে download/install","⬆️ Update popup + notification, in-app download/install"),
   t("🔐 Password/PIN/No lock, 💾 Backup/Restore","🔐 Password/PIN/No lock, 💾 Backup/Restore"),
   t("🌐 বাংলা/English, 🎨 Dark/Mid/Light/System Theme","🌐 Bangla/English, 🎨 Dark/Mid/Light/System themes")};
  for(String x:f)s.append(x).append("\n\n");
  info(t("🌟 সব Feature","🌟 All Features"),s.toString().trim());}
 void devInfo(){LinearLayout b=new LinearLayout(this);b.setOrientation(LinearLayout.VERTICAL);
  b.setGravity(Gravity.CENTER_HORIZONTAL);
  ImageView iv=new ImageView(this);iv.setLayoutParams(new LinearLayout.LayoutParams(dp(110),dp(110)));
  try{iv.setImageResource(R.drawable.dev_photo);}catch(Exception ignored){}
  iv.setScaleType(ImageView.ScaleType.CENTER_CROP);b.addView(iv);
  TextView a=tv("DESIGNED & DEVELOPED BY",12,MUTED,true);a.setGravity(Gravity.CENTER);b.addView(a);
  TextView n=tv("Md. Mashrafe Fardoush",20,TEXT,true);n.setGravity(Gravity.CENTER);b.addView(n);
  TextView v=tv("My GK Master v"+UpdateChecker.currentVersion(this)+
   "\nBuild 1 • Platform Android\n© 2026",14,MUTED);v.setGravity(Gravity.CENTER);b.addView(v);
  Dialog d=dialog(b);addBtn(b,t("বন্ধ করুন","Close"),true,d::dismiss);d.show();}
 void bugReport(){String body=t("আসসালামু আলাইকুম,\n\nBug-টা কী: \nকোন screen-এ: \n\n---\nApp: My GK Master v",
   "Assalamu alaikum,\n\nBug: \nScreen: \n\n---\nApp: My GK Master v")+UpdateChecker.currentVersion(this);
  Intent i=new Intent(Intent.ACTION_SENDTO,Uri.parse("mailto:whyitworks.science@gmail.com"));
  i.putExtra(Intent.EXTRA_SUBJECT,"My GK Master Bug Report v"+UpdateChecker.currentVersion(this));
  i.putExtra(Intent.EXTRA_TEXT,body);
  try{startActivity(i);}catch(Exception e){toast(t("Email app পাওয়া যায়নি","No email app found"));}}

 // ---------- lock ----------
 boolean hasLock(){return !sp().getString("lock_hash","").isEmpty();}
 String hash(String salt,String pw){try{MessageDigest md=MessageDigest.getInstance("SHA-256");
  byte[] h=md.digest((salt+pw).getBytes(StandardCharsets.UTF_8));
  StringBuilder s=new StringBuilder();for(byte x:h)s.append(String.format("%02x",x));
  return s.toString();}catch(Exception e){return "";}}
 void showLock(){content.removeAllViews();screen="lock";
  LinearLayout c=card();c.setGravity(Gravity.CENTER_HORIZONTAL);
  c.addView(tv("🔐",40,TEXT));
  c.addView(tv(t("Password / PIN দিন","Enter Password / PIN"),18,TEXT,true));
  EditText pw=input(t("Password / PIN","Password / PIN"),true);c.addView(pw);
  addBtn(c,t("🔓 খুলুন","🔓 Unlock"),true,()->{
   if(hash(sp().getString("lock_salt",""),pw.getText().toString())
     .equals(sp().getString("lock_hash",""))){unlocked=true;show("home");}
   else toast(t("ভুল Password/PIN","Wrong password/PIN"));});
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
   if(hasLock()&&!hash(sp().getString("lock_salt",""),cur.getText().toString())
     .equals(sp().getString("lock_hash",""))){toast(t("বর্তমানটা ভুল","Current is wrong"));return;}
   String p=nw.getText().toString();
   if(p.length()<4){toast(t("কমপক্ষে ৪ অক্ষর দিন","At least 4 characters"));return;}
   if(!p.equals(cf.getText().toString())){toast(t("দুটো মিলছে না","They do not match"));return;}
   String salt=String.valueOf(System.nanoTime());
   sp().edit().putString("lock_salt",salt).putString("lock_hash",hash(salt,p)).apply();
   unlocked=true;d.dismiss();toast(t("✅ Password চালু হয়েছে","✅ Password set"));show("settings");});
  if(hasLock())addBtn(b,t("🔓 No lock (Password বাদ)","🔓 No lock (remove password)"),false,()->{
   if(!hash(sp().getString("lock_salt",""),cur.getText().toString())
     .equals(sp().getString("lock_hash",""))){toast(t("বর্তমানটা ভুল","Current is wrong"));return;}
   sp().edit().remove("lock_hash").remove("lock_salt").apply();
   d.dismiss();toast(t("✅ No lock চালু","✅ No lock on"));show("settings");});
  addBtn(b,t("✕ বাতিল (Cancel)","✕ Cancel"),false,d::dismiss);d.show();}

 // ---------- intro ----------
 void showIntro(int page){screen="intro";buildScaffold();content.removeAllViews();
  String[][] pages={
   {"🧠",t("My GK Master-এ স্বাগতম!","Welcome to My GK Master!"),
    t("বাংলাদেশ, বিশ্ব, বিজ্ঞান, খেলা, ইসলামসহ ১৫টি category-তে Quiz খেলুন।",
      "Play quizzes in 15 categories — Bangladesh, World, Science, Sports, Islam and more.")},
   {"🔥",t("সাম্প্রতিক GK সঙ্গে সঙ্গে","Current GK immediately"),
    t("নতুন ঘটনা ঘটলেই প্রশ্ন যোগ হয়। প্রতি category-তে minimum ২,০০০ সঠিক প্রশ্নের লক্ষ্যে batch অনুযায়ী বাড়ছে।",
      "New events become questions right away. Growing in batches toward minimum 2,000 correct per category.")},
   {"🏆",t("Points, Level, Member Card","Points, Level, Member Card"),
    t("সঠিক উত্তরে Points, Level বাড়ান, Streak ধরে রাখুন, Achievements জিতুন — সব feature সবার জন্য free।",
      "Earn points, level up, keep your streak, win achievements — every feature free for everyone.")}};
  LinearLayout c=card();c.setGravity(Gravity.CENTER_HORIZONTAL);
  c.addView(tv(pages[page][0],56,TEXT));
  TextView ti=tv(pages[page][1],22,ACCENT,true);ti.setGravity(Gravity.CENTER);c.addView(ti);
  TextView de=tv(pages[page][2],16,TEXT);de.setGravity(Gravity.CENTER);c.addView(de);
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
  if(hasLock()&&!unlocked)showLock();else show("home");
  UpdateChecker.check(this,false,(st,msg)->runOnUiThread(this::maybeUpdatePopup));}

 // ---------- update ----------
 boolean updatePopupShown=false;
 void maybeUpdatePopup(){String pending=UpdateChecker.pendingVersion(this);
  if(pending.isEmpty()||updatePopupShown||screen.equals("intro")||screen.equals("lock"))return;
  updatePopupShown=true;
  LinearLayout b=new LinearLayout(this);b.setOrientation(LinearLayout.VERTICAL);
  b.addView(tv(t("⬆️ নতুন Update এসেছে! v","⬆️ New Update! v")+pending,18,ACCENT,true));
  b.addView(tv(t("কী কী update এলো:","What's new:"),15,TEXT,true));
  List<String> items=UpdateChecker.changelogItems(this);
  if(items.isEmpty())b.addView(tv(t("• Bug fix ও উন্নতি","• Bug fixes and improvements"),14,TEXT));
  for(String it:items)b.addView(tv(it,14,TEXT));
  Dialog d=dialog(b);d.setOnDismissListener(x->updatePopupShown=false);
  LinearLayout r=row();
  Button cancel=ghostBtn(t("✕ Cancel","✕ Cancel"));
  cancel.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
  cancel.setOnClickListener(v->d.dismiss());r.addView(cancel);
  Button up=goldBtn(t("⬆️ Update","⬆️ Update"));
  up.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
  up.setOnClickListener(v->{d.dismiss();downloadUpdate();});r.addView(up);
  b.addView(r);d.show();}
 void showUpdate(){String pending=UpdateChecker.pendingVersion(this);
  if(!pending.isEmpty()){updatePopupShown=false;maybeUpdatePopup();return;}
  toast(t("Update যাচাই হচ্ছে…","Checking for updates…"));
  UpdateChecker.check(this,true,(st,msg)->runOnUiThread(()->{
   if(!UpdateChecker.pendingVersion(this).isEmpty()){updatePopupShown=false;maybeUpdatePopup();}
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
  SharedPreferences.Editor e=sp().edit();
  Iterator<String> it=o.keys();
  while(it.hasNext()){String k=it.next();if(k.startsWith("lock_"))continue;
   Object v=o.get(k);
   if(v instanceof Boolean)e.putBoolean(k,(Boolean)v);
   else if(v instanceof Integer)e.putInt(k,(Integer)v);
   else if(v instanceof Long)e.putLong(k,(Long)v);
   else if(v instanceof Double)e.putFloat(k,((Double)v).floatValue());
   else e.putString(k,String.valueOf(v));}
  e.apply();toast(t("✅ Restore হয়েছে","✅ Restored"));show("home");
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
   else if(req==52&&data.getData()!=null){
    restoreJson(readAll(getContentResolver().openInputStream(data.getData())));}
  }catch(Exception e){toast(t("কাজটা হয়নি — আবার চেষ্টা করুন","Failed — try again"));}}
}
