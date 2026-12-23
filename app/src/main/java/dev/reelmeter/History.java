package dev.reelmeter;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

/** One snapshot of the existing daily preferences. No per-Reel records are needed. */
final class History {
    enum Metric {
        VIEWS("Views"), TIME("Time"), SESSIONS("Sessions");
        final String label;
        Metric(String label) { this.label = label; }
    }

    static final class Totals {
        final long views, time, sessions, longest;
        final int days;

        Totals(long views, long time, long sessions, long longest, int days) {
            this.views = views;
            this.time = time;
            this.sessions = sessions;
            this.longest = longest;
            this.days = days;
        }

        long value(Metric metric) {
            switch (metric) {
                case VIEWS: return views;
                case TIME: return time;
                default: return sessions;
            }
        }

        Totals plus(Totals other) {
            return new Totals(views + other.views, time + other.time, sessions + other.sessions,
                    Math.max(longest, other.longest), days + other.days);
        }

        long perReel() { return views == 0 ? 0 : time / views; }
        long perSession() { return sessions == 0 ? 0 : time / sessions; }
    }

    static final Totals EMPTY = new Totals(0,0,0,0,0);
    private final NavigableMap<LocalDate,Totals> days = new TreeMap<>();
    private final NavigableMap<LocalDate,Patterns> patterns = new TreeMap<>();
    final Totals all;

    History(Map<String,?> prefs) {
        for (String key : prefs.keySet()) {
            if (key.length() != 15 || !key.endsWith("views")) continue;
            String prefix = key.substring(0,10);
            long count = read(prefs,key);
            if (count <= 0) continue;
            try {
                Object delta = prefs.get(prefix+"adjust");
                if (delta instanceof Long adjustment) count = Math.max(0,count+adjustment);
                days.put(LocalDate.parse(prefix),new Totals(count,read(prefs,prefix+"time"),
                        read(prefs,prefix+"sessions"),read(prefs,prefix+"longest"),1));
                Object stored = prefs.get(prefix+Patterns.KEY);
                if (stored instanceof String encoded)
                    patterns.put(LocalDate.parse(prefix),Patterns.decode(encoded));
            } catch (DateTimeParseException ignored) {
                // Never put unrelated settings or unvalidated keys in the export.
            }
        }
        all = sum(days);
    }

    private static long read(Map<String,?> prefs, String key) {
        Object value = prefs.get(key);
        return value instanceof Long ? Math.max(0,(Long)value) : 0;
    }

    private static Totals sum(Map<LocalDate,Totals> data) {
        Totals result = EMPTY;
        for (Totals day : data.values()) result = result.plus(day);
        return result;
    }

    LocalDate first() { return days.isEmpty() ? null : days.firstKey(); }

    Totals day(LocalDate date) { return days.getOrDefault(date,EMPTY); }

    Totals between(LocalDate start, LocalDate end) {
        return sum(days.subMap(start,true,end,true));
    }

    Patterns patterns(LocalDate from, LocalDate to) {
        Patterns result = new Patterns();
        for (Patterns p : patterns.subMap(from,true,to,true).values()) result.add(p);
        return result;
    }

    Iterable<LocalDate> dates() { return days.navigableKeySet(); }
    Patterns details(LocalDate day) { return patterns.get(day); }

    History slice(LocalDate start, LocalDate end) {
        return new History(this,start,end);
    }

    private History(History source, LocalDate start, LocalDate end) {
        days.putAll(source.days.subMap(start,true,end,true));
        patterns.putAll(source.patterns.subMap(start,true,end,true));
        all = sum(days);
    }

    Totals[] weekdays() {
        Totals[] result = new Totals[7];
        java.util.Arrays.fill(result,EMPTY);
        days.forEach((date,total) -> {
            int i = date.getDayOfWeek().getValue() - 1;
            result[i] = result[i].plus(total);
        });
        return result;
    }

    LocalDate peak(Metric metric) {
        LocalDate best = null;
        for (Map.Entry<LocalDate,Totals> entry : days.entrySet()) {
            if (best == null || entry.getValue().value(metric) >= day(best).value(metric))
                best = entry.getKey();
        }
        return best;
    }

    // Monday starts a column. Page zero ends with the week containing today.
    static LocalDate pageStart(LocalDate today, int page) {
        return today.minusDays(today.getDayOfWeek().getValue()-1).minusWeeks(12L+13L*page);
    }

    // The same colour means the same range on every calendar page.
    static int intensity(long value, long max) {
        if (value <= 0 || max <= 0) return 0;
        return Math.min(4,(int)Math.ceil(4.0*value/max));
    }

    String csv() { return export(false); }
    String detailedCsv() { return export(true); }

    private String export(boolean detailed) {
        StringBuilder out = new StringBuilder("date,reels,screen_time_ms,sessions,longest_session_ms,"
                + "avg_reel_ms,avg_session_ms");
        if (detailed) {
            for (int h=0;h<24;h++) out.append(",reels_hour_").append(h);
            for (int h=0;h<24;h++) out.append(",ms_hour_").append(h);
            out.append(",swipes,quick_skips,total_wait_ms");
        }
        out.append("\r\n");
        days.forEach((date,t) -> {
            out.append(date).append(',').append(t.views).append(',')
                    .append(t.time).append(',').append(t.sessions).append(',').append(t.longest)
                    .append(',').append(t.perReel()).append(',').append(t.perSession());
            if (detailed) {
                Patterns data = patterns.get(date);
                if (data == null) {
                    for (int i=0;i<51;i++) out.append(',');
                } else {
                    String encoded = data.encode();
                    int end = 0;
                    for (int i=0; i<51; i++) end = encoded.indexOf(',',end)+1;
                    out.append(',').append(encoded,0,end-1);
                }
            }
            out.append("\r\n");
        });
        return out.toString();
    }
}
