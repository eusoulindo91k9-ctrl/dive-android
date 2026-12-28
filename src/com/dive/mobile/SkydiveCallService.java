package com.dive.mobile;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.graphics.Rect;
import android.media.projection.MediaProjection;
import android.os.*;
import org.json.*;
import org.webrtc.*;
import org.webrtc.audio.JavaAudioDeviceModule;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Live experimental Skydive transport. Audio and screen tracks are made only
 * after Android's microphone and MediaProjection consent; the device control
 * uses the same accessibility service and explicit stop/consent checks. */
public final class SkydiveCallService extends Service {
 static volatile SkydiveCallService active;
 static final String STOP="com.dive.mobile.STOP_SKYDIVE",MIC_ON="com.dive.mobile.MIC_ON",MIC_OFF="com.dive.mobile.MIC_OFF";
 final Handler main=new Handler(Looper.getMainLooper());
 final ExecutorService setup=Executors.newSingleThreadExecutor();
 final ScheduledExecutorService guardWorker=Executors.newSingleThreadScheduledExecutor();
 final MicState micState=new MicState();
 volatile JavaAudioDeviceModule adm;volatile boolean recorderStarted=false;
 final ThreadPoolExecutor commands=new ThreadPoolExecutor(1,1,0L,TimeUnit.MILLISECONDS,new ArrayBlockingQueue<>(128));
 final AtomicBoolean closed=new AtomicBoolean(false);
 volatile boolean ready,sharing,checking,ownerCancelled;
 volatile long frameAt,frameRevision,approvedRevision=-1,blockedAt=0;
 int token=-1,width,height,physicalW,physicalH;long clock=SystemClock.elapsedRealtime();
 DiveService device;String initial="";
 EglBase egl;PeerConnectionFactory factory;PeerConnection peer;DataChannel channel;VideoSource videoSource;AudioSource audioSource;AudioTrack mic;VideoTrack screen;ScreenCapturerAndroid capturer;SurfaceTextureHelper helper;
 final CountDownLatch dcReady=new CountDownLatch(1),iceReady=new CountDownLatch(1);
 final LinkedHashMap<String,JSONObject> receipts=new LinkedHashMap<>();
 final LinkedHashMap<String,JSONObject> memory=new LinkedHashMap<>();int memoryRevision=0;
 float px=-1,py=-1,holdX=-1,holdY=-1;long holdStart=0,lastReceipt=0;volatile boolean pendingConfirmation=false;
 @Override public IBinder onBind(Intent i){return null;}
 @Override public int onStartCommand(Intent intent,int flags,int startId){
  if(intent==null||STOP.equals(intent.getAction())){requestClose("Sessão encerrada.");return START_NOT_STICKY;}
  if(MIC_ON.equals(intent.getAction())||MIC_OFF.equals(intent.getAction())){if(active==this)setMic(MIC_ON.equals(intent.getAction()));else stopSelf();return START_NOT_STICKY;}
  if(active!=null&&active!=this){stopSelf();return START_NOT_STICKY;}
  try{startForeground(41,notification(),ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION|ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);}
  catch(Exception e){requestClose("Não foi possível iniciar captura e microfone.");return START_NOT_STICKY;}
  device=DiveService.instance;if(device==null){requestClose("Ative a acessibilidade do Dive.");return START_NOT_STICKY;}
  if(active==this)return START_NOT_STICKY;
  token=device.beginLive();active=this;initial=intent.getStringExtra("command");if(initial==null)initial="";
  Intent projection=Build.VERSION.SDK_INT>=33?intent.getParcelableExtra("projection",Intent.class):intent.getParcelableExtra("projection");
  if(projection==null){requestClose("Captura não autorizada.");return START_NOT_STICKY;}
  setup.execute(()->{try{connect(projection);}catch(Throwable e){requestClose(errorText(e));}});
  guardWorker.scheduleWithFixedDelay(guard,250,200,TimeUnit.MILLISECONDS);
  return START_NOT_STICKY;
 }
 Notification notification(){
  NotificationManager n=getSystemService(NotificationManager.class);NotificationChannel c=new NotificationChannel("dive_live","Sessão Skydive",NotificationManager.IMPORTANCE_LOW);n.createNotificationChannel(c);
  PendingIntent stop=PendingIntent.getService(this,43,new Intent(this,SkydiveCallService.class).setAction(STOP),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  PendingIntent toggle=PendingIntent.getService(this,micState.on()?45:44,new Intent(this,SkydiveCallService.class).setAction(micState.on()?MIC_OFF:MIC_ON),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  Notification.Builder b=new Notification.Builder(this,"dive_live").setContentTitle("Dive · Skydive ao vivo").setContentText("Tela compartilhada · "+micState.label()).setSmallIcon(android.R.drawable.ic_btn_speak_now).setOngoing(true).setOnlyAlertOnce(true).addAction(new Notification.Action.Builder(null,"Encerrar",stop).build());
  if(ready&&!micState.pending())b.addAction(new Notification.Action.Builder(null,micState.on()?"Desligar mic":"Ligar mic",toggle).build());return b.build();
 }
 String errorText(Throwable e){if(e instanceof IOException){String m=e.getMessage();if(m!=null&&m.length()<180)return m;}return "Não foi possível estabelecer a sessão WebRTC.";}
 boolean alive(){return !closed.get()&&device!=null&&device.alive(token);}
 final Runnable guard=()->{if(!alive()){requestClose("Sessão encerrada.");return;}try{if(ready){DiveService.Scene s=device.scene();if(s.w!=physicalW||s.h!=physicalH){requestClose("Orientação alterada. Inicie uma nova sessão.");return;}if(device.policy(s)==ScenePolicy.PRIVATE){requestClose("Sessão encerrada: tela sensível.");return;}sharing=!device.restricted(s)&&!pendingConfirmation;approvedRevision=sharing?s.revision:-1;}if(SystemClock.elapsedRealtime()-clock>25*60*1000L)requestClose("Tempo máximo da sessão atingido.");}catch(Exception e){requestClose("Controle indisponível.");}};
 boolean micIsOn(){return micState.on();}
 boolean micIsPending(){return micState.pending();}
 String micLabel(){return micState.label();}
 void publishMic(){main.post(()->{if(!closed.get()){try{getSystemService(NotificationManager.class).notify(41,notification());}catch(Exception ignored){}if(device!=null)device.refreshDock();}});}
 void toggleMic(){setMic(!micState.on());}
 void setMic(boolean enable){
  if(!ready||!alive()||!micState.begin(enable))return;
  // Mute samples immediately on disable, before waiting for the worker to stop hardware.
  if(!enable&&adm!=null)adm.setMicrophoneMute(true);
  publishMic();
  try{setup.execute(()->{
   if(!alive())return;
   try{
    if(enable){
     adm.setMicrophoneMute(true);adm.setAudioRecordEnabled(true);
     peer.setAudioRecording(true);
     if(!adm.requestStartRecording())throw new IOException("Microfone indisponível.");
     long until=SystemClock.elapsedRealtime()+1000;while(!recorderStarted&&alive()&&SystemClock.elapsedRealtime()<until)Thread.sleep(25);
     if(!alive())return;if(!recorderStarted)throw new IOException("O microfone não confirmou a gravação.");
     mic.setEnabled(true);adm.setMicrophoneMute(false);micState.complete(true,true);
    }else{
     disableMicHardware();
     micState.complete(false,true);
    }
   }catch(Throwable e){
    try{disableMicHardware();}catch(Throwable ignored){requestClose("Falha ao desligar o microfone. Sessão encerrada.");return;}
    micState.complete(enable,false);
   }
   publishMic();
  });}catch(RejectedExecutionException ignored){micState.forceOff();}
 }
 void disableMicHardware()throws Exception{
  if(adm!=null)adm.setMicrophoneMute(true);
  if(mic!=null)mic.setEnabled(false);
  if(peer!=null)peer.setAudioRecording(false);
  if(adm!=null){adm.requestStopRecording();adm.setAudioRecordEnabled(false);}
  // A callback reports the hardware state; if Android is still capturing, fail closed.
  long until=SystemClock.elapsedRealtime()+700;
  while(recorderStarted&&SystemClock.elapsedRealtime()<until)Thread.sleep(25);
  if(recorderStarted)throw new IOException("O microfone não confirmou a parada.");
 }
 void micFailure(){
  if(!ready||closed.get())return;
  if(adm!=null)adm.setMicrophoneMute(true);
  try{setup.execute(()->{if(!alive())return;try{disableMicHardware();micState.complete(true,false);publishMic();}catch(Throwable e){requestClose("Falha no microfone. Sessão encerrada.");}});}catch(RejectedExecutionException ignored){}
 }

 static final class SDP implements SdpObserver{
  final CountDownLatch done=new CountDownLatch(1);SessionDescription description;String error;
  public void onCreateSuccess(SessionDescription d){description=d;done.countDown();}public void onSetSuccess(){done.countDown();}public void onCreateFailure(String s){error=s;done.countDown();}public void onSetFailure(String s){error=s;done.countDown();}
  void await()throws Exception{if(!done.await(12,TimeUnit.SECONDS)||error!=null)throw new IOException("Falha na negociação WebRTC.");}
 }
 void connect(Intent result)throws Exception{
  if(!alive())return;device.update(token,"Conectando Skydive…");
  android.util.DisplayMetrics dm=new android.util.DisplayMetrics();device.wm.getDefaultDisplay().getRealMetrics(dm);physicalW=dm.widthPixels;physicalH=dm.heightPixels;
  double scale=Math.min(1.0,1080.0/Math.max(physicalW,physicalH));width=Math.max(2,(int)(physicalW*scale)/2*2);height=Math.max(2,(int)(physicalH*scale)/2*2);
  PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(this).createInitializationOptions());
  adm=JavaAudioDeviceModule.builder(this).setAudioRecordStateCallback(new JavaAudioDeviceModule.AudioRecordStateCallback(){
    public void onWebRtcAudioRecordStart(){recorderStarted=true;if(ready&&!micState.on()&&micState.phase()!=MicState.Phase.STARTING&&micState.phase()!=MicState.Phase.STOPPING){if(adm!=null)adm.setMicrophoneMute(true);requestClose("Microfone ativado inesperadamente. Sessão encerrada.");}}
    public void onWebRtcAudioRecordStop(){recorderStarted=false;if(ready&&micState.on())micFailure();}
   }).setAudioRecordErrorCallback(new JavaAudioDeviceModule.AudioRecordErrorCallback(){
    public void onWebRtcAudioRecordInitError(String message){micFailure();}
    public void onWebRtcAudioRecordStartError(JavaAudioDeviceModule.AudioRecordStartErrorCode code,String message){micFailure();}
    public void onWebRtcAudioRecordError(String message){micFailure();}
   }).createAudioDeviceModule();
  adm.setMicrophoneMute(true);adm.setAudioRecordEnabled(false);
  egl=EglBase.create();factory=PeerConnectionFactory.builder().setAudioDeviceModule(adm).setVideoEncoderFactory(new DefaultVideoEncoderFactory(egl.getEglBaseContext(),true,true)).setVideoDecoderFactory(new DefaultVideoDecoderFactory(egl.getEglBaseContext())).createPeerConnectionFactory();
  PeerConnection.RTCConfiguration config=new PeerConnection.RTCConfiguration(new ArrayList<PeerConnection.IceServer>());config.sdpSemantics=PeerConnection.SdpSemantics.UNIFIED_PLAN;config.continualGatheringPolicy=PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY;
  peer=factory.createPeerConnection(config,new PeerConnection.Observer(){
   public void onSignalingChange(PeerConnection.SignalingState x){}public void onIceConnectionChange(PeerConnection.IceConnectionState s){if(s==PeerConnection.IceConnectionState.FAILED||s==PeerConnection.IceConnectionState.CLOSED)requestClose("Conexão Skydive perdida.");}
   public void onIceConnectionReceivingChange(boolean b){}public void onIceGatheringChange(PeerConnection.IceGatheringState s){if(s==PeerConnection.IceGatheringState.COMPLETE)iceReady.countDown();}public void onIceCandidate(IceCandidate c){}public void onIceCandidatesRemoved(IceCandidate[] c){}public void onAddStream(MediaStream s){}public void onRemoveStream(MediaStream s){}public void onDataChannel(DataChannel d){}public void onRenegotiationNeeded(){}public void onAddTrack(RtpReceiver r,MediaStream[] s){}
  });
  if(peer==null)throw new IOException("WebRTC indisponível.");
  peer.setAudioRecording(false);
  audioSource=factory.createAudioSource(new MediaConstraints());mic=factory.createAudioTrack("mic",audioSource);mic.setEnabled(false);peer.addTrack(mic,Collections.singletonList("glide"));
  videoSource=factory.createVideoSource(true);screen=factory.createVideoTrack("screen",videoSource);
  peer.addTransceiver(screen,new RtpTransceiver.RtpTransceiverInit(RtpTransceiver.RtpTransceiverDirection.SEND_ONLY,Collections.singletonList("glide")));
  DataChannel.Init d=new DataChannel.Init();d.negotiated=true;d.id=0;d.ordered=true;channel=peer.createDataChannel("",d);if(channel==null)throw new IOException("Canal de comandos indisponível.");
  channel.registerObserver(new DataChannel.Observer(){public void onBufferedAmountChange(long old){}public void onStateChange(){if(channel!=null&&channel.state()==DataChannel.State.OPEN)dcReady.countDown();else if(channel!=null&&channel.state()==DataChannel.State.CLOSED)requestClose("Canal Skydive encerrado.");}
   public void onMessage(DataChannel.Buffer b){if(!alive()||b.binary||b.data.remaining()>512*1024)return;byte[] bytes=new byte[b.data.remaining()];b.data.get(bytes);try{JSONObject m=new JSONObject(new String(bytes,"UTF-8"));String type=m.optString("type");if(type.equals("computer.safety.started"))checking=true;if(type.equals("computer.safety.finished")){checking=false;if(m.optString("outcome").equals("blocked"))blockedAt=SystemClock.elapsedRealtime();}if(type.equals("computer.confirm.cancel")||type.equals("computer.stop"))ownerCancelled=true;JSONArray updates=m.optJSONArray("updates");if(updates!=null)for(int k=0;k<updates.length();k++){JSONObject u=updates.optJSONObject(k);JSONObject cmdBody=u==null?null:u.optJSONObject("command");if(cmdBody!=null&&cmdBody.optString("type").equals("computer.confirm.cancel"))ownerCancelled=true;}if(type.equals("session.closed")||type.equals("closed")){requestClose("Sessão Skydive encerrada.");return;}long arrived=SystemClock.elapsedRealtime();long rev=device.revision;commands.execute(()->{try{handle(m,arrived,rev);}catch(Exception e){requestClose("Comando Skydive inválido.");}});}catch(RejectedExecutionException ex){requestClose("Fila de comandos excedida.");}catch(Exception ignored){}}
  });
  helper=SurfaceTextureHelper.create("DiveScreen",egl.getEglBaseContext());capturer=new ScreenCapturerAndroid(result,new MediaProjection.Callback(){public void onStop(){requestClose("Compartilhamento encerrado pelo Android.");}});
  CapturerObserver original=videoSource.getCapturerObserver();capturer.initialize(helper,getApplicationContext(),new CapturerObserver(){public void onCapturerStarted(boolean success){original.onCapturerStarted(success);if(!success)requestClose("Captura de tela indisponível.");}public void onCapturerStopped(){original.onCapturerStopped();}public void onFrameCaptured(VideoFrame frame){if(alive()&&sharing&&approvedRevision==device.revision){frameAt=SystemClock.elapsedRealtime();frameRevision=device.revision;original.onFrameCaptured(frame);}}});
  capturer.startCapture(width,height,12);
  SDP offer=new SDP();peer.createOffer(offer,new MediaConstraints());offer.await();if(!alive())return;
  SDP set=new SDP();peer.setLocalDescription(set,offer.description);set.await();
  iceReady.await(3,TimeUnit.SECONDS);if(!alive())return;
  SessionDescription local=peer.getLocalDescription();if(local==null)throw new IOException("Oferta WebRTC não disponível.");
  String answer=new SkydiveAccount(this).negotiate(local.description,width,height);if(!alive())return;
  SDP remote=new SDP();peer.setRemoteDescription(remote,new SessionDescription(SessionDescription.Type.ANSWER,answer));remote.await();
  if(!dcReady.await(20,TimeUnit.SECONDS)||!alive())throw new IOException("Skydive não abriu o canal WebRTC.");
  disableMicHardware();ready=true;sharing=false;mic.setEnabled(false);device.update(token,"Skydive · tela ativa");publishMic();clock=SystemClock.elapsedRealtime();
  if(!initial.trim().isEmpty())send(ProviderClient.obj("type","input.text.append","event_id",UUID.randomUUID().toString(),"submission_id",UUID.randomUUID().toString(),"source","typed","text",initial.substring(0,Math.min(4000,initial.length()))));
 }
 boolean say(String text){if(!ready||!alive()||text.trim().isEmpty()||text.length()>4000)return false;try{return send(ProviderClient.obj("type","input.text.append","event_id",UUID.randomUUID().toString(),"submission_id",UUID.randomUUID().toString(),"source","typed","text",text));}catch(Exception e){return false;}}
 synchronized boolean send(JSONObject o)throws Exception{DataChannel c=channel;if(c==null||c.state()!=DataChannel.State.OPEN||!alive())return false;return c.send(new DataChannel.Buffer(ByteBuffer.wrap(o.toString().getBytes("UTF-8")),false));}
 void receipt(String id,boolean ok)throws Exception{JSONObject item=receipts.get(id);if(item==null){item=ProviderClient.obj("command_id",id,"status",ok?"succeeded":"failed","timestamp",Math.max(0,SystemClock.elapsedRealtime()-clock)*1000);if(!ok)item.put("code","execution_failed");receipts.put(id,item);if(receipts.size()>1500)receipts.remove(receipts.keySet().iterator().next());}long wait=25-(SystemClock.elapsedRealtime()-lastReceipt);if(wait>0)Thread.sleep(wait);if(!send(ProviderClient.obj("type","computer.command.results","event_id",UUID.randomUUID().toString(),"results",ProviderClient.arr(item),"held_modifiers",new JSONArray())))throw new IOException("Falha de confirmação.");lastReceipt=SystemClock.elapsedRealtime();}
 void handle(JSONObject m,long at,long rev)throws Exception{
  if(!alive())return;String kind=m.optString("type");
  if(kind.equals("session.created"))return;
  if(kind.equals("error")){device.update(token,"Skydive sinalizou erro");return;}
  if(kind.equals("memory.update")){JSONObject u=m.optJSONObject("update");if(u!=null){String id=u.optString("update_id");if(!id.isEmpty()&&!memory.containsKey(id)&&memory.size()<64&&u.toString().length()<128000){memory.put(id,u);memoryRevision++;}if(memory.containsKey(id))send(ProviderClient.obj("type","memory.updated","event_id",UUID.randomUUID().toString(),"update_id",id,"revision",memoryRevision,"outcome","committed"));}return;}
  if(kind.equals("memory.attachment.request")){send(ProviderClient.obj("type","memory.attachment.unavailable","event_id",UUID.randomUUID().toString(),"attachment_id",m.optString("attachment_id"),"transfer_id",m.optString("transfer_id")));return;}
  if(!kind.equals("computer.commands"))return;JSONArray updates=m.optJSONArray("updates");if(updates==null||updates.length()>128)return;
  boolean fence=false;
  for(int i=0;i<updates.length()&&alive();i++){JSONObject u=updates.optJSONObject(i);if(u==null||!u.optString("op").equals("ready"))continue;String id=u.optString("command_id");if(id.isEmpty()||id.length()>1024)continue;if(receipts.containsKey(id)){receipt(id,true);continue;}JSONObject b=u.optJSONObject("command");boolean ok=false;if(b!=null){String cmd=b.optString("type");
   if(cmd.equals("computer.ink")){JSONObject ink=b.optJSONObject("ink");if(ink==null)ink=b;String tool=ink.optString("tool",b.optString("tool"));String text=ink.optString("text",b.optString("text"));if((tool.equals("text1")||tool.equals("text"))&&!text.isEmpty()){device.update(token,text.replaceFirst("(?i)^\\[(done|help)\\]","").trim().substring(0,Math.min(text.replaceFirst("(?i)^\\[(done|help)\\]","").trim().length(),200)));ok=true;}}
   else if(cmd.equals("computer.annotations.clear")||cmd.equals("computer.confirm.cancel")||cmd.equals("computer.stop")){ok=true;}
   else if(cmd.equals("computer.hangup")){ok=true;receipt(id,true);requestClose("Sessão concluída.");return;}
   else if(cmd.equals("computer.confirm")){String q=confirmationText(b);ok=confirm(q);}
   else if(!fence&&ready&&sharing&&!checking&&at>=blockedAt&&rev==device.revision&&frameRevision==rev&&SystemClock.elapsedRealtime()-frameAt<2500&&SystemClock.elapsedRealtime()-at<5000){ok=execute(b);if(cmd.equals("computer.scroll")||cmd.equals("computer.drag")||cmd.equals("computer.release"))fence=true;if(device.revision!=rev)fence=true;}
  }
  if(!ok)fence=true;receipt(id,ok);}
 }
 String confirmationText(JSONObject b){StringBuilder text=new StringBuilder();for(String k:new String[]{"title","prompt","text","message","description","action","body","detail","reason"}){String value=b.optString(k,"").replaceAll("[\\p{Cntrl}]"," ").trim();if(!value.isEmpty()&&text.indexOf(value)<0){if(text.length()>0)text.append(" · ");text.append(value);if(text.length()>100)break;}}return text.length()==0?"Permitir ação solicitada?":text.toString();}
 boolean confirm(String text)throws Exception{pendingConfirmation=true;ownerCancelled=false;sharing=false;boolean ok=false;try{ok=device.confirmOwner(token,text.substring(0,Math.min(75,text.length())));}finally{pendingConfirmation=false;}return alive()&&!ownerCancelled&&ok;}
 float axis(Object item,float last,int limit)throws Exception{double val;if(item==null||item==JSONObject.NULL){if(last<0)throw new IOException("posição ausente");val=last;}else if(item instanceof Number)val=((Number)item).doubleValue();else if(item instanceof JSONObject){JSONObject j=(JSONObject)item;if(j.has("absolute"))val=j.getDouble("absolute");else if(j.has("relative")&&last>=0)val=last+j.getDouble("relative");else throw new IOException("posição inválida");}else throw new IOException("posição inválida");if(!Double.isFinite(val)||val<0||val>=limit)throw new IOException("posição fora da tela");return(float)val;}
 float sx(float p){return p*physicalW/width;}float sy(float p){return p*physicalH/height;}
 boolean touch(float x,float y,float x2,float y2,long duration)throws Exception{DiveService.Scene s=device.scene();if(device.restricted(s))return false;String label="";for(DiveService.Item i:s.items)if(i.bounds.contains((int)sx(x),(int)sy(y))&&device.sensitive(i.label)){label=i.label;break;}if(!label.isEmpty()&&!confirm("Autorizar "+label+"?"))return false;if(!alive()||!device.same(s))return false;return device.gesture(token,sx(x),sy(y),sx(x2),sy(y2),duration);}
 boolean execute(JSONObject b)throws Exception{if(device.restricted(device.scene())||!alive())return false;String type=b.optString("type");if(b.optInt("count",1)!=1||b.optInt("clicks",1)!=1)return false;Object modifiers=b.opt("modifiers");if(modifiers!=null&&modifiers!=JSONObject.NULL&&!modifiers.toString().equals("[]")&&!modifiers.toString().isEmpty())return false;
  try{if(type.equals("computer.move")||type.equals("computer.click")){px=axis(b.opt("x"),px,width);py=axis(b.opt("y"),py,height);if(type.equals("computer.move"))return true;return touch(px,py,px,py,b.optString("button","left").equals("right")?700:60);}
   if(type.equals("computer.inspect"))return true;
   if(type.equals("computer.wait")||type.equals("computer.sleep")){Thread.sleep(Math.min(2000,Math.max(0,b.optLong("ms",(long)(b.optDouble("seconds",.25)*1000)))));return alive();}
   if(type.equals("computer.text")){String text=b.optString("text");if(text.isEmpty()||text.length()>4096||text.contains("\u0000"))return false;if(text.startsWith("[[skydive:open:")&&text.endsWith("]]")){String name=text.substring(15,text.length()-2).trim();if(device.sensitive(name)&&!confirm("Abrir "+name+"?"))return false;return device.openApp(name);}return !device.restricted(device.scene())&&device.type(text);}
   if(type.equals("computer.press")||type.equals("computer.hotkey")){String key=b.optString("key",b.optString("name")).toLowerCase(Locale.ROOT);if(key.equals("home"))return device.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME);if(key.equals("back")||key.equals("escape")||key.equals("esc"))return device.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK);if(key.equals("app_switcher")||key.equals("appswitcher"))return device.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_RECENTS);if(key.equals("enter")||key.equals("return"))return confirm("Enviar tecla Enter?")&&device.enter();return false;}
   if(type.equals("computer.scroll")){double dx=b.optDouble("dx",b.optDouble("delta_x",0)),dy=b.optDouble("dy",b.optDouble("delta_y",0));if(dx==0&&dy==0)return false;boolean horizontal=Math.abs(dx)>Math.abs(dy);double d=horizontal?dx:dy;float dist=Math.abs(d)<=3?.09f:Math.abs(d)<=12?.27f:.65f;float x=width*.5f,y=height*.53f,dd=(float)Math.copySign(dist,d);return horizontal?touch(width*(.5f-dd/2),y,width*(.5f+dd/2),y,220):touch(x,height*(.5f-dd/2),x,height*(.5f+dd/2),220);}
   if(type.equals("computer.drag")||type.equals("computer.hold")){JSONObject from=b.optJSONObject("from"),to=b.optJSONObject("to");float x=axis(from==null?null:from.opt("x"),px,width),y=axis(from==null?null:from.opt("y"),py,height);if(to==null&&!b.has("x")&&!b.has("y")){holdX=x;holdY=y;holdStart=SystemClock.elapsedRealtime();return true;}float x2=axis(to==null?b.opt("x"):to.opt("x"),x,width),y2=axis(to==null?b.opt("y"):to.opt("y"),y,height);px=x2;py=y2;return touch(x,y,x2,y2,260);}
   if(type.equals("computer.release")&&holdStart>0){float x2=axis(b.opt("x"),px,width),y2=axis(b.opt("y"),py,height);long ms=Math.min(1200,Math.max(180,SystemClock.elapsedRealtime()-holdStart));holdStart=0;return touch(holdX,holdY,x2,y2,ms);}
  }catch(IOException e){return false;}return false;
 }
 void requestClose(String reason){if(!closed.compareAndSet(false,true))return;sharing=false;ready=false;dcReady.countDown();iceReady.countDown();guardWorker.shutdownNow();micState.forceOff();if(adm!=null)try{adm.setMicrophoneMute(true);}catch(Throwable ignored){}if(active==this)active=null;if(device!=null&&device.alive(token))device.finish(token,reason);commands.shutdownNow();
  setup.execute(()->{try{try{disableMicHardware();}catch(Throwable ignored){}if(channel!=null){channel.unregisterObserver();channel.close();channel.dispose();}if(capturer!=null){try{capturer.stopCapture();}catch(Exception ignored){}capturer.dispose();}if(peer!=null){peer.close();peer.dispose();}if(screen!=null)screen.dispose();if(mic!=null)mic.dispose();if(videoSource!=null)videoSource.dispose();if(audioSource!=null)audioSource.dispose();if(helper!=null)helper.dispose();if(factory!=null)factory.dispose();if(adm!=null){adm.release();adm=null;}if(egl!=null)egl.release();}catch(Throwable ignored){}finally{main.post(()->{stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();});setup.shutdown();}});
 }
 @Override public void onDestroy(){requestClose("Sessão encerrada.");super.onDestroy();}
}
