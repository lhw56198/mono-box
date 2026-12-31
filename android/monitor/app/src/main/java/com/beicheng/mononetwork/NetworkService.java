package com.beicheng.mononetwork;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.net.*;
import android.net.wifi.*;
import android.os.*;
import java.util.Objects;

public final class NetworkService extends Service {
    static final String CHANNEL="network_monitor";
    static final int NOTICE=4112;
    private HandlerThread thread;
    private Handler worker;
    private ConnectivityManager cm;
    private ConnectivityManager.NetworkCallback callback;
    private Network active;
    private NetworkCapabilities cap;
    private String latestKey;
    private Runnable pending;
    private long epoch=0;
    private volatile boolean closed=false;
    private Settings settings;
    private final NetworkPolicy policy=new NetworkPolicy();
    private String pendingTarget;

    private boolean granted(String permission){
        return checkSelfPermission(permission)==android.content.pm.PackageManager.PERMISSION_GRANTED;
    }
    private static final int[] RETRY_SECONDS={2,4,8,16,30,30};
    @Override public IBinder onBind(Intent i){return null;}
    @Override public void onCreate(){
        super.onCreate();
        thread=new HandlerThread("default-network-callback");thread.start();
        worker=new Handler(thread.getLooper());
        cm=(ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
        NotificationManager nm=getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL,"网络策略监听",NotificationManager.IMPORTANCE_LOW));
        Notification notification=notice("等待网络状态");
        if(Build.VERSION.SDK_INT>=34)startForeground(NOTICE,notification,ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(NOTICE,notification);
    }
    private Notification notice(String s){
        Intent open=new Intent(this,MainActivity.class);
        PendingIntent pi=PendingIntent.getActivity(this,0,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Intent stop=new Intent(this,NetworkService.class).setAction("STOP");
        PendingIntent si=PendingIntent.getService(this,1,stop,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this,CHANNEL).setContentTitle("Mono 网络助手").setContentText(s)
            .setSmallIcon(R.drawable.ic_status).setContentIntent(pi).setOngoing(true)
            .addAction(new Notification.Action.Builder(null,"停止",si).build()).build();
    }
    @Override public int onStartCommand(Intent i,int flags,int startId){
        if(i!=null&&"STOP".equals(i.getAction())){Settings.prefs(this).edit().putBoolean("enabled",false).apply();stopSelf();return START_NOT_STICKY;}
        if(!Settings.prefs(this).getBoolean("enabled",false)){stopSelf();return START_NOT_STICKY;}
        final boolean fromUi=i!=null&&i.getBooleanExtra("from_ui",false);
        if(Build.VERSION.SDK_INT>=29 && granted(android.Manifest.permission.ACCESS_FINE_LOCATION)
                && (fromUi || granted(android.Manifest.permission.ACCESS_BACKGROUND_LOCATION))
                && getSystemService(android.location.LocationManager.class).isLocationEnabled()){
            try {
                int type=ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION;
                if(Build.VERSION.SDK_INT>=34)type|=ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE;
                startForeground(NOTICE,notice("正在初始化网络监听"),type);
            }catch(RuntimeException ignored){ /* Keep basic monitor; redacted SSID is never guessed. */ }
        }
        worker.post(()->{policy.reset(fromUi);pendingTarget=null;setup();});
        return START_STICKY;
    }
    private void status(String text){
        if(closed)return;
        SharedPreferences prefs=Settings.prefs(this);
        String history=android.text.format.DateFormat.format("MM-dd HH:mm:ss",System.currentTimeMillis())+"  "+text+"\n"+prefs.getString("history","");
        prefs.edit().putString("history",history.substring(0,Math.min(4096,history.length()))).putString("status",text).apply();
        getSystemService(NotificationManager.class).notify(NOTICE,notice(text));
    }
    private void cancelPending(){epoch++;if(pending!=null){worker.removeCallbacks(pending);pending=null;}}
    private final java.util.Map<Network,NetworkCapabilities> wireless=new java.util.LinkedHashMap<>();
    private ConnectivityManager.NetworkCallback wifiCallback;
    private class WifiWatch extends ConnectivityManager.NetworkCallback {
        WifiWatch(){}
        WifiWatch(int flags){super(flags);}
        @Override public void onCapabilitiesChanged(Network n,NetworkCapabilities c){
            if(closed || wifiCallback!=this)return;
            wireless.put(n,c);recheck();
        }
        @Override public void onLost(Network n){
            if(closed || wifiCallback!=this)return;
            wireless.remove(n);recheck();
        }
    }
    private void recheck(){if(active!=null&&cap!=null)consider(active,cap);}
    private void watchWifi(){
        if(wifiCallback!=null)try{cm.unregisterNetworkCallback(wifiCallback);}catch(Exception ignored){}
        wireless.clear();
        wifiCallback=Build.VERSION.SDK_INT>=31&&granted(android.Manifest.permission.ACCESS_FINE_LOCATION)?new WifiWatch(ConnectivityManager.NetworkCallback.FLAG_INCLUDE_LOCATION_INFO):new WifiWatch();
        try{
            cm.registerNetworkCallback(new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build(),wifiCallback,worker);
        }catch(RuntimeException ignored){wifiCallback=null;}
    }
    private boolean hasWifi(){
        if(!wireless.isEmpty())return true;
        for(Network net:cm.getAllNetworks()){
            NetworkCapabilities caps=cm.getNetworkCapabilities(net);
            if(caps!=null&&caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)&&!caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN))return true;
        }
        return false;
    }
    private void setup(){
        if(closed)return;
        try{settings=Settings.load(this);}catch(Exception e){status("配置无效，请重新保存");return;}
        cancelPending();latestKey=null;active=null;cap=null;
        if(callback!=null){try{cm.unregisterNetworkCallback(callback);}catch(Exception ignored){}callback=null;}
        watchWifi();
        callback=Build.VERSION.SDK_INT>=31 && granted(android.Manifest.permission.ACCESS_FINE_LOCATION) ? new Callback(ConnectivityManager.NetworkCallback.FLAG_INCLUDE_LOCATION_INFO):new Callback();
        try{cm.registerDefaultNetworkCallback(callback,worker);status("已监听，等待系统默认网络");}
        catch(RuntimeException ex){status("注册网络回调失败，请检查权限");}
    }
    private class Callback extends ConnectivityManager.NetworkCallback{
        Callback(){super();}
        Callback(int flag){super(flag);}
        @Override public void onAvailable(Network network){
            if(closed||callback!=this)return;
            cancelPending();active=network;cap=null;latestKey=null;status("网络变化，等待状态稳定");
        }
        @Override public void onCapabilitiesChanged(Network network,NetworkCapabilities capabilities){
            if(closed||callback!=this||!network.equals(active))return;
            cap=capabilities;consider(network,capabilities);
        }
        @Override public void onLost(Network network){
            if(closed||callback!=this||!network.equals(active))return;
            cancelPending();active=null;cap=null;latestKey=null;status("当前网络断开，保留原来的选择");
        }
    }
    private String wifiName(NetworkCapabilities c){
        String ssid=null;
        if(Build.VERSION.SDK_INT>=29&&c.getTransportInfo() instanceof WifiInfo)
            ssid=((WifiInfo)c.getTransportInfo()).getSSID();
        else if(Build.VERSION.SDK_INT<31){
            try{WifiManager wm=(WifiManager)getApplicationContext().getSystemService(WIFI_SERVICE);WifiInfo info=wm.getConnectionInfo();if(info!=null)ssid=info.getSSID();}catch(SecurityException ignored){}
        }
        if(ssid!=null&&ssid.length()>=2&&ssid.startsWith("\"")&&ssid.endsWith("\""))ssid=ssid.substring(1,ssid.length()-1);
        return ssid;
    }
    private void consider(Network n,NetworkCapabilities c){
        String type=null,ssid=null, reason=null;
        boolean viaWifi=false;
        if(c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)&&!c.hasTransport(NetworkCapabilities.TRANSPORT_VPN)&&hasWifi()){
            viaWifi=true;
            if(wireless.size()==1)c=wireless.values().iterator().next();
            else reason="检测到 Wi-Fi，等待识别，暂不切蜂窝";
        }
        if(reason!=null){if(!reason.equals(latestKey)){cancelPending();latestKey=reason;status(reason);}return;}
        if(c.hasTransport(NetworkCapabilities.TRANSPORT_VPN))reason="默认网络是 VPN，保留现有选择";
        else if(!c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)||!c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))reason="默认网络尚未验证联网，保留现有选择";
        else if(c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)&&!c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)){
            type="WIFI";ssid=wifiName(c);
        } else if(c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)&&!c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI))type="CELLULAR";
        else reason="默认网络类型不明确，保留现有选择";
        String target=settings.target(type,ssid);
        if(reason==null&&target==null)reason="保留上次选择，无法读取 Wi-Fi 名称，请检查定位或手动重新同步";
        String key=viaWifi+"|"+n.toString()+"|"+type+"|"+ssid+"|"+target+"|"+reason;
        if(key.equals(latestKey))return;
        latestKey=key;cancelPending();
        if(reason!=null){status(reason);return;}
        if(policy.shouldSync(type,ssid))pendingTarget=target;
        if(pendingTarget==null){status("沿用上次选择，等待网络变化");return;}
        final long generation=epoch;final String finalTarget=target;
        cellPending="CELLULAR".equals(type);
        SharedPreferences prefs=Settings.prefs(this);
        int seconds=NetworkPolicy.seconds(cellPending,
                prefs.getInt(NetworkPolicy.CELL_KEY,NetworkPolicy.CELL_DEFAULT),
                prefs.getInt(NetworkPolicy.WIFI_KEY,NetworkPolicy.WIFI_DEFAULT));
        String network=cellPending?"已识别蜂窝网络":viaWifi?"优先已连接的 Wi-Fi":"已识别 Wi-Fi";
        status(network+(seconds==0?"，正在同步":"，等待 "+seconds+" 秒后同步"));
        schedule(n,generation,finalTarget,0,seconds*1000L);
    }
    private boolean cellPending;
    private boolean isCurrent(Network n,long generation){
        return !closed&&Settings.prefs(this).getBoolean("enabled",false)&&epoch==generation&&n.equals(active)&&n.equals(cm.getActiveNetwork())&&(!cellPending||!hasWifi());
    }
    private void schedule(Network n,long generation,String target,int attempt,long delay){
        pending=()->{
            pending=null;if(!isCurrent(n,generation))return;
            try{
                boolean changed=new LocalApi(settings).select(target,()->isCurrent(n,generation));
                if(isCurrent(n,generation)){pendingTarget=null;status((changed?"已切换：":"当前已是：")+target);}
            }catch(Exception e){
                if(!isCurrent(n,generation))return;
                // No endpoint, password or response body is printed.
                String msg=e.getMessage();if(msg==null||!msg.startsWith("本地 API HTTP"))msg="本地 API 未确认切换";
                if(attempt<RETRY_SECONDS.length){status(msg+"，稍后重试");schedule(n,generation,target,attempt+1,RETRY_SECONDS[attempt]*1000L);}
                else status(msg+"；请检查 Mono Box 后点击重新同步");
            }
        };worker.postDelayed(pending,delay);
    }
    @Override public void onDestroy(){
        closed=true;
        if(worker!=null)worker.removeCallbacksAndMessages(null);
        if(callback!=null){try{cm.unregisterNetworkCallback(callback);}catch(Exception ignored){}}
        if(wifiCallback!=null)try{cm.unregisterNetworkCallback(wifiCallback);}catch(Exception ignored){}
        if(thread!=null)thread.quitSafely();
        Settings.prefs(this).edit().putString("status","已停止").apply();
        stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();
    }
}
