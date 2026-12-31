package com.beicheng.mononetwork;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.LinkedHashMap;
import java.util.Map;

final class Settings {
    static final String PREF = "local_settings";
    static final String DEFAULT_MAP = "";
    final int port;
    final String secret, group, cellular, wifi;
    final Map<String,String> mapping;
    final boolean autoBoot;
    Settings(int port,String secret,String group,String cellular,String wifi,String lines,boolean autoBoot) {
        if(port<1||port>65535) throw new IllegalArgumentException("端口必须在 1–65535");
        this.port=port; this.secret=required(secret,"API 密码"); this.group=required(group,"选择组");
        this.cellular=required(cellular,"蜂窝目标"); this.wifi=required(wifi,"其他 Wi-Fi 目标"); this.autoBoot=autoBoot;
        mapping=new LinkedHashMap<>();
        for(String line:lines.split("\\r?\\n")) {
            if(line.trim().isEmpty()) continue;
            int i=line.indexOf('=');
            if(i<1) throw new IllegalArgumentException("SSID 映射应每行 SSID=目标");
            String key=required(line.substring(0,i),"SSID"), val=required(line.substring(i+1),"目标");
            if(mapping.put(key,val)!=null) throw new IllegalArgumentException("SSID 重复："+key);
        }
        if(this.secret.indexOf('\r')>=0||this.secret.indexOf('\n')>=0) throw new IllegalArgumentException("密码格式错误");
    }
    static String required(String v,String name){v=v.trim(); if(v.isEmpty())throw new IllegalArgumentException(name+"不能为空"); return v;}
    static SharedPreferences prefs(Context c){return c.getSharedPreferences(PREF,Context.MODE_PRIVATE);}
    static Settings load(Context c){
        SharedPreferences p=prefs(c);
        return new Settings(p.getInt("port",9090),p.getString("secret",""),p.getString("group","PROXY"),
                p.getString("cellular","DIRECT"),p.getString("wifi","DIRECT"),p.getString("mapping",DEFAULT_MAP),p.getBoolean("autoBoot",false));
    }
    String target(String network,String ssid){
        if("CELLULAR".equals(network))return cellular;
        if(!"WIFI".equals(network)||ssid==null||ssid.isEmpty()||"<unknown ssid>".equalsIgnoreCase(ssid))return null;
        String mapped=mapping.get(ssid);return mapped==null?wifi:mapped;
    }
}
