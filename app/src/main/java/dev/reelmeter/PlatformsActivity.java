package dev.reelmeter;

import android.content.Intent;
import android.view.View;
import android.widget.LinearLayout;
import java.util.Map;

public final class PlatformsActivity extends Screen {
    @Override void render() {
        LinearLayout header=box(page,true,0,0);
        icon(header,R.drawable.back,"Back",this::finish);
        label(header,"Apps & limits",23,INK,true);
        LinearLayout intro=card();
        title(intro,"Choose what to track");
        label(intro,"Only selected apps are checked for short videos. Turning one off keeps its history. New trackers are experimental and may miss or overcount views.",14,MUTED,false);
        space(intro,10);
        label(intro,"App limits use detected views. Daily corrections apply to the combined total only. The floating count and daily goal cover all apps.",14,MUTED,false);
        if (stats.prefs.getBoolean(Stats.PAUSED,false)) {
            space(intro,10);
            label(intro,"Tracking is paused. Resume from Home.",14,GREEN,true);
        }
        Map<String,?> snapshot=stats.prefs.getAll();
        for (Platform p : Platform.values()) {
            LinearLayout panel=card();
            toggle(panel,p.label,p.toggle,p==Platform.INSTAGRAM);
            History data=p.history(snapshot);
            History.Totals now=data.day(today), week=data.between(today.minusDays(6),today);
            LinearLayout values=box(panel,true,0,0);
            metric(values,"Today",number(now.views)+" views");
            metric(values,"Last 7 days",number(week.views)+" views");
            LinearLayout times=box(panel,true,0,0);
            label(times,duration(now.time),14,MUTED,false).setLayoutParams(flex());
            label(times,duration(week.time),14,MUTED,false).setLayoutParams(flex());
            space(panel,12);
            label(panel,"All time  ·  "+number(data.all.views)+" views  ·  "+duration(data.all.time),14,GREEN,true);
            space(panel,6);
            limit(panel,"Views per day",p.prefix+Goals.COUNT,99999);
            limit(panel,"Minutes per day",p.prefix+Goals.MINUTES,1440);
            LinearLayout actions=box(panel,true,0,0);
            button(box(actions,false,0,0),"Reports",MINT,GREEN,() ->
                    startActivity(new Intent(this,ReportsActivity.class).putExtra("source",p.id)));
            space(actions,10);
            button(box(actions,false,0,0),"Dates & CSV",SOFT,GREEN,() ->
                    startActivity(new Intent(this,RangeActivity.class).putExtra("source",p.id)));
        }
    }

    static void breakdown(MainActivity ui,LinearLayout panel) {
        LinearLayout title=ui.box(panel,true,0,0);
        ui.label(title,"By app",19,INK,true).setLayoutParams(flex());
        ui.label(title,"Today",14,MUTED,false);
        ui.space(panel,4);
        ui.label(panel,"Detected views  ·  Bars show screen time",13,MUTED,false);
        long total=ui.history.day(ui.today).time;
        for (Platform p : Platform.values()) {
            long time=ui.stats.detected(p,ui.today,"time"), count=ui.stats.detected(p,ui.today,"views");
            if (count==0 && !p.enabled(ui.stats.prefs)) continue;
            ui.space(panel,15);
            LinearLayout row=ui.box(panel,true,0,0);
            ui.label(row,p.label,15,INK,true).setLayoutParams(flex());
            ui.label(row,ui.number(count)+"  ·  "+ui.duration(time),15,INK,false);
            ui.space(panel,6);
            LinearLayout bar=ui.box(panel,true,SOFT,0);
            bar.setWeightSum(1);
            bar.setMinimumHeight(ui.dp(8));
            if (time>0 && total>0) {
                View fill=new View(ui);
                fill.setBackground(ui.shape(GREEN,6));
                bar.addView(fill,new LinearLayout.LayoutParams(0,ui.dp(8),(float)time/total));
            }
        }
        long correction=ui.stats.get(ui.today,"adjust");
        if (correction!=0) {
            ui.space(panel,12);
            ui.label(panel,"Manual correction  ·  "+(correction>0 ? "+" : "")+ui.number(correction)+
                    (Math.abs(correction)==1 ? " view" : " views"),14,MUTED,false);
        }
        ui.space(panel,8);
        ui.button(panel,"App reports & limits",MINT,GREEN,ui::openPlatforms);
    }
}
