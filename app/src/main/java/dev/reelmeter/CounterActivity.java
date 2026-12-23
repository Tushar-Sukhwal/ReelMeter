package dev.reelmeter;

import android.app.AlertDialog;
import android.text.InputType;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class CounterActivity extends Screen {
    @Override void render() {
        LinearLayout header = box(page,true,0,0);
        icon(header,R.drawable.back,"Back",this::finish);
        label(header,"Counter & limits",23,INK,true);
        LinearLayout panel = card();
        toggle(panel,"Show floating counter",Stats.OVERLAY,true);
        toggle(panel,"Only in short videos",Badge.ONLY,true);
        toggle(panel,"Snap to screen edge",Badge.SNAP,true);
        toggle(panel,"Lock position",Badge.LOCK,false);
        label(panel,"Hold and drag the badge to move it. Lock it to let touches pass through. It can take two seconds to hide after switching apps.",14,MUTED,false);
        button(panel,"Reset position",SOFT,GREEN,() -> {
            stats.prefs.edit().remove("badgeX").remove("badgeY").apply();
            android.widget.Toast.makeText(this,"Position reset",android.widget.Toast.LENGTH_SHORT).show();
        });
        LinearLayout look = card();
        title(look,"Preview");
        space(look,12);
        Goals goals = new Goals(stats.prefs);
        TextView badge = label(look,Badge.text(stats.prefs.getInt(Badge.MODE,0),goals,
                42,720000,9,180000),14,WHITE,true);
        badge.setLayoutParams(new LinearLayout.LayoutParams(WRAP,WRAP));
        badge.setPadding(dp(14),dp(7),dp(14),dp(7));
        Badge.style(badge,stats.prefs,goals.progress(42,720000));
        space(look,8);
        label(look,"Sample data",12,MUTED,false);
        choose(look,"Display",Badge.MODE,"Standard","Minimal","Count and time","Session","Daily goal");
        choose(look,"Size",Badge.SIZE,"Medium","Small","Large","Extra large");
        choose(look,"Background",Badge.COLOR,"Forest","Navy","Plum","Black");
        choose(look,"Opacity",Badge.ALPHA,"90%","60%","75%","100%");
        choose(look,"Shape","shape","Pill","Rounded","Square");
        toggle(look,"Daily progress ring","ring",false);
        LinearLayout limits = card();
        title(limits,"Gentle reminders");
        label(limits,"Set either or both limits. The badge turns orange at 80% and red at 100%. Daily goal shows the closer limit. These daily limits combine all tracked apps.",14,MUTED,false);
        limit(limits,"Views per day",Goals.COUNT,99999);
        limit(limits,"Minutes per day",Goals.MINUTES,1440);
        limit(limits,"Break every (minutes)",Goals.BREAK,1440);
        toggle(limits,"Vibrate on reminders","vibrate",false);
        button(limits,"Focus & wellbeing",MINT,GREEN,() -> startActivity(
                new android.content.Intent(this,WellbeingActivity.class)));
    }

    private void choose(LinearLayout parent, String title, String key, String... items) {
        int index = stats.prefs.getInt(key,0);
        option(parent,title,items[index],() -> new AlertDialog.Builder(this).setTitle(title)
                .setSingleChoiceItems(items,index,(d,i) -> {
                    stats.prefs.edit().putInt(key,i).apply();
                    d.dismiss();
                    refresh();
                }).setNegativeButton("Cancel",null).show());
    }

}
