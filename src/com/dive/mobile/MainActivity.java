package com.dive.mobile;

import android.app.*;
import android.os.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.RecognitionListener;
import android.view.*;
import android.view.animation.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import android.text.*;
import android.text.method.PasswordTransformationMethod;
import java.util.*;
import java.util.concurrent.*;
import java.net.HttpURLConnection;

public class MainActivity extends Activity {
 static final int BG=0xffF7F6F2,WHITE=0xffFFFFFF,INK=0xff171918,MUTED=0xff686D70,BLUE=0xff1762EC,ICE=0xffEAEDEB,LINE=0xffE0E2DE,LIGHT=0xff71BBFF;
 static volatile MainActivity shown;
 SkydiveAccount skydive; volatile SkydiveAccount.Login login; final ExecutorService signInExecutor=Executors.newSingleThreadExecutor(); String liveCommand=""; ProviderClient.Profile pendingConversationProfile; String pendingConversationText=""; int pendingVoiceToken=-1; SpeechRecognizer dictation; AlertDialog voiceDialog;
 ProviderStore store; LinearLayout root,column,nav; ScrollView scroll; EditText task; TextView badge,engine,result; TextView start,stop,micButton; String draft=""; int page=0;volatile int version=0; final ExecutorService work=Executors.newSingleThreadExecutor(); volatile HttpURLConnection pending; volatile int fetchGeneration=0;
 ProviderClient.Profile editing; EditText nameField,urlField,keyField,modelField; Spinner visionSpinner,reasonSpinner,routingSpinner; TextView homeTitle,homeSubtitle,accessButton; TextView capability,fetchBtn,fetchStatus; List<ProviderClient.Model> catalog=new ArrayList<>(); List<String> effortValues=new ArrayList<>(); boolean changing=false;
 int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
 GradientDrawable shape(int c,int radius){GradientDrawable g=new GradientDrawable();g.setColor(c);g.setCornerRadius(dp(radius));return g;}
 GradientDrawable stroke(int c,int radius,int border){GradientDrawable g=shape(c,radius);g.setStroke(dp(1),border);return g;}
 GradientDrawable gradient(int a,int b,int radius){GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{a,b});g.setCornerRadius(dp(radius));return g;}
 TextView txt(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setFontFeatureSettings("kern");t.setIncludeFontPadding(false);return t;}
 TextView bold(String s,int size,int color){TextView t=txt(s,size,color);t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));return t;}
 LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
 LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
 void add(LinearLayout l,View v,int top,int height){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,height<0?height:dp(height));p.topMargin=dp(top);l.addView(v,p);}
 void weight(LinearLayout l,View v,int h,float w,int margin){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,h<0?h:dp(h),w);p.rightMargin=dp(margin);l.addView(v,p);}
 void pad(View v,int h,int vert){v.setPadding(dp(h),dp(vert),dp(h),dp(vert));}
 LinearLayout card(){LinearLayout l=col();pad(l,17,17);l.setBackground(stroke(WHITE,24,LINE));return l;}
 void haptic(View v){v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);}
 void press(View v,Runnable r){v.setClickable(true);v.setFocusable(true);v.setOnTouchListener((q,e)->{if(e.getActionMasked()==MotionEvent.ACTION_DOWN)q.animate().scaleX(.975f).scaleY(.975f).setDuration(90).start();else if(e.getActionMasked()==MotionEvent.ACTION_UP||e.getActionMasked()==MotionEvent.ACTION_CANCEL)q.animate().scaleX(1).scaleY(1).setDuration(140).start();return false;});v.setOnClickListener(q->{haptic(q);r.run();});}
 TextView button(String s,boolean primary,Runnable r){TextView b=bold(s,15,primary?WHITE:INK);b.setGravity(Gravity.CENTER);b.setBackground(new RippleDrawable(ColorStateList.valueOf(primary?0x35FFFFFF:0x251762EC),primary?shape(INK,32):shape(ICE,32),null));b.setMinHeight(dp(46));pad(b,12,12);press(b,r);return b;}
 EditText field(String hint,String value,boolean secret){EditText e=new EditText(this);e.setTextSize(15);e.setTextColor(INK);e.setHintTextColor(MUTED);e.setHint(hint);e.setText(value);e.setSingleLine(true);e.setInputType(secret?android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD:android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);e.setBackground(stroke(0xffFFFFFF,15,LINE));pad(e,13,13);if(secret){e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);e.setSaveEnabled(false);e.setTransformationMethod(PasswordTransformationMethod.getInstance());}return e;}
 void label(LinearLayout l,String s){add(l,bold(s,13,INK),17,-2);}
 void heading(String title,String description){add(column,bold(title,29,INK),5,-2);if(!description.isEmpty())add(column,txt(description,15,MUTED),7,-2);}
 @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);getWindow().setDecorFitsSystemWindows(false);getWindow().setStatusBarColor(Color.TRANSPARENT);getWindow().setNavigationBarColor(Color.TRANSPARENT);getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);store=new ProviderStore(this);skydive=new SkydiveAccount(this);try{render(0);}catch(RuntimeException e){showRecovery(e);}if(getIntent().getBooleanExtra("voice",false))new Handler(Looper.getMainLooper()).postDelayed(()->voice(),300);}
 @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);if(i.getBooleanExtra("voice",false)){render(0);voice();}}
 @Override protected void onResume(){super.onResume();shown=this;refresh();}
 @Override protected void onPause(){closeVoice();super.onPause();if(shown==this)shown=null;}
 @Override protected void onDestroy(){closeVoice();cancelFetch();cancelLogin();signInExecutor.shutdownNow();work.shutdownNow();super.onDestroy();}
 @Override public void onBackPressed(){if(page!=0){render(page==3?1:0);}else super.onBackPressed();}
 void showRecovery(RuntimeException e){LinearLayout l=col();pad(l,24,30);l.setBackgroundColor(BG);add(l,bold("Dive · recuperação",24,INK),14,-2);add(l,txt("A interface não iniciou corretamente ("+e.getClass().getSimpleName()+").",15,MUTED),15,-2);add(l,button("Tentar abrir novamente",true,()->{try{render(0);}catch(RuntimeException err){showRecovery(err);}}),16,54);add(l,button("Acessibilidade",false,()->permission()),10,50);setContentView(l);}
 void cancelFetch(){fetchGeneration++;HttpURLConnection c=pending;if(c!=null)c.disconnect();pending=null;}
 void render(int next){if(page==0&&task!=null)draft=task.getText().toString();if(page==3&&next!=3)cancelFetch();page=next;version++;task=null;badge=null;result=null;engine=null;start=null;stop=null;micButton=null;homeTitle=null;homeSubtitle=null;accessButton=null;
  root=col();root.setFocusableInTouchMode(true);root.setBackgroundColor(BG);root.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets i=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(i.left,i.top,i.right,Math.max(i.bottom,insets.getInsets(WindowInsets.Type.ime()).bottom));return insets;});
  LinearLayout top=row();pad(top,23,12);Glyph mark=new Glyph(this,"dive",INK);top.addView(mark,new LinearLayout.LayoutParams(dp(28),dp(28)));TextView brand=bold("dive / android",18,INK);LinearLayout.LayoutParams br=new LinearLayout.LayoutParams(0,-2,1);br.leftMargin=dp(8);top.addView(brand,br);
  TextView topAction=button(next==3?"Voltar":next==0?"Ajustes":"Início",false,()->render(next==3?1:next==0?2:0));topAction.setTextSize(13);top.addView(topAction,new LinearLayout.LayoutParams(-2,dp(40)));root.addView(top);
  scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setClipToPadding(false);scroll.setVerticalScrollBarEnabled(false);
  FrameLayout width=new FrameLayout(this);column=col();pad(column,22,10);int max=dp(600);FrameLayout.LayoutParams cp=new FrameLayout.LayoutParams(Math.min(getResources().getDisplayMetrics().widthPixels,max),-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL);width.addView(column,cp);scroll.addView(width);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  if(next==0)home();else if(next==1)providers();else if(next==2)settings();else if(next==4)setup();else editor();
  if(next==1||next==2){nav=row();pad(nav,12,7);nav.setBackground(stroke(WHITE,0,LINE));String[] labels={"Início","Provedores","Ajustes"};String[] icons={"home","layers","settings"};for(int j=0;j<3;j++){final int tab=j;LinearLayout item=col();item.setGravity(Gravity.CENTER);item.setBackground(shape(j==next?ICE:WHITE,17));Glyph icon=new Glyph(this,icons[j],j==next?BLUE:MUTED);item.addView(icon,new LinearLayout.LayoutParams(dp(25),dp(25)));TextView t=bold(labels[j],12,j==next?BLUE:MUTED);add(item,t,3,-2);t.setGravity(Gravity.CENTER);press(item,()->render(tab));weight(nav,item,58,1,j==2?0:6);}root.addView(nav);}
  setContentView(root);root.requestFocus();root.requestApplyInsets();column.setAlpha(0);column.setTranslationY(dp(7));column.animate().alpha(1).translationY(0).setDuration(230).setInterpolator(new DecelerateInterpolator()).start();refresh();
 }
 void home(){
  badge=bold("",12,MUTED);add(column,badge,5,-2);
  LinearLayout hero=col();hero.setGravity(Gravity.CENTER);Orb orb=new Orb(this);int available=Math.round(getResources().getDisplayMetrics().heightPixels/getResources().getDisplayMetrics().density);int orbSpace=Math.max(185,Math.min(300,available-410));hero.addView(orb,new LinearLayout.LayoutParams(dp(216),dp(orbSpace)));add(column,hero,10,-2);
  homeTitle=bold("Pronto para agir.",30,INK);add(column,homeTitle,8,-2);homeSubtitle=txt("Diga ou escreva o que você quer fazer no Android.",15,MUTED);add(column,homeSubtitle,8,-2);
  task=field("Ex.: abra o YouTube e procure jazz",draft,false);task.setSingleLine(false);task.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);task.setMinLines(1);task.setMaxLines(3);add(column,task,19,-2);
  LinearLayout actions=row();start=button("Iniciar sessão",true,()->startTask(task.getText().toString()));weight(actions,start,55,1,8);micButton=button("Falar",false,()->voice());weight(actions,micButton,55,.65f,0);add(column,actions,10,-2);
  stop=button("Encerrar sessão",true,()->{DiveService s=DiveService.instance;if(s!=null)s.stop("Interrompido pelo usuário.");refresh();});stop.setBackground(shape(0xffC92D25,32));add(column,stop,10,52);
  accessButton=button("Preparar meu Android",false,()->render(4));add(column,accessButton,10,49);
  LinearLayout line=row();engine=bold("",13,INK);engine.setMaxLines(2);weight(line,engine,-2,1,8);TextView change=bold("Trocar ›",13,BLUE);pad(change,8,12);press(change,()->render(1));line.addView(change);add(column,line,11,-2);
  result=txt("",14,MUTED);result.setTextIsSelectable(true);add(column,result,8,-2);
  TextView footer=txt("Você decide quando o Dive pode agir.",12,MUTED);footer.setGravity(Gravity.CENTER);add(column,footer,14,-2);
 }
 void setup(){
  LinearLayout track=row();for(int i=0;i<3;i++){View bar=new View(this);bar.setBackground(shape(i==0||DiveService.instance!=null?INK:LINE,3));weight(track,bar,4,1,6);}add(column,track,5,5);
  heading("Prepare seu Android","Ative o controle e escolha como o Dive vai pensar.");
  Orb orb=new Orb(this);LinearLayout visual=col();visual.setGravity(Gravity.CENTER);visual.addView(orb,new LinearLayout.LayoutParams(dp(175),dp(180)));add(column,visual,6,-2);
  add(column,bold("01   Permitir acessibilidade",19,INK),10,-2);add(column,txt("Nos ajustes do Android, selecione Dive e ative o serviço.",15,MUTED),8,-2);
  add(column,button("Abrir acessibilidade",true,()->permission()),15,53);
  add(column,bold("02   Escolher um provedor",19,INK),24,-2);add(column,txt("Use sua chave de API ou conecte a conta ChatGPT experimental.",15,MUTED),8,-2);
  add(column,button("Configurar provedor",false,()->render(1)),15,52);
  add(column,button("Voltar ao início",false,()->render(0)),15,52);
 }
 void providers(){
  heading("Provedores","Escolha o motor que executará suas tarefas.");
  LinearLayout local=card();providerRow(local,"Local","Comandos diretos · sem API",store.active.equals("local"),()->{try{store.activate("local");render(1);}catch(Exception e){error(e);}},null);add(column,local,18,-2);
  if(store.failed)add(column,txt("Não foi possível acessar os perfis criptografados. Não sobrescrevemos os dados.",14,0xff9B432C),12,-2);
  for(ProviderClient.Profile p:store.entries){LinearLayout c=card();String desc=p.type+" · "+(p.model.isEmpty()?"Sem modelo":p.model);providerRow(c,p.name,desc,p.id.equals(store.active),()->{try{p.validate();store.activate(p.id);render(1);}catch(Exception ex){edit(p);}},()->edit(p));add(column,c,10,-2);}
  add(column,button("+  Adicionar provedor",true,()->choose()),18,52);
  LinearLayout account=card();add(account,bold("Skydive · conta ChatGPT",19,INK),0,-2);
  add(account,txt(skydive.signed()?"Sessão salva no dispositivo.":"Conecte sua conta pelo navegador para usar o Skydive experimental.",13,MUTED),8,-2);
  if(skydive.signed()){
    add(account,button(store.active.equals("skydive")?"●  Skydive ativo":"Ativar Skydive",true,()->{try{store.activate("skydive");render(1);}catch(Exception ex){error(ex);}}),12,48);
    add(account,button("Desconectar conta",false,()->new AlertDialog.Builder(this).setTitle("Desconectar ChatGPT?").setMessage("Remove as credenciais locais. Você também pode revogar a autorização nas configurações da sua conta.").setNegativeButton("Cancelar",null).setPositiveButton("Desconectar",(d,w)->{if(SkydiveCallService.active!=null)SkydiveCallService.active.requestClose("Conta desconectada.");skydive.logout();try{if(store.active.equals("skydive"))store.activate("local");}catch(Exception e){error(e);}render(1);}).show()),7,46);
  }else{
    add(account,button(login==null?"Conectar conta ChatGPT ↗":"Cancelar autorização",true,()->{if(login!=null){cancelLogin();render(1);}else promptLogin();}),12,48);
  }
  add(account,txt("Integração independente, baseada no Mobile Dive. A autorização pode aparecer como Codex. Não contorna disponibilidade, permissões ou limites da conta.",12,MUTED),12,-2);
  add(column,account,16,-2);

 }
 void providerRow(LinearLayout c,String title,String subtitle,boolean selected,Runnable activate,Runnable edit){LinearLayout l=row();Glyph icon=new Glyph(this,"layers",BLUE);icon.setBackground(shape(ICE,13));l.addView(icon,new LinearLayout.LayoutParams(dp(43),dp(43)));LinearLayout t=col();t.setPadding(dp(12),0,0,0);t.addView(bold(title,17,INK));TextView sub=txt(subtitle,12,MUTED);sub.setMaxLines(2);add(t,sub,5,-2);weight(l,t,-2,1,6);TextView pick=bold(selected?"●":"○",22,selected?BLUE:MUTED);pick.setContentDescription(selected?"Ativo":"Ativar "+title);pad(pick,8,8);press(pick,activate);l.addView(pick);add(c,l,0,-2);press(t,activate);if(edit!=null)add(c,button("Editar configuração",false,edit),12,42);}
 void choose(){String[] choices=ProviderClient.TYPES;new AlertDialog.Builder(this).setTitle("Novo provedor").setItems(choices,(d,w)->{ProviderClient.Profile p=new ProviderClient.Profile();p.type=choices[w];p.name=p.type;p.url=ProviderClient.base(p.type);edit(p);}).show();}
 void edit(ProviderClient.Profile p){DiveService service=DiveService.instance;if(service!=null&&service.running)service.stop("Sessão encerrada para alterar o provedor.");try{editing=ProviderClient.Profile.from(p.json());}catch(Exception e){error(e);return;}catalog.clear();render(3);}
 void editor(){
  heading(editing.type,"Configure a conexão e selecione o modelo.");
  LinearLayout c=card();label(c,"Nome do perfil");nameField=field("Nome",editing.name,false);add(c,nameField,7,-2);
  label(c,"Base URL");urlField=field("https://servidor/v1",editing.url,false);urlField.setEnabled(editing.type.equals("Custom API"));if(!urlField.isEnabled())urlField.setTextColor(MUTED);add(c,urlField,7,-2);
  label(c,"API Key");keyField=field("Insira sua chave",editing.key,true);add(c,keyField,7,-2);
  LinearLayout k=row();TextView reveal=button("Mostrar",false,()->{boolean hidden=keyField.getTransformationMethod()!=null;keyField.setTransformationMethod(hidden?null:PasswordTransformationMethod.getInstance());keyField.setSelection(keyField.length());});weight(k,reveal,42,1,8);String link=ProviderClient.keyUrl(editing.type);if(!link.isEmpty())weight(k,button("Obter chave ↗",false,()->external(link)),42,1.3f,0);add(c,k,8,-2);
  label(c,"Modelo");modelField=field("ID exato do modelo",editing.model,false);add(c,modelField,7,-2);fetchBtn=button("Buscar modelos  ↻",true,()->fetch());add(c,fetchBtn,9,48);fetchStatus=txt("",13,MUTED);add(c,fetchStatus,8,-2);press(fetchStatus,()->{if(!catalog.isEmpty())pickModel();});
  capability=txt("",13,MUTED);add(c,capability,10,-2);
  routingSpinner=null;
  if(editing.type.equals("OpenRouter")){
   label(c,"Roteamento OpenRouter");routingSpinner=spinner(new String[]{"Privado · sem coleta de dados","Padrão · permite provedores com coleta"});routingSpinner.setSelection(editing.routing.equals("standard")?1:0);add(c,routingSpinner,6,50);
   add(c,txt("O modo privado pode excluir modelos gratuitos. O modo padrão permite a política de dados do provedor; só use se concordar. A política da sua conta OpenRouter continua valendo.",13,MUTED),8,-2);
  }
  label(c,"Visão de tela");visionSpinner=spinner(new String[]{"Automático","Ativar captura","Somente árvore da interface"});visionSpinner.setSelection(editing.vision.equals("on")?1:editing.vision.equals("off")?2:0);add(c,visionSpinner,6,49);
  label(c,"Thinking / Reasoning");reasonSpinner=spinner(new String[]{"Automático"});add(c,reasonSpinner,6,49);
  modelField.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int n,int z){}public void onTextChanged(CharSequence s,int a,int b,int count){if(!changing){editing.model=s.toString().trim();editing.capability=null;editing.effort="auto";refreshCaps();}}public void afterTextChanged(Editable e){}});
  TextWatcher invalidateCatalog=new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int x){}public void onTextChanged(CharSequence s,int a,int b,int c){catalog.clear();if(fetchStatus!=null)fetchStatus.setText("");}public void afterTextChanged(Editable e){}};keyField.addTextChangedListener(invalidateCatalog);urlField.addTextChangedListener(invalidateCatalog);refreshCaps();add(c,button("Testar modelo (sem tela)",false,()->testModel()),14,49);add(column,c,14,-2);
  add(column,button("Salvar e ativar",true,()->saveProfile(true)),12,54);add(column,button("Salvar sem ativar",false,()->saveProfile(false)),8,48);
  if(store.find(editing.id)!=null)add(column,button("Excluir perfil",false,()->new AlertDialog.Builder(this).setTitle("Excluir este perfil?").setMessage("A credencial criptografada será removida deste aparelho.").setNegativeButton("Cancelar",null).setPositiveButton("Excluir",(d,w)->{try{store.remove(editing.id);render(1);}catch(Exception ex){error(ex);}}).show()),8,48);
  add(column,txt("As chaves e configurações são criptografadas no dispositivo. Nenhuma credencial é enviada fora do endpoint configurado.",12,MUTED),12,-2);
 }
 Spinner spinner(String[] values){Spinner s=new Spinner(this);s.setBackground(stroke(0xffFFFFFF,15,LINE));pad(s,11,7);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,values);s.setAdapter(a);return s;}
 String effortLabel(String s){switch(s){case "none":return "Desativado";case "minimal":return "Mínimo";case "low":return "Baixo";case "medium":return "Médio";case "high":return "Alto";case "xhigh":return "Muito alto";case "max":return "Máximo";default:return "Automático (provedor)";}}
 void refreshCaps(){if(capability==null||reasonSpinner==null)return;ProviderClient.Model m=editing.info();String vision=m.vision.equals("yes")?"Visão compatível":m.vision.equals("no")?"Somente texto":"Visão não informada";String thinking=m.efforts.isEmpty()?(m.reason.equals("detected")?"Thinking sem seletor documentado":"Thinking não confirmado"):"Thinking disponível";capability.setText(vision+" · "+thinking+(m.reason.equals("metadata")?" (catálogo)":""));effortValues=new ArrayList<>();effortValues.add("auto");effortValues.addAll(m.efforts);String[] labels=new String[effortValues.size()];for(int i=0;i<labels.length;i++)labels[i]=effortLabel(effortValues.get(i));reasonSpinner.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,labels));reasonSpinner.setSelection(Math.max(0,effortValues.indexOf(editing.effort)));reasonSpinner.setEnabled(labels.length>1);}
 void readFields(){editing.name=nameField.getText().toString().trim();if(editing.name.isEmpty())editing.name=editing.type;editing.url=urlField.getText().toString().trim();editing.key=keyField.getText().toString().trim();editing.model=modelField.getText().toString().trim();if(routingSpinner!=null)editing.routing=routingSpinner.getSelectedItemPosition()==1?"standard":"private";editing.vision=new String[]{"auto","on","off"}[Math.max(0,visionSpinner.getSelectedItemPosition())];int pos=reasonSpinner.getSelectedItemPosition();editing.effort=pos>=0&&pos<effortValues.size()?effortValues.get(pos):"auto";}
 void saveProfile(boolean activate){try{readFields();editing.validate();store.put(editing);if(activate)store.activate(editing.id);toast("Perfil salvo.");render(1);}catch(Exception e){error(e);}}
 void testModel(){try{readFields();editing.validate();ProviderClient.Profile p=ProviderClient.Profile.from(editing.json());new AlertDialog.Builder(this).setTitle("Testar "+p.name+"?").setMessage("Envia apenas um pedido de teste, sem sua tela. Pode consumir créditos.").setNegativeButton("Cancelar",null).setPositiveButton("Testar",(d,w)->runModelTest(p)).show();}catch(Exception e){error(e);}}
 <T>T withEditorRetry(int gen,int v,RetryPolicy.Task<T> task)throws Exception{return RetryPolicy.run(task,()->{if(gen!=fetchGeneration||v!=version||Thread.currentThread().isInterrupted())throw new InterruptedException("Cancelado.");},ms->{long end=SystemClock.elapsedRealtime()+ms;while(gen==fetchGeneration&&v==version&&SystemClock.elapsedRealtime()<end)Thread.sleep(Math.min(200,Math.max(1,end-SystemClock.elapsedRealtime())));},(n,ms,error)->runOnUiThread(()->{if(gen==fetchGeneration&&v==version)fetchStatus.setText("Falha · nova tentativa "+n+"/5 em "+((ms+999)/1000)+"s");}));}
 void runModelTest(ProviderClient.Profile p){cancelFetch();int gen=fetchGeneration,v=version;fetchBtn.setEnabled(false);fetchStatus.setText("Enviando teste real ao modelo…");work.execute(()->{String status;try{withEditorRetry(gen,v,()->ProviderClient.test(p,c->{if(gen!=fetchGeneration){if(c!=null)c.disconnect();throw new java.io.IOException("Cancelado.");}pending=c;}));status="Conexão OK · o modelo respondeu.";}catch(Exception e){status="Teste falhou · "+message(e);}final String result=status;runOnUiThread(()->{if(gen!=fetchGeneration||v!=version)return;fetchStatus.setText(result);fetchBtn.setEnabled(true);new AlertDialog.Builder(this).setTitle("Resultado do teste").setMessage(result).setPositiveButton("OK",null).show();});});}
 void fetch(){readFields();cancelFetch();int generation=fetchGeneration,view=version;ProviderClient.Profile p;try{p=ProviderClient.Profile.from(editing.json());p.endpoint();if(p.key.isEmpty())throw new Exception("Informe a chave de API.");}catch(Exception e){error(e);return;}fetchBtn.setEnabled(false);fetchBtn.setText("Buscando…");fetchStatus.setText("Consultando o catálogo do provedor.");
  work.execute(()->{try{List<ProviderClient.Model> list=withEditorRetry(generation,view,()->ProviderClient.fetch(p,c->{if(generation!=fetchGeneration){if(c!=null)c.disconnect();throw new java.io.IOException("Cancelado.");}pending=c;}));runOnUiThread(()->{if(generation!=fetchGeneration||view!=version)return;fetchBtn.setEnabled(true);fetchBtn.setText("Buscar modelos  ↻");if(!p.key.equals(keyField.getText().toString().trim())||!p.url.equals(urlField.getText().toString().trim())){fetchStatus.setText("Configuração mudou. Busque novamente.");return;}catalog=list;fetchStatus.setText(list.size()+" modelos encontrados. Toque para selecionar.");if(!list.isEmpty())pickModel();else fetchStatus.setText("Nenhum modelo de texto compatível listado.");});}catch(Exception e){runOnUiThread(()->{if(view!=version||generation!=fetchGeneration)return;fetchBtn.setEnabled(true);fetchBtn.setText("Buscar modelos  ↻");fetchStatus.setText("Falha na consulta. "+message(e));});}});
 }
 void pickModel(){LinearLayout layout=col();pad(layout,17,10);EditText search=field("Pesquisar pelo ID…",editing.model,false);add(layout,search,0,47);ListView list=new ListView(this);list.setDividerHeight(0);add(layout,list,10,330);ArrayList<ProviderClient.Model> filtered=new ArrayList<>(catalog);ArrayList<String> labels=new ArrayList<>();ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_list_item_1,labels);list.setAdapter(adapter);
  Runnable update=()->{String q=search.getText().toString().toLowerCase(Locale.ROOT);filtered.clear();labels.clear();for(ProviderClient.Model m:catalog)if((m.id+" "+m.name).toLowerCase(Locale.ROOT).contains(q)){filtered.add(m);labels.add(m.id+(m.vision.equals("yes")?"  · visão":"")+(m.isReasoning()?"  · thinking":""));}adapter.notifyDataSetChanged();};update.run();
  AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Selecionar modelo").setView(layout).setNegativeButton("Cancelar",null).create();list.setOnItemClickListener((a,v,pos,id)->{ProviderClient.Model m=filtered.get(pos);editing.capability=m;editing.model=m.id;editing.effort="auto";changing=true;modelField.setText(m.id);changing=false;refreshCaps();fetchStatus.setText("Modelo selecionado no catálogo.");dialog.dismiss();});search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int x){}public void onTextChanged(CharSequence s,int a,int b,int c){update.run();}public void afterTextChanged(Editable e){}});dialog.show();}
 void settings(){heading("Ajustes","Controle, privacidade e atalhos.");LinearLayout c=card();add(c,bold("Acessibilidade",18,INK),0,-2);add(c,txt(DiveService.instance!=null?"Serviço conectado ao Android.":"O serviço está desativado.",14,MUTED),8,-2);add(c,button("Gerenciar acessibilidade",true,()->permission()),12,48);add(column,c,18,-2);
  LinearLayout quick=card();add(quick,bold("Atalho rápido",18,INK),0,-2);add(quick,txt("Adicione o bloco Dive às Configurações rápidas. Toque para ditar uma tarefa; toque novamente durante a execução para parar.",14,MUTED),8,-2);if(Build.VERSION.SDK_INT>=33)add(quick,button("Adicionar atalho",false,()->{try{StatusBarManager b=getSystemService(StatusBarManager.class);b.requestAddTileService(new ComponentName(this,DiveTile.class),"Dive",android.graphics.drawable.Icon.createWithResource(this,R.drawable.dive_icon),getMainExecutor(),x->toast(x==2?"Atalho adicionado.":"Confira as Configurações rápidas."));}catch(Exception e){toast("Edite manualmente os blocos de Configurações rápidas.");}}),12,48);add(column,quick,12,-2);
  LinearLayout privacy=card();add(privacy,bold("Privacidade",18,INK),0,-2);add(privacy,txt("O serviço só lê a tela após iniciar uma tarefa. O provedor ativo recebe os dados necessários; a voz usa o reconhecedor Android. Pare antes de abrir informação sensível.",14,MUTED),8,-2);add(privacy,txt("Credenciais protegidas por Android Keystore. Redirecionamentos e HTTP não criptografado são bloqueados.",13,MUTED),12,-2);add(column,privacy,12,-2);add(column,txt("Dive 6.0 · Android 11+ · projeto independente",12,MUTED),18,-2);
 }
 void permission(){new AlertDialog.Builder(this).setTitle("Controle do dispositivo").setMessage("O Dive usa o AccessibilityService para ler a interface e realizar gestos a seu pedido. Em Android 13+, se o sistema bloquear o serviço instalado externamente, abra as informações do app e permita configurações restritas somente se confiar neste APK.").setNegativeButton("Cancelar",null).setPositiveButton("Abrir ajustes",(d,w)->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))).show();}
 void refresh(){DiveService device=DiveService.instance;boolean ready=device!=null,running=ready&&device.running,continuous=ready&&device.hasConversation();ConversationVoiceService cv=ConversationVoiceService.active;
  if(badge!=null){badge.setText(running?"●  Sessão ativa":ready?"●  Android conectado":"○  Controle desativado");badge.setTextColor(running?0xffBF392F:ready?0xff39775C:MUTED);}
  SkydiveCallService live=SkydiveCallService.active;
  if(homeTitle!=null)homeTitle.setText(running?(live!=null?(live.micIsOn()?"Escutando":"Tela ativa"):continuous?(device.conversationBusy()?"Em andamento":cv!=null&&cv.enabled?"Escutando":"Conversa ativa"):"Em andamento"):"Pronto para agir.");
  if(micButton!=null){micButton.setText(live!=null?(live.micIsPending()?"Aguarde":live.micIsOn()?"Mic ligado":"Ligar mic"):continuous?(cv!=null&&cv.enabled?"Pausar mic":"Ligar mic"):"Falar");micButton.setEnabled(live==null||live.ready&&!live.micIsPending());}
  if(homeSubtitle!=null)homeSubtitle.setText(running?device.sessionStatus:"Diga ou escreva o que você quer fazer no Android.");
  if(engine!=null){ProviderClient.Profile p=store.selected();engine.setText(continuous?device.conversationName()+" · conversa":store.active.equals("skydive")?"ChatGPT · Skydive":p==null?"Modo local":p.name+" · "+p.model);}
  if(stop!=null)stop.setVisibility(running?View.VISIBLE:View.GONE);
  if(start!=null){start.setText(continuous||running&&live!=null?"Responder":store.selected()!=null?"Iniciar conversa":"Iniciar sessão");start.setEnabled(!running||live!=null||continuous&&!device.conversationBusy());start.setAlpha(start.isEnabled()?1f:.5f);}
  if(accessButton!=null)accessButton.setVisibility(ready?View.GONE:View.VISIBLE);if(result!=null){result.setText(ready?(continuous?device.conversationHistory():device.lastResult):"");result.setVisibility(result.length()>0?View.VISIBLE:View.GONE);}
 }
 void cancelLogin(){SkydiveAccount.Login l=login;login=null;if(l!=null)l.close();}
 void promptLogin(){new AlertDialog.Builder(this).setTitle("Conectar Skydive experimental").setMessage("O Mobile Dive utiliza o fluxo público de autorização do Codex e o serviço Skydive. Esta adaptação não é uma integração oficial de parceiros. O navegador abrirá auth.openai.com; a tela de consentimento pode identificar o Codex. Continue apenas se reconhecer o pedido. Nunca informe sua senha diretamente ao Dive.").setNegativeButton("Cancelar",null).setPositiveButton("Abrir navegador",(d,w)->loginBrowser()).show();}
 void loginBrowser(){if(login!=null)return;try{SkydiveAccount.Login l=new SkydiveAccount.Login();login=l;String url=l.url();render(1);signInExecutor.execute(()->{try{String code=l.await();if(login!=l)return;skydive.exchange(code,l.verifier);if(login!=l){skydive.logout();return;}store.activate("skydive");runOnUiThread(()->{if(login==l){login=null;toast("Conta conectada.");render(1);}});}catch(Exception e){runOnUiThread(()->{if(login==l){login=null;render(1);error(e);}});}finally{l.close();}});external(url);}catch(Exception e){cancelLogin();error(e);}}
 void startLive(String q){if(DiveService.instance==null){permission();return;}if(!skydive.signed()){render(1);promptLogin();return;}if(SkydiveCallService.active!=null){toast("O Skydive já está conectado.");return;}liveCommand=q;new AlertDialog.Builder(this).setTitle("Iniciar Skydive ao vivo").setMessage("O serviço da OpenAI receberá a tela em tempo real. O microfone começa desligado; toque no ícone do microfone no painel flutuante para transmitir voz e toque novamente para desligá-lo. O Dive executará ações através da acessibilidade. Evite informações privadas e encerre a sessão pelo botão flutuante ou notificação. A integração experimental depende do acesso da sua conta.").setNegativeButton("Cancelar",null).setPositiveButton("Compartilhar e iniciar",(d,w)->{if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=android.content.pm.PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},35);else projectionPrompt();}).show();}
 void projectionPrompt(){try{android.media.projection.MediaProjectionManager m=getSystemService(android.media.projection.MediaProjectionManager.class);Intent i;if(Build.VERSION.SDK_INT>=34)i=m.createScreenCaptureIntent(android.media.projection.MediaProjectionConfig.createConfigForDefaultDisplay());else i=m.createScreenCaptureIntent();startActivityForResult(i,36);}catch(Exception e){toast("Captura de tela não disponível.");}}
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);boolean granted=g.length>0&&g[0]==android.content.pm.PackageManager.PERMISSION_GRANTED;
  if(r==35){if(granted)projectionPrompt();else toast("Autorize o microfone para poder ativá-lo durante a sessão ao vivo.");}
  else if(r==37){if(granted)voice();else toast("Permissão do microfone negada.");}
  else if(r==38){ProviderClient.Profile profile=pendingConversationProfile;String q=pendingConversationText;int token=pendingVoiceToken;pendingConversationProfile=null;pendingConversationText="";pendingVoiceToken=-1;
   if(profile!=null){if(!granted)toast("Microfone negado · conversa por texto.");beginApiConversation(profile,q,granted);}
   else if(granted){DiveService d=DiveService.instance;if(d!=null&&d.conversationId()==token)enableApiVoice(token);}
   else toast("Permissão do microfone negada.");
  }
 }
 void apiDialog(ProviderClient.Profile profile,String q){try{profile.validate();}catch(Exception e){error(e);render(1);return;}
  String route=profile.type.equals("OpenRouter")&&profile.routing.equals("standard")?" O roteamento padrão pode permitir armazenamento pelo provedor.":"";
  String data=profile.visual()?"capturas e controles visíveis":"rótulos e posições dos controles, sem imagens";
  new AlertDialog.Builder(this).setTitle("Conversa contínua · "+profile.name).setMessage("A sessão permanece ativa até você encerrar, mantém as últimas mensagens e usa "+data+" quando a tela está disponível. A API pode cobrar por requisição, inclusive novas tentativas. O modo por voz usa reconhecimento Android e fala da resposta, retomando o microfone entre turnos. Pause ou encerre pelo painel. Não exponha dados privados."+route)
   .setNegativeButton("Cancelar",null).setNeutralButton("Só texto",(d,w)->beginApiConversation(profile,q,false)).setPositiveButton("Com voz",(d,w)->{if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)==android.content.pm.PackageManager.PERMISSION_GRANTED)beginApiConversation(profile,q,true);else{pendingConversationProfile=profile;pendingConversationText=q;pendingVoiceToken=-1;requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},38);}}).show();
 }
 void beginApiConversation(ProviderClient.Profile profile,String q,boolean voice){
  DiveService d=DiveService.instance;if(d==null){permission();return;}
  try{profile.validate();ProviderClient.Profile frozen=ProviderClient.Profile.from(profile.json());int token=d.beginConversation(frozen);
   if(!q.trim().isEmpty())d.submitConversation(q);
   if(voice)enableApiVoice(token);else moveTaskToBack(true);if(task!=null)task.setText("");refresh();
  }catch(Exception e){error(e);}
 }
 void enableApiVoice(int token){
  try{startForegroundService(new Intent(this,ConversationVoiceService.class).putExtra("token",token));
   new Handler(Looper.getMainLooper()).postDelayed(()->{if(DiveService.instance!=null&&DiveService.instance.conversationId()==token){moveTaskToBack(true);refresh();}},200);
  }catch(Exception e){toast("Não foi possível ativar voz; a conversa por texto continua.");}
 }
 void startTask(String command){command=command.trim();DiveService s=DiveService.instance;SkydiveCallService call=SkydiveCallService.active;
  if(s==null){permission();return;}
  if(s.hasConversation()){if(command.isEmpty()){toast("Escreva uma mensagem.");return;}if(s.submitConversation(command)){if(task!=null)task.setText("");((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(root.getWindowToken(),0);moveTaskToBack(true);refresh();}else toast("Aguarde a resposta atual.");return;}
  if(call!=null){if(call.say(command)){task.setText("");moveTaskToBack(true);}else toast("A sessão está conectando ou o comando está vazio.");return;}
  if(store.active.equals("skydive")){startLive(command);return;}
  ProviderClient.Profile profile=store.selected();if(profile!=null){apiDialog(profile,command);return;}
  if(command.isEmpty()){toast("Descreva uma tarefa.");return;}
  ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(root.getWindowToken(),0);moveTaskToBack(true);s.begin(command,null);refresh();
 }
 void closeVoice(){SpeechRecognizer r=dictation;dictation=null;if(r!=null){try{r.cancel();r.destroy();}catch(Exception ignored){}}AlertDialog d=voiceDialog;voiceDialog=null;if(d!=null&&d.isShowing())d.dismiss();}
 void voice(){
  DiveService d=DiveService.instance;SkydiveCallService live=SkydiveCallService.active;
  if(live!=null){live.toggleMic();return;}
  if(d!=null&&d.hasConversation()){ConversationVoiceService v=ConversationVoiceService.active;if(v!=null){v.toggle();refresh();return;}int token=d.conversationId();new AlertDialog.Builder(this).setTitle("Ativar conversa por voz").setMessage("O reconhecimento Android escutará entre respostas até você pausar ou encerrar.").setNegativeButton("Cancelar",null).setPositiveButton("Ativar",(a,b)->{if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)==android.content.pm.PackageManager.PERMISSION_GRANTED)enableApiVoice(token);else{pendingVoiceToken=token;pendingConversationProfile=null;requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},38);}}).show();return;}
  if(store.active.equals("skydive")){startLive("");return;}
  if(store.selected()!=null){apiDialog(store.selected(),"");return;}
  if(page!=0)render(0);
  if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=android.content.pm.PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},37);return;}
  closeVoice();
  if(!SpeechRecognizer.isRecognitionAvailable(this)){toast("Reconhecimento Android indisponível; use texto.");return;}
  try{
   SpeechRecognizer rec=SpeechRecognizer.createSpeechRecognizer(this);dictation=rec;
   LinearLayout content=col();pad(content,20,14);
   TextView state=bold("Microfone desligado",15,MUTED);add(content,state,0,-2);
   EditText words=field("Sua transcrição…","",false);words.setSingleLine(false);words.setMinLines(2);add(content,words,13,-2);
   final boolean[] recording={false},finishing={false};
   TextView record=button("Gravar voz",true,()->{
    if(recording[0]||finishing[0]||dictation!=rec)return;
    recording[0]=true;state.setText("●  Ouvindo…");state.setTextColor(0xffC92D25);
    try{rec.startListening(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE,"pt-BR").putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true));}catch(Exception ex){recording[0]=false;state.setText("Microfone indisponível. Tente novamente.");state.setTextColor(MUTED);}
   });add(content,record,12,49);
   TextView end=button("Parar gravação",false,()->{if(recording[0]&&dictation==rec){recording[0]=false;finishing[0]=true;state.setText("Finalizando transcrição…");state.setTextColor(MUTED);try{rec.stopListening();}catch(Exception e){finishing[0]=false;state.setText("Microfone desligado");}}});add(content,end,7,48);
   rec.setRecognitionListener(new RecognitionListener(){
    public void onReadyForSpeech(Bundle p){if(dictation==rec&&recording[0])state.setText("●  Ouvindo…");}
    public void onBeginningOfSpeech(){}public void onRmsChanged(float rms){}public void onBufferReceived(byte[] b){}public void onEvent(int i,Bundle b){}
    public void onEndOfSpeech(){if(dictation==rec){state.setText("Finalizando transcrição…");state.setTextColor(MUTED);recording[0]=false;finishing[0]=true;}}
    public void onError(int code){if(dictation!=rec)return;recording[0]=false;finishing[0]=false;state.setText("Microfone desligado · tente novamente");state.setTextColor(MUTED);}
    public void onPartialResults(Bundle results){if(dictation==rec){ArrayList<String> r=results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);if(r!=null&&!r.isEmpty())words.setText(r.get(0));}}
    public void onResults(Bundle results){if(dictation!=rec)return;recording[0]=false;finishing[0]=false;ArrayList<String> r=results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);if(r!=null&&!r.isEmpty())words.setText(r.get(0));state.setText("Microfone desligado");state.setTextColor(MUTED);}
   });
   AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Comando por voz").setView(content).setNegativeButton("Cancelar",null).setPositiveButton("Usar comando",null).create();voiceDialog=dialog;
   dialog.setOnDismissListener(dismissed->{if(voiceDialog==dialog){voiceDialog=null;SpeechRecognizer current=dictation;dictation=null;if(current!=null){try{current.cancel();current.destroy();}catch(Exception ignored){}}}});
   dialog.show();dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{String q=words.getText().toString().trim();if(recording[0]||finishing[0]){toast("Pare a gravação e aguarde a transcrição.");return;}if(q.isEmpty()){toast("Grave ou escreva um comando.");return;}closeVoice();if(task!=null)task.setText(q);startTask(q);});
  }catch(Exception e){closeVoice();toast("Reconhecimento indisponível; use texto.");}
 }
 @Override protected void onActivityResult(int r,int c,Intent i){super.onActivityResult(r,c,i);if(r==36){if(c==RESULT_OK&&i!=null){try{Intent call=new Intent(this,SkydiveCallService.class).putExtra("projection",i).putExtra("command",liveCommand);startForegroundService(call);new Handler(Looper.getMainLooper()).postDelayed(new Runnable(){int tries=0;public void run(){if(SkydiveCallService.active!=null){moveTaskToBack(true);refresh();}else if(++tries<20)new Handler(Looper.getMainLooper()).postDelayed(this,100);}},100);}catch(Exception e){error(e);}}else toast("Compartilhamento cancelado.");return;}if(r==19&&c==RESULT_OK&&i!=null){ArrayList<String> words=i.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);if(words!=null&&!words.isEmpty()){if(page!=0)render(0);task.setText(words.get(0));startTask(words.get(0));}}}
 void external(String url){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception e){toast("Navegador não disponível.");}}
 String message(Exception e){String s=e.getMessage();return s!=null&&s.length()<200?s:"Verifique conexão e configuração.";}
 void error(Exception e){new AlertDialog.Builder(this).setTitle("Não foi possível continuar").setMessage(message(e)).setPositiveButton("OK",null).show();}
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 static final class Glyph extends View {
  final String kind;final int color;final Paint p=new Paint(3);
  Glyph(Context c,String kind,int color){super(c);this.kind=kind;this.color=color;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
  @Override protected void onDraw(Canvas c){super.onDraw(c);c.save();float size=Math.min(getWidth(),getHeight());c.translate((getWidth()-size)/2,(getHeight()-size)/2);c.scale(size/40,size/40);p.setColor(color);p.setStrokeWidth(2.2f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setStyle(Paint.Style.STROKE);Path path=new Path();
   if(kind.equals("dive")){p.setStyle(Paint.Style.FILL);c.drawRoundRect(1,1,39,39,12,12,p);p.setColor(Color.WHITE);path.moveTo(9,13);path.lineTo(20,29);path.lineTo(31,13);path.lineTo(25,13);path.lineTo(20,21);path.lineTo(15,13);path.close();c.drawPath(path,p);}
   else if(kind.equals("home")){path.moveTo(7,19);path.lineTo(20,8);path.lineTo(33,19);path.lineTo(30,19);path.lineTo(30,32);path.lineTo(10,32);path.lineTo(10,19);c.drawPath(path,p);c.drawRoundRect(17,23,23,32,1,1,p);}
   else if(kind.equals("layers")){path.moveTo(6,15);path.lineTo(20,7);path.lineTo(34,15);path.lineTo(20,23);path.close();c.drawPath(path,p);path.reset();path.moveTo(6,22);path.lineTo(20,30);path.lineTo(34,22);c.drawPath(path,p);path.reset();path.moveTo(6,29);path.lineTo(20,36);path.lineTo(34,29);c.drawPath(path,p);}
   else{c.drawCircle(20,20,11,p);c.drawCircle(20,20,4,p);for(int i=0;i<8;i++){c.save();c.rotate(i*45,20,20);c.drawLine(20,5,20,9,p);c.restore();}}c.restore();}
 }
 static final class Orb extends View {
  final Paint p=new Paint(3);final long born=SystemClock.uptimeMillis();
  Orb(Context c){super(c);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
  @Override protected void onDraw(Canvas c){float w=getWidth(),h=getHeight(),x=w/2,y=h/2,r=Math.min(w,h)*.33f;float t=(SystemClock.uptimeMillis()-born)/1100f;boolean anim=android.animation.ValueAnimator.areAnimatorsEnabled();if(!anim)t=0;
   r=Math.min(w,h)*.42f;Path form=new Path();for(int k=0;k<=120;k++){double angle=k*Math.PI*2/120;float rr=r*(1+.05f*(float)Math.sin(angle*5+t*.8)+.035f*(float)Math.cos(angle*3-t*.7));float px=x+rr*(float)Math.cos(angle),py=y+rr*(float)Math.sin(angle);if(k==0)form.moveTo(px,py);else form.lineTo(px,py);}form.close();
   p.setStyle(Paint.Style.FILL);p.setShader(new LinearGradient(x-r,y-r,x+r,y+r,new int[]{0xff8FEDEB,0xff35BEED,0xff1768E4,0xff1550CC},null,Shader.TileMode.CLAMP));c.drawPath(form,p);p.setShader(null);
   p.setShader(new RadialGradient(x-r*.42f,y-r*.5f,r*1.2f,new int[]{0x88FFFFFF,0x00FFFFFF},null,Shader.TileMode.CLAMP));c.drawPath(form,p);p.setShader(null);
   p.setColor(Color.WHITE);p.setStrokeWidth(r*.11f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setStyle(Paint.Style.STROKE);Path wave=new Path();wave.moveTo(x-r*.43f,y-r*.16f);wave.cubicTo(x-r*.19f,y-r*.40f,x-r*.19f,y+r*.35f,x+r*.03f,y+r*.22f);wave.cubicTo(x+r*.18f,y+r*.13f,x+r*.22f,y-r*.26f,x+r*.43f,y-r*.22f);c.drawPath(wave,p);p.setStyle(Paint.Style.FILL);
   if(anim&&isShown())postInvalidateDelayed(33);}
 }
}
