package com.dive.mobile;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.os.*;
import android.speech.*;
import java.util.ArrayList;

/** Explicitly enabled, foreground speech recognition for API conversations.
 * No raw audio is sent to an LLM. Recognition is turn based and never overlaps TTS. */
public final class ConversationVoiceService extends Service {
 static volatile ConversationVoiceService active;
 static final String TOGGLE="com.dive.mobile.API_VOICE_TOGGLE",STOP="com.dive.mobile.API_VOICE_STOP";
 final Handler main=new Handler(Looper.getMainLooper());
 private DiveService device;private int token=-1;
 volatile boolean enabled=false,listening=false;volatile String status="Microfone desligado";
 private SpeechRecognizer rec;private int epoch=0,errors=0;private boolean closing=false;
 private long lastSpeech=0;private boolean preferOnDevice=true;
 private final Runnable arm=this::listen;
 @Override public IBinder onBind(Intent i){return null;}
 @Override public int onStartCommand(Intent i,int flags,int startId){
  if(i==null){shutdown();return START_NOT_STICKY;}
  if(STOP.equals(i.getAction())){if(device!=null&&device.conversationId()==token)device.stop("Conversa encerrada.");shutdown();return START_NOT_STICKY;}
  if(TOGGLE.equals(i.getAction())){if(active==this)toggle();else stopSelf();return START_NOT_STICKY;}
  DiveService d=DiveService.instance;int requested=i.getIntExtra("token",-1);
  if(d==null||!d.hasConversation()||d.conversationId()!=requested){stopSelf();return START_NOT_STICKY;}
  if(active==this&&token==requested){setEnabled(true);return START_NOT_STICKY;}
  device=d;token=requested;closing=false;
  try{startForeground(52,notification(),ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);}
  catch(Exception e){device.voiceStatus("Microfone indisponível; use texto.");shutdown();return START_NOT_STICKY;}
  active=this;setEnabled(true);return START_NOT_STICKY;
 }
 private Notification notification(){
  NotificationManager nm=getSystemService(NotificationManager.class);
  nm.createNotificationChannel(new NotificationChannel("dive_conversation","Conversa por voz",NotificationManager.IMPORTANCE_LOW));
  PendingIntent toggle=PendingIntent.getService(this,54,new Intent(this,ConversationVoiceService.class).setAction(TOGGLE),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  PendingIntent stop=PendingIntent.getService(this,55,new Intent(this,ConversationVoiceService.class).setAction(STOP),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  PendingIntent open=PendingIntent.getActivity(this,56,new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  return new Notification.Builder(this,"dive_conversation").setContentTitle("Dive · conversa contínua").setContentText(status).setSmallIcon(android.R.drawable.ic_btn_speak_now).setOngoing(true).setOnlyAlertOnce(true).setContentIntent(open).addAction(new Notification.Action.Builder(null,enabled?"Pausar mic":"Ligar mic",toggle).build()).addAction(new Notification.Action.Builder(null,"Encerrar",stop).build()).build();
 }
 private boolean valid(){return !closing&&device!=null&&device.hasConversation()&&device.conversationId()==token;}
 void toggle(){main.post(()->setEnabled(!enabled));}
 void turnStarted(){main.post(()->{if(valid()){cancelRecognizer();if(enabled)publish("Voz ativa · aguardando resposta");}});}
 void turnFinished(){main.post(()->{if(valid()&&enabled){lastSpeech=SystemClock.elapsedRealtime();schedule(220);}});}
 private void setEnabled(boolean value){
  if(!valid()){shutdown();return;}
  enabled=value;errors=0;cancelRecognizer();
  if(!enabled){publish("Microfone desligado");return;}
  lastSpeech=SystemClock.elapsedRealtime();if(device.conversationBusy())publish("Voz ativa · aguardando resposta");else schedule(80);
 }
 private void publish(String s){status=s;if(device!=null&&valid()){device.voiceStatus(s);try{getSystemService(NotificationManager.class).notify(52,notification());}catch(Exception ignored){}}}
 private void schedule(long delay){main.removeCallbacks(arm);if(enabled&&valid())main.postDelayed(arm,delay);}
 private void cancelRecognizer(){
  main.removeCallbacks(arm);epoch++;listening=false;SpeechRecognizer r=rec;rec=null;
  if(r!=null)try{r.cancel();r.destroy();}catch(Exception ignored){}
 }
 private void listen(){
  if(!valid()){shutdown();return;}if(!enabled||device.conversationBusy())return;
  if(SystemClock.elapsedRealtime()-lastSpeech>5*60*1000L){enabled=false;cancelRecognizer();publish("Microfone pausado por inatividade");return;}
  if(!device.voiceSafe()){enabled=false;cancelRecognizer();publish("Microfone pausado · tela sensível ou bloqueada");return;}
  if(!SpeechRecognizer.isRecognitionAvailable(this)){enabled=false;publish("Reconhecimento Android indisponível");return;}
  cancelRecognizer();final int e=epoch;
  try{
   SpeechRecognizer next;
   if(preferOnDevice&&Build.VERSION.SDK_INT>=31&&SpeechRecognizer.isOnDeviceRecognitionAvailable(this))next=SpeechRecognizer.createOnDeviceSpeechRecognizer(this);else next=SpeechRecognizer.createSpeechRecognizer(this);
   rec=next;
   next.setRecognitionListener(new RecognitionListener(){
    boolean current(){return e==epoch&&rec==next&&enabled&&valid();}
    public void onReadyForSpeech(Bundle params){if(current()){listening=true;publish("Ouvindo · fale naturalmente");}}
    public void onBeginningOfSpeech(){if(current()){lastSpeech=SystemClock.elapsedRealtime();publish("Ouvindo sua voz…");}}
    public void onRmsChanged(float r){}public void onBufferReceived(byte[] b){}public void onEvent(int type,Bundle params){}
    public void onEndOfSpeech(){if(current()){listening=false;publish("Transcrevendo…");}}
    public void onPartialResults(Bundle r){}
    public void onResults(Bundle result){if(!current())return;ArrayList<String> words=result.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);String q=words==null||words.isEmpty()?"":words.get(0).trim();cancelRecognizer();errors=0;if(!q.isEmpty()&&device.voiceSafe()){lastSpeech=SystemClock.elapsedRealtime();if(device.submitConversation(q)){publish("Voz ativa · aguardando resposta");return;}}schedule(450);}
    public void onError(int code){if(!current())return;cancelRecognizer();
     if(code==SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS){enabled=false;publish("Permissão de microfone necessária");return;}
     if(code==SpeechRecognizer.ERROR_NO_MATCH||code==SpeechRecognizer.ERROR_SPEECH_TIMEOUT){schedule(550);return;}
     if(preferOnDevice&&(code==SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED||code==SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE)){preferOnDevice=false;schedule(350);return;}
     if(++errors>=5){enabled=false;publish("Falha na voz · toque no mic para tentar novamente");return;}publish("Reconectando reconhecimento "+errors+"/5");schedule(Math.min(8000,600L<<errors));
    }
   });
   Intent in=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE,"pt-BR").putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,false);
   publish("Preparando microfone…");next.startListening(in);
   main.postDelayed(()->{if(e==epoch&&rec==next&&enabled&&valid()){cancelRecognizer();schedule(500);}},30000);
   main.postDelayed(new Runnable(){public void run(){if(e!=epoch||rec!=next||!enabled||!valid())return;if(!device.voiceSafe()){enabled=false;cancelRecognizer();publish("Microfone pausado · tela sensível ou bloqueada");return;}main.postDelayed(this,1000);}},1000);
  }catch(Exception failure){cancelRecognizer();if(++errors>=5){enabled=false;publish("Microfone indisponível · toque para tentar");}else schedule(Math.min(8000,600L<<errors));}
 }
 void shutdown(){main.post(()->{if(closing)return;closing=true;enabled=false;cancelRecognizer();if(active==this)active=null;try{stopForeground(STOP_FOREGROUND_REMOVE);}catch(Exception ignored){}stopSelf();});}
 @Override public void onDestroy(){closing=true;enabled=false;cancelRecognizer();if(active==this)active=null;super.onDestroy();}
}
