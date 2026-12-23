package dev.reelmeter;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

public final class RangeActivity extends Screen {
    private LocalDate start, end;
    private int offset;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        end = state == null ? LocalDate.now() : LocalDate.ofEpochDay(state.getLong("end"));
        start = state == null ? end.minusDays(29) : LocalDate.ofEpochDay(state.getLong("start"));
        if (state != null) offset = state.getInt("offset");
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putLong("start",start.toEpochDay());
        state.putLong("end",end.toEpochDay());
        state.putInt("offset",offset);
    }

    @Override String historyCsv(History source) { return source.slice(start,end).detailedCsv(); }
    @Override String exportName() { return filePrefix()+start+"-to-"+end+".csv"; }
    @Override String exportFields() {
        return (source==null ? "" : source.label+" · ")+"Recorded days from "+date(start)+" through "+date(end)+
                ", including daily totals, averages, hourly activity and swipe summaries where available.";
    }

    private void pick(boolean first) {
        LocalDate current = first ? start : end;
        DatePickerDialog picker = new DatePickerDialog(this,(v,y,m,d) -> {
            LocalDate selected = LocalDate.of(y,m+1,d);
            if (first) start = selected;
            else end = selected;
            offset = 0;
            refresh();
        },current.getYear(),current.getMonthValue()-1,current.getDayOfMonth());
        ZoneId zone = ZoneId.systemDefault();
        picker.getDatePicker().setMaxDate((first ? end : today).atStartOfDay(zone).toInstant().toEpochMilli());
        if (!first) picker.getDatePicker().setMinDate(start.atStartOfDay(zone).toInstant().toEpochMilli());
        picker.show();
    }

    private void dateButton(LinearLayout row,String name,LocalDate d,boolean first) {
        LinearLayout cell = box(row,false,0,10);
        label(cell,name,13,MUTED,false);
        label(cell,date(d),15,GREEN,true);
        action(cell,SOFT,12,() -> pick(first));
    }

    @Override void render() {
        history = history.slice(start,end);
        LinearLayout header = box(page,true,0,0);
        icon(header,R.drawable.back,"Back",this::finish);
        label(header,source==null ? "Custom date range" : source.label,22,INK,true);
        LinearLayout panel = card();
        if (source!=null) {
            label(panel,"Custom date range  ·  Detected views",14,GREEN,true);
            space(panel,12);
        }
        LinearLayout dates = box(panel,true,0,0);
        dateButton(dates,"From",start,true);
        space(dates,8);
        dateButton(dates,"Through",end,false);
        space(panel,14);
        History.Totals t = history.all;
        long span = ChronoUnit.DAYS.between(start,end)+1;
        label(panel,number(t.days)+" active out of "+number(span)+" days",14,MUTED,false);
        space(panel,12);
        LinearLayout top = box(panel,true,0,0);
        metric(top,"Views",number(t.views));
        metric(top,"Screen time",duration(t.time));
        space(panel,12);
        LinearLayout mid = box(panel,true,0,0);
        metric(mid,"Sessions",number(t.sessions));
        metric(mid,"Longest session",duration(t.longest));
        space(panel,12);
        LinearLayout bottom = box(panel,true,0,0);
        metric(bottom,"Avg. per day",duration(t.time/span));
        metric(bottom,"Avg. per view",t.views==0 ? "—" : duration(t.perReel()));
        if (t.days==0) {
            label(panel,"No recorded activity in this range.",14,MUTED,false);
            return;
        }
        button(panel,"Export this range (.csv)",GREEN,WHITE,() -> export(HISTORY));
        daily(card());
        Insights insights = new Insights(this,start,end);
        insights.hours(card());
        insights.swipes(card());
    }

    private void daily(LinearLayout panel) {
        panel.removeAllViews();
        List<LocalDate> days = new ArrayList<>();
        history.dates().forEach(days::add);
        java.util.Collections.reverse(days);
        if (offset>=days.size()) offset = 0;
        LinearLayout row = box(panel,true,0,0);
        label(row,"Daily activity",19,INK,true).setLayoutParams(flex());
        if (offset>0) icon(row,R.drawable.prev,"Newer days",() -> { offset -= 7; daily(panel); });
        if (offset+7<days.size()) icon(row,R.drawable.next,"Older days",() -> { offset += 7; daily(panel); });
        label(panel,"Recorded days only · Bars show view count",13,MUTED,false);
        long max = history.day(history.peak(History.Metric.VIEWS)).views;
        for (int i=offset; i<Math.min(offset+7,days.size()); i++) {
            LocalDate d = days.get(i);
            History.Totals t = history.day(d);
            space(panel,12);
            LinearLayout line = box(panel,true,0,0);
            label(line,date(d),14,INK,true).setLayoutParams(flex());
            label(line,number(t.views)+"  ·  "+duration(t.time),14,MUTED,false);
            space(panel,4);
            LinearLayout rail = box(panel,true,0,0);
            rail.setWeightSum(1);
            rail.setBackground(shape(SOFT,6));
            View fill = new View(this);
            fill.setBackground(shape(GREEN,6));
            rail.addView(fill,new LinearLayout.LayoutParams(0,dp(9),(float)t.views/Math.max(1,max)));
        }
    }
}
