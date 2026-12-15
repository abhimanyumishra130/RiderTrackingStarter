package com.example.ridertracking

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.example.ridertracking.data.FakeBackend
import com.example.ridertracking.data.RiderRepository
import com.example.ridertracking.data.local.EventEntity
import com.example.ridertracking.data.local.RiderDatabase
import com.example.ridertracking.model.EventType.COMPLETE_TRIP
import com.example.ridertracking.model.EventType.START_TRIP
import com.example.ridertracking.model.RiderState
import com.example.ridertracking.model.RiderStatus.OFFLINE
import com.example.ridertracking.model.SyncStatus.PENDING
import com.example.ridertracking.model.SyncStatus.SENT
import com.example.ridertracking.model.TripStatus.ACTIVE
import com.example.ridertracking.model.TripStatus.COMPLETED
import com.example.ridertracking.tracking.EventSyncManager
import com.example.ridertracking.tracking.LocationProducer
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RiderRepositoryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun offlineEventsSurviveDatabaseReopenAndSendInOrderWithOriginalIds() = runTest {
        val name = "rider-test-${UUID.randomUUID()}.db"
        val delivered = mutableListOf<EventEntity>()
        val backend = FakeBackend { delivered += it }
        try {
            val pending = Room.databaseBuilder(context, RiderDatabase::class.java, name)
                .build().withDatabase { database ->
                    val repository = repository(database, backend)
                    assertEquals(RiderState(), repository.observeRiderState().first())
                    repository.startTrip()
                    repository.completeTrip()
                    repository.completeTrip()
                    val state = repository.observeRiderState().first()
                    assertEquals(OFFLINE, state.riderStatus)
                    assertEquals(COMPLETED, state.tripStatus)
                    assertEquals(2, state.pendingCount)
                    assertNull(state.location)
                    assertTrue(delivered.isEmpty())

                    database.eventDao().getEvents().also { events ->
                        assertEquals(listOf(START_TRIP, COMPLETE_TRIP), events.map { it.eventType })
                        assertEquals(listOf(PENDING, PENDING), events.map { it.syncStatus })
                        assertNotEquals(events[0].eventId, events[1].eventId)
                    }
                }

            Room.databaseBuilder(context, RiderDatabase::class.java, name).build().withDatabase { database ->
                assertEquals(pending, database.eventDao().getEvents())
                val repository = repository(database, backend)
                repository.goOnline()
                repository.observeRiderState().first { it.pendingCount == 0 }
                assertEquals(pending, delivered)
                assertEquals(
                    pending.map { it.copy(syncStatus = SENT) },
                    database.eventDao().getEvents(),
                )
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test
    fun concurrentStartsCreateOneTripOneEventAndOneLocationStream() = runTest {
        val locationScheduler = TestCoroutineScheduler()
        val locationScope = CoroutineScope(StandardTestDispatcher(locationScheduler))
        try {
            Room.inMemoryDatabaseBuilder(context, RiderDatabase::class.java).build().withDatabase { database ->
                var captures = 0
                val locations = LocationProducer(locationScope) {
                    captures++
                    locationScheduler.currentTime
                }
                val repository = repository(database, FakeBackend {}, locations)

                repository.goOnline()
                List(5) { async { repository.startTrip() } }.awaitAll()

                database.query("SELECT COUNT(*) FROM Trips", null).use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals(1, cursor.getInt(0))
                }
                val event = database.eventDao().getEvents().single()
                assertEquals(START_TRIP, event.eventType)
                assertEquals(event.tripId, database.tripDao().getLatestTrip()?.tripId)
                val first = checkNotNull(locations.latestLocation.value)
                assertEquals(1, captures)
                assertEquals(0L, first.capturedAt)

                locationScheduler.advanceTimeBy(9_999)
                locationScheduler.runCurrent()
                assertEquals(1, captures)
                locationScheduler.advanceTimeBy(1)
                locationScheduler.runCurrent()
                assertEquals(2, captures)
                assertEquals(10_000L, locations.latestLocation.value?.capturedAt)
                assertNotEquals(first.latitude, locations.latestLocation.value?.latitude)

                repository.goOffline()
                locationScheduler.advanceTimeBy(20_000)
                locationScheduler.runCurrent()
                assertEquals(2, captures)
                repository.goOnline()
                assertEquals(3, captures)
                assertEquals(30_000L, locations.latestLocation.value?.capturedAt)

                repository.completeTrip()
                assertNull(locations.latestLocation.value)
                locationScheduler.advanceTimeBy(20_000)
                locationScheduler.runCurrent()
                assertEquals(3, captures)
                repository.observeRiderState().first { it.pendingCount == 0 }
            }
        } finally {
            locationScope.cancel()
        }
    }

    @Test
    fun temporaryFailureLeavesStartPendingAndBlocksCompletionUntilRetry() = runTest {
        Room.inMemoryDatabaseBuilder(context, RiderDatabase::class.java).build().withDatabase { database ->
            val repository = repository(database, FakeBackend())
            repository.startTrip()
            repository.completeTrip()
            val pending = database.eventDao().getEvents()

            repository.goOnline()
            val failed = repository.observeRiderState().first { it.syncError != null }
            assertEquals(2, failed.pendingCount)
            assertEquals(pending, database.eventDao().getEvents())

            repository.retryPendingEvents()
            repository.observeRiderState().first { it.pendingCount == 0 && it.syncError == null }
            assertEquals(
                pending.map { it.copy(syncStatus = SENT) },
                database.eventDao().getEvents(),
            )
        }
    }

    @Test
    fun completedTripAllowsAnotherAndPreservesOlderPendingEvents() = runTest {
        Room.inMemoryDatabaseBuilder(context, RiderDatabase::class.java).build().withDatabase { database ->
            val delivered = mutableListOf<EventEntity>()
            val repository = repository(database, FakeBackend { delivered += it })

            repository.startTrip()
            repository.completeTrip()
            val firstTrip = checkNotNull(database.tripDao().getLatestTrip())
            val firstEvents = database.eventDao().getEvents()

            repository.startTrip()
            repository.startTrip()
            val secondTrip = checkNotNull(database.tripDao().getLatestTrip())
            assertNotEquals(firstTrip.tripId, secondTrip.tripId)
            assertEquals(ACTIVE, repository.observeRiderState().first().tripStatus)
            repository.completeTrip()
            repository.completeTrip()

            val pending = database.eventDao().getEvents()
            assertEquals(4, pending.size)
            assertEquals(firstEvents, pending.take(2))
            assertEquals(listOf(firstTrip.tripId, firstTrip.tripId, secondTrip.tripId, secondTrip.tripId), pending.map { it.tripId })
            assertEquals(listOf(START_TRIP, COMPLETE_TRIP, START_TRIP, COMPLETE_TRIP), pending.map { it.eventType })
            assertTrue(pending.all { it.syncStatus == PENDING })

            repository.goOnline()
            repository.observeRiderState().first { it.pendingCount == 0 }
            assertEquals(pending, delivered)
            assertTrue(database.eventDao().getEvents().all { it.syncStatus == SENT })
        }
    }

    private inline fun <T> RiderDatabase.withDatabase(block: (RiderDatabase) -> T): T {
        try {
            return block(this)
        } finally {
            close()
        }
    }

    private fun TestScope.repository(
        database: RiderDatabase,
        backend: FakeBackend,
        locations: LocationProducer = LocationProducer(backgroundScope) { testScheduler.currentTime },
    ): RiderRepository {
        val events = database.eventDao()
        return RiderRepository(
            database,
            database.tripDao(),
            events,
            locations,
            EventSyncManager(events, backend),
            backgroundScope,
        ) { testScheduler.currentTime }
    }
}
