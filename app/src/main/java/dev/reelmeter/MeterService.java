package dev.reelmeter;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.time.LocalDate;
import java.util.ArrayDeque;

public final class MeterService extends AccessibilityService {
    private static final String IG = "com.instagram.android";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean scheduled;
    private final Runnable poll = () -> {
        scheduled = false;
        inspect(null);
    };

    private void schedule(long delay) {
        scheduled = true;
        handler.postDelayed(poll,delay);
    }
    private static MeterService connected;
    private Stats stats;
    private Counter counter;
    private Batch batch;
    private Badge badge;
    private long lastBreak;
    private Goals goals;
    private BatteryLog battery;
    private boolean watching, changed, covered;
    static boolean ready() { return connected != null; }
    private long nextCheck, nextSave;

    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) { stopCounting(); }
    };

    // The dashboard runs on the same main looper. Finish pending writes before reading or erasing.
    static void dashboardOpened() {
        if (connected != null) connected.stopCounting();
    }

    @Override protected void onServiceConnected() {
        stats = new Stats(this);
        batch = new Batch(stats);
        counter = new Counter(batch);
        badge = new Badge(this,stats.prefs);
        battery = new BatteryLog(this);
        registerReceiver(screen,new IntentFilter(Intent.ACTION_SCREEN_OFF));
        connected = this;
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (connected != this || !IG.equals(String.valueOf(event.getPackageName()))) return;
        if (stats.prefs.getBoolean(Stats.PAUSED,false)) return;
        changed = true;
        int type = event.getEventType();
        if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) nextCheck = 0;
        if (type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            // Content churn must not move the two-second deadline.
            long delay = nextCheck - SystemClock.elapsedRealtime();
            if (delay > 0) {
                if (!scheduled) schedule(delay);
                return;
            }
        }
        boolean motion = type == AccessibilityEvent.TYPE_VIEW_SCROLLED ||
                         type == AccessibilityEvent.TYPE_VIEW_SELECTED;
        inspect(motion ? event : null);
    }

    private void inspect(AccessibilityEvent event) {
        handler.removeCallbacks(poll);
        scheduled = false;
        long now = SystemClock.elapsedRealtime();
        if (stats.prefs.getBoolean(Stats.PAUSED,false) ||
            !getSystemService(PowerManager.class).isInteractive() ||
            getSystemService(KeyguardManager.class).isKeyguardLocked()) {
            stopCounting();
            return;
        }
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null || !IG.equals(String.valueOf(root.getPackageName()))) {
            stopCounting();
            return;
        }
        boolean overlay = stats.prefs.getBoolean(Stats.OVERLAY,true);
        boolean logging = stats.prefs.getBoolean(Stats.LOG,true);
        if (logging) battery.sample(now,false,overlay);
        AccessibilityNodeInfo source = event == null ? null : event.getSource();
        boolean knownPager = source != null && pager(name(source));
        // Reuse the last viewer classification during a scroll burst.
        if (event == null || now >= nextCheck || (knownPager && !watching) || (source!=null && Swipe.panel(name(source)))) {
            // On a static non-Reels screen only verify the foreground package.
            if (changed || covered) {
                if (logging) battery.scans++;
                int state = viewer(root);
                covered = state == -1;
                watching = !covered && (state == 1 || knownPager);
            }
            changed = false;
            nextCheck = now + 2000;
        }
        LocalDate day = LocalDate.now();
        if (logging && event != null) battery.scrolls++;
        if (watching) {
            record(counter,day,now,root,source,event);
            if (nextSave == 0) nextSave = now + 30_000;
            if (now >= nextSave) {
                batch.flush();
                nextSave = now + 30_000;
            }
        } else if (covered) {
            counter.suspend();
            batch.flush();
        } else {
            finishViewer();
        }
        if (goals == null) goals = new Goals(stats.prefs);
        long views = stats.views(day) + batch.pending(day);
        long ms = stats.get(day,"time") + batch.pendingTime(day);
        if (watching) {
            long session = counter.sessionTime();
            if (session < lastBreak) lastBreak = 0;
            if (goals.due(stats.prefs,day,views,ms)) remind("Daily Reel limit reached");
            else if (goals.breakMinutes > 0 && session-lastBreak >= goals.breakMinutes*60000L) {
                lastBreak = session;
                remind("Time for a break?");
            }
        }
        if (overlay && (watching || !stats.prefs.getBoolean(Badge.ONLY,true)))
            badge.show(goals,views,ms,counter.sessionViews(),counter.sessionTime());
        else badge.hide();
        if (watching || covered || (overlay && !stats.prefs.getBoolean(Badge.ONLY,true)) || logging)
            schedule(Math.max(1,nextCheck - SystemClock.elapsedRealtime()));
    }

    static void record(Counter counter, LocalDate day, long now, AccessibilityNodeInfo root,
                       AccessibilityNodeInfo source, AccessibilityEvent event) {
        int page = -1, dy = 0;
        if (source != null && event != null) {
            int dx = 0;
            if (android.os.Build.VERSION.SDK_INT >= 28) {
                dx = event.getScrollDeltaX();
                dy = event.getScrollDeltaY();
                // Android uses -1 for missing scroll deltas.
                if (dx == -1) dx = 0;
                if (dy == -1) dy = 0;
            }
            if (reelMovement(root,source,event,dx,dy)) {
                page = event.getEventType() == AccessibilityEvent.TYPE_VIEW_SELECTED
                        ? event.getCurrentItemIndex() : event.getFromIndex();
            } else {
                dy = 0;
            }
        }
        counter.observe(day,now,page,dy);
    }

    private static boolean reelMovement(AccessibilityNodeInfo root, AccessibilityNodeInfo source,
                                        AccessibilityEvent event, int dx, int dy) {
        String id = name(source);
        boolean knownPager = pager(id);
        String type = String.valueOf(source.getClassName());
        boolean list = type.contains("ViewPager") || type.contains("RecyclerView") ||
                type.contains("ListView");
        if (!knownPager && !list) return false;
        Rect screen = new Rect(), area = new Rect();
        root.getBoundsInScreen(screen);
        source.getBoundsInScreen(area);
        boolean full = screen.height() > 0 && screen.width() > 0 &&
                area.height() >= screen.height() * .75 && area.width() >= screen.width() * .85;
        AccessibilityNodeInfo.CollectionInfo grid = source.getCollectionInfo();
        boolean horizontal = (event.getMaxScrollX() > 0 && event.getMaxScrollY() <= 0)
                || (grid != null && grid.getColumnCount() > 1 && grid.getRowCount() <= 1);
        boolean vertical = (event.getMaxScrollY() > 0 && event.getMaxScrollX() <= 0)
                || (grid != null && grid.getRowCount() > 1 && grid.getColumnCount() <= 1);
        return Swipe.accepted(id,knownPager,full,vertical,horizontal,dx,dy);
    }

    private static String name(AccessibilityNodeInfo node) {
        String id = node.getViewIdResourceName();
        return id == null ? "" : id.substring(id.lastIndexOf('/') + 1);
    }

    private static boolean pager(String id) {
        return id.equals("clips_viewer_view_pager") || id.equals("clips_viewer_pager")
            || id.equals("clips_viewer_recycler_view") || id.equals("reels_viewer_pager");
    }

    static int viewer(AccessibilityNodeInfo root) {
        ArrayDeque<AccessibilityNodeInfo> queue = new ArrayDeque<>();
        queue.add(root);
        boolean like = false, comment = false, viewer = false;
        for (int budget = 240; budget > 0 && !queue.isEmpty(); budget--) {
            AccessibilityNodeInfo node = queue.remove();
            if (node.isVisibleToUser()) {
                String id = name(node);
                if (Swipe.panel(id)) return -1;
                if (id.equals("clips_tab") && node.isSelected()) viewer = true;
                if (pager(id) || id.equals("clips_viewer_root") ||
                    id.equals("clips_viewer_video_layout") || id.equals("clips_viewer_container"))
                    viewer = true;
                like |= id.equals("clips_viewer_like_button");
                comment |= id.equals("clips_viewer_comment_button");
                if (like && comment) viewer = true;
            }
            for (int i = 0; i < node.getChildCount() && queue.size() < budget; i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                if (child != null) queue.add(child);
            }
        }
        return viewer ? 1 : 0;
    }

    private void remind(String message) {
        android.widget.Toast.makeText(this,message,android.widget.Toast.LENGTH_LONG).show();
        if (stats.prefs.getBoolean("vibrate",false)) {
            android.os.Vibrator vibrator = getSystemService(android.os.Vibrator.class);
            if (vibrator != null && vibrator.hasVibrator())
                vibrator.vibrate(android.os.VibrationEffect.createOneShot(150,
                        android.os.VibrationEffect.DEFAULT_AMPLITUDE));
        }
    }

    @Override public void onConfigurationChanged(android.content.res.Configuration config) {
        super.onConfigurationChanged(config);
        if (badge != null) badge.hide();
    }

    private void finishViewer() {
        lastBreak = 0;
        counter.stop();
        batch.flush();
        nextSave = 0;
        watching = false;
    }

    private void stopCounting() {
        handler.removeCallbacks(poll);
        scheduled = false;
        if (stats == null) return;
        covered = false;
        nextCheck = 0;
        goals = null;
        badge.hide();
        finishViewer();
        battery.sample(SystemClock.elapsedRealtime(),true,stats.prefs.getBoolean(Stats.OVERLAY,true));
    }

    @Override public void onInterrupt() { stopCounting(); }

    private void disconnect() {
        if (connected != this) return;
        stopCounting();
        unregisterReceiver(screen);
        connected = null;
    }

    @Override public boolean onUnbind(Intent intent) {
        disconnect();
        return super.onUnbind(intent);
    }

    @Override public void onDestroy() {
        disconnect();
        super.onDestroy();
    }
}
