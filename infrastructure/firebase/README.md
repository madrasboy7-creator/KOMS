# Firebase Configuration Foundation

KOMS uses Firebase Cloud Messaging (FCM) for push notifications (e.g., Master registration approval alerts, dojo announcements, and event updates).

## Secret Handling

- Do **not** commit Firebase Admin service-account private keys (`service-account*.json`, `credentials.json`).
- Provide `google-services.json` and backend Firebase credentials securely per environment when push notifications are integrated.
