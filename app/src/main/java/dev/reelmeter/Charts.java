package dev.reelmeter;

import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.function.IntConsumer;

import dev.reelmeter.History.Metric;
import dev.reelmeter.History.Totals;
import static dev.reelmeter.Screen.*;

final class Charts {
    private static final int[] HEAT = {0xffe9eeeb,0xffbcebb9,0xff69cc8c,0xff259967,0xff00543f};
    private static final String[] METRICS = {"Reels","Time","Sessions"};
    private final MainActivity ui;
    private final History history;
    private final LocalDate today;

    Charts(MainActivity ui) {
        this.ui = ui;
        history = ui.history;
        today = ui.today;
    }

    static void tabs(Screen ui, LinearLayout panel, String[] items, int active, IntConsumer select) {
        ui.space(panel,10);
        LinearLayout row = ui.box(panel,true,SOFT,3);
        row.setBaselineAligned(false);
        for (int i=0; i<items.length; i++) {
            int index = i;
            boolean on = i == active;
            TextView tab = ui.label(row,items[i],14,on ? WHITE : MUTED,true);
            tab.setGravity(Gravity.CENTER);
            tab.setMinHeight(ui.dp(40));
            tab.setLayoutParams(flex());
            tab.setSelected(on);
            ui.action(tab,on ? GREEN : 0,18,() -> {
                if (!on) select.accept(index);
            });
        }
        ui.space(panel,12);
    }

    private int choose(LinearLayout panel, String[] items, String key, Runnable redraw) {
        int selected = ui.preference(key,items.length);
        tabs(ui,panel,items,selected,index -> {
            ui.stats.prefs.edit().putInt(key,index).apply();
            panel.removeAllViews();
            redraw.run();
        });
        return selected;
    }

    private Metric metric(LinearLayout panel, String key, Runnable redraw) {
        return Metric.values()[choose(panel,METRICS,key,redraw)];
    }

    private String value(Metric metric, long n) {
        return metric == Metric.TIME ? ui.duration(n) : ui.number(n);
    }

    private String summary(Totals t) {
        return ui.number(t.views) + (t.views == 1 ? " Reel" : " Reels") + "  ·  "
                + ui.duration(t.time) + "  ·  " + ui.number(t.sessions)
                + (t.sessions == 1 ? " session" : " sessions");
    }

    void calendar(LinearLayout panel, int page) {
        ui.calendarPage(page);
        LocalDate start = History.pageStart(today,page);
        LocalDate end = page == 0 ? today : start.plusDays(90);
        LinearLayout nav = ui.box(panel,true,0,0);
        ui.label(nav,"Activity",19,INK,true).setLayoutParams(flex());
        ui.icon(nav,R.drawable.prev,"Earlier weeks",() -> {
            panel.removeAllViews();
            calendar(panel,page+1);
        });
        enableLast(nav,history.first() != null && history.first().isBefore(start));
        ui.icon(nav,R.drawable.next,"Later weeks",() -> {
            panel.removeAllViews();
            calendar(panel,page-1);
        });
        enableLast(nav,page>0);
        String range = start.format(DateTimeFormatter.ofPattern(start.getYear()==end.getYear()
                ? "d MMM" : "d MMM yyyy")) + " – " + ui.date(end);
        ui.label(panel,range,14,MUTED,false);
        Metric m = metric(panel,"calendarMetric",() -> calendar(panel,page));
        long max = history.first() == null ? 0 : history.day(history.peak(m)).value(m);

        // Each column is a Monday-to-Sunday week, aligned across the month labels.
        LinearLayout months = ui.box(panel,true,0,0);
        months.addView(new View(ui),ui.dp(32),1);
        // A short first month leaves room for the next label instead of displacing it.
        int weekIndex = 0;
        while (weekIndex < 13) {
            LocalDate d = start.plusWeeks(weekIndex);
            LocalDate nextMonth = d.withDayOfMonth(1).plusMonths(1);
            int width = (int)Math.min(13-weekIndex,(nextMonth.toEpochDay()-d.toEpochDay()+6)/7);
            String name = width < 2 ? "" : d.format(DateTimeFormatter.ofPattern("MMM"));
            TextView part = ui.label(months,name,12,MUTED,false);
            part.setSingleLine();
            part.setLayoutParams(new LinearLayout.LayoutParams(0,WRAP,width));
            weekIndex += width;
        }
        ui.space(panel,4);
        for (int row=0; row<7; row++) {
            LinearLayout line = ui.box(panel,true,0,0);
            String weekday = DayOfWeek.of(row+1).getDisplayName(TextStyle.SHORT,Locale.getDefault());
            TextView label = ui.label(line,row%2 == 0 ? weekday : "",12,MUTED,false);
            label.setWidth(ui.dp(32));
            label.setSingleLine();
            for (int week=0; week<13; week++) {
                LocalDate day = start.plusWeeks(week).plusDays(row);
                View cell = new View(ui);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,ui.dp(19),1);
                lp.setMargins(ui.dp(1),ui.dp(1),ui.dp(1),ui.dp(1));
                line.addView(cell,lp);
                if (day.isAfter(today)) continue;
                Totals t = history.day(day);
                int shade = HEAT[History.intensity(t.value(m),max)];
                ui.action(cell,shade,4,() -> ui.details(day));
                cell.setContentDescription(ui.date(day) + ", " + summary(t));
                if (day.equals(today)) {
                    android.graphics.drawable.GradientDrawable edge = ui.shape(0,4);
                    edge.setStroke(ui.dp(2),INK);
                    cell.setForeground(edge);
                }
            }
        }
        ui.space(panel,10);
        LinearLayout legend = ui.box(panel,true,0,0);
        ui.label(legend,"Tap a day",13,MUTED,false).setLayoutParams(flex());
        ui.label(legend,"Less",12,MUTED,false);
        for (int color : HEAT) {
            ui.space(legend,3);
            View chip = new View(ui);
            chip.setBackground(ui.shape(color,3));
            legend.addView(chip,ui.dp(12),ui.dp(12));
        }
        ui.space(legend,3);
        ui.label(legend,"More",12,MUTED,false);
        if (page != 0) ui.button(panel,"Back to today",SOFT,GREEN,() -> {
            panel.removeAllViews();
            calendar(panel,0);
        });
    }

    private void enableLast(LinearLayout row, boolean enabled) {
        View button = row.getChildAt(row.getChildCount()-1);
        button.setEnabled(enabled);
        button.setAlpha(enabled ? 1f : .3f);
    }

    void trend(LinearLayout panel) {
        ui.title(panel,"Trends");
        int range = choose(panel,new String[]{"7 days","30 days","12 months"},"trendPeriod",
                () -> trend(panel));
        boolean months = range == 2;
        int n = months ? 12 : range == 1 ? 30 : 7;
        LocalDate first = months ? today.withDayOfMonth(1).minusMonths(11) : today.minusDays(n-1);
        Totals total = history.between(first,today);
        ui.label(panel,summary(total),15,INK,true);
        Metric m = metric(panel,"trendMetric",() -> trend(panel));
        LocalDate[] dates = new LocalDate[n];
        Totals[] values = new Totals[n];
        long peak = 0;
        for (int i=0; i<n; i++) {
            LocalDate day = months ? first.plusMonths(i) : first.plusDays(i);
            dates[i] = day;
            values[i] = months ? history.between(day,i==n-1 ? today : day.plusMonths(1).minusDays(1))
                    : history.day(day);
            peak = Math.max(peak,values[i].value(m));
        }
        if (peak == 0) {
            ui.label(panel,"No activity recorded in this period.",14,MUTED,false);
            return;
        }
        // Scale each series to its own peak and label the highlighted value.
        String high = value(m,peak);
        if (m != Metric.TIME) high += m == Metric.VIEWS ? (peak == 1 ? " Reel" : " Reels")
                : (peak == 1 ? " session" : " sessions");
        ui.label(panel,"Peak " + (months ? "month" : "day") + "  ·  " + high,13,GREEN,true);
        ui.space(panel,6);
        LinearLayout graph = ui.box(panel,true,0,0);
        graph.setBaselineAligned(false);
        LinearLayout bars = ui.box(graph,true,0,0);
        bars.setGravity(Gravity.BOTTOM);
        bars.setBaselineAligned(false);
        for (int i=0; i<n; i++) {
            LocalDate day = dates[i];
            Totals t = values[i];
            long v = t.value(m);
            String heading = months ? day.format(DateTimeFormatter.ofPattern("MMMM yyyy")) : ui.date(day);
            LinearLayout hit = ui.box(bars,false,0,0);
            hit.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            hit.setMinimumHeight(ui.dp(120));
            View bar = new View(ui);
            int color = v==0 ? SOFT : v==peak ? GREEN : 0xff83cbaa;
            bar.setBackground(ui.shape(color,5));
            int h = v==0 ? 2 : Math.max(4,Math.round(114f*v/peak));
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(FILL,ui.dp(h));
            int gap = ui.dp(n>12 ? 1 : n==12 ? 2 : 4);
            size.setMargins(gap,0,gap,0);
            hit.addView(bar,size);
            hit.setContentDescription(heading + ", " + summary(t));
            ui.action(hit,0,4,() -> ui.details(heading,t));
        }
        if (n != 30) {
            ui.space(panel,4);
            LinearLayout markers = ui.box(panel,true,0,0);
            DateTimeFormatter label = DateTimeFormatter.ofPattern(months ? "MMMMM" : "EEEEE");
            for (LocalDate d : dates) {
                TextView marker = ui.label(markers,d.format(label),13,MUTED,false);
                marker.setGravity(Gravity.CENTER);
                marker.setLayoutParams(flex());
            }
        }
        ui.space(panel,9);
        LinearLayout ticks = ui.box(panel,true,0,0);
        String pattern = months ? "MMM yy" : "d MMM";
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern(pattern);
        ui.label(ticks,first.format(fmt),12,MUTED,false).setLayoutParams(flex());
        ui.label(ticks,"Tap a bar",12,GREEN,true);
        TextView last = ui.label(ticks,today.format(fmt),12,MUTED,false);
        last.setLayoutParams(flex());
        last.setGravity(Gravity.END);
    }

    void weekdays(LinearLayout panel) {
        ui.title(panel,"By weekday");
        ui.label(panel,"All-time totals",14,MUTED,false);
        Metric m = metric(panel,"weekdayMetric",() -> weekdays(panel));
        Totals[] days = history.weekdays();
        long peak = 0;
        for (Totals t : days) peak = Math.max(peak,t.value(m));
        for (int i=0; i<7; i++) {
            DayOfWeek day = DayOfWeek.of(i+1);
            Totals t = days[i];
            long v = t.value(m);
            LinearLayout row = ui.box(panel,true,0,0);
            row.setMinimumHeight(ui.dp(42));
            String name = day.getDisplayName(TextStyle.SHORT,Locale.getDefault());
            ui.label(row,name,14,MUTED,false).setWidth(ui.dp(40));
            LinearLayout track = ui.box(row,true,0,0);
            track.setWeightSum(1);
            track.setBackground(ui.shape(SOFT,8));
            View fill = new View(ui);
            fill.setBackground(ui.shape(v==peak ? GREEN : 0xff83cbaa,8));
            track.addView(fill,new LinearLayout.LayoutParams(0,ui.dp(12),peak==0 ? 0 : (float)v/peak));
            TextView score = ui.label(row,value(m,v),14,INK,true);
            score.setMinWidth(ui.dp(80));
            score.setGravity(Gravity.END);
            String heading = day.getDisplayName(TextStyle.FULL,Locale.getDefault())+" · All time";
            ui.action(row,0,8,() -> ui.details(heading,t));
        }
    }
}
