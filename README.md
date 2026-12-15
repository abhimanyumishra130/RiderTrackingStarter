# Offline Rider Tracking

A single-module Android app for one delivery trip. Open the project in Android Studio with JDK 17 and Android SDK 36, then run the `app` configuration. The app supports Android 7.0 (API 24) and later.

## Architecture and state

- `ui` contains the Material 3 Compose screen and Hilt ViewModel. The ViewModel exposes a `StateFlow<RiderState>`, and Compose collects it with `collectAsStateWithLifecycle()`.
- `data` contains the repository, fake backend, and Room DAOs. The repository owns trip actions and combines Room's trip status and pending count with the in-memory rider status, latest location, and sync error.
- `tracking` contains the location producer and ordered event synchronization. `di` provides the application-scoped repository and coroutine scope through Hilt.

On a fresh install, the rider is offline, the trip is unstarted, the location is empty, and the pending count is zero. The UI observes local commits independently of backend delivery. Online status is simulated and defaults to offline whenever the process restarts.

## Persistence

Room stores `Trips` and `TripEvents` in `rider_tracking.db`. A fixed trip ID represents the single supported trip. Room commits each trip change and its event together. Repeated start and complete actions are no-ops once their transition has been applied. Each event gets a UUID at creation, and the database retains it across app restarts and delivery attempts.

## Synchronization

Creating an event online, going online, or pressing Retry requests a sync pass. A mutex serializes passes. The manager fetches the oldest pending event by sequence, checks online status immediately before sending, and marks it `SENT` after acknowledgment. A send failure leaves the event pending, shows the error, and ends the pass before the next event. Retry sends the stored event with its original UUID. An in-flight send can finish after going offline, and the manager checks connectivity again before sending the next event.

The fake backend adds a brief delay and fails the first start-event attempt per process so the retry path is visible. Backend state is in memory. The app uses no network connectivity checks or background scheduler.

## Fake location

The location producer emits deterministic coordinates immediately when the rider is online with an active trip, then once every 10 seconds. A single cancellable job drives subsequent samples, and injected time supplies capture timestamps. Going offline or completing the trip stops new samples and leaves the last value visible for the current process. Locations never enter the database or event queue. The app requests no location permissions.

## Build and test

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
# With an Android emulator or device connected
./gradlew :app:connectedDebugAndroidTest
```

The integration tests use real Room databases and `kotlinx-coroutines-test` virtual time. They verify offline persistence and original IDs after reopening Room, ordered delivery, concurrent start idempotency, location timing and stop/resume behavior, and failure followed by retry.

## Assumptions and shortcuts

- Completing the only trip ends the exercise. Clear app storage to start over.
- The app uses the common `RiderState` directly as its UI state.
- Live location and sync errors last for the current process. The database retains trips and events, including sent rows.
- The Compose screen uses the starter primary colors and standard Material 3 controls.

## Verification and unfinished work

The debug APK built successfully. The starter JVM test passed, and all three Room integration tests passed on a Motorola Edge 50 Fusion running Android 16. The exercise implementation is complete. Verification covered compilation, persistence, trip actions, synchronization, and fake-location timing.

## Actual time spent

Approximately 39 minutes of elapsed time, including starter inspection, toolchain setup, dependency downloads, and verification.

## AI Usage

OpenAI Codex in Android Studio inspected the starter and assignment, implemented the app, wrote the tests and README, and reviewed the generated code against the requirements. The code was checked with a Gradle debug build, the starter JVM test, and three on-device integration tests.
