package com.dive.mobile;

/** Bounded wait for UI settling; a continuously animated surface cannot stall the task. */
final class SessionTiming {
 static final long INITIAL_DELAY_MS=180,SCREENSHOT_INTERVAL_MS=360,WAIT_POLL_MS=140;
 static boolean settled(long elapsed,long quiet,boolean opening){
  return elapsed>=(opening?1000:460)||(elapsed>=(opening?340:145)&&quiet>=110);
 }
 static long captureDelay(long age){return Math.max(0,SCREENSHOT_INTERVAL_MS-age);}
}
