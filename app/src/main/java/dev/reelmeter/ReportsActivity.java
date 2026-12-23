package dev.reelmeter;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

public final class ReportsActivity extends Screen {
    private int period;
    private LocalDate anchor;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        anchor = state==null ? LocalDate.now() : LocalDate.ofEpochDay(state.getLong("anchor"));
        if (state!=null) period=state.getInt("period");
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putLong("anchor",anchor.toEpochDay());
        out.putInt("period",period);
    }

    private LocalDate start() {
        if (period==0) return anchor.minusDays(anchor.getDayOfWeek().getValue()-1);
        return period==1 ? anchor.withDayOfMonth(1) : anchor.withDayOfYear(1);
    }

    private LocalDate shift(int n) {
        return period==0 ? start().plusWeeks(n) :
                period==1 ? start().plusMonths(n) : start().plusYears(n);
    }

    private void jump(LocalDate date) {
        anchor=date.isAfter(today) ? today : date;
        refresh();
        scroll.scrollTo(0,0);
    }

    @Override void render() {
        LinearLayout header=box(page,true,0,0);
        icon(header,R.drawable.back,"Back",this::finish);
        label(header,source==null ? "Your reports" : source.label,23,INK,true).setLayoutParams(flex());
        icon(header,R.drawable.calendar,"Pick a date",() -> new DatePickerDialog(this,
                (v,y,m,d) -> jump(LocalDate.of(y,m+1,d)),anchor.getYear(),anchor.getMonthValue()-1,
                anchor.getDayOfMonth()).show());
        LinearLayout controls=card();
        Charts.tabs(this,controls,new String[]{"Week","Month","Year"},period,i -> {
            period=i;
            jump(anchor);
        });
        LocalDate from=start(), next=shift(1), end=next.isAfter(today) ? today : next.minusDays(1);
        LinearLayout nav=box(controls,true,0,0);
        icon(nav,R.drawable.prev,"Previous period",() -> jump(shift(-1)));
        label(nav,date(from)+" – "+date(end),14,INK,true).setLayoutParams(flex());
        if (!next.isAfter(today)) icon(nav,R.drawable.next,"Next period",() -> jump(next));
        History selected=history.slice(from,end);
        History.Totals t=selected.all;
        if (t.days==0) {
            label(controls,"No activity recorded for these dates.",15,MUTED,false);
            button(controls,"Return to today",MINT,GREEN,() -> jump(today));
            return;
        }
        LinearLayout hero=box(page,false,INK,20);
        label(hero,number(t.views)+" views",32,LIME,true);
        label(hero,duration(t.time)+" on screen",21,WHITE,true);
        space(hero,12);
        label(hero,t.days+" active days  ·  "+number(t.sessions)+" sessions",14,MINT,false);
        label(hero,String.format(Locale.getDefault(),"%.1f views per minute  ·  %s per view",
                t.time==0 ? 0 : 60000.0*t.views/t.time,duration(t.perReel())),14,MINT,false);

        LinearLayout insights=card();
        title(insights,"Your patterns");
        long weekday=0,weekend=0;
        int work=0,off=0;
        LocalDate low=null,high=null;
        for (LocalDate d : selected.dates()) {
            long ms=selected.day(d).time;
            if (d.getDayOfWeek().getValue()>5) { weekend+=ms; off++; }
            else { weekday+=ms; work++; }
            if (low==null || selected.day(low).time>ms) low=d;
            if (high==null || selected.day(high).time<ms) high=d;
        }
        if (off>0 && work>0) {
            line(insights,"Average screen time on active days was "+duration(weekend/off)+
                    " on weekends and "+duration(weekday/work)+" on weekdays.");
        }
        Patterns p=selected.patterns(from,end);
        int peak=0;
        long night=0, total=0;
        for(int i=0;i<24;i++) {
            if (p.time(i)>p.time(peak)) peak=i;
            total+=p.time(i);
            if (i>=22 || i<6) night+=p.time(i);
        }
        if (total>0) {
            line(insights,String.format(Locale.getDefault(),"Your busiest hour started at %02d:00. You spent %s between 10 pm and 6 am (%d%% of timed activity).",peak,duration(night),Math.round(100.0*night/total)));
        }
        if (p.swipes()>0) line(insights,Math.round(100.0*p.quick()/p.swipes())+"% of swipes came within 3 seconds.");
        line(insights,"Lowest recorded day  ·  "+date(low)+"  ·  "+duration(selected.day(low).time));
        line(insights,"Highest recorded day  ·  "+date(high)+"  ·  "+duration(selected.day(high).time));
        if (period==0) button(page,"Save or share week image",MINT,GREEN,() ->
                new android.app.AlertDialog.Builder(this).setTitle("Save weekly image?")
                        .setMessage("The image includes the selected report name, dates, daily counts and weekly totals. Choose a private local folder. You can share it after saving.")
                        .setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w) -> {
                            android.content.Intent save=new android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT)
                                    .setType("image/png").addCategory(android.content.Intent.CATEGORY_OPENABLE)
                                    .putExtra(android.content.Intent.EXTRA_LOCAL_ONLY,true)
                                    .putExtra(android.content.Intent.EXTRA_TITLE,filePrefix()+from+".png");
                            try { startActivityForResult(save,53); }
                            catch(android.content.ActivityNotFoundException e) { notice("File picker unavailable"); }
                        }).show());
        comparison(from,end,t);
        sessions(p,t);
    }

    private void notice(String text) {
        android.widget.Toast.makeText(this,text,android.widget.Toast.LENGTH_LONG).show();
    }

    @Override protected void onActivityResult(int request,int result,android.content.Intent data) {
        super.onActivityResult(request,result,data);
        if (request!=53 || result!=RESULT_OK || data==null || data.getData()==null ||
                !"content".equals(data.getData().getScheme())) return;
        android.net.Uri uri=data.getData();
        LocalDate first=start(), end=shift(1).isAfter(LocalDate.now()) ? LocalDate.now() : shift(1).minusDays(1);
        History source=snapshot().slice(first,end);
        if (source.all.days==0) return;
        new Thread(() -> {
            try (java.io.OutputStream out=getContentResolver().openOutputStream(uri,"wt")) {
                if (out==null || !ReportImage.draw(this,first,end,source)
                        .compress(android.graphics.Bitmap.CompressFormat.PNG,100,out)) throw new java.io.IOException();
            } catch (java.io.IOException | RuntimeException e) {
                runOnUiThread(() -> notice("Image could not be saved"));
                return;
            }
            runOnUiThread(() -> {
                if (isDestroyed() || isFinishing()) return;
                new android.app.AlertDialog.Builder(this).setTitle("Image saved")
                        .setNegativeButton("Done",null).setPositiveButton("Share…",(d,w) -> {
                            android.content.Intent send=new android.content.Intent(android.content.Intent.ACTION_SEND)
                                    .setType("image/png").putExtra(android.content.Intent.EXTRA_STREAM,uri)
                                    .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                            startActivity(android.content.Intent.createChooser(send,"Share weekly report"));
                        }).show();
            });
        }).start();
    }

    private void line(LinearLayout parent,String text) {
        space(parent,12);
        label(parent,text,15,INK,false);
    }

    private void comparison(LocalDate from,LocalDate end,History.Totals t) {
        LinearLayout panel=card();
        title(panel,"Compared with last "+new String[]{"week","month","year"}[period]);
        LocalDate before=shift(-1);
        long days=ChronoUnit.DAYS.between(from,end)+1;
        LocalDate until=before.plusDays(days-1);
        if (!end.isBefore(shift(1).minusDays(1)) || !until.isBefore(from)) until=from.minusDays(1);
        History.Totals old=history.between(before,until);
        if (old.days==0) {
            line(panel,"No recorded activity in the previous period.");
            return;
        }
        label(panel,date(before)+" – "+date(until),13,MUTED,false);
        line(panel,number(t.views)+" views vs. "+number(old.views)+" previously.");
        line(panel,duration(t.time)+" on screen vs. "+duration(old.time)+" previously.");
        long difference=old.time/old.days*t.days-t.time;
        line(panel,duration(Math.abs(difference))+(difference>=0 ? " saved" : " extra")+
                " compared with the previous average per active day across "+t.days+" active days.");
    }

    private void sessions(Patterns p,History.Totals t) {
        LinearLayout panel=card();
        title(panel,"Session lengths");
        label(panel,"Average "+duration(t.perSession())+"  ·  Longest "+duration(t.longest),14,MUTED,false);
        long count=0;
        for(int i=0;i<4;i++) count+=p.sessions(i);
        if (count==0) { line(panel,"Length groups start with sessions completed in v1.7."); return; }
        String[] labels={"Under 1 minute","1 to <5 minutes","5 to <15 minutes","15 minutes or more"};
        for(int i=0;i<4;i++) {
            space(panel,12);
            LinearLayout row=box(panel,true,0,0);
            label(row,labels[i],14,INK,false).setLayoutParams(flex());
            label(row,number(p.sessions(i)),14,GREEN,true);
            space(panel,4);
            LinearLayout bar=box(panel,true,0,0);
            bar.setWeightSum(1);
            bar.setBackground(shape(SOFT,6));
            View fill=new View(this);
            fill.setBackground(shape(GREEN,6));
            bar.addView(fill,new LinearLayout.LayoutParams(0,dp(9),(float)p.sessions(i)/count));
        }
    }
}
