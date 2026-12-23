package dev.reelmeter;

import java.time.LocalDate;

final class Batch implements Counter.Sink {
    private final Counter.Sink storage;
    private LocalDate day;
    private final Patterns patterns = new Patterns();

    @Override public void completed(LocalDate date,long duration) {
        if (day==null) day=date;
        patterns.completed(duration);
    }

    @Override public void movement(int millisOfDay, long elapsed, boolean fresh, long dwell) {
        patterns.observe(millisOfDay,elapsed,fresh,dwell);
    }
    private long time, longest;
    private int views, sessions;

    Batch(Counter.Sink storage) { this.storage = storage; }

    @Override public void add(LocalDate date, long ms, int count, int starts, long streak) {
        if (!date.equals(day)) flush();
        day = date;
        time += ms;
        views += count;
        sessions += starts;
        longest = Math.max(streak, longest);
    }

    int pending(LocalDate date) { return date.equals(day) ? views : 0; }

    long pendingTime(LocalDate date) { return date.equals(day) ? time : 0; }

    void flush() {
        if (day == null) return;
        storage.save(day,time,views,sessions,longest,patterns);
        patterns.reset();
        day = null;
        views = sessions = 0;
        time = longest = 0;
    }
}
