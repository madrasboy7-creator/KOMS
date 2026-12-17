# RELEASE_1_0_CHECKLIST.md — Android Release 1.0 Candidate & Signing Readiness

## 1. Completed

- Preserved package identity (`applicationId = "com.koms.app"`), `versionCode = 1`, `versionName = "1.0.0"`, icons, Material 3 KOMS branding, and all Phase 1–4 portals in [app/build.gradle.kts](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/app/build.gradle.kts).
- Configured 3 environment flavors (`development`, `staging`, `production`) with no production localhost URLs.
- Configured [network_security_config.xml](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/app/src/main/res/xml/network_security_config.xml) enforcing **HTTPS-only** (`cleartextTrafficPermitted="false"`) in `staging` and `production`.
- Configured release R8 shrinking/minification rules in [app/proguard-rules.pro](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/app/proguard-rules.pro) (`isMinifyEnabled = true`, `isShrinkResources = true`).
- Configured conditional Release signing block in [app/build.gradle.kts](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/app/build.gradle.kts) reading gitignored `keystore.properties` (template at [keystore.properties.example](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/keystore.properties.example)).

## 2. Tested successfully

- Ran `.\gradlew.bat assembleDevelopmentDebug assembleProductionDebug testDevelopmentDebugUnitTest assembleProductionRelease bundleProductionRelease`:
  - `testDevelopmentDebugUnitTest`: **37/37 unit tests passed, 0 failures, 0 skipped**.
  - `minifyProductionReleaseWithR8` & `lintVitalProductionRelease`: **Passed with zero errors**.
  - Generated `app/build/outputs/apk/production/release/app-production-release-unsigned.apk`.
  - Generated `app/build/outputs/bundle/productionRelease/app-production-release.aab`.

## 3. Configured but not verified

- Release signing integration (`signingConfigs.release` reading `keystore.properties` for automatic APK + AAB signing).

## 4. Requires owner action

1. Generate or supply the private Play/distribution release keystore outside Git (`keytool -genkeypair -v -keystore ~/koms-release.jks -keyalg RSA -keysize 4096 -validity 10000 -alias koms-release`) and populate local gitignored `keystore.properties` from `keystore.properties.example`.
2. Deploy Supabase + Render backend and pass `-PPRODUCTION_API_BASE_URL="https://<your-render-url>/api/v1/"` to produce the **final signed Release APK & AAB** targeting the real HTTPS endpoint.
3. Supply Firebase `google-services.json` if Crashlytics & FCM push notifications must be bundled in Release 1.0 before Play/tester distribution.

## 5. Blocked

- Producing a final **signed** `app-production-release.apk` and `app-production-release.aab` pointed at the real production HTTPS API + running live Wi-Fi/mobile-data verification after backend restart.

## 6. Not implemented

- Firebase Crashlytics SDK & Google Play Console listing metadata (out of initial unsigned build scope until `google-services.json` and release keystore are ready).
