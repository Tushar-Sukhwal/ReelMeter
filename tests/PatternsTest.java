package dev.reelmeter;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

public class PatternsTest {
    public static void main(String[] args) {
        LocalDate d = LocalDate.of(2026,12,31);
        Map<String,Object> prefs = new HashMap<>();
        prefs.put(d+"views",9L);
        prefs.put(d+"time",60000L);
        History legacy = new History(prefs);
        assert legacy.patterns(d,d).empty();
        assert Patterns.annualMillis(legacy,d)==-1;
        assert Patterns.annualMillis(legacy,d.plusDays(2))==365*30000L;
        Patterns all = new Patterns();
        Batch batch = new Batch(new Counter.Sink() {
            public void add(LocalDate day,long ms,int views,int sessions,long duration) {}
            public void save(LocalDate day,long ms,int views,int sessions,long duration,Patterns p) {
                all.add(p);
            }
        });
        Counter c = new Counter(batch);
        c.observe(d,0,0,0,3599500);
        c.observe(d,800,1,0,3600300);
        c.observe(d,1800,-1,0,3601300);
        batch.flush();
        c.observe(d,3800,0,0,3603300);
        c.stop();
        batch.flush();
        assert all.time(0)==500 && all.time(1)==3300;
        assert all.views(0)==1 && all.views(1)==1;
        assert all.swipes()==2 && all.quick()==1 && all.average()==1900;
        prefs.put(d+Patterns.KEY,all.encode());
        History h = new History(prefs);
        assert h.patterns(d,d).encode().equals(all.encode());
        assert h.patterns(d.plusDays(1),d.plusDays(3)).empty();
        System.out.println("Hourly totals, swipe timing and legacy history passed");
    }
}
