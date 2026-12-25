package cn.local.weeklytimer;
import java.time.*;
import java.util.Random;
class PlanTest {
    static ZoneId zone=ZoneId.of("Asia/Shanghai");
    static long at(String s){return LocalDateTime.parse(s).atZone(zone).toInstant().toEpochMilli();}
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static long next(int[] v,long now,String last,ZoneId zone,Random r){
        Plan p=new Plan(v,now,zone,r);
        if(!last.isEmpty())p.last=LocalDate.parse(last).toEpochDay();
        check(p.apply(Plan.ENABLE,0,true,false)==Plan.SCHEDULE);
        return p.due;
    }
    public static void main(String[] args){
        Random r=new Random(33);
        int[] v={8,30,45,10,20,21};
        for(int i=0;i<1000;i++){
            long t=next(v,at("2026-12-25T08:32:13"),"",zone,r);
            ZonedDateTime z=Instant.ofEpochMilli(t).atZone(zone);
            check(t>at("2026-12-25T08:32:13")&&t<=at("2026-12-25T08:45:20"));
            check(z.getSecond()>=10&&z.getSecond()<=20);
        }
        check(next(v,at("2026-12-25T08:45:19"),"",zone,r)==at("2026-12-25T08:45:20"));
        int[] fixed={8,0,0,0,0,1};
        check(next(fixed,at("2026-12-28T08:00:00"),"",zone,r)==at("2027-01-04T08:00:00"));
        check(next(fixed,at("2026-12-28T07:00:00"),"2026-12-28",zone,r)==at("2027-01-04T08:00:00"));
        for(int mask=1;mask<=127;mask++){
            fixed[5]=mask;
            long t=next(fixed,at("2026-12-27T23:59:59"),"",zone,r);
            check(t==at("2026-12-28T08:00:00")+86400000L*Integer.numberOfTrailingZeros(mask));
        }
        check(Plan.validate(v)==null);
        check(Plan.validate(new int[6]).equals("至少选择一天"));
        check(Plan.wakeTimeout()==45000 && Plan.acceptWake(1,2,-1,false,true));
        Plan p=new Plan(v,at("2026-12-25T08:32:13"),zone,r);
        check(p.apply(Plan.TEST,0,true,false)==Plan.SCHEDULE && p.due==p.now+30000);
        check(p.apply(Plan.TEST_FIRE,p.due,true,true)==Plan.WAKE && p.due==0);
        check(p.apply(Plan.TEST,0,true,false)==Plan.SCHEDULE);
        check(p.apply(Plan.TEST_FIRE,p.due,true,false)==Plan.OPEN);
        check(p.apply(Plan.ENABLE,0,true,false)==Plan.SCHEDULE);
        long due=p.due;
        check(p.apply(Plan.FIRE,due,false,false)==Plan.WAKE && p.due>due);
        check(p.apply(Plan.FIRE,due,false,false)==Plan.IGNORE);
        check(p.apply(Plan.PAUSE,0,true,false)==Plan.CANCEL && !p.enabled);
        check(p.apply(Plan.DELETE,0,true,false)==Plan.REMOVE);
        zone=ZoneId.of("America/New_York");
        check(next(new int[]{2,30,30,0,0,64},at("2026-03-08T00:00:00"),"",zone,r)
                ==at("2026-03-15T02:30:00"));
        check(next(new int[]{1,30,30,0,0,64},at("2026-11-01T00:00:00"),"",zone,r)
                ==at("2026-11-01T01:30:00"));
        System.out.println("Plan tests passed");
    }
}
