# Google Play bundle — Hijri 5.9

Application ID: com.taqwim.ummalqura
Version name: 5.9
Version code: 50
Minimum SDK: 26
Target/compile SDK: 36

This release updates only target SDK and release version metadata. The original source logic, resources, launcher icon and signing key are preserved. The supported modern Compose BackHandler and edge-to-edge inset handling were reviewed for target API 36; there were no legacy onBackPressed/KEYCODE_BACK interception paths or edge-to-edge opt-outs to migrate.

Build the release bundle with ./gradlew bundleRelease, then sign the unsigned app-release.aab using jarsigner and the existing hijri key in signing/hijri-release.jks (password file signing/password.txt). Do not share that key or its password publicly. APKs still use apksigner; AAB files use JAR signing.

Packaging checks include existing unit tests and Android lint, jarsigner verification, bundletool validation, generated universal APK signature/manifest/alignment checks, and 16 KB ELF load alignment for included 64-bit native libraries. No on-device validation or Google Play Console upload/review was performed. Play App Signing and the store's listing/declarations are configured in the publisher's Play Console.

Official references:
https://developer.android.com/google/play/requirements/target-sdk
https://developer.android.com/about/versions/16/behavior-changes-16
https://developer.android.com/build/building-cmdline
