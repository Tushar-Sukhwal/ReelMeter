package dev.reelmeter;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

final class ReportImage {
    static Bitmap draw(Screen ui,LocalDate from,LocalDate end,History selected) {
        Bitmap result=Bitmap.createBitmap(1080,1200,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(result);
        Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
        int lime=0xffcdfa82, pale=0xffdcf1e7;
        c.drawColor(0xff0c3732);
        ink.setColor(lime);
        for (int i=0;i<3;i++) c.drawRoundRect(78+i*21,114-i*15,91+i*21,137,5,5,ink);
        ink.setTextSize(46);
        ink.setTypeface(Typeface.DEFAULT_BOLD);
        c.drawText("Reel Meter",164,135,ink);
        ink.setTextSize(40);
        ink.setTypeface(Typeface.DEFAULT);
        ink.setColor(pale);
        c.drawText(ui.date(from)+" – "+ui.date(end),78,235,ink);
        History.Totals t=selected.all;
        ink.setColor(lime);
        ink.setTypeface(Typeface.DEFAULT_BOLD);
        ink.setTextSize(112);
        String total=ui.number(t.views)+(t.views==1 ? " view" : " views");
        if (ink.measureText(total)>920) ink.setTextSize(112*920/ink.measureText(total));
        c.drawText(total,76,405,ink);
        ink.setColor(0xffffffff);
        ink.setTextSize(52);
        c.drawText(ui.duration(t.time)+" on screen",78,495,ink);
        ink.setTextSize(36);
        ink.setTypeface(Typeface.DEFAULT);
        ink.setColor(pale);
        c.drawText(ui.number(t.sessions)+" sessions   ·   "+ui.duration(t.perReel())+" per view",78,565,ink);
        long max=Math.max(1,selected.day(selected.peak(History.Metric.VIEWS)).views);
        ink.setTextAlign(Paint.Align.CENTER);
        for(int i=0;i<7;i++) {
            LocalDate day=from.plusDays(i);
            if (day.isAfter(end)) break;
            long n=selected.day(day).views;
            int x=135+135*i;
            float y=985-245f*n/max;
            ink.setColor(n==max ? lime : 0xff7fcab0);
            c.drawRoundRect(x-43,y-6,x+43,985,10,10,ink);
            ink.setTextSize(29);
            c.drawText(day.format(DateTimeFormatter.ofPattern("EEE")),x,1046,ink);
            ink.setTextSize(n>99999 ? 19 : 30);
            c.drawText(ui.number(n),x,y-29,ink);
        }
        ink.setTextSize(28);
        ink.setColor(pale);
        c.drawText((ui.source==null ? "Daily views" : ui.source.label)+"  •  On-device estimates",540,1145,ink);
        return result;
    }
}
