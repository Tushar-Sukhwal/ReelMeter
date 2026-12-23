package dev.reelmeter;

import java.time.LocalDate;

public class CounterTest {
    static long time, views, sessions, longest;
    static LocalDate day = LocalDate.of(2026,1,1);
    static Counter c = new Counter((date,ms,v,s,streak) -> {
        assert date.equals(day);
        time += ms;
        views += v;
        sessions += s;
        longest = Math.max(longest, streak);
    });

    static void at(long ms) { c.observe(day,ms,-1,false); }
    static void swipe(long ms, int page) { c.observe(day,ms,page,true); }

    public static void main(String[] args) {
        at(0);
        swipe(400,1);
        at(1399);
        assert views == 0 && time == 0;
        at(1400);
        assert views == 1 && time == 1000;
        swipe(1900,1);
        swipe(2100,2);
        swipe(2300,2);
        at(3100);
        assert views == 2 && time == 2700 && sessions == 1;
        c.stop(); // lock, app switch, or pause
        at(3200);
        at(4200);
        assert views == 3 && time == 3700 && sessions == 2;
        at(100000);
        assert time == 3700;
        swipe(100200,-1);
        swipe(100400,-1);
        at(101200);
        assert views == 4 && sessions == 3 && longest == 2700;
        day = day.plusDays(1);
        at(101500);
        at(102500);
        assert views == 5 && sessions == 4 && time == 5700;
        System.out.println("Counter tests passed");
    }
}
