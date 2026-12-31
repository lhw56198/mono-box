package com.beicheng.mononetwork;
import android.app.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.text.*;
import org.json.*;
import java.util.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

public final class Dashboard extends Activity {
    Style ui;
    TextView info,data;
    EditText search;
    Settings cfg;
    int tab;
    volatile int generation;
    volatile HttpURLConnection stream;
    String content="";
    boolean visible;
    final Handler timer=new Handler(Looper.getMainLooper());
    int failures;
    boolean paused;
    private void again(int id,int delay){
        timer.postDelayed(()->{if(id==generation&&visible&&!paused)load();},delay);
    }
    final String[] names={"概览","连接","规则","日志","切换记录"};
    public void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        ui=new Style(this,"核心面板","1.7.1");
        LinearLayout p=ui.section("Mihomo");
        info=ui.label(p,"",14,ui.muted,false,6);
        LinearLayout row=ui.row(p);
        for(int i=0;i<names.length;i++){
            if(i==3)row=ui.row(p);
            final int t=i;
            ui.action(row,names[i],false,v->{tab=t;paused=false;search.setText("");load();});
        }
        search=new EditText(this);search.setSingleLine();search.setHint("筛选地址、规则或关键词");ui.input(p,search);
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(Editable s){render();}
        });
        LinearLayout buttons=ui.row(p);
        ui.action(buttons,"刷新",true,v->{paused=false;load();});
        ui.action(buttons,"暂停",false,v->{paused=true;cancel();info.setText(names[tab]+"  ·  已暂停，点击刷新继续");});
        ui.action(buttons,"返回",false,v->finish());
        data=ui.label(p,"",14,ui.ink,false,14);data.setTextIsSelectable(true);
    }
    void render(){
        String q=search.getText().toString().trim().toLowerCase(Locale.ROOT);
        if(q.isEmpty()){data.setText(content);return;}
        StringBuilder b=new StringBuilder();
        for(String line:content.split("\n"))if(line.toLowerCase(Locale.ROOT).contains(q))b.append(line).append("\n\n");
        data.setText(b.length()>0?b.toString():"没有匹配的内容");
    }
    void cancel(){
        timer.removeCallbacksAndMessages(null);generation++;
        HttpURLConnection old=stream;stream=null;
        if(old!=null)new Thread(old::disconnect).start();
    }
    protected void onResume(){super.onResume();visible=true;paused=false;load();}
    protected void onPause(){visible=false;cancel();super.onPause();}
    void show(int id,String text){runOnUiThread(()->{if(id==generation&&visible){content=text;render();}});}
    String bytes(long v){return android.text.format.Formatter.formatShortFileSize(this,v);}
    void load(){
        cancel();final int id=generation,t=tab;
        if(t!=1||content.isEmpty()||!names[t].equals(info.getTag())){content="读取中…";render();}
        info.setTag(names[t]);info.setText(names[t]);
        if(t==4){show(id,Settings.prefs(this).getString("history","暂无记录"));return;}
        try{cfg=Settings.load(this);}catch(Exception e){show(id,"请先返回填写 API 密码和端口并保存。");return;}
        final Settings settings=cfg;
        info.setText(names[t]+"    ·    127.0.0.1:"+settings.port+(t==3?"\n仅在当前页接收新日志，保留最近 100 条。":t==1?"\n每 3 秒刷新，离开页面自动停止。":""));
        new Thread(()->{
            try{
                LocalApi api=new LocalApi(settings);
                if(t==3){logs(id,settings);return;}
                StringBuilder b=new StringBuilder();
                if(t==0){
                    JSONObject v=get(api,"/version"), c=get(api,"/configs"), a=get(api,"/connections");
                    JSONObject tun=c.optJSONObject("tun");
                    b.append("版本    ").append(v.optString("version")).append("\n\n模式    ").append(c.optString("mode")).append("\n\nTUN    ").append(tun!=null&&tun.optBoolean("enable")?"已开启":"已关闭");
                    b.append("\n\n代理端口    ").append(c.optInt("mixed-port"));
                    b.append("\n\n活动连接    ").append(a.optJSONArray("connections")==null?0:a.optJSONArray("connections").length());
                    b.append("\n\n累计上传    ").append(bytes(a.optLong("uploadTotal"))).append("\n累计下载    ").append(bytes(a.optLong("downloadTotal")));
                    JSONObject groups=get(api,"/proxies").getJSONObject("proxies");
                    b.append("\n\n策略组选择\n");
                    for(Iterator<String> it=groups.keys();it.hasNext();){
                        String k=it.next();String target=groups.getJSONObject(k).optString("now","");
                        if(!target.isEmpty())b.append("\n").append(k).append("  →  ").append(target).append("\n");
                    }
                }else if(t==1){
                    JSONArray all=get(api,"/connections").optJSONArray("connections");
                    if(all!=null)b.append("活动连接    ").append(all.length()).append("\n\n");
                    if(all!=null)for(int i=0;i<all.length();i++){
                        JSONObject x=all.optJSONObject(i);if(x==null)continue;JSONObject m=x.optJSONObject("metadata");if(m==null)continue;
                        String host=m.optString("host");if(host.isEmpty())host=m.optString("destinationIP");
                        b.append(host).append(":").append(m.optString("destinationPort")).append("  ·  ").append(m.optString("network"));
                        b.append("   ↑ ").append(bytes(x.optLong("upload"))).append("   ↓ ").append(bytes(x.optLong("download")));
                        b.append("   ").append(x.optString("rule")).append("  →  ").append(x.optJSONArray("chains")==null?"":x.getJSONArray("chains").join(" / ").replace("\"","")).append("\n\n");
                    }
                }else{
                    JSONArray all=get(api,"/rules").getJSONArray("rules");
                    for(int i=0;i<all.length();i++){
                        JSONObject x=all.getJSONObject(i);
                        b.append(i+1).append("   ").append(x.optString("type")).append("  ").append(x.optString("payload")).append("  →  ").append(x.optString("proxy")).append("\n\n");
                    }
                }
                show(id,b.length()==0?"接口已连接，当前没有活动连接。":b.toString());
                if(t==1)again(id,3000);
            }catch(Exception ex){
                show(id,ex.getMessage()!=null&&ex.getMessage().startsWith("本地 API")?ex.getMessage():"连接中断，请核对核心状态及本地 API 端口和密码。");
                if(t==1||t==3)again(id,6000);
            }
        },"mono-panel").start();
    }
    JSONObject get(LocalApi api,String path)throws Exception{return new JSONObject(api.request("GET",path,null));}
    void logs(int id,Settings cfg)throws Exception{
        HttpURLConnection h=(HttpURLConnection)new URL("http://127.0.0.1:"+cfg.port+"/logs?level=info").openConnection(Proxy.NO_PROXY);
        h.setInstanceFollowRedirects(false);h.setConnectTimeout(3000);h.setReadTimeout(45000);h.setUseCaches(false);h.setRequestProperty("Accept-Encoding","identity");h.setRequestProperty("Authorization","Bearer "+cfg.secret);
        if(id!=generation)return;stream=h;
        ArrayDeque<String> lines=new ArrayDeque<>();long last=0;
        show(id,"正在订阅新日志，产生网络流量后会显示。");
        try{
            int rc=h.getResponseCode();if(rc!=200)throw new IOException("本地 API HTTP "+rc);
            try(BufferedReader reader=new BufferedReader(new InputStreamReader(h.getInputStream(),StandardCharsets.UTF_8))){
                String line;
                while(id==generation&&(line=reader.readLine())!=null){
                    JSONObject event=new JSONObject(line);
                    String msg=event.optString("payload").replace(cfg.secret,"***");
                    lines.addFirst(android.text.format.DateFormat.format("HH:mm:ss",System.currentTimeMillis())+"  "+event.optString("type")+"  "+msg.substring(0,Math.min(msg.length(),800)));
                    if(lines.size()>100)lines.removeLast();
                    long now=SystemClock.elapsedRealtime();
                    if(now-last>350 || !reader.ready()){show(id,TextUtils.join("\n\n",lines));last=now;}
                }
            }
            show(id,"日志流已关闭，正在重新连接。\n"+TextUtils.join("\n",lines));
        }catch(SocketTimeoutException e){show(id,"暂无新日志，正在重新连接。\n"+TextUtils.join("\n",lines));}
        finally{h.disconnect();if(stream==h)stream=null;}
        again(id,2500);
    }
}
