# Reel Meter

Personal Android 8.0+ app for estimating Instagram Reels use. It starts collecting after you enable the service. It cannot recover earlier activity.

## Try it

Install the [latest signed APK](https://github.com/Tushar-Sukhwal/ReelMeter/releases/latest) on your phone. See the [changelog](CHANGELOG.md) for upgrade notes. Open Reel Meter, choose **Open Accessibility settings**, select **Reel Meter** and enable it. Android grants broad screen-reading access to accessibility services. Only enable this if you are comfortable with that access. Disable it in the same settings to revoke access.

Open Instagram and watch three full-screen Reels for about five seconds each. Return to the dashboard. Expect roughly three views, 15 seconds, and one session. Tap a bar to inspect a day. Check that time stops when you lock the screen or switch apps, and that browsing the home feed does not add views. Pause and erase can be tested separately. Erase also pauses collection.

## What is measured

- Only events from com.instagram.android trigger tracking. Scroll events take priority. While Instagram is open, the tracker checks about every two seconds when the viewer, badge or log is active. It checks the package before traversing Instagram UI nodes. It uses visible view IDs, selected state, geometry and scroll indices. It does not extract captions, usernames, audio, images or video.
- After one continuous second the view qualifies and its first second is included. Shorter skips are discarded. Identical page indices are grouped. When page numbers are unavailable a burst of scroll events is treated as one swipe.
- Leaving the viewer, locking the phone, long observation gaps and local midnight reset the session. A Reel spanning midnight can count on both days. The average is tracked time divided by views.
- This is visible screen time. Pauses, overlays and ads can count. Reopening or swiping back can count again. Instagram UI changes, unavailable accessibility IDs, scrolling inside the viewer and missing events can cause missed or extra counts. Validate on the intended phone and Instagram version before relying on the results.

## Floating count and battery log

Scroll down to **While using Instagram**. Both features start enabled and can be turned off separately. The floating count includes unsaved views. It lets touches pass through and can remain visible for about two seconds after an app switch. Tracking pauses when you pause Reel Meter.

For a battery comparison, try two similar unplugged sessions with the same brightness, network and duration. Leave the battery log on and turn the badge off for one session. After each session open Reel Meter, select **Export battery log (.csv)** and choose a local folder such as Downloads. Clear the log between trials. For an independent baseline use Android's battery settings or ADB Batterystats with the accessibility service disabled, then enabled. The in-app log only runs with tracking enabled.

Each row covers up to about five minutes in Instagram, or a shorter interval ending on exit. The newest 512 rows are kept in chronological order. The export includes the following fields.

- Interval duration and Reel Meter process CPU time in milliseconds.
- Whole-phone charge at both ends in percent and microamp-hours, plus charging flags. Unsupported readings may be blank. Short intervals can show no change due to rounding.
- Viewer scans, scroll or selection events and badge setting.

The log cannot isolate the app’s energy use. It omits wall-clock timestamps, daily totals, account identifiers and screen content. Durations and charging patterns may still reveal habits. Review before sharing. The file picker requests local storage. A destination that syncs can upload your copy. Clearing the log or erasing all stats does not delete copies you exported.

## Data and build

App-private SharedPreferences hold each local date's view count, milliseconds, session count and longest session, plus settings and a separate battery log. Totals remain until erased or uninstalled. The dashboard shows the latest seven days. No internet permission, analytics libraries or cloud backup. Only explicit CSV export writes outside app-private storage. Android device transfer rules exclude preferences. The debug build uses a different signing key from GitHub releases.

Use JDK 17 or 21 and an Android SDK with platform 35 and build tools 35.0.0. Set ANDROID_HOME or configure the SDK in Android Studio. Gradle downloads build tools and plugins on first build. The app itself works offline.

    ./test.sh
    ./gradlew :app:assembleDebug :app:lintDebug

APK location is app/build/outputs/apk/debug/app-debug.apk. The plain Java tests simulate timing, page changes, interruptions, day boundaries, batched saves and CSV rotation. They do not exercise Instagram or the Android accessibility service.
