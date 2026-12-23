package dev.reelmeter;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.provider.Settings;
import android.widget.LinearLayout;

public final class SettingsActivity extends Screen {
    private final LocalFiles files = new LocalFiles(this);

    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if ((request==LocalFiles.SAVE || request==LocalFiles.LOAD) && result==RESULT_OK && data!=null)
            files.handle(request,data.getData());
    }

    private void move(Widget source,Widget target) {
        Widget.move(stats.prefs,source,target);
        refresh();
    }

    private void pin(android.content.ComponentName widget) {
        android.appwidget.AppWidgetManager manager = getSystemService(android.appwidget.AppWidgetManager.class);
        if (manager.isRequestPinAppWidgetSupported() &&
                manager.requestPinAppWidget(widget,null,null)) return;
        android.widget.Toast.makeText(this,"Hold the home screen, then choose Widgets and Reel Meter.",
                android.widget.Toast.LENGTH_LONG).show();
    }

    @Override void render() {
        LinearLayout header = box(page,true,0,0);
        icon(header,R.drawable.back,"Back",this::finish);
        label(header,"Settings",24,INK,true);

        LinearLayout appearance = card();
        toggle(appearance,"Dark mode","dark",false);
        toggle(appearance,"AMOLED black (forces dark)","black",false);
        if (android.os.Build.VERSION.SDK_INT>=31) toggle(appearance,"Material You accents","dynamic",false);
        button(appearance,"Floating counter & limits",GREEN,WHITE,() ->
                startActivity(new Intent(this,CounterActivity.class)));

        button(appearance,"Focus & wellbeing",MINT,GREEN,() ->
                startActivity(new Intent(this,WellbeingActivity.class)));
        button(appearance,"Reports & insights",MINT,GREEN,() ->
                startActivity(new Intent(this,ReportsActivity.class)));
        option(appearance,"About Reel Meter","v"+BuildConfig.VERSION_NAME,() ->
                startActivity(new Intent(this,AboutActivity.class)));
        LinearLayout widgets = card();
        title(widgets,"Dashboard widgets");
        label(widgets,"Choose what appears on Home. Hiding a widget keeps its history.",14,MUTED,false);
        label(widgets,"Hold a handle and drag to reorder, or tap it to move a card to the top.",14,MUTED,false);
        for (Widget widget : Widget.ordered(stats.prefs)) {
            LinearLayout row=box(widgets,true,0,0);
            android.widget.TextView handle=label(row,"☰",21,GREEN,true);
            handle.setGravity(android.view.Gravity.CENTER);
            handle.setLayoutParams(new LinearLayout.LayoutParams(dp(48),dp(48)));
            handle.setContentDescription("Move "+widget.label+" to top");
            action(handle,0,12,() -> move(widget,Widget.ordered(stats.prefs).get(0)));
            handle.setOnLongClickListener(v -> v.startDragAndDrop(
                    android.content.ClipData.newPlainText("widget",widget.name()),
                    new android.view.View.DragShadowBuilder(v),widget,0));
            row.setOnDragListener((v,event) -> {
                if (!(event.getLocalState() instanceof Widget source)) return false;
                switch(event.getAction()) {
                    case android.view.DragEvent.ACTION_DRAG_ENTERED: v.setBackground(shape(MINT,12)); break;
                    case android.view.DragEvent.ACTION_DRAG_EXITED:
                    case android.view.DragEvent.ACTION_DRAG_ENDED: v.setBackground(null); break;
                    case android.view.DragEvent.ACTION_DROP: v.post(() -> move(source,widget)); break;
                }
                return true;
            });
            toggle(box(row,false,0,0),widget.label,widget.key(),true);
        }
        button(widgets,"Show all widgets",MINT,GREEN,() -> {
            SharedPreferences.Editor edit = stats.prefs.edit();
            for (Widget widget : Widget.values()) edit.remove(widget.key());
            edit.apply();
            refresh();
        });

        LinearLayout launcher = card();
        title(launcher,"Android home screen");
        label(launcher,"Widgets show saved totals to anyone who can see your home screen. Tap a widget to open Reel Meter.",14,MUTED,false);
        button(launcher,"Add Today widget",MINT,GREEN,() -> pin(HomeWidget.provider(this,false)));
        button(launcher,"Add 7 days widget",MINT,GREEN,() -> pin(HomeWidget.provider(this,true)));

        button(launcher,"Add Daily goal widget",MINT,GREEN,() -> pin(new android.content.ComponentName(this,HomeWidget.Goal.class)));
        button(launcher,"Add Screen time widget",MINT,GREEN,() -> pin(new android.content.ComponentName(this,HomeWidget.Time.class)));
        LinearLayout options = card();
        title(options,"Tracking");
        button(options,"Apps & limits",GREEN,WHITE,this::openPlatforms);

        button(options,"Diagnostics & corrections",MINT,GREEN,() ->
                startActivity(new Intent(this,DiagnosticsActivity.class)));
        toggle(options,"Keep battery log",Stats.LOG,true);
        label(options,battery.size() + " of 512 intervals saved. The log compares phone charge with Reel Meter CPU time and screen checks. It cannot isolate this app’s battery drain.",14,MUTED,false);

        LinearLayout data = card();
        title(data,"Your data");
        label(data,"Deleting data here leaves exported files and manual backups in place.",14,MUTED,false);
        button(data,"Export viewing history (.csv)",GREEN,WHITE,() -> export(HISTORY));
        button(data,"Custom range & detailed CSV",MINT,GREEN,() ->
                startActivity(new Intent(this,RangeActivity.class)));
        button(data,"Save local backup",SOFT,GREEN,() -> files.choose(LocalFiles.SAVE));
        button(data,"Restore local backup",SOFT,GREEN,() -> files.choose(LocalFiles.LOAD));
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
                MeterService.clearSignals();
                stats.prefs.edit().clear().putBoolean(Stats.PAUSED,true).apply();
                MeterService.updateFilter();
                HomeWidget.refresh(this);
                if (dark) recreate(); else refresh();
            }).show());

        LinearLayout about = card();
        title(about,"How it works");
        label(about,"Each detected short video counts immediately, including quick skips. Returning to the same position in a session adds time without another view. Paused video can add time. Leaving the viewer ends a session. App updates can affect detection.\n\nAndroid Accessibility can read screen content. " + getString(R.string.disclosure),14,MUTED,false);
        button(about,"Accessibility settings",SOFT,GREEN,() ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
    }

}
