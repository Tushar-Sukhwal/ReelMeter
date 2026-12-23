package dev.reelmeter;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.widget.RemoteViews;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Launcher widgets only read persisted totals. They never start the accessibility service. */
public class HomeWidget extends AppWidgetProvider {
    public static final class Week extends HomeWidget {}

    static ComponentName provider(Context context, boolean week) {
        return new ComponentName(context,week ? Week.class : HomeWidget.class);
    }

    static void refresh(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        if (manager == null) return;
        for (boolean week : new boolean[]{false,true}) {
            int[] ids = manager.getAppWidgetIds(provider(context,week));
            if (ids.length>0) manager.updateAppWidget(ids,content(context,week,LocalDate.now()));
        }
    }

    @Override public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        manager.updateAppWidget(ids,content(context,this instanceof Week,LocalDate.now()));
    }

    static RemoteViews content(Context context, boolean week, LocalDate today) {
        SharedPreferences prefs = context.getSharedPreferences("daily",Context.MODE_PRIVATE);
        long count = 0, ms = 0;
        for (int i=0;i<(week ? 7 : 1);i++) {
            LocalDate date = today.minusDays(i);
            count += Math.max(0,prefs.getLong(date+"views",0)+prefs.getLong(date+"adjust",0));
            ms += prefs.getLong(date+"time",0);
        }
        RemoteViews view = new RemoteViews(context.getPackageName(),R.layout.home_widget);
        String date = today.format(DateTimeFormatter.ofPattern("d MMM",Locale.getDefault()));
        view.setTextViewText(R.id.range,(week ? "7 days  ·  " : "Today  ·  ")+date);
        view.setTextViewText(R.id.count,count+(count==1 ? " Reel" : " Reels"));
        String time = ms>=3600000 ? ms/3600000+"h "+ms/60000%60+"m" : ms/60000+"m "+ms/1000%60+"s";
        view.setTextViewText(R.id.elapsed,time+(prefs.getBoolean(Stats.PAUSED,false) ? "  ·  Paused" : " on screen"));
        Intent intent = new Intent(context,MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        view.setOnClickPendingIntent(R.id.widget,PendingIntent.getActivity(context,1,intent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        return view;
    }
}
