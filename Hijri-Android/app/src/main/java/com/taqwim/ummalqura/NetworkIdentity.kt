package com.taqwim.ummalqura

import android.content.Context

/** Identify the installed release rather than leaving an old hard-coded request version. */
internal fun appUserAgent(c: Context): String {
    val version=runCatching {c.packageManager.getPackageInfo(c.packageName,0).versionName}
        .getOrNull()?.replace(Regex("[^A-Za-z0-9._-]"),"")?.take(32)?.takeIf {it.isNotEmpty()} ?: "unknown"
    return "HijriAndroid/$version"
}
