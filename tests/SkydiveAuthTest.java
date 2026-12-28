package com.dive.mobile;
import java.net.*;
import java.io.*;
import java.util.concurrent.*;
public class SkydiveAuthTest {
 static int checks;static void check(boolean b,String label){if(!b)throw new AssertionError(label);checks++;}
 static String get(String host,String path)throws Exception{try(Socket s=new Socket("127.0.0.1",1455)){s.setSoTimeout(2500);s.getOutputStream().write(("GET "+path+" HTTP/1.1\r\nHost: "+host+"\r\nConnection: close\r\n\r\n").getBytes("UTF-8"));ByteArrayOutputStream b=new ByteArrayOutputStream();try{byte[] a=new byte[512];for(int n;(n=s.getInputStream().read(a))>=0;)b.write(a,0,n);}catch(SocketTimeoutException ignored){}return b.toString("UTF-8");}}
 public static void main(String[] args)throws Exception{
  check(SkydiveAccount.challenge("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk").equals("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM"),"RFC 7636 challenge");
  check(!SkydiveAccount.random().equals(SkydiveAccount.random()),"state random");
  ExecutorService e=Executors.newSingleThreadExecutor();try(SkydiveAccount.Login l=new SkydiveAccount.Login()){
   String url=l.url();check(url.startsWith("https://auth.openai.com/oauth/authorize?"),"official authorization host");check(url.contains("code_challenge_method=S256"),"PKCE advertised");check(url.contains("state="+l.state),"state included");check(!url.contains(l.verifier),"verifier never exposed");
   Future<String> result=e.submit(()->l.await());
   check(!get("wrong.example","/auth/callback?state="+l.state+"&code=untrusted").contains("200 OK"),"invalid host denied");
   check(!get("127.0.0.1:1455","/auth/callback?state=wrong&code=untrusted").contains("200 OK"),"wrong state denied");
   check(!get("127.0.0.1:1455","/auth/callback?state="+l.state+"&state="+l.state+"&code=untrusted").contains("200 OK"),"duplicate state denied");
   check(!get("127.0.0.1:1455","/other?state="+l.state+"&code=untrusted").contains("200 OK"),"wrong path denied");
   check(!result.isDone(),"invalid callback does not finish login");
   String response=get("127.0.0.1:1455","/auth/callback?state="+l.state+"&code=fixture%2Bcode");
   check(response.contains("200 OK")&&response.contains("Cache-Control: no-store"),"valid callback success and no cache");
   check(result.get(3,TimeUnit.SECONDS).equals("fixture+code"),"code decode");
  }finally{e.shutdownNow();}
  String claim="{\"https://api.openai.com/auth\":{\"chatgpt_account_id\":\"fixture\"}}";
  String fake="a."+java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(claim.getBytes("UTF-8"))+".b";
  check(SkydiveAccount.accountId(fake).equals("fixture"),"routing metadata extracted");check(SkydiveAccount.accountId("invalid").equals(""),"malformed token rejected");
  System.out.println("PASS: "+checks+" authorization checks (no real credentials)");
 }
}
