package dev.reelmeter;

import android.content.SharedPreferences;

enum Widget {
    TODAY("Today"), TOTALS("All-time totals"), HEATMAP("Activity heatmap"),
    TREND("Trends"), SESSIONS("Session details"), WEEKDAYS("By weekday"),
    RECORDS("Busiest days"), HOURS("Hourly activity"), SWIPES("Swipe habits"),
    COMPARISON("Week over week"), OUTLOOK("Yearly estimate"), APPS("By app");

    final String label;
    Widget(String label) { this.label = label; }
    static java.util.List<Widget> ordered(SharedPreferences prefs) {
        java.util.List<Widget> result=new java.util.ArrayList<>(java.util.Arrays.asList(values()));
        result.sort(java.util.Comparator.comparingInt(w -> prefs.getInt("rank"+w.name(),w.ordinal())));
        if (!prefs.contains("rankAPPS")) {
            result.remove(APPS);
            result.add(result.indexOf(TOTALS)+1,APPS);
        }
        return result;
    }

    static void move(SharedPreferences prefs,Widget source,Widget target) {
        java.util.List<Widget> items=ordered(prefs);
        int index=items.indexOf(target);
        items.remove(source);
        items.add(index,source);
        SharedPreferences.Editor e=prefs.edit();
        for (int i=0;i<items.size();i++) e.putInt("rank"+items.get(i).name(),i);
        e.apply();
    }

    String key() { return "show_" + name(); }
    boolean visible(SharedPreferences prefs) { return prefs.getBoolean(key(),true); }
}
