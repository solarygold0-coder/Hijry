# Hijri 5.10 security hardening

This release raises the effort of reverse engineering and reduces specific attack surfaces. It cannot prevent decompilation, runtime inspection, repackaging, rooted-device access, or all attacks. No full penetration test, on-device instrumentation, or Play Integrity attestation test was performed. There is no backend or embedded weather credential to protect with a server-side secret.

## Release code and artifacts

R8 minification/resource shrinking were already enabled in 5.9. Release builds now explicitly prohibit Java/JNI debugging, repackage eligible non-entry classes to h, rewrite source-file labels, and remove release Log calls. Android entry components and dependency consumer/JNI keep rules remain authoritative. This is obfuscation, not encryption; readable resource strings and reconstructable logic remain possible.

The signed APK and distributed AAB are audited for accidental source, private keys, password files and identifier-map packaging. R8 mappings remain in the private source archive/diagnostics. The distributed AAB deliberately excludes BUNDLE-METADATA/com.android.tools.build.obfuscation/proguard.map before signing. Upload diagnostics/mapping-5.10.txt separately to the relevant Google Play release for readable crash reports; never distribute that file publicly. Existing key and application ID are retained. The signing key/password in the owner's project archive and Play Console access must remain private.

## Public entry boundary

The exported launcher previously forwarded missed_id/revision/event extras to the reminder acknowledgement worker. It now accepts only harmless page-selection flags, tolerates malformed navigation extras, and does not mutate alarm state from public launch data. An explicit, non-exported AppointmentOpenActivity is now the immutable notification PendingIntent destination. It validates bounded legacy-compatible IDs, revision and event values before using the existing worker's stored-record/revision/event checks. The scheduled alarm, reboot recovery, snooze, ringing service, sensors and widget logic are otherwise unchanged. Previously posted missed notifications are refreshed by existing package-replacement reminder recovery.

## Network and stored data

The manifest explicitly forbids cleartext and uses a network-security config trusting only system CAs. The weather transport validates HTTPS, exact known hosts, port and lack of URL credentials/fragment; automatic redirects are disabled. Existing socket timeouts remain. Responses are bounded by bytes, including unknown-length and multibyte content, with cancellation respected. TLS/hostname verification are not replaced, and rotating third-party certificates are not pinned.

Backup is disabled and all private CE/DE, database, shared-preference, file and app-external domains are excluded from both cloud backup and device transfer rules. This prevents standard backup/migration of app data; reinstall/device migration will not restore these appointments/preferences automatically. It does not prevent a rooted device from extracting local data. Updating the existing app retains its local data.

## Validation

Tests cover destination confusion, cleartext/alternate ports/credentials/fragments, exact/exceeded/multibyte response limits, interruption, and missed-notification request validation alongside existing regressions. Release validation checks the compiled manifest's exported boundaries and backup/network/debug flags, private R8 name mappings and actual DEX strings, bundletool validation, signing, generated APK certificates, native/ZIP 16KB alignment, and tampered APK/JAR rejection. These checks are scoped evidence, not a certification or claim of invulnerability.

References:
https://mas.owasp.org/MASVS/11-MASVS-RESILIENCE/
https://developer.android.com/privacy-and-security/security-config
https://developer.android.com/privacy-and-security/risks/backup-best-practices
https://developer.android.com/topic/performance/app-optimization/global-options
