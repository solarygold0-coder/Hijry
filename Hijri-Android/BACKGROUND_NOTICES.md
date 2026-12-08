# Hijri 5.6 — background weather notices and event choices

The previous weather implementation only scheduled a 30-minute periodic network job. Android may postpone periodic jobs during idle, so an evening forecast could first appear on the foreground refresh. There was no independent alarm for the user-selected tomorrow-notice time.

The daily notice now has a persisted PendingIntent wakeup using AlarmManager.setAndAllowWhileIdle. At delivery the receiver can publish an already-fresh cached forecast without requiring a network connection, requests a one-off network JobScheduler job, and rearms delivery retries at 30-minute intervals until success or the local day ends. A successful notice advances to the next local day's selected time, with the existing per-location target-date deduplication. No stale forecast is presented as fresh. The regular weather fetch remains independent of notification preferences.

The one-off job requests expedited execution on Android 12+; a regular network job is used when that request is rejected. Periodic and one-off jobs have separate work tokens so overlapping runs cannot overwrite each other's completion/cancellation state. Reboot, application replacement, clock changes and time-zone changes repair the forecast alarm and request fresh weather. Neither new background-location permission nor a permanent foreground service was added.

Android and Samsung battery restrictions, absence of internet, blocked notification channels, and force-stop still affect delivery. The app does not bypass them or promise exact delivery in every device state. Settings exposes the existing per-weather-risk choices, daily forecast time, notification channel, and system battery settings. No actual-phone, Doze, Samsung firmware, or reboot delivery test was performed in the build environment.

Settings now lists every supported event independently of whether its card is currently hidden, outside the upcoming range, or its custom bill/company date is configured. Each event has separate persistent switches for card visibility and notification delivery. Hiding a card does not implicitly mute its notification; muting does not hide its card. Muting also removes any currently posted notification for that event. Existing event IDs, date-qualified deduplication, saved ordering and bill dates remain intact. All choices default to visible/not muted for existing users. Personal appointment alarms are unaffected.

References:
- https://developer.android.com/develop/background-work/services/alarms
- https://developer.android.com/training/monitoring-device-state/doze-standby

Weather notification text omits the provider footer at the user’s request; source attribution remains in weather settings.

Hiding the season/mansions card preserves a standalone weather card so location setup and weather remain accessible.
