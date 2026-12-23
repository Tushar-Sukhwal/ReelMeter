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
    private Goals appGoals;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean scheduled;
    // The window event may arrive before the new player exists in the accessibility tree.
    // Share the single poll callback. No background timer after these three checks.
    private static final int[] SETTLE_MS={180,480,1100};
    private int attempts;
    private boolean waitingForRoot;
    // During a swipe Instagram can briefly replace the player with an empty layout.
    // Keep an existing session only in this app, never start one on weak evidence.
    private static final long REEL_SETTLE_MS=1800;
    private long recheckReelsUntil, lastScan;
    private int igEvents, gaps, recovered, panels, unavailable;

    static String instagramChecks() {
        MeterService s=connected;
        return s==null ? "" : "Instagram events  ·  "+s.igEvents+
                "\nBrief gaps recovered  ·  "+s.recovered+" of "+s.gaps+
                "\nPanel pauses  ·  "+s.panels+"     Missing window  ·  "+s.unavailable;
    }
    private void retryWindow() {
        long delay=SETTLE_MS[SETTLE_MS.length-attempts];
        long now=SystemClock.elapsedRealtime();
        nextCheck=Math.min(nextCheck,now+delay);
        schedule(Math.max(1,nextCheck-now));
    }
    private final Runnable poll = () -> {
        scheduled = false;
        if (attempts>0) {
            attempts--;
            changed=true;
        }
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
    private BreakPrompt prompt;
    private boolean asked, focused;
    private long timerAt, cooldownUntil;
    private final java.util.EnumMap<Platform,Long> appCooldown=new java.util.EnumMap<>(Platform.class);
    private long lastBreak;
    private Goals goals;
    private BatteryLog battery;
    private boolean watching, changed, covered;
    static boolean ready() { return connected != null; }

    // A local troubleshooting summary for this service connection. No timestamps or content.
    private final int[] signals=new int[Platform.values().length];
    static String status(Platform platform) {
        int level=connected==null ? 0 : connected.signals[platform.ordinal()];
        return switch (level) {
            case 1 -> "Events received";
            case 2 -> "Viewer detected";
            case 3 -> "Pill shown";
            default -> "No events yet";
        };
    }

    static void clearSignals() {
        MeterService s=connected;
        if (s==null) return;
        java.util.Arrays.fill(s.signals,0);
        s.igEvents=s.gaps=s.recovered=s.panels=s.unavailable=0;
    }

    private void observed(Platform platform,int level) {
        signals[platform.ordinal()]=Math.max(level,signals[platform.ordinal()]);
    }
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
        prompt = new BreakPrompt(this);
        registerReceiver(screen,new IntentFilter(Intent.ACTION_SCREEN_OFF));
        connected = this;
        updateFilter();
    }

    static void updateFilter() {
        MeterService service=connected;
        if (service==null) return;
        android.accessibilityservice.AccessibilityServiceInfo info=service.getServiceInfo();
        if (info==null) return;
        info.packageNames=Platform.allowed(service.stats.prefs);
        service.setServiceInfo(info);
    }

    void switchTo(Platform platform) {
        if (platform==stats.platform) return;
        stopCounting();
        stats.platform=platform;
        attempts=SETTLE_MS.length;
        changed=true;
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (connected != this) return;
        Platform candidate=Platform.identify(event.getPackageName());
        if (candidate==null || !candidate.enabled(stats.prefs)) return;
        if (candidate!=stats.platform) nextCheck=0;
        if (stats.prefs.getBoolean(Stats.PAUSED,false)) return;
        if (candidate==Platform.INSTAGRAM) igEvents++;
        observed(candidate,1);
        changed = true;
        int type = event.getEventType();
        if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) nextCheck = 0;
        if (nextCheck==0 && attempts==0) attempts=SETTLE_MS.length;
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
        Platform platform=root==null ? null : Platform.identify(root.getPackageName());
        if (platform==null || !platform.enabled(stats.prefs)) {
            // Never inspect an unselected package. Retry only a pending transition or
            // a momentarily unavailable window while a viewer was active.
            recheckReelsUntil=0;
            if (root==null && watching && (attempts>0 || !waitingForRoot)) {
                // A transient missing root alone is not evidence of a new video.
                // Keep the position briefly, excluding all time until reconfirmed.
                if (!waitingForRoot && stats.platform==Platform.INSTAGRAM) unavailable++;
                if (attempts==0) attempts=SETTLE_MS.length;
                waitingForRoot=true;
                counter.suspend();
                batch.flush();
                badge.hide();
                prompt.hide();
                nextCheck=Long.MAX_VALUE;
                retryWindow();
                return;
            }
            int remaining=attempts;
            stopCounting();
            if (remaining>0) {
                attempts=remaining;
                nextCheck=Long.MAX_VALUE;
                retryWindow();
            }
            return;
        }
        if (waitingForRoot) {
            waitingForRoot=false;
            changed=true;
            nextCheck=0;
        }
        switchTo(platform);
        if (event!=null && !root.getPackageName().toString().contentEquals(event.getPackageName())) event=null;
        boolean overlay = stats.prefs.getBoolean(Stats.OVERLAY,true);
        boolean logging = stats.prefs.getBoolean(Stats.LOG,true);
        if (logging) battery.sample(now,false,overlay);
        AccessibilityNodeInfo source = event == null ? null : event.getSource();
        if (source!=null && source.getPackageName()!=null &&
                !root.getPackageName().toString().contentEquals(source.getPackageName())) source=null;
        boolean knownPager = source!=null && platform.pager(name(source));
        // Reuse the last viewer classification during a scroll burst.
        boolean pagerReturned=knownPager && (!watching || recheckReelsUntil!=0);
        boolean instagramMotion=platform==Platform.INSTAGRAM && source!=null;
        boolean otherScreen=instagramMotion && otherInstagramScreen(name(source));
        boolean leavingReels=watching && otherScreen;
        // Recheck on a new scroll source without re-scanning the normal feed on every event.
        boolean enteringReels=instagramMotion && !otherScreen && !watching && !covered && now-lastScan>=250;
        if (event==null || now>=nextCheck || pagerReturned || leavingReels || enteringReels ||
                (source!=null && Swipe.panel(name(source)))) {
            // On a static non-Reels screen only verify the foreground package.
            if (changed || covered || recheckReelsUntil!=0) {
                if (logging) battery.scans++;
                lastScan=now;
                int state=viewer(root,platform);
                if (state==UNKNOWN && leavingReels) state=OTHER_SCREEN;
                if (platform==Platform.INSTAGRAM && !covered && watching && state==PANEL) panels++;
                covered = state == PANEL;
                boolean confirmed=state==PLAYER || (knownPager && state==UNKNOWN);
                if (platform==Platform.INSTAGRAM && watching && state==UNKNOWN && !confirmed) {
                    if (recheckReelsUntil==0) {
                        gaps++;
                        recheckReelsUntil=now+REEL_SETTLE_MS;
                    }
                    if (now>=recheckReelsUntil) {
                        recheckReelsUntil=0;
                        watching=false;
                        attempts=SETTLE_MS.length;
                    }
                } else {
                    if (confirmed && recheckReelsUntil!=0) recovered++;
                    recheckReelsUntil=0;
                    watching=confirmed;
                }
            }
            changed = false;
            nextCheck = recheckReelsUntil==0 ? now+2000 : Math.min(now+300,recheckReelsUntil);
            if (watching || covered) attempts=0;
        }
        LocalDate day = LocalDate.now();
        if (logging && event != null) battery.scrolls++;
        if (recheckReelsUntil!=0) {
            // Keep indexed/vertical motion through the transition, but never accrue
            // watch time or fire a reminder based only on an incomplete window.
            counter.suspend();
            if (source!=null && !prompt.visible()) {
                record(counter,day,now,root,source,event);
                counter.suspend();
                if (overlay && goals!=null) {
                    badge.show(goals,stats.views(day)+batch.pending(day),
                            stats.get(day,"time")+batch.pendingTime(day),
                            counter.sessionViews(),counter.sessionTime());
                }
            }
            schedule(Math.max(1,nextCheck-SystemClock.elapsedRealtime()));
            return;
        }
        if (!watching) prompt.hide();
        if (prompt.visible()) {
            counter.suspend();
            schedule(350);
            return;
        }
        if (watching) {
            observed(platform,2);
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
        if (goals==null || !day.equals(goals.day)) {
            goals=new Goals(stats.prefs,day);
            appGoals=new Goals(stats.prefs,platform,day);
        }
        long views = stats.views(day) + batch.pending(day);
        long ms = stats.get(day,"time") + batch.pendingTime(day);
        if (watching) {
            long session = counter.sessionTime();
            if (session < lastBreak) lastBreak = 0;
            int minute=java.time.LocalTime.now().toSecondOfDay()/60;
            boolean focus=stats.prefs.getBoolean("focus",false) && Goals.focus(minute,
                    stats.prefs.getInt("focusFrom",1320),stats.prefs.getInt("focusTo",420));
            if (!focus) focused=false;
            boolean combined=goals.due(stats.prefs,day,views,ms);
            boolean specific=(appGoals.count>0 || appGoals.minutes>0) && appGoals.due(stats.prefs,day,
                    stats.detected(platform,day,"views")+batch.pending(day),stats.detected(platform,day,"time")+batch.pendingTime(day));
            long until=Math.max(cooldownUntil,appCooldown.getOrDefault(platform,0L));
            if (combined || specific) {
                long deadline=now+stats.prefs.getInt("cooldown",0)*60000L;
                if (combined) cooldownUntil=deadline;
                if (specific) appCooldown.put(platform,deadline);
                remind((specific ? platform.label+(combined ? " and combined" : "") : "Daily")+" limit reached");
            } else if (!asked && now<until && stats.prefs.getInt("cooldown",0)>0) {
                asked=true;
                prompt.show("Cooldown · "+((until-now+59999)/60000)+" min left",null);
            } else if (focus && !focused) {
                focused=true;
                remind("Your focus hours are active");
            } else if (!asked && stats.prefs.getBoolean("intentional",false)) {
                asked=true;
                prompt.show("How long do you want to watch?",min -> timerAt=session+min*60000L);
            } else if (timerAt>0 && session>=timerAt) {
                timerAt=0;
                remind("Your planned time is up");
            } else if (goals.breakMinutes > 0 && session-lastBreak >= goals.breakMinutes*60000L) {
                lastBreak = session;
                remind("Time for a break?");
            }
        }
        if (prompt.visible()) {
            counter.suspend();
            badge.hide();
            schedule(350);
            return;
        }
        if (overlay && (watching || !stats.prefs.getBoolean(Badge.ONLY,true))) {
            badge.show(goals,views,ms,counter.sessionViews(),counter.sessionTime());
            if (watching && badge.attached()) observed(platform,3);
        } else badge.hide();
        if (attempts>0) retryWindow();
        else if (watching || covered || (overlay && !stats.prefs.getBoolean(Badge.ONLY,true)) || logging)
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
        Platform platform=Platform.identify(root.getPackageName());
        boolean knownPager=platform!=null && platform.pager(id);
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

    private static final int PLAYER=1, UNKNOWN=0, PANEL=-1, OTHER_SCREEN=-2;

    private static boolean otherInstagramScreen(String id) {
        return id.equals("feed_recycler_view") || id.equals("direct_inbox_recycler_view")
                || id.equals("profile_header_container") || id.equals("reel_viewer_story_container");
    }

    static int viewer(AccessibilityNodeInfo root,Platform platform) {
        ArrayDeque<AccessibilityNodeInfo> queue = new ArrayDeque<>();
        queue.add(root);
        boolean like=false, comment=false, viewer=false, other=false;
        for (int budget=240; budget>0 && !queue.isEmpty(); budget--) {
            AccessibilityNodeInfo node=queue.remove();
            if (node.getPackageName()!=null && Platform.identify(node.getPackageName())!=platform) continue;
            if (node.isVisibleToUser()) {
                String id=name(node);
                if (Swipe.panel(id) && (platform!=Platform.INSTAGRAM || !Swipe.inlineControl(id))) return PANEL;
                if (platform==Platform.INSTAGRAM) {
                    other |= otherInstagramScreen(id);
                    like |= id.equals("clips_viewer_like_button");
                    comment |= id.equals("clips_viewer_comment_button");
                    viewer |= (id.equals("clips_tab") && node.isSelected()) || (like && comment);
                }
                viewer |= platform.viewer(id);
            }
            for (int i=0; i<node.getChildCount() && queue.size()<budget; i++) {
                AccessibilityNodeInfo child=node.getChild(i);
                if (child!=null) queue.add(child);
            }
        }
        return viewer ? PLAYER : other ? OTHER_SCREEN : UNKNOWN;
    }

    private void remind(String message) {
        if (stats.prefs.getBoolean("prompt",false)) prompt.show(message,null);
        if (!prompt.visible()) android.widget.Toast.makeText(this,message,android.widget.Toast.LENGTH_LONG).show();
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
        recheckReelsUntil=0;
        asked = focused = false;
        timerAt = lastBreak = 0;
        prompt.hide();
        counter.stop();
        batch.flush();
        nextSave = 0;
        watching = false;
    }

    private void stopCounting() {
        waitingForRoot=false;
        attempts=0;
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
