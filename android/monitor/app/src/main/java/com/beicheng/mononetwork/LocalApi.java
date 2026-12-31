package com.beicheng.mononetwork;

import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.io.*;
import org.json.*;

final class LocalApi {
    private final Settings cfg;
    LocalApi(Settings cfg){this.cfg=cfg;}
    String path() throws Exception {return "/proxies/"+URLEncoder.encode(cfg.group,"UTF-8").replace("+","%20");}
    String request(String method,String path,String json) throws Exception {
        URL url=new URL("http://127.0.0.1:"+cfg.port+path);
        HttpURLConnection con=(HttpURLConnection)url.openConnection(Proxy.NO_PROXY);
        con.setUseCaches(false);con.setInstanceFollowRedirects(false);con.setConnectTimeout(2500);con.setReadTimeout(2500);
        con.setRequestMethod(method);con.setRequestProperty("Authorization","Bearer "+cfg.secret);
        try {
            if(json!=null){
                byte[] bytes=json.getBytes(StandardCharsets.UTF_8);
                con.setDoOutput(true); con.setRequestProperty("Content-Type","application/json");
                con.setFixedLengthStreamingMode(bytes.length);
                try(OutputStream out=con.getOutputStream()){out.write(bytes);}
            }
            int status=con.getResponseCode();
            if(status<200||status>=300)throw new IOException("本地 API HTTP "+status);
            try(InputStream in=con.getInputStream(); ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] b=new byte[4096];int n;
                while((n=in.read(b))!=-1){if(out.size()+n>12*1024*1024)throw new IOException("API 响应过大");out.write(b,0,n);}
                return new String(out.toByteArray(),StandardCharsets.UTF_8);
            }
        } finally {con.disconnect();}
    }
    JSONObject read() throws Exception {return new JSONObject(request("GET",path(),null));}
    boolean select(String target,java.util.function.BooleanSupplier stillCurrent) throws Exception {
        JSONObject group=read();
        if(!"Selector".equalsIgnoreCase(group.optString("type")))throw new IOException("目标组不是 Selector");
        JSONArray all=group.optJSONArray("all");boolean found=false;
        if(all!=null)for(int i=0;i<all.length();i++)if(target.equals(all.optString(i)))found=true;
        if(!found)throw new IOException("目标节点组不在 Selector 的成员中");
        if(!stillCurrent.getAsBoolean())throw new IOException("网络状态已经改变");
        if(target.equals(group.optString("now")))return false;
        request("PUT",path(),new JSONObject().put("name",target).toString());
        if(!target.equals(read().optString("now")))throw new IOException("本地 API 未确认切换");
        return true;
    }
}
