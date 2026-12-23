package dev.reelmeter;

import android.content.Context;
import android.content.SharedPreferences;
import java.time.LocalDate;

final class Stats implements Counter.Sink {
    final SharedPreferences prefs;
    static final String PAUSED = "paused";
    static final String OVERLAY = "overlay", LOG = "log";
    Stats(Context context) {
        prefs = context.getSharedPreferences("daily", Context.MODE_PRIVATE);
    }

    long get(LocalDate day, String key) { return prefs.getLong(day + key, 0); }

    @Override public void add(LocalDate day, long ms, int views, int sessions, long streak) {
        SharedPreferences.Editor edit = prefs.edit()
            .putLong(day + "time", get(day,"time") + ms)
            .putLong(day + "longest", Math.max(get(day,"longest"), streak));
        if (views > 0) edit.putLong(day + "views", get(day,"views") + views);
        if (sessions > 0) edit.putLong(day + "sessions", get(day,"sessions") + sessions);
        edit.apply();
    }
}
