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
        toggle(panel,"Only in Reels",Badge.ONLY,true);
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
        LinearLayout limits = card();
        title(limits,"Gentle reminders");
        label(limits,"Set either or both limits. The badge turns orange at 80% and red at 100%. Daily goal shows the closer limit. Reminders never block Instagram.",14,MUTED,false);
        limit(limits,"Reels per day",Goals.COUNT,99999);
        limit(limits,"Minutes per day",Goals.MINUTES,1440);
        limit(limits,"Break every (minutes)",Goals.BREAK,1440);
        toggle(limits,"Vibrate on reminders","vibrate",false);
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

    private void option(LinearLayout parent, String name, String value, Runnable onClick) {
        LinearLayout row = box(parent,true,0,0);
        row.setMinimumHeight(dp(52));
        label(row,name,15,INK,false).setLayoutParams(flex());
        TextView choice = label(row,value+"  ›",15,GREEN,true);
        choice.setGravity(Gravity.END);
        action(row,0,8,onClick);
    }

    private void limit(LinearLayout parent, String title, String key, int max) {
        int value = stats.prefs.getInt(key,0);
        option(parent,title,value == 0 ? "Off" : number(value),() -> {
            EditText input = new EditText(this);
            input.setInputType(InputType.TYPE_CLASS_NUMBER);
            if (value > 0) input.setText(String.format(java.util.Locale.getDefault(),"%d",value));
            input.setSelectAllOnFocus(true);
            input.setHint("1 – "+max);
            AlertDialog d = new AlertDialog.Builder(this).setTitle(title).setView(input)
                    .setNegativeButton("Cancel",null).setPositiveButton("Save",null)
                    .setNeutralButton("Turn off",(dialog,w) -> {
                        stats.prefs.edit().remove(key).apply();
                        refresh();
                    }).show();
            d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                int amount;
                try { amount = Integer.parseInt(input.getText().toString()); }
                catch (NumberFormatException e) { amount = 0; }
                if (amount < 1 || amount > max) {
                    input.setError("Choose 1 to "+max);
                    return;
                }
                stats.prefs.edit().putInt(key,amount).apply();
                d.dismiss();
                refresh();
            });
        });
    }
}
