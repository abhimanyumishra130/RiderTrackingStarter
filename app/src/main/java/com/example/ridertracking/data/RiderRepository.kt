package com.example.ridertracking.data

import androidx.room.withTransaction
import com.example.ridertracking.data.local.EventDao
import com.example.ridertracking.data.local.EventEntity
import com.example.ridertracking.data.local.RiderDatabase
import com.example.ridertracking.data.local.TripDao
import com.example.ridertracking.data.local.TripEntity
import com.example.ridertracking.model.EventType
import com.example.ridertracking.model.RiderState
import com.example.ridertracking.model.RiderStatus
import com.example.ridertracking.model.TripStatus
import com.example.ridertracking.tracking.EventSyncManager
import com.example.ridertracking.tracking.LocationProducer
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class RiderRepository(
    private val database: RiderDatabase,
    private val trips: TripDao,
    private val events: EventDao,
    private val locationProducer: LocationProducer,
    private val syncManager: EventSyncManager,
    private val scope: CoroutineScope,
    private val now: () -> Long,
) {
    private val actions = Mutex()
    private val riderStatus = MutableStateFlow(RiderStatus.OFFLINE)

    fun observeRiderState(): Flow<RiderState> = combine(
        riderStatus,
        trips.observeTripState(),
        locationProducer.latestLocation,
        syncManager.latestError,
    ) { rider, trip, location, error ->
        RiderState(
            riderStatus = rider,
            tripStatus = trip.status ?: TripStatus.NOT_STARTED,
            location = location,
            pendingCount = trip.pendingCount,
            syncError = error,
        )
    }

    suspend fun goOnline() = actions.withLock {
        val trip = trips.getLatestTrip()
        riderStatus.value = RiderStatus.ONLINE
        if (trip?.status == TripStatus.ACTIVE) locationProducer.start()
        requestSync()
    }

    suspend fun goOffline() = actions.withLock {
        riderStatus.value = RiderStatus.OFFLINE
        locationProducer.stop()
    }

    suspend fun startTrip() = actions.withLock {
        withContext(NonCancellable) {
            val created = database.withTransaction {
                val latestTrip = trips.getLatestTrip()
                if (latestTrip?.status == TripStatus.ACTIVE) return@withTransaction false
                val tripId = (latestTrip?.tripId ?: 0) + 1
                val timestamp = now()
                trips.insert(TripEntity(tripId, TripStatus.ACTIVE, timestamp))
                enqueue(tripId, EventType.START_TRIP, timestamp, sequence = 1)
                true
            }
            if (created && isOnline()) {
                locationProducer.start()
                requestSync()
            }
        }
    }

    suspend fun completeTrip() = actions.withLock {
        withContext(NonCancellable) {
            val completed = database.withTransaction {
                val trip = trips.getLatestTrip() ?: return@withTransaction false
                if (trip.status != TripStatus.ACTIVE) return@withTransaction false
                val timestamp = now()
                trips.update(trip.copy(status = TripStatus.COMPLETED, completedAt = timestamp))
                enqueue(trip.tripId, EventType.COMPLETE_TRIP, timestamp, sequence = 2)
                true
            }
            if (completed) {
                locationProducer.resetTrip()
                requestSync()
            }
        }
    }

    fun retryPendingEvents() = requestSync()

    private suspend fun enqueue(tripId: Int, type: EventType, timestamp: Long, sequence: Int) {
        events.insert(
            EventEntity(
                eventId = UUID.randomUUID().toString(),
                tripId = tripId,
                eventType = type,
                createdAt = timestamp,
                sequence = sequence,
            ),
        )
    }

    private fun isOnline() = riderStatus.value == RiderStatus.ONLINE

    private fun requestSync() {
        if (isOnline()) scope.launch { syncManager.syncPending(::isOnline) }
    }
}
