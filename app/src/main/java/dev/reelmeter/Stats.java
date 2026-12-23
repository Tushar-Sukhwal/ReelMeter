package dev.reelmeter;

import android.content.Context;
import android.content.SharedPreferences;
import java.time.LocalDate;

final class Stats implements Counter.Sink {
    final SharedPreferences prefs;
    private final Context app;
    static final String PAUSED = "paused";
    static final String OVERLAY = "overlay", LOG = "log";
    Stats(Context context) {
        app = context.getApplicationContext();
        prefs = context.getSharedPreferences("daily", Context.MODE_PRIVATE);
    }

    long get(LocalDate day, String key) { return prefs.getLong(day + key, 0); }

    long views(LocalDate day) { return Math.max(0,get(day,"views")+get(day,"adjust")); }

    void correct(LocalDate day, long count) {
        prefs.edit().putLong(day+"adjust",count-get(day,"views")).apply();
        HomeWidget.refresh(app);
    }

    @Override public void add(LocalDate day, long ms, int views, int sessions, long streak) {
        save(day,ms,views,sessions,streak,null);
    }

    @Override public void save(LocalDate day, long ms, int views, int sessions, long streak, Patterns patterns) {
        SharedPreferences.Editor edit = prefs.edit()
            .putLong(day + "time", get(day,"time") + ms)
            .putLong(day + "longest", Math.max(get(day,"longest"), streak));
        if (views > 0) edit.putLong(day + "views", get(day,"views") + views);
        if (sessions > 0) edit.putLong(day + "sessions", get(day,"sessions") + sessions);
        if (patterns != null && !patterns.empty()) {
            Patterns existing = Patterns.decode(prefs.getString(day+Patterns.KEY,null));
            existing.add(patterns);
            edit.putString(day+Patterns.KEY,existing.encode());
        }
        edit.apply();
        HomeWidget.refresh(app);
    }
}
