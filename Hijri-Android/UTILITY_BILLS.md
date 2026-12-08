# Utility bill reminders — 5.2

Monthly date reminder, default Gregorian day 28; user can change day 1–31 or turn off in Occasions. One next date per list, stable bill:electricity id for ordering and existing delivered-key deduplication; notify on day only, not the payment day-before rule. Short months clamp to last date, no weekend salary shifts. Uses existing occasion reminder time and daily native alarm, restored after reboot. Does not connect to account, read SMS, detect invoice issuance or assert that a bill is available.

Default source: official provider account announcement https://x.com/SaudiEnergy/status/965871506281680897 (historical 2018 unification of issuance day 28). This date remains adjustable rather than asserting all individual accounts will always issue on that day. Bill lookup official page https://www.se.com.sa/ar-SA/GuestViewBill/. Checked 2026-10-24.

## Water and telecom
Water default day 28, based on historical official announcement https://x.com/nwc_media/status/954764698087501824. Telecom has no assumed day: users select their own billing-cycle date. Official STC support reports invoices can issue on days 1–7: https://x.com/stccare_ksa/status/1959850449298661435 (not a universal telecom-provider rule). Both water and telecom use independent preferences, stable bill:water/bill:telecom ids and same-day-only reminders. One combined settings entry lets users choose each bill, its day and enablement. No account access or invoice detection.
