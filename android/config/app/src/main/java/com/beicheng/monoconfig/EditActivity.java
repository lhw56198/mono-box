package com.beicheng.monoconfig;
import android.app.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.text.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

public final class EditActivity extends Activity {

    private Style ui;
    private String version,file;
    private JSONObject config;
    private final ArrayList<Rule> list=new ArrayList<>();
    private TextView summary;
    private EditText query;
    private LinearLayout rows;
    private boolean dirty,busy;
    static final String DISABLED="x-monobox-disabled-rules";
    static class Rule {
        String value;boolean enabled;
        Rule(String value,boolean enabled){this.value=value;this.enabled=enabled;}
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        ui=new Style(this,"配置与规则","2.0.1");
        LinearLayout panel=ui.section("当前配置");
        summary=ui.label(panel,"正在读取…",14,ui.muted,false,6);
        ui.action(panel,"校验、保存并重启核心",true,v->confirm());
        LinearLayout controls=ui.row(panel);
        ui.action(controls,"编辑全文",false,v->{if(config!=null)full();});
        ui.action(controls,"重新读取",false,v->discard(()->run(null)));
        LinearLayout manage=ui.section("路由与资源");
        ui.action(manage,"应用分流  ·  选择已安装的应用",false,v->apps());
        LinearLayout row=ui.row(manage);
        ui.action(row,"节点",false,v->objects("proxies","节点"));
        ui.action(row,"策略组",false,v->objects("proxy-groups","策略组"));
        ui.action(row,"规则集",false,v->objects("rule-providers","规则集"));
        LinearLayout tools=ui.row(manage);
        ui.action(tools,"导出草稿",false,v->exportDraft());
        LinearLayout box=ui.section("分流规则");
        ui.hint(box,"按顺序匹配。开关可临时禁用规则，点规则可修改、移动或删除。修改后需在顶部保存。");
        LinearLayout ruleButtons=ui.row(box);ui.action(ruleButtons,"＋ 添加规则",false,v->addSimple());
        ui.action(ruleButtons,"原文添加",false,v->{if(config!=null)edit(-1);});
        query=new EditText(this);query.setSingleLine();query.setHint("筛选域名、规则或策略组");ui.input(box,query);
        rows=new LinearLayout(this);rows.setOrientation(1);box.addView(rows);
        query.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(Editable s){draw();}
        });


        run(null);
    }
    void message(String s){new AlertDialog.Builder(this).setMessage(s).setPositiveButton("知道了",null).show();}
    void discard(Runnable task){
        if(busy)return;
        if(!dirty){task.run();return;}
        new AlertDialog.Builder(this).setMessage("放弃还没保存的修改？").setPositiveButton("放弃",(d,w)->task.run()).setNegativeButton("取消",null).show();
    }
    @Override public void onBackPressed(){discard(this::finish);}
    void parse(String raw)throws Exception{
        JSONObject obj=new JSONObject(raw);
        JSONArray rules=obj.optJSONArray("rules");if(rules==null)throw new JSONException("rules");
        ArrayList<Rule> items=new ArrayList<>();
        for(int i=0;i<rules.length();i++){
            if(!(rules.get(i) instanceof String))throw new JSONException("rule");
            items.add(new Rule(rules.getString(i),true));
        }
        JSONArray off=obj.optJSONArray(DISABLED);
        if(off!=null)for(int i=0;i<off.length();i++){
            JSONObject x=off.getJSONObject(i);
            items.add(Math.max(0,Math.min(items.size(),x.getInt("index"))),new Rule(x.getString("value"),false));
        }
        config=obj;list.clear();list.addAll(items);draw();
    }
    String encode()throws Exception{
        JSONArray on=new JSONArray(),off=new JSONArray();
        for(int i=0;i<list.size();i++){
            Rule r=list.get(i);
            if(r.enabled)on.put(r.value);
            else off.put(new JSONObject().put("index",i).put("value",r.value));
        }
        config.put("rules",on);config.remove(DISABLED);if(off.length()>0)config.put(DISABLED,off);
        return config.toString(2);
    }
    void update(){
        int count=0;for(Rule r:list)if(r.enabled)count++;
        summary.setText(file+"\n已启用 "+count+" / "+list.size()+" 条"+(dirty?"    ·    未保存":""));
    }
    void draw(){
        if(config==null)return;update();rows.removeAllViews();
        String q=query.getText().toString().toLowerCase(Locale.ROOT).trim();
        int shown=0;
        for(int i=0;i<list.size();i++){
            Rule r=list.get(i);final int index=i;
            if(!r.value.toLowerCase(Locale.ROOT).contains(q))continue;
            if(++shown>400){ui.hint(rows,"只显示前 400 条，请筛选查看其余规则。");break;}
            LinearLayout line=ui.row(rows);line.setGravity(Gravity.CENTER_VERTICAL);
            TextView t=ui.label(line,(i+1)+"   "+r.value,14,r.enabled?ui.ink:ui.muted,false,0);
            t.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));t.setPadding(0,ui.dp(13),ui.dp(4),ui.dp(13));
            t.setOnClickListener(v->edit(index));
            Switch toggle=new Switch(this);toggle.setChecked(r.enabled);toggle.setContentDescription("启用规则 "+(i+1));line.addView(toggle);
            toggle.setOnCheckedChangeListener((v,on)->{r.enabled=on;t.setTextColor(on?ui.ink:ui.muted);dirty=true;update();});
        }
        if(shown==0)ui.hint(rows,"没有匹配的规则");
    }
    void edit(int i){
        LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(40,10,40,10);
        EditText value=new EditText(this);value.setHint("DOMAIN-SUFFIX,example.com,DIRECT");
        if(i>=0)value.setText(list.get(i).value);
        ui.input(box,value);
        ui.hint(box,"插入位置（从 1 开始，通常放在 MATCH 之前）");
        EditText pos=new EditText(this);pos.setInputType(InputType.TYPE_CLASS_NUMBER);pos.setText(""+(i<0?1:i+1));ui.input(box,pos);
        AlertDialog.Builder builder=new AlertDialog.Builder(this).setTitle(i<0?"添加规则":"修改规则").setView(box).setPositiveButton("确认",null).setNegativeButton("取消",null);
        if(i>=0)builder.setNeutralButton("删除",(d,w)->{list.remove(i);dirty=true;draw();});
        AlertDialog dialog=builder.show();
        dialog.getButton(-1).setOnClickListener(v->{
            String s=value.getText().toString().trim();
            if(!s.contains(",")||s.contains("\n")||s.contains("\r")){value.setError("请输入一条完整的规则");return;}
            int at;try{at=Integer.parseInt(pos.getText().toString())-1;}catch(Exception ex){at=-1;}
            if(at<0||at>list.size()-(i>=0?1:0)){pos.setError("位置超出范围");return;}
            boolean on=i<0||list.remove(i).enabled;list.add(at,new Rule(s,on));dirty=true;draw();dialog.dismiss();
        });
    }
    void full(){
        try{
            EditText text=new EditText(this);text.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            text.setTextSize(13);text.setTypeface(android.graphics.Typeface.MONOSPACE);text.setText(encode());text.setGravity(Gravity.TOP);text.setMinLines(9);text.setMaxLines(22);
            AlertDialog dialog=new AlertDialog.Builder(this).setTitle("配置全文 · JSON").setMessage("保留 rules 数组。内容包含节点密钥，请勿分享。").setView(text).setPositiveButton("更新草稿",null).setNegativeButton("取消",null).show();
            dialog.getButton(-1).setOnClickListener(v->{try{String s=text.getText().toString();JSONTokener parser=new JSONTokener(s);if(!(parser.nextValue() instanceof JSONObject)||parser.nextClean()!=0)throw new JSONException("json");parse(s);dirty=true;draw();dialog.dismiss();}catch(Exception ex){message("请检查 JSON 格式和 rules 数组。");}});
        }catch(Exception e){message("无法打开配置。");}
    }
    void confirm(){
        if(config==null||busy)return;
        try{
            byte[] payload=ProfileExport.encode(encode());
            if(payload.length>1048576){message("超过 1 MiB，不能写入。");return;}
            String warn="将备份并更新 "+file+"，自动重启核心，现有连接会短暂中断。保存为 JSON 格式的 YAML，原注释不保留。订阅更新可能覆盖手动修改。";
            if(config.getJSONArray("rules").length()==0)warn="当前没有启用的规则，流量可能直连。\n"+warn;
            new AlertDialog.Builder(this).setTitle("应用到手机？").setMessage(warn).setPositiveButton("保存并重启",(d,w)->run(payload)).setNegativeButton("取消",null).show();
        }catch(Exception e){message("配置序列化失败。");}
    }
    String command(boolean read)throws Exception{
        try(InputStream in=getAssets().open("box.editor")){
            byte[] b=new byte[32768];int n,off=0;
            while(off<b.length&&(n=in.read(b,off,b.length-off))!=-1)off+=n;
            return "set -- "+(read?"read":"apply")+"\n"+new String(b,0,off,StandardCharsets.UTF_8);
        }
    }
    void run(byte[] payload){
        if(busy)return;busy=true;
        boolean reading=payload==null;
        ProgressDialog dialog=ProgressDialog.show(this,reading?"读取当前配置":"校验并应用","请允许 KernelSU 授权，等待操作完成…",true,false);
        new Thread(()->{
            String result="";
            ExecutorService pool=Executors.newFixedThreadPool(2);
            java.lang.Process child=null;
            try{
                child=new ProcessBuilder("su","-c",command(reading)).redirectErrorStream(false).start();
                final java.lang.Process proc=child;
                Future<String> out=pool.submit(()->{
                    ByteArrayOutputStream buf=new ByteArrayOutputStream();
                    byte[] tmp=new byte[8192];int k;
                    try(InputStream in=proc.getInputStream()){while((k=in.read(tmp))!=-1){if(buf.size()+k>4194304)throw new IOException();buf.write(tmp,0,k);}}
                    return buf.toString("UTF-8");
                });
                pool.submit(()->{try(InputStream err=proc.getErrorStream()){byte[] buf=new byte[1024];while(err.read(buf)!=-1){}}return true;});
                try(OutputStream stdin=proc.getOutputStream()){if(!reading){stdin.write((version+"\n"+file+"\n").getBytes(StandardCharsets.UTF_8));stdin.write(payload);}}
                if(proc.waitFor(240,TimeUnit.SECONDS))result=out.get(3,TimeUnit.SECONDS);
            }catch(Exception ignored){}finally{if(child!=null&&child.isAlive())child.destroy();pool.shutdownNow();}
            final String res=result;
            runOnUiThread(()->{
                busy=false;if(isFinishing()||isDestroyed())return;dialog.dismiss();
                try{
                    if(reading){
                        String[] parts=res.split("\n",3);
                        if(parts.length==3&&parts[0].matches("[0-9a-f]{64}")){

                            parse(parts[2]);
                            version=parts[0];file=parts[1];dirty=false;update();return;
                        }
                    }else if(res.trim().equals("EDIT_OK")){
                        dirty=false;Toast.makeText(this,"已保存，核心接口正常",Toast.LENGTH_LONG).show();run(null);return;
                    }
                }catch(Exception e){message("读取失败，请确认配置包含有效的 rules 数组。");return;}
                message(res.contains("STALE")?"文件已在其他位置修改，请重新读取。":
                        res.contains("ROLLED_BACK")?"启动失败，已恢复备份并重新启动。":
                        res.contains("RECOVER")?"恢复未确认，请检查备份和核心日志。":
                        res.contains("VALIDATE")?"核心校验失败，未写入。请检查规则、节点组及 run/edit-check.log。":
                        res.contains("POLICY")?"安全校验未通过，请检查监听地址和入站设置。":
                        res.contains("BUSY")?"另一次保存尚未完成。":"操作未确认，请检查 Root 授权、模块及当前文件状态。");
            });
        },"mono-editor").start();
    }

    private LinearLayout column(){
        LinearLayout v=new LinearLayout(this);v.setOrientation(1);v.setPadding(ui.dp(18),ui.dp(6),ui.dp(18),ui.dp(12));return v;
    }
    private EditText entry(LinearLayout box,String label,String value,boolean multi){
        ui.hint(box,label);EditText e=new EditText(this);e.setTextSize(15);
        e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS|(multi?InputType.TYPE_TEXT_FLAG_MULTI_LINE:0));
        if(!multi)e.setSingleLine();else {e.setMinLines(3);e.setMaxLines(11);}
        ui.input(box,e);e.setText(value);return e;
    }
    private String val(EditText e){return e.getText().toString().trim();}
    private void changed(){dirty=true;draw();}
    private ArrayList<String> names(String key){
        ArrayList<String> out=new ArrayList<>();
        if(config==null)return out;
        if(key.equals("rule-providers")){
            JSONObject obj=config.optJSONObject(key);
            if(obj!=null)for(Iterator<String> it=obj.keys();it.hasNext();)out.add(it.next());
        }else{
            JSONArray arr=config.optJSONArray(key);
            if(arr!=null)for(int i=0;i<arr.length();i++){JSONObject o=arr.optJSONObject(i);if(o!=null)out.add(o.optString("name"));}
        }
        return out;
    }
    private ArrayList<String> targets(){
        ArrayList<String> t=new ArrayList<>();t.add("DIRECT");t.addAll(names("proxy-groups"));t.addAll(names("proxies"));return t;
    }
    private Spinner choices(LinearLayout box,List<String> items,String target){
        Spinner sp=new Spinner(this);
        ArrayAdapter<String> ad=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,items);ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sp.setAdapter(ad);sp.setMinimumHeight(ui.dp(48));box.addView(sp,ui.lp(2));sp.setSelection(Math.max(0,items.indexOf(target)));return sp;
    }
    private void picker(String title,List<String> items,java.util.function.IntConsumer select){
        LinearLayout b=column();EditText filter=entry(b,"搜索名称或包名","",false);filter.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);filter.setHint("输入关键词");
        ListView lv=new ListView(this);b.addView(lv,new LinearLayout.LayoutParams(-1,(int)(getResources().getDisplayMetrics().heightPixels*.47)));
        ArrayList<Integer> ids=new ArrayList<>();
        ArrayAdapter<String> ad=new ArrayAdapter<>(this,android.R.layout.simple_list_item_1,new ArrayList<String>());lv.setAdapter(ad);
        Runnable refresh=()->{String term=val(filter).toLowerCase(Locale.ROOT);ids.clear();ad.setNotifyOnChange(false);ad.clear();
            for(int i=0;i<items.size();i++)if(items.get(i).toLowerCase(Locale.ROOT).contains(term)){ids.add(i);ad.add(items.get(i));}
            ad.notifyDataSetChanged();};
        filter.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(Editable e){refresh.run();}
        });refresh.run();
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(title).setView(b).setNegativeButton("关闭",null).show();
        lv.setOnItemClickListener((parent,v,i,id)->{dialog.dismiss();select.accept(ids.get(i));});
    }
    private String appPrefix(String pkg){return "PROCESS-NAME,"+pkg+",";}
    private String childPrefix(String pkg){return "PROCESS-NAME-WILDCARD,"+pkg+":*,";}
    private String currentApp(String pkg){
        String prefix=appPrefix(pkg);
        for(Rule r:list)if(r.enabled&&r.value.startsWith(prefix))return r.value.substring(prefix.length());
        return "";
    }
    private ArrayList<String[]> packages;
    private void apps(){
        if(config==null)return;
        packages=null;
        ProgressDialog wait=ProgressDialog.show(this,"应用分流","正在读取已安装应用…",true,false);
        new Thread(()->{
            ArrayList<String[]> out=new ArrayList<>();
            try{
                android.content.pm.PackageManager pm=getPackageManager();
                for(android.content.pm.ApplicationInfo app:pm.getInstalledApplications(0)){
                    String pkg=app.packageName;String label=pkg;
                    try{label=app.loadLabel(pm).toString().replace('\n',' ');}catch(Exception ignored){}
                    out.add(new String[]{label,pkg,(app.flags&1)==0?"0":"1"});
                }
                out.sort((a,b)->a[2].equals(b[2])?a[0].compareToIgnoreCase(b[0]):a[2].compareTo(b[2]));
            }catch(Exception ignored){}
            runOnUiThread(()->{if(isFinishing()||isDestroyed())return;wait.dismiss();
                if(out.size()<2){
                    new AlertDialog.Builder(this).setTitle("需要应用列表权限").setMessage("请允许读取已安装的应用。首次授权后点重新读取。").setPositiveButton("重新读取",(d,w)->apps()).setNegativeButton("关闭",null).show();return;
                }
                packages=out;showApps();});
        },"mono-app-list").start();
    }
    private void showApps(){
        ArrayList<String[]> apps=new ArrayList<>(packages);
        apps.sort(Comparator.comparing(a->currentApp(a[1]).isEmpty()));
        ArrayList<String> labels=new ArrayList<>();
        for(String[] a:apps){String target=currentApp(a[1]);labels.add(a[0]+(target.isEmpty()?"":"  →  "+target)+"\n"+a[1]);}
        picker("应用分流  ·  "+apps.size(),labels,i->{
            String[] app=apps.get(i);String pkg=app[1];
            ArrayList<String> options=targets();options.add(0,"跟随原规则");
            String current=currentApp(pkg);
            if(!current.isEmpty()&&!options.contains(current))options.add(current);
            LinearLayout b=column();ui.hint(b,pkg+"\nDIRECT 为直连，可选择配置中的节点或策略组。已指定的应用优先于普通规则，包含同包子进程。");
            Spinner sp=choices(b,options,current);
            ui.hint(b,"系统代下载和共享进程可能由其他应用发出。返回首页保存后生效。");
            new AlertDialog.Builder(this).setTitle(app[0]).setView(b).setNegativeButton("取消",null).setPositiveButton("更新草稿",(d,w)->{
                list.removeIf(x->x.value.startsWith(appPrefix(pkg))||x.value.startsWith(childPrefix(pkg)));
                if(sp.getSelectedItemPosition()>0){
                    String value=(String)sp.getSelectedItem();
                    try{if("off".equalsIgnoreCase(config.optString("find-process-mode")))config.put("find-process-mode","strict");}catch(JSONException ignored){}
                    list.add(0,new Rule(childPrefix(pkg)+value,true));list.add(0,new Rule(appPrefix(pkg)+value,true));
                }
                changed();showApps();
            }).show();
        });
    }
    private void objects(String key,String title){
        if(config==null)return;
        ArrayList<String> items=names(key);
        ArrayList<String> labels=new ArrayList<>();labels.add("＋ 新增"+title);
        for(int i=0;i<items.size();i++){
            String name=items.get(i);
            if(key.equals("rule-providers")){
                String prefix="RULE-SET,"+name+",",position="未引用";
                for(int z=0;z<list.size();z++)if(list.get(z).value.startsWith(prefix)){position="第 "+(z+1)+" 条"+(list.get(z).enabled?"":" · 已禁用");break;}
                labels.add(name+"   ·   "+position);
            }else labels.add((i+1)+"   "+name);
        }
        picker(title+"  ·  "+items.size(),labels,i->{try{
            if(key.equals("rule-providers"))provider(i==0?null:items.get(i-1));
            else objectEdit(key,title,i-1);
        }catch(Exception e){message("读取失败，请检查全文中的配置结构。");}});
    }
    private int position(EditText e,int max){
        int pos=Integer.parseInt(val(e));if(pos<1||pos>max)throw new IllegalArgumentException();return pos-1;
    }
    private void validName(String s){
        if(s.isEmpty()||s.contains(",")||s.contains("\n")||s.contains("\r"))throw new IllegalArgumentException();
    }
    private boolean referenced(String name){
        for(Rule r:list)if(Arrays.asList(r.value.split(",")).contains(name))return true;
        JSONArray groups=config.optJSONArray("proxy-groups");
        if(groups!=null)for(int i=0;i<groups.length();i++){
            JSONObject g=groups.optJSONObject(i);if(g==null)continue;
            JSONArray refs=g.optJSONArray("proxies");if(refs!=null)for(int x=0;x<refs.length();x++)if(refs.optString(x).equals(name))return true;
        }
        JSONArray nodes=config.optJSONArray("proxies");
        if(nodes!=null)for(int i=0;i<nodes.length();i++)if(name.equals(nodes.optJSONObject(i).optString("dialer-proxy")))return true;
        return false;
    }
    private void objectEdit(String key,String title,int index)throws Exception{
        boolean node=key.equals("proxies");
        JSONArray arr=config.optJSONArray(key);final JSONArray items=arr==null?new JSONArray():arr;
        JSONObject old=index<0?null:items.getJSONObject(index);
        String before=old==null?"":old.getString("name");
        LinearLayout b=column();
        EditText name=entry(b,title+"名称",before,false);
        String initial=old==null?(node?"":"{\"type\":\"select\",\"proxies\":[\"DIRECT\"]}"):old.toString(2);
        EditText raw=entry(b,node?"节点链接、Surfboard 参数或单个 Mihomo JSON 对象":"策略组 JSON，可修改类型和成员",initial,true);
        raw.setHint(node?"vless:// 或 vmess:// 或 JSON":"策略组参数");
        EditText pos=entry(b,"列表位置",Integer.toString(index<0?items.length()+1:index+1),false);
        ArrayList<String> groups=names("proxy-groups");groups.add(0,"不追加到策略组");
        if(node)ui.hint(b,"可额外加入一个已有策略组");
        Spinner group=choices(b,groups,groups.get(0));if(!node)group.setVisibility(View.GONE);
        ScrollView scroll=new ScrollView(this);scroll.addView(b);
        AlertDialog.Builder base=new AlertDialog.Builder(this).setTitle((old==null?"新增":"修改")+title).setView(scroll).setPositiveButton("更新草稿",null).setNegativeButton("取消",null);
        if(index>=0)base.setNeutralButton("删除",(d,w)->{
            if(referenced(before)){message("仍被规则、策略组或节点引用，请先移除引用。");return;}
            items.remove(index);changed();
        });
        AlertDialog dlg=base.show();
        dlg.getButton(-1).setOnClickListener(v->{
            try{
                String k=val(name);validName(k);
                if(!k.equals(before)&&(targets().contains(k)||k.equals("REJECT"))){name.setError("名称已存在");return;}
                if(index>=0&&!before.equals(k)&&referenced(before)){name.setError("被引用的名称不能直接修改");return;}
                int at=position(pos,items.length()+(index<0?1:0));
                JSONObject obj=node&&!val(raw).startsWith("{")?NodeCodec.parse(k,val(raw)):new JSONObject(val(raw));
                if(obj.optString("type").isEmpty()||(node&&(obj.optString("server").isEmpty()||obj.optInt("port")<1||obj.optInt("port")>65535)))throw new JSONException("fields");
                obj.put("name",k);
                JSONArray next=new JSONArray();for(int i=0;i<items.length();i++)if(i!=index)next.put(items.get(i));
                JSONArray result=new JSONArray();for(int i=0;i<=next.length();i++){if(i==at)result.put(obj);if(i<next.length())result.put(next.get(i));}
                if(node&&group.getSelectedItemPosition()>0){
                    JSONObject g=config.getJSONArray("proxy-groups").getJSONObject(group.getSelectedItemPosition()-1);
                    JSONArray members=g.optJSONArray("proxies");if(members==null){members=new JSONArray();g.put("proxies",members);}
                    boolean found=false;for(int i=0;i<members.length();i++)if(k.equals(members.optString(i)))found=true;
                    if(!found)members.put(k);
                }
                config.put(key,result);changed();dlg.dismiss();
            }catch(Exception e){message("请检查名称、位置和参数。节点须包含类型、服务器与有效端口。");}
        });
    }
    private void provider(String name)throws Exception{
        JSONObject existing=config.optJSONObject("rule-providers");
        JSONObject providers=existing==null?new JSONObject():existing;
        JSONObject old=name==null?new JSONObject():providers.getJSONObject(name);
        LinearLayout box=column();EditText key=entry(box,"规则集名称",name==null?"":name,false);key.setEnabled(name==null);
        EditText url=entry(box,"HTTPS 规则地址",old.optString("url"),false);
        ui.hint(box,"规则类型");Spinner behavior=choices(box,Arrays.asList("domain","ipcidr","classical"),old.optString("behavior","domain"));
        ui.hint(box,"文件格式");Spinner format=choices(box,Arrays.asList("yaml","text","mrs"),old.optString("format","yaml"));
        EditText interval=entry(box,"更新间隔（秒）",old.optString("interval","86400"),false);
        String prefix="RULE-SET,"+name+",";
        int prev=-1;
        if(name!=null)for(int i=0;i<list.size();i++)if(list.get(i).value.startsWith(prefix)){prev=i;break;}
        final int idx=prev;
        String dest=idx<0?"PROXY":list.get(idx).value.split(",")[2];
        ArrayList<String> options=targets();options.add("REJECT");if(!options.contains(dest))options.add(dest);
        ui.hint(box,"匹配后使用");Spinner sp=choices(box,options,dest);
        EditText pos=entry(box,"匹配优先级（在全部规则中的位置）",String.valueOf(idx<0?Math.max(1,list.size()):idx+1),false);
        CheckBox enabled=new CheckBox(this);enabled.setText("启用规则");enabled.setChecked(idx<0||list.get(idx).enabled);box.addView(enabled);
        ScrollView wrap=new ScrollView(this);wrap.addView(box);
        AlertDialog.Builder builder=new AlertDialog.Builder(this).setTitle(name==null?"添加规则集":"编辑规则集").setView(wrap).setNegativeButton("取消",null).setPositiveButton("更新草稿",null);
        if(name!=null)builder.setNeutralButton("删除",(d,w)->{
            if(config.optJSONObject("dns")!=null&&config.optJSONObject("dns").toString().contains("rule-set:")&&config.optJSONObject("dns").toString().contains(name)){message("请先在全文中移除 DNS 对该规则集的引用。");return;}
            providers.remove(name);list.removeIf(x->x.value.startsWith(prefix));changed();
        });
        AlertDialog dlg=builder.show();
        dlg.getButton(-1).setOnClickListener(v->{
            try{
                String k=val(key);if(!k.matches("[a-zA-Z0-9_-]{1,64}")||(name==null&&providers.has(k))){key.setError("名称需唯一，可用英文、数字、短横线和下划线");return;}
                android.net.Uri uri=android.net.Uri.parse(val(url));if(!"https".equals(uri.getScheme())||uri.getHost()==null){url.setError("请使用 HTTPS 地址");return;}
                int seconds=Integer.parseInt(val(interval)),at=position(pos,list.size()+(idx<0?1:0));if(seconds<60)throw new IllegalArgumentException();
                JSONObject obj=new JSONObject(old.toString());
                obj.put("type","http").put("behavior",behavior.getSelectedItem()).put("format",format.getSelectedItem()).put("url",val(url)).put("interval",seconds);
                if(!obj.has("path"))obj.put("path","./rules/custom_"+k+"."+format.getSelectedItem());
                String suffix=idx>=0&&list.get(idx).value.endsWith(",no-resolve")?",no-resolve":"";
                providers.put(k,obj);config.put("rule-providers",providers);
                if(idx>=0)list.remove(idx);
                list.add(at,new Rule("RULE-SET,"+k+","+sp.getSelectedItem()+suffix,enabled.isChecked()));
                changed();dlg.dismiss();
            }catch(Exception e){message("请检查匹配位置和更新间隔（至少 60 秒）。");}
        });
    }

    private byte[] exportData;
    private void exportDraft(){
        if(config==null||busy)return;
        new AlertDialog.Builder(this).setTitle("导出配置草稿").setMessage("文件包含节点凭据，请选择可信的存储位置。导出不会重启核心。")
        .setNegativeButton("取消",null).setPositiveButton("选择位置",(d,w)->{
            try{
                exportData=ProfileExport.encode(encode());
                android.content.Intent i=new android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(android.content.Intent.CATEGORY_OPENABLE).setType("application/x-yaml")
                    .putExtra(android.content.Intent.EXTRA_TITLE,"MonoBox_export.yaml");
                startActivityForResult(i,83);
            }catch(Exception ex){exportData=null;message("导出失败，请检查文件管理器。");}
        }).show();
    }
    @Override protected void onActivityResult(int req,int code,android.content.Intent data){
        super.onActivityResult(req,code,data);
        if(req!=83)return;
        try{
            if(code!=RESULT_OK||data==null||data.getData()==null)return;
            if(exportData==null)throw new IOException();
            try(OutputStream out=getContentResolver().openOutputStream(data.getData(),"wt")){
                if(out==null)throw new IOException();out.write(exportData);
            }
            Toast.makeText(this,"已导出配置",Toast.LENGTH_SHORT).show();
        }catch(Exception e){message("无法写入文件，请重新导出。");}finally{exportData=null;}
    }
    private void addSimple(){
        if(config==null)return;
        LinearLayout b=column();
        ui.hint(b,"规则类型");
        Spinner kind=choices(b,Arrays.asList("DOMAIN-SUFFIX","DOMAIN","DOMAIN-KEYWORD","IP-CIDR","IP-CIDR6","PROCESS-NAME","RULE-SET","GEOIP","DST-PORT","NETWORK","MATCH"),"DOMAIN-SUFFIX");
        EditText text=entry(b,"匹配内容（MATCH 留空）","",false);text.setHint("example.com");
        ui.hint(b,"出站目标");ArrayList<String> routes=targets();routes.add("REJECT");
        Spinner route=choices(b,routes,"PROXY");
        int first=0;while(first<list.size()&&list.get(first).value.startsWith("PROCESS-NAME"))first++;
        EditText index=entry(b,"插入位置（按顺序匹配）",String.valueOf(first+1),false);
        CheckBox nr=new CheckBox(this);nr.setText("IP 规则不主动解析域名");nr.setChecked(true);b.addView(nr);
        ScrollView wrap=new ScrollView(this);wrap.addView(b);
        AlertDialog d=new AlertDialog.Builder(this).setTitle("添加规则").setView(wrap).setNegativeButton("取消",null).setPositiveButton("添加到草稿",null).show();
        d.getButton(-1).setOnClickListener(v->{
            try{
                String type=String.valueOf(kind.getSelectedItem());String key=val(text);
                if(!type.equals("MATCH"))validName(key);
                if(type.equals("RULE-SET")&&!names("rule-providers").contains(key)){text.setError("请先添加此规则集");return;}
                String line=type+","+(type.equals("MATCH")?"":key+",")+route.getSelectedItem();
                if(nr.isChecked()&&(type.startsWith("IP-CIDR")||type.equals("GEOIP")))line+=",no-resolve";
                list.add(position(index,list.size()+1),new Rule(line,true));changed();d.dismiss();
            }catch(Exception ex){message("请检查匹配内容和位置。");}
        });
    }
}
