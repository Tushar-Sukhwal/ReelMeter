package dev.reelmeter;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.WindowManager;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import android.view.View;
import android.view.accessibility.AccessibilityManager;
import android.widget.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final int INK = 0xff123b36, GREEN = 0xff006959, MINT = 0xffd9eee4,
        LIME = 0xffcdfa82, WHITE = 0xffffffff, MUTED = 0xff506862;
    private Stats stats;
    private BatteryLog battery;
    private static final int EXPORT = 11;
    private LinearLayout page;
    private LocalDate selected;
    private boolean enabled;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        stats = new Stats(this);
        battery = new BatteryLog(this);
        ScrollView scroll = new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20),dp(20),dp(20),dp(32));
        scroll.addView(page);
        setContentView(scroll);
    }

    @Override protected void onResume() {
        super.onResume();
        MeterService.dashboardOpened();
        enabled = false;
        for (AccessibilityServiceInfo service : getSystemService(AccessibilityManager.class)
                .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)) {
            if (getPackageName().equals(service.getResolveInfo().serviceInfo.packageName)) enabled = true;
        }
        render();
    }

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    private void paint(View v, int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        v.setBackground(shape);
    }

    private LinearLayout box(LinearLayout parent, boolean row, int color, int padding) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(row ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        b.setGravity(Gravity.CENTER_VERTICAL);
        b.setPadding(dp(padding),dp(padding),dp(padding),dp(padding));
        if (color != 0) paint(b,color,22);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1,-2);
        if (parent.getOrientation() == LinearLayout.HORIZONTAL) {
            lp.width = 0;
            lp.weight = 1;
        } else if (parent == page) lp.topMargin = dp(14);
        parent.addView(b,lp);
        return b;
    }

    private TextView label(LinearLayout parent, String text, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        parent.addView(t);
        return t;
    }

    private void button(LinearLayout parent, String title, int bg, int fg, Runnable action) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setText(title);
        b.setTextColor(fg);
        b.setTextSize(15);
        b.setMinHeight(dp(48));
        paint(b,bg,16);
        b.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1,-2);
        lp.topMargin = dp(10);
        parent.addView(b,lp);
    }

    private String duration(long ms) {
        long sec = ms / 1000;
        if (sec < 60) return sec + "s";
        if (sec < 3600) return sec/60 + "m " + sec%60 + "s";
        return sec/3600 + "h " + sec/60%60 + "m";
    }

    private void metric(LinearLayout row, String title, String value) {
        LinearLayout cell = box(row,false,0,0);
        label(cell,title,13,MUTED,false);
        label(cell,value,21,INK,true);
    }

    private void render() {
        page.removeAllViews();
        LocalDate today = LocalDate.now();
        LocalDate day = selected == null ? today : selected;
        boolean paused = stats.prefs.getBoolean(Stats.PAUSED,false);
        long views = stats.get(day,"views"), ms = stats.get(day,"time");
        LinearLayout header = box(page,true,0,0);
        TextView title = label(header,"Reel Meter",26,INK,true);
        title.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        TextView status = label(header,!enabled ? "Off" : paused ? "Paused" : "Enabled",14,GREEN,true);
        paint(status,MINT,24);
        status.setPadding(dp(14),dp(7),dp(14),dp(7));

        LinearLayout hero = box(page,false,INK,22);
        label(hero,day.equals(today) ? "Today  /  Instagram" :
            day.format(DateTimeFormatter.ofPattern("EEE, d MMM")) + "  /  Instagram",15,MINT,false);
        label(hero,Long.toString(views),56,LIME,true);
        label(hero,views == 1 ? "Reel viewed" : "Reels viewed",16,WHITE,false);
        TextView time = label(hero,duration(ms) + " on screen",23,WHITE,true);
        time.setPadding(0,dp(16),0,0);

        if (!enabled) {
            LinearLayout setup = box(page,false,WHITE,18);
            label(setup,"Start tracking",19,INK,true);
            label(setup,"Android Accessibility can read screen content. " + getString(R.string.disclosure)
                + " To start, turn on Reel Meter in Accessibility.",15,MUTED,false);
            button(setup,"Open Accessibility settings",GREEN,WHITE,this::settings);
        } else {
            button(page,paused ? "Resume tracking" : "Pause tracking",MINT,GREEN,() -> {
                stats.prefs.edit().putBoolean(Stats.PAUSED,!paused).apply();
                render();
            });
        }
        LinearLayout metrics = box(page,false,WHITE,18);
        LinearLayout top = box(metrics,true,0,0);
        metric(top,"Average per Reel",views == 0 ? "—" : duration(ms/views));
        metric(top,"Sessions",Long.toString(stats.get(day,"sessions")));
        LinearLayout bottom = box(metrics,true,0,0);
        bottom.setPadding(0,dp(16),0,0);
        metric(bottom,"Longest session",duration(stats.get(day,"longest")));
        metric(bottom,"Reels per session",views == 0 ? "—" : String.format(Locale.getDefault(),
            "%.1f",(double)views / Math.max(1,stats.get(day,"sessions"))));

        LinearLayout chart = box(page,false,WHITE,16);
        label(chart,"Last 7 days",19,INK,true);
        long max = 1, total = 0, count = 0;
        for (int i=0; i<7; i++) {
            long value = stats.get(today.minusDays(i),"time");
            max = Math.max(max,value);
            total += value;
            count += stats.get(today.minusDays(i),"views");
        }
        label(chart,duration(total) + " on screen  ·  " + count + " Reels",14,MUTED,false);
        LinearLayout bars = box(chart,true,0,0);
        bars.setGravity(Gravity.BOTTOM);
        bars.setPadding(0,dp(16),0,0);
        for (int i=6; i>=0; i--) {
            LocalDate date = today.minusDays(i);
            long value = stats.get(date,"time");
            LinearLayout cell = box(bars,false,0,0);
            cell.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            cell.setMinimumHeight(dp(100));
            View bar = new View(this);
            paint(bar,day.equals(date) ? GREEN : 0xffa5cfc1,10);
            cell.addView(bar,dp(20),dp(4 + (int)(68 * value / max)));
            TextView tick = label(cell,date.format(DateTimeFormatter.ofPattern("EEEEE")),14,
                    day.equals(date) ? GREEN : MUTED,day.equals(date));
            tick.setPadding(0,dp(6),0,0);
            cell.setContentDescription(date + ", " + duration(value));
            cell.setSelected(day.equals(date));
            cell.setOnClickListener(v -> { selected = date.equals(today) ? null : date; render();
                ((ScrollView)page.getParent()).smoothScrollTo(0,0); });
        }
        label(chart,"Tap a day to see its stats.",13,MUTED,false).setPadding(0,dp(12),0,0);
        LinearLayout options = box(page,false,WHITE,16);
        label(options,"While using Instagram",18,INK,true);
        toggle(options,"Floating daily count",Stats.OVERLAY);
        label(options,"The badge lets taps through. It can take up to two seconds to disappear when you switch apps.",14,MUTED,false);
        toggle(options,"Keep battery log",Stats.LOG);
        label(options,battery.size() + " of 512 intervals saved. The log compares phone charge with Reel Meter CPU time and screen checks. It cannot isolate this app’s battery drain.",14,MUTED,false);
        if (battery.size() > 0) {
            button(options,"Export battery log (.csv)",GREEN,WHITE,this::export);
            button(options,"Clear battery log",MINT,GREEN,() ->
                new AlertDialog.Builder(this).setTitle("Delete saved intervals?")
                .setMessage("Previously exported files will remain.")
                .setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w) -> {
                    MeterService.dashboardOpened();
                    battery.clear();
                    render();
                }).show());
        }
        label(page,"How it works",18,INK,true).setPadding(0,dp(22),0,dp(6));
        label(page,"Estimates start after one second in full-screen Reels. Pauses and repeat visits can count. Leaving the viewer ends a session. Instagram updates can affect detection.\n\nDaily totals stay on this phone. No internet permission, account or backup.",14,MUTED,false);
        if (enabled) button(page,"Accessibility settings",WHITE,GREEN,this::settings);
        button(page,"Erase all stats",WHITE,0xffa13228,() ->
            new AlertDialog.Builder(this).setTitle("Erase all stats?")
            .setMessage("This deletes daily stats and the battery log, resets options and pauses tracking. Exported copies remain.")
            .setNegativeButton("Cancel",null).setPositiveButton("Erase", (d,w) -> {
                MeterService.dashboardOpened();
                battery.clear();
                stats.prefs.edit().clear().putBoolean(Stats.PAUSED,true).apply();
                selected = null;
                render();
            }).show());
    }

    private void toggle(LinearLayout parent, String title, String key) {
        CheckBox check = new CheckBox(this);
        check.setMinHeight(dp(48));
        check.setText(title);
        check.setTextColor(INK);
        check.setTextSize(16);
        check.setChecked(stats.prefs.getBoolean(key,true));
        check.setOnCheckedChangeListener((v,on) -> {
            MeterService.dashboardOpened();
            stats.prefs.edit().putBoolean(key,on).apply();
        });
        parent.addView(check);
    }

    private void export() {
        new AlertDialog.Builder(this).setTitle("Save a copy of the battery log?")
            .setMessage("The CSV includes interval lengths, phone charge, charging status, CPU time, screen checks, scroll events and badge status. Choose a local folder such as Downloads. Synced folders may upload the file.")
            .setNegativeButton("Cancel",null).setPositiveButton("Choose folder",(d,w) -> {
                Intent save = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType("text/csv")
                    .putExtra(Intent.EXTRA_LOCAL_ONLY,true)
                    .putExtra(Intent.EXTRA_TITLE,"reel-meter-battery.csv");
                try {
                    startActivityForResult(save,EXPORT);
                } catch (android.content.ActivityNotFoundException e) {
                    Toast.makeText(this,"No file picker available",Toast.LENGTH_LONG).show();
                }
            }).show();
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request,result,data);
        if (request != EXPORT || result != RESULT_OK || data == null || data.getData() == null) return;
        android.net.Uri uri = data.getData();
        if (!"content".equals(uri.getScheme())) return;
        byte[] csv = battery.csv().getBytes(StandardCharsets.UTF_8);
        new Thread(() -> {
            try (OutputStream out = getContentResolver().openOutputStream(uri,"wt")) {
                if (out == null) throw new IOException();
                out.write(csv);
            } catch (IOException | RuntimeException error) {
                runOnUiThread(() -> Toast.makeText(this,"Could not save battery log",Toast.LENGTH_LONG).show());
                return;
            }
            runOnUiThread(() -> Toast.makeText(this,"Battery log saved",Toast.LENGTH_SHORT).show());
        }).start();
    }

    private void settings() {
        startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
    }
}
