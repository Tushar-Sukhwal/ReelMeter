package dev.reelmeter;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.Intent;
import android.graphics.Rect;
import android.content.SharedPreferences;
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
    private final Runnable poll = () -> inspect(null);
    private Stats stats;
    private Counter counter;
    private long nextCheck;
    private final SharedPreferences.OnSharedPreferenceChangeListener changes = (p, key) -> {
        if (key == null || Stats.PAUSED.equals(key)) stopCounting();
    };

    @Override protected void onServiceConnected() {
        stats = new Stats(this);
        counter = new Counter(stats);
        stats.prefs.registerOnSharedPreferenceChangeListener(changes);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (!IG.equals(String.valueOf(event.getPackageName()))) return;
        int type = event.getEventType();
        boolean motion = type == AccessibilityEvent.TYPE_VIEW_SCROLLED ||
                         type == AccessibilityEvent.TYPE_VIEW_SELECTED;
        long delay = nextCheck - SystemClock.elapsedRealtime();
        if (!motion && delay > 0) {
            handler.removeCallbacks(poll);
            handler.postDelayed(poll, delay);
            return;
        }
        inspect(motion ? event : null);
    }

    private void inspect(AccessibilityEvent event) {
        handler.removeCallbacks(poll);
        long now = SystemClock.elapsedRealtime();
        nextCheck = now + 350;
        if (stats == null || stats.prefs.getBoolean(Stats.PAUSED, false) ||
            !getSystemService(PowerManager.class).isInteractive() ||
            getSystemService(KeyguardManager.class).isKeyguardLocked()) {
            stopCounting();
            return;
        }
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null || !IG.equals(String.valueOf(root.getPackageName())) || !viewer(root)) {
            stopCounting();
            return;
        }
        AccessibilityNodeInfo source = event == null ? null : event.getSource();
        String id = source == null ? "" : name(source);
        boolean moved = pager(id) || fullPageScroll(root, source, event);
        int page = !moved ? -1 : event.getEventType() == AccessibilityEvent.TYPE_VIEW_SELECTED
                ? event.getCurrentItemIndex() : event.getFromIndex();
        counter.observe(LocalDate.now(), now, page, moved);
        handler.postDelayed(poll, 500);
    }

    private static boolean fullPageScroll(AccessibilityNodeInfo root, AccessibilityNodeInfo source,
                                          AccessibilityEvent event) {
        if (source == null) return false;
        String type = String.valueOf(source.getClassName());
        if (!type.contains("ViewPager") && !type.contains("RecyclerView") &&
                !type.contains("ListView")) return false;
        if (!type.contains("ViewPager") && event.getEventType() != AccessibilityEvent.TYPE_VIEW_SCROLLED)
            return false;
        Rect screen = new Rect(), area = new Rect();
        root.getBoundsInScreen(screen);
        source.getBoundsInScreen(area);
        return area.height() >= screen.height() * .75 && area.width() >= screen.width() * .85;
    }

    private static String name(AccessibilityNodeInfo node) {
        String id = node.getViewIdResourceName();
        return id == null ? "" : id.substring(id.lastIndexOf('/') + 1);
    }

    private static boolean pager(String id) {
        return id.equals("clips_viewer_view_pager") || id.equals("clips_viewer_pager")
            || id.equals("clips_viewer_recycler_view") || id.equals("reels_viewer_pager");
    }

    private static boolean viewer(AccessibilityNodeInfo root) {
        ArrayDeque<AccessibilityNodeInfo> queue = new ArrayDeque<>();
        queue.add(root);
        boolean like = false, comment = false;
        for (int budget = 240; budget > 0 && !queue.isEmpty(); budget--) {
            AccessibilityNodeInfo node = queue.remove();
            if (node.isVisibleToUser()) {
                String id = name(node);
                if (id.equals("clips_tab") && node.isSelected()) return true;
                if (pager(id) || id.equals("clips_viewer_root") ||
                    id.equals("clips_viewer_video_layout") || id.equals("clips_viewer_container"))
                    return true;
                like |= id.equals("clips_viewer_like_button");
                comment |= id.equals("clips_viewer_comment_button");
                if (like && comment) return true;
            }
            for (int i = 0; i < node.getChildCount() && queue.size() < budget; i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                if (child != null) queue.add(child);
            }
        }
        return false;
    }

    private void stopCounting() {
        handler.removeCallbacks(poll);
        if (counter != null) counter.stop();
    }
    @Override public void onInterrupt() { stopCounting(); }
    @Override public boolean onUnbind(Intent intent) {
        stopCounting();
        if (stats != null) stats.prefs.unregisterOnSharedPreferenceChangeListener(changes);
        return super.onUnbind(intent);
    }
}
