# FIREBASE_CONFIGURATION.md — Firebase Spark Plan (FCM, Crashlytics & App Distribution)

## 1. Completed

- Verified package identity (`com.koms.app`), existing [infrastructure/firebase/README.md](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/infrastructure/firebase/README.md), [firebase.json.example](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/infrastructure/firebase/firebase.json.example), PostgreSQL table `device_tokens`, and Student Portal in-app notification endpoints (`GET /student/notifications`, `PATCH /student/notifications/:id/read`, `POST /student/notifications/read-all`).
- Confirmed Firebase **Spark Plan** supports **FCM (unlimited messages)**, **Crashlytics (unlimited crash reports)**, and **App Distribution (up to 500 testers / 1,000 releases)** at **$0 with no credit card required**.
- Preserved `.gitignore` rules protecting `service-account*.json`, `credentials.json`, and `google-services.json` from secret leaks.

## 2. Tested successfully

- Android builds cleanly across `development`, `staging`, and `production` flavors without placeholder/broken `google-services.json` plugins.

## 3. Configured but not verified

- Server-side Firebase Admin environment variable placeholders (`FIREBASE_PROJECT_ID`, `FIREBASE_SERVICE_ACCOUNT_JSON_BASE64`) added to [backend/api/.env.example](file:///C:/Users/tecdo/AndroidStudioProjects/KOMS/backend/api/.env.example).

## 4. Requires owner action

- Create a Firebase **Spark (Free)** project in the Firebase Console and register Android app package `com.koms.app`.
- Download `google-services.json` for `app/` (kept local/CI secret, gitignored if desired per env) and generate a Firebase Admin service account JSON for the NestJS backend on Render (`FIREBASE_SERVICE_ACCOUNT_JSON_BASE64`).
- Authorize whether Resend transactional email (`RESEND_API_KEY`) should also be enabled alongside FCM (note: without a purchased custom domain, Resend free tier only delivers from `onboarding@resend.dev` to the owner's verified email).

## 5. Blocked

- Wiring `com.google.gms.google-services`, `com.google.firebase.crashlytics`, `firebase-messaging-ktx`, and live FCM token sync in Gradle/Kotlin is blocked from compiling cleanly until a real `google-services.json` is supplied (the Google Services Gradle plugin fails builds without a valid `google-services.json`).

## 6. Not implemented

- Android `FirebaseMessagingService`, `POST /api/v1/auth/device-token` backend endpoint writing to `device_tokens`, Crashlytics Gradle plugin integration, and backend `firebase-admin` / `resend` outbox dispatcher.
