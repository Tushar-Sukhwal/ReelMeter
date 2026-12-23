package dev.reelmeter;

import java.time.LocalDate;

// All times are monotonic. A gap in observations must never become watch time.
final class Counter {
    interface Sink {
        void add(LocalDate day, long millis, int views, int sessions, long streak);
    }
    private final Sink sink;
    private LocalDate day;
    private long last, started, streak;
    private boolean counted;
    private int index = -1;
    private long lastScroll = -1000;

    Counter(Sink sink) { this.sink = sink; }

    void stop() {
        day = null;
        index = -1;
        lastScroll = -1000;
        streak = 0;
    }

    void observe(LocalDate today, long now, int page, boolean scroll) {
        if (!today.equals(day) || now - last > 3000) {
            stop();
            day = today;
            last = started = now;
            counted = false;
        }
        long elapsed = now - last;
        last = now;
        boolean newPage = false;
        if (scroll) {
            // Some Instagram versions omit page numbers. Group a burst into one swipe.
            newPage = page >= 0 && index >= 0 ? page != index : now - lastScroll >= 650;
            if (page >= 0) index = page;
            lastScroll = now;
        }
        if (!counted && now - started >= 1000) {
            long duration = now - started;
            sink.add(day, duration, 1, streak == 0 ? 1 : 0, streak + duration);
            streak += duration;
            counted = true;
        } else if (counted && elapsed > 0) {
            streak += elapsed;
            sink.add(day, elapsed, 0, 0, streak);
        }
        if (newPage) {
            started = now;
            counted = false;
        }
    }
}
