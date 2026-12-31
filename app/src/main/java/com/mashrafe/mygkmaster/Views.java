package com.mashrafe.mygkmaster;
import android.content.Context;import android.graphics.*;import android.view.*;
import android.widget.*;
import java.util.List;
public class Views{
 public static class Logo extends View{
  int accent;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  public Logo(Context c,int accent){super(c);this.accent=accent;}
  protected void onDraw(Canvas cv){super.onDraw(cv);float w=getWidth(),h=getHeight(),s=Math.min(w,h);
   p.reset();p.setFlags(Paint.ANTI_ALIAS_FLAG);
   p.setShader(new LinearGradient(0,0,w,h,new int[]{0xFF0B4229,0xFF032116,0xFF120B02},null,Shader.TileMode.CLAMP));
   cv.drawRoundRect(0,0,w,h,s*0.28f,s*0.28f,p);p.setShader(null);
   p.setColor(0x33FFD700);cv.drawCircle(w*0.84f,h*0.14f,s*0.2f,p);
   p.setColor(accent);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(s*0.045f);
   cv.drawRoundRect(s*0.04f,s*0.04f,w-s*0.04f,h-s*0.04f,s*0.24f,s*0.24f,p);
   p.setStrokeWidth(s*0.07f);p.setStrokeCap(Paint.Cap.ROUND);
   cv.drawCircle(w*0.5f,h*0.44f,s*0.24f,p);
   Path q=new Path();q.arcTo(new RectF(w*0.38f,h*0.28f,w*0.62f,h*0.52f),180,270,false);
   q.lineTo(w*0.5f,h*0.62f);p.setColor(0xFFFFD700);cv.drawPath(q,p);
   p.setStyle(Paint.Style.FILL);cv.drawCircle(w*0.5f,h*0.74f,s*0.045f,p);
   p.setColor(0xFFFFFFFF);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(s*0.04f);
   Path m=new Path();m.moveTo(w*0.3f,h*0.9f);m.lineTo(w*0.5f,h*0.8f);m.lineTo(w*0.7f,h*0.9f);cv.drawPath(m,p);
  }
 }
 public static class Bars extends View{
  List<String> labels;List<Integer> values;int accent,textCol,mutedCol;boolean bn;long startMs=0;
  int fixedMax=0;String suffix="";
  public Bars(Context c,List<String> l,List<Integer> v,int a,int t,int m,boolean bn){
   super(c);labels=l;values=v;accent=a;textCol=t;mutedCol=m;this.bn=bn;
   StringBuilder cd=new StringBuilder(bn?"Graph: ":"Chart: ");
   for(int i=0;i<labels.size()&&i<values.size();i++)
    cd.append(labels.get(i)).append(' ').append(Prefs.num(c,String.valueOf(values.get(i)))).append(", ");
   setContentDescription(cd.toString());}
  public Bars(Context c,List<String> l,List<Integer> v,int a,int t,int m,boolean bn,
   int fixedMax,String suffix){this(c,l,v,a,t,m,bn);this.fixedMax=fixedMax;
   this.suffix=suffix==null?"":suffix;}
  boolean externalY=false;
  public void setChartTitle(String title){
   StringBuilder cd=new StringBuilder(title).append(": ");
   for(int i=0;i<labels.size()&&i<values.size();i++)
    cd.append(labels.get(i)).append(' ')
     .append(Prefs.num(getContext(),String.valueOf(values.get(i)))).append(", ");
   setContentDescription(cd.toString());}
  int axisMax(){int max=0;for(int v:values)max=Math.max(max,v);
   return fixedMax>0?fixedMax:axisStep(max)*4;}
  int axisStepVal(){return Math.max(1,axisMax()/4);}
  static final float SLOT_DP=68f;
  protected void onMeasure(int w,int h){
   int avail=MeasureSpec.getSize(w);
   int need=dp(14)+dp(SLOT_DP)*Math.max(1,values.size())+dp(10);
   // Inside HorizontalScrollView avail is huge/0: use exact needed width
   // so every category gets a full 68dp slot and labels never overlap.
   int width=(avail<=0||avail>need)?need:Math.max(avail,need);
   setMeasuredDimension(width,dp(330));}
  int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+0.5f);}
  /** Nice axis ceiling: 4 grid steps of 1/2/5 x 10^k covering max. */
  static int axisStep(int max){
   if(max<=0)return 25;
   double raw=max/4.0,mag=Math.pow(10,Math.floor(Math.log10(raw))),norm=raw/mag;
   int step=(int)(mag*(norm<=1?1:norm<=2?2:norm<=5?5:10));
   return Math.max(1,step);}
  final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  protected void onDraw(Canvas cv){super.onDraw(cv);
   if(startMs==0)startMs=System.currentTimeMillis();
   float anim=Math.min(1f,(System.currentTimeMillis()-startMs)/650f);
   anim=1f-(1f-anim)*(1f-anim);
   if(anim<1f)postInvalidateDelayed(16);
   p.reset();p.setFlags(Paint.ANTI_ALIAS_FLAG);
   int max=0;for(int v:values)max=Math.max(max,v);
   int step=fixedMax>0?Math.max(1,fixedMax/4):axisStep(max);
   int axisMax=fixedMax>0?fixedMax:step*4;
   float W=getWidth(),H=getHeight();
   // Plot area: left room for Y labels, top for value labels,
   // bottom for two-line X labels.
   p.setTextSize(dp(11));p.setTypeface(Typeface.DEFAULT_BOLD);
   float yLabelW=p.measureText(Prefs.num(getContext(),String.valueOf(axisMax))+suffix);
   float left=externalY?dp(8):dp(10)+yLabelW+dp(8),right=W-dp(10),top=dp(26),base=H-dp(130);
   // Gridlines + Y-axis scale values (0 .. axisMax, labelled)
   for(int i=0;i<=4;i++){float y=base-(base-top)*i/4f;int val=step*i;
    p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(i==0?2:1));
    p.setColor(mutedCol);p.setAlpha(i==0?255:110);
    if(i>0)p.setPathEffect(new DashPathEffect(new float[]{dp(5),dp(5)},0));
    cv.drawLine(left,y,right,y,p);p.setPathEffect(null);p.setAlpha(255);
    p.setStyle(Paint.Style.FILL);p.setColor(mutedCol);
    p.setTextAlign(Paint.Align.RIGHT);p.setTextSize(dp(11));
    p.setTypeface(Typeface.DEFAULT_BOLD);
    if(!externalY)cv.drawText(Prefs.num(getContext(),String.valueOf(val))+(i==4?suffix:""),
     left-dp(7),y+dp(4),p);}
   // Axis lines (L shape)
   p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(2));p.setColor(mutedCol);
   cv.drawLine(left,top-dp(6),left,base,p);
   p.setStyle(Paint.Style.FILL);
   int n=Math.max(1,values.size());
   float slot=(right-left)/n,bw=Math.min(dp(52),slot*0.56f);
   int[][] grads={{0xFF6EE7B7,0xFF059669},{0xFFC4B5FD,0xFF7C3AED},
    {0xFF7DD3FC,0xFF0284C7},{0xFFFFF3C4,0xFFD97706}};
   p.setTextAlign(Paint.Align.CENTER);
   for(int i=0;i<values.size();i++){
    float cx=left+slot*i+slot/2;int v=Math.max(0,values.get(i));
    float bh=(base-top)*(float)v/axisMax*anim;
    if(v>0){float drawH=Math.max(bh,dp(7)); // tiny values stay visible
     int[] g=grads[i%grads.length];
     p.setShader(new LinearGradient(0,base-drawH,0,base,g[0],g[1],Shader.TileMode.CLAMP));
     RectF r=new RectF(cx-bw/2,base-drawH,cx+bw/2,base);
     cv.drawRoundRect(r,dp(9),dp(9),p);
     cv.drawRect(cx-bw/2,base-dp(9),cx+bw/2,base,p);p.setShader(null);
     p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1.5f));
     p.setColor(0xCCFFFFFF);cv.drawRoundRect(r,dp(9),dp(9),p);
     p.setStyle(Paint.Style.FILL);}
    else{ // zero: clear baseline tick, no fake bar
     p.setColor(mutedCol);
     cv.drawRoundRect(new RectF(cx-bw/2,base-dp(4),cx+bw/2,base),dp(2),dp(2),p);}
    // value on top of the bar
    p.setColor(textCol);p.setTextSize(dp(13.5f));p.setTypeface(Typeface.DEFAULT_BOLD);
    cv.drawText(Prefs.num(getContext(),String.valueOf(v))+suffix,cx,
     base-Math.max(bh,v>0?dp(7):dp(4))-dp(7),p);
    // X label: vertical, rotated top-to-bottom under its bar, so
    // long category names stay fully readable and never overlap
    // the neighbouring label (chart also scrolls sideways).
    p.setTextSize(dp(11.5f));p.setColor(textCol);p.setTypeface(Typeface.DEFAULT_BOLD);
    String label=labels.get(i);float maxLen=dp(118);
    if(p.measureText(label)>maxLen){
     int cnt=p.breakText(label,true,maxLen-p.measureText("…"),null);
     label=label.substring(0,Math.max(1,cnt))+"…";}
    cv.save();cv.translate(cx+dp(4),base+dp(8));cv.rotate(90);
    p.setTextAlign(Paint.Align.LEFT);
    cv.drawText(label,0,0,p);cv.restore();
    p.setTextAlign(Paint.Align.CENTER);}
  }
 }

 /** Fixed Y-axis scale that stays visible while bars scroll sideways. */
 public static class YAxis extends View{
  Bars bars;YAxis(Context c,Bars b){super(c);bars=b;}
  int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+0.5f);}
  protected void onMeasure(int w,int h){setMeasuredDimension(dp(46),dp(330));}
  protected void onDraw(Canvas cv){super.onDraw(cv);
   Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
   float H=getHeight(),top=dp(26),base=H-dp(130);
   int step=bars.axisStepVal();
   p.setTextAlign(Paint.Align.RIGHT);p.setTextSize(dp(11));
   p.setTypeface(Typeface.DEFAULT_BOLD);p.setColor(bars.mutedCol);
   for(int i=0;i<=4;i++){float y=base-(base-top)*i/4f;
    cv.drawText(Prefs.num(getContext(),String.valueOf(step*i))+(i==4?bars.suffix:""),
     getWidth()-dp(6),y+dp(4),p);}
   p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(2));
   cv.drawLine(getWidth()-dp(1),top-dp(6),getWidth()-dp(1),base,p);}}
 /** Category chart: fixed Y axis + horizontally scrollable bars.
  *  Every bar gets a 68dp slot, so 19 category labels stay readable
  *  in Dark/Mid/Light instead of overlapping. */
 public static View scrollableBars(Bars bars){
  Context c=bars.getContext();bars.externalY=true;
  LinearLayout outer=new LinearLayout(c);outer.setOrientation(LinearLayout.VERTICAL);
  LinearLayout row=new LinearLayout(c);row.setOrientation(LinearLayout.HORIZONTAL);
  row.addView(new YAxis(c,bars));
  HorizontalScrollView hs=new HorizontalScrollView(c);
  hs.setHorizontalScrollBarEnabled(true);hs.setScrollbarFadingEnabled(false);
  hs.setFadingEdgeLength(bars.dp(24));
  hs.addView(bars);
  row.addView(hs,new LinearLayout.LayoutParams(0,-2,1));
  outer.addView(row);
  if(bars.values.size()>5){
   TextView hint=new TextView(c);
   hint.setText(bars.bn?"◀ ▶ পাশে scroll করে সব Category দেখুন"
    :"◀ ▶ Scroll sideways to see all categories");
   hint.setTextSize(11.5f);hint.setTextColor(bars.mutedCol);
   hint.setGravity(android.view.Gravity.CENTER);
   hint.setPadding(0,bars.dp(2),0,bars.dp(4));outer.addView(hint);}
  return outer;}

 /** Accuracy ring: animated arc with the percentage in the centre. */
 public static class Donut extends View{
  int percent,accent,trackCol,textCol;String centre,sub;long startMs=0;
  public Donut(Context c,int percent,int accent,int track,int text,String centre,String sub){
   super(c);this.percent=Math.max(0,Math.min(100,percent));this.accent=accent;
   trackCol=track;textCol=text;this.centre=centre;this.sub=sub;
   setContentDescription(sub+" "+centre);}
  final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
  int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+0.5f);}
  protected void onMeasure(int w,int h){setMeasuredDimension(dp(118),dp(118));}
  protected void onDraw(Canvas cv){super.onDraw(cv);
   if(startMs==0)startMs=System.currentTimeMillis();
   float anim=Math.min(1f,(System.currentTimeMillis()-startMs)/700f);
   anim=1f-(1f-anim)*(1f-anim);if(anim<1f)postInvalidateDelayed(16);
   float cx=getWidth()/2f,cy=getHeight()/2f,r=Math.min(cx,cy)-dp(11);
   Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
   p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(13));
   p.setStrokeCap(Paint.Cap.ROUND);p.setColor(trackCol);
   cv.drawCircle(cx,cy,r,p);
   if(percent>0){p.setColor(accent);
    cv.drawArc(new RectF(cx-r,cy-r,cx+r,cy+r),-90,360f*percent/100f*anim,false,p);}
   p.setStyle(Paint.Style.FILL);p.setColor(textCol);
   p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.DEFAULT_BOLD);
   p.setTextSize(dp(23));cv.drawText(centre,cx,cy+dp(3),p);
   p.setTextSize(dp(10.5f));p.setTypeface(Typeface.DEFAULT);
   cv.drawText(sub,cx,cy+dp(19),p);}}

 public static class Confetti extends View{
  java.util.Random r=new java.util.Random(42);float[][] parts=new float[150][5];long start=0;
  static final int[] COLS={0xFFD4AF37,0xFF10B981,0xFF38BDF8,0xFFFB7185,0xFFA78BFA,0xFFFFF8E7};
  int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+0.5f);}
  public Confetti(Context c){super(c);for(int i=0;i<parts.length;i++){parts[i][0]=r.nextFloat();parts[i][1]=-r.nextFloat();parts[i][2]=0.25f+r.nextFloat()*0.6f;parts[i][3]=r.nextFloat()*360;parts[i][4]=i%COLS.length;}}
  protected void onMeasure(int w,int h){setMeasuredDimension(MeasureSpec.getSize(w),dp(128));}
  protected void onDraw(Canvas cv){super.onDraw(cv);if(start==0)start=System.currentTimeMillis();
   float t=(System.currentTimeMillis()-start)/1000f;Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
   int alpha=t>3?Math.max(0,(int)(255*(4-t))):255;
   for(float[] a:parts){float y=((a[1]+t*a[2])%1.2f)*getHeight();float x=a[0]*getWidth()+ (float)Math.sin(t*3+a[3])*dp(8);
    p.setColor(COLS[(int)a[4]]);p.setAlpha(alpha);cv.save();cv.translate(x,y);cv.rotate(a[3]+t*180);
    if(((int)a[4])%3==0)cv.drawCircle(0,0,dp(4.5f),p);else if(((int)a[4])%3==1)cv.drawRect(-dp(6),-dp(2.5f),dp(6),dp(2.5f),p);else{Path star=new Path();star.moveTo(0,-dp(5));star.lineTo(dp(2),-dp(1));star.lineTo(dp(5),0);star.lineTo(dp(2),dp(2));star.lineTo(0,dp(5));star.lineTo(-dp(2),dp(2));star.lineTo(-dp(5),0);star.lineTo(-dp(2),-dp(1));star.close();cv.drawPath(star,p);}cv.restore();}
   if(t<4)postInvalidateDelayed(16);}
 }

 /** ScrollView with pull-down-from-top detection (no external library).
  *  Intercepts only when pullEnabled and already scrolled to the top,
  *  so normal scrolling and taps are untouched. */
 public static class PullScrollView extends ScrollView{
  public interface PullListener{void onPull(float dy,boolean release);}
  public boolean pullEnabled=false;
  PullListener listener;float startX=0,startY=0,lastDy=0;boolean pulling=false;
  public PullScrollView(Context c){super(c);setOverScrollMode(OVER_SCROLL_ALWAYS);}
  public void setPullListener(PullListener l){listener=l;}
  public boolean onInterceptTouchEvent(MotionEvent e){
   if(!pullEnabled||listener==null)return super.onInterceptTouchEvent(e);
   switch(e.getActionMasked()){
    case MotionEvent.ACTION_DOWN:
     startX=e.getX();startY=e.getY();lastDy=0;pulling=false;break;
    case MotionEvent.ACTION_MOVE:{
     float dy=e.getY()-startY,dx=e.getX()-startX;
     int slop=ViewConfiguration.get(getContext()).getScaledTouchSlop();
     if(getScrollY()<=0&&dy>slop&&dy>Math.abs(dx)){pulling=true;lastDy=dy;return true;}
     break;}
    case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:pulling=false;break;}
   return super.onInterceptTouchEvent(e);}
  public boolean onTouchEvent(MotionEvent e){
   if(pulling&&listener!=null){
    switch(e.getActionMasked()){
     case MotionEvent.ACTION_MOVE:
      lastDy=Math.max(0,e.getY()-startY);listener.onPull(lastDy,false);return true;
     case MotionEvent.ACTION_UP:
      pulling=false;listener.onPull(lastDy,true);return true;
     case MotionEvent.ACTION_CANCEL:
      pulling=false;listener.onPull(0,true);return true;}}
   return super.onTouchEvent(e);}
 }

 /** Facebook/Messenger-style circular pull spinner: a small circle with
  *  an arc that grows/rotates as you pull, then spins while refreshing. */
 public static class PullSpinner extends View{
  int bgCol,arcCol,ringCol;float progress=0,angle=-90;boolean spinning=false;long spinStart=0;
  public PullSpinner(Context c,int bg,int arc,int ring){super(c);
   bgCol=bg;arcCol=arc;ringCol=ring;setElevation(dp(6));}
  int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+0.5f);}
  public void setPull(float p,float angleDeg){progress=Math.max(0,Math.min(1,p));
   angle=angleDeg;invalidate();}
  public void setSpinning(boolean on){spinning=on;
   if(on){spinStart=System.currentTimeMillis();progress=1;}
   invalidate();}
  protected void onDraw(Canvas cv){super.onDraw(cv);
   float w=getWidth(),h=getHeight(),cx=w/2,cy=h/2,r=Math.min(w,h)/2-dp(2);
   Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
   p.setColor(0x33000000);cv.drawCircle(cx,cy+dp(2),r,p); // soft shadow
   p.setColor(bgCol);cv.drawCircle(cx,cy,r,p);
   p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1));p.setColor(ringCol);
   cv.drawCircle(cx,cy,r-dp(0.5f),p);
   float start,sweep;
   if(spinning){start=-90+((System.currentTimeMillis()-spinStart)%900)*360f/900f;
    sweep=270;postInvalidateDelayed(16);}
   else{start=angle;sweep=30+progress*270;}
   p.setColor(arcCol);p.setStrokeWidth(dp(3));p.setStrokeCap(Paint.Cap.ROUND);
   float ar=r-dp(11);
   cv.drawArc(new RectF(cx-ar,cy-ar,cx+ar,cy+ar),start,sweep,false,p);
   // arrow head at arc end, like the classic circular-arrow spinner
   double end=Math.toRadians(start+sweep);
   float ex=cx+(float)(ar*Math.cos(end)),ey=cy+(float)(ar*Math.sin(end));
   p.setStyle(Paint.Style.FILL);
   Path head=new Path();float hs=dp(5);
   double back=end-Math.PI/2;
   head.moveTo(ex+(float)(hs*Math.cos(end)),ey+(float)(hs*Math.sin(end)));
   head.lineTo(ex+(float)(hs*Math.cos(back+2.6)),ey+(float)(hs*Math.sin(back+2.6)));
   head.lineTo(ex+(float)(hs*Math.cos(back-2.6)),ey+(float)(hs*Math.sin(back-2.6)));
   head.close();cv.drawPath(head,p);}
 }
}
