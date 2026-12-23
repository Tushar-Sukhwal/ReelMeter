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

    static void at(long ms) { c.observe(day,ms,-1,0); }
    static void swipe(long ms, int page) { c.observe(day,ms,page,0); }

    public static void main(String[] args) {
        at(0);
        assert views == 1 && time == 0 && sessions == 1;
        swipe(40,1);
        swipe(80,2);
        swipe(80,3);
        swipe(90,3);
        assert views == 4 && time == 90;
        swipe(130,2);
        swipe(160,1);
        swipe(170,0);
        swipe(200,1);
        swipe(250,2);
        swipe(290,3);
        at(1100);
        assert views == 4 && time == 1100 && sessions == 1;
        swipe(1150,4);
        at(1400);
        assert views == 5 && time == 1400 && longest == 1400;

        c.stop(); // a new viewer session can start at a nonzero index
        swipe(1500,72);
        swipe(1540,72);
        swipe(1560,73);
        swipe(1700,72);
        assert views == 7 && sessions == 2 && time == 1600;
        at(100000);
        assert views == 8 && sessions == 3 && time == 1600;
        c.observe(day,100200,-1,100);
        c.observe(day,100215,-1,50); // same unnumbered burst
        c.observe(day,100450,-1,-140); // back
        c.observe(day,100700,-1,150); // forward to same page
        assert views == 9 && time == 2300;
        swipe(100735,1); // selected event following the delta
        swipe(100790,2); // distinct index must count even in a burst
        assert views == 10 && sessions == 3 && longest == 1400;
        day = day.plusDays(1);
        swipe(101500,2);
        at(102500);
        assert views == 11 && sessions == 4 && time == 3390;

        // Reject horizontal and ambiguous nested lists, including a full-screen carousel.
        assert !Swipe.accepted("carousel_view_pager",false,true,true,false,0,0);
        assert !Swipe.accepted("",false,true,false,false,300,0);
        assert !Swipe.accepted("",false,true,false,false,0,0);
        assert !Swipe.accepted("",false,true,false,true,0,0);
        assert !Swipe.accepted("clips_viewer_pager",true,true,false,false,-350,14);
        assert !Swipe.accepted("",false,false,true,false,0,55);
        assert Swipe.accepted("clips_viewer_pager",true,true,false,false,0,0);
        assert Swipe.accepted("",false,true,true,false,0,0);
        assert Swipe.accepted("",false,true,false,false,4,-300);
        System.out.println("Fast swipe, revisit, carousel and session tests passed");
    }
}
