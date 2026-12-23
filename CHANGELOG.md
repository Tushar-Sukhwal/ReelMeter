# Reel Meter changelog

## [2.1.0](https://github.com/Tushar-Sukhwal/ReelMeter/releases/tag/v2.1.0)

- Swipe between **All**, **Reels** and **Shorts** on Home, or tap a tab. Switch either tracker on or off directly from Home. Swiping leaves your tracking choices unchanged.
- Charts, reports, date ranges and CSV exports follow the selected tab. **All** includes manual corrections. Reels and Shorts show detected views. The daily floating count combines both apps.
- The floating counter now stays visible through brief gaps while scrolling Instagram Reels. Reel Meter continues checking for vertical page changes for up to 1.8 seconds. Unconfirmed intervals do not add watch time.
- Improved recovery after switching apps or losing the overlay. Inline share buttons no longer pause tracking like an open share sheet.
- **Settings → Diagnostics & corrections** shows Instagram events, recovered gaps, panel pauses and unavailable windows. These checks stay in memory and can be reset.

Build 14 passed 82 automated cases in each of the debug and release configurations, including simulated app switches on Android 8, 12 and 15. Detection accuracy can vary by device and app version.

## [2.0.1](https://github.com/Tushar-Sukhwal/ReelMeter/releases/tag/v2.0.1)

- Reel Meter now tracks only Instagram Reels and YouTube Shorts. Open **Settings → Apps & limits** to enable either or both. Instagram starts enabled on new installs. YouTube Shorts remains opt-in.
- Facebook and TikTok tracking and controls have been removed. Any activity previously measured in those apps stays archived on your device and in encrypted backups. It no longer contributes to statistics, reminders, widgets or CSV exports.
- Keep separate daily limits and reports for Reels and Shorts. Home and the floating daily count show their combined total.
- Tested upgrades, backup restores, filtering and counting on simulated Android. UI previews use sample data. Live detection accuracy depends on the app versions and device.

## [2.0](https://github.com/Tushar-Sukhwal/ReelMeter/releases/tag/v2.0)

- Open **Settings → Apps & limits** to opt in to YouTube Shorts, Facebook Reels or TikTok. Instagram Reels remains the default. Each tracker has its own daily view and time reminders.
- See today’s breakdown by app, combined totals, per-app reports and filtered CSV exports. Corrections adjust the combined count and leave individual detections intact.
- **Settings → About Reel Meter** shows the installed version and build, developer contact via public GitHub Issues, release notes and source code. Links open externally without attaching usage data.
- Install over a previous signed version to keep your history. Earlier activity is attributed to Instagram. Restoring a backup keeps the apps selected on this phone. Backups made by v2.0 require v2.0 or newer.
- New trackers are experimental. App layouts and accessibility events vary, so counts may be missed or duplicated. Previews use synthetic data. Tested with simulated Android screens and events. Live app accuracy and battery impact still need device testing.

## [1.9](https://github.com/Tushar-Sukhwal/ReelMeter/releases/tag/v1.9)

- Drag dashboard sections into your preferred order, or tap a handle to move one to the top. Try AMOLED black or Android 12+ system accents.
- Customize the floating counter shape and progress ring. Add a daily goal or screen time widget to your launcher.
- Save a weekly report as a PNG. Sharing it requires a separate action.
- New backups require a password. Keep it safe, as there is no recovery. Older unencrypted backups can still be restored. CSV and PNG exports remain unencrypted.
- Tested backup round trips, wrong passwords, damaged files, widget layouts and report rendering on simulated Android. The previews use sample data. Physical device and launcher checks are still pending.

## [1.8](https://github.com/Tushar-Sukhwal/ReelMeter/releases/tag/v1.8)

- Open **Settings → Focus & wellbeing** to set weekday and weekend limits, schedule local focus hours and review your goal streak. Streaks use consecutive recorded days through yesterday under your current limits.
- Try a suggested daily time 10% below your average on active days in the previous two weeks. Applying it is optional.
- Choose a session timer on entry, full-screen break reminders or a cooldown reminder on return after reaching a daily limit. These options start off and can always be dismissed. The cooldown lasts only while the service remains running.

Tested with simulated Android activity. Check reminder timing on your device.

## [1.7](https://github.com/Tushar-Sukhwal/ReelMeter/releases/tag/v1.7)

- Open **Reports & insights** in Settings or scroll to the bottom of Home. Browse calendar weeks, months and years and jump to any date.
- Compare weekend and weekday averages, busiest hours, late-night use (10 pm to 6 am), quick skips and the highest and lowest recorded days.
- See estimated time saved against the previous period's average per active day. Missing days are excluded. Grouped session lengths start with sessions completed in this version.

All summaries run on-device. Verified with synthetic Android activity.

## [1.6](https://github.com/Tushar-Sukhwal/ReelMeter/releases/tag/v1.6)

- Open **Settings → Diagnostics & corrections** to check service status, app CPU time, scroll events and viewer scans. Choose a recorded date to adjust its count or restore the detected value. Corrections leave raw timing and hourly data intact.
- Quick direction reversals are handled separately from duplicate swipe events. Recognized comment and share panels suspend timing and retain the current position. Horizontal lists are ignored.
- Skip repeat scans of unchanged screens. Compare quick skips under three seconds with longer views in Swipe habits.

Tested on simulated events and local sample data. Device-specific accuracy and battery savings are unmeasured.

## [1.5](https://github.com/Tushar-Sukhwal/ReelMeter/releases/tag/v1.5)

- Tap the calendar icon to pick an inclusive date range. Compare daily totals, hourly activity and swipe habits. Export the selected days with hourly and swipe columns. Missing historical detail stays blank.
- Add Today and 7 days widgets from **Settings → Android home screen** or your launcher's widget picker. Widgets show saved totals to anyone who can see the home screen. Tap a widget to open Reel Meter.
- In **Settings → Your data**, save a local .rmb backup of history, display preferences and limits. Restore checks the file and asks before replacing those records. Your battery log, logging choice and tracking pause state remain unchanged.

Install directly over an earlier signed release. Backups and CSVs are unencrypted. Choose a private local folder and keep these files out of synced storage. Tested with simulated Android events, widgets and files. Live Instagram and device-specific launcher behaviour remain unverified.

## [1.4](https://github.com/Tushar-Sukhwal/ReelMeter/releases/tag/v1.4)

- Tap an hour in the activity heatmap to see local screen time and Reel arrivals. Choose today, 7 days, 30 days or all recorded history.
- Compare quick skips (under 3 seconds) with longer views and see the average time before a swipe. This includes revisits and excludes the final Reel when you exit.
- Compare the last 7 days with the preceding 7, check your longest session and see a yearly projection. The projection uses up to 30 completed calendar days since the first record and counts missing days as zero.

Only aggregate counts and durations are saved on your device. Hourly and swipe details start after this update. Older daily totals are preserved. Verified with simulated events and synthetic history.

## [1.3](https://github.com/Tushar-Sukhwal/ReelMeter/releases/tag/v1.3)

- Hold and drag the badge in Instagram. Its position is saved. In **Settings → Floating counter & limits**, switch off edge snapping for free placement or lock it to let taps pass through. The unlocked badge intercepts touches in its own area. By default it hides outside Reels.
- Choose a minimal count, daily count, count with time, session summary or goal. Adjust size, colour and opacity. Enable dark mode in Settings.
- Set optional daily count and time limits or repeating session breaks. The badge turns orange at 80% and red at 100%. Reminders never block scrolling. Optional vibration uses Android's VIBRATE permission.

Install over the previous signed release. Tested with simulated Android data. Instagram gestures and vibration still need validation on a phone.

## [1.2](https://github.com/Tushar-Sukhwal/ReelMeter/releases/tag/v1.2)

- See today's activity and all-time totals. Tap the GitHub-style heatmap to inspect individual days. Darker greens mean more Reels, screen time or sessions.
- Explore 7-day, 30-day and 12-month trends, session averages, weekday totals and busiest days. Show or hide any of seven cards in **Settings → Dashboard widgets**.
- Export dated daily totals using the download icon on Home. The viewing-history CSV is separate from battery diagnostics. Save it locally and review it before sharing.
- Count a detected Reel immediately, including quick skips. Returning to a previously counted position in the same session adds screen time without another view. Horizontal photo swipes and ambiguous nested lists are filtered out.

Install over the signed v1.1 release to retain local history. Existing totals are unchanged. New counts depend on the page events Instagram exposes. Rapid unnumbered swipes can still merge. Tested with simulated Android events and sample data, without a live Instagram device.

## [1.1](https://github.com/Tushar-Sukhwal/ReelMeter/releases/tag/v1.1)

- See today's estimated Reel count in a floating badge over Instagram. Taps pass through it. You can turn it off independently of tracking.
- View the number of saved battery intervals, export a CSV or clear the log. Up to 512 intervals stay on the device. Battery readings cover the phone as a whole. CPU time covers the Reel Meter process.
- Handle scrolls immediately and check the viewer every two seconds instead of twice per second. An app switch can leave the badge visible briefly.
- Save totals about every 30 seconds and when tracking stops. A forced process exit can lose the latest unsaved interval.
- Protect the dashboard and badge from standard Android screenshots. Exported CSV files remain under your control.

The badge and battery log default to on when tracking is active. Both controls are under **While using Instagram**. Install over the signed v1.0 release to keep your stats. Battery savings and live Instagram detection still need testing on a phone.

## [1.0](https://github.com/Tushar-Sukhwal/ReelMeter/releases/tag/v1.0)

- Introduced local Instagram Reels estimates for Android 8.0 and later.
- Added daily views, screen time, session metrics, seven-day history, pause and erase controls.
