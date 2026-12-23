package dev.reelmeter;

import android.graphics.Rect;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.time.LocalDate;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35)
public class MovementTest {
    private final LocalDate day = LocalDate.of(2026,3,1);
    private long views, duration;
    private final Counter counter = new Counter((date,time,count,sessions,streak) -> {
        views += count;
        duration += time;
    });

    private AccessibilityNodeInfo node(String id) {
        AccessibilityNodeInfo node = new AccessibilityNodeInfo();
        node.setBoundsInScreen(new Rect(0,0,1080,2400));
        node.setViewIdResourceName("com.instagram.android:id/" + id);
        node.setPackageName("com.instagram.android");
        node.setClassName("androidx.recyclerview.widget.RecyclerView");
        return node;
    }

    private void scroll(long now, String id, int index, int dx, int dy) {
        AccessibilityEvent event = new AccessibilityEvent(AccessibilityEvent.TYPE_VIEW_SCROLLED);
        event.setFromIndex(index);
        event.setScrollDeltaX(dx);
        event.setScrollDeltaY(dy);
        MeterService.record(counter,day,now,node("root"),node(id),event);
    }

    @Test public void numberedReelsCountImmediatelyAndIgnoreNestedSwipes() {
        String pager = "clips_viewer_view_pager";
        scroll(0,pager,0,0,0);
        scroll(55,pager,1,0,500);
        scroll(100,pager,2,0,490);
        scroll(160,pager,3,0,412);
        assertEquals(4,views);
        scroll(240,pager,2,0,-500);
        scroll(480,pager,3,0,500);
        scroll(760,"carousel",4,900,0);
        scroll(1100,"other_list",5,-600,1);
        scroll(1320,pager,6,550,0);
        AccessibilityEvent selected = new AccessibilityEvent(AccessibilityEvent.TYPE_VIEW_SELECTED);
        selected.setCurrentItemIndex(7);
        MeterService.record(counter,day,1550,node("root"),node("unknown"),selected);
        assertEquals(4,views);
        selected.setCurrentItemIndex(4);
        MeterService.record(counter,day,1600,node("root"),node(pager),selected);
        assertEquals(5,views);
        assertEquals(1600,duration);
    }

    @Test public void unnumberedVerticalListsUseDirectionAndGroupDuplicates() {
        MeterService.record(counter,day,0,node("root"),null,null);
        scroll(240,"list",-1,0,400);
        scroll(260,"list",-1,0,200);
        scroll(490,"list",-1,0,-500);
        scroll(720,"list",-1,0,500);
        scroll(950,"list",-1,950,0);
        assertEquals(2,views);
        scroll(1200,"list",-1,0,750);
        assertEquals(3,views);
    }

    @Test public void viewerRequiresAppSpecificSignals() {
        AccessibilityNodeInfo root=node("reel_recycler");
        assertEquals(0,MeterService.viewer(root,Platform.YOUTUBE));
        root.setVisibleToUser(true);
        assertEquals(0,MeterService.viewer(root,Platform.YOUTUBE));
        root.setPackageName("com.google.android.youtube");
        assertEquals(1,MeterService.viewer(root,Platform.YOUTUBE));
        assertEquals(0,MeterService.viewer(root,Platform.INSTAGRAM));
        root.setViewIdResourceName("id/player_view");
        assertEquals(0,MeterService.viewer(root,Platform.YOUTUBE));
        root.setPackageName("com.instagram.android");
        root.setViewIdResourceName("id/clips_viewer_view_pager");
        assertEquals(1,MeterService.viewer(root,Platform.INSTAGRAM));
        root.setViewIdResourceName("id/list");
        root.setScrollable(true);
        for (Platform platform : Platform.values()) assertEquals(0,MeterService.viewer(root,platform));
        root.setViewIdResourceName("id/comment_list");
        assertEquals(-1,MeterService.viewer(root,Platform.INSTAGRAM));
        assertEquals(null,Platform.identify("com.google.android.youtube.fake"));
        for (String name : new String[]{"com.ss.android.ugc.trill","com.zhiliaoapp.musically","com.facebook.katana"}) {
            assertEquals(null,Platform.identify(name));
            root.setPackageName(name);
            root.setViewIdResourceName("id/reel_recycler");
            assertEquals(0,MeterService.viewer(root,Platform.YOUTUBE));
        }
    }

    @Test public void switchingAppsFlushesPendingSessions() {
        var controller=org.robolectric.Robolectric.buildService(MeterService.class).create();
        MeterService service=controller.get();
        service.onServiceConnected();
        try {
            Counter active=org.robolectric.util.ReflectionHelpers.getField(service,"counter");
            Stats stats=org.robolectric.util.ReflectionHelpers.getField(service,"stats");
            active.observe(day,0,0,0);
            active.observe(day,1000,1,500);
            service.switchTo(Platform.YOUTUBE);
            assertEquals(0,active.sessionViews());
            assertEquals(2,stats.detected(Platform.INSTAGRAM,day,"views"));
            active.observe(day,1200,0,0);
            active.observe(day,2700,0,0);
            service.switchTo(Platform.INSTAGRAM);
            assertEquals(1,stats.detected(Platform.YOUTUBE,day,"views"));
            assertEquals(1500,stats.detected(Platform.YOUTUBE,day,"time"));
            assertEquals(1000,stats.detected(Platform.INSTAGRAM,day,"time"));
            assertEquals(2,stats.get(day,"sessions"));
            assertEquals(3,stats.views(day));
        } finally {
            controller.destroy();
        }
    }
}
