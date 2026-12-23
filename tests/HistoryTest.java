package dev.reelmeter;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import static dev.reelmeter.History.Metric.*;

public class HistoryTest {
    static final Map<String,Object> prefs = new HashMap<>();

    static void day(String date, long count, long time, long sessions, long longest) {
        prefs.put(date+"views",count);
        prefs.put(date+"time",time);
        prefs.put(date+"sessions",sessions);
        prefs.put(date+"longest",longest);
    }

    public static void main(String[] args) {
        History empty = new History(prefs);
        assert empty.all.days == 0 && empty.all.perReel() == 0;
        assert empty.peak(VIEWS) == null && empty.first() == null;
        assert empty.csv().lines().count() == 1;
        prefs.put("show_TODAY",false);
        prefs.put("paused",true);
        prefs.put("unrelated","private");
        day("2025-02-29",100,1000,30,900);
        day("2025-01-06",4,9000,1,9000);
        day("2024-12-30",2,12000,2,7000);
        day("2024-02-29",4,8000,3,4000);
        day("2025-01-04",0,0,0,0);
        History h = new History(prefs);
        LocalDate today = LocalDate.of(2025,1,6);
        assert h.first().equals(LocalDate.of(2024,2,29));
        assert h.all.views == 10 && h.all.days == 3 && h.all.time == 29000;
        assert h.all.sessions == 6 && h.all.longest == 9000;
        assert h.all.perReel() == 2900 && h.all.perSession() == 4833;
        assert h.day(today.minusDays(1)).days == 0;
        assert h.between(today.minusDays(6),today).views == 4;
        assert h.between(today.minusDays(7),today).views == 6;
        assert h.weekdays()[0].views == 6 && h.weekdays()[3].views == 4;
        assert h.peak(VIEWS).equals(today) && h.peak(TIME).equals(today.minusWeeks(1));
        assert h.peak(SESSIONS).equals(h.first());
        String[] csv = h.csv().split("\r\n");
        assert csv.length == 4;
        assert csv[1].equals("2024-02-29,4,8000,3,4000,2000,2666");
        assert csv[3].equals("2025-01-06,4,9000,1,9000,2250,9000");
        for (int i=0; i<7; i++) {
            LocalDate anchor = today.plusDays(i);
            LocalDate start = History.pageStart(anchor,0);
            assert start.getDayOfWeek() == DayOfWeek.MONDAY;
            assert start.plusWeeks(12).equals(today);
            assert History.pageStart(anchor,1).plusDays(91).equals(start);
        }
        assert History.intensity(0,0) == 0;
        assert History.intensity(0,20) == 0;
        assert History.intensity(1,20) == 1;
        assert History.intensity(6,20) == 2;
        assert History.intensity(12,20) == 3;
        assert History.intensity(20,20) == 4;
        System.out.println("History, heatmap and export tests passed");
    }
}
