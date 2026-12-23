# Reel Meter changelog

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
