# KOMS — Project Overview

## 1. Identity & Purpose

**KOMS** (**Karate Organisation Management System**) is a centralised, multi-dojo karate organisation management platform. It provides unified governance, dojo-level administration, delegated operational workflows, student self-service, and public discovery across an entire karate organisation from a single native Android application backed by a REST API and PostgreSQL database.

## 2. Core Objectives

- **Centralised Multi-Dojo Governance**: Manage multiple dojos (branches) under one karate organisation with clear organisational reporting and audit oversight.
- **Strict Role & Scope Isolation**: Separate organisation-wide oversight from dojo-level administration and explicitly delegated senior operations.
- **Controlled Onboarding**: Allow prospective students to discover dojos and apply via the Public Portal while ensuring every membership is reviewed and activated by the assigned Dojo Master.
- **Offline-Resilient Mobile Experience**: Support local caching, preferences persistence, and reliable background synchronisation on Android.

## 3. The Five Official Portals

| # | Portal | Target Audience | Scope & Authority |
| :- | :----- | :-------------- | :---------------- |
| 1 | **Grand Master Portal** | Organisation Head | Highest authority; organisation-wide administration, dojo management, Master assignments, global policies, organisational reports, audit oversight. No unrestricted individual student-record access. |
| 2 | **Master Portal** | Dojo Head / Sensei | Dojo-level administrator; manages assigned dojo, student approvals, student records, Seniors, explicit Senior permissions, attendance, fees, events, and branch reports. |
| 3 | **Senior Portal** | Delegated Senior Instructor / Staff | Delegated dojo operations; executes **only** responsibilities individually granted by the assigned Master (no automatic inheritance). |
| 4 | **Student Portal** | Registered Karate Member | Views and manages permitted personal details, attendance, fee history, achievements, certificates, QR ID, and announcements. |
| 5 | **Public Portal** | Unauthenticated Visitors & Prospective Students | Explores dojos, public information, events, and tournaments, and submits student registration applications. Zero administrative authority. |

## 4. Technology Stack

| Layer | Technology |
| :---- | :--------- |
| **Mobile Client** | Native Android (Kotlin, Jetpack Compose, Material 3, Navigation Compose, Hilt, Retrofit, OkHttp, Coroutines, StateFlow, Room, DataStore, WorkManager) |
| **Backend API** | Node.js, TypeScript, NestJS (REST `/api/v1`, Swagger/OpenAPI, class-validator) |
| **ORM & Database** | Prisma ORM, PostgreSQL (hosted on Supabase with Row-Level Security) |
| **Authentication** | Supabase Auth (JWT verified by NestJS backend) |
| **Infrastructure & Messaging** | Supabase (Auth, Postgres, Storage), Firebase (FCM / push notifications foundation) |
| **CI/CD** | GitHub Actions (build & test workflows for Android and Backend) |

## 5. Repository Layout

```text
KOMS/
├── app/                # Root native Android application (com.koms.app)
├── backend/
│   └── api/            # NestJS REST API backend
├── docs/               # System architecture and engineering documentation
├── infrastructure/     # Supabase (SQL/RLS/migrations) and Firebase foundations
├── .github/workflows/  # CI build and verification workflows
├── AGENTS.md           # Permanent Antigravity GitHub sync & engineering rules
└── .agents/            # Antigravity lifecycle hooks
```
