package dev.reelmeter;

import java.time.LocalDate;

final class Batch implements Counter.Sink {
    private final Counter.Sink storage;
    private LocalDate day;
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
        storage.add(day, time, views, sessions, longest);
        day = null;
        views = sessions = 0;
        time = longest = 0;
    }
}
