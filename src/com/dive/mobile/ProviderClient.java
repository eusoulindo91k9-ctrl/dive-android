package com.dive.mobile;
import org.json.*;
import java.io.*;
import java.net.*;
import java.util.*;

/** Provider protocols use only documented HTTPS APIs. No browser tokens/cookies. */
final class ProviderClient {
 static final String[] TYPES={"OpenAI","OpenRouter","Anthropic","Gemini","DeepSeek","Custom API"};
 static String base(String type){switch(type){case "OpenAI":return "https://api.openai.com/v1";case "OpenRouter":return "https://openrouter.ai/api/v1";case "Anthropic":return "https://api.anthropic.com/v1";case "Gemini":return "https://generativelanguage.googleapis.com/v1beta";case "DeepSeek":return "https://api.deepseek.com";default:return "";}}
 static String keyUrl(String type){switch(type){case "OpenAI":return "https://platform.openai.com/api-keys";case "OpenRouter":return "https://openrouter.ai/keys";case "Anthropic":return "https://platform.claude.com/settings/keys";case "Gemini":return "https://aistudio.google.com/apikey";case "DeepSeek":return "https://platform.deepseek.com/api_keys";default:return "";}}
 static String checkedBase(String s)throws Exception{URI u=new URI(s.trim());if(!"https".equalsIgnoreCase(u.getScheme())||u.getHost()==null||u.getUserInfo()!=null||u.getQuery()!=null||u.getFragment()!=null)throw new IOException("Use uma Base URL HTTPS sem usuário, senha ou parâmetros.");return s.trim().replaceAll("/+$","");}
 static JSONObject obj(Object... pairs)throws JSONException{JSONObject o=new JSONObject();for(int i=0;i<pairs.length;i+=2)o.put((String)pairs[i],pairs[i+1]);return o;}
 static JSONArray arr(Object... values){JSONArray a=new JSONArray();for(Object x:values)a.put(x);return a;}
 static boolean contains(JSONArray a,String v){if(a!=null)for(int i=0;i<a.length();i++)if(v.equals(a.optString(i)))return true;return false;}
 static final class Model {
  String id,name,vision="unknown",reason="unknown";List<String> efforts=new ArrayList<>();
  Model(String id){this.id=id;name=id;}
  JSONObject json()throws JSONException{return obj("id",id,"name",name,"vision",vision,"reason",reason,"efforts",new JSONArray(efforts));}
  static Model from(JSONObject o){Model m=new Model(o.optString("id"));m.name=o.optString("name",m.id);m.vision=o.optString("vision","unknown");m.reason=o.optString("reason","unknown");JSONArray a=o.optJSONArray("efforts");if(a!=null)for(int i=0;i<a.length();i++)m.efforts.add(a.optString(i));return m;}
  boolean isReasoning(){return !efforts.isEmpty();}
 }
 static final class Profile {
  String id=UUID.randomUUID().toString(),type="OpenAI",name="OpenAI",url=base("OpenAI"),key="",model="",effort="auto",vision="auto",routing="private";
  Model capability=null;
  JSONObject json()throws JSONException{return obj("id",id,"type",type,"name",name,"url",url,"key",key,"model",model,"effort",effort,"vision",vision,"routing",routing,"capability",capability==null?JSONObject.NULL:capability.json());}
  static Profile from(JSONObject o){Profile p=new Profile();p.id=o.optString("id",p.id);p.type=o.optString("type",p.type);p.name=o.optString("name",p.type);p.url=o.optString("url",base(p.type));p.key=o.optString("key");p.model=o.optString("model");p.effort=o.optString("effort","auto");p.vision=o.optString("vision","auto");p.routing=o.optString("routing","private");JSONObject c=o.optJSONObject("capability");p.capability=c==null?null:Model.from(c);return p;}
  Model info(){return capability!=null&&model.equals(capability.id)?capability:detect(type,newModel(model));}
  boolean visual(){return vision.equals("on")||vision.equals("auto")&&info().vision.equals("yes");}
  String reasoning(){return info().efforts.contains(effort)?effort:"auto";}
  String endpoint()throws Exception{return checkedBase(type.equals("Custom API")?url:base(type));}
  void validate()throws Exception{endpoint();if(key.trim().isEmpty())throw new IOException("Informe uma chave de API.");if(model.trim().isEmpty())throw new IOException("Selecione um modelo.");}
 }
 static JSONObject newModel(String id){try{return obj("id",id);}catch(Exception e){return new JSONObject();}}
 static void levels(Model m,String... a){m.efforts.clear();m.efforts.addAll(Arrays.asList(a));m.reason="detected";}
 static Model detect(String type,JSONObject j){
  String id=j.optString("id",j.optString("name",""));if(id.startsWith("models/"))id=id.substring(7);
  Model m=new Model(id);m.name=j.optString("display_name",j.optString("displayName",j.optString("name",id)));if(m.name.startsWith("models/"))m.name=id;
  String n=id.toLowerCase(Locale.ROOT);
  JSONObject arch=j.optJSONObject("architecture"),cap=j.optJSONObject("capabilities");
  JSONArray modes=j.optJSONArray("input_modalities");if(modes==null&&arch!=null)modes=arch.optJSONArray("input_modalities");
  if(modes==null&&cap!=null)modes=cap.optJSONArray("input_modalities");
  if(modes!=null)m.vision=contains(modes,"image")?"yes":"no";
  JSONArray supported=j.optJSONArray("supported_parameters");JSONObject reasoning=j.optJSONObject("reasoning");JSONObject effort=j.optJSONObject("effort");
  JSONArray explicit=reasoning==null?null:reasoning.optJSONArray("supported_efforts");if(explicit==null&&effort!=null)explicit=effort.optJSONArray("supported_levels");
  if(explicit!=null){for(int i=0;i<explicit.length();i++){String v=explicit.optString(i);if(Arrays.asList("none","minimal","low","medium","high","xhigh","max").contains(v))m.efforts.add(v);}m.reason=m.efforts.isEmpty()?"no":"metadata";}
  if(type.equals("OpenAI")){
   if(m.vision.equals("unknown")&&(n.matches(".*(gpt-[456]|o[134]).*")&&!n.contains("mini-search")&&!n.contains("audio")&&!n.contains("realtime")&&!n.contains("instruct")))m.vision=n.contains("gpt-4-")&&!n.contains("vision")&&!n.contains("turbo")?"unknown":"yes";
   if(n.startsWith("o3-mini")||n.startsWith("o1-mini")||n.startsWith("gpt-3"))m.vision="no";
   if(explicit==null&&(n.startsWith("gpt-5")||n.startsWith("gpt-6")||n.startsWith("o3")||n.startsWith("o4")||n.equals("o1")||n.startsWith("o1-20"))&&!n.contains("chat-latest")&&!n.contains("codex-mini"))levels(m,"low","medium","high");
   if(explicit==null&&(n.startsWith("gpt-6.2-sol")||n.startsWith("gpt-6.3-astra")))levels(m,"low","medium","high","xhigh","max");
   if(explicit==null&&n.startsWith("gpt-6.1-terra"))levels(m,"none","low","medium","high","xhigh","max");
  }else if(type.equals("OpenRouter")){
   if(supported==null&&n.equals("nvidia/nemotron-3.5-super-vl:free")){m.vision="yes";levels(m,"low","medium","high");}
   if(explicit==null&&contains(supported,"reasoning"))levels(m,"low","medium","high");else if(explicit==null&&contains(supported,"reasoning_effort"))levels(m,"low","medium","high");else if(explicit==null&&supported!=null)m.reason="no";
  }else if(type.equals("Anthropic")){
   if(m.vision.equals("unknown")&&n.startsWith("claude-"))m.vision="yes";
   if(explicit==null&&n.matches("claude-(opus|sonnet|haiku|fable|mythos)-([5-9].*|4-[6-9].*)"))levels(m,"low","medium","high");
   else if(explicit==null&&(n.contains("claude-3-7")||n.matches("claude-(opus|sonnet|haiku)-4.*")))levels(m,"low","medium","high");
  }else if(type.equals("Gemini")){
   if(m.vision.equals("unknown")&&n.startsWith("gemini-")&&!n.contains("embedding"))m.vision="yes";
   if(n.startsWith("gemini-3")||n.startsWith("gemini-4")){if(n.contains("flash"))levels(m,"low","medium","high");else levels(m,"low","high");}
   else if(n.startsWith("gemini-2.5"))levels(m,"low","medium","high");
   else if(j.optBoolean("thinking",false)){m.reason="detected";if(n.contains("argon")||n.contains("carbon")||n.contains("hydrogen")||n.contains("neon")||n.contains("helium"))levels(m,"low","medium","high");}
  }else if(type.equals("DeepSeek")){
   if(m.vision.equals("unknown")&&n.startsWith("deepseek"))m.vision="no";
   if(explicit==null&&(n.equals("deepseek-flash")||n.startsWith("deepseek-v4")))levels(m,"none","low","high","max");
   else if(explicit==null&&n.contains("reasoner"))m.reason="detected";
  }else if(explicit==null&&contains(supported,"reasoning_effort"))levels(m,"low","medium","high");
  return m;
 }
 static boolean suitable(String type,JSONObject j){String n=j.optString("id",j.optString("name","")).toLowerCase(Locale.ROOT);if(n.isEmpty()||n.contains("embedding")||n.contains("rerank")||n.contains("moderation")||n.contains("whisper")||n.contains("tts")||n.contains("realtime")||n.contains("transcribe")||n.contains("dall-e")||n.contains("image-generation")||n.contains("gpt-image")||n.contains("flash-image")||n.contains("pro-image")||n.contains("nano-banana")||n.contains("sora")||n.contains("live-")||n.contains("veo")||n.contains("imagen"))return false;JSONArray methods=j.optJSONArray("supportedGenerationMethods");if(type.equals("Gemini")&&methods!=null&&!contains(methods,"generateContent"))return false;JSONArray out=j.optJSONArray("output_modalities");JSONObject arch=j.optJSONObject("architecture");if(out==null&&arch!=null)out=arch.optJSONArray("output_modalities");return out==null||contains(out,"text");}
 interface Watch {void connection(HttpURLConnection c)throws IOException;}
 static JSONObject request(Profile p,String path,JSONObject body,Watch watch)throws Exception{
  URL url=new URL(p.endpoint()+path);HttpURLConnection c=(HttpURLConnection)url.openConnection();
  c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(60000);c.setRequestMethod(body==null?"GET":"POST");c.setRequestProperty("Accept","application/json");
  if(p.type.equals("Anthropic")){c.setRequestProperty("x-api-key",p.key);c.setRequestProperty("anthropic-version","2023-06-01");}
  else if(p.type.equals("Gemini"))c.setRequestProperty("x-goog-api-key",p.key);
  else c.setRequestProperty("Authorization","Bearer "+p.key);
  if(p.type.equals("OpenRouter"))c.setRequestProperty("X-Title","Dive Android");
  try{if(watch!=null)watch.connection(c);if(body!=null){c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");byte[] payload=body.toString().getBytes("UTF-8");c.setFixedLengthStreamingMode(payload.length);try(OutputStream o=c.getOutputStream()){o.write(payload);}}
   int code=c.getResponseCode();boolean ok=code>=200&&code<300;
   long retryAfter=RetryPolicy.parseAfter(c.getHeaderField("Retry-After"),System.currentTimeMillis());
   if(code==429)retryAfter=Math.max(retryAfter,RetryPolicy.resetDelay(c.getHeaderField("X-RateLimit-Reset"),System.currentTimeMillis()));
   boolean noRetry="false".equalsIgnoreCase(c.getHeaderField("X-Should-Retry"));
   ByteArrayOutputStream b=new ByteArrayOutputStream();InputStream input=ok?c.getInputStream():c.getErrorStream();if(input!=null)try(InputStream in=input){byte[] buf=new byte[8192];for(int n;(n=in.read(buf))!=-1;){b.write(buf,0,n);if(b.size()>12000000)throw new IOException("Resposta excedeu o limite.");}}
   JSONObject parsed;try{parsed=new JSONObject(b.toString("UTF-8"));}catch(Exception bad){if(!ok)throw withRetry(failure(p,code,null),code,retryAfter,noRetry);throw new IOException("O servidor não retornou JSON.");}
   if(!ok)throw withRetry(failure(p,code,parsed),code,retryAfter,noRetry);
   if(parsed.optJSONObject("error")!=null){int errorCode=parsed.optJSONObject("error").optInt("code",502);throw withRetry(failure(p,errorCode,parsed),errorCode,retryAfter,noRetry);}
   return parsed;
  }finally{c.disconnect();if(watch!=null)watch.connection(null);}
 }
 static IOException withRetry(IOException error,int code,long after,boolean noRetry){return new RetryPolicy.HttpFailure(code,error.getMessage(),after,noRetry);}
 static IOException failure(Profile p,int code,JSONObject response){
  JSONObject e=response==null?null:response.optJSONObject("error");
  String msg=e==null?"":e.optString("message","").toLowerCase(Locale.ROOT);
  String hint;
  if(code==404&&p.type.equals("OpenRouter")){
   if(msg.contains("privacy")||msg.contains("data policy")||msg.contains("data collection")||msg.contains("no endpoints")||p.routing.equals("private"))
    hint="Sem rota disponível. Confira modelo, política de dados da conta e Roteamento em Provedores.";
   else hint="Modelo ou rota indisponível. Confira o ID exato e a disponibilidade no OpenRouter.";
  }else if(code==401||code==403)hint="Verifique a chave e as permissões.";
  else if(code==402)hint="Saldo ou limite de créditos insuficiente.";
  else if(code==429)hint="Limite de uso do provedor atingido; tente mais tarde.";
  else if(code==400)hint="Modelo ou parâmetros incompatíveis; tente Thinking automático.";
  else if(code==404)hint="Endpoint ou modelo não encontrado; confira Base URL e ID.";
  else if(code==503||code==502)hint="Provedor indisponível; tente mais tarde.";
  else hint="Falha do serviço.";
  return new IOException("HTTP "+code+" · "+hint);
 }
 static String test(Profile p,Watch watch)throws Exception{
  p.validate();Call call=build(p,"Respond with a short acknowledgement only.","Return OK.",null);
  return extract(p.type,request(p,call.path,call.body,watch));
 }
 static List<Model> fetch(Profile p,Watch watch)throws Exception{
  if(p.key.trim().isEmpty())throw new IOException("Informe a chave de API primeiro.");String cursor="";ArrayList<Model> models=new ArrayList<>();HashSet<String> ids=new HashSet<>();
  for(int page=0;page<20;page++){String path="/models";
   if(p.type.equals("Gemini"))path+="?pageSize=100"+(cursor.isEmpty()?"":"&pageToken="+URLEncoder.encode(cursor,"UTF-8"));
   else if(p.type.equals("Anthropic"))path+="?limit=100"+(cursor.isEmpty()?"":"&after_id="+URLEncoder.encode(cursor,"UTF-8"));
   else if(p.type.equals("OpenAI")&&!cursor.isEmpty())path+="?after="+URLEncoder.encode(cursor,"UTF-8");
   JSONObject result=request(p,path,null,watch);JSONArray list=result.optJSONArray(p.type.equals("Gemini")?"models":"data");if(list==null)throw new IOException("O servidor não retornou um catálogo de modelos.");
   for(int i=0;i<list.length();i++){JSONObject j=list.optJSONObject(i);if(j!=null&&suitable(p.type,j)){Model m=detect(p.type,j);if(ids.add(m.id))models.add(m);}}
   String next=p.type.equals("Gemini")?result.optString("nextPageToken",""):result.optBoolean("has_more")?result.optString("last_id",""):"";if(next.isEmpty()||next.equals(cursor))break;cursor=next;
  }
  Collections.sort(models,(a,b)->a.id.compareToIgnoreCase(b.id));return models;
 }
 static String budget(String e){return e.equals("low")?"1024":e.equals("medium")?"4096":"8192";}
 static boolean adaptive(String model){return model.matches("claude-(opus|sonnet|haiku|fable|mythos)-([5-9].*|4-[6-9].*)");}
 static final class Call {String path;JSONObject body;Call(String p,JSONObject b){path=p;body=b;}}
 static Call build(Profile p,String system,String prompt,String image)throws Exception{
  String mode=p.type,eff=p.reasoning();boolean vision=p.visual()&&image!=null&&!image.isEmpty(),reason=!eff.equals("auto");String m=p.model;
  if(mode.equals("OpenAI")){
   JSONArray content=arr(obj("type","input_text","text",prompt));if(vision)content.put(obj("type","input_image","image_url","data:image/jpeg;base64,"+image));
   JSONObject o=obj("model",m,"instructions",system,"input",arr(obj("role","user","content",content)),"max_output_tokens",reason?8192:4096,"store",false);
   if(reason)o.put("reasoning",obj("effort",eff));return new Call("/responses",o);
  }
  if(mode.equals("Anthropic")){
   JSONArray content=arr(obj("type","text","text",prompt));if(vision)content.put(obj("type","image","source",obj("type","base64","media_type","image/jpeg","data",image)));
   JSONObject o=obj("model",m,"max_tokens",reason?10000:4096,"system",system,"messages",arr(obj("role","user","content",content)));
   if(reason){if(adaptive(m))o.put("thinking",obj("type","adaptive")).put("output_config",obj("effort",eff));else if(!eff.equals("none"))o.put("thinking",obj("type","enabled","budget_tokens",Integer.parseInt(budget(eff))));}return new Call("/messages",o);
  }
  if(mode.equals("Gemini")){
   JSONArray parts=arr(obj("text",prompt));if(vision)parts.put(obj("inlineData",obj("mimeType","image/jpeg","data",image)));
   JSONObject config=obj("maxOutputTokens",reason?10000:4096,"responseMimeType","application/json");
   if(reason){JSONObject thinking=m.startsWith("gemini-2.5")?obj("thinkingBudget",Integer.parseInt(budget(eff))):obj("thinkingLevel",eff.toUpperCase(Locale.ROOT));config.put("thinkingConfig",thinking);}
   if(!m.matches("[A-Za-z0-9._-]+"))throw new IOException("ID do Gemini inválido.");
   return new Call("/models/"+m+":generateContent",obj("systemInstruction",obj("parts",arr(obj("text",system))),"contents",arr(obj("role","user","parts",parts)),"generationConfig",config));
  }
  JSONArray content=arr(obj("type","text","text",prompt));if(vision)content.put(obj("type","image_url","image_url",obj("url","data:image/jpeg;base64,"+image)));
  JSONObject o=obj("model",m,"messages",arr(obj("role","system","content",system),obj("role","user","content",vision?content:prompt)),"max_tokens",reason?8192:4096);
  if(mode.equals("OpenRouter")){if(!p.routing.equals("standard"))o.put("provider",obj("data_collection","deny"));o.put("max_tokens",reason&&!eff.equals("none")?8192:p.info().isReasoning()&&!eff.equals("none")?4096:2048);if(reason)o.put("reasoning",obj("effort",eff,"exclude",true));}
  else if(mode.equals("DeepSeek")&&reason){o.put("reasoning_effort",eff).put("thinking",obj("type",eff.equals("none")?"disabled":"enabled"));}
  else if(mode.equals("Custom API")&&reason)o.put("reasoning_effort",eff);
  return new Call("/chat/completions",o);
 }
 static String extract(String type,JSONObject r)throws Exception{
  StringBuilder b=new StringBuilder();
  if(type.equals("OpenAI")){JSONArray out=r.optJSONArray("output");if(out!=null)for(int i=0;i<out.length();i++){JSONObject item=out.optJSONObject(i);if(item==null||!item.optString("type").equals("message"))continue;JSONArray contents=item.optJSONArray("content");if(contents!=null)for(int k=0;k<contents.length();k++){JSONObject c=contents.optJSONObject(k);if(c!=null&&c.optString("type").equals("output_text"))b.append(c.optString("text"));}}}
  else if(type.equals("Anthropic")){JSONArray a=r.optJSONArray("content");if(a!=null)for(int i=0;i<a.length();i++){JSONObject c=a.optJSONObject(i);if(c!=null&&c.optString("type").equals("text"))b.append(c.optString("text"));}}
  else if(type.equals("Gemini")){JSONArray a=r.optJSONArray("candidates");if(a!=null&&a.length()>0){JSONObject c=a.getJSONObject(0).optJSONObject("content");JSONArray parts=c==null?null:c.optJSONArray("parts");if(parts!=null)for(int i=0;i<parts.length();i++){JSONObject x=parts.optJSONObject(i);if(x!=null&&!x.optBoolean("thought",false))b.append(x.optString("text"));}}}
  else{JSONArray choices=r.optJSONArray("choices");if(choices!=null&&choices.length()>0){JSONObject message=choices.getJSONObject(0).optJSONObject("message");if(message!=null&&!message.isNull("content")){JSONArray parts=message.optJSONArray("content");if(parts==null)b.append(message.optString("content"));else for(int i=0;i<parts.length();i++){JSONObject part=parts.optJSONObject(i);if(part!=null&&part.optString("type").equals("text"))b.append(part.optString("text"));}}if(b.length()==0&&choices.getJSONObject(0).optString("finish_reason").equals("length"))throw new IOException("Limite de tokens atingido; reduza a intensidade Thinking.");}}
  if(b.toString().trim().isEmpty())throw new IOException("O modelo não retornou texto final.");return b.toString();
 }
 static JSONObject ask(Profile p,String system,String prompt,String image,Watch watch)throws Exception{p.validate();Call call=build(p,system,prompt,image);String raw=extract(p.type,request(p,call.path,call.body,watch));int a=raw.indexOf('{'),b=raw.lastIndexOf('}');if(a<0||b<a)throw new IOException("O modelo não retornou uma ação JSON.");JSONObject result=new JSONObject(raw.substring(a,b+1));if(!Arrays.asList("open","tap_node","tap","type","swipe","back","home","enter","wait","done","ask").contains(result.optString("action")))throw new IOException("O modelo retornou uma ação inválida.");return result;}
}
