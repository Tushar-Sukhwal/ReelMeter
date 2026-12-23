package dev.reelmeter;

import android.app.TimePickerDialog;
import android.widget.LinearLayout;
import java.time.LocalDate;
import java.util.Locale;

public final class WellbeingActivity extends Screen {
    int streak() {
        int n=0;
        for (LocalDate date=today.minusDays(1); date!=null; date=date.minusDays(1)) {
            if (!new Goals(stats.prefs,date).met(history.day(date))) break;
            n++;
        }
        return n;
    }

    @Override void render() {
        LinearLayout header=box(page,true,0,0);
        icon(header,R.drawable.back,"Back",this::finish);
        label(header,"Focus & wellbeing",22,INK,true);
        LinearLayout hero=box(page,false,INK,18);
        label(hero,"Daily goal streak",16,MINT,true);
        int run=streak();
        label(hero,run+(run==1 ? " day" : " days"),32,LIME,true);
        label(hero,"Consecutive recorded days through yesterday within your current limits.",14,WHITE,false);
        LinearLayout targets=card();
        title(targets,"Daily limits");
        limit(targets,"Views",Goals.COUNT,99999);
        limit(targets,"Minutes",Goals.MINUTES,1440);
        History.Totals recent=history.between(today.minusDays(14),today.minusDays(1));
        if (recent.days>0 && recent.time>0) {
            int target=Math.max(1,(int)Math.round(.9*recent.time/recent.days/60000));
            label(targets,"Suggested daily time is 10% below your average on active days in the past two weeks, rounded to minutes.",14,MUTED,false);
            button(targets,"Use "+target+" min per day",MINT,GREEN,() -> {
                stats.prefs.edit().putInt(Goals.MINUTES,target).apply();
                refresh();
            });
        }
        toggle(targets,"Separate weekend limits","weekend",false);
        limit(targets,"Weekend views","weekCount",99999);
        limit(targets,"Weekend minutes","weekMinutes",1440);
        label(targets,"When enabled, these replace the daily limits on Saturday and Sunday. Off means unlimited.",14,MUTED,false);
        LinearLayout focus=card();
        title(focus,"Focus hours");
        toggle(focus,"Remind me during focus hours","focus",false);
        clock(focus,"From","focusFrom",1320);
        clock(focus,"Until","focusTo",420);
        label(focus,"Local time. Matching times disable the window. Reminders are always dismissible.",14,MUTED,false);
        LinearLayout session=card();
        title(session,"Session reminders");
        toggle(session,"Ask how long I plan to watch","intentional",false);
        toggle(session,"Full-screen reminders","prompt",false);
        limit(session,"Break every (min)",Goals.BREAK,1440);
        limit(session,"Cooldown (min)","cooldown",120);
        label(session,"Choose a timer when you open the viewer. During a cooldown, returning after a daily limit shows a reminder with the remaining time. You can always continue.",14,MUTED,false);
    }

    private void clock(LinearLayout panel,String title,String key,int fallback) {
        int minutes=stats.prefs.getInt(key,fallback);
        option(panel,title,String.format(Locale.getDefault(),"%02d:%02d",minutes/60,minutes%60),() ->
                new TimePickerDialog(this,(v,h,m) -> {
                    stats.prefs.edit().putInt(key,h*60+m).apply();
                    refresh();
                },minutes/60,minutes%60,true).show());
    }
}
