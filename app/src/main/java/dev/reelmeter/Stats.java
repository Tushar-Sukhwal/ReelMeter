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
        LegacyHistory.migrate(prefs);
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

    Platform platform=Platform.INSTAGRAM;

    long detected(Platform platform,LocalDate day,String key) {
        String local=platform.prefix+day;
        if (platform==Platform.INSTAGRAM && !prefs.contains(local+"views")) return get(day,key);
        return prefs.getLong(local+key,0);
    }

    @Override public void save(LocalDate day, long ms, int views, int sessions, long streak, Patterns patterns) {
        SharedPreferences.Editor edit=prefs.edit();
        String instagram=Platform.INSTAGRAM.prefix+day;
        boolean split=prefs.contains(instagram+"views");
        if (!split && platform!=Platform.INSTAGRAM) {
            // Before a day's first non-Instagram write, preserve its original measurements.
            for (String key : new String[]{"views","time","sessions","longest"})
                edit.putLong(instagram+key,get(day,key));
            edit.putString(instagram+Patterns.KEY,prefs.getString(day+Patterns.KEY,null));
            edit.putBoolean("mixed",true);
            split=true;
        }
        if (split) accumulate(edit,platform.prefix+day,ms,views,sessions,streak,patterns);
        accumulate(edit,day.toString(),ms,views,sessions,streak,patterns);
        edit.apply();
        HomeWidget.refresh(app);
    }

    private void accumulate(SharedPreferences.Editor edit,String base,long ms,int views,
                            int sessions,long streak,Patterns patterns) {
        edit.putLong(base+"time",prefs.getLong(base+"time",0)+ms);
        edit.putLong(base+"longest",Math.max(prefs.getLong(base+"longest",0),streak));
        if (views>0) edit.putLong(base+"views",prefs.getLong(base+"views",0)+views);
        if (sessions>0) edit.putLong(base+"sessions",prefs.getLong(base+"sessions",0)+sessions);
        if (patterns!=null && !patterns.empty()) {
            Patterns existing=Patterns.decode(prefs.getString(base+Patterns.KEY,null));
            existing.add(patterns);
            edit.putString(base+Patterns.KEY,existing.encode());
        }
    }
}
