package dev.reelmeter;

import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.time.LocalDate;
import java.util.Locale;

import static dev.reelmeter.Screen.*;

final class Insights {
    private final Screen ui;
    private final LocalDate fromDate;
    private final History history;
    private final LocalDate today;

    Insights(MainActivity ui) { this(ui,null,ui.today); }

    Insights(Screen ui, LocalDate from, LocalDate to) {
        fromDate = from;
        this.ui = ui;
        history = ui.history;
        today = to;
    }

    private Patterns range(LinearLayout panel, String key, Runnable redraw) {
        if (fromDate != null) {
            ui.space(panel,12);
            return history.patterns(fromDate,today);
        }
        int selected = ui.preference(key,4);
        Charts.tabs(ui,panel,new String[]{"Today","7 days","30 days","All time"},selected,i -> {
            ui.stats.prefs.edit().putInt(key,i).apply();
            panel.removeAllViews();
            redraw.run();
        });
        LocalDate from = selected == 3 && history.first()!=null ? history.first()
                : today.minusDays(new int[]{0,6,29,0}[selected]);
        return history.patterns(from.isAfter(today) ? today : from,today);
    }

    private String hour(int index) { return String.format(Locale.getDefault(),"%02d:00",index); }

    private String hourText(Patterns p, int i) {
        return hour(i)+"  ·  "+ui.number(p.views(i))+(p.views(i)==1 ? " view  ·  " : " views  ·  ")+ui.duration(p.time(i));
    }

    void hours(LinearLayout panel) {
        ui.title(panel,"Hourly activity");
        Patterns p = range(panel,"hourRange",() -> hours(panel));
        if (p.empty()) {
            ui.label(panel,"Hourly data starts with v1.4. Watch short videos to fill this chart.",14,MUTED,false);
            return;
        }
        ui.label(panel,"Darker hours mean more screen time. Tap an hour for details.",14,MUTED,false);
        ui.space(panel,10);
        int peak = 0;
        for (int i=1;i<24;i++) if (p.time(i)>p.time(peak)) peak=i;
        int[] colors = {0xffe9eeeb,0xffbcebb9,0xff69cc8c,0xff147955,0xff004735};
        TextView detail = new TextView(ui);
        for (int i=0;i<4;i++) {
            LinearLayout row = ui.box(panel,true,0,0);
            for (int j=0;j<6;j++) {
                int index = i*6+j;
                int shade = History.intensity(p.time(index),p.time(peak));
                TextView cell = ui.label(row,String.format(Locale.getDefault(),"%02d",index),14,WHITE,true);
                cell.setTextColor(shade < 3 ? INK : WHITE);
                cell.setContentDescription(hourText(p,index));
                LinearLayout.LayoutParams lp = flex();
                lp.height = ui.dp(42);
                int g = ui.dp(2);
                lp.setMargins(g,g,g,g);
                cell.setLayoutParams(lp);
                cell.setGravity(Gravity.CENTER);
                ui.action(cell,colors[shade],9,() -> detail.setText(hourText(p,index)));
            }
        }
        panel.addView(detail);
        detail.setPadding(0,ui.dp(10),0,0);
        detail.setTextSize(15);
        detail.setTextColor(ui.foreground(GREEN));
        detail.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        detail.setText(hourText(p,peak));
    }

    void swipes(LinearLayout panel) {
        ui.title(panel,"Swipe habits");
        Patterns p = range(panel,"swipeRange",() -> swipes(panel));
        if (p.swipes()==0) {
            ui.label(panel,"No page changes recorded for this period. Swipe data starts with v1.4.",14,MUTED,false);
            return;
        }
        int percent = Math.round(100f*p.quick()/p.swipes());
        ui.label(panel,percent+"% quick skips",24,GREEN,true);
        ui.label(panel,"Under 3 seconds before switching videos",14,MUTED,false);
        ui.space(panel,12);
        LinearLayout track = ui.box(panel,true,0,0);
        track.setWeightSum(100);
        track.setBackground(ui.shape(0xffbcebb9,7));
        View bar = new View(ui);
        bar.setBackground(ui.shape(GREEN,7));
        track.addView(bar,new LinearLayout.LayoutParams(0,ui.dp(14),percent));
        ui.space(panel,12);
        LinearLayout row = ui.box(panel,true,0,0);
        ui.metric(row,"Quick skips",ui.number(p.quick()));
        ui.metric(row,"3 seconds or more",ui.number(p.swipes()-p.quick()));
        ui.space(panel,12);
        ui.label(panel,String.format(Locale.getDefault(),"%.1fs on average before a swipe",
                p.average()/1000.0),15,INK,true);
        ui.label(panel,"Includes revisits. Excludes the last video on exit.",13,MUTED,false);
    }

    private void compare(LinearLayout panel, String name, long current, long previous, boolean duration) {
        ui.space(panel,12);
        LinearLayout row = ui.box(panel,true,0,0);
        ui.label(row,name,15,INK,true).setLayoutParams(flex());
        String change = previous == 0 ? (current==0 ? "No activity" : "No baseline")
                : String.format(Locale.getDefault(),"%+.0f%%",100.0*(current-previous)/previous);
        ui.label(row,change,15,GREEN,true);
        String now = duration ? ui.duration(current) : ui.number(current);
        String before = duration ? ui.duration(previous) : ui.number(previous);
        ui.label(panel,now+" now  ·  "+before+" previously",14,MUTED,false);
    }

    void comparison(LinearLayout panel) {
        ui.title(panel,"Week over week");
        ui.label(panel,"Last 7 days through today vs. the previous 7 days",14,MUTED,false);
        History.Totals now = history.between(today.minusDays(6),today);
        History.Totals before = history.between(today.minusDays(13),today.minusDays(7));
        compare(panel,"Views",now.views,before.views,false);
        compare(panel,"Screen time",now.time,before.time,true);
        compare(panel,"Sessions",now.sessions,before.sessions,false);
    }

    void outlook(LinearLayout panel) {
        ui.title(panel,"At your current pace");
        long annual = Patterns.annualMillis(history,today);
        if (annual < 0) {
            ui.label(panel,"The yearly estimate needs a completed day of history.",14,MUTED,false);
        } else {
            ui.label(panel,ui.duration(annual)+" per year",23,GREEN,true);
            ui.label(panel,"Based on up to 30 calendar days from your first recorded day, excluding today. Days without data count as zero.",14,MUTED,false);
        }
        ui.space(panel,12);
        ui.label(panel,"Longest session across all days",14,MUTED,false);
        ui.label(panel,ui.duration(history.all.longest),20,INK,true);
    }
}
