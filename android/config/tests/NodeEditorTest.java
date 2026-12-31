package com.beicheng.monoconfig;
import org.json.*;
import java.nio.file.*;
import java.util.Base64;
import java.nio.charset.StandardCharsets;
public class NodeEditorTest {
 public static void main(String[] args)throws Exception{
  String u="11111111-2222-4333-8444-555555555555";
  String key=Base64.getUrlEncoder().withoutPadding().encodeToString(new byte[32]);
  String nativeV="testslot = vless, example.invalid, 443, username="+u+", tls=true, sni=example.invalid, client-fingerprint=chrome, udp-relay=true, reality-public-key="+key+", reality-short-id=abcd";
  JSONObject v=NodeCodec.parse("slot",nativeV);
  if(!v.getJSONObject("reality-opts").getString("short-id").equals("abcd")||!v.getBoolean("udp"))throw new AssertionError();
  JSONObject via=NodeCodec.parse("slot","vless://"+u+"@example.invalid:443?security=reality&sni=example.invalid&fp=chrome&pbk="+key+"&sid=abcd&type=tcp");
  if(!via.getJSONObject("reality-opts").getString("public-key").equals(key))throw new AssertionError();
  JSONObject vmPayload=new JSONObject().put("v","2").put("ps","test").put("add","example.invalid").put("port","443").put("id",u).put("aid","0").put("net","ws").put("type","none").put("host","example.invalid").put("path","/test").put("tls","tls").put("sni","example.invalid").put("scy","auto");
  String vmuri="vmess://"+Base64.getEncoder().encodeToString(vmPayload.toString().getBytes(StandardCharsets.UTF_8));
  if(!NodeCodec.parse("slot",vmuri).getJSONObject("ws-opts").getString("path").equals("/test"))throw new AssertionError();
  try{NodeCodec.parse("slot","vless, example.invalid, 99999, username="+u);throw new AssertionError("bad port accepted");}catch(IllegalArgumentException expected){}
  try{NodeCodec.parse("slot",nativeV+", skip-cert-verify=true");throw new AssertionError("TLS bypass accepted");}catch(IllegalArgumentException expected){}
  System.out.println("PASS: node formats and validation");
 }
}
