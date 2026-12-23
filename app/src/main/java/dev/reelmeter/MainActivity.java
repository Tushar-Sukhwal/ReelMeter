package dev.reelmeter;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import dev.reelmeter.History.Metric;
import dev.reelmeter.History.Totals;

public final class MainActivity extends Screen {
    private boolean enabled;
    private int calendarPage;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) {
            calendarPage=state.getInt("calendarPage");
            source=Platform.byId(state.getString("source"));
        }
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt("calendarPage",calendarPage);
        if (source!=null) state.putString("source",source.id);
    }

    int pageIndex() { return source==null ? 0 : source==Platform.INSTAGRAM ? 1 : 2; }

    void selectPage(int index) {
        int previous=pageIndex();
        if (index<0 || index>2 || previous==index) return;
        source=index==0 ? null : index==1 ? Platform.INSTAGRAM : Platform.YOUTUBE;
        calendarPage=0;
        refresh();
        scroll.scrollTo(0,0);
        page.animate().cancel();
        page.setTranslationX(dp(index>previous ? 45 : -45));
        page.animate().translationX(0).setDuration(160).start();
    }

    private void openHistory(Class<? extends Screen> activity) {
        Intent intent=new Intent(this,activity);
        if (source!=null) intent.putExtra("source",source.id);
        startActivity(intent);
    }

    @Override void render() {
        enabled = false;
        for (AccessibilityServiceInfo service : getSystemService(AccessibilityManager.class)
                .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)) {
            if (getPackageName().equals(service.getResolveInfo().serviceInfo.packageName)) enabled = true;
        }
        if (history.first() == null ||
                History.pageStart(today,calendarPage).plusDays(90).isBefore(history.first()))
            calendarPage = 0;
        header();
        if (!enabled) setup();
        else if (!MeterService.ready() && !stats.prefs.getBoolean(Stats.PAUSED,false) && Platform.any(stats.prefs)) {
            LinearLayout reconnect=card();
            title(reconnect,"Waiting for Accessibility");
            label(reconnect,"If tracking stays disconnected, turn Reel Meter off and back on in Android Accessibility settings.",14,MUTED,false);
            button(reconnect,"Open Accessibility settings",MINT,GREEN,() ->
                    startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        }
        Charts charts = new Charts(this);
        Insights insights = new Insights(this);
        int shown = 0;
        for (Widget widget : Widget.ordered(stats.prefs)) {
            if (!widget.visible(stats.prefs)) continue;
            if (widget==Widget.APPS && (source!=null || !Platform.multiple(stats.prefs))) continue;
            shown++;
            switch (widget) {
                case APPS: PlatformsActivity.breakdown(this,card()); break;
                case TODAY: todayCard(); break;
                case TOTALS: totals(); break;
                case HEATMAP: charts.calendar(card(),calendarPage); break;
                case TREND: charts.trend(card()); break;
                case SESSIONS: sessions(); break;
                case WEEKDAYS: charts.weekdays(card()); break;
                case RECORDS: records(); break;
                case HOURS: insights.hours(card()); break;
                case SWIPES: insights.swipes(card()); break;
                case COMPARISON: insights.comparison(card()); break;
                case OUTLOOK: insights.outlook(card()); break;
            }
        }
        if (shown == 0) {
            LinearLayout empty = card();
            title(empty,"All widgets are hidden");
            label(empty,"Choose widgets in Settings to see your history.",15,MUTED,false);
        }
        button(page,"Weekly, monthly & annual reports",GREEN,WHITE,() ->
                openHistory(ReportsActivity.class));
        button(page,"Apps & limits",MINT,GREEN,this::openPlatforms);
        button(page,"Customize dashboard",MINT,GREEN,this::openSettings);
    }

    void calendarPage(int page) { calendarPage = page; }

    private void openSettings() { startActivity(new Intent(this,SettingsActivity.class)); }

    private void header() {
        LinearLayout top=box(page,false,0,0);
        LinearLayout row = box(top,true,0,0);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.icon);
        logo.setBackground(shape(INK,10));
        logo.setClipToOutline(true);
        row.addView(logo,dp(34),dp(34));
        space(row,10);
        label(row,"Reel Meter",23,INK,true).setLayoutParams(flex());
        icon(row,R.drawable.calendar,"Custom date range",() -> openHistory(RangeActivity.class));
        icon(row,R.drawable.download,"Export viewing history",() -> export(HISTORY));
        icon(row,R.drawable.settings,"Settings",this::openSettings);
        Charts.tabs(this,top,new String[]{"All","Reels","Shorts"},pageIndex(),this::selectPage);
        if (source==null) {
            LinearLayout switches=box(top,true,0,0);
            quickToggle(box(switches,false,WHITE,0),Platform.INSTAGRAM,"Track Reels");
            space(switches,10);
            quickToggle(box(switches,false,WHITE,0),Platform.YOUTUBE,"Track Shorts");
        } else {
            quickToggle(box(top,false,WHITE,0),source,"Track "+source.label);
        }
        if (enabled && !Widget.TODAY.visible(stats.prefs)) tracking(box(top,true,0,0),false);
    }

    private void quickToggle(LinearLayout panel,Platform platform,String text) {
        panel.setPadding(dp(12),0,dp(12),0);
        android.widget.Switch control=toggle(panel,text,platform.toggle,platform==Platform.INSTAGRAM);
        control.setTextSize(14);
        control.setContentDescription("Track "+platform.label);
    }

    private void setup() {
        LinearLayout setup = card();
        title(setup,"Start tracking");
        label(setup,"Android Accessibility can read screen content. " + getString(R.string.disclosure),14,MUTED,false);
        button(setup,"Open Accessibility settings",GREEN,WHITE,() ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
    }

    private void tracking(LinearLayout row, boolean dark) {
        boolean paused = stats.prefs.getBoolean(Stats.PAUSED,false);
        if (!Platform.any(stats.prefs)) {
            label(row,"Both trackers are off",14,dark ? MINT : GREEN,true);
            return;
        }
        String status=paused ? "Paused" : source!=null && !source.enabled(stats.prefs) ? "Tracker off" :
                MeterService.ready() ? "Tracking" : "Waiting for service";
        label(row,"●  "+status,14,dark ? MINT : GREEN,true)
                .setLayoutParams(flex());
        TextView control = label(row,(paused ? "Resume" : "Pause")+(source==null ? "" : " all"),14,dark ? WHITE : GREEN,true);
        control.setGravity(Gravity.CENTER);
        control.setMinHeight(dp(44));
        control.setPadding(dp(16),0,dp(16),0);
        action(control,dark ? 0xff26564e : MINT,22,() -> {
            MeterService.dashboardOpened();
            stats.prefs.edit().putBoolean(Stats.PAUSED,!paused).apply();
            MeterService.updateFilter();
            HomeWidget.refresh(this);
            refresh();
        });
    }

    private void todayCard() {
        Totals t = history.day(today);
        LinearLayout hero = box(page,false,INK,18);
        LinearLayout row = box(hero,true,0,0);
        label(row,source==null ? "Today" : source==Platform.YOUTUBE ? "Shorts today" : "Reels today",21,WHITE,true).setLayoutParams(flex());
        label(row,today.format(DateTimeFormatter.ofPattern("EEE, d MMM")),14,MINT,false);
        space(hero,14);
        LinearLayout values = box(hero,true,0,0);
        LinearLayout count = box(values,false,0,0);
        label(count,number(t.views),36,LIME,true);
        label(count,"Videos viewed",14,MINT,false);
        LinearLayout time = box(values,false,0,0);
        label(time,duration(t.time),27,WHITE,true);
        label(time,"Screen time",14,MINT,false);
        Goals limits = source==null ? new Goals(stats.prefs) : new Goals(stats.prefs,source,today);
        if (limits.count > 0 || limits.minutes > 0) {
            space(hero,12);
            String amount = limits.goal(t.views,t.time);
            label(hero,"Daily limit  ·  " + amount,14,LIME,true);
        }
        if (enabled) {
            space(hero,16);
            View rule = new View(this);
            rule.setBackgroundColor(0xff366259);
            hero.addView(rule,FILL,dp(1));
            space(hero,8);
            tracking(box(hero,true,0,0),true);
        }
        action(hero,INK,20,() -> details(today));
    }

    private void totals() {
        Totals all = history.all;
        LinearLayout panel = card();
        LinearLayout header = box(panel,true,0,0);
        label(header,"All time",19,INK,true).setLayoutParams(flex());
        if (history.first() != null)
            label(header,"Since " + date(history.first()),13,MUTED,false);
        space(panel,12);
        LinearLayout top = box(panel,true,0,0);
        metric(top,"Videos viewed",number(all.views));
        metric(top,"Screen time",duration(all.time));
        space(panel,12);
        LinearLayout bottom = box(panel,true,0,0);
        metric(bottom,"Sessions",number(all.sessions));
        metric(bottom,"Active days",number(all.days));
    }

    private void sessions() {
        LinearLayout panel = card();
        title(panel,"Session details");
        String[] options = {"Today","7 days","30 days","All time"};
        int index = preference("sessionPeriod",options.length);
        Charts.tabs(this,panel,options,index,choice -> {
            stats.prefs.edit().putInt("sessionPeriod",choice).apply();
            refresh();
        });
        Totals t = index == 3 ? history.all :
                history.between(today.minusDays(new int[]{0,6,29}[index]),today);
        sessionGrid(panel,t);
    }

    private void sessionGrid(LinearLayout panel, Totals t) {
        LinearLayout top = box(panel,true,0,0);
        metric(top,"Sessions",number(t.sessions));
        metric(top,"Longest session",t.sessions == 0 ? "—" : duration(t.longest));
        space(panel,12);
        LinearLayout middle = box(panel,true,0,0);
        metric(middle,"Avg. session",t.sessions == 0 ? "—" : duration(t.perSession()));
        metric(middle,"Views per session",t.sessions == 0 ? "—" :
                String.format(Locale.getDefault(),"%.1f",(double)t.views/t.sessions));
        space(panel,12);
        LinearLayout bottom = box(panel,true,0,0);
        metric(bottom,"Avg. per view",t.views == 0 ? "—" : duration(t.perReel()));
        metric(bottom,"Views per minute",t.time == 0 ? "—" :
                String.format(Locale.getDefault(),"%.1f",60000.0*t.views/t.time));
    }

    private void records() {
        LinearLayout panel = card();
        title(panel,"Busiest days");
        if (history.first() == null) {
            label(panel,"Your first recorded day will appear here.",14,MUTED,false);
            return;
        }
        String[] labels = {"Most views","Most time","Most sessions"};
        for (Metric m : Metric.values()) {
            LocalDate day = history.peak(m);
            Totals totals = history.day(day);
            space(panel,8);
            LinearLayout row = box(panel,true,0,10);
            LinearLayout description = box(row,false,0,0);
            label(description,labels[m.ordinal()],14,INK,true);
            label(description,date(day),13,MUTED,false);
            label(row,m == Metric.TIME ? duration(totals.time) : number(totals.value(m)),18,GREEN,true);
            action(row,SOFT,12,() -> details(day));
        }
    }

    void details(LocalDate day) { details(date(day),history.day(day)); }

    void details(String heading, Totals t) {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(22),dp(16),dp(22),dp(4));
        if (t.days == 0) label(panel,"No views recorded for this period.",16,MUTED,false);
        else {
            LinearLayout row = box(panel,true,0,0);
            metric(row,"Videos viewed",number(t.views));
            metric(row,"Screen time",duration(t.time));
            space(panel,14);
            sessionGrid(panel,t);
        }
        android.widget.ScrollView body = new android.widget.ScrollView(this);
        body.addView(panel);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(heading).setView(body)
                .setPositiveButton("Done",null).create();
        dialog.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        dialog.show();
    }
}
