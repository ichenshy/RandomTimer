package cn.local.weeklytimer;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.HashMap;

public class Wake extends Activity {
    private static final HashMap<String,Long> seen=new HashMap<>();
    private final Handler handler=new Handler(Looper.getMainLooper());
    private String pkg,id;
    private boolean requested,done;

    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        Intent intent=getIntent();
        id=intent.getStringExtra("id");
        pkg=intent.getStringExtra("pkg");
        long issued=intent.getLongExtra("issued",-1);
        long age=SystemClock.elapsedRealtime()-issued;
        if(id==null || pkg==null || issued<0 || age<0 || age>60000 ||
                (state==null && Long.valueOf(issued).equals(seen.get(id))) ||
                !pkg.equals(Timer.prefs(this).getString(id+"pkg",null))){
            finish();return;
        }
        seen.put(id,issued);
        setShowWhenLocked(true);
        setTurnScreenOn(true);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        LinearLayout panel=new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER);
        panel.setBackgroundColor(0xff102f32);
        TextView title=new TextView(this);
        title.setText("定时时间已到");
        title.setTextSize(28);title.setTextColor(0xffffffff);
        panel.addView(title);
        TextView hint=new TextView(this);
        hint.setText("如需验证，请解锁以打开应用");
        hint.setTextColor(0xffb8e8de);hint.setTextSize(16);
        hint.setPadding(0,36,0,60);
        panel.addView(hint);
        Button cancel=new Button(this);
        cancel.setText("取消本次启动");
        cancel.setOnClickListener(v->stopWake());
        panel.addView(cancel);
        setContentView(panel);
        handler.postDelayed(this::stopWake,45000);
    }
    @Override public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);
        if(!focused || requested || done || isFinishing())return;
        requested=true;
        KeyguardManager keyguard=getSystemService(KeyguardManager.class);
        if(!keyguard.isKeyguardLocked()){openTarget();return;}
        keyguard.requestDismissKeyguard(this,new KeyguardManager.KeyguardDismissCallback(){
            @Override public void onDismissSucceeded(){openTarget();}
            @Override public void onDismissCancelled(){stopWake();}
            @Override public void onDismissError(){
                if(!keyguard.isKeyguardLocked())openTarget();
                else stopWake();
            }
        });
    }
    private void openTarget(){
        if(done || isFinishing() || isDestroyed())return;
        Intent launch=getPackageManager().getLaunchIntentForPackage(pkg);
        if(launch!=null){
            try{
                startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                getSystemService(NotificationManager.class).cancel(id,1);
            }catch(ActivityNotFoundException|SecurityException ignored){}
        }
        stopWake();
    }
    private void stopWake(){
        done=true;
        handler.removeCallbacksAndMessages(null);
        finish();
    }
    @Override protected void onDestroy(){
        done=true;
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
