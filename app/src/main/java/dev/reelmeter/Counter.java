package dev.reelmeter;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

// All times are monotonic. A gap in observations must never become watch time.
final class Counter {
    interface Sink {
        void add(LocalDate day, long millis, int views, int sessions, long streak);
        default void completed(LocalDate date,long duration) {}
        default void movement(int millisOfDay, long elapsed, boolean fresh, long dwell) {}
        default void save(LocalDate day, long millis, int views, int sessions, long streak, Patterns patterns) {
            add(day,millis,views,sessions,streak);
        }
    }

    private final Sink sink;
    // Only positions, never Reel identifiers or screen content. Cleared on session exit.
    private final Set<Long> seen = new HashSet<>();
    private LocalDate day;
    private long last, streak, arrived;
    private long position, origin;
    private boolean indexed;
    private long lastScroll;
    private int direction;
    private boolean suspended;

    Counter(Sink sink) { this.sink = sink; }

    long sessionTime() { return streak; }
    int sessionViews() { return seen.size(); }

    void stop() {
        if (day != null) sink.completed(day,streak);
        day = null;
        seen.clear();
        indexed = suspended = false;
        direction = 0;
        position = 0;
        lastScroll = -1000;
        streak = 0;
    }

    // Ignore time spent in a comments/share panel but remember the current position.
    void suspend() { suspended = day != null; }

    // page = -1 if no index is available. dy is the signed vertical scroll delta.
    void observe(LocalDate today, long now, int page, int dy) {
        observe(today,now,page,dy,(int)(java.time.LocalTime.now().toNanoOfDay()/1_000_000));
    }

    void observe(LocalDate today, long now, int page, int dy, int millisOfDay) {
        if (suspended && today.equals(day)) {
            arrived += now-last;
            last = now;
            suspended = false;
        }
        boolean entering = !today.equals(day) || now - last > 3000;
        if (entering) {
            stop();
            day = today;
            arrived = now;
            last = now;
        }
        long elapsed = now - last;
        last = now;
        streak += elapsed;
        long outgoing = position;
        if (page >= 0 || dy != 0) move(now,page,dy,entering);
        // Count on arrival, even if the next page arrives in the same millisecond.
        // Time keeps accumulating when the user returns to a previously seen position.
        boolean fresh = seen.add(position);
        boolean changed = position != outgoing;
        if (fresh || elapsed > 0 || changed) {
            sink.add(day,elapsed,fresh ? 1 : 0,entering ? 1 : 0,streak);
            sink.movement(millisOfDay,elapsed,fresh,changed ? now-arrived : -1);
        }
        if (changed) arrived = now;
    }

    private void move(long now, int page, int dy, boolean entering) {
        int sign = Integer.signum(dy);
        boolean reversal = sign!=0 && direction!=0 && sign!=direction;
        boolean burst = now - lastScroll < 135 && !reversal;
        if (sign!=0) direction = sign;
        lastScroll = now;
        if (page >= 0) {
            // Indexed transitions are never debounced. Anchor a late first index to
            // the current position if it follows a delta from the same gesture.
            if (!indexed) {
                if (!entering && !burst && (page > 0 || dy < 0))
                    position += dy < 0 ? -1 : 1;
                origin = position - page;
                indexed = true;
            }
            position = origin + page;
        } else if (!entering && !burst) {
            // An unnumbered scroll may send many deltas during a single gesture.
            position += Integer.signum(dy);
        }
    }
}
