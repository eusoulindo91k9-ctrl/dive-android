package com.dive.mobile;

import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import android.os.SystemClock;

/** Compact, draggable, native session control; its controls are owned by the user. */
final class DockPanel extends LinearLayout {
 private final DiveService service;
 private final WindowManager wm;
 final WindowManager.LayoutParams params;
 private final LinearLayout bar,detail,buttons,confirmActions;
 private final TextView title,status,timer,voiceLabel,approval,lastReply;
 private final Control mic,halt,expand,open;
 private final long created=SystemClock.elapsedRealtime();
 private boolean expanded=false,confirming=false;private int lastMicColor=0;private String lastMicKind="";
 private boolean attached=false;
 private final Runnable ticker=new Runnable(){public void run(){if(!attached)return;renderState();postDelayed(this,500);}};
 private float downX,downY; private int originX,originY;private boolean dragging;
 DockPanel(DiveService s,WindowManager wm){
  super(s);this.service=s;this.wm=wm;setOrientation(VERTICAL);setPadding(dp(5),dp(5),dp(5),dp(5));
  GradientDrawable surface=new GradientDrawable();surface.setColor(0xff151A22);surface.setCornerRadius(dp(26));surface.setStroke(dp(1),0xff323B47);setBackground(surface);setElevation(dp(8));setClipChildren(false);
  params=new WindowManager.LayoutParams(-2,-2,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT);
  params.gravity=Gravity.TOP|Gravity.LEFT;params.x=Math.max(dp(4),s.getResources().getDisplayMetrics().widthPixels-dp(235));params.y=dp(44);
  bar=new LinearLayout(s);bar.setGravity(Gravity.CENTER_VERTICAL);addView(bar,new LayoutParams(-1,dp(46)));
  LinearLayout handle=new LinearLayout(s);handle.setGravity(Gravity.CENTER_VERTICAL);handle.setPadding(dp(9),0,dp(6),0);
  View indicator=new View(s);indicator.setBackground(round(0xff45A8FF,7));handle.addView(indicator,new LayoutParams(dp(8),dp(8)));
  LinearLayout labels=new LinearLayout(s);labels.setOrientation(VERTICAL);LayoutParams lp=new LayoutParams(dp(78),-2);lp.leftMargin=dp(7);handle.addView(labels,lp);
  title=label("Dive",13,0xffFAFCFF,true);labels.addView(title);
  timer=label("00:00",10,0xffA4B1C5,false);labels.addView(timer);bar.addView(handle,new LayoutParams(-2,-1));
  handle.setContentDescription("Arraste para mover · toque para expandir");handle.setOnClickListener(v->toggle());handle.setOnTouchListener((v,e)->drag(v,e));
  mic=new Control("micOff",0xff242E3C,"Ligar microfone",()->service.toggleSessionMic());bar.addView(mic,new LayoutParams(dp(43),dp(43)));
  halt=new Control("stop",0xffCF3A35,"Encerrar sessão",()->service.stop("Interrompido."));LayoutParams hl=new LayoutParams(dp(43),dp(43));hl.leftMargin=dp(4);bar.addView(halt,hl);
  expand=new Control("expand",0xff242E3C,"Expandir controles",()->toggle());LayoutParams el=new LayoutParams(dp(39),dp(43));el.leftMargin=dp(4);bar.addView(expand,el);
  detail=new LinearLayout(s);detail.setOrientation(VERTICAL);detail.setPadding(dp(9),dp(10),dp(9),dp(8));addView(detail,new LayoutParams(-1,-2));
  status=label("Preparando…",12,0xffF1F5FA,false);status.setMaxWidth(dp(215));status.setMaxLines(3);status.setEllipsize(android.text.TextUtils.TruncateAt.END);detail.addView(status,new LayoutParams(-1,-2));
  voiceLabel=label("Microfone desligado",11,0xff9CAEC3,false);LayoutParams vl=new LayoutParams(-1,-2);vl.topMargin=dp(7);detail.addView(voiceLabel,vl);lastReply=label("",12,0xffD6DFEB,false);lastReply.setMaxLines(5);lastReply.setEllipsize(android.text.TextUtils.TruncateAt.END);LayoutParams lr=new LayoutParams(-1,-2);lr.topMargin=dp(8);detail.addView(lastReply,lr);lastReply.setVisibility(GONE);
  buttons=new LinearLayout(s);buttons.setGravity(Gravity.CENTER_VERTICAL);LayoutParams bl=new LayoutParams(-1,dp(43));bl.topMargin=dp(9);detail.addView(buttons,bl);
  TextView write=label("Abrir Dive",12,0xffEFF5FF,true);write.setGravity(Gravity.CENTER);write.setBackground(round(0xff293545,18));write.setOnClickListener(v->service.openSessionApp(false));buttons.addView(write,new LayoutParams(0,-1,1));
  open=new Control("arrow",0xff293545,"Abrir Dive",()->service.openSessionApp(false));LayoutParams ol=new LayoutParams(dp(43),-1);ol.leftMargin=dp(5);buttons.addView(open,ol);
  approval=label("",12,0xffF6E4D0,true);approval.setMaxLines(4);approval.setVisibility(GONE);detail.addView(approval);
  confirmActions=new LinearLayout(s);confirmActions.setGravity(Gravity.CENTER_VERTICAL);confirmActions.setVisibility(GONE);detail.addView(confirmActions,new LayoutParams(-1,dp(46)));
  detail.setVisibility(GONE);
  addOnLayoutChangeListener((v,l,t,r,b,ol2,ot,or2,ob)->{if(attached){clamp();service.dockBounds=screenBounds();}});
 }
 private int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
 private GradientDrawable round(int c,int radius){GradientDrawable g=new GradientDrawable();g.setColor(c);g.setCornerRadius(dp(radius));return g;}
 private TextView label(String text,int size,int color,boolean bold){TextView t=new TextView(service);t.setText(text);t.setTextSize(size);t.setTextColor(color);t.setIncludeFontPadding(false);if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));return t;}
 void attach(){wm.addView(this,params);attached=true;renderState();post(ticker);post(()->{clamp();service.dockBounds=screenBounds();});}
 void detach(){attached=false;removeCallbacks(ticker);try{wm.removeView(this);}catch(Exception ignored){}service.dockBounds=null;}
 void setStatus(String msg){if(!confirming)status.setText(msg);renderState();}
 private Rect screenBounds(){int[] p=new int[2];getLocationOnScreen(p);return new Rect(p[0],p[1],p[0]+getWidth(),p[1]+getHeight());}
 private void clamp(){android.util.DisplayMetrics dm=new android.util.DisplayMetrics();wm.getDefaultDisplay().getRealMetrics(dm);int nx=Math.max(0,Math.min(params.x,dm.widthPixels-getWidth()));int ny=Math.max(dp(25),Math.min(params.y,Math.max(dp(25),dm.heightPixels-getHeight()-dp(30))));if(nx!=params.x||ny!=params.y){params.x=nx;params.y=ny;if(attached)wm.updateViewLayout(this,params);}}
 private boolean drag(View v,MotionEvent e){switch(e.getActionMasked()){
   case MotionEvent.ACTION_DOWN:downX=e.getRawX();downY=e.getRawY();originX=params.x;originY=params.y;dragging=false;return true;
   case MotionEvent.ACTION_MOVE:float dx=e.getRawX()-downX,dy=e.getRawY()-downY;if(Math.abs(dx)+Math.abs(dy)>dp(6))dragging=true;if(dragging){params.x=originX+Math.round(dx);params.y=originY+Math.round(dy);clamp();if(attached)wm.updateViewLayout(this,params);service.dockBounds=screenBounds();}return true;
   case MotionEvent.ACTION_UP:if(!dragging)v.performClick();else performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);return true;
   case MotionEvent.ACTION_CANCEL:return true;default:return false;
 }}
 private void toggle(){if(confirming)return;expanded=!expanded;detail.setVisibility(expanded?VISIBLE:GONE);expand.kind=expanded?"collapse":"expand";expand.setContentDescription(expanded?"Recolher controles":"Expandir controles");expand.invalidate();post(()->{clamp();service.dockBounds=screenBounds();});}
 void confirm(String question,Runnable yes,Runnable no){
  confirming=true;expanded=true;detail.setVisibility(VISIBLE);status.setText("Sua aprovação é necessária");approval.setText(question);approval.setVisibility(VISIBLE);confirmActions.setVisibility(VISIBLE);buttons.setVisibility(GONE);confirmActions.removeAllViews();
  TextView n=label("Negar",12,0xffFFFFFF,true);n.setGravity(Gravity.CENTER);n.setBackground(round(0xff293545,15));n.setOnClickListener(v->{performHapticFeedback(HapticFeedbackConstants.REJECT);no.run();});confirmActions.addView(n,new LayoutParams(0,dp(40),1));
  TextView y=label("Permitir",12,0xffFFFFFF,true);y.setGravity(Gravity.CENTER);y.setBackground(round(0xff1762EC,15));y.setOnClickListener(v->{performHapticFeedback(HapticFeedbackConstants.CONFIRM);yes.run();});LayoutParams p=new LayoutParams(0,dp(40),1);p.leftMargin=dp(6);confirmActions.addView(y,p);post(()->clamp());
 }
 void renderState(){
  SkydiveCallService live=SkydiveCallService.active;ConversationVoiceService cv=ConversationVoiceService.active;boolean continuous=service.hasConversation();boolean on=live!=null?live.micIsOn():continuous&&cv!=null&&cv.enabled,pending=live!=null&&live.micIsPending();boolean running=service.running;
  String elapsed=String.format(java.util.Locale.ROOT,"%02d:%02d",((SystemClock.elapsedRealtime()-created)/1000)/60,((SystemClock.elapsedRealtime()-created)/1000)%60);
  boolean recording=live!=null?live.micIsOn():continuous&&cv!=null&&cv.listening;String next=running?(recording?"●  "+elapsed:elapsed):"Concluído";if(!next.contentEquals(timer.getText()))timer.setText(next);String name=live!=null?"Skydive":continuous?"Conversa":"Dive";if(!name.contentEquals(title.getText()))title.setText(name);
  String k=live==null&&!continuous?"mic":on?"mic":"micOff";int c=on?0xff1762EC:0xff293545;String desc=live==null&&!continuous?"Novo comando por voz":on?"Pausar microfone":"Ligar microfone";
  if(!k.equals(lastMicKind)||c!=lastMicColor){mic.kind=k;mic.setBackground(round(c,20));mic.setContentDescription(desc);mic.invalidate();lastMicKind=k;lastMicColor=c;}boolean enabled=running&&!pending&&(live==null||live.ready);if(enabled!=mic.isEnabled()){mic.setEnabled(enabled);mic.setAlpha(enabled?1f:.5f);}
  String vl=live!=null?live.micLabel():continuous?cv!=null?cv.status:"Microfone desligado · toque para ativar":"Voz sob demanda · toque no microfone";if(!vl.contentEquals(voiceLabel.getText()))voiceLabel.setText(vl);voiceLabel.setTextColor(on?0xff7CC2FF:0xffA4B1C5);if(continuous&&!service.lastResult.isEmpty()){if(!service.lastResult.contentEquals(lastReply.getText()))lastReply.setText(service.lastResult);lastReply.setVisibility(VISIBLE);}else lastReply.setVisibility(GONE);
 }
 private final class Control extends View {
  final Paint paint=new Paint(3);String kind;
  Control(String k,int color,String desc,Runnable action){super(service);kind=k;setBackground(round(color,20));setContentDescription(desc);setClickable(true);setFocusable(true);setOnClickListener(v->{performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);action.run();});}
  @Override protected void onDraw(Canvas canvas){super.onDraw(canvas);canvas.save();canvas.translate(getWidth()/2f,getHeight()/2f);canvas.scale(dp(1),dp(1));paint.setColor(0xffFFFFFF);paint.setStrokeWidth(1.8f);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);paint.setStyle(Paint.Style.STROKE);
   if(kind.equals("stop")){paint.setStyle(Paint.Style.FILL);canvas.drawRoundRect(-5.5f,-5.5f,5.5f,5.5f,1.8f,1.8f,paint);}
   else if(kind.startsWith("mic")){canvas.drawRoundRect(-3.3f,-9,3.3f,3,3.3f,3.3f,paint);canvas.drawArc(-7,-4,7,8,0,180,false,paint);canvas.drawLine(0,8,0,11,paint);canvas.drawLine(-4,11,4,11,paint);if(kind.equals("micOff")){paint.setStrokeWidth(2.4f);canvas.drawLine(-9,-10,9,10,paint);}}
   else if(kind.equals("arrow")){canvas.drawLine(-6,6,6,-6,paint);canvas.drawLine(0,-6,6,-6,paint);canvas.drawLine(6,-6,6,0,paint);}
   else {float a=kind.equals("collapse")?1:-1;canvas.drawLine(-5,2*a,0,-3*a,paint);canvas.drawLine(0,-3*a,5,2*a,paint);}canvas.restore();
  }
 }
}
