package cn.local.weeklytimer;
import java.time.*;
import java.util.Random;

final class Plan {
    // Monday is bit zero. Sample uniformly from remaining valid local times.
    static long next(int[] v, long now, String lastDay, ZoneId zone, Random random) {
        LocalDate today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate();
        for (int offset=0; offset<=14; offset++) {
            LocalDate date=today.plusDays(offset);
            if ((v[5] & (1 << (date.getDayOfWeek().getValue()-1)))==0
                    || date.toString().equals(lastDay)) continue;
            long chosen=0;
            int count=0;
            for(int m=v[1];m<=v[2];m++) for(int s=v[3];s<=v[4];s++) {
                LocalDateTime local=date.atTime(v[0],m,s);
                ZonedDateTime time=local.atZone(zone);
                if(!time.toLocalDateTime().equals(local)) continue;
                long t=time.toInstant().toEpochMilli();
                if(t>now && random.nextInt(++count)==0) chosen=t;
            }
            if(count>0) return chosen;
        }
        throw new IllegalArgumentException("请选择执行日期和有效时间");
    }
}
