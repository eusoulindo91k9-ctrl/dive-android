package com.dive.mobile;

/** Transitions are serialized by the live session; the default is always OFF. */
final class MicState {
 enum Phase { OFF, STARTING, ON, STOPPING, ERROR }
 private Phase phase=Phase.OFF;
 synchronized Phase phase(){return phase;}
 synchronized boolean pending(){return phase==Phase.STARTING||phase==Phase.STOPPING;}
 synchronized boolean on(){return phase==Phase.ON;}
 synchronized boolean begin(boolean enable){
  if(pending())return false;
  if(enable&&(phase==Phase.OFF||phase==Phase.ERROR)){phase=Phase.STARTING;return true;}
  if(!enable&&phase==Phase.ON){phase=Phase.STOPPING;return true;}
  return false;
 }
 synchronized void complete(boolean enable,boolean success){phase=success?(enable?Phase.ON:Phase.OFF):Phase.ERROR;}
 synchronized void forceOff(){phase=Phase.OFF;}
 synchronized String label(){switch(phase){case STARTING:return "Ativando microfone…";case ON:return "Microfone ligado";case STOPPING:return "Desligando microfone…";case ERROR:return "Microfone indisponível · toque para tentar";default:return "Microfone desligado";}}
}
