# EduReach Mobile (Android)

Learner app for the EduReach LMS. It uses the **same Spring Boot API and accounts as the web app**
(`/api/...`, JWT login). Built with Kotlin, Jetpack Compose, Retrofit, Room and WorkManager.

## What works in this first version
- Sign in / create a **learner** account (instructors, admins and parents are told to use the web app)
- Dashboard with course progress, enroll in published courses
- **Download a course** for offline use (modules, lessons, quizzes; no answers are included)
- Read lessons, mark them complete, take quizzes and assignments
- **Offline queue + background sync**: anything done offline is saved on the phone and uploaded through
  `POST /api/sync` when the connection returns. Each event has a unique `clientId`, so retries never count twice.
- Confirmation before submitting a quiz with unanswered questions (same rule as the web app)
- Notifications list (read/unread), sync screen (queue, last sync, stuck items, remove downloads)

Not built yet: Parent screens, push notifications (needs Firebase + backend support), live sessions, profile editing,
video/audio playback inside the app (links open in the phone's browser).

## Run it
1. Start the backend (`./mvnw spring-boot:run` in `backend/`). Demo learner: `ana@edureach.com` / `password123`.
2. Open this folder in **Android Studio** (Ladybug or newer, JDK 17). Accept the Gradle sync prompts.
3. Create an emulator (Pixel, API 34+) and press **Run**.

### Backend address
Set in `gradle.properties`:
| Where you run | `edureachDebugUrl` |
|---|---|
| Emulator | `http://10.0.2.2:8080/` (default) |
| Real phone, USB | run `adb reverse tcp:8080 tcp:8080`, then `http://localhost:8080/` |
| Real phone, Wi-Fi | `http://<your PC's IP>:8080/` and allow port 8080 in the firewall |

Release builds use `edureachReleaseUrl` and must point to a deployed HTTPS backend.
Plain HTTP is allowed in **debug builds only** (`app/src/debug/...network_security_config.xml`).

## Test checklist
1. Sign in as `ana@edureach.com`, open a course (it downloads first).
2. Turn on **airplane mode**. Complete a lesson and take a quiz. You should see "Saved on this device".
3. Turn the network back on. Open **Sync**: the queue should empty (or tap **Sync now**).
4. Check the web app: progress and the submission appear.
5. Tap **Sync now** again: nothing is duplicated.

## Project map
```
app/src/main/java/com/it342g02/vibecoder/edureach/
  data/remote/   Models.kt (mirror of backend DTOs), EduReachApi.kt, AuthInterceptor.kt
  data/local/    SessionStore.kt (encrypted JWT), Db.kt (Room: downloads, completed lessons, sync queue)
  data/          Repository.kt  <- all offline/sync rules live here
  sync/          SyncWorker.kt  <- WorkManager (network-constrained, retries with backoff)
  ui/            AppRoot.kt (navigation) and one file per screen group
```

## Backend changes recommended before release
- Block self-registration as INSTRUCTOR (the app only registers `LEARNER`, but the API still accepts any role).
- Remove the default `JWT_SECRET` / admin code fallbacks in `application.properties`.
- Check enrollment and published status in `/api/offline/courses/{id}/package` and quiz endpoints.
- Add unique constraints on `sync_logs(user_id, client_id)`, `lesson_progress`, `enrollments`.
