package com.dive.mobile;
import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

final class Secrets {
 static final String ALIAS="DiveApiKey";
 static SecretKey key() throws Exception {
  KeyStore ks=KeyStore.getInstance("AndroidKeyStore"); ks.load(null);
  if(!ks.containsAlias(ALIAS)){KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());g.generateKey();}
  return (SecretKey)ks.getKey(ALIAS,null);
 }
 static void save(Context c,String value) throws Exception {
  if(value.isEmpty()){c.getSharedPreferences("dive",0).edit().remove("secret").apply();return;}
  Cipher x=Cipher.getInstance("AES/GCM/NoPadding");x.init(Cipher.ENCRYPT_MODE,key());
  String iv=Base64.encodeToString(x.getIV(),Base64.NO_WRAP), encrypted=Base64.encodeToString(x.doFinal(value.getBytes("UTF-8")),Base64.NO_WRAP);
  c.getSharedPreferences("dive",0).edit().putString("secret",iv+"."+encrypted).apply();
 }
 static String get(Context c) {try{String[] a=c.getSharedPreferences("dive",0).getString("secret","").split("\\.");if(a.length!=2)return "";Cipher x=Cipher.getInstance("AES/GCM/NoPadding");x.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(a[0],Base64.NO_WRAP)));return new String(x.doFinal(Base64.decode(a[1],Base64.NO_WRAP)),"UTF-8");}catch(Exception e){return "";}}
}
