package dev.reelmeter;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;

/** Per-day aggregate. The first 24 bins store arrivals, then 24 bins of screen milliseconds. */
final class Patterns {
    static final String KEY = "patterns";
    static final int QUICK_MS = 3000;
    private static final int SWIPES = 48, QUICK = 49, WAIT = 50;
    private final long[] bins = new long[55];

    void completed(long duration) {
        int bucket = duration < 60000 ? 0 : duration < 300000 ? 1 : duration < 900000 ? 2 : 3;
        bins[51+bucket]++;
    }
    long sessions(int bucket) { return bins[51+bucket]; }
    long views(int hour) { return bins[hour]; }
    long time(int hour) { return bins[24+hour]; }
    long swipes() { return bins[SWIPES]; }
    long quick() { return bins[QUICK]; }
    long average() { return swipes()==0 ? 0 : bins[WAIT]/swipes(); }
    boolean empty() {
        for (long bin : bins) if (bin > 0) return false;
        return true;
    }
    void reset() { Arrays.fill(bins,0); }

    void observe(int millisOfDay, long elapsed, boolean fresh, long dwell) {
        int hour = millisOfDay/3600000;
        if (fresh) bins[hour]++;
        long current = hour == 0 ? elapsed : Math.min(elapsed,millisOfDay%3600000);
        bins[24+hour] += current;
        if (current < elapsed) bins[24+hour-1] += elapsed-current;
        if (dwell >= 0) {
            bins[SWIPES]++;
            if (dwell < QUICK_MS) bins[QUICK]++;
            bins[WAIT] += dwell;
        }
    }

    void add(Patterns other) {
        for (int i=0; i<bins.length; i++) bins[i] += other.bins[i];
    }

    String encode() {
        StringBuilder result = new StringBuilder();
        for (long bin : bins) {
            if (result.length()>0) result.append(',');
            result.append(bin);
        }
        return result.toString();
    }

    static Patterns decode(String data) {
        Patterns p = new Patterns();
        if (data == null) return p;
        String[] parts = data.split(",",-1);
        if (parts.length != 51 && parts.length != p.bins.length) throw new IllegalArgumentException("Invalid daily bins");
        for (int i=0; i<parts.length; i++) {
            long v = Long.parseLong(parts[i]);
            if (v < 0 || v > 1_000_000_000L) throw new IllegalArgumentException("Invalid total");
            p.bins[i] = v;
        }
        if (p.quick()>p.swipes()) throw new IllegalArgumentException("Invalid skips");
        return p;
    }

    static long annualMillis(History history, LocalDate today) {
        if (history.first()==null || !history.first().isBefore(today)) return -1;
        LocalDate from = history.first().isAfter(today.minusDays(30)) ? history.first() : today.minusDays(30);
        return Math.round(history.between(from,today.minusDays(1)).time*365.0 /
                ChronoUnit.DAYS.between(from,today));
    }
}
