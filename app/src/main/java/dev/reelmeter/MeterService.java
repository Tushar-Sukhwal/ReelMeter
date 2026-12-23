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
    private BreakPrompt prompt;
    private boolean asked, focused;
    private long timerAt, cooldownUntil;
    private final java.util.EnumMap<Platform,Long> appCooldown=new java.util.EnumMap<>(Platform.class);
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
        changed=true;
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (connected != this) return;
        Platform candidate=Platform.identify(event.getPackageName());
        if (candidate==null || !candidate.enabled(stats.prefs)) return;
        if (candidate!=stats.platform) nextCheck=0;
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
        Platform platform=root==null ? null : Platform.identify(root.getPackageName());
        if (platform==null || !platform.enabled(stats.prefs)) {
            stopCounting();
            return;
        }
        switchTo(platform);
        if (event!=null && !root.getPackageName().toString().contentEquals(event.getPackageName())) event=null;
        boolean overlay = stats.prefs.getBoolean(Stats.OVERLAY,true);
        boolean logging = stats.prefs.getBoolean(Stats.LOG,true);
        if (logging) battery.sample(now,false,overlay);
        AccessibilityNodeInfo source = event == null ? null : event.getSource();
        if (source!=null && source.getPackageName()!=null &&
                !root.getPackageName().toString().contentEquals(source.getPackageName())) source=null;
        boolean knownPager = source!=null && platform.pager(name(source)) && platform!=Platform.TIKTOK;
        // Reuse the last viewer classification during a scroll burst.
        if (event == null || now >= nextCheck || (knownPager && !watching) || (source!=null && Swipe.panel(name(source)))) {
            // On a static non-Reels screen only verify the foreground package.
            if (changed || covered) {
                if (logging) battery.scans++;
                int state = viewer(root,platform);
                covered = state == -1;
                watching = !covered && (state == 1 || knownPager);
            }
            changed = false;
            nextCheck = now + 2000;
        }
        LocalDate day = LocalDate.now();
        if (logging && event != null) battery.scrolls++;
        if (!watching) prompt.hide();
        if (prompt.visible()) {
            counter.suspend();
            schedule(350);
            return;
        }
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

    static int viewer(AccessibilityNodeInfo root,Platform platform) {
        ArrayDeque<AccessibilityNodeInfo> queue = new ArrayDeque<>();
        queue.add(root);
        boolean like=false, comment=false, viewer=false, feed=false, seek=false;
        boolean structural=platform==Platform.FACEBOOK || platform==Platform.TIKTOK;
        Rect screen=new Rect(), bounds=new Rect();
        if (structural) root.getBoundsInScreen(screen);
        int controls=0;
        for (int budget=240; budget>0 && !queue.isEmpty(); budget--) {
            AccessibilityNodeInfo node=queue.remove();
            if (node.getPackageName()!=null && Platform.identify(node.getPackageName())!=platform) continue;
            if (node.isVisibleToUser()) {
                String id=name(node);
                if (Swipe.panel(id)) return -1;
                if (platform==Platform.INSTAGRAM) {
                    like |= id.equals("clips_viewer_like_button");
                    comment |= id.equals("clips_viewer_comment_button");
                    viewer |= (id.equals("clips_tab") && node.isSelected()) || (like && comment);
                }
                if (!structural) viewer |= platform.viewer(id);
                else if (!screen.isEmpty()) {
                    node.getBoundsInScreen(bounds);
                    boolean full=bounds.height()>=screen.height()*.7 && bounds.width()>=screen.width()*.85;
                    viewer |= full && platform.viewer(id);
                    // When resource IDs are unavailable require a full pager, a scrubber
                    // and a vertical stack of distinct actions. Never inspect labels.
                    String kind=String.valueOf(node.getClassName());
                    feed |= full && node.isScrollable() && !id.equals("list") &&
                            (kind.contains("ViewPager") || kind.contains("RecyclerView"));
                    seek |= (kind.endsWith("SeekBar") || id.equals("video_seek_bar")) &&
                            bounds.width()>=screen.width()*.6 && bounds.centerY()>screen.top+screen.height()*.65;
                    if (node.isClickable() && !bounds.isEmpty() && bounds.width()<screen.width()*.25 &&
                            bounds.centerX()>screen.left+screen.width()*.8 &&
                            bounds.centerY()>screen.centerY() && bounds.centerY()<screen.bottom) {
                        int band=8*(bounds.centerY()-screen.centerY())/screen.height();
                        controls |= 1<<band;
                    }
                }
            }
            for (int i=0; i<node.getChildCount() && queue.size()<budget; i++) {
                AccessibilityNodeInfo child=node.getChild(i);
                if (child!=null) queue.add(child);
            }
        }
        return viewer || (feed && seek && Integer.bitCount(controls)>=3) ? 1 : 0;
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
        asked = focused = false;
        timerAt = lastBreak = 0;
        prompt.hide();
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
