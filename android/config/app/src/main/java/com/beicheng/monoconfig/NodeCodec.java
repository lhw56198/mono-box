package com.beicheng.monoconfig;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;

final class NodeCodec {
    static IllegalArgumentException bad(String message){return new IllegalArgumentException(message);}
    static String clean(String s){s=s.trim();if(s.length()>=2&&((s.startsWith("\"")&&s.endsWith("\""))||(s.startsWith("'")&&s.endsWith("'"))))return s.substring(1,s.length()-1);return s;}
    static String decode(String s)throws Exception{return URLDecoder.decode(s,"UTF-8");}
    static List<String> split(String s){
        ArrayList<String> parts=new ArrayList<>();StringBuilder b=new StringBuilder();char quote=0;
        for(char c:s.toCharArray()){
            if(quote!=0){b.append(c);if(c==quote)quote=0;}
            else if(c=='"'||c=='\''){quote=c;b.append(c);}
            else if(c==','){parts.add(clean(b.toString()));b.setLength(0);}
            else b.append(c);
        }
        if(quote!=0)throw bad("字段引号未闭合");
        parts.add(clean(b.toString()));return parts;
    }
    static final class Params{
        Map<String,String> values=new LinkedHashMap<>();
        void put(String key,String val){key=key.trim().toLowerCase(Locale.ROOT).replace('_','-');val=clean(val);String old=values.put(key,val);if(old!=null&&!old.equals(val))throw bad("重复字段冲突："+key);}
        String get(String... keys){String result=null;for(String k:keys){String s=values.remove(k);if(s!=null){if(result!=null&&!s.equals(result))throw bad("同义字段冲突："+keys[0]);result=s;}}return result;}
        void complete(){if(!values.isEmpty())throw bad("不支持的字段："+String.join(", ",values.keySet()));}
    }
    static String or(String value,String fallback){return value==null||value.isEmpty()?fallback:value;}
    static boolean flag(String v,boolean fallback){if(v==null)return fallback;switch(v.toLowerCase(Locale.ROOT)){case "true":case "1":case "yes":case "on":case "tls":return true;case "false":case "0":case "no":case "off":case "none":case "":return false;default:throw bad("布尔参数不合法");}}
    static int integer(String val,int lo,int hi,String label){try{int n=Integer.parseInt(val);if(n>=lo&&n<=hi)return n;}catch(Exception ignored){}throw bad(label+" 不合法");}
    static String uuid(String raw){if(raw==null||!raw.matches("(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"))throw bad("UUID 必须是完整的 36 位格式");return raw.toLowerCase(Locale.ROOT);}
    static byte[] base64(String s){try{return Base64.getDecoder().decode(s.replace('-','+').replace('_','/'));}catch(Exception e){throw bad("Base64 格式错误");}}
    static String host(String h){if(h==null||h.isEmpty()||h.matches(".*[\\s/@?#].*"))throw bad("服务器地址不合法");if(h.startsWith("[")&&h.endsWith("]"))h=h.substring(1,h.length()-1);return h;}
    static JSONObject parse(String name,String raw)throws Exception{
        raw=raw.trim();int eq=raw.indexOf('=');
        // Accept complete "nodeName = ..." lines as well as just parameters/URI.
        if(eq>0&&!raw.substring(0,eq).contains("://")&&!raw.substring(0,eq).contains(","))
            raw=raw.substring(eq+1).trim();
        String kind,server,port,id;Params p=new Params();
        if(raw.startsWith("vless://")){
            URI u=new URI(raw);
            kind="vless";server=u.getHost();port=Integer.toString(u.getPort());id=decode(or(u.getRawUserInfo(),""));
            String q=u.getRawQuery();if(q!=null)for(String field:q.split("&")){int i=field.indexOf('=');if(i>0)p.put(decode(field.substring(0,i)),decode(field.substring(i+1)));}
        }else if(raw.startsWith("vmess://")){
            JSONObject j=new JSONObject(new String(base64(raw.substring(8).split("#",2)[0]),StandardCharsets.UTF_8));
            kind="vmess";server=j.optString("add");port=j.optString("port");id=j.optString("id");
            Iterator<String> it=j.keys();while(it.hasNext()){String k=it.next();String v=j.optString(k,"");if(v.isEmpty())continue;
                switch(k){case "add":case "port":case "id":case "v":case "ps":break;
                    case "net":p.put("network",v);break;case "type":p.put("header-type",v);break;
                    case "tls":p.put("tls",v);break;case "aid":p.put("alter-id",v);break;
                    case "scy":p.put("cipher",v);break;default:p.put(k,v);
                }
            }
        }else {
            List<String> fields=split(raw);if(fields.size()<3)throw bad("请输入分享链接或协议,服务器,端口,参数");
            kind=fields.get(0).toLowerCase(Locale.ROOT);server=fields.get(1);port=fields.get(2);id=null;
            for(int i=3;i<fields.size();i++){String f=fields.get(i);if(f.isEmpty())continue;int at=f.indexOf('=');
                if(at<0){if(id==null&&i==3)id=f;else throw bad("未知位置参数");}
                else p.put(f.substring(0,at),f.substring(at+1));
            }
        }
        if(!kind.equals("vless")&&!kind.equals("vmess"))throw bad("目前仅支持 VLESS 和 VMess");
        String altId=p.get("username","uuid","id","user-id","password");if(altId!=null){if(id!=null&&!uuid(altId).equals(uuid(id)))throw bad("UUID 冲突");id=altId;}
        JSONObject o=new JSONObject().put("name",name).put("type",kind).put("server",host(server)).put("port",integer(port,1,65535,"端口")).put("uuid",uuid(id));
        String security=or(p.get("security"),"").toLowerCase(Locale.ROOT);
        String encryption=p.get("encryption","encrypt-method","cipher","scy");
        String tlsOption=p.get("tls"), realityFlag=p.get("reality","reality-enabled");
        String pub=p.get("reality-public-key","reality-pubkey","public-key","pbk","reality-publickey","publickey","reality-pbk");
        String sid=or(p.get("reality-short-id","short-id","sid","shortid","reality-shortid","reality-sid"),"");
        String sni=p.get("sni","server-name","tls-server-name","peer","servername");
        String fp=p.get("client-fingerprint","tls-fingerprint","fingerprint","fp","utls-fingerprint");
        boolean insecure=flag(p.get("skip-cert-verify","allow-insecure","allowinsecure","tls-insecure","insecure"),false);
        if(insecure)throw bad("安全版不允许关闭 TLS 证书校验");
        String alpn=p.get("alpn","tls-alpn");
        boolean reality="reality".equals(security)||pub!=null||flag(realityFlag,false);
        boolean tls=reality||"tls".equals(security)||flag(tlsOption,false);
        if(tlsOption!=null&&!flag(tlsOption,false)&&tls)throw bad("TLS 参数冲突");
        if(realityFlag!=null&&!flag(realityFlag,false)&&reality)throw bad("REALITY 参数冲突");
        if(kind.equals("vless")){
            if(!or(encryption,"none").equals("none"))throw bad("VLESS encryption 仅支持 none");
            if(!Arrays.asList("","none","tls","reality").contains(security))throw bad("VLESS security 不支持");
            String flow=p.get("flow");if(flow!=null&&!flow.isEmpty()){if(!flow.equals("xtls-rprx-vision"))throw bad("VLESS flow 不支持");o.put("flow",flow);}
        }else{
            if(reality)throw bad("REALITY 仅支持 VLESS");
            String cipher=or(encryption,Arrays.asList("","tls").contains(security)?"auto":security);
            if(!Arrays.asList("auto","none","zero","aes-128-gcm","chacha20-poly1305","aes-128-cfb").contains(cipher))throw bad("VMess cipher 不支持");
            String aid=p.get("alter-id","alterid","aid"),aead=p.get("vmess-aead","aead");
            int a=integer(or(aid,"0"),0,65535,"alter-id");
            if(aead!=null&&flag(aead,false)&&a!=0)throw bad("AEAD 与 alter-id 冲突");
            if(aead!=null&&!flag(aead,false)&&aid==null)throw bad("AEAD=false 需要 alter-id");
            o.put("cipher",cipher).put("alterId",a);
        }
        if(tls){
            o.put("tls",true);
            if(sni!=null&&!sni.isEmpty())o.put("servername",host(sni));
            if(reality){
                if(pub==null||base64(pub).length!=32)throw bad("REALITY 公钥必须是有效的 32 字节 Base64");
                if(!sid.matches("(?:[a-fA-F0-9]{2}){0,8}"))throw bad("REALITY short-id 必须为偶数长度 0–16 位十六进制");
                if(sni==null||sni.isEmpty())throw bad("REALITY 需要 SNI");
                o.put("reality-opts",new JSONObject().put("public-key",pub).put("short-id",sid));fp=or(fp,"chrome");
            }
            if(fp!=null&&!fp.isEmpty())o.put("client-fingerprint",fp);
            if(alpn!=null&&!alpn.isEmpty())o.put("alpn",new JSONArray(Arrays.asList(alpn.split("[|,;]"))));
        }else if((sni!=null&&!sni.isEmpty())||fp!=null||alpn!=null)throw bad("TLS 未开启但提供了 TLS 参数");
        String spider=p.get("spx","spider-x","spiderx","reality-spider-x");if(spider!=null&&!spider.isEmpty()&&!spider.equals("/"))throw bad("不支持非默认 spiderX");
        String header=p.get("header-type","headertype");if(header!=null&&!Arrays.asList("","none").contains(header))throw bad("自定义 TCP header 不支持");
        String net=or(p.get("transport","transport-type","network","net","type"),"tcp").toLowerCase(Locale.ROOT);
        if(flag(p.get("ws","websocket"),false))net="ws";
        String path=p.get("ws-path","path","http-path","grpc-service-name","service-name","servicename");
        String wsHost=p.get("ws-host","http-host","host","authority");
        String headers=p.get("ws-headers","headers");
        if(net.equals("ws")||net.equals("websocket")){
            JSONObject w=new JSONObject().put("path",or(path,"/"));JSONObject heads=new JSONObject();
            if(headers!=null&&!headers.isEmpty()){
                if(headers.startsWith("{"))heads=new JSONObject(headers);
                else for(String h:headers.split("\\|")){int at=h.indexOf(':');if(at<1)at=h.indexOf('=');if(at<1)throw bad("WS headers 格式错误");heads.put(h.substring(0,at).trim(),h.substring(at+1).trim());}
            }
            if(wsHost!=null&&!wsHost.isEmpty())heads.put("Host",wsHost);
            if(heads.length()>0)w.put("headers",heads);
            String ed=p.get("max-early-data","ws-max-early-data","ed","early-data"),eh=p.get("early-data-header-name","eh");
            if(ed!=null)w.put("max-early-data",integer(ed,0,65535,"max-early-data"));if(eh!=null)w.put("early-data-header-name",eh);
            o.put("network","ws").put("ws-opts",w);
        }else if(net.equals("grpc")){
            if((wsHost!=null&&!wsHost.isEmpty())||(headers!=null&&!headers.isEmpty()))throw bad("gRPC 自定义 Host/headers 不支持");
            String mode=p.get("mode","grpc-mode");if(mode!=null&&!Arrays.asList("","gun").contains(mode))throw bad("gRPC 模式不支持");
            o.put("network","grpc").put("grpc-opts",new JSONObject().put("grpc-service-name",or(path,"")));
        }else if(Arrays.asList("tcp","raw","none").contains(net)){
            if((path!=null&&!path.isEmpty())||(wsHost!=null&&!wsHost.isEmpty())||(headers!=null&&!headers.isEmpty()))throw bad("TCP 节点含传输附加字段");
            o.put("network","tcp");
        }else throw bad("仅支持 TCP、WS、gRPC");
        o.put("udp",flag(p.get("udp-relay","udp"),true));
        String packet=p.get("packet-encoding","packetencoding");if(packet!=null&&!packet.isEmpty())o.put("packet-encoding",packet);
        String dial=p.get("underlying-proxy","underlyingproxy","detour");if(dial!=null&&!dial.isEmpty())o.put("dialer-proxy",dial);
        String tfo=p.get("tfo","tcp-fast-open","fast-open");if(tfo!=null)o.put("tfo",flag(tfo,false));
        p.get("name","tag","remarks","remark","ps");p.get("test-url","test-timeout","test-interval");p.complete();
        return o;
    }
}
