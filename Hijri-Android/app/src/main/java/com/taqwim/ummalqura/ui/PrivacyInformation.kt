package com.taqwim.ummalqura.ui

import androidx.compose.ui.graphics.Color
import com.taqwim.ummalqura.tr

/** An offline explanation of this build's actual data flows; no network request on opening. */
internal object PrivacyInformation {
    fun sections(): List<Pair<String,String>> = listOf(
        tr("بياناتك على الهاتف", "Data on your phone") to tr(
            "تُحفظ المواعيد والمهام وخيارات الصيام والإعدادات داخل مساحة التطبيق. تحويل التاريخ الهجري والميلادي محلي، ولا تُرسل هذه البيانات إلى مزوّد الطقس أو مواقع التعليم. قد يُحفظ تقرير عطل تقني محليًا؛ لا يُرفع تلقائيًا. النسخ الاحتياطي التلقائي لبيانات التطبيق معطّل.",
            "Appointments, tasks, fasting choices and settings are stored in the app’s private storage. Date conversion is local; these records are not sent to weather or education services. A technical crash report may be stored locally and is not uploaded automatically. Automatic app-data backup is disabled."),
        tr("الموقع والطقس", "Location and weather") to tr(
            "عند تحديد الموقع تُرسل إحداثياته إلى Open-Meteo لجلب الطقس وجودة الهواء. قد تستخدم خدمة تحديد اسم المدينة في Android الموقع أيضًا. تُحفظ آخر إحداثيات وتوقعات على الهاتف؛ تستعمل فحوص الخلفية الموقع المحفوظ دون تتبع مستمر أو إذن موقع في الخلفية. لإيقاف طلبات الطقس عطّل الطقس من إعداداته. سحب إذن الموقع وحده لا يمسح الموقع المحفوظ ولا يوقف الطلبات المبنية عليه.",
            "Setting your location sends its coordinates to Open-Meteo for forecasts and air quality. Android’s city-name lookup may also use the location. The last coordinates and forecast are stored on your phone. Background checks reuse that saved location without continuous tracking or background-location permission. Disable weather in its settings to stop weather requests. Revoking location permission alone does not erase the saved position or stop requests using it."),
        tr("تعليق الدراسة والمصادر", "School announcements and sources") to tr(
            "تُطلب أخبار إدارة التعليم المختارة ووزارة التعليم ووكالة الأنباء السعودية عبر اتصال مشفر. لا تُرسل مواعيدك أو مهامك أو إحداثيات هاتفك إلى هذه المواقع. قد تتلقى المواقع معلومات الاتصال المعتادة مثل عنوان IP وفق سياساتها. المتابعة لا تشمل كل قنوات الإعلان أو الجامعات. فتح رابط مصدر أو فتوى ينقلك إلى المتصفح وتطبق عليه سياسة الموقع الخارجي.",
            "News from the selected authority, Ministry of Education and Saudi Press Agency is fetched over encrypted connections. Your appointments, tasks and phone coordinates are not sent to these websites. They may receive normal connection metadata such as your IP address under their policies. Coverage excludes universities and is not a complete feed of all channels. Source and religious-reference links open in your browser under the external site’s policy."),
        tr("الاستخدام وإدارة البيانات", "Usage and data management") to tr(
            "يمكن تعطيل الطقس والمتابعة والإشعارات من إعداداتها. التواريخ والمواعيد المتوقعة أدوات تذكير؛ راجع المصدر الرسمي للقرارات والدفعات. تعتمد دقة توقيت التنبيه على أذونات النظام وإعدادات الجهاز. حذف بيانات التطبيق أو إزالته يحذف السجلات المحلية؛ لا توجد استعادة سحابية تلقائية في هذا الإصدار. يعرض قسم الحقوق المصادر وبيان التطوير باستخدام الذكاء الاصطناعي.",
            "Weather, monitoring and notifications can be disabled in their settings. Calculated dates and estimates are reminders; verify decisions and payments with official sources. Alert timing depends on system permissions and device settings. Clearing app data or uninstalling removes local records; this version has no automatic cloud restore. Rights and sources lists the references and AI development disclosure."),
        tr("الأذونات والتنبيهات", "Permissions and alerts") to tr(
            "الإشعارات لعرض التنبيهات، والمنبه الدقيق لتحسين الالتزام بموعد التنبيه، وتشغيل الوسائط في المقدمة لرنين المنبه مع إشعار واضح، وقفل الاستيقاظ لفترة محدودة لإكمال العمل. لا يطلب التطبيق الظهور فوق التطبيقات أو خدمات الوصول أو فتح شاشة القفل. يتحكم Android في توقيت الخلفية وعدم الإزعاج. يمكن مراجعة الأذونات من إعدادات النظام؛ قد يطلب التطبيق استكمال أذونات المنبه عند سحبها.",
            "Notifications display alerts; exact alarms improve timing; foreground media playback rings alarms with a visible notification; bounded wake locks allow short work to finish. The app does not request overlays, accessibility services or lock-screen takeover. Android controls background timing and Do Not Disturb. Permissions can be reviewed in system settings; the app may ask you to restore alarm permissions after revocation.")
    )
}
internal object PrivacyPolicyColors {
    fun background(dark: Boolean)=if(dark)Color(0xFF143858) else Color(0xFFE3F0FF)
    fun foreground(dark: Boolean)=if(dark)Color(0xFFE8F3FF) else Color(0xFF12385F)
    fun outline(dark: Boolean)=if(dark)Color(0xFF8EBFF2) else Color(0xFF285F98)
}
