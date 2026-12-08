package com.taqwim.ummalqura

internal data class SearchFeature(val id: String,val title: String,val keywords: String,val page: Int=3,val section: String=id)
internal object AppSearch {
    fun features(): List<SearchFeature> = listOf(
        SearchFeature("calendar",tr("التقويم والتاريخ الهجري والميلادي", "Calendar and Hijri / Gregorian dates"),"date calendar converter تحويل تاريخ",0),
        SearchFeature("age",tr("حساب العمر", "Age calculator"),"birth birthday عمر ميلاد",0),
        SearchFeature("difference",tr("الفرق بين تاريخين", "Difference between dates"),"duration days حساب المدة",0),
        SearchFeature("appointments",tr("مواعيدي والمنبهات", "Appointments and alarms"),"reminder alarm appointment موعد منبه تذكير",2),
        SearchFeature("add",tr("إضافة موعد أو منبه", "Add appointment or alarm"),"new create جديد إضافة",2),
        SearchFeature("tones",tr("نغمة المنبه والاهتزاز والصامت", "Alarm ringtone vibration and silent mode"),"ringtone sound silent vibration popup bubble نغمة صوت صامت اهتزاز فقاعة",2),
        SearchFeature("repeat",tr("تكرار المنبه واستثناء أيام الأسبوع", "Alarm repeat and excluded weekdays"),"repeat recurrence daily monthly تكرار أيام أسبوع شهري يومي",2),
        SearchFeature("tasks",tr("مهام الرواتب والمناسبات المالية", "Salary and financial occasion tasks"),"tasks todo مهام",1),
        SearchFeature("weather",tr("إعدادات الطقس وإشعاراته", "Weather and notification settings"),"weather forecast موقع location حرارة",3),
        SearchFeature("study",tr("إعدادات تعليق الدراسة ومصادره", "School decisions and sources"),"school suspension distance remote تعلم عن بعد دراسة",3),
        SearchFeature("fasting",tr("إعدادات الصيام المستحب", "Voluntary fasting settings"),"fasting suhoor صيام سحور منبه",3),
        SearchFeature("widget",tr("الويدجت ومحتوياته وشاشة القفل", "Widget content and lock screen"),"widget lock screen تطبيق مصغر ويدجيت قفل",3),
        SearchFeature("visibility",tr("إظهار وإخفاء ونقل المناسبات", "Show hide and reorder events"),"hidden visibility ترتيب مخفي نقل إخفاء المناسبات إشعارات",3),
        SearchFeature("language",tr("لغة التطبيق العربية والإنجليزية", "App language Arabic and English"),"language english arabic لغة",3),
        SearchFeature("theme",tr("الثيمات وتصميم التطبيق", "Themes and app design"),"theme design ألوان ثيم تصميم",3),
        SearchFeature("appearance",tr("المظهر الفاتح والداكن", "Light and dark appearance"),"dark light night مظهر ليلي",3),
        SearchFeature("font",tr("حجم الأرقام والخط", "Number and font size"),"font size text تكبير تصغير خط",3),
        SearchFeature("navigation",tr("موضع أزرار التنقل", "Navigation button position"),"navigation top bottom أزرار أعلى أسفل",3),
        SearchFeature("permissions",tr("أذونات التطبيق وتشغيل الخلفية", "Permissions and background settings"),"permission battery background بطارية إذن خلفية",3),
        SearchFeature("rights",tr("الحقوق والخصوصية", "Rights and privacy"),"rights privacy policy usage terms data permissions credits sources copyright ai artificial intelligence حقوق خصوصية بيانات أذونات استخدام مصادر برمجة ذكاء صناعي اصطناعي",3)
    )
    fun inactive(c: android.content.Context,id: String): Boolean = when(id) {
        "fasting" -> FASTING_KEY in OccasionPreferences.hidden(c) || !FastingStore.load(c).enabled
        "study" -> STUDY_KEY in OccasionPreferences.hidden(c) || !StudyStore.settings(c).enabled
        "weather" -> !com.taqwim.ummalqura.weather.WeatherStore.enabled(c)
        else -> false
    }
    fun findFeatures(query: String)=if(OccasionSearch.normalize(query).isBlank())emptyList() else features().filter {OccasionSearch.matches(it.title+" "+it.keywords,query)}
    fun unavailable(query: String,availableIds: Set<String>): Map<String,String> = OccasionChoices.catalog()
        .filter {it.key !in availableIds && OccasionSearch.matches(it.value,query)}
}
