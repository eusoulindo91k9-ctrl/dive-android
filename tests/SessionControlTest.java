package com.dive.mobile;
public final class SessionControlTest {
 static int n;
 static void check(boolean v,String text){if(!v)throw new AssertionError(text);n++;}
 public static void main(String[] args){
  MicState m=new MicState();
  check(!m.on()&&!m.pending(),"muted by default");
  check(!m.begin(false),"duplicate off ignored");
  check(m.begin(true)&&m.pending()&&!m.on(),"start waits for completion");
  check(!m.begin(true)&&!m.begin(false),"no competing commands during transition");
  m.complete(true,true);check(m.on()&&!m.pending(),"confirmed on");
  check(m.begin(false)&&m.pending()&&!m.on(),"off transition immediately stops indicating on");
  m.complete(false,true);check(!m.on()&&!m.pending()&&m.phase()==MicState.Phase.OFF,"confirmed off");
  check(m.begin(true),"can reenable");
  m.complete(true,false);check(m.phase()==MicState.Phase.ERROR&&!m.on(),"error fails closed");
  check(m.begin(true),"retry after failure");
  m.forceOff();check(m.phase()==MicState.Phase.OFF,"closing clears mic");
  check(!SessionTiming.settled(144,200,false),"minimum settle");
  check(SessionTiming.settled(145,110,false),"fast stable UI");
  check(!SessionTiming.settled(200,20,false),"busy UI waits");
  check(SessionTiming.settled(460,1,false),"continuous animation bounded");
  check(!SessionTiming.settled(339,200,true),"app launch minimum");
  check(SessionTiming.settled(340,110,true),"quick app launch");
  check(SessionTiming.settled(1000,0,true),"slow launch capped");
  check(SessionTiming.captureDelay(50)==310,"screenshot pacing");
  check(SessionTiming.captureDelay(1000)==0,"no needless delay");
  check(SessionTiming.INITIAL_DELAY_MS<650,"reduced initial delay");
  System.out.println("PASS: "+n+" mic/timing checks");
 }
}
