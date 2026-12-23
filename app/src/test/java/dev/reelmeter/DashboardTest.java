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
            assertNotNull(find(app.page,"Hourly data starts with v1.4. Watch short videos to fill this chart."));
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
            String description = app.date(day)+", "+t.views+" views  ·  "+app.duration(t.time)+"  ·  3 sessions";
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
    @Test public void widgetsAndDateRange() throws Exception {
        try (var controller = Robolectric.buildActivity(RangeActivity.class).setup()) {
            RangeActivity app = controller.get();
            for (int i=0; i<40; i++)
                app.stats.add(app.today.minusDays(i),(9+i)*11000L,9+i,2,(9+i)*8000L);
            Patterns p = new Patterns();
            p.observe(18*3600000+2500,2000,true,2000);
            app.stats.save(app.today,0,0,0,0,p);
            app.refresh();
            assertEquals(30,app.history.all.days);
            String[] csv = app.historyCsv(new History(app.stats.prefs.getAll())).split("\r\n");
            assertEquals(31,csv.length);
            assertTrue(csv[1].startsWith(app.today.minusDays(29).toString()));
            assertTrue(csv[30].endsWith(",1,1,2000"));
            for (String line : csv) assertEquals(58,line.split(",",-1).length);
            render(app,390,"range");
            preview(app.page,390,"range-top",0,app.page.getChildAt(2).getBottom()+app.dp(14),2);
            find(app.page,"Older days").performClick();
            assertNotNull(find(app.page,"Newer days"));
            find(app.page,"Export this range (.csv)").performClick();
            ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            shadowOf(android.os.Looper.getMainLooper()).idle();
            Intent picker = shadowOf(app).getNextStartedActivity();
            assertTrue(picker.getStringExtra(Intent.EXTRA_TITLE).contains(app.today.toString()));

            ((View)find(app.page,"From").getParent()).performClick();
            android.app.DatePickerDialog dialog = (android.app.DatePickerDialog)ShadowAlertDialog.getLatestAlertDialog();
            LocalDate selected = app.today.minusDays(3);
            dialog.updateDate(selected.getYear(),selected.getMonthValue()-1,selected.getDayOfMonth());
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            shadowOf(android.os.Looper.getMainLooper()).idle();
            assertEquals(4,app.history.all.days);
            assertEquals(5,app.historyCsv(new History(app.stats.prefs.getAll())).lines().count());
            app.page.removeAllViews();
            app.label(app.page,"Android home screen widgets",21,Screen.INK,true);
            for (boolean week : new boolean[]{false,true}) {
                View widget = HomeWidget.content(app,week,app.today).apply(app,app.page);
                assertNotNull(find(widget,week ? "84 Reels" : "9 Reels"));
                app.space(app.page,14);
                app.page.addView(widget,app.dp(220),app.dp(112));
            }
            render(app,390,"launcher");
            preview(app.page,390,"widgets",0,app.page.getHeight(),2);
        }
    }

    @Test public void dragSnapAndLock() {
        var controller = Robolectric.buildService(MeterService.class).create();
        MeterService service = controller.get();
        var prefs = new Stats(service).prefs;
        Badge badge = new Badge(service,prefs);
        Goals goals = new Goals(prefs);
        badge.show(goals,1,5000,1,5000);
        TextView label = ReflectionHelpers.getField(badge,"label");
        var layout = (android.view.WindowManager.LayoutParams)label.getLayoutParams();
        assertNotNull(layout);
        label.dispatchTouchEvent(android.view.MotionEvent.obtain(0,0,0,10,10,0));
        assertTrue(label.performLongClick());
        label.dispatchTouchEvent(android.view.MotionEvent.obtain(0,520,2,740,500,0));
        label.dispatchTouchEvent(android.view.MotionEvent.obtain(0,550,1,740,500,0));
        assertEquals(1f,prefs.getFloat("badgeX",-1),0);
        assertTrue(prefs.getFloat("badgeY",-1)>.1f);
        int savedY = layout.y;
        badge.hide();
        prefs.edit().putBoolean(Badge.LOCK,true).apply();
        badge.show(goals,1,5000,1,5000);
        assertEquals(savedY,layout.y);
        assertTrue((layout.flags & android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)!=0);
        badge.hide();
        controller.destroy();
    }

    @Test public void localBackupRoundTripAndRejectCorruption() throws Exception {
        try (var controller = Robolectric.buildActivity(SettingsActivity.class).setup()) {
            SettingsActivity app = controller.get();
            Patterns p = new Patterns();
            p.observe(43200000,0,true,-1);
            app.stats.save(app.today,3000,2,1,3000,p);
            app.stats.add(app.today.minusDays(1),10000,3,1,10000);
            app.stats.prefs.edit().putInt(Goals.COUNT,44).putBoolean(Badge.LOCK,true)
                    .putFloat("badgeX",0.7f).putString("unrelated","never export").apply();
            byte[] bytes = Backup.create(app.stats.prefs.getAll());
            assertFalse(new String(bytes,java.nio.charset.StandardCharsets.UTF_8).contains("never export"));
            Backup file = Backup.read(new java.io.ByteArrayInputStream(bytes));
            app.stats.prefs.edit().clear().putBoolean(Stats.PAUSED,true).putBoolean(Stats.LOG,false).apply();
            file.replace(app.stats.prefs);
            app.refresh();
            assertTrue(app.stats.prefs.getBoolean(Stats.PAUSED,false));
            assertFalse(app.stats.prefs.getBoolean(Stats.LOG,true));
            assertTrue(app.stats.prefs.getBoolean(Badge.LOCK,false));
            assertEquals(44,app.stats.prefs.getInt(Goals.COUNT,0));
            assertEquals(.7f,app.stats.prefs.getFloat("badgeX",0),.0001);
            assertEquals(5,app.history.all.views);
            assertEquals(1,app.history.details(app.today).views(12));
            assertNull(app.history.details(app.today.minusDays(1)));
            assertThrows(java.io.IOException.class,() ->
                    Backup.read(new java.io.ByteArrayInputStream(bytes,0,bytes.length-1)));
            bytes[bytes.length-1] ^= 1;
            assertThrows(java.io.IOException.class,() -> Backup.read(new java.io.ByteArrayInputStream(bytes)));
            assertEquals(2,app.stats.get(app.today,"views"));
            render(app,390,"backup");
            preview(app.page,390,"data",app.page.getChildAt(2).getBottom(),
                    app.page.getChildAt(5).getBottom()+app.dp(14),2);
        }
    }
    @Test public void correctionsAndSuspendedPanels() throws Exception {
        try (var controller=Robolectric.buildActivity(DiagnosticsActivity.class).setup()) {
            DiagnosticsActivity app=controller.get();
            app.stats.add(app.today,20000,20,1,20000);
            app.stats.correct(app.today,16);
            app.stats.add(app.today,1000,1,0,21000);
            app.getSharedPreferences("battery",0).edit().putLong("next",1L)
                    .putString("row0","300000,80,79,,,false,false,280,65,108,true").apply();
            app.refresh();
            assertEquals(17,app.history.all.views);
            render(app,390,"diagnostics");
            Backup.read(new java.io.ByteArrayInputStream(Backup.create(app.stats.prefs.getAll()))).replace(app.stats.prefs);
            assertEquals(17,app.stats.views(app.today));
            find(app.page,"Reset to detected count").performClick();
            assertEquals(21,app.history.all.views);
            assertTrue(Swipe.panel("comments_recycler_view"));
            assertTrue(Swipe.panel("share_sheet_root"));
            Counter c=new Counter((d,ms,v,s,l) -> {});
            c.observe(app.today,0,0,0);
            c.observe(app.today,150,-1,100);
            c.observe(app.today,200,-1,-120);
            c.observe(app.today,260,-1,100);
            c.suspend();
            c.observe(app.today,10000,1,0);
            assertEquals(2,c.sessionViews());
            assertEquals(260,c.sessionTime());
        }
    }

    @Test public void calendarReports() throws Exception {
        try (var controller=Robolectric.buildActivity(ReportsActivity.class).setup()) {
            ReportsActivity app=controller.get();
            for(int n=0;n<80;n++) {
                Patterns p=new Patterns();
                p.observe(23*3600000+30000,15000,true,1800);
                p.observe(17*3600000+30000,8500,true,8500);
                p.completed(n%2==0 ? 50000 : 250000);
                p.completed(600000);
                app.stats.save(app.today.minusDays(n),800000+n*10000L,70+n,2,600000,p);
            }
            app.refresh();
            find(app.page,"Month").performClick();
            render(app,390,"report");
            find(app.page,"Year").performClick();
            assertNotNull(find(app.page,"Session lengths"));
            find(app.page,"Previous period").performClick();
            assertNotNull(find(app.page,"Next period"));
            assertEquals(1,app.history.details(app.today).sessions(2));
        }
    }

    @Test public void wellbeingRules() throws Exception {
        try (var controller=Robolectric.buildActivity(WellbeingActivity.class).setup()) {
            WellbeingActivity app=controller.get();
            for (int i=1;i<=8;i++) app.stats.add(app.today.minusDays(i),900000,45,2,600000);
            app.stats.prefs.edit().putBoolean("weekend",true).putInt(Goals.COUNT,80)
                    .putInt("weekCount",60).putBoolean("focus",true).apply();
            app.refresh();
            assertEquals(60,new Goals(app.stats.prefs,LocalDate.of(2026,12,26)).count);
            assertEquals(80,new Goals(app.stats.prefs,LocalDate.of(2026,12,25)).count);
            assertTrue(Goals.focus(23*60,1320,420));
            assertTrue(Goals.focus(10,1320,420));
            assertFalse(Goals.focus(420,1320,420));
            assertEquals(8,app.streak());
            render(app,390,"wellbeing");
        }
    }

    @Test public void personalizeAndProtect() throws Exception {
        try (var controller=Robolectric.buildActivity(SettingsActivity.class).setup()) {
            SettingsActivity app=controller.get();
            app.stats.add(app.today,150000,33,2,105000);
            Widget.move(app.stats.prefs,Widget.SWIPES,Widget.TODAY);
            app.refresh();
            assertEquals(Widget.SWIPES,Widget.ordered(app.stats.prefs).get(0));
            render(app,390,"personal");
            preview(app.page,390,"customize",0,app.page.getChildAt(2).getBottom()+app.dp(12),2);
            byte[] plain=Backup.create(app.stats.prefs.getAll());
            char[] secret=java.util.UUID.randomUUID().toString().toCharArray();
            byte[] encrypted=ProtectedFile.seal(plain,secret);
            assertTrue(ProtectedFile.encrypted(encrypted));
            assertEquals(1,ProtectedFile.open(encrypted,secret).days);
            assertThrows(java.security.GeneralSecurityException.class,() -> ProtectedFile.open(encrypted,new char[]{'x'}));
            encrypted[encrypted.length-1]^=1;
            assertThrows(java.security.GeneralSecurityException.class,() -> ProtectedFile.open(encrypted,secret));
            assertEquals(1,Backup.read(new java.io.ByteArrayInputStream(plain)).days);
            app.page.removeAllViews();
            for (Class<?> kind : new Class<?>[]{HomeWidget.Goal.class,HomeWidget.Time.class}) {
                View widget=HomeWidget.alternate(app,kind).apply(app,app.page);
                app.page.addView(widget,app.dp(220),app.dp(110));
            }
            render(app,390,"alternates");
        }
        try (var controller=Robolectric.buildActivity(ReportsActivity.class).setup()) {
            ReportsActivity app=controller.get();
            for(int i=0;i<7;i++) app.stats.add(app.today.minusDays(i),200000+i*50000,10+i*7,3,50000);
            app.refresh();
            Bitmap image=ReportImage.draw(app,app.today.minusDays(6),app.today,app.history);
            File file=new File("build/test-previews/week.png");
            file.getParentFile().mkdirs();
            try (FileOutputStream stream=new FileOutputStream(file)) {
                assertTrue(image.compress(Bitmap.CompressFormat.PNG,100,stream));
            }
        }
    }


    @Test public void combinedDashboardAndFilteredExports() throws Exception {
        Platform ig=Platform.INSTAGRAM, yt=Platform.YOUTUBE;
        Intent report, range;
        try (var controller=Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity app=controller.get();
            enable(app);
            var prefs=app.stats.prefs;
            assertArrayEquals(new String[]{"com.instagram.android"},Platform.allowed(prefs));
            app.stats.add(app.today.minusDays(2),30000,4,1,30000);
            app.stats.add(app.today,150000,19,2,90000);
            app.stats.correct(app.today,20);
            app.stats.platform=yt;
            Patterns details=new Patterns();
            details.observe(43200000,0,true,-1);
            app.stats.save(app.today,258000,22,2,150000,details);
            app.stats.add(app.today.minusDays(1),90000,8,1,90000);
            app.stats.platform=ig;
            app.stats.add(app.today,87000,7,1,87000);
            prefs.edit().putInt(yt.prefix+Goals.COUNT,20).putInt(ig.prefix+Goals.COUNT,20)
                    .putInt(yt.prefix+Goals.MINUTES,15).putBoolean(yt.toggle,true).apply();
            app.refresh();
            assertEquals(49,app.history.day(app.today).views);
            assertEquals(495000,app.history.day(app.today).time);
            assertEquals(30,ig.history(prefs.getAll()).all.views);
            assertEquals(0,ig.history(prefs.getAll()).day(app.today.minusDays(1)).views);
            assertEquals(30,yt.history(prefs.getAll()).all.views);
            assertEquals(1,yt.history(prefs.getAll()).details(app.today).views(12));
            assertTrue(new Goals(prefs,yt,app.today).due(prefs,app.today,22,0));
            assertFalse(new Goals(prefs,yt,app.today).due(prefs,app.today,22,0));
            assertTrue(new Goals(prefs,ig,app.today).due(prefs,app.today,26,0));
            assertNotNull(find(app.page,"By app"));
            assertNotNull(find(app.page,"Manual correction  ·  +1 view"));
            render(app,390,"multi");
            preview(app.page,390,"combined",0,app.page.getChildAt(3).getBottom()+app.dp(14),2);
            var backup=Backup.read(new java.io.ByteArrayInputStream(Backup.create(prefs.getAll())));
            prefs.edit().clear().putBoolean(ig.toggle,false).apply();
            backup.replace(prefs);
            assertFalse(Platform.any(prefs));
            assertEquals("dev.reelmeter.disabled",Platform.allowed(prefs)[0]);
            assertEquals(20,prefs.getInt(yt.prefix+Goals.COUNT,0));
            assertEquals(30,yt.history(prefs.getAll()).all.views);
            assertEquals(30,ig.history(prefs.getAll()).all.views);
            assertEquals(61,new History(prefs.getAll()).all.views);
            assertEquals(1,yt.history(prefs.getAll()).details(app.today).views(12));
        }
        try (var controller=Robolectric.buildActivity(PlatformsActivity.class).setup()) {
            PlatformsActivity app=controller.get();
            for (Platform p : Platform.values()) find(app.page,p.label).performClick();
            assertTrue(Platform.YOUTUBE.enabled(app.stats.prefs));
            assertArrayEquals(new String[]{"com.instagram.android","com.google.android.youtube"},Platform.allowed(app.stats.prefs));
            assertEquals(4,app.page.getChildCount());
            app.refresh();
            render(app,390,"apps-all");
            preview(app.page,390,"apps",0,app.page.getChildAt(3).getBottom()+app.dp(14),2);
            View youtube=app.page.getChildAt(3);
            find(youtube,"Reports").performClick();
            report=shadowOf(app).getNextStartedActivity();
            find(youtube,"Dates & CSV").performClick();
            range=shadowOf(app).getNextStartedActivity();
        }
        try (var controller=Robolectric.buildActivity(ReportsActivity.class,report).setup()) {
            ReportsActivity app=controller.get();
            assertEquals(yt,app.source);
            assertEquals(30,app.history.all.views);
            render(app,390,"yt-report");
            preview(app.page,390,"shorts",0,app.page.getChildAt(3).getBottom()+app.dp(14),2);
        }
        try (var controller=Robolectric.buildActivity(RangeActivity.class,range).setup()) {
            RangeActivity app=controller.get();
            assertEquals(yt,app.source);
            assertTrue(app.exportName().startsWith("reel-meter-yt-"));
            assertEquals(30,app.history.all.views);
            assertTrue(app.historyCsv(app.snapshot()).contains(app.today+",22,258000,"));
            assertFalse(app.historyCsv(app.snapshot()).contains(app.today+",49,"));
        }
    }

    @Test public void legacyBackupIsInstagramOnly() throws Exception {
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        java.io.DataOutputStream out=new java.io.DataOutputStream(bytes);
        out.writeInt(0x524d4201);
        out.writeInt(1);
        out.writeLong(20000);
        for(long n : new long[]{5,30000,1,30000}) out.writeLong(n);
        out.writeUTF("0,".repeat(50)+"0");
        out.writeUTF("");
        java.util.zip.CRC32 crc=new java.util.zip.CRC32();
        crc.update(bytes.toByteArray());
        out.writeLong(crc.getValue());
        try (var controller=Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity app=controller.get();
            Backup.read(new java.io.ByteArrayInputStream(bytes.toByteArray())).replace(app.stats.prefs);
            assertEquals(5,Platform.INSTAGRAM.history(app.stats.prefs.getAll()).all.views);
            assertEquals(0,Platform.YOUTUBE.history(app.stats.prefs.getAll()).all.days);
        }
    }


    @Test public void versionAndContactOpenOnlyPublicLinks() throws Exception {
        try (var controller=Robolectric.buildActivity(SettingsActivity.class).setup()) {
            SettingsActivity app=controller.get();
            assertNotNull(find(app.page,"About Reel Meter"));
            assertNotNull(find(app.page,"v"+BuildConfig.VERSION_NAME+"  ›"));
        }
        try (var controller=Robolectric.buildActivity(AboutActivity.class).setup()) {
            AboutActivity app=controller.get();
            assertNotNull(find(app.page,"Version "+BuildConfig.VERSION_NAME+"  ·  Build "+BuildConfig.VERSION_CODE));
            assertNotNull(find(app.page,"Tushar Sukhwal"));
            app.stats.add(app.today,12345,4,1,12345);
            render(app,390,"about");
            preview(app.page,390,"about",0,app.page.getHeight(),2);
            find(app.page,"Contact via GitHub Issues").performClick();
            Intent contact=shadowOf(app).getNextStartedActivity();
            assertEquals(Intent.ACTION_VIEW,contact.getAction());
            assertEquals("https://github.com/Tushar-Sukhwal/ReelMeter/issues",contact.getDataString());
            assertNull(contact.getExtras());
            assertNull(contact.getClipData());
            ((View)find(app.page,"Release notes").getParent()).performClick();
            Intent notes=shadowOf(app).getNextStartedActivity();
            assertEquals(AboutActivity.REPO+"/releases/tag/v"+BuildConfig.VERSION_NAME,notes.getDataString());
            assertNull(notes.getExtras());
        }
    }


    @Test public void upgradeSeparatesRetiredMeasurementsAndPreservesBackups() throws Exception {
        try (var controller=Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity app=controller.get();
            var prefs=app.stats.prefs;
            String day=app.today.toString(), previous=app.today.minusDays(1).toString();
            Patterns active=new Patterns(), old=new Patterns();
            active.observe(43200000,0,true,-1);
            old.observe(3600000,0,true,-1);
            var edit=prefs.edit().clear().putBoolean("track_fb",true).putBoolean("track_tt",true)
                    .putBoolean("mixed",true).putBoolean(Platform.YOUTUBE.toggle,true)
                    .putInt("fb:"+Goals.COUNT,15).putLong(day+"adjust",-1);
            String[] ids={"ig:","yt:","fb:","tt:"};
            for (int i=0;i<ids.length;i++) {
                String key=ids[i]+day;
                edit.putLong(key+"views",i+1).putLong(key+"sessions",1)
                        .putLong(key+"longest",(i+1)*1000L).putLong(key+"time",(i+1)*1000L)
                        .putString(key+Patterns.KEY,(i<2 ? active : old).encode());
            }
            edit.putLong(day+"views",10).putLong(day+"sessions",4).putLong(day+"longest",4000)
                    .putLong(day+"time",10000).putLong("ig:"+previous+"views",0);
            for (String prefix : new String[]{"","tt:"}) {
                edit.putLong(prefix+previous+"views",5).putLong(prefix+previous+"time",5000)
                        .putLong(prefix+previous+"sessions",1).putLong(prefix+previous+"longest",5000);
            }
            edit.apply();
            Stats current=new Stats(app);
            assertArrayEquals(new String[]{"com.instagram.android","com.google.android.youtube"},Platform.allowed(prefs));
            assertFalse(prefs.contains("track_fb"));
            assertFalse(prefs.contains("track_tt"));
            assertFalse(prefs.contains("fb:"+Goals.COUNT));
            assertEquals(2,current.views(app.today));
            assertEquals(0,current.views(app.today.minusDays(1)));
            assertEquals(3000,current.get(app.today,"time"));
            assertEquals(2000,current.get(app.today,"longest"));
            assertEquals(2,current.get(app.today,"sessions"));
            assertEquals(2,app.snapshot().details(app.today).views(12));
            assertEquals(0,app.snapshot().details(app.today).views(1));
            assertFalse(app.snapshot().csv().contains(previous));
            current.add(app.today,1000,2,1,1000);
            var file=Backup.read(new java.io.ByteArrayInputStream(Backup.create(prefs.getAll())));
            assertEquals(1,file.days);
            prefs.edit().clear().apply();
            file.replace(prefs);
            assertEquals(4,new Stats(app).views(app.today));
            assertEquals(5,prefs.getLong("tt:"+previous+"views",0));
            assertEquals(3,Platform.INSTAGRAM.history(prefs.getAll()).all.views);
            assertEquals(2,Platform.YOUTUBE.history(prefs.getAll()).all.views);
            assertEquals(1,app.snapshot().all.days);
            assertEquals(4000,app.snapshot().all.time);
            assertArrayEquals(new String[]{"com.instagram.android"},Platform.allowed(prefs));
        }
    }


    @Test public void oldArchiveAloneCannotEnableTrackingOrPopulateReports() throws Exception {
        try (var controller=Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity app=controller.get();
            var prefs=app.stats.prefs;
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            java.io.DataOutputStream out=new java.io.DataOutputStream(bytes);
            out.writeInt(0x524d4202);
            out.writeInt(1);
            out.writeLong(app.today.toEpochDay());
            for (int i=0;i<2;i++) {
                if (i==1) { out.writeBoolean(true); out.writeUTF("fb"); }
                for (long n : new long[]{5,30000,1,30000}) out.writeLong(n);
                out.writeUTF("");
            }
            out.writeUTF("");
            out.writeUTF("fb:limitCount");
            out.writeUTF("10");
            out.writeUTF("");
            java.util.zip.CRC32 crc=new java.util.zip.CRC32();
            crc.update(bytes.toByteArray());
            out.writeLong(crc.getValue());
            var file=Backup.read(new java.io.ByteArrayInputStream(bytes.toByteArray()));
            assertEquals(0,file.days);
            file.replace(prefs);
            app.refresh();
            assertFalse(Platform.multiple(prefs));
            assertFalse(prefs.contains("fb:limitCount"));
            assertEquals(0,app.history.all.days);
            assertEquals(0,app.stats.views(app.today));
            assertEquals(5,prefs.getLong("fb:"+app.today+"views",0));
            app.stats.add(app.today,9000,2,1,9000);
            assertEquals(2,app.snapshot().all.views);
            assertEquals(2,Platform.INSTAGRAM.history(prefs.getAll()).all.views);
        }
    }


    private void swipe(MainActivity app,int dx,int dy) {
        long start=android.os.SystemClock.uptimeMillis();
        int[] actions={0,2,2,1};
        for (int i=0;i<actions.length;i++) {
            float x=app.dp(195+dx*i/3), y=app.dp(310+dy*i/3);
            android.view.MotionEvent event=android.view.MotionEvent.obtain(start,start+i*60,actions[i],x,y,0);
            app.scroll.dispatchTouchEvent(event);
            event.recycle();
        }
        shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(250));
    }

    @Test public void swipeHomeAndEnableShortsWithoutLeavingDashboard() throws Exception {
        var service=Robolectric.buildService(MeterService.class).create();
        service.get().onServiceConnected();
        try (var controller=Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity app=controller.get();
            sample(app);
            var prefs=app.stats.prefs;
            long ig=app.history.all.views;
            app.stats.platform=Platform.YOUTUBE;
            app.stats.add(app.today,84000,8,1,84000);
            app.stats.add(app.today.minusDays(2),175000,16,2,90000);
            app.refresh();
            assertEquals(ig+24,app.history.all.views);
            assertFalse(Platform.YOUTUBE.enabled(prefs));
            assertNotNull(find(app.page,"Track Shorts"));
            find(app.page,"Track Shorts").performClick();
            assertTrue(Platform.YOUTUBE.enabled(prefs));
            render(app,390,"overview-full");
            preview(app.page,390,"overview",0,app.page.getChildAt(3).getBottom()+app.dp(14),2);
            swipe(app,-150,3);
            assertEquals(Platform.INSTAGRAM,app.source);
            assertEquals(ig,app.history.all.views);
            assertNull(find(app.page,"By app"));
            assertEquals("reel-meter-ig-history.csv",app.exportName());
            render(app,390,"instagram-full");
            preview(app.page,390,"reels",0,app.page.getChildAt(3).getBottom()+app.dp(14),2);
            swipe(app,-150,8);
            assertEquals(Platform.YOUTUBE,app.source);
            assertEquals(24,app.history.all.views);
            assertEquals("reel-meter-yt-history.csv",app.exportName());
            assertTrue(app.historyCsv(app.snapshot()).contains(app.today+",8,84000,"));
            find(app.page,"Custom date range").performClick();
            assertEquals("yt",shadowOf(app).getNextStartedActivity().getStringExtra("source"));
            find(app.page,"Weekly, monthly & annual reports").performClick();
            assertEquals("yt",shadowOf(app).getNextStartedActivity().getStringExtra("source"));
            render(app,390,"youtube-full");
            preview(app.page,390,"youtube",0,app.page.getChildAt(3).getBottom()+app.dp(14),2);
            swipe(app,6,-140);
            assertEquals(Platform.YOUTUBE,app.source);
            find(app.page,"Track YouTube Shorts").performClick();
            assertFalse(Platform.YOUTUBE.enabled(prefs));
            assertTrue(Platform.INSTAGRAM.enabled(prefs));
            assertEquals(24,app.history.all.views);
            swipe(app,150,5);
            assertEquals(Platform.INSTAGRAM,app.source);
            find(app.page,"Shorts").performClick();
            assertEquals(Platform.YOUTUBE,app.source);
            assertFalse(Platform.YOUTUBE.enabled(prefs));
            controller.recreate();
            assertEquals(Platform.YOUTUBE,controller.get().source);
            find(controller.get().page,"All").performClick();
            assertEquals(ig+24,controller.get().history.all.views);
        } finally { service.destroy(); }
    }


    private static void gesture(MainActivity app,int x,int y,int dx,int dy,boolean cancel) {
        long start=android.os.SystemClock.uptimeMillis();
        int[] actions={0,2,2,2,cancel ? 3 : 1};
        for (int i=0;i<actions.length;i++) {
            var touch=android.view.MotionEvent.obtain(start,start+i*30,actions[i],
                    x+dx*i/4f,y+dy*i/4f,0);
            app.scroll.dispatchTouchEvent(touch);
            touch.recycle();
        }
        shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(300));
    }

    @Test @Config(sdk={26,31,35},qualifiers="w320dp-h600dp-xhdpi")
    @GraphicsMode(GraphicsMode.Mode.LEGACY)
    public void narrowDashboardDistinguishesSwipeFromSwitchTap() throws Exception {
        try (var controller=Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity app=controller.get();
            var prefs=app.stats.prefs;
            View scroll=app.scroll;
            int w=app.dp(320), h=app.dp(600);
            scroll.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
            scroll.layout(0,0,w,h);
            View shorts=find(app.page,"Track Shorts");
            int[] coords=new int[2];
            shorts.getLocationInWindow(coords);
            int[] origin=new int[2];
            scroll.getLocationInWindow(origin);
            int x=coords[0]-origin[0]+shorts.getWidth()-app.dp(20);
            int y=coords[1]-origin[1]+shorts.getHeight()/2;
            assertTrue(x>0 && x<w && y>0 && y<h);
            gesture(app,x,y,-app.dp(120),2,true);
            assertNull(app.source);
            assertFalse(Platform.YOUTUBE.enabled(prefs));
            gesture(app,x,y,-app.dp(120),0,false);
            assertEquals(Platform.INSTAGRAM,app.source);
            assertFalse(Platform.YOUTUBE.enabled(prefs));
            assertTrue(Platform.INSTAGRAM.enabled(prefs));
            gesture(app,x,y,-app.dp(120),0,false);
            assertEquals(Platform.YOUTUBE,app.source);
            assertFalse(Platform.YOUTUBE.enabled(prefs));
            gesture(app,x,y,-app.dp(120),0,false);
            assertEquals(Platform.YOUTUBE,app.source);
            gesture(app,w/2,h/2,0,-app.dp(126),false);
            assertTrue("vertical scrolling",scroll.getScrollY()>0);
            assertEquals(Platform.YOUTUBE,app.source);
            find(app.page,"All").performClick();
            shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(300));
            assertEquals(0,scroll.getScrollY());
            gesture(app,x,y,0,0,false);
            assertTrue("single tap enables Shorts",Platform.YOUTUBE.enabled(prefs));
            assertTrue(Platform.INSTAGRAM.enabled(prefs));
        }
    }

}
