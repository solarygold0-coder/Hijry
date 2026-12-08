# Hijri 5.8

The previous daily alarm still depended on a deferred network job when the saved weather snapshot was older than 90 minutes. This made the next foreground refresh a common delivery path. The daily receiver now sends a stored next-civil-day forecast for up to 12 hours after its actual fetch, showing the forecast update timestamp when older than 90 minutes. Current conditions and imminent weather hazard notices keep their original 90-minute freshness requirement. Forecasts older than 12 hours, forecasts for a different date/location, invalid future timestamps, and missing temperatures remain rejected.

When cached delivery is unavailable, the receiver makes a short independent forecast request, with a 6.5-second wait limit, socket timeouts, cancellation, and a single bounded network worker without a queue. It does not wait behind the regular refresh lock, write an incomplete air-quality result to the normal cache, or depend on JobScheduler for this delivery attempt. Full periodic fetching and air quality remain in their original job. Each receiver has its own async completion; two receiver workers avoid a daily alarm/test queue blocking completion.

The user-selected forecast notice uses the existing exact-alarm grant when available, falling back to an idle-allowed inexact alarm when denied/revoked. The new scheduling fingerprint replaces the previous alarm configuration. Clock changes, reboot, upgrade, and exact-permission changes restore it. The prior per-location/date deduplication and limited retry schedule remain.

Weather settings adds a separate delayed background test (no daily delivery marker), the last receiver check/post result, the exact-alarm settings shortcut, and an optional Android battery exemption request. The exemption is user-controlled through the operating system. A successful notify call records posting, not proof of display or user receipt. Force-stop, disconnected networks, notification/channel restrictions, Do Not Disturb, and manufacturer restrictions can still affect behavior. No on-device, idle, lock-screen, Samsung firmware, or reboot delivery test was performed here.

Navigation position is independently saved as top/bottom. Before an explicit choice, the previous theme-specific placement remains. Moving the bar keeps the same pager state and swipe navigation.

References:
https://developer.android.com/training/monitoring-device-state/doze-standby
https://developer.android.com/develop/background-work/services/alarms
