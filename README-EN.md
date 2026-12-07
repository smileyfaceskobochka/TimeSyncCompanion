[Русская версия](README.md)

# TimeSync Companion

Android companion app for **TimeSyncBot**. It reads the bot's public schedule API and
keeps the timetable, free classrooms, group meetings and personal notes available on the
phone, including a home-screen widget and local reminders.

- Application ID / Kotlin package: `com.smileyfaceskobochka.timesynccompanion`
- Widget class: `TimeSyncCompanionWidget`
- Version: `1.2.2` (`versionCode` 5)
- Min SDK 26, compile/target SDK 35, Kotlin 2.1.10, AGP 8.8.2, Gradle 8.11.1, JDK 21

The UI text is Russian; this document is English, matching the code.

## What it is

- Student and teacher schedules from the TimeSyncBot API, cached in local SQLite.
- Free-classroom lookup for a building, day and lesson pair.
- Common free windows ("meetings") for two or more student groups.
- Local notes with date/time reminders that fire even when the app is closed.
- A Jetpack Glance home-screen widget for today/tomorrow/the day after tomorrow.
- AlarmManager-based reminders: a daily digest, pre-lesson alerts and note reminders. The
  digest and note alarms are exact when the OS grants `SCHEDULE_EXACT_ALARM`; pre-lesson
  alerts use an inexact idle-safe alarm.

## Screens

The bottom navigation has five destinations (`NavigationScreen` in `MainActivity.kt`).

### Schedule

- Student/teacher toggle (`Студент` / `Преподаватель`); the two modes keep separate
  targets and separate favourites.
- Target search with debounced autocomplete from `searchGroups` / `searchTeachers`.
- Period tabs: `3 дня`, `Неделя`, `След. неделя`; the last chosen period is stored in
  `user_settings` (`default_period_mode`).
- In the 3-day view, day chips for `Сегодня`, `Завтра`, `Послезавтра`.
- Subgroup filter `Все` / `1 подгр.` / `2 подгр.`, available in student mode only and
  persisted as `active_subgroup`.
- Tracked-subject pinning: starring a subject stores it in `tracked_subjects`. Tracking
  is pinning, not hiding: every pair stays visible, and for a grouped `По выбору` card
  the pinned subject(s) become the card title. This applies to student mode only; teacher
  schedules ignore tracked subjects.
- Favourite groups and teachers, stored per direction in `favorites`, with a quick-switch
  chip row.
- Pull-to-refresh forces a network fetch for the selected period (3 days or week); a normal
  load reads SQLite first and fetches only when the cached days are absent.

### Occupancy

Building selector, date selector (`Сегодня` / `Завтра`) and lesson-pair selector. Uses
`GET /occupancy/buildings` and `GET /occupancy/free-rooms`; on API failure the building
list falls back to the known VyatSU buildings.

### Meetings

Two group fields with autocomplete, a date picker, and `GET /meetings/free-slots` to show
the pairs in which none of the selected groups has class. The server requires at least two
groups.

### Notes

Client-local notes with a separate bold title and body, a note date/time, and a done
state. Each future, unfinished note is scheduled as an alarm keyed by its database id;
notes are never uploaded.

### Settings

- Default period, subgroup, and visibility switches for teachers, building and window
  information (`show_teachers`, `show_building`, `show_windows`).
- Theme mode and Material You dynamic colour.
- API base URL with a `GET /health` connectivity check, plus cache summary and cache
  clearing.
- Notification switches and times, a notification-permission request, and a test
  notification.

## Widget

`TimeSyncCompanionWidget` is a Glance widget with responsive 2x2, 4x2 and 4x4 layouts.

- Segmented day tabs select today, tomorrow or the day after tomorrow (`KEY_DAY_OFFSET`).
- The header shows the tracked group or teacher and opens `MainActivity`; the refresh
  button (`RefreshWidgetAction`) re-fetches from the API into SQLite.
- Each widget tracks one target at a time, but student and teacher targets are stored and
  refreshed separately ("per-direction" tracking). The daily worker syncs every group and
  teacher referenced by a placed widget, plus the defaults.
- Data is rendered from `KEY_LESSONS_CACHE` in widget preferences, so switching days is
  instant when the day is already cached.

Glance state keys:

| Constant | Preference key | Meaning |
| --- | --- | --- |
| `KEY_SCREEN` | `widget_screen` | `STUDENT` or `TEACHER` |
| `KEY_GROUP_NAME` | `student_group_name` | Tracked student group |
| `KEY_TEACHER_NAME` | `teacher_name` | Tracked teacher |
| `KEY_DAY_OFFSET` | `widget_day_offset` | `0` today, `1` tomorrow, `2` the day after |
| `KEY_LESSONS_CACHE` | `lessons_cache_json` | Serialized `List<GroupedLessonItem>` for the selected day |

The widget also stores `teacher_dept` and `last_sync_date` internally.

## Notifications

Channels created by `ScheduleNotificationManager.initChannels`:

| Channel ID | Purpose | Importance |
| --- | --- | --- |
| `timesync_daily_channel` | Morning schedule digest | Default |
| `timesync_lessons_channel` | Pre-lesson alerts | High |
| `timesync_notes_channel` | Note reminders | High |

Settings stored in `user_settings`:

- `notify_daily` (default `true`) and `notify_daily_time` (default `07:30`) control the
  daily digest. `DigestAlarmScheduler` arms `setExactAndAllowWhileIdle` at that time when
  exact alarms are permitted and falls back to `setAndAllowWhileIdle`; the daily
  WorkManager sync deliberately does not post the digest.
- `notify_before_lesson` (default `true`) and `notify_before_minutes` (default `15`)
  control pre-lesson alerts. `LessonAlarmScheduler` schedules them with
  `setAndAllowWhileIdle`, i.e. the OS may shift them inside an inexact window.
- Notes use their own per-note alarm; `NoteAlarmScheduler` uses
  `setExactAndAllowWhileIdle` when exact alarms are permitted and falls back to
  `setAndAllowWhileIdle` otherwise.

`BootReceiver` re-arms the alarms after a reboot. Without `POST_NOTIFICATIONS` (Android
13+) the channels exist but notifications are not shown.

## Data

Local SQLite database `timesyncbot_schedule.db`, schema version 5, managed by
`ScheduleDatabaseHelper`.

| Table | Contents |
| --- | --- |
| `cached_days` | One grouped schedule per `(screen_type, target_name, date)`: grouped JSON, lesson count, `updated_at` |
| `cached_lessons` | Individual lesson rows (pair number, times, subject, type, teacher, building, room, subgroup, group) |
| `favorites` | Pinned targets: `target_type` (`STUDENT`/`TEACHER`) and `target_name` |
| `user_settings` | Key/value store for every preference described above |
| `notes` | Local notes: `title`, `text`, `note_time`, `created_at`, `is_done` |
| `tracked_subjects` | Subjects pinned in the UI to label grouped `По выбору` cards |

Reads are offline-first: the schedule screen and widget read SQLite before the network.
`fetchAndStoreScheduleFor3Days` refreshes a rolling **3-day cache** (today plus two days)
and deletes older cached days; the week view stores 7 days starting on Monday.
`WorkManagerScheduler` enqueues a daily periodic sync (`timesyncbot_daily_schedule_sync`)
with a network constraint, and the widget/screens can request an immediate one-shot sync.
The database upgrades in place from earlier versions.

## API

`TimeSyncBotApiClient` (Ktor + OkHttp + kotlinx.serialization) talks to the public
TimeSyncBot API. The default base URL is `https://katze-fra2.meowww.me/api/v1`; it can be
changed in Settings and is persisted as `api_base_url`. Paths below are relative to that
base URL, and non-ASCII group/teacher names are percent-encoded.

| Suspend function | HTTP call | Parameters | Returns |
| --- | --- | --- | --- |
| `searchTeachers` | `GET /teachers/search` | `q` | `List<String>` |
| `searchGroups` | `GET /groups/search` | `q` | `List<String>` |
| `getTeacherCurriculum` | `GET /teachers/{teacher}/curriculum` | — | `TeacherCurriculumResponse` |
| `getTeacherSchedule` | `GET /teachers/{teacher}/schedule` | `days`, optional `date` | `TeacherScheduleResponse` |
| `getGroupSchedule` | `GET /schedule/{group}` | `days`, optional `date` | `StudentScheduleResponse` |
| `getBuildings` | `GET /occupancy/buildings` | — | `List<String>` |
| `getAvailablePairs` | `GET /occupancy/available-pairs` | `building`, optional `date` | `List<Int>` |
| `getFreeRooms` | `GET /occupancy/free-rooms` | `building`, `pair`, optional `date` | `FreeRoomsResponse` |
| `getCommonFreeSlots` | `GET /meetings/free-slots` | comma-separated `groups`, optional `date` | `CommonFreeSlotsResponse` |
| `getHealth` | `GET /health` | — | `HealthResponse` |

The client default for `days` is 1; the schedule screen asks for 3 days and the week view
for 7. There is no authentication header: the public API is unauthenticated.

## Build

Requirements: JDK 21 (pinned via `org.gradle.java.home` in `gradle.properties`) and an
Android SDK with platform 35. `local.properties` points at the SDK and is not tracked.

```bash
./gradlew :app:assembleDebug     # APK at app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:installDebug      # install on a connected device/emulator
./gradlew :app:testDebugUnitTest # JVM unit tests
```

The C++ sources under `app/src/main/cpp` belong to the old scaffold and are not compiled —
`externalNativeBuild` is commented out in `app/build.gradle.kts`.

## Release

Releases are tag-driven. Push a tag matching `v*`, for example `v1.3.0` or `v1.3.0-rc1`:

```bash
git tag v1.3.0
git push origin v1.3.0
```

The `release.yml` workflow derives `VERSION_NAME` and `VERSION_CODE` from the tag and writes
them into `version.properties` for that build only, so the file stays the single version
source in the repository. It then requires a matching `## <version>` section in
`CHANGELOG_SHORT.md`, runs `:app:testDebugUnitTest` and `:app:assembleRelease`, and attaches
the signed `app-release.apk` to a GitHub Release. A tag containing `-` is published as a
pre-release.

Signing comes from GitHub Actions secrets: `KEYSTORE_BASE64` (the base64-encoded keystore),
`KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD`. The workflow decodes the key to
`$RUNNER_TEMP/release.keystore` and exposes its path as `KEYSTORE_PATH`. No keystore or
password is stored in the repository. For a local release build, export the same four
variables and point `KEYSTORE_PATH` at a keystore kept outside the checkout.

## Permissions

| Permission | Why |
| --- | --- |
| `INTERNET` | Schedule, occupancy, meetings and health requests |
| `ACCESS_NETWORK_STATE` | WorkManager network constraints |
| `RECEIVE_BOOT_COMPLETED` | Re-arm alarms after a reboot |
| `POST_NOTIFICATIONS` | Show digest, lesson and note notifications (Android 13+) |
| `READ_CALENDAR` | Read-only system-calendar integration in the schedule screen |
| `SCHEDULE_EXACT_ALARM` | Exact timing for the daily digest and note reminders where granted |

## Limitations

- **No elective selection.** Choosing optional subjects is a bot-only feature; the
  companion deliberately has no elective selector and renders every pair the API returns.
- **No server-side account.** There is no login and no cloud sync; settings, favourites,
  tracked subjects and notes live only in the device database.
- **One widget target at a time.** A widget shows either a student group or a teacher, not
  both simultaneously (student and teacher targets are still tracked separately).
- **Release builds need the signing secrets.** A release cannot be produced without the
  `KEYSTORE_*` secrets or an equivalent local keystore and environment variables.
- The C++/JNI scaffold is not built; the widget is pure Kotlin/Glance.
