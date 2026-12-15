package com.example.ridertracking.data

import com.example.ridertracking.data.local.EventEntity
import com.example.ridertracking.model.EventType
import java.io.IOException
import kotlinx.coroutines.delay

class FakeBackend(private val deliver: (suspend (EventEntity) -> Unit)? = null) {
    private var failedStartId: String? = null

    suspend fun send(event: EventEntity) {
        if (deliver != null) {
            deliver.invoke(event)
            return
        }
        delay(300)
        if (event.eventType == EventType.START_TRIP && failedStartId != event.eventId) {
            failedStartId = event.eventId
            throw IOException("Temporary backend failure. Try again.")
        }
    }
}
