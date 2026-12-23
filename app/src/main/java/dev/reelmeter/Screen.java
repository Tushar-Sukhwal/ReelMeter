package dev.reelmeter;

import android.app.Activity;
import android.text.InputType;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.*;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

abstract class Screen extends Activity {
    static final int INK = 0xff103b34, GREEN = 0xff006959, MINT = 0xffdcf1e7,
            LIME = 0xffcdfa82, WHITE = 0xffffffff, MUTED = 0xff526c65, SOFT = 0xffeff4f0;
    static final int HISTORY = 12, BATTERY = 11;
    static final int FILL = -1, WRAP = -2;
    Stats stats;
    BatteryLog battery;
    History history;
    Platform source;

    final History snapshot() {
        java.util.Map<String,?> values=stats.prefs.getAll();
        return source==null ? new History(values) : source.history(values);
    }

    final String filePrefix() { return "reel-meter-"+(source==null ? "" : source.id+"-"); }

    final void openPlatforms() { startActivity(new Intent(this,PlatformsActivity.class)); }

    LinearLayout page;
    ScrollView scroll;
    LocalDate today;

    boolean dark, black, dynamic;

    int foreground(int color) {
        if (dynamic && color==GREEN && android.os.Build.VERSION.SDK_INT>=31)
            return getColor(dark ? android.R.color.system_accent1_100 : android.R.color.system_accent1_800);
        if (!dark) return color;
        if (color == INK) return 0xffedf7ef;
        if (color == MUTED) return 0xffb6cec6;
        if (color == GREEN) return 0xff90e6c2;
        if (color == 0xffa13228) return 0xffffaba1;
        return color;
    }

    int background(int color) {
        if (dynamic && android.os.Build.VERSION.SDK_INT>=31) {
            if (color==GREEN || color==INK) return getColor(android.R.color.system_accent1_800);
            if (color==MINT) return getColor(dark ? android.R.color.system_accent1_900 : android.R.color.system_accent1_100);
        }
        if (!dark) return color;
        if (color == WHITE) return 0xff192d29;
        if (color == SOFT) return 0xff253e38;
        if (color == MINT) return 0xff20483e;
        return color;
    }

    @Override protected void onCreate(Bundle state) {
        dark = getSharedPreferences("daily",MODE_PRIVATE).getBoolean("dark",false);
        black=getSharedPreferences("daily",MODE_PRIVATE).getBoolean("black",false);
        dynamic=getSharedPreferences("daily",MODE_PRIVATE).getBoolean("dynamic",false);
        dark |= black;
        if (dark) setTheme(R.style.Dark);
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        if (this instanceof ReportsActivity || this instanceof RangeActivity)
            source=Platform.byId(getIntent().getStringExtra("source"));
        stats = new Stats(this);
        battery = new BatteryLog(this);
        scroll = this instanceof MainActivity home ? new HomeScroll(home) : new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        page = new LinearLayout(this);
        page.setBackgroundColor(black ? 0xff000000 : dark ? 0xff0d1918 : 0xfff5f5ef);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(16),dp(10),dp(16),dp(36));
        scroll.addView(page);
        setContentView(scroll);
    }

    @Override protected void onResume() {
        super.onResume();
        if (black!=stats.prefs.getBoolean("black",false) || dynamic!=stats.prefs.getBoolean("dynamic",false)
                || dark != (black || stats.prefs.getBoolean("dark",false))) {
            recreate();
            return;
        }
        refresh();
    }

    final void refresh() {
        MeterService.dashboardOpened();
        today = LocalDate.now();
        history=snapshot();
        page.removeAllViews();
        render();
    }

    int preference(String key, int size) {
        int value = stats.prefs.getInt(key,0);
        return value >= 0 && value < size ? value : 0;
    }

    abstract void render();

    int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    GradientDrawable shape(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(background(color));
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    void action(View v, int color, int radius, Runnable listener) {
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x336fac94),
                shape(color,radius),shape(WHITE,radius)));
        v.setOnClickListener(ignored -> listener.run());
        v.setFocusable(true);
    }

    static LinearLayout.LayoutParams flex() {
        return new LinearLayout.LayoutParams(0,WRAP,1);
    }

    void space(LinearLayout parent, int size) {
        parent.addView(new Space(this),dp(size),dp(size));
    }

    LinearLayout box(LinearLayout parent, boolean row, int color, int padding) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(row ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        b.setGravity(Gravity.CENTER_VERTICAL);
        int p = dp(padding);
        b.setPadding(p,p,p,p);
        if (color != 0) b.setBackground(shape(color,20));
        LinearLayout.LayoutParams lp = parent.getOrientation() == LinearLayout.HORIZONTAL
                ? flex() : new LinearLayout.LayoutParams(FILL,WRAP);
        if (parent == page && page.getChildCount()>0) lp.topMargin = dp(14);
        parent.addView(b,lp);
        return b;
    }

    LinearLayout card() { return box(page,false,WHITE,16); }

    TextView label(LinearLayout parent, String text, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(size);
        t.setTextColor(foreground(color));
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        parent.addView(t);
        return t;
    }

    void title(LinearLayout parent, String text) { label(parent,text,19,INK,true); }

    void icon(LinearLayout parent, int resource, String description, Runnable listener) {
        ImageButton b = new ImageButton(this);
        b.setImageResource(resource);
        b.setColorFilter(foreground(INK));
        b.setContentDescription(description);
        b.setTooltipText(description);
        action(b,0,24,listener);
        parent.addView(b,dp(48),dp(48));
    }

    void button(LinearLayout parent, String text, int bg, int fg, Runnable listener) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setText(text);
        b.setTextColor(foreground(fg));
        b.setTextSize(15);
        b.setMinHeight(dp(48));
        action(b,bg,14,listener);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(FILL,WRAP);
        lp.topMargin = dp(10);
        parent.addView(b,lp);
    }

    String duration(long ms) {
        long sec = ms / 1000;
        if (sec < 60) return sec + "s";
        if (sec < 3600) return sec/60 + "m " + sec%60 + "s";
        return number(sec/3600) + "h " + sec/60%60 + "m";
    }

    String number(long n) { return NumberFormat.getIntegerInstance().format(n); }

    String date(LocalDate d) {
        return d.format(DateTimeFormatter.ofPattern("d MMM yyyy",Locale.getDefault()));
    }

    void metric(LinearLayout row, String title, String value) {
        LinearLayout cell = box(row,false,0,0);
        label(cell,title,13,MUTED,false);
        label(cell,value,20,INK,true);
    }

    Switch toggle(LinearLayout parent, String text, String key, boolean fallback) {
        Switch toggle = new Switch(this);
        toggle.setMinHeight(dp(50));
        toggle.setText(text);
        toggle.setTextColor(foreground(INK));
        toggle.setTextSize(16);
        toggle.setSwitchPadding(dp(6));
        toggle.setChecked(stats.prefs.getBoolean(key,fallback));
        toggle.setOnCheckedChangeListener((v,on) -> {
            MeterService.dashboardOpened();
            stats.prefs.edit().putBoolean(key,on).apply();
            if (key.startsWith("track_")) {
                MeterService.updateFilter();
                HomeWidget.refresh(this);
                if (this instanceof MainActivity) refresh();
            }
            if ("dark".equals(key) || "black".equals(key) || "dynamic".equals(key)) recreate();
        });
        parent.addView(toggle,FILL,WRAP);
        return toggle;
    }

    String historyCsv(History source) { return source.csv(); }
    String exportName() { return filePrefix()+"history.csv"; }
    String exportFields() {
        return (source==null ? "" : source.label+" · ")+"The CSV contains every recorded date, view count, screen time, session count, longest session and averages. It reveals viewing habits.";
    }

    void export(int kind) {
        boolean usage = kind == HISTORY;
        if (usage && history.all.days == 0) {
            Toast.makeText(this,"No recorded days to export yet",Toast.LENGTH_SHORT).show();
            return;
        }
        String fields = usage ? exportFields()
                : "The CSV includes interval lengths, phone charge, charging status, CPU time, screen checks, scroll events and badge status.";
        new AlertDialog.Builder(this)
            .setTitle(usage ? "Export viewing history?" : "Export battery log?")
            .setMessage(fields + " Choose a local folder such as Downloads. Synced folders may upload the file.")
            .setNegativeButton("Cancel",null).setPositiveButton("Choose folder",(d,w) -> {
                Intent save = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType("text/csv")
                    .putExtra(Intent.EXTRA_LOCAL_ONLY,true)
                    .putExtra(Intent.EXTRA_TITLE,usage ? exportName() : "reel-meter-battery.csv");
                try {
                    startActivityForResult(save,kind);
                } catch (android.content.ActivityNotFoundException e) {
                    Toast.makeText(this,"No file picker available",Toast.LENGTH_LONG).show();
                }
            }).show();
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request,result,data);
        if ((request != HISTORY && request != BATTERY) || result != RESULT_OK ||
                data == null || data.getData() == null) return;
        android.net.Uri uri = data.getData();
        if (!"content".equals(uri.getScheme())) return;
        String text = request == HISTORY ? historyCsv(snapshot()) : battery.csv();
        new Thread(() -> {
            try (OutputStream out = getContentResolver().openOutputStream(uri,"wt")) {
                if (out == null) throw new IOException();
                out.write(text.getBytes(StandardCharsets.UTF_8));
            } catch (IOException | RuntimeException error) {
                runOnUiThread(() -> Toast.makeText(this,"Could not save file",Toast.LENGTH_LONG).show());
                return;
            }
            runOnUiThread(() -> Toast.makeText(this,"CSV saved",Toast.LENGTH_SHORT).show());
        }).start();
    }
    void option(LinearLayout parent, String name, String value, Runnable onClick) {
        LinearLayout row = box(parent,true,0,0);
        row.setMinimumHeight(dp(52));
        label(row,name,15,INK,false).setLayoutParams(flex());
        TextView choice = label(row,value+"  ›",15,GREEN,true);
        choice.setGravity(Gravity.END);
        action(row,0,8,onClick);
    }

    void limit(LinearLayout parent, String title, String key, int max) {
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
