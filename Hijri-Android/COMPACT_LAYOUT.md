# 5.1 compact cards

Layout-only update: weather header combines location and title, min/max label and value flow horizontally (wrapping naturally with large system text), temperature typography 24sp, reduced internal padding and conditional phenomenon padding. Outer season card padding and gaps reduced.

Calendar wheel viewport 126dp -> minimum 108dp, increasing for system font scale as required by three text rows. Selection band remains at least 40dp and grows with text. Date number preference and width fitting preserved. Calendar header and inter-card margins reduced; duration card has smaller padding and bodyMedium text. No fixed card heights.

Weather policy, location, school dates, alarms, widget and permissions unchanged. Existing test suite and release lint/build checked. No physical-device visual test performed.

Spinner headings now say الهجري / الميلادي, and both year fields say السنة, without the era suffixes.
