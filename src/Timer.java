package cn.local.weeklytimer;
import android.app.*;
import android.content.*;
import android.os.PowerManager;
import java.time.*;
import java.util.Random;

public class Timer extends BroadcastReceiver {
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("weekly",0);}
    static int[] values(SharedPreferences p,String id){
        int[] v={8,30,45,0,59,31};
        for(int i=0;i<6;i++)v[i]=p.getInt(id+"v"+i,v[i]);
        return v;
    }
    static PendingIntent alarm(Context c,String id,long t){
        Intent i=new Intent(c,Timer.class).setAction("run."+id).putExtra("at",t);
        return PendingIntent.getBroadcast(c,0,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    static void schedule(Context c,String id,boolean reset){
        SharedPreferences p=prefs(c);
        AlarmManager am=c.getSystemService(AlarmManager.class);
        if(!p.getBoolean(id+"on",false)){
            am.cancel(alarm(c,id,0));
            p.edit().remove(id+"next").apply();
            return;
        }
        long now=System.currentTimeMillis(),t=p.getLong(id+"next",0);
        if(reset || t<=now){
            t=Plan.next(values(p,id),now,p.getString(id+"last",""),ZoneId.systemDefault(),new Random());
            p.edit().putLong(id+"next",t).apply();
        }
        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,t,alarm(c,id,t));
    }
    static void test(Context c,String pkg){
        long t=System.currentTimeMillis()+30000;
        prefs(c).edit().putString("testpkg",pkg).putLong("testnext",t).apply();
        c.getSystemService(AlarmManager.class).setExactAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,t,alarm(c,"test",t));
    }
    @Override public void onReceive(Context c,Intent i){
        SharedPreferences p=prefs(c);
        String action=i.getAction();
        if(action==null)return;
        if(!action.startsWith("run.")){
            for(String id:p.getStringSet("ids",java.util.Collections.emptySet()))
                schedule(c,id,Intent.ACTION_TIMEZONE_CHANGED.equals(action)||Intent.ACTION_TIME_CHANGED.equals(action));
            return;
        }
        String id=action.substring(4);
        long t=i.getLongExtra("at",0);
        if(t==0 || t!=p.getLong(id+"next",0))return;
        String pkg=p.getString(id+"pkg","");
        if(id.equals("test"))p.edit().remove("testnext").apply();
        else {
            if(!p.getBoolean(id+"on",false))return;
            p.edit().putString(id+"last",Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).toLocalDate().toString()).apply();
            schedule(c,id,true);
        }
        Intent launch=c.getPackageManager().getLaunchIntentForPackage(pkg);
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("timer","到点提醒",NotificationManager.IMPORTANCE_DEFAULT));
        boolean wake=!c.getSystemService(PowerManager.class).isInteractive()
            || c.getSystemService(KeyguardManager.class).isKeyguardLocked();
        NotificationChannel channel=new NotificationChannel("wake","锁屏定时提醒",NotificationManager.IMPORTANCE_HIGH);
        channel.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
        nm.createNotificationChannel(channel);
        Notification.Builder b=new Notification.Builder(c,wake?"wake":"timer").setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(id.equals("test")?"后台启动测试":"定时时间已到").setAutoCancel(true);
        if(launch==null)b.setContentText("找不到目标应用，请重新选择");
        else {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            b.setContentText("点击打开 "+Home.label(c,pkg)).setContentIntent(
                PendingIntent.getActivity(c,id.hashCode(),launch,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT));
            if(wake){
                Intent screen=new Intent(c,Wake.class).setAction("wake."+id)
                    .putExtra("pkg",pkg).putExtra("id",id)
                    .putExtra("issued",android.os.SystemClock.elapsedRealtime())
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                PendingIntent full=PendingIntent.getActivity(c,0,screen,
                    PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
                b.setCategory(Notification.CATEGORY_ALARM).setVisibility(Notification.VISIBILITY_PRIVATE)
                    .setFullScreenIntent(full,true);
                nm.notify(id,1,b.build());
                // A locked but interactive device may only display a heads-up notification.
                // Wake deduplicates direct and system launches of this event.
                try{c.startActivity(screen);}catch(SecurityException ignored){}
                return;
            }
            try{c.startActivity(launch);}catch(ActivityNotFoundException|SecurityException ignored){}
        }
        nm.notify(id,1,b.build());
    }
}
