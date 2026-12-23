package dev.reelmeter;

import android.content.SharedPreferences;

enum Widget {
    TODAY("Today"), TOTALS("All-time totals"), HEATMAP("Activity heatmap"),
    TREND("Trends"), SESSIONS("Session details"), WEEKDAYS("By weekday"),
    RECORDS("Busiest days");

    final String label;
    Widget(String label) { this.label = label; }
    String key() { return "show_" + name(); }
    boolean visible(SharedPreferences prefs) { return prefs.getBoolean(key(),true); }
}
