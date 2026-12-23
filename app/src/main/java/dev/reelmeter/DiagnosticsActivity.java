package dev.reelmeter;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import java.time.LocalDate;
import java.util.Locale;

public final class DiagnosticsActivity extends Screen {
    private LocalDate selected;
    @Override void render() {
        if (selected==null) selected=today;
        LinearLayout header=box(page,true,0,0);
        icon(header,R.drawable.back,"Back",this::finish);
        label(header,"Diagnostics",23,INK,true);
        LinearLayout status=card();
        boolean paused=stats.prefs.getBoolean(Stats.PAUSED,false);
        title(status,paused ? "Tracking paused" : MeterService.ready() ? "Service connected" : "Service disconnected");
        if (MeterService.ready()) {
            label(status,"Furthest step reached since the service connected. This stays in memory.",14,MUTED,false);
            for (Platform p : Platform.values()) {
                space(status,8);
                LinearLayout row=box(status,true,0,0);
                label(row,p.label,14,INK,true).setLayoutParams(flex());
                label(row,p.enabled(stats.prefs) ? MeterService.status(p) : "Off",14,GREEN,true);
            }
            if (Platform.INSTAGRAM.enabled(stats.prefs)) {
                space(status,10);
                label(status,MeterService.instagramChecks(),14,MUTED,false);
            }
            button(status,"Reset checks",SOFT,GREEN,() -> {
                MeterService.clearSignals();
                refresh();
            });
            space(status,10);
        }
        label(status,"Opening Reel Meter ends the active session. These figures cover saved logging intervals.",14,MUTED,false);
        long elapsed=0,cpu=0,scans=0,events=0;
        for (String row : battery.csv().split("\r?\n")) {
            if (row.startsWith("interval")) continue;
            String[] values=row.split(",");
            elapsed+=Long.parseLong(values[0]);
            cpu+=Long.parseLong(values[7]);
            scans+=Long.parseLong(values[8]);
            events+=Long.parseLong(values[9]);
        }
        space(status,14);
        LinearLayout a=box(status,true,0,0);
        metric(a,"Observed time",duration(elapsed));
        metric(a,"App CPU time",number(cpu)+" ms");
        space(status,12);
        LinearLayout b=box(status,true,0,0);
        metric(b,"Viewer scans",number(scans));
        metric(b,"Scroll events",number(events));
        space(status,12);
        label(status,elapsed==0 ? "Use the tracker with battery logging enabled to collect diagnostics." :
                String.format(Locale.getDefault(),"%.2f%% CPU time per interval second. This measures processing time. Battery drain is device-wide.",100.0*cpu/elapsed),14,MUTED,false);
        if (elapsed>0) button(status,"Export diagnostics (.csv)",GREEN,WHITE,() -> export(BATTERY));
        LinearLayout edit=card();
        title(edit,"Correct a daily count");
        label(edit,"Only the combined daily count changes. Detected activity, swipe timing and session data stay intact.",14,MUTED,false);
        button(edit,date(selected),SOFT,GREEN,() -> new DatePickerDialog(this,(picker,y,m,d) -> {
            selected=LocalDate.of(y,m+1,d);
            refresh();
        },selected.getYear(),selected.getMonthValue()-1,selected.getDayOfMonth()).show());
        long raw=stats.get(selected,"views");
        if (raw==0) {
            label(edit,"Choose a day with recorded activity.",14,MUTED,false);
            return;
        }
        space(edit,12);
        LinearLayout counts=box(edit,true,0,0);
        metric(counts,"Detected",number(raw));
        metric(counts,"Displayed",number(stats.views(selected)));
        button(edit,"Edit count",GREEN,WHITE,this::correct);
        if (stats.get(selected,"adjust")!=0) button(edit,"Reset to detected count",SOFT,GREEN,() -> {
            stats.correct(selected,raw);
            refresh();
        });
    }

    private void correct() {
        EditText value=new EditText(this);
        value.setInputType(InputType.TYPE_CLASS_NUMBER);
        value.setText(String.format(Locale.getDefault(),"%d",stats.views(selected)));
        value.setSelectAllOnFocus(true);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(date(selected)).setView(value)
                .setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();
        dialog.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            int n;
            try { n=Integer.parseInt(value.getText().toString()); }
            catch (NumberFormatException e) { n=-1; }
            if (n<0 || n>1000000) { value.setError("Enter 0 to 1,000,000"); return; }
            stats.correct(selected,n);
            dialog.dismiss();
            refresh();
        });
    }
}
