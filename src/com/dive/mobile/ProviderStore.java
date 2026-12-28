package com.dive.mobile;
import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import java.util.*;
import org.json.*;

final class ProviderStore {
 final Context context; final SharedPreferences prefs;
 final List<ProviderClient.Profile> entries=new ArrayList<>();String active="local";boolean failed=false;
 ProviderStore(Context c){context=c.getApplicationContext();prefs=context.getSharedPreferences("dive",0);load();}
 void load(){String data=prefs.getString("providers_v2","");try{
  if(!data.isEmpty()){String[] pieces=data.split("\\.");Cipher x=Cipher.getInstance("AES/GCM/NoPadding");x.init(Cipher.DECRYPT_MODE,Secrets.key(),new GCMParameterSpec(128,Base64.decode(pieces[0],Base64.NO_WRAP)));JSONObject root=new JSONObject(new String(x.doFinal(Base64.decode(pieces[1],Base64.NO_WRAP)),"UTF-8"));active=root.optString("active","local");JSONArray all=root.getJSONArray("profiles");for(int i=0;i<all.length();i++)entries.add(ProviderClient.Profile.from(all.getJSONObject(i)));}
  else {String key=Secrets.get(context);if(!key.isEmpty()){ProviderClient.Profile p=new ProviderClient.Profile();p.type="OpenRouter";p.name="OpenRouter";p.url=ProviderClient.base(p.type);p.key=key;p.model=prefs.getString("model","google/gemini-2.5-flash");p.vision="on";entries.add(p);if(prefs.getBoolean("cloud",false))active=p.id;save();Secrets.save(context,"");}}
 }catch(Exception e){failed=true;entries.clear();active="local";}}
 ProviderClient.Profile find(String id){for(ProviderClient.Profile p:entries)if(p.id.equals(id))return p;return null;}
 ProviderClient.Profile selected(){return find(active);}
 void save()throws Exception{if(failed)throw new java.io.IOException("Não foi possível descriptografar os perfis existentes.");JSONArray a=new JSONArray();for(ProviderClient.Profile p:entries)a.put(p.json());byte[] clear=ProviderClient.obj("active",active,"profiles",a).toString().getBytes("UTF-8");Cipher x=Cipher.getInstance("AES/GCM/NoPadding");x.init(Cipher.ENCRYPT_MODE,Secrets.key());String value=Base64.encodeToString(x.getIV(),Base64.NO_WRAP)+"."+Base64.encodeToString(x.doFinal(clear),Base64.NO_WRAP);if(!prefs.edit().putString("providers_v2",value).commit())throw new java.io.IOException("Falha ao salvar perfis.");}
 void put(ProviderClient.Profile p)throws Exception{ProviderClient.Profile old=find(p.id);if(old!=null)entries.set(entries.indexOf(old),p);else entries.add(p);save();}
 void remove(String id)throws Exception{ProviderClient.Profile old=find(id);if(old!=null)entries.remove(old);if(active.equals(id))active="local";save();}
 void activate(String id)throws Exception{active=id;save();}
}
