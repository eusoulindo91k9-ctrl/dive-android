package com.dive.mobile;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** Retries provider inference only. It must never wrap an Android gesture or side effect. */
final class RetryPolicy {
 static final int MAX_RETRIES=5;
 static final long MAX_HEADER_WAIT=300000L;
 interface Task<T>{T run()throws Exception;}
 interface Check{void check()throws Exception;}
 interface Delay{void sleep(long millis)throws Exception;}
 interface Notice{void retry(int retry,long millis,Exception error);}
 static final class HttpFailure extends IOException {
  final int status;final long retryAfter;final boolean doNotRetry;
  HttpFailure(int status,String message,long retryAfter,boolean doNotRetry){super(message);this.status=status;this.retryAfter=retryAfter;this.doNotRetry=doNotRetry;}
 }
 static long parseAfter(String header,long now){
  if(header==null||header.trim().isEmpty())return 0;
  try{long seconds=Long.parseLong(header.trim());return seconds<0?0:seconds>Long.MAX_VALUE/1000?Long.MAX_VALUE:seconds*1000;}
  catch(NumberFormatException ignored){}
  try{SimpleDateFormat f=new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz",Locale.US);f.setTimeZone(TimeZone.getTimeZone("GMT"));f.setLenient(false);Date d=f.parse(header);return Math.max(0,d.getTime()-now);}catch(Exception ignored){return 0;}
 }
 static long resetDelay(String header,long now){
  if(header==null)return 0;try{long n=Long.parseLong(header.trim());if(n>1000000000000L)return Math.max(0,n-now);if(n>1000000000L)return Math.max(0,n*1000-now);}catch(Exception ignored){}
  return 0;
 }
 static boolean retryable(Exception error){
  if(error instanceof InterruptedException||error instanceof java.util.concurrent.CancellationException)return false;
  if(error instanceof javax.net.ssl.SSLPeerUnverifiedException||error instanceof javax.net.ssl.SSLHandshakeException)return false;
  if(error instanceof HttpFailure){HttpFailure h=(HttpFailure)error;return !h.doNotRetry&&h.status!=401&&h.status!=403&&!(h.status==402&&h.retryAfter==0)&&!(h.status>=300&&h.status<400)&&h.retryAfter<=MAX_HEADER_WAIT;}
  return error instanceof IOException||error instanceof org.json.JSONException;
 }
 static long delay(int retry,Exception error){
  long base=1000L<<(Math.max(1,Math.min(MAX_RETRIES,retry))-1);
  if(error instanceof HttpFailure){HttpFailure h=(HttpFailure)error;if(h.status==429)base*=2;return Math.max(base,h.retryAfter);}
  return base;
 }
 static <T>T run(Task<T> task,Check check,Delay sleeper,Notice notice)throws Exception{
  for(int attempt=0;;attempt++){
   check.check();
   try{return task.run();}catch(Exception e){
    check.check();if(attempt>=MAX_RETRIES||!retryable(e))throw e;
    long ms=delay(attempt+1,e);notice.retry(attempt+1,ms,e);sleeper.sleep(ms);
   }
  }
 }
}
