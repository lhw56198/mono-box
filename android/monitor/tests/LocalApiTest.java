package com.beicheng.mononetwork;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.concurrent.atomic.*;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

public class LocalApiTest {
    static void expect(boolean condition,String why){if(!condition)throw new AssertionError(why);}
    public static void main(String[] args)throws Exception{
        AtomicInteger puts=new AtomicInteger();
        AtomicReference<String> now=new AtomicReference<>("WiFi");
        HttpServer s=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        s.createContext("/proxies/PROXY",e->{
            try{
                if(!"Bearer test-key".equals(e.getRequestHeaders().getFirst("Authorization"))){e.sendResponseHeaders(401,-1);return;}
                if("PUT".equals(e.getRequestMethod())){
                    puts.incrementAndGet();
                    now.set(new JSONObject(new String(e.getRequestBody().readAllBytes(),StandardCharsets.UTF_8)).getString("name"));
                    e.sendResponseHeaders(204,-1);
                }else{
                    byte[] response=new JSONObject().put("type","Selector").put("now",now.get())
                        .put("all",new org.json.JSONArray().put("Cellular").put("WiFi").put("NetworkA").put("NetworkB")).toString().getBytes(StandardCharsets.UTF_8);
                    e.sendResponseHeaders(200,response.length);e.getResponseBody().write(response);
                }
            }catch(Exception ex){e.sendResponseHeaders(500,-1);}finally{e.close();}
        });
        s.start();
        try{
            Settings cfg=new Settings(s.getAddress().getPort(),"test-key","PROXY","Cellular","WiFi","Example-A=NetworkA\nExample-B=NetworkA",false);
            expect(cfg.target("CELLULAR",null).equals("Cellular"),"cellular");
            expect(cfg.target("WIFI","Example-A").equals("NetworkA"),"SSID exact");
            expect(cfg.target("WIFI","Example-B").equals("NetworkA"),"SSID exact 2");
            expect(cfg.target("WIFI","Other").equals("WiFi"),"default Wi-Fi");
            expect(cfg.target("WIFI","<unknown ssid>")==null,"redacted SSID safe");
            expect(cfg.target("WIFI",null)==null,"missing SSID safe");
            expect(cfg.target(null,null)==null,"unknown network safe");
            LocalApi api=new LocalApi(cfg);
            expect(!api.select("WiFi",()->true),"same target no PUT");
            expect(puts.get()==0,"no redundant request");
            expect(api.select("Cellular",()->true),"switch");
            expect(puts.get()==1&&now.get().equals("Cellular"),"one confirmed PUT");
            try{api.select("WiFi",()->false);throw new AssertionError("stale event accepted");}catch(java.io.IOException expected){}
            try{api.select("not a member",()->true);throw new AssertionError("nonmember accepted");}catch(java.io.IOException expected){}
            expect(puts.get()==1,"no unauthorized member or stale update");
            System.out.println("PASS: mapping, unknown SSID, no duplicate PUT, confirmed switch, stale event, invalid target.");
        }finally{s.stop(0);}
    }
}
