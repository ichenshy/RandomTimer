package cn.local.weeklytimer;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.text.SimpleDateFormat;

public class Home extends Activity {
    static final int GREEN=0xff00695c, INK=0xff142c32, GRAY=0xff486169, BG=0xfff1f6f6;
    static final String WEEK="一二三四五六日";
    SharedPreferences p;
    LinearLayout cards;
    final SharedPreferences.OnSharedPreferenceChangeListener listener=(s,k)->{
        if(k!=null && k.endsWith("next")) cards.post(this::render);
    };
    static String label(Context c,String pkg){
        PackageManager pm=c.getPackageManager();
        try{return pm.getApplicationLabel(pm.getApplicationInfo(pkg,0)).toString();}
        catch(PackageManager.NameNotFoundException e){return pkg;}
    }
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    LinearLayout group(LinearLayout parent,boolean row){
        LinearLayout g=new LinearLayout(this);
        g.setOrientation(row?0:1);
        g.setGravity(Gravity.CENTER_VERTICAL);
        if(parent!=null)parent.addView(g,-1,-2);
        return g;
    }
    void paint(View v,int color){
        GradientDrawable d=new GradientDrawable();
        d.setColor(color);d.setCornerRadius(dp(14));v.setBackground(d);
    }
    TextView text(LinearLayout g,String s,int size,int color){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);
        t.setPadding(0,dp(6),0,dp(6));g.addView(t);return t;
    }
    void flex(View v){v.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));}
    Button button(LinearLayout g,String s,View.OnClickListener click){
        Button b=new Button(this);b.setText(s);b.setTextColor(GREEN);b.setTextSize(15);
        b.setMinWidth(0);b.setMinimumWidth(0);b.setOnClickListener(click);g.addView(b);return b;
    }
    void tip(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    Set<String> ids(){return new TreeSet<>(p.getStringSet("ids",Collections.emptySet()));}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);p=Timer.prefs(this);
        getWindow().setStatusBarColor(GREEN);
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(BG);
        LinearLayout root=group(null,false);scroll.addView(root);
        root.setPadding(dp(18),dp(22),dp(18),dp(24));
        text(root,"随机定时器",29,INK).setTypeface(null,1);
        text(root,"每个选中日执行一次，按手机本地时间安排。",14,GRAY);
        cards=group(root,false);
        Button add=button(root,"＋  新建定时任务",v->choose(null));
        add.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(52)));
        paint(add,GREEN);add.setTextColor(-1);
        text(root,"首次使用 · MIUI",17,INK);
        text(root,"允许自启动、后台弹出界面、锁屏显示和锁屏通知，省电策略设为无限制。到点自动亮屏，若系统要求验证，解锁后自动打开应用。",14,GRAY);
        button(root,"打开应用设置",v->startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName()))));
        text(root,"若测试只收到通知，可选授予“显示在其他应用上层”权限。它允许覆盖其他应用，本工具不会绘制悬浮窗。",14,GRAY);
        button(root,"查看悬浮窗权限",v->{
            Intent intent=new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName()));
            try{startActivity(intent);}catch(ActivityNotFoundException ex){tip("请在系统设置中查找悬浮窗权限");}
        });
        setContentView(scroll);
    }
    @Override protected void onResume(){
        super.onResume();
        for(String id:ids())if(p.getLong(id+"next",0)==0)Timer.schedule(this,id,false);
        render();p.registerOnSharedPreferenceChangeListener(listener);
    }
    @Override protected void onPause(){p.unregisterOnSharedPreferenceChangeListener(listener);super.onPause();}
    String days(int mask){
        if(mask==127)return "每天";
        if(mask==31)return "周一至周五";
        if(mask==96)return "周末";
        String s="每周";
        for(int i=0;i<7;i++)if((mask&(1<<i))!=0)s+=" "+WEEK.charAt(i);
        return s;
    }
    void render(){
        cards.removeAllViews();
        if(ids().isEmpty())text(cards,"还没有任务，先选择要打开的应用。",16,GREEN).setPadding(0,dp(30),0,dp(30));
        for(String id:ids()){
            String pkg=p.getString(id+"pkg","");
            int[] a=Timer.values(p,id);
            LinearLayout box=group(cards,false);paint(box,-1);
            ((LinearLayout.LayoutParams)box.getLayoutParams()).setMargins(0,dp(10),0,dp(14));
            box.setPadding(dp(14),dp(12),dp(14),dp(10));
            LinearLayout head=group(box,true);
            flex(text(head,label(this,pkg),20,INK));
            Switch sw=new Switch(this);head.addView(sw);sw.setChecked(p.getBoolean(id+"on",false));
            sw.setContentDescription("启用任务");
            sw.setOnCheckedChangeListener((v,on)->{
                p.edit().putBoolean(id+"on",on).apply();Timer.schedule(this,id,false);render();
            });
            text(box,String.format(Locale.CHINA,"%02d 时   %02d–%02d 分   %02d–%02d 秒",a[0],a[1],a[2],a[3],a[4]),17,INK);
            text(box,days(a[5]),14,GRAY);
            long next=p.getLong(id+"next",0);
            text(box,next==0?"已暂停":"下次  "+new SimpleDateFormat("MM月dd日 E HH:mm:ss",Locale.CHINA).format(new Date(next)),16,GREEN);
            LinearLayout row=group(box,true);
            button(row,"编辑",v->edit(id,pkg));
            flex(button(row,"30 秒测试",v->{Timer.test(this,pkg);tip("请现在按电源键熄屏，30 秒后测试亮屏。新测试会替换上一次测试。");}));
            button(row,"删除",v->new AlertDialog.Builder(this).setMessage("删除这条任务？").setNegativeButton("取消",null)
              .setPositiveButton("删除",(dialog,n)->{
                Set<String> set=ids();set.remove(id);
                SharedPreferences.Editor e=p.edit().putStringSet("ids",set);
                for(String key:p.getAll().keySet())if(key.startsWith(id))e.remove(key);
                e.apply();Timer.schedule(this,id,false);
                getSystemService(NotificationManager.class).cancel(id,1);render();
              }).show());
        }
    }
    void choose(String id){
        PackageManager pm=getPackageManager();
        List<ResolveInfo> apps=pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0);
        apps.sort(new ResolveInfo.DisplayNameComparator(pm));
        List<String> names=new ArrayList<>(),pkgs=new ArrayList<>();
        for(ResolveInfo item:apps){
            String pkg=item.activityInfo.packageName;
            if(pkg.equals(getPackageName())||pkgs.contains(pkg))continue;
            names.add(label(this,pkg));pkgs.add(pkg);
        }
        new AlertDialog.Builder(this).setTitle("选择要打开的应用").setItems(names.toArray(new String[0]),(d,n)->edit(id,pkgs.get(n))).show();
    }
    void edit(String existing,String pkg){
        String id=existing==null?UUID.randomUUID().toString():existing;
        int[] a=Timer.values(p,id);
        ScrollView scroll=new ScrollView(this);
        LinearLayout g=group(null,false);scroll.addView(g);g.setPadding(dp(20),0,dp(20),dp(8));
        EditText[] fields=new EditText[5];
        String[] titles={"小时","随机分钟","随机秒数"};
        for(int j=0,k=0;j<3;j++){
            LinearLayout r=group(g,true);
            text(r,titles[j],15,INK).setWidth(dp(80));
            for(int n=0;n<(j==0?1:2);n++,k++){
                if(n==1)text(r," 至 ",14,GRAY);
                EditText f=fields[k]=new EditText(this);f.setSingleLine();f.setInputType(InputType.TYPE_CLASS_NUMBER);
                f.setText(""+a[k]);f.setSelectAllOnFocus(true);f.setGravity(Gravity.CENTER);r.addView(f);flex(f);
            }
        }
        text(g,"小时 0–23，分秒 0–59。两端相同即固定。",13,GRAY);
        text(g,"每周执行日",16,INK);
        ToggleButton[] day=new ToggleButton[7];
        LinearLayout week=group(g,true);
        for(int i=0;i<7;i++){
            ToggleButton b=day[i]=new ToggleButton(this);
            String s=WEEK.substring(i,i+1);b.setTextOn(s);b.setTextOff(s);
            b.setPadding(0,0,0,0);b.setMinWidth(0);b.setMinimumWidth(0);
            b.setOnCheckedChangeListener((v,on)->{paint(v,on?GREEN:BG);v.setTextColor(on?-1:GRAY);});
            b.setChecked(true);b.setChecked((a[5]&(1<<i))!=0);
            week.addView(b);flex(b);((LinearLayout.LayoutParams)b.getLayoutParams()).setMargins(1,0,1,0);
        }
        LinearLayout presets=group(g,true);
        for(int mask:new int[]{31,96,127})flex(button(presets,mask==31?"周一至五":days(mask),v->{
            for(int i=0;i<7;i++)day[i].setChecked((mask&(1<<i))!=0);
        }));
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(label(this,pkg)).setView(scroll)
            .setNegativeButton("取消",null).setNeutralButton("换应用",(d,n)->choose(existing)).setPositiveButton("保存",null).create();
        dialog.show();
        dialog.getButton(-1).setOnClickListener(v->{
            for(int i=0;i<5;i++){
                try{a[i]=Integer.parseInt(fields[i].getText().toString());}catch(NumberFormatException ex){a[i]=-1;}
                if(a[i]<0||a[i]>(i==0?23:59)){fields[i].setError(i==0?"请输入 0–23":"请输入 0–59");return;}
            }
            if(a[1]>a[2]||a[3]>a[4]){tip("起始值不能大于结束值");return;}
            a[5]=0;for(int i=0;i<7;i++)if(day[i].isChecked())a[5]|=1<<i;
            if(a[5]==0){tip("至少选择一天");return;}
            Set<String> set=ids();set.add(id);
            SharedPreferences.Editor e=p.edit().putStringSet("ids",set).putString(id+"pkg",pkg).putBoolean(id+"on",p.getBoolean(id+"on",true));
            for(int i=0;i<6;i++)e.putInt(id+"v"+i,a[i]);
            e.apply();Timer.schedule(this,id,true);dialog.dismiss();render();
        });
    }
}
