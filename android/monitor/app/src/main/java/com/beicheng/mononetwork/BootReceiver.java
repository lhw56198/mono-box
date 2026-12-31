package com.beicheng.mononetwork;
import android.content.*;
public final class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent i){
        boolean update=Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction());
        if(!update&&!Intent.ACTION_BOOT_COMPLETED.equals(i.getAction()))return;
        if(!Settings.prefs(c).getBoolean("enabled",false)||(!update&&!Settings.prefs(c).getBoolean("autoBoot",false)))return;
        try{c.startForegroundService(new Intent(c,NetworkService.class));}
        catch(RuntimeException e){Settings.prefs(c).edit().putString("status","系统限制自动恢复，请手动打开助手").apply();}
    }
}
