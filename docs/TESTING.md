# KOMS — Testing & Quality Strategy

## 1. Testing Principles

- No dummy production data or fake/mock authentication bypasses in application code.
- Every layer must be verifiable independently via deterministic unit tests and explicitly scoped integration tests.

## 2. Android Testing (`app/`)

| Level | Scope | Frameworks & Location |
| :---- | :---- | :-------------------- |
| **Unit Tests** | Domain use cases, repository mapping, ViewModel `StateFlow` / UDF transitions, navigation role-routing logic | JUnit 4, Coroutines Test (`app/src/test/`) |
| **Local Persistence & Worker Tests** | Room DAO queries & WorkManager sync workers (in-memory DB / `TestListenableWorkerBuilder`) | AndroidX Test / JUnit |
| **UI Tests** | Jetpack Compose screen rendering & user intent wiring | Compose UI Test (`app/src/androidTest/`) |

**Commands** *(use flavor-qualified unit tasks because `development`, `staging`, and `production` flavors exist)*:
```powershell
.\gradlew.bat assembleDevelopmentDebug assembleProductionDebug testDevelopmentDebugUnitTest testProductionDebugUnitTest --no-daemon
.\gradlew.bat connectedDevelopmentDebugAndroidTest --no-daemon
```

## 3. Backend Testing (`backend/api/`)

| Level | Scope | Frameworks & Location |
| :---- | :---- | :-------------------- |
| **Unit Tests** | Services, DTO validation, RBAC & permission guards, exception filters, config validation | Jest (`backend/api/src/**/*.spec.ts`) |
| **E2E / HTTP Tests** | Versioned routes (`/api/v1/health/live`, `/api/v1/health/ready`), validation pipe behavior, error envelope format | Jest + Supertest (`backend/api/test/*.e2e-spec.ts`) |
| **Database Integration** | Prisma queries & PostgreSQL RLS policy enforcement against test database | Jest + test Postgres/Supabase instance |

**Commands**:
```bash
npm run build
npm test
npm run test:e2e
```

## 4. CI Validation Gates

GitHub Actions workflows automatically run on pull requests and `main` pushes:
- Android debug build + unit tests
- NestJS TypeScript build + Jest unit/e2e tests
