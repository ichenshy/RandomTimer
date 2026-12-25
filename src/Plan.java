package cn.local.weeklytimer;

import java.time.*;
import java.util.Random;

/** A task snapshot passed to Rust. java.time supplies Android's timezone rules. */
final class Plan {
    static { System.loadLibrary("randomtimer"); }

    static final int RESTORE=0, EDIT=1, ENABLE=2, PAUSE=3, FIRE=4, TEST=5, TEST_FIRE=6, DELETE=7;
    static final int IGNORE=0, SCHEDULE=1, CANCEL=2, OPEN=3, WAKE=4, REMOVE=5;
    final int[] values;
    final long now;
    final ZoneId zone;
    final Random random;
    boolean enabled;
    long due;
    long last=Long.MIN_VALUE;

    Plan(int[] values,long now,ZoneId zone,Random random){
        this.values=values;
        this.now=now;
        this.zone=zone;
        this.random=random;
    }

    native int apply(int action,long at,boolean interactive,boolean locked);
    static native String validate(int[] values);
    static native boolean acceptWake(long issued,long now,long previous,boolean recreated,boolean sameTarget);
    static native long wakeTimeout();

    private long day(long ms){return Instant.ofEpochMilli(ms).atZone(zone).toLocalDate().toEpochDay();}
    private int pick(int bound){return random.nextInt(bound);}

    private long[] hour(long date,int hour){
        LocalDateTime start=LocalDate.ofEpochDay(date).atTime(hour,0);
        ZonedDateTime first=start.atZone(zone);
        ZonedDateTime end=start.plusHours(1).atZone(zone);
        if(first.toLocalDateTime().equals(start) && first.getOffset().equals(end.getOffset())){
            return new long[]{first.toInstant().toEpochMilli()};
        }
        // DST gap or overlap. Match the original earlier offset for ambiguous times.
        long[] table=new long[3600];
        for(int i=0;i<table.length;i++){
            LocalDateTime local=start.plusSeconds(i);
            ZonedDateTime time=local.atZone(zone);
            table[i]=time.toLocalDateTime().equals(local)?time.toInstant().toEpochMilli():Long.MIN_VALUE;
        }
        return table;
    }
}
