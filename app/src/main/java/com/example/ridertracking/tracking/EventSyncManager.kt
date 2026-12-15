package com.example.ridertracking.tracking

import com.example.ridertracking.data.FakeBackend
import com.example.ridertracking.data.local.EventDao
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class EventSyncManager(
    private val events: EventDao,
    private val backend: FakeBackend,
) {
    private val mutex = Mutex()
    private val error = MutableStateFlow<String?>(null)
    val latestError = error.asStateFlow()

    suspend fun syncPending(isOnline: () -> Boolean) = mutex.withLock {
        while (isOnline()) {
            val event = events.nextPending() ?: break
            if (!isOnline()) break
            try {
                backend.send(event)
                events.markSent(event.eventId)
                error.value = null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                error.value = "${event.eventType}: ${failure.message ?: "Sync failed"}"
                break
            }
        }
    }
}
