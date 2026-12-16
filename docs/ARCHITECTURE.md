# KOMS — System Architecture

## 1. High-Level System Architecture

KOMS uses a **single native Android application** communicating over HTTPS REST (`/api/v1`) with a **NestJS modular backend**, backed by **Supabase Auth** and **Supabase PostgreSQL (via Prisma ORM + PostgreSQL RLS)**.

```mermaid
flowchart LR
    subgraph Android["Android Client (com.koms.app)"]
        UI["Jetpack Compose + Material 3"]
        NAV["Role-Based Navigation Compose"]
        VM["MVVM ViewModels + StateFlow"]
        DOMAIN["Domain Use Cases & Models"]
        REPO["Repositories"]
        NET["Retrofit + OkHttp"]
        LOCAL["Room DB + DataStore"]
        SYNC["WorkManager"]
        UI --> NAV --> VM --> DOMAIN --> REPO
        REPO --> NET
        REPO --> LOCAL
        SYNC --> REPO
    end

    subgraph Backend["Backend (backend/api - NestJS)"]
        GW["Global ValidationPipe & ExceptionFilter"]
        AUTH["Auth Guard (Supabase JWT + RBAC)"]
        MODS["Domain Modules & HealthModule"]
        PRISMA["Prisma ORM"]
        GW --> AUTH --> MODS --> PRISMA
    end

    subgraph Infra["Managed Infrastructure"]
        SUPAAUTH["Supabase Auth"]
        PG["Supabase PostgreSQL + RLS"]
        FCM["Firebase Cloud Messaging"]
    end

    NET -->|REST /api/v1 + Bearer JWT| GW
    AUTH -->|Verify JWT| SUPAAUTH
    PRISMA -->|SQL over TLS| PG
    MODS -.->|Notifications| FCM
```

## 2. Single Native Android Application Architecture

KOMS delivers all five portals inside **one native Android application** (`app/`, package `com.koms.app`) using **role-based navigation** rather than separate APKs.

### Architectural Layers

1. **UI Layer (`ui/`, `feature/`)**:
   - **Jetpack Compose + Material 3** declarative screens.
   - **Single Role-Based Navigation Graph** (`ui/navigation/`) that routes unauthenticated users to the **Public Portal** and authenticated users to their verified portal (`Grand Master`, `Master`, `Senior`, or `Student`) based on server-authoritative claims and scoped permissions.
   - **MVVM + Unidirectional Data Flow (UDF)**: Screens observe immutable `StateFlow<UiState>` exposed by `@HiltViewModel` ViewModels and emit explicit user intents/events.
2. **Domain Layer (`domain/`)**:
   - Pure Kotlin domain models, repository interfaces, and single-purpose use cases with no Android framework dependencies.
3. **Data Layer (`data/`)**:
   - **Remote (`data/remote/`)**: Retrofit + OkHttp REST clients with structured auth/version headers and error mapping.
   - **Local (`data/local/`)**: Room database for structured offline-capable entities and Jetpack DataStore (Preferences) for lightweight session/user preferences.
   - **Repository (`data/repository/`)**: Coordinates remote source of truth with local cache.
4. **Core & Background Services (`core/`)**:
   - **Hilt (`core/di/`)**: Compile-time dependency injection across `Application`, `Activity`, `ViewModel`, networking, storage, and workers.
   - **WorkManager (`core/worker/`)**: Reliable deferred/periodic background synchronisation via `@HiltWorker`.

## 3. NestJS Backend Architecture (`backend/api/`)

The backend is structured as a modular NestJS REST service:

- **Global Request Pipeline**:
  - URI versioning (`/api/v1/...`).
  - Global `ValidationPipe` (`whitelist: true`, `forbidNonWhitelisted: true`, `transform: true`).
  - Global `HttpExceptionFilter` producing consistent structured JSON error responses with correlation/request metadata.
  - Structured HTTP and application logging.
  - OpenAPI / Swagger UI documentation (`/api/docs`) in non-production or controlled environments.
- **Environment Validation**: Strict startup validation of configuration variables (`NODE_ENV`, `PORT`, `DATABASE_URL`, Supabase settings) so misconfigured instances fail fast.
- **Core Modules**:
  - `ConfigModule` (validated configuration)
  - `HealthModule` (`GET /api/v1/health/live`, `GET /api/v1/health/ready`)
  - `DatabaseModule` (Prisma / PostgreSQL connectivity & readiness probe boundary)
  - `AuthModule` (Supabase JWT verification, RBAC role & scoped permission guards placeholder)

## 4. Trust Boundaries & Data Isolation

- **No Client-Side Authority**: Android role-based navigation is strictly a UX boundary; all authorization, dojo scoping, Senior permission checks, and Grand Master student-record restrictions are enforced by the NestJS backend and backed by PostgreSQL Row-Level Security (RLS).
- **Organisation & Dojo Isolation**: Every organisation-scoped and dojo-scoped table enforces `organization_id` and `dojo_id` boundaries.
