# AGENTS.md — KOMS Project Automation & Engineering Rules

This file applies permanently to **all** Antigravity development sessions in the **KOMS** repository (`c:\Users\acer\AndroidStudioProjects\KOMS-GIT
`).

## 1. Repository & Branch Configuration

- **Application**: `KOMS` (`com.koms.app`)
- **Primary Remote**: `origin` (`https://github.com/madrasboy7-creator/KOMS.git`)
- **Primary Branch**: `main`

## 2. Mandatory Automatic GitHub Synchronization Workflow

After completing **every** development task that creates, modifies, or deletes project files, Antigravity **MUST** immediately execute this synchronization workflow **without waiting for the user to ask to push**:

1. **Complete the requested coding task** cleanly within the KOMS architecture.
2. **Save all changed files** and ensure no unintended scratch/temporary files remain.
3. **Review repository changes** using `git status` and `git diff`.
4. **Identify all newly created, modified, and deleted files** and verify every change belongs to the task.
5. **Check for confidential files and credentials**:
   - Ensure `local.properties`, `*.jks`, `*.keystore`, `*.p12`, `*.pem`, `*.key`, `keystore.properties`, `secrets.properties`, `.env`, `.env.*`, tokens, passwords, and private API keys are **never** staged or committed.
   - Scan diffs for hardcoded credentials, API keys, or secrets before staging.
6. **Run appropriate build and validation checks**:
   - Run `.\gradlew.bat assembleDebug testDebugUnitTest` (or additional relevant Gradle/Android lint/test tasks for the change) and confirm all checks pass.
7. **Stage all intended changes** cleanly (`git add ...`), re-verifying `git status` before committing.
8. **Create a meaningful Git commit** with a clear, descriptive commit message summarizing what changed and why.
9. **Automatically push the commit to `origin main`**:
   - Run `git push origin main`.
   - If `origin/main` has advanced, fetch (`git fetch origin`) and integrate safely (`git pull --rebase origin main` or safe merge) without discarding local work or overwriting remote history.
10. **Verify that GitHub accepted the push**:
    - Confirm `git status -sb` shows `main...origin/main` with no ahead/behind divergence and inspect `git log -1 --oneline` / `git ls-remote origin main`.
11. **Report in the final response**:
    - Include the exact **commit ID (SHA)**, commit message, changed files, validation results, and **GitHub synchronization status**.

> **Important Honesty Rule**: Never claim that merely saving a local file automatically uploads it to GitHub. Synchronization happens only through verified Git commits and pushes. If a push or authentication fails, retain all local changes, report the exact error, and guide the user through resolving authentication (e.g., Git Credential Manager).

## 3. Security & Data Protection Rules (Strict)

- **Never** commit or push passwords, personal access tokens, OAuth secrets, or private API keys.
- **Never** commit `local.properties` or signing credentials/keystores.
- **Never** run `git push --force` or `git push -f`.
- **Never** delete local project files without explicit user authorization.
- **Never** discard uncommitted work (`git reset --hard`, `git checkout --`, `git clean -fd`) without explicit user authorization.
- **Never** overwrite remote changes blindly; resolve merge conflicts carefully and preserve history.

## 4. Android Architecture & Code Standards

- Language: **Kotlin** with **Jetpack Compose** and **Material 3**.
- Keep package structure clean under `com.koms.app` (`core/`, `data/`, `domain/`, `feature/`, `ui/`).
- Only implement features explicitly requested by the user; do not invent unrequested screens or business logic.
- Maintain `.gitignore` coverage whenever new tools, modules, or local config files are introduced.
