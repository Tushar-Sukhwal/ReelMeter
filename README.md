# Reel Meter

Personal Android 8.0+ app for estimating Instagram Reels use. It starts collecting after you enable the service. It cannot recover earlier activity.

## Try it

Install the debug APK on your own test phone. Open Reel Meter, choose **Open Accessibility settings**, select **Reel Meter** and enable it. Android grants broad screen-reading access to accessibility services. Only enable this if you are comfortable with that access. Disable it in the same settings to revoke access.

Open Instagram and watch three full-screen Reels for about five seconds each. Return to the dashboard. Expect roughly three views, 15 seconds, and one session. Tap a bar to inspect a day. Check that time stops when you lock the screen or switch apps, and that browsing the home feed does not add views. Pause and erase can be tested separately. Erase also pauses collection.

## What is measured

- Only events from com.instagram.android trigger tracking. While the viewer is detected, the service checks the active window about twice a second. It checks the package before traversing Instagram UI nodes. It uses visible view IDs, selected state, geometry and scroll indices. It does not extract captions, usernames, audio, images or video.
- After one continuous second the view qualifies and its first second is included. Shorter skips are discarded. Identical page indices are grouped. When page numbers are unavailable a burst of scroll events is treated as one swipe.
- Leaving the viewer, locking the phone, long observation gaps and local midnight reset the session. A Reel spanning midnight can count on both days. The average is tracked time divided by views.
- This is visible screen time. Pauses, overlays and ads can count. Reopening or swiping back can count again. Instagram UI changes, unavailable accessibility IDs, scrolling inside the viewer and missing events can cause missed or extra counts. Validate on the intended phone and Instagram version before relying on the results.

## Data and build

App-private SharedPreferences hold each local date's view count, milliseconds, session count and longest session, plus the pause preference. Totals remain until erased or uninstalled. The dashboard shows the latest seven days. No network permission, analytics libraries, cloud backup or shared storage. Android device transfer rules exclude preferences. This is a debuggable development build for personal testing.

Use JDK 17 or 21 and an Android SDK with platform 35 and build tools 35.0.0. Set ANDROID_HOME or configure the SDK in Android Studio. Gradle downloads build tools and plugins on first build. The app itself works offline.

    ./test.sh
    ./gradlew :app:assembleDebug :app:lintDebug

APK location is app/build/outputs/apk/debug/app-debug.apk. The plain Java tests simulate timing, page changes, interruptions and day boundaries. They do not exercise Instagram or the Android accessibility service.
