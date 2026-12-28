package com.dive.mobile;

import java.util.ArrayDeque;

/** Memory is scoped to one consented session and never persisted. */
final class ConversationContext {
 private final ArrayDeque<String> turns=new ArrayDeque<>();
 private String current="";private int turn=0;private boolean busy=false,replied=false,closed=false;
 synchronized boolean accept(String text){
  if(closed||busy||text==null||text.trim().isEmpty()||text.length()>4000)return false;
  current=text.trim();busy=true;replied=false;turn++;return true;
 }
 synchronized boolean busy(){return busy&&!closed;}
 synchronized int turn(){return turn;}
 synchronized boolean reply(String text){
  if(closed||!busy||replied)return false;replied=true;
  turns.addLast("Usuário: "+limit(current,1800)+"\nAssistente: "+limit(text,1800));
  while(turns.size()>12)turns.removeFirst();
  while(turns.size()>1&&history().length()>8000)turns.removeFirst();
  return true;
 }
 synchronized boolean release(int expected){if(closed||turn!=expected||!replied)return false;busy=false;return true;}
 synchronized String history(){StringBuilder b=new StringBuilder();for(String s:turns){if(b.length()>0)b.append("\n\n");b.append(s);}return b.toString();}
 synchronized void close(){closed=true;busy=false;current="";turns.clear();}
 static String limit(String s,int n){if(s==null)return "";return s.length()>n?s.substring(0,n):s;}
}
