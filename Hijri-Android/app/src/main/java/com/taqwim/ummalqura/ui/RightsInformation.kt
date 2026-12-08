package com.taqwim.ummalqura.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.taqwim.ummalqura.*

internal data class CreditSection(val title: String,val description: String,val links: List<Pair<String,String>> = emptyList())
internal object RightsInformation {
    val development: String get()=tr("بُرمج وطُوّر هذا التطبيق باستخدام أدوات الذكاء الاصطناعي.", "This application was programmed and developed using artificial intelligence tools.")
    fun sections(): List<CreditSection> = listOf(
        CreditSection(tr("التطوير والحقوق", "Development and rights"),development+"\n"+tr(
            "هجري تطبيق مستقل. تبقى حقوق البيانات والمكونات الخارجية لأصحابها وفق تراخيصها. ذكر الجهات والمصادر لا يعني رعايتها أو اعتمادها للتطبيق.",
            "Hijri is an independent application. External data and components remain subject to their owners’ rights and licences. Listing a source does not imply sponsorship or endorsement.")),
        CreditSection(tr("التقويم الهجري والميلادي", "Hijri and Gregorian calendar"),tr(
            "التحويل محلي بجدول أم القرى المرفق ضمن النطاق 1300–1600هـ. قورن الجدول بمرجع HijrahDate في Java. التاريخ الديني المعروض حساب تقويمي؛ الإعلان الرسمي يحدد المواعيد المعتمدة عند اختلاف الرؤية.",
            "Conversion uses a bundled Umm al-Qura table covering AH 1300–1600, checked against Java HijrahDate. Religious dates are calendar calculations; official announcements determine adopted dates when observations differ."),listOf("Java / HijrahChronology" to "https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/time/chrono/HijrahChronology.html")),
        CreditSection(tr("الطقس وجودة الهواء", "Weather and air quality"),tr(
            "Weather data by Open-Meteo.com. بيانات الطقس عبر Open-Meteo، وبيانات الغبار من CAMS عبر واجهة جودة الهواء. تُقرب الأرقام وتترجم الأوصاف وتُشتق رموز وتنبيهات داخل التطبيق؛ ليست إنذارات رسمية ولا قياسات حساس الهاتف. بيانات API مرخصة وفق CC BY 4.0؛ شروط استخدام الخدمة منفصلة عن ترخيص البيانات.",
            "Weather data by Open-Meteo.com. Dust data from CAMS via the air-quality API. Values are rounded, descriptions translated, and icons and alerts derived in the app; they are not official warnings or phone-sensor readings. API data use CC BY 4.0; service terms are separate from the data licence."),listOf("Open-Meteo" to "https://open-meteo.com/",tr("ترخيص البيانات", "Data licence") to "https://open-meteo.com/en/licence","CC BY 4.0" to "https://creativecommons.org/licenses/by/4.0/","CAMS / Open-Meteo" to "https://open-meteo.com/en/docs/air-quality-api")),
        CreditSection(tr("المواعيد المالية والرواتب", "Financial dates and salaries"),tr(
            "جداول وقواعد مرفقة من المراجع المنشورة للجهات المعنية. المواعيد الموسومة «متوقع» حسابية ولا تؤكد إيداعًا أو أهلية. مواعيد الشركات التي يحددها المستخدم بيانات محفوظة من اختياره؛ لا تتصل بحساباته البنكية.",
            "Bundled schedules and rules reference the relevant published sources. Estimated dates do not confirm a deposit or eligibility. User-configured company dates are the user’s own settings and do not connect to bank accounts."),listOf(tr("وزارة المالية — رواتب 2026", "Ministry of Finance — 2026 payroll") to "https://www.mof.gov.sa/mediacenter/Payroll/Pages/2026.aspx",tr("التأمينات الاجتماعية", "Social Insurance") to "https://www.gosi.gov.sa/",tr("حساب المواطن", "Citizen Account") to "https://www.ca.gov.sa/",tr("صندوق تنمية الموارد البشرية", "Human Resources Development Fund") to "https://www.hrdf.org.sa/",tr("وزارة الموارد البشرية والتنمية الاجتماعية", "Ministry of Human Resources and Social Development") to "https://www.hrsd.gov.sa/")),
        CreditSection(tr("الإجازات وتعليق الدراسة", "School holidays and study decisions"),tr(
            "تقويم الإجازات جدول مرفق ويحتاج تحديثًا عند تغييره. متابعة القرارات تفحص إدارة التعليم المختارة ووزارة التعليم وواس بحسب توفر بيانات قابلة للتحقق. يُعرض نوع القرار وتاريخه ومصدره. عدم العثور على إعلان لا يؤكد استمرار الحضور؛ راجع المدارس والمحافظات المشمولة.",
            "School holidays are bundled and require an update when schedules change. Decision monitoring checks the selected authority, Ministry of Education and SPA where verifiable data are available. Decision type, dates and source are shown. No result does not confirm in-person attendance; check the covered schools and districts."),listOf(tr("وزارة التعليم — التقويم الدراسي", "Ministry of Education — academic calendar") to "https://www.moe.gov.sa/ar/education/generaleducation/Pages/academicCalendar.aspx",tr("دليل إدارات التعليم", "Education authority directory") to "https://www.moe.gov.sa/ar/contact-and-participation/directories?kind=departments",tr("وكالة الأنباء السعودية — واس", "Saudi Press Agency — SPA") to "https://www.spa.gov.sa/ar",tr("الهيئة الملكية — التقويم التعليمي", "Royal Commission — education calendar") to "https://rcjy.edu.sa/ar/general-education-calendar/",tr("صحيفة المدينة — مرجع الإجازات الإضافية", "Al-Madina — additional school holiday reference") to "https://www.al-madina.com/article/1003272")),
        CreditSection(tr("الصيام والمواسم", "Fasting and seasons"),tr(
            "تذكيرات الصيام مبنية على الأنواع المرفقة وروابط المراجع المبينة في إعدادات الصيام، وليست فتوى شخصية. المواسم والمنازل جداول حسابية محلية وقد تختلف حدودها وتسمياتها بحسب المرجع.",
            "Fasting reminders use the bundled categories and the references linked in fasting settings, not a personal religious ruling. Seasons and lunar mansions use local tables; boundaries and names may differ by reference."),listOf(tr("مرجع صوم التطوع — موقع ابن باز", "Voluntary fasting reference — Ibn Baz") to "https://binbaz.org.sa/fatwas/10173/صوم-التطوع-والايام-التي-يستحب-صيامها")),
        CreditSection(tr("المكتبات والمكونات", "Libraries and components"),tr(
            "يستخدم التطبيق AndroidX وJetpack Compose وKotlin ومكونات منصة Android. تُطبق تراخيص المكونات الخارجية؛ هذا القسم لا ينقل ملكيتها للتطبيق ولا يغير ترخيصها.",
            "The app uses AndroidX, Jetpack Compose, Kotlin and Android platform components. External component licences apply; this section does not transfer ownership or change their licences."),listOf("AndroidX / Apache 2.0" to "https://android.googlesource.com/platform/frameworks/support/+/androidx-main/LICENSE.txt","Kotlin / Apache 2.0" to "https://github.com/JetBrains/kotlin/blob/master/license/LICENSE.txt"))
    )
}
@Composable
internal fun RightsEntry() {
    var open by rememberSaveable {mutableStateOf(false)}
    val colors = PrivacyPolicyColors
    val dark = MaterialTheme.colorScheme.background.luminance() < .5f
    OutlinedButton(onClick={open=true},modifier=Modifier.fillMaxWidth(),
        colors=ButtonDefaults.outlinedButtonColors(containerColor=colors.background(dark),contentColor=colors.foreground(dark)),
        border=BorderStroke(1.dp,colors.outline(dark))) {Text(tr("الحقوق والخصوصية", "Rights and privacy"))}
    if(open)RightsDialog {open=false}
}
@Composable
internal fun RightsDialog(onClose: ()->Unit) {
    val context=LocalContext.current
    var linkError by remember {mutableStateOf(false)}
    AppAlertDialog(onDismissRequest=onClose,title={Text(tr("الحقوق والخصوصية", "Rights and privacy"))},text={
        Column(Modifier.fillMaxWidth().heightIn(max=480.dp).visibleVerticalScroll(),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Text(tr("هجري", "Hijri")+" · "+appUserAgent(context).removePrefix("HijriAndroid/"),style=MaterialTheme.typography.titleMedium)
            PrivacyInformation.sections().forEach { (title, body) ->
                Text(title, style=MaterialTheme.typography.titleSmall, color=MaterialTheme.colorScheme.primary)
                Text(body, style=MaterialTheme.typography.bodyMedium)
                HorizontalDivider()
            }
            RightsInformation.sections().forEach {section->
                Text(section.title,style=MaterialTheme.typography.titleSmall,color=MaterialTheme.colorScheme.primary)
                Text(section.description,style=MaterialTheme.typography.bodyMedium)
                section.links.forEach {(label,url)->TextButton(onClick={
                    linkError=runCatching {context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url)))}.isFailure
                },modifier=Modifier.fillMaxWidth()) {Text(label)}}
                HorizontalDivider()
            }
            if(linkError)Text(tr("تعذر فتح الرابط؛ تحقق من توفر متصفح.", "Could not open link; check that a browser is available."),color=MaterialTheme.colorScheme.error)
        }
    },confirmButton={TextButton(onClick=onClose) {Text(tr("إغلاق", "Close"))}})
}
