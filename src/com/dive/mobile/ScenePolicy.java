package com.dive.mobile;
import java.util.Locale;
final class ScenePolicy {
 static final int READY=0,WAIT=1,PRIVATE=2;
 static int classify(String pkg,String own,boolean locked,boolean password){
  String p=pkg==null?"":pkg.toLowerCase(Locale.ROOT);
  if(locked||password)return PRIVATE;
  if(p.equals("com.nu.production")||p.equals("com.itau")||p.startsWith("com.itau.")||p.equals("com.bradesco")||p.startsWith("com.bradesco.")||p.equals("br.com.bb.android")||p.startsWith("br.com.bb.")||p.equals("br.gov.caixa")||p.startsWith("br.gov.caixa.")||p.equals("com.samsung.android.spay")||p.startsWith("com.google.android.apps.wallet"))return PRIVATE;
  if(p.isEmpty()||p.equals("null")||p.equals(own)||p.equals("com.android.systemui")||p.endsWith(".permissioncontroller")||p.endsWith(".packageinstaller")||p.equals("com.google.android.inputmethod.latin")||p.equals("com.samsung.android.honeyboard"))return WAIT;
  return READY;
 }
}
