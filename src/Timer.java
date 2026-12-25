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
        dispatch(c,id,reset?Plan.EDIT:Plan.RESTORE,0);
    }
    static void test(Context c,String pkg){
        prefs(c).edit().putString("testpkg",pkg).apply();
        dispatch(c,"test",Plan.TEST,0);
    }
    static void dispatch(Context c,String id,int event,long at){
        SharedPreferences p=prefs(c);
        Plan plan=new Plan(values(p,id),System.currentTimeMillis(),ZoneId.systemDefault(),new Random());
        plan.due=p.getLong(id+"next",0);
        plan.enabled=p.getBoolean(id+"on",false);
        String last=p.getString(id+"last","");
        if(!last.isEmpty())plan.last=LocalDate.parse(last).toEpochDay();
        int effect=plan.apply(event,at,c.getSystemService(PowerManager.class).isInteractive(),
            c.getSystemService(KeyguardManager.class).isKeyguardLocked());
        if(effect==Plan.IGNORE)return;

        AlarmManager am=c.getSystemService(AlarmManager.class);
        SharedPreferences.Editor edit=p.edit();
        if(effect==Plan.REMOVE){
            java.util.Set<String> ids=new java.util.TreeSet<>(p.getStringSet("ids",java.util.Collections.emptySet()));
            ids.remove(id);
            edit.putStringSet("ids",ids);
            for(String key:p.getAll().keySet())if(key.startsWith(id))edit.remove(key);
            edit.apply();
            am.cancel(alarm(c,id,0));
            c.getSystemService(NotificationManager.class).cancel(id,1);
            return;
        }
        if(!id.equals("test"))edit.putBoolean(id+"on",plan.enabled);
        if(plan.last!=Long.MIN_VALUE)edit.putString(id+"last",LocalDate.ofEpochDay(plan.last).toString());
        if(plan.due>0)edit.putLong(id+"next",plan.due);
        else edit.remove(id+"next");
        edit.apply();
        if(plan.due>0)am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,plan.due,alarm(c,id,plan.due));
        else am.cancel(alarm(c,id,0));
        if(effect==Plan.OPEN || effect==Plan.WAKE)deliver(c,id,p.getString(id+"pkg",""),effect==Plan.WAKE);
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
        dispatch(c,id,id.equals("test")?Plan.TEST_FIRE:Plan.FIRE,i.getLongExtra("at",0));
    }
    private static void deliver(Context c,String id,String pkg,boolean wake){
        Intent launch=c.getPackageManager().getLaunchIntentForPackage(pkg);
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("timer","到点提醒",NotificationManager.IMPORTANCE_DEFAULT));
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
