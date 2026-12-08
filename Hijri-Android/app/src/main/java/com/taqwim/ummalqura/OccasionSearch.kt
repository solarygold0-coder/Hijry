package com.taqwim.ummalqura

import java.text.Normalizer
import java.util.Locale

/** Local bilingual search. Normalization stays lexical because decision parsing also uses it. */
internal object OccasionSearch {
    private val marks=Regex("\\p{M}+")
    private val separators=Regex("[^\\p{L}\\p{N}]+")
    fun normalize(value: String): String = Normalizer.normalize(value,Normalizer.Form.NFKD)
        .replace(marks,"").replace("ـ","").replace('ى','ي').replace('ة','ه')
        .lowercase(Locale.ROOT).replace(separators," ").trim()
    private val groups=listOf(
        "راتب|رواتب|مرتب|معاش|salary|salaries|payday|payroll|wages",
        "تقاعد|متقاعد|متقاعدين|pension|pensions|pensioner|pensioners|retirement|retirees|retired",
        "حساب المواطن|citizen account|citizens account",
        "ضمان|ضمان اجتماعي|social security|social assistance",
        "تأمينات|تامينات اجتماعيه|social insurance",
        "حافز|hafiz|jobseeker support",
        "إجازة|إجازات|عطلة|عطلات|holiday|holidays|vacation|vacations|break",
        "مدرسة|مدارس|مدرسيه|school|schools",
        "الخريف|autumn|fall", "الشتاء|winter", "الصيف|summer", "الربيع|spring",
        "صيام|صوم|fasting|voluntary fasting|recommended fasting",
        "رمضان|ramadan|ramadhan", "عاشوراء|ashura|ashoura", "عرفة|arafah|arafat",
        "عيد الفطر|eid al fitr|eid ul fitr", "عيد الأضحى|eid al adha|eid ul adha",
        "تعليق الدراسة|تعليق الحضور|إغلاق المدارس|تعليق الدوام|school suspension|school closure|schools closed",
        "عن بعد|دراسة عن بعد|تعليم عن بعد|تعلم الكتروني|مدرستي|distance learning|remote learning|online classes|online learning",
        "طقس|جو|weather|forecast", "حرارة|درجة الحرارة|temperature",
        "موسم|مواسم|season|seasons", "منازل|منزلة|mansion|mansions",
        "فاتورة|فواتير|bill|bills", "اتصالات|telecom|telephone",
        "أرامكو|aramco", "سابك|sabic", "اليوم الوطني|national day", "يوم التأسيس|founding day"
    ).map {line->line.split('|').map(::normalize)}
    private fun words(value: String)=normalize(value).split(' ').filter {it.isNotEmpty()}
        .map {word->when {
            word.length>6 && word.startsWith("ولل")->word.drop(3)
            word.length>5 && word.startsWith("لل")->word.drop(2)
            word.length>5 && listOf("بال","وال","كال","فال").any {word.startsWith(it)}->word.drop(3)
            word.startsWith("ال") && word.length>4->word.drop(2)
            else->word
        }}
    private fun containsPhrase(text: List<String>,phrase: List<String>): Boolean =
        phrase.isNotEmpty() && text.windowed(phrase.size).any {it==phrase}
    private val phraseGroups=groups.map {g->g to g.map(::words)}
    private val cache=object: LinkedHashMap<String,String>(256,0.75f,true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String,String>?)=size>256
    }
    private fun expanded(name: String): String = synchronized(cache) {
        cache[name] ?: run {
            val base=normalize(name);val tokens=words(base)
            val result=base+" "+phraseGroups.filter {(_,phrases)->phrases.any {containsPhrase(tokens,it)}}.flatMap {it.first}.joinToString(" ")
            cache[name]=result;result
        }
    }
    private fun oneTypo(a: String,b: String): Boolean {
        if(a.length<4 || b.length<4 || kotlin.math.abs(a.length-b.length)>1)return false
        var i=0;var j=0;var edits=0
        while(i<a.length && j<b.length) {
            if(a[i]==b[j]) {i++;j++;continue}
            if(++edits>1)return false
            when {a.length>b.length->i++;b.length>a.length->j++;else->{i++;j++}}
        }
        return edits+(a.length-i)+(b.length-j)<=1
    }
    fun matches(name: String,query: String): Boolean {
        val terms=words(query)
        if(terms.isEmpty())return true
        val text=expanded(name);val tokens=words(text)
        return terms.all {term->term in text || tokens.any {it.startsWith(term) || oneTypo(term,it)}}
    }
    fun suggestions(names: List<String>,query: String,limit: Int=5): List<String> {
        val q=normalize(query)
        if(q.isBlank() || limit<=0)return emptyList()
        return names.filter {it.isNotBlank()}.distinctBy(::normalize).filter {matches(it,query) && normalize(it)!=q}
            .sortedWith(compareBy<String> {val n=normalize(it);when {n.startsWith(q)->0;q in n->1;else->2}}.thenBy {it.length})
            .take(limit.coerceAtMost(8))
    }
}
