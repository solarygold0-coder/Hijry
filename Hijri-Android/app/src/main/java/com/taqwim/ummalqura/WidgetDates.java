package com.taqwim.ummalqura;
import java.time.*;
public final class WidgetDates {
 private WidgetDates() {}
 public static long nextMidnight(Instant now, ZoneId zone) {
  return now.atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();
 }
 public static String digits(String value, boolean arabic) {
  if (!arabic) return value;
  StringBuilder out = new StringBuilder(value.length());
  for (char c : value.toCharArray()) out.append(c >= '0' && c <= '9' ? (char)('٠' + c - '0') : c);
  return out.toString();
 }
 public static String[] labels(CoreCal calendar, LocalDate date, boolean arabic) {
  return new String[]{calendar.weekday(date), digits(calendar.label(true,date),arabic), digits(calendar.label(false,date),arabic)};
 }
}
