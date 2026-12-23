package dev.reelmeter;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.provider.Settings;
import android.widget.LinearLayout;
import android.widget.Switch;

public final class SettingsActivity extends Screen {
    @Override void render() {
        LinearLayout header = box(page,true,0,0);
        icon(header,R.drawable.back,"Back",this::finish);
        label(header,"Settings",24,INK,true);

        LinearLayout widgets = card();
        title(widgets,"Dashboard widgets");
        label(widgets,"Choose what appears on Home. Hiding a widget keeps its history.",14,MUTED,false);
        for (Widget widget : Widget.values()) toggle(widgets,widget.label,widget.key());
        button(widgets,"Show all widgets",MINT,GREEN,() -> {
            SharedPreferences.Editor edit = stats.prefs.edit();
            for (Widget widget : Widget.values()) edit.remove(widget.key());
            edit.apply();
            refresh();
        });

        LinearLayout options = card();
        title(options,"While using Instagram");
        toggle(options,"Floating daily count",Stats.OVERLAY);
        label(options,"The badge lets taps through. It can take up to two seconds to disappear when you switch apps.",14,MUTED,false);
        toggle(options,"Keep battery log",Stats.LOG);
        label(options,battery.size() + " of 512 intervals saved. The log compares phone charge with Reel Meter CPU time and screen checks. It cannot isolate this app’s battery drain.",14,MUTED,false);

        LinearLayout data = card();
        title(data,"Your data");
        label(data,"Files stay private until you export them. Deleting data here leaves exported copies in place.",14,MUTED,false);
        button(data,"Export viewing history (.csv)",GREEN,WHITE,() -> export(HISTORY));
        if (battery.size() > 0) {
            button(data,"Export battery log (.csv)",MINT,GREEN,() -> export(BATTERY));
            button(data,"Clear battery log",SOFT,GREEN,() ->
                new AlertDialog.Builder(this).setTitle("Delete saved intervals?")
                .setMessage("Previously exported files will remain.")
                .setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w) -> {
                    MeterService.dashboardOpened();
                    battery.clear();
                    refresh();
                }).show());
        }
        button(data,"Erase all stats",SOFT,0xffa13228,() ->
            new AlertDialog.Builder(this).setTitle("Erase all stats?")
            .setMessage("This deletes daily stats and the battery log, resets options and pauses tracking. Exported copies remain.")
            .setNegativeButton("Cancel",null).setPositiveButton("Erase", (d,w) -> {
                MeterService.dashboardOpened();
                battery.clear();
                stats.prefs.edit().clear().putBoolean(Stats.PAUSED,true).apply();
                refresh();
            }).show());

        LinearLayout about = card();
        title(about,"How it works");
        label(about,"Each detected Reel counts immediately, including quick skips. Returning to the same position in a session adds time without another view. Paused video can add time. Leaving the viewer ends a session. Instagram updates can affect detection.\n\nAndroid Accessibility can read screen content. " + getString(R.string.disclosure),14,MUTED,false);
        button(about,"Accessibility settings",SOFT,GREEN,() ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
    }

    private void toggle(LinearLayout parent, String text, String key) {
        Switch toggle = new Switch(this);
        toggle.setMinHeight(dp(50));
        toggle.setText(text);
        toggle.setTextColor(INK);
        toggle.setTextSize(16);
        toggle.setSwitchPadding(dp(6));
        toggle.setChecked(stats.prefs.getBoolean(key,true));
        toggle.setOnCheckedChangeListener((v,on) -> {
            MeterService.dashboardOpened();
            stats.prefs.edit().putBoolean(key,on).apply();
        });
        parent.addView(toggle,FILL,WRAP);
    }
}
