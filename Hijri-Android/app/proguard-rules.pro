# Release-only R8 hardening. Android components/JNI consumer rules remain authoritative.
-repackageclasses 'h'
-renamesourcefileattribute SourceFile

# Release logcat messages are not part of app behavior. Private crash reporting remains available.
-assumenosideeffects class android.util.Log {
    public static *** v(...);
    public static *** d(...);
    public static *** i(...);
    public static *** w(...);
    public static *** e(...);
    public static *** wtf(...);
    public static *** println(...);
}
