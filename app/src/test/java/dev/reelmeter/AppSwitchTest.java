package dev.reelmeter;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.os.Looper;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;
import java.time.Duration;
import java.time.LocalDate;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowAccessibilityService;
import org.robolectric.util.ReflectionHelpers;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk={26,31,35},shadows=AppSwitchTest.Windows.class)
public class AppSwitchTest {
    static final String IG="com.instagram.android", YT="com.google.android.youtube";
    @Implements(AccessibilityService.class)
    public static class Windows extends ShadowAccessibilityService {
        AccessibilityNodeInfo root;
        AccessibilityServiceInfo info=new AccessibilityServiceInfo();
        int reads;
        @Implementation protected AccessibilityNodeInfo getRootInActiveWindow() {
            reads++;
            return root;
        }
        @Implementation protected AccessibilityServiceInfo getServiceInfo() { return info; }
        @Implementation protected void setServiceInfo(AccessibilityServiceInfo next) { info=next; }
    }

    private ServiceController<MeterService> controller;
    private MeterService service;
    private Windows windows;
    private Stats stats;
    private TextView pill;
    private final LocalDate today=LocalDate.now();

    @Before public void connect() {
        controller=Robolectric.buildService(MeterService.class).create();
        service=controller.get();
        windows=Shadow.extract(service);
        service.onServiceConnected();
        stats=ReflectionHelpers.getField(service,"stats");
        Badge badge=ReflectionHelpers.getField(service,"badge");
        pill=ReflectionHelpers.getField(badge,"label");
    }

    @After public void disconnect() { controller.destroy(); }

    private void root(String pkg,String id) {
        AccessibilityNodeInfo node=AccessibilityNodeInfo.obtain();
        node.setPackageName(pkg);
        node.setViewIdResourceName(pkg+":id/"+id);
        node.setVisibleToUser(true);
        node.setBoundsInScreen(new android.graphics.Rect(0,0,1080,2400));
        windows.root=node;
    }

    private void enter(String pkg) {
        AccessibilityEvent event=AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED);
        event.setPackageName(pkg);
        service.onAccessibilityEvent(event);
    }

    private void advance(long ms) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));
    }

    private void reels() {
        root(IG,"clips_viewer_view_pager");
        enter(IG);
        assertNotNull("initial Reels pill",pill.getParent());
    }

    @Test public void disabledShortsThenReturnBeforeInstagramRootIsReady() {
        assertArrayEquals(new String[]{IG},windows.info.packageNames);
        reels();
        root(YT,"reel_recycler");
        advance(2100); // YouTube events are not subscribed to.
        assertNull(pill.getParent());
        windows.root=null;
        enter(IG);
        assertNull(pill.getParent());
        root(IG,"clips_viewer_view_pager"); // No more events until the next swipe.
        advance(1500);
        assertNotNull("Reels pill should return without needing a swipe",pill.getParent());
        advance(2100);
        MeterService.dashboardOpened();
        assertEquals(2,stats.detected(Platform.INSTAGRAM,today,"views"));
        assertTrue(stats.get(today,"time")>=2000);
        assertEquals(0,stats.detected(Platform.YOUTUBE,today,"views"));
    }

    @Test public void enabledShortsLoadsAfterFirstWindowEventThenReelsResumes() {
        stats.prefs.edit().putBoolean(Platform.YOUTUBE.toggle,true).putBoolean(Stats.LOG,false).apply();
        MeterService.updateFilter();
        assertArrayEquals(new String[]{IG,YT},windows.info.packageNames);
        reels();
        root(YT,"root");
        enter(YT);
        assertNull(pill.getParent());
        root(YT,"reel_recycler");
        advance(1500);
        assertNotNull("late Shorts player",pill.getParent());
        assertEquals("2 views today",pill.getText().toString());
        assertEquals("Pill shown",MeterService.status(Platform.YOUTUBE));
        MeterService.clearSignals();
        assertEquals("No events yet",MeterService.status(Platform.YOUTUBE));
        reels();
        assertEquals("3 views today",pill.getText().toString());
        MeterService.dashboardOpened();
        assertEquals(1,stats.detected(Platform.YOUTUBE,today,"views"));
        assertEquals(2,stats.detected(Platform.INSTAGRAM,today,"views"));
    }

    @Test public void externallyDetachedPillCanReattachAndExit() {
        reels();
        service.getSystemService(WindowManager.class).removeViewImmediate(pill);
        assertNull(pill.getParent());
        advance(2100);
        assertNotNull("restore externally detached pill",pill.getParent());
        MeterService.dashboardOpened();
        assertEquals(1,stats.views(today));
    }

    @Test public void transitionChecksAreBoundedAndCancelOnPause() {
        windows.root=null;
        enter(IG);
        advance(6000);
        assertEquals(4,windows.reads);
        assertNull(pill.getParent());
        enter(IG);
        MeterService.dashboardOpened();
        stats.prefs.edit().putBoolean(Stats.PAUSED,true).apply();
        MeterService.updateFilter();
        assertArrayEquals(new String[]{"dev.reelmeter.disabled"},windows.info.packageNames);
        root(IG,"clips_viewer_view_pager");
        advance(6000);
        assertEquals(5,windows.reads);
        assertNull(pill.getParent());
        assertEquals(0,stats.views(today));
    }

    @Test public void unsupportedWindowNeverCountsAndLaterReelsWork() {
        reels();
        root(YT,"reel_recycler");
        enter(IG); // Old root still in front when the new event is delivered.
        advance(500);
        assertEquals(0,stats.detected(Platform.YOUTUBE,today,"views"));
        assertNull(pill.getParent());
        root(IG,"clips_viewer_view_pager");
        advance(1000);
        assertNotNull(pill.getParent());
        MeterService.dashboardOpened();
        assertEquals(2,stats.views(today));
        assertEquals(0,stats.detected(Platform.YOUTUBE,today,"views"));
    }

    @Test public void repeatedAppChangesNeverMixSessionsOrLeaveMultipleTimers() {
        stats.prefs.edit().putBoolean(Platform.YOUTUBE.toggle,true).apply();
        MeterService.updateFilter();
        for (int i=0;i<20;i++) {
            reels();
            advance(2010);
            root(YT,"reel_recycler");
            enter(YT);
            assertNotNull(pill.getParent());
            advance(2010);
        }
        MeterService.dashboardOpened();
        assertNull(pill.getParent());
        int before=windows.reads;
        advance(5000);
        assertEquals(before,windows.reads);
        for (Platform p : Platform.values()) {
            assertEquals(20,stats.detected(p,today,"views"));
            assertEquals(20,stats.detected(p,today,"sessions"));
            assertEquals(40000,stats.detected(p,today,"time"));
        }
        assertEquals(40,stats.views(today));
        assertEquals(80000,stats.get(today,"time"));
    }

    @Test public void lockAndPauseStopObservationThenResume() {
        reels();
        advance(2100);
        var lock=shadowOf(service.getSystemService(android.app.KeyguardManager.class));
        lock.setKeyguardLocked(true);
        advance(2100);
        assertNull(pill.getParent());
        assertEquals(2000,stats.get(today,"time"));
        advance(30000);
        enter(IG);
        assertNull(pill.getParent());
        lock.setKeyguardLocked(false);
        reels();
        MeterService.dashboardOpened();
        stats.prefs.edit().putBoolean(Stats.PAUSED,true).apply();
        MeterService.updateFilter();
        int reads=windows.reads;
        enter(IG);
        advance(5000);
        assertEquals(reads,windows.reads);
        assertNull(pill.getParent());
        stats.prefs.edit().putBoolean(Stats.PAUSED,false).apply();
        MeterService.updateFilter();
        reels();
        MeterService.dashboardOpened();
        assertEquals(3,stats.views(today));
        assertEquals(2000,stats.get(today,"time"));
    }

    @Test public void ordinaryVideosAndFeedsStayUncountedEvenDuringContentChurn() {
        stats.prefs.edit().putBoolean(Platform.YOUTUBE.toggle,true).apply();
        MeterService.updateFilter();
        root(YT,"player_view");
        enter(YT);
        for (int i=0;i<100;i++) {
            AccessibilityEvent event=AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);
            event.setPackageName(YT);
            service.onAccessibilityEvent(event);
            advance(20);
        }
        assertTrue(windows.reads<=5);
        root(IG,"feed_recycler_view");
        enter(IG);
        advance(6000);
        assertNull(pill.getParent());
        MeterService.dashboardOpened();
        assertEquals(0,stats.views(today));
        assertEquals(0,stats.get(today,"time"));
    }

    @Test public void noOverlayOrLogStillCountsAndFlushesLongSessionOnce() {
        stats.prefs.edit().putBoolean(Stats.OVERLAY,false).putBoolean(Stats.LOG,false).apply();
        root(IG,"clips_viewer_pager");
        enter(IG);
        advance(62050);
        assertNull(pill.getParent());
        assertEquals(1,stats.views(today));
        assertEquals(60000,stats.get(today,"time"));
        assertEquals("Viewer detected",MeterService.status(Platform.INSTAGRAM));
        MeterService.dashboardOpened();
        MeterService.dashboardOpened();
        assertEquals(62000,stats.get(today,"time"));
        assertEquals(1,stats.get(today,"sessions"));
        assertEquals(0,new BatteryLog(service).size());
    }

    @Test public void commentsPauseAndPreserveThePosition() {
        reels();
        advance(2100);
        root(IG,"comments_recycler_view");
        enter(IG);
        advance(11000);
        assertNull(pill.getParent());
        reels();
        advance(2100);
        MeterService.dashboardOpened();
        assertEquals(4000,stats.get(today,"time"));
        assertEquals(1,stats.views(today));
    }

    @Test public void transientMissingWindowNeverDoubleCountsOrBillsTheGap() {
        reels();
        advance(2100);
        windows.root=null;
        advance(2000);
        assertNull(pill.getParent());
        root(IG,"clips_viewer_view_pager");
        advance(2400);
        assertNotNull(pill.getParent());
        MeterService.dashboardOpened();
        assertEquals(1,stats.views(today));
        assertEquals(1,stats.get(today,"sessions"));
        assertEquals(4000,stats.get(today,"time"));
    }

    @Test public void prolongedMissingWindowFlushesAndStopsChecking() {
        reels();
        windows.root=null;
        advance(8000);
        int reads=windows.reads;
        advance(10000);
        assertEquals(reads,windows.reads);
        assertEquals(1,stats.views(today));
        assertEquals(0,stats.get(today,"time"));
        assertEquals(1,stats.get(today,"sessions"));
        assertNull(pill.getParent());
    }

    private void reelScroll(int index,String id) {
        AccessibilityEvent event=AccessibilityEvent.obtain(AccessibilityEvent.TYPE_VIEW_SCROLLED);
        event.setPackageName(IG);
        event.setFromIndex(index);
        event.setMaxScrollY(24000);
        AccessibilityNodeInfo source=AccessibilityNodeInfo.obtain();
        source.setPackageName(IG);
        source.setViewIdResourceName(IG+":id/"+id);
        source.setClassName("androidx.recyclerview.widget.RecyclerView");
        source.setBoundsInScreen(new android.graphics.Rect(0,0,1080,2400));
        source.setVisibleToUser(true);
        shadowOf((android.view.accessibility.AccessibilityRecord)event).setSourceNode(source);
        service.onAccessibilityEvent(event);
    }

    @Test public void scrollingThroughIncompleteInstagramTreesKeepsOneSession() {
        reels();
        for (int i=1;i<=40;i++) {
            advance(120);
            if (i%5==1) {
                root(IG,"content");
                enter(IG);
                assertNotNull("missing controls at swipe "+i,pill.getParent());
            }
            if (i%5==4) reels();
            reelScroll(i,"vertical_pager");
            assertEquals((i+1)+" views today",pill.getText().toString());
        }
        assertTrue(MeterService.instagramChecks().contains("8 of 8"));
        reelScroll(39,"vertical_pager");
        reelScroll(40,"vertical_pager");
        reelScroll(41,"carousel");
        MeterService.dashboardOpened();
        assertEquals(41,stats.views(today));
        assertEquals(1,stats.get(today,"sessions"));
    }

    @Test public void inlineShareButtonDoesNotCoverThePlayerButSheetDoes() {
        root(IG,"clips_viewer_view_pager");
        AccessibilityNodeInfo child=AccessibilityNodeInfo.obtain();
        child.setPackageName(IG);
        child.setViewIdResourceName(IG+":id/clips_viewer_direct_share_button");
        child.setVisibleToUser(true);
        shadowOf(windows.root).addChild(child);
        enter(IG);
        assertNotNull("inline share button",pill.getParent());
        root(IG,"direct_share_sheet");
        enter(IG);
        assertNull(pill.getParent());
        reels();
        MeterService.dashboardOpened();
        assertEquals(1,stats.views(today));
    }

    @Test public void missingViewerSignalsAreBoundedAndCannotStartTracking() {
        root(IG,"content");
        enter(IG);
        reelScroll(5,"vertical_pager");
        assertNull(pill.getParent());
        reels();
        root(IG,"content");
        enter(IG);
        advance(500);
        assertNotNull(pill.getParent());
        advance(2000);
        assertNull(pill.getParent());
        assertEquals(1,stats.views(today));
        assertEquals(0,stats.get(today,"time"));
        reels();
        root(IG,"feed_recycler_view");
        enter(IG);
        assertNull(pill.getParent());
        reelScroll(100,"feed_recycler_view");
        MeterService.dashboardOpened();
        assertEquals(2,stats.views(today));
    }

    @Test public void settlingDoesNotLeakThePillAcrossAppsOrAHiddenScreen() {
        reels();
        root(IG,"content");
        enter(IG);
        assertNotNull(pill.getParent());
        root(YT,"reel_recycler");
        advance(400);
        assertNull(pill.getParent());
        assertEquals(0,stats.detected(Platform.YOUTUBE,today,"views"));
        reels();
        root(IG,"content");
        enter(IG);
        MeterService.dashboardOpened();
        assertNull(pill.getParent());
        advance(4000);
        assertNull(pill.getParent());
    }

    @Test public void feedScrollCannotExtendAnUncertainReelsSession() {
        reels();
        root(IG,"content");
        enter(IG);
        reelScroll(15,"feed_recycler_view");
        assertNull(pill.getParent());
        assertEquals(1,stats.views(today));
        assertEquals(1,stats.get(today,"sessions"));
    }

    @Test public void firstSwipeAfterFeedCanDetectAReadyPlayerBeforeIdlePoll() {
        root(IG,"feed_recycler_view");
        enter(IG);
        advance(500);
        root(IG,"clips_viewer_root");
        reelScroll(0,"vertical_pager");
        assertNotNull(pill.getParent());
        assertEquals("1 view today",pill.getText().toString());
    }

    @Test public void aLateReelReappearsWithoutDuplicateViewsOrContentEvents() {
        reels();
        root(IG,"content");
        enter(IG);
        advance(900);
        root(IG,"clips_viewer_view_pager");
        advance(350);
        assertNotNull(pill.getParent());
        assertTrue(MeterService.instagramChecks().contains("1 of 1"));
        MeterService.dashboardOpened();
        assertEquals(1,stats.views(today));
        MeterService.clearSignals();
        assertTrue(MeterService.instagramChecks().contains("0 of 0"));
    }
}
