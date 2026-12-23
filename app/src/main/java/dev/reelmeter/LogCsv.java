package dev.reelmeter;

import java.util.Map;

final class LogCsv {
    static final int LIMIT = 512;
    private static final String HEADER = "interval_ms,phone_start_pct,phone_end_pct,"
        + "phone_start_uah,phone_end_uah,charging_start,charging_end,"
        + "meter_cpu_ms,viewer_scans,scroll_events,overlay_enabled";

    static String render(Map<String,?> data) {
        long n = data.containsKey("next") ? (Long)data.get("next") : 0;
        StringBuilder csv = new StringBuilder(HEADER).append("\r\n");
        for (long i=Math.max(0,n-LIMIT); i<n; i++)
            csv.append(data.get("row" + i%LIMIT)).append("\r\n");
        return csv.toString();
    }
}
