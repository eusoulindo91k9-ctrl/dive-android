package com.dive.mobile;

import java.io.IOException;
import java.util.*;
import org.json.JSONObject;

public final class ConversationRetryTest {
 static int checks=0;static void check(boolean pass,String name){if(!pass)throw new AssertionError(name);checks++;}
 public static void main(String[] args)throws Exception{
  ConversationContext c=new ConversationContext();
  check(c.accept("Meu nome é João"),"first turn accepted");
  check(!c.accept("duplicate"),"one active turn at a time");
  int t=c.turn();check(c.reply("Olá, João."),"first reply");
  check(!c.reply("duplicada"),"duplicate reply refused");
  check(!c.release(t+1),"stale TTS completion ignored");
  check(c.release(t),"reply releases turn");
  check(c.accept("Qual é meu nome?"),"second turn accepted");
  check(c.history().contains("Meu nome é João")&&c.history().contains("Olá, João."),"memory retained");
  check(c.reply("João")&&c.release(c.turn()),"second reply");
  for(int i=0;i<20;i++){check(c.accept("turno "+i),"turn accepted");c.reply(String.join("",Collections.nCopies(1200,"a")));c.release(c.turn());}
  check(c.history().length()<=8000,"memory bounded");
  check(!c.history().contains("Meu nome é João"),"old turns evicted");
  c.close();check(c.history().isEmpty()&&!c.accept("x"),"closing clears data and rejects late turns");
  int[] calls={0};List<Long> sleeps=new ArrayList<>();
  String response=RetryPolicy.run(()->{if(++calls[0]<3)throw new RetryPolicy.HttpFailure(429,"quota",3000,false);return "OK";},()->{},sleeps::add,(r,ms,e)->{});
  check(response.equals("OK")&&calls[0]==3,"429 eventually succeeds");
  check(sleeps.equals(Arrays.asList(3000L,4000L)),"Retry-After respected and backoff grows");
  calls[0]=0;sleeps.clear();try{RetryPolicy.run(()->{calls[0]++;throw new IOException("offline");},()->{},sleeps::add,(r,ms,e)->{});throw new AssertionError("must fail");}catch(IOException expected){}
  check(calls[0]==6&&sleeps.size()==5,"initial request plus exactly five retries");
  check(sleeps.equals(Arrays.asList(1000L,2000L,4000L,8000L,16000L)),"exponential delays");
  calls[0]=0;try{RetryPolicy.run(()->{calls[0]++;throw new RetryPolicy.HttpFailure(401,"bad key",0,false);},()->{},ms->{},(r,ms,e)->{});throw new AssertionError();}catch(IOException expected){}
  check(calls[0]==1,"invalid credentials do not retry");
  check(!RetryPolicy.retryable(new RetryPolicy.HttpFailure(429,"too large",10,true)),"server no-retry header");
  check(!RetryPolicy.retryable(new RetryPolicy.HttpFailure(429,"daily quota",3600000,false)),"long quota cooldown not bypassed");
  check(!RetryPolicy.retryable(new RetryPolicy.HttpFailure(402,"no credit",0,false)),"no retry for insufficient credits");
  check(RetryPolicy.retryable(new RetryPolicy.HttpFailure(503,"busy",0,false)),"server outage retry");
  check(RetryPolicy.retryable(new RetryPolicy.HttpFailure(404,"temporary route",0,false)),"404 retry");
  check(RetryPolicy.parseAfter("60",0)==60000,"numeric retry header");
  check(RetryPolicy.parseAfter("Thu, 01 Jan 1970 00:01:00 GMT",0)==60000,"date retry header");
  check(RetryPolicy.resetDelay("1800000060000",1800000000000L)==60000,"rate-limit reset header");
  boolean[] stopped={false};calls[0]=0;try{RetryPolicy.run(()->{calls[0]++;throw new IOException("offline");},()->{if(stopped[0])throw new InterruptedException();},n->stopped[0]=true,(r,ms,e)->{});throw new AssertionError();}catch(InterruptedException expected){}
  check(calls[0]==1,"cancel stops retry before next HTTP call");
  if(args.length>0){
   ProviderClient.Profile p=new ProviderClient.Profile();p.type="Custom API";p.url=args[0];p.key="fixture-only";p.model="retry-fixture";p.vision="off";
   List<Long> waits=new ArrayList<>();JSONObject result=RetryPolicy.run(()->ProviderClient.ask(p,"sys","retry",null,null),()->{},waits::add,(r,ms,e)->{});
   check(result.optString("message").equals("conectado"),"actual TLS 429 + 503 + success");
   check(waits.equals(Arrays.asList(3000L,2000L)),"actual HTTP Retry-After propagated");
   p.model="no-retry-fixture";try{RetryPolicy.run(()->ProviderClient.ask(p,"sys","retry",null,null),()->{},ms->{throw new AssertionError("server forbade retry");},(r,ms,e)->{});throw new AssertionError();}catch(RetryPolicy.HttpFailure ex){check(ex.doNotRetry&&ex.status==429,"actual no-retry header");}
   p.model="memory-fixture";ConversationContext thread=new ConversationContext();thread.accept("Meu nome é Ana");JSONObject first=ProviderClient.ask(p,"sys",thread.history()+" Meu nome é Ana",null,null);thread.reply(first.optString("message"));thread.release(thread.turn());thread.accept("Qual é meu nome?");JSONObject second=ProviderClient.ask(p,"sys",thread.history()+" Qual é meu nome?",null,null);check(second.optString("message").equals("Ana"),"actual two-turn HTTPS with retained context");
  }
  System.out.println("PASS: "+checks+" conversation/retry checks");
 }
}
