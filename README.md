# Reel Meter

Personal Android 8.0+ app for estimating Instagram Reels use. It starts collecting after you enable the service. It cannot recover earlier activity.

## Counter and reminders in 1.3

- Hold and drag the badge in Instagram. Its position is saved. In **Settings → Floating counter & limits**, switch off edge snapping for free placement or lock it to let taps pass through. The unlocked badge intercepts touches in its own area. By default it hides outside Reels.
- Choose a minimal count, daily count, count with time, session summary or goal. Adjust size, colour and opacity. Enable dark mode in Settings.
- Set optional daily count and time limits or repeating session breaks. The badge turns orange at 80% and red at 100%. Reminders never block scrolling. Optional vibration uses Android's VIBRATE permission.

Install over the previous signed release. Tested with simulated Android data. Instagram gestures and vibration still need validation on a phone.

<p>
  <img src="docs/v1.3/counter.png" width="30%" alt="counter with sample data"/>
  <img src="docs/v1.3/dark-top.png" width="30%" alt="dark-top with sample data"/>
</p>

## What's new in 1.4

- Tap an hour in the activity heatmap to see local screen time and Reel arrivals. Choose today, 7 days, 30 days or all recorded history.
- Compare quick skips (under 3 seconds) with longer views and see the average time before a swipe. This includes revisits and excludes the final Reel when you exit.
- Compare the last 7 days with the preceding 7, check your longest session and see a yearly projection. The projection uses up to 30 completed calendar days since the first record and counts missing days as zero.

Only aggregate counts and durations are saved on your device. Hourly and swipe details start after this update. Older daily totals are preserved. Verified with simulated events and synthetic history.

<p>
  <img src="docs/v1.4/hourly.png" width="30%" alt="hourly with sample data"/>
  <img src="docs/v1.4/comparison.png" width="30%" alt="comparison with sample data"/>
</p>

## Dashboard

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

## Export viewing history

Tap the download icon on Home or choose **Settings → Your data → Export viewing history (.csv)**. Choose a local destination. The CSV contains one row per active day in ascending date order. Fields include the local date, Reel count, screen time, sessions, longest session, average time per Reel and average session length. Durations use whole milliseconds. The averages divide total time by total views or sessions.

This file reveals dates and viewing habits. It contains no battery measurements, Instagram content or account identifiers. It never uploads automatically from Reel Meter. Synced folders may send your copy elsewhere. Deleting history inside the app does not remove exported copies.

## Try it

Install the [latest signed APK](https://github.com/Tushar-Sukhwal/ReelMeter/releases/latest) on your phone. See the [changelog](CHANGELOG.md) for upgrade notes. Open Reel Meter, choose **Open Accessibility settings**, select **Reel Meter** and enable it. Android grants broad screen-reading access to accessibility services. Only enable this if you are comfortable with that access. Disable it in the same settings to revoke access.

Open Instagram and watch three full-screen Reels for about five seconds each. Return to the dashboard. Expect roughly three views, 15 seconds, and one session. Tap a bar to inspect a day. Check that time stops when you lock the screen or switch apps, and that browsing the home feed does not add views. Pause and erase can be tested separately. Erase also pauses collection.

## What is measured

- Only events from com.instagram.android trigger tracking. Scroll events take priority. While Instagram is open, the tracker checks about every two seconds when the viewer, badge or log is active. It checks the package before traversing Instagram UI nodes. It uses visible view IDs, selected state, geometry and scroll indices. It does not extract captions, usernames, audio, images or video.
- A detected position counts immediately, even on a quick skip. Each position counts once within a continuous session. Returning to it still adds screen time. Reel Meter keeps only a temporary set of positions in memory. It does not identify individual videos.
- When page numbers are unavailable, the tracker estimates movement from vertical direction and groups deltas less than 180 milliseconds apart. Ambiguous scrolls from other lists and sideways photo swipes are ignored. Missing events, reused positions or rapid unnumbered swipes can cause inaccurate counts.
- Leaving the viewer, locking the phone, long observation gaps and local midnight reset the session. A Reel spanning midnight can count on both days. The average is tracked time divided by views.
- This is visible screen time. Pauses, overlays and ads can count. Reopening the viewer starts a new session and can count the same video again. Instagram UI changes, unavailable accessibility IDs, scrolling inside the viewer and missing events can cause missed or extra counts. Validate on the intended phone and Instagram version before relying on the results.

## Floating count and battery log

Open **Settings → Floating counter & limits** for the badge or **Settings → While using Instagram** for the battery log. Both features start enabled and can be turned off separately. The floating count includes unsaved views. When locked it lets touches pass through and can remain visible for about two seconds after an app switch. Tracking pauses when you pause Reel Meter.

For a battery comparison, try two similar unplugged sessions with the same brightness, network and duration. Leave the battery log on and turn the badge off for one session. After each session open Reel Meter, select **Settings → Your data → Export battery log (.csv)** and choose a local folder such as Downloads. Clear the log between trials. For an independent baseline use Android's battery settings or ADB Batterystats with the accessibility service disabled, then enabled. The in-app log only runs with tracking enabled.

Each row covers up to about five minutes in Instagram, or a shorter interval ending on exit. The newest 512 rows are kept in chronological order. The export includes the following fields.

- Interval duration and Reel Meter process CPU time in milliseconds.
- Whole-phone charge at both ends in percent and microamp-hours, plus charging flags. Unsupported readings may be blank. Short intervals can show no change due to rounding.
- Viewer scans, scroll or selection events and badge setting.

The log cannot isolate the app’s energy use. It omits wall-clock timestamps, daily totals, account identifiers and screen content. Durations and charging patterns may still reveal habits. Review before sharing. The file picker requests local storage. A destination that syncs can upload your copy. Clearing the log or erasing all stats does not delete copies you exported.

## Data and build

App-private SharedPreferences hold hourly and swipe summaries and each local date's view count, milliseconds, session count and longest session, plus settings and a separate battery log. Totals remain until erased or uninstalled. No internet permission, analytics libraries or cloud backup. Only explicit CSV export writes outside app-private storage. Android device transfer rules exclude preferences. The debug build uses a different signing key from GitHub releases.

Use JDK 17 or 21 and an Android SDK with platform 35 and build tools 35.0.0. Set ANDROID_HOME or configure the SDK in Android Studio. Gradle downloads build tools and plugins on first build. The app itself works offline.

    ./test.sh
    ./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintDebug

APK location is app/build/outputs/apk/debug/app-debug.apk. The plain Java tests simulate timing, page changes, interruptions, day boundaries, batched saves and CSV rotation. Robolectric tests exercise Android layouts, visibility settings, a simulated CSV destination and synthetic accessibility events. They generate sample images under app/build/test-previews. They do not exercise a live Instagram install.
