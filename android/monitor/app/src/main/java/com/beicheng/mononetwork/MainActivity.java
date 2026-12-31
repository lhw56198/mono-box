package com.beicheng.mononetwork;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;

public final class MainActivity extends Activity implements SharedPreferences.OnSharedPreferenceChangeListener {
    private EditText toCell,toWifi,port,secret,group,cellular,wifi,mapping;
    private CheckBox autoBoot;
    private TextView status;
    private SharedPreferences prefs;
    private Style ui; private LinearLayout body; private TextView permission;
    private static final int PERMS=110;
    @Override public void onCreate(Bundle b){
        super.onCreate(b);prefs=Settings.prefs(this);
        ui=new Style(this,"网络助手","1.7.1");
        body=ui.section("监听状态");
        ui.action(body,"核心面板 · 连接 / 规则 / 日志",false,v->startActivity(new Intent(this,Dashboard.class)));
        status=ui.label(body,"",16,ui.accent,true,6);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        ui.hint(body,"优先使用已连接的 Wi-Fi。停止监听后，核心继续使用上次选择。");
        ui.action(body,"保存并启动 / 重新同步",true,v->saveAndStart());
        LinearLayout row=ui.row(body);
        ui.action(row,"仅保存",false,v->{if(persistSettings())Toast.makeText(this,"已保存，重新同步后生效",Toast.LENGTH_LONG).show();});
        ui.action(row,"停止监听",false,v->{prefs.edit().putBoolean("enabled",false).putString("status","已停止").apply();stopService(new Intent(this,NetworkService.class));status.setText("已停止");});
        body=ui.section("切换延时");
        toCell=delayField("Wi-Fi → 蜂窝（秒）",NetworkPolicy.CELL_KEY,NetworkPolicy.CELL_DEFAULT);
        toWifi=delayField("蜂窝 → Wi-Fi（秒）",NetworkPolicy.WIFI_KEY,NetworkPolicy.WIFI_DEFAULT);
        ui.hint(body,"可填 0–60 秒。0 表示网络验证通过后立即同步。切换 Wi-Fi 时也使用第二项。");
        LinearLayout delayButtons=ui.row(body);
        ui.action(delayButtons,"保存延时",true,v->{
            if(!validDelays())return;
            putDelays(prefs.edit()).apply();
            Toast.makeText(this,"延时已保存，下次网络切换生效",Toast.LENGTH_SHORT).show();
        });
        ui.action(delayButtons,"填入默认值",false,v->{
            toCell.setText(String.valueOf(NetworkPolicy.CELL_DEFAULT));
            toWifi.setText(String.valueOf(NetworkPolicy.WIFI_DEFAULT));
        });
        body=ui.section("本机连接");
        ui.hint(body,"请先启动 Mihomo。密码可在模块 WebUI 的 clash_api_secret 中查看。");
        port=field("本地 API 端口",Integer.toString(prefs.getInt("port",9090)),InputType.TYPE_CLASS_NUMBER);
        secret=field("API 密码",prefs.getString("secret",""),InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        group=field("选择组名称",prefs.getString("group","PROXY"),InputType.TYPE_CLASS_TEXT);
        body=ui.section("网络切换规则");
        cellular=field("蜂窝默认目标",prefs.getString("cellular","DIRECT"),InputType.TYPE_CLASS_TEXT);
        wifi=field("其他 Wi-Fi 目标",prefs.getString("wifi","DIRECT"),InputType.TYPE_CLASS_TEXT);
        mapping=field("指定 Wi-Fi（每行填写 网络名称=节点组）",prefs.getString("mapping",Settings.DEFAULT_MAP),InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        mapping.setMinLines(4); mapping.setSingleLine(false);
        mapping.setGravity(Gravity.TOP|Gravity.START);
        body=ui.section("启动与权限");
        autoBoot=new CheckBox(this);autoBoot.setText("开机后恢复监听");autoBoot.setChecked(prefs.getBoolean("autoBoot",false));autoBoot.setMinHeight(dp(48));body.addView(autoBoot);
        ui.hint(body,"开机后沿用上次选择，网络改变时才切换。无法识别 Wi-Fi 时保留当前节点。");
        permission=ui.label(body,"",14,ui.accent,true,10);
        ui.hint(body,"识别 Wi-Fi 名称需要精确位置和系统定位。若开机后无法识别，可将位置权限设为始终允许。");
        ui.action(body,"管理应用权限",false,v->startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+getPackageName()))));
        ui.action(body,"保存全部设置",true,v->{if(persistSettings())Toast.makeText(this,"已保存，重新同步后生效",Toast.LENGTH_LONG).show();});
    }
    private int dp(int n){return ui.dp(n);}
    private EditText field(String label,String value,int type){
        TextView t=ui.label(body,label,14,ui.muted,true,12);
        EditText e=new EditText(this);e.setId(View.generateViewId());t.setLabelFor(e.getId());
        e.setText(value);e.setInputType(type);e.setTextSize(15);ui.input(body,e);return e;
    }
    private String value(EditText e){return e.getText().toString().trim();}
    private EditText delayField(String label,String key,int fallback){
        EditText e=field(label,Integer.toString(prefs.getInt(key,fallback)),InputType.TYPE_CLASS_NUMBER);
        e.setSingleLine(true);e.setSelectAllOnFocus(true);
        return e;
    }
    private boolean validDelays(){
        for(EditText e:new EditText[]{toCell,toWifi}){
            try{NetworkPolicy.parseDelay(value(e));e.setError(null);}
            catch(IllegalArgumentException ex){e.setError("请输入 0 到 60 之间的整数");e.requestFocus();return false;}
        }
        return true;
    }
    private SharedPreferences.Editor putDelays(SharedPreferences.Editor e){
        return e.putInt(NetworkPolicy.CELL_KEY,NetworkPolicy.parseDelay(value(toCell)))
                .putInt(NetworkPolicy.WIFI_KEY,NetworkPolicy.parseDelay(value(toWifi)));
    }
    private boolean persistSettings(){
        if(!validDelays())return false;
        try{
            int p=Integer.parseInt(value(port));new Settings(p,value(secret),value(group),value(cellular),value(wifi),value(mapping),autoBoot.isChecked());
            putDelays(prefs.edit()).putInt("port",p).putString("secret",value(secret)).putString("group",value(group))
                .putString("cellular",value(cellular)).putString("wifi",value(wifi)).putString("mapping",value(mapping))
                .putBoolean("autoBoot",autoBoot.isChecked()).apply();
        }catch(Exception e){Toast.makeText(this,"配置错误："+e.getMessage(),Toast.LENGTH_LONG).show();return false;}
        return true;
    }
    private void saveAndStart(){
        if(!persistSettings())return;
        java.util.ArrayList<String> needed=new java.util.ArrayList<>();
        if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED){
            needed.add(Manifest.permission.ACCESS_COARSE_LOCATION);needed.add(Manifest.permission.ACCESS_FINE_LOCATION);
        }
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)needed.add(Manifest.permission.POST_NOTIFICATIONS);
        if(!needed.isEmpty())requestPermissions(needed.toArray(new String[0]),PERMS);
        else startMonitoring();
    }
    private void startMonitoring(){
        prefs.edit().putBoolean("enabled",true).apply();
        try{startForegroundService(new Intent(this,NetworkService.class).putExtra("from_ui",true));status.setText("正在启动监听");}
        catch(RuntimeException ex){status.setText("系统限制启动服务，请检查权限");}
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){super.onRequestPermissionsResult(request,permissions,results);if(request==PERMS)startMonitoring();}
    @Override protected void onResume(){super.onResume();
        boolean fine=checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED;
        boolean location=Build.VERSION.SDK_INT<28 || getSystemService(android.location.LocationManager.class).isLocationEnabled();
        permission.setText((fine?"已授权精确位置":"未授权精确位置")+"  ·  "+(location?"系统定位已开启":"系统定位已关闭"));prefs.registerOnSharedPreferenceChangeListener(this);status.setText(prefs.getString("status","未启动"));}
    @Override protected void onPause(){prefs.unregisterOnSharedPreferenceChangeListener(this);super.onPause();}
    @Override public void onSharedPreferenceChanged(SharedPreferences p,String key){if("status".equals(key))runOnUiThread(()->status.setText(p.getString("status","未启动")));}
}
