# Offline Rider Tracking — Requirements Review

**Verdict:** The current project implements the offline queue, ordered retries, and Compose rider controls. Locations repeat every 3 seconds, and a rider can start a new trip after completing the previous one. Both differ from the written exercise. The current workspace and submission ZIP also contain different revisions.

## Findings

| Priority | Finding | Evidence and impact |
| --- | --- | --- |
| High | Location updates repeat every 3 seconds. | `LocationProducer.start()` calls `delay(30_00)`, which is 3,000 milliseconds. The exercise calls for approximately 10 seconds. The required producer test expects one capture at virtual time 9,999 ms. With the current constant it observes four captures, including the immediate sample. Restore `delay(10_000)` and keep the timing assertion. |
| High for strict submission | The app supports successive trips. | `RiderRepository.startTrip()` permits a new trip when the latest trip is completed, and the Compose screen enables **Start trip** in that state. Each trip gets a new ID and earlier events remain in Room. This implements the later reset request and enforces one active trip at a time. The written exercise says to support one trip, so a strict submission should block subsequent trips or document evaluator approval for the extension. |
| Submission | The ZIP and README do not describe the current workspace. | The ZIP passes its integrity check, but its repository, location producer, and integration test differ from the workspace. The README still describes a fixed trip ID, 10-second sampling, and three integration tests. The workspace has sequential trip IDs, a 3-second timer, and four integration tests. Update the README and regenerate the ZIP from the chosen submission revision. |

## Requirement coverage

| Requirement | Assessment |
| --- | --- |
| Kotlin and Jetpack Compose | The single `:app` module uses Kotlin, Compose Material 3, MVVM, Room, Coroutines and Flow, and Hilt. The launcher calls Compose `setContent`. The legacy activity layout is absent. |
| Initial state and simulated connectivity | Fresh app data starts offline with no trip, no location, and zero pending events. Going offline preserves the active trip, pauses sampling, and retains pending events. Going online resumes sampling for an active trip and requests sync. Connectivity is app state. |
| Controls and immediate local updates | The screen exposes Go online, Go offline, Start trip, Complete trip, and Retry pending events. It displays rider state, trip state, coordinates, capture time, pending count, and latest sync error. The ViewModel exposes a `StateFlow`, and Compose collects it with `collectAsStateWithLifecycle()`. Room commits and UI state changes proceed independently of backend delivery. |
| Trip lifecycle and duplicate actions | Room commits the trip and its lifecycle event in the same transaction. Starts during an active trip and completions without an active trip are no-ops. Completion stops sampling and clears the latest location. The single-trip scope differs as described above. |
| Fake location and permissions | The producer emits immediately, uses deterministic coordinates and an injected clock, and guards a single coroutine job. Location data stays in memory. The app uses no GPS, Maps, Android location APIs, location permissions, or location uploads. The recurring interval differs as described above. |
| Persistence and event identity | The on-disk Room database stores trip IDs, statuses and timestamps, plus event UUIDs, trip IDs, types, creation times, sequence numbers, and sync status. Pending events and IDs survive database reopening. |
| Delivery order and retry | Sync checks simulated online state before sending, orders pending events by trip ID and then sequence, and serializes sync passes. Success marks the event `SENT`. Temporary failure leaves it `PENDING`, records an error, and ends the pass. A retry reads the same stored UUID. Event creation while online, Go online, and Retry all request sync. The fake backend has no response controls in the UI. |

## Verification

The current debug application and test APKs built successfully. Gradle reported the starter JVM test as up to date, and its local JUnit report shows **1 passed**. A fresh instrumentation run on a Motorola Edge 50 Fusion running Android 16 produced **3 passed, 1 failed**.

| Integration test | Current result |
| --- | --- |
| Offline events survive database reopen and send in order with original IDs | Pass |
| Concurrent starts create one trip, one event, and one location stream | **Fail** at `RiderRepositoryTest.kt:112`. The one-trip and one-event assertions passed, then the cadence assertion counted four captures by virtual time 9,999 ms instead of one. |
| Completed trip allows another and preserves older pending events | Pass |
| Temporary failure leaves start pending and blocks completion until retry | Pass |

The older three-test pass described in the README is from a previous revision.

The integration suite uses real Room databases and virtual coroutine time. The persistence test closes and reopens a file-backed database to verify durability. It exercises the restart persistence boundary without killing the Android process. The review inspected the Compose code and manifest. Android Studio reported a successful app run. The current instrumentation suite exercises repository behavior.

## Build and test commands

Use JDK 17 and Android SDK 36. The app targets SDK 36 and supports API 24 and later. The connected test task requires an emulator or phone.

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
./gradlew :app:connectedDebugAndroidTest
```

## Assumptions, shortcuts, and unfinished work

- Rider connectivity, fake locations, and the latest sync error are process-local. Room stores trips and event history, including sent events.
- The fake backend simulates a brief delay and temporarily fails the first delivery of each start event it encounters. A send already in flight may finish after the rider goes offline. The next send checks online state again.
- The existing README records approximately **39 minutes elapsed** for the initial implementation, including setup, downloads, and verification. It does not give a separate duration excluding setup or a total for the subsequent edits.
- The unfinished submission work is to restore the 10-second interval, settle the single-trip requirement, rerun the required tests on that revision, and align the README and source archive with it. The reviewed ZIP contains no build directories, Gradle caches, IDE metadata, or `local.properties` by archive path inspection.

## AI Usage

- **ChatGPT** helped me turn the assignment requirements into an implementation plan.
- **OpenAI Codex in Android Studio** helped me implement the app and write the automated tests and README.
- **Verification** included reviewing the source and manifest against the assignment, building the debug APK, running the integration tests on Android 16, and comparing the submission ZIP with the workspace. The results are documented above.
