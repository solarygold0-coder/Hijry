# الطقس والموقع — هجري 4.8

المصدر: Open-Meteo Forecast API، https://open-meteo.com/en/docs
الترخيص: يلزم نسب البيانات إلى Open-Meteo (موجود في الواجهة). واجهة API العامة للاستخدام غير التجاري؛ يلزم ترتيب اشتراك/ترخيص مناسب قبل الاستخدام التجاري.

## العرض
- بطاقة الطقس داخل بطاقة المنزلة الحالية، وليست توقعات تاريخية لكل منزلة في السنة.
- حرارة ومحسوسة وعظمى وصغرى بالدرجة المئوية؛ احتمالية المطر خلال 6 ساعات، رطوبة، رياح كم/ساعة، وحالة جوية عربية.
- عرض وقت بيانات المزود ووقت جلبها ودقة GPS الفعلية وآخر تحديد للموقع؛ البيانات المفقودة تظهر بشرطة ولا تتحول إلى صفر.
- بيانات الطقس ناتجة من نموذج جوي وليست قراءة حساس هاتف أو ضمانًا بدقة موقع GPS نفسه.

## الموقع والخصوصية
- يُطلب ACCESS_FINE_LOCATION وACCESS_COARSE_LOCATION معًا وفق أندرويد. شاشة الإعداد 4.8 تتطلب الموقع الدقيق وخدمة الموقع، امتثالًا لطلب إلزام الأذونات عند الإعداد الأول.
- طلب موقع حالي واحد عبر GPS/الشبكة، بمهلة 25 ثانية؛ تُلغى الطلبات عند مغادرة الشاشة، ولا تُقبل مواقع قديمة أكثر من دقيقتين.
- يتم استكمال تحديد الموقع بعد تشغيله من إعدادات الهاتف. اسم المدينة عبر Geocoder النظام إن توفر، وإلا يظهر «موقعك المحدد».
- لا ACCESS_BACKGROUND_LOCATION ولا خدمة تتبع GPS مستمرة. فحص الطقس في الخلفية يستخدم آخر إحداثيات محفوظة، وتوضح الواجهة ضرورة تحديث الموقع عند الانتقال.
- تُرسل الإحداثيات إلى Open-Meteo عبر HTTPS للحصول على التوقعات، مع إفصاح في شاشة الإعداد وبطاقة التفعيل. لا حسابات أو خادم خاص.
- يحتفظ التطبيق بموقع واحد محليًا. تُستثنى تفضيلات الطقس من نسخ أندرويد الاحتياطية، ويُحفظ ملف الطقس في noBackupFilesDir.

## التنبيهات
مؤشرات مستنتجة من التوقعات خلال 6 ساعات، وليست إنذارات رسمية:
- مطر: هطول >= 0.2 مم وساعة احتمال >= 60٪، أو رمز مطر معروف مع هطول.
- عواصف رعدية: رموز WMO 95/96/99.
- هبات رياح >= 50 كم/ساعة؛ حرارة >= 40°م؛ برد <= 3°م؛ رؤية < 1000 متر/رمز ضباب؛ رموز الثلوج.
- لكل مؤشر مفتاح موقع، وفاصل 6 ساعات لمنع تكراره. لا تُرسل مؤشرات من بيانات مضى على جلبها أكثر من 90 دقيقة.
- يمكن تشغيل/إيقاف الطقس والتنبيهات واختيار أنواعها. رابط إنذارات المركز الوطني للأرصاد منفصل: https://www.ncm.gov.sa/ar/early-warning
- JobScheduler بوقت دوري اسمي ساعة ونافذة 15 دقيقة، عند وجود شبكة فقط. يستعيد النظام الجدولة بعد إعادة التشغيل. الفحص قد يتأخر بقيود البطارية والنظام، ولا يمثل مراقبة طوارئ فورية أو تحذير سيول.

## التحقق
- اتصال حي ناجح بواجهة المزود، واستجابة 48 ساعة ومطابقة الوحدات المئوية/كم-ساعة/مم.
- اختبارات JSON والقيم الفارغة وغير الصالحة، نوافذ الوقت، تقادم البيانات، المطر والرعد والثلوج والحرارة والرياح، تبريد الإشعارات، والإحداثيات.
- لم تُختبر GPS والتنبيهات الخلفية على هاتف فعلي. لا ادعاء بضمان جودة التوقعات أو الوصول الفوري للتنبيه.

مراجع:
https://developer.android.com/develop/sensors-and-location/location/permissions/runtime
https://developer.android.com/reference/androidx/core/location/LocationManagerCompat
https://developer.android.com/reference/android/app/job/JobInfo.Builder

## 4.9 — compact card
Only daily minimum and maximum temperatures are shown, in equal columns. Current non-clear weather and temperature/wind extremes appear conditionally; no six-hour forecast is presented as an existing phenomenon. Clear/unknown/stale conditions create no row. Refresh, location and attribution live in Options. Background alerts are unchanged.

## 5.2 background update fix
Weather refresh no longer depends on notification enablement. Native persisted periodic job remains active with alerts switched off and automatically migrates old 60-minute jobs to 30-minute interval/10-minute flex, without rescheduling an unchanged job on each resume. Force fetch in background bypasses the 30-minute foreground cache; 15-second network attempt rate limit remains. App boot/package-upgrade receiver repairs missing jobs. Cache writes signal the visible card via SharedPreferences listener; time of last successful fetch is visible even when data is stale. Background completion is marshalled to main thread and checked against active JobParameters to prevent delivering after job stop.

Native job start/success/failure and scheduling failure recorded privately for diagnostics. Options links to app settings for battery restrictions. Job timing remains subject to Android Doze, standby, vendor restrictions, network access and force-stop. No continuous foreground service, background GPS, exact weather alarms, or new sensitive permissions. Uses last saved location. Physical device background execution has not been verified.

Android reference: https://developer.android.com/reference/android/app/job/JobScheduler and https://developer.android.com/reference/android/app/job/JobInfo.Builder

## 5.3 tomorrow summary, condition artwork and dust
Full three-day forecast requests daily weather_code and precipitation_probability_max plus min/max temperatures. Civil dates use provider timezone. Current card displays small bundled vector icon and description, plus a compact tomorrow condition/min/max row. Notification large icon uses the same vectors.

Tomorrow summary is independent of six-hour risk notifications, enabled by default at 18:00 location time, adjustable in Weather Options. Periodic background job/foreground fetch sends after the chosen time, at most once per target date and saved location; successfully posted date is persisted. No replay of yesterday's missed summary after midnight. Requires fresh data and known tomorrow min/max; unavailable daily data is not invented. OS battery/network restrictions can delay delivery. No exact weather alarm or continuous service.

Rain WMO model code (including drizzle) now triggers even if precipitation volume/probability are missing. Probability-only fallback still requires >=60% and >=0.2mm. Other existing short-horizon risk thresholds unchanged.

Additional HTTPS request: https://air-quality-api.open-meteo.com/v1/air-quality with hourly=dust, forecast_days=3, domains=cams_global, timeformat=unixtime, timezone=auto. Coordinates go to same provider for requested weather feature. Air failure is optional and never blocks normal weather. Raw optional air response cached with weather under noBackup. CAMS source attribution in Options and notices.

Dust >=100 micrograms/m3 is an application indicator labelled potential dust. Potential sandstorm requires coincident dust >=500, hourly gust >=50km/h and visibility <1000m; named explicitly مؤشرات عاصفة رملية. These are app heuristics, not official warning thresholds. No inference from wind or PM10 alone. Dust values cannot be carried forward >=3h or supplied from future samples. Daily maxima at different hours cannot be combined into a storm. CAMS global model coarse resolution (~45km, native three-hourly output) limits local precision; no claim of official sandstorm detection.

Sources reviewed 2026-10-24: https://open-meteo.com/en/docs and https://open-meteo.com/en/docs/air-quality-api ; https://developer.android.com/training/monitoring-device-state/doze-standby . Free API is for noncommercial use, attribution required; commercial deployment needs appropriate plan.

Nineteen new JVM tests cover tomorrow civil date, late-day hazards, timezone/midnight/DST, delivery time/deduplication, stale/missing data, dust combination and alignment, optional air failure, rain/snow/thunder symbols, live three-day fixtures. Public sample coordinates Abha 18.22/42.50, no user GPS. No physical phone or Doze notification delivery test performed.

Options includes a manual preview notification using fresh tomorrow data, global/channel permission checks and the same image/text. Preview has its own tag and never marks the scheduled summary delivered, so the regular evening summary remains due. No preview notification is fabricated when data are unavailable.
