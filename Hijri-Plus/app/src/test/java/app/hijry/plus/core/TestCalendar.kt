package app.hijry.plus.core

import java.io.File

/** The same table the app ships, read straight from the module's assets. */
val testCalendar: UmmAlQura by lazy { File("src/main/assets/ummalqura.bin").inputStream().use(UmmAlQura::read) }
