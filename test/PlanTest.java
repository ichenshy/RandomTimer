package cn.local.weeklytimer;
import java.time.*;
import java.util.Random;
class PlanTest {
    static ZoneId zone=ZoneId.of("Asia/Shanghai");
    static long at(String s){return LocalDateTime.parse(s).atZone(zone).toInstant().toEpochMilli();}
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        Random r=new Random(33);
        int[] v={8,30,45,10,20,21};
        for(int i=0;i<1000;i++){
            long t=Plan.next(v,at("2026-12-25T08:32:13"),"",zone,r);
            ZonedDateTime z=Instant.ofEpochMilli(t).atZone(zone);
            check(t>at("2026-12-25T08:32:13")&&t<=at("2026-12-25T08:45:20"));
            check(z.getSecond()>=10&&z.getSecond()<=20);
        }
        check(Plan.next(v,at("2026-12-25T08:45:19"),"",zone,r)==at("2026-12-25T08:45:20"));
        int[] fixed={8,0,0,0,0,1};
        check(Plan.next(fixed,at("2026-12-28T08:00:00"),"",zone,r)==at("2027-01-04T08:00:00"));
        check(Plan.next(fixed,at("2026-12-28T07:00:00"),"2026-12-28",zone,r)==at("2027-01-04T08:00:00"));
        for(int mask=1;mask<=127;mask++){
            fixed[5]=mask;
            long t=Plan.next(fixed,at("2026-12-27T23:59:59"),"",zone,r);
            check(t==at("2026-12-28T08:00:00")+86400000L*Integer.numberOfTrailingZeros(mask));
        }
        System.out.println("Plan tests passed");
    }
}
