# Reel Meter

Reel Meter estimates short video views and screen time on Android 8.0 and later. All processing happens on the device. Instagram Reels is enabled by default. YouTube Shorts, Facebook Reels and TikTok are optional. It starts collecting after you enable the service. It cannot recover earlier activity.

## What's new in 2.0

- Open **Settings → Apps & limits** to opt in to YouTube Shorts, Facebook Reels or TikTok. Instagram Reels remains the default. Each tracker has its own daily view and time reminders.
- See today’s breakdown by app, combined totals, per-app reports and filtered CSV exports. Corrections adjust the combined count and leave individual detections intact.
- **Settings → About Reel Meter** shows the installed version and build, developer contact via public GitHub Issues, release notes and source code. Links open externally without attaching usage data.
- Install over a previous signed version to keep your history. Earlier activity is attributed to Instagram. Restoring a backup keeps the apps selected on this phone. Backups made by v2.0 require v2.0 or newer.
- New trackers are experimental. App layouts and accessibility events vary, so counts may be missed or duplicated. Previews use synthetic data. Tested with simulated Android screens and events. Live app accuracy and battery impact still need device testing.

<p>
  <img src="docs/v2.0/combined.png" width="23%" alt="combined with sample data"/>
  <img src="docs/v2.0/apps.png" width="23%" alt="apps with sample data"/>
  <img src="docs/v2.0/shorts.png" width="23%" alt="shorts with sample data"/>
  <img src="docs/v2.0/about.png" width="23%" alt="about with sample data"/>
</p>

## Try it

Install the [latest signed APK](https://github.com/Tushar-Sukhwal/ReelMeter/releases/latest) on your phone. See the [changelog](CHANGELOG.md) for upgrade notes. Open Reel Meter, choose **Open Accessibility settings**, select **Reel Meter** and enable it. Android grants broad screen-reading access to accessibility services. Only enable this if you are comfortable with that access. Disable it in the same settings to revoke access.

If you enable another app in **Settings → Apps & limits**, verify it separately. Test its ordinary feed and then its short video viewer. Switching apps starts a separate session. Detection uses viewer IDs and, on Facebook and TikTok, may rely on a large scrolling feed with playback and action controls. If the expected signals are missing, no view may register. Reel Meter does not fall back to counting all time in the app.

Open Instagram and watch three full-screen Reels for about five seconds each. Return to the dashboard. Expect roughly three views, 15 seconds, and one session. Tap a bar to inspect a day. Check that time stops when you lock the screen or switch apps, and that browsing the home feed does not add views. Pause and erase can be tested separately. Erase also pauses collection.

## Contact

Developed by [Tushar Sukhwal](https://github.com/Tushar-Sukhwal). For questions and bug reports, use [GitHub Issues](https://github.com/Tushar-Sukhwal/ReelMeter/issues). Include your app version from **Settings → About Reel Meter** and steps to reproduce the issue. Reports are public. Leave out personal data, logs, backups and passwords.

## Diagnostics and corrections

- Open **Settings → Diagnostics & corrections** to check service status, app CPU time, scroll events and viewer scans. Choose a recorded date to adjust its count or restore the detected value. Corrections leave raw timing and hourly data intact.
- Quick direction reversals are handled separately from duplicate swipe events. Recognized comment and share panels suspend timing and retain the current position. Horizontal lists are ignored.
- Skip repeat scans of unchanged screens. Compare quick skips under three seconds with longer views in Swipe habits.

Tested on simulated events and local sample data. Device-specific accuracy and battery savings are unmeasured.

<p>
  <img src="docs/v1.6/diagnostics.png" width="30%" alt="diagnostics with sample data"/>
</p>

## Calendar reports

- Open **Reports & insights** in Settings or scroll to the bottom of Home. Browse calendar weeks, months and years and jump to any date.
- Compare weekend and weekday averages, busiest hours, late-night use (10 pm to 6 am), quick skips and the highest and lowest recorded days.
- See estimated time saved against the previous period's average per active day. Missing days are excluded. Grouped session lengths start with sessions completed in this version.

All summaries run on-device. Verified with synthetic Android activity.

<p>
  <img src="docs/v1.7/report.png" width="30%" alt="report with sample data"/>
</p>

## Focus and wellbeing

- Open **Settings → Focus & wellbeing** to set weekday and weekend limits, schedule local focus hours and review your goal streak. Streaks use consecutive recorded days through yesterday under your current limits.
- Try a suggested daily time 10% below your average on active days in the previous two weeks. Applying it is optional.
- Choose a session timer on entry, full-screen break reminders or a cooldown reminder on return after reaching a daily limit. These options start off and can always be dismissed. The cooldown lasts only while the service remains running.

Tested with simulated Android activity. Check reminder timing on your device.

<p>
  <img src="docs/v1.8/wellbeing.png" width="30%" alt="wellbeing with sample data"/>
</p>

## Personalization and backups

- Drag dashboard sections into your preferred order, or tap a handle to move one to the top. Try AMOLED black or Android 12+ system accents.
- Customize the floating counter shape and progress ring. Add a daily goal or screen time widget to your launcher.
- Save a weekly report as a PNG. Sharing it requires a separate action.
- New backups require a password. Keep it safe, as there is no recovery. Older unencrypted backups can still be restored. CSV and PNG exports remain unencrypted.
- Tested backup round trips, wrong passwords, damaged files, widget layouts and report rendering on simulated Android. The previews use sample data. Physical device and launcher checks are still pending.

<p>
  <img src="docs/v1.9/customize.png" width="30%" alt="customize with sample data"/>
  <img src="docs/v1.9/week.png" width="30%" alt="week with sample data"/>
  <img src="docs/v1.9/alternates.png" width="30%" alt="alternates with sample data"/>
</p>

## Widgets and local files

- Tap the calendar icon to pick an inclusive date range. Compare daily totals, hourly activity and swipe habits. Export the selected days with hourly and swipe columns. Missing historical detail stays blank.
- Add Today, 7 days, Daily goal or Screen time widgets from **Settings → Android home screen** or your launcher's widget picker. Widgets show saved totals to anyone who can see the home screen. Tap a widget to open Reel Meter.
- In **Settings → Your data**, save a local .rmb backup of history, display preferences and limits. Restore checks the file and asks before replacing those records. Your battery log, logging choice and tracking pause state remain unchanged.

Install directly over an earlier signed release. New backups are password protected. Backups made before 1.9, CSVs and report images are unencrypted. Choose a private local folder and keep these files out of synced storage. Tested with simulated Android events, widgets and files. Live app and device-specific launcher behaviour remain unverified.

<p>
  <img src="docs/v1.5/range-top.png" width="30%" alt="range-top with sample data"/>
  <img src="docs/v1.5/widgets.png" width="30%" alt="widgets with sample data"/>
  <img src="docs/v1.5/data.png" width="30%" alt="data with sample data"/>
</p>

## Summary dashboard

These Android UI previews use synthetic data.

<p>
  <img src="docs/v1.2/dashboard.png" width="30%" alt="Today, all-time totals and the activity heatmap"/>
  <img src="docs/v1.2/trends.png" width="30%" alt="Weekly trend and session statistics"/>
  <img src="docs/v1.2/settings.png" width="30%" alt="Seven dashboard visibility switches"/>
</p>

- **Today** shows estimated views and screen time. Tap it for details. **All time** covers every saved day, including data recorded before this update.
- **Activity** displays 13 weeks per page, starting on Monday. Gray means no recorded activity. The four shades of green each cover a quarter of your highest daily value for the selected metric. Darker means more. Tap a date or use the arrows to browse earlier weeks.
- **Trends** shows daily totals for the last 7 or 30 days, or monthly totals for the current month and previous 11. The current period is incomplete. Tap bars for details.
- **Session details** includes average session length, longest session and Reels per minute. **By weekday** sums all recorded dates for each weekday. **Busiest days** uses the latest date in a tie.
- Choose **Settings → Dashboard widgets** to hide cards. Your choices and chart filters persist locally. Hiding a card does not pause tracking or remove its data.

## Counter and reminders

- Hold and drag the badge in Instagram. Its position is saved. In **Settings → Floating counter & limits**, switch off edge snapping for free placement or lock it to let taps pass through. The unlocked badge intercepts touches in its own area. By default it hides outside detected short videos.
- Choose a minimal count, daily count, count with time, session summary or goal. Adjust size, colour and opacity. Enable dark mode in Settings.
- Set optional daily count and time limits or repeating session breaks. The badge turns orange at 80% and red at 100%. Reminders never block scrolling. Optional vibration uses Android's VIBRATE permission.

Install over the previous signed release. Tested with simulated Android data. Instagram gestures and vibration still need validation on a phone.

<p>
  <img src="docs/v1.3/counter.png" width="30%" alt="counter with sample data"/>
  <img src="docs/v1.3/dark-top.png" width="30%" alt="dark-top with sample data"/>
</p>

## Hourly activity and comparisons

- Tap an hour in the activity heatmap to see local screen time and Reel arrivals. Choose today, 7 days, 30 days or all recorded history.
- Compare quick skips (under 3 seconds) with longer views and see the average time before a swipe. This includes revisits and excludes the final Reel when you exit.
- Compare the last 7 days with the preceding 7, check your longest session and see a yearly projection. The projection uses up to 30 completed calendar days since the first record and counts missing days as zero.

Only aggregate counts and durations are saved on your device. Hourly and swipe details start after this update. Older daily totals are preserved. Verified with simulated events and synthetic history.

<p>
  <img src="docs/v1.4/hourly.png" width="30%" alt="hourly with sample data"/>
  <img src="docs/v1.4/comparison.png" width="30%" alt="comparison with sample data"/>
</p>

## Export viewing history

Tap the download icon on Home or choose **Settings → Your data → Export viewing history (.csv)**. Choose a local destination. The standard CSV contains one row per active day in ascending date order. Fields include the local date, Reel count, screen time, sessions, longest session, average time per Reel and average session length. Durations use whole milliseconds. The averages divide total time by total views or sessions.

Per-app files use the same column names for compatibility. The reels columns count short video views for the selected app. The filename includes an app code (ig, yt, fb or tt). The Home download uses combined counts.

This file reveals dates and viewing habits. It contains no battery measurements, video content or account identifiers. It never uploads automatically from Reel Meter. Synced folders may send your copy elsewhere. Deleting history inside the app does not remove exported copies.

The custom range CSV adds 24 local hourly counts, 24 hourly durations in milliseconds, swipe count, quick skips and total milliseconds before swipes. A standard CSV cannot be used for restore. The backup uses a versioned binary format. From 1.9, new backups use AES-256-GCM and a key derived from your password using PBKDF2-HMAC-SHA256 with a random salt and 600,000 iterations. Save your password securely. The app does not store it. Restore replaces history and preferences instead of merging. Save your current backup before restoring an older one.

## What is measured

- Reel Meter filters events and the active window against your selected packages. Only the main Android apps are supported. Scroll events take priority. While a selected app is open, the tracker checks about every two seconds when the viewer, badge or log is active. It checks the package before traversing UI nodes. It uses visible view IDs, selected state, geometry and scroll indices. It does not extract captions, usernames, audio, images or video.
- A detected position counts immediately, even on a quick skip. Each position counts once within a continuous session. Returning to it still adds screen time. Reel Meter keeps only a temporary set of positions in memory. It does not identify individual videos.
- When page numbers are unavailable, the tracker estimates movement from vertical direction and groups deltas less than 135 milliseconds apart. Ambiguous scrolls from other lists and sideways photo swipes are ignored. Missing events, reused positions or rapid unnumbered swipes can cause inaccurate counts.
- Leaving the viewer, locking the phone, long observation gaps and local midnight reset the session. A Reel spanning midnight can count on both days. The average is tracked time divided by views.
- This is visible screen time. Pauses, overlays and ads can count. Reopening the viewer starts a new session and can count the same video again. App UI changes, unavailable accessibility IDs, scrolling inside the viewer and missing events can cause missed or extra counts. Validate on the intended phone and app versions before relying on the results.

## Floating count and battery log

Open **Settings → Floating counter & limits** for the badge or **Settings → Tracking** for the battery log. Both features start enabled and can be turned off separately. The floating count includes unsaved views. When locked it lets touches pass through and can remain visible for about two seconds after an app switch. Tracking pauses when you pause Reel Meter.

For a battery comparison, try two similar unplugged sessions with the same brightness, network and duration. Leave the battery log on and turn the badge off for one session. After each session open Reel Meter, select **Settings → Your data → Export battery log (.csv)** and choose a local folder such as Downloads. Clear the log between trials. For an independent baseline use Android's battery settings or ADB Batterystats with the accessibility service disabled, then enabled. The in-app log only runs with tracking enabled.

Each row covers up to about five minutes in a selected app, or a shorter interval ending on exit. The newest 512 rows are kept in chronological order. The export includes the following fields.

- Interval duration and Reel Meter process CPU time in milliseconds.
- Whole-phone charge at both ends in percent and microamp-hours, plus charging flags. Unsupported readings may be blank. Short intervals can show no change due to rounding.
- Viewer scans, scroll or selection events and badge setting.

The log cannot isolate the app’s energy use. It omits wall-clock timestamps, daily totals, account identifiers and screen content. Durations and charging patterns may still reveal habits. Review before sharing. The file picker requests local storage. A destination that syncs can upload your copy. Clearing the log or erasing all stats does not delete copies you exported.

## Data and build

App-private SharedPreferences hold combined and per-app hourly and swipe summaries and each local date's view count, milliseconds, session count and longest session, plus settings and a separate battery log. Totals remain until erased or uninstalled. No internet permission, analytics libraries or cloud backup. Only explicit CSV exports, report images and manual backups write user files outside app-private storage. Home screen widgets display your saved totals if you add them. Android device transfer rules exclude preferences. The debug build uses a different signing key from GitHub releases.

Use JDK 17 or 21 and an Android SDK with platform 35 and build tools 35.0.0. Set ANDROID_HOME or configure the SDK in Android Studio. Gradle downloads build tools and plugins on first build. The app itself works offline.

    ./test.sh
    ./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintDebug

APK location is app/build/outputs/apk/debug/app-debug.apk. The plain Java tests simulate timing, page changes, interruptions, day boundaries, batched saves and CSV rotation. Robolectric tests exercise Android layouts, visibility settings, a simulated CSV destination and synthetic accessibility events. They generate sample images under app/build/test-previews. They do not exercise live third-party apps.
