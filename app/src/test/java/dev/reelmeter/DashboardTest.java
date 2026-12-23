package dev.reelmeter;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityManager;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.io.FileOutputStream;
import java.time.LocalDate;
import java.util.Collections;
import java.util.Random;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.util.ReflectionHelpers;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "w390dp-h844dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DashboardTest {
    private static View find(View view, String text) {
        if (text.equals(view.getContentDescription()) ||
                (view instanceof TextView && text.equals(((TextView)view).getText().toString())))
            return view;
        if (view instanceof ViewGroup group) {
            for (int i=0; i<group.getChildCount(); i++) {
                View found = find(group.getChildAt(i),text);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void enable(MainActivity app) {
        AccessibilityServiceInfo service = new AccessibilityServiceInfo();
        ResolveInfo info = new ResolveInfo();
        info.serviceInfo = new ServiceInfo();
        info.serviceInfo.packageName = app.getPackageName();
        ReflectionHelpers.setField(service,"mResolveInfo",info);
        shadowOf(app.getSystemService(AccessibilityManager.class))
                .setEnabledAccessibilityServiceList(Collections.singletonList(service));
    }

    private static void sample(MainActivity app) {
        Random random = new Random(6);
        for (int i=0; i<185; i++) {
            if (i > 0 && random.nextInt(6)==0) continue;
            int count = 8 + random.nextInt(150);
            app.stats.add(app.today.minusDays(i),count*14_000L,count,3,count*6000L);
        }
        enable(app);
        app.refresh();
    }

    // Local render with synthetic data, never a device screenshot.
    private static void render(Screen screen, int width, String name) throws Exception {
        View page = screen.page;
        page.measure(View.MeasureSpec.makeMeasureSpec(screen.dp(width),View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
        page.layout(0,0,page.getMeasuredWidth(),page.getMeasuredHeight());
        preview(page,width,name,0,page.getHeight(),1);
        if ("home".equals(name) || "settings".equals(name)) {
            int end = "home".equals(name) ? screen.page.getChildAt(3).getBottom()
                    : screen.page.getChildAt(2).getBottom();
            preview(page,width,name+"-top",0,end+screen.dp(14),2);
            if ("home".equals(name)) {
                preview(page,width,"trends",end,screen.page.getChildAt(5).getBottom()+screen.dp(14),2);
            }
        }
    }

    private static void preview(View page, int width, String name, int start, int end, int scale)
            throws Exception {
        int w = width * scale;
        Bitmap image = Bitmap.createBitmap(w,(end-start)*w/page.getWidth()+1,Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(image);
        canvas.drawColor(0xfff5f5ef);
        canvas.scale((float)w/page.getWidth(),(float)w/page.getWidth());
        canvas.translate(0,-start);
        page.draw(canvas);
        File file = new File("build/test-previews",name+".png");
        file.getParentFile().mkdirs();
        try (FileOutputStream stream = new FileOutputStream(file)) {
            assertTrue(image.compress(Bitmap.CompressFormat.PNG,100,stream));
        }
    }

    @Test public void counterLimitsAndAppearance() throws Exception {
        try (var controller = Robolectric.buildActivity(CounterActivity.class).setup()) {
            CounterActivity app = controller.get();
            app.stats.prefs.edit().putInt(Goals.COUNT,100).putInt(Goals.MINUTES,60)
                    .putInt(Goals.BREAK,15).putInt(Badge.MODE,2).apply();
            app.refresh();
            render(app,390,"counter");
            Goals goals = new Goals(app.stats.prefs);
            assertEquals(.8,goals.progress(80,60000),.001);
            assertEquals("50 / 60 min",goals.goal(10,3000000));
            assertFalse(goals.due(app.stats.prefs,app.today,99,3599999));
            assertTrue(goals.due(app.stats.prefs,app.today,100,3599999));
            assertFalse(goals.due(app.stats.prefs,app.today,101,3599999));
            assertTrue(goals.due(app.stats.prefs,app.today,101,3600000));
            assertTrue(goals.due(app.stats.prefs,app.today.plusDays(1),100,0));
            assertEquals("9 this session · 3m",Badge.text(3,goals,20,600000,9,180000));
            assertEquals(0,Badge.clamp(-1,100));
            assertEquals(100,Badge.clamp(101,100));
            find(app.page,"Lock position").performClick();
            assertTrue(app.stats.prefs.getBoolean(Badge.LOCK,false));
            app.stats.prefs.edit().putBoolean("dark",true).apply();
        }
        try (var controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity app = controller.get();
            sample(app);
            assertTrue(app.dark);
            render(app,390,"dark");
            preview(app.page,390,"dark-top",0,app.page.getChildAt(3).getBottom()+app.dp(14),2);
        }
    }

    @Test public void patternCardsReadNewAndLegacyStats() throws Exception {
        try (var controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity app = controller.get();
            sample(app);
            assertNotNull(find(app.page,"Hourly data starts with v1.4. Watch Reels to fill this chart."));
            Patterns p = new Patterns();
            for (int hour=0; hour<24; hour++) {
                int n = hour<7 ? 0 : hour==21 ? 19 : (hour*7)%11;
                for (int j=0; j<n; j++)
                    p.observe(hour*3600000+15000,12000,true,j%3 == 0 ? 1600 : 12000);
            }
            app.stats.save(app.today,0,0,0,0,p);
            for (Widget widget : Widget.values())
                if (widget.ordinal()<Widget.HOURS.ordinal())
                    app.stats.prefs.edit().putBoolean(widget.key(),false).apply();
            app.refresh();
            assertNotNull(find(app.page,"21"));
            render(app,390,"insights");
            preview(app.page,390,"hourly",0,app.page.getChildAt(2).getBottom()+app.dp(14),2);
            preview(app.page,390,"comparison",app.page.getChildAt(2).getBottom(),
                    app.page.getChildAt(4).getBottom()+app.dp(14),2);
        }
    }

    @Test public void historyChartsAndExport() throws Exception {
        try (var controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity app = controller.get();
            assertNotNull(find(app.page,"Open Accessibility settings"));
            sample(app);
            assertNotNull(find(app.page,"Pause"));
            assertNotNull(find(app.page,app.number(app.history.all.views)));
            render(app,390,"home");
            find(app.page,"Earlier weeks").performClick();
            assertNotNull(find(app.page,"Back to today"));
            find(app.page,"Back to today").performClick();
            find(app.page,"Time").performClick();
            find(app.page,"30 days").performClick();
            render(app,320,"compact");
            find(app.page,"12 months").performClick();
            render(app,360,"monthly");
            LocalDate day = app.today;
            History.Totals t = app.history.day(day);
            String description = app.date(day)+", "+t.views+" Reels  ·  "+app.duration(t.time)+"  ·  3 sessions";
            find(app.page,description).performClick();
            AlertDialog detail = ShadowAlertDialog.getLatestAlertDialog();
            assertNotNull(find(detail.getWindow().getDecorView(),app.number(t.views)));
            detail.dismiss();
            find(app.page,"Export viewing history").performClick();
            ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            shadowOf(android.os.Looper.getMainLooper()).idle();
            Intent picker = shadowOf(app).getNextStartedActivity();
            assertEquals(Intent.ACTION_CREATE_DOCUMENT,picker.getAction());
            assertEquals("reel-meter-history.csv",picker.getStringExtra(Intent.EXTRA_TITLE));
            assertTrue(picker.getBooleanExtra(Intent.EXTRA_LOCAL_ONLY,false));
            android.net.Uri uri = android.net.Uri.parse("content://test/history");
            CountDownLatch saved = new CountDownLatch(1);
            ByteArrayOutputStream out = new ByteArrayOutputStream() {
                @Override public void close() { saved.countDown(); }
            };
            shadowOf(app.getContentResolver()).registerOutputStreamSupplier(uri,() -> out);
            app.onActivityResult(Screen.HISTORY,Screen.RESULT_OK,new Intent().setData(uri));
            assertTrue(saved.await(3,TimeUnit.SECONDS));
            assertEquals(app.history.csv(),out.toString("UTF-8"));
        }
    }

    @Test public void trackingControlsRemainWithWidgetsHidden() throws Exception {
        try (var controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity app = controller.get();
            render(app,320,"empty");
            for (Widget widget : Widget.values())
                app.stats.prefs.edit().putBoolean(widget.key(),false).apply();
            sample(app);
            assertNotNull(find(app.page,"All widgets are hidden"));
            find(app.page,"Pause").performClick();
            assertTrue(app.stats.prefs.getBoolean(Stats.PAUSED,false));
            find(app.page,"Resume").performClick();
            assertFalse(app.stats.prefs.getBoolean(Stats.PAUSED,true));
            assertNotNull(find(app.page,"Settings"));
        }
    }

    @Test public void visibilityPersistsWithoutErasingData() throws Exception {
        try (var controller = Robolectric.buildActivity(SettingsActivity.class).setup()) {
            SettingsActivity settings = controller.get();
            render(settings,390,"settings");
            settings.stats.add(settings.today,9000,3,1,9000);
            find(settings.page,"Activity heatmap").performClick();
        }
        try (var controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity app = controller.get();
            assertNull(find(app.page,"Earlier weeks"));
            assertEquals(3,app.history.all.views);
        }
    }
}
