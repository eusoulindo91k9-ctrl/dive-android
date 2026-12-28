package com.dive.mobile;
import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

public class DiveTile extends TileService {
 @Override public void onStartListening(){super.onStartListening();Tile t=getQsTile();if(t!=null){t.setState(Tile.STATE_INACTIVE);t.setLabel("Dive • falar");t.updateTile();}}
 @Override public void onClick(){super.onClick();Runnable r=()->{DiveService s=DiveService.instance;if(s!=null&&s.running){s.stop("Interrompido pelo atalho.");return;}Intent i=new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("voice",true);if(Build.VERSION.SDK_INT>=34)startActivityAndCollapse(PendingIntent.getActivity(this,3,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));else startActivityAndCollapse(i);};if(isLocked())unlockAndRun(r);else r.run();}
}
