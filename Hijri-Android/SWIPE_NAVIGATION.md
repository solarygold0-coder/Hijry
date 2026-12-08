# Hijri 5.7

The four main screens now share a Compose Foundation HorizontalPager. Swiping and tapping navigation icons both update the same PagerState. Navigation selection follows currentPage; icon selection animates to the requested page. Notification intents still open occasions or appointments directly.

The pager uses the app’s Arabic RTL layout and stable numeric page keys. Its built-in saveable page state preserves each page’s selected date and scroll state when a page leaves composition. The system back behavior, date wheels, widget, notification schedules and appointment alarms are unchanged. No new dependencies were added.

Royal is the default for new installs and for missing/invalid theme preferences. An explicitly saved design remains respected. Royal is also the default in theme/preview providers. All five themes and light/dark appearance remain available.

Validation: release build, existing unit regressions, Android lint, APK signature and alignment checks. Touch gestures, process restoration, and animation behavior have not been tested on a physical phone or emulator.
