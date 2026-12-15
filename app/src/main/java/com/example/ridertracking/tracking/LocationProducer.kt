package com.example.ridertracking.tracking

import com.example.ridertracking.model.RiderLocation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class LocationProducer(
    private val scope: CoroutineScope,
    private val now: () -> Long,
) {
    private val lock = Any()
    private val location = MutableStateFlow<RiderLocation?>(null)
    val latestLocation = location.asStateFlow()

    private var job: Job? = null
    private var nextSample = 0

    fun start() = synchronized(lock) {
        if (job?.isActive == true) return@synchronized
        emitLocation()
        job = scope.launch {
            while (true) {
                delay(30_00)
                synchronized(lock) {
                    ensureActive()
                    emitLocation()
                }
            }
        }
    }

    fun stop() = synchronized(lock) {
        job?.cancel()
        job = null
    }

    fun resetTrip() = synchronized(lock) {
        stop()
        nextSample = 0
        location.value = null
    }

    private fun emitLocation() {
        val offset = (nextSample++ % 100) * 0.0001
        location.value = RiderLocation(12.9716 + offset, 77.5946 + offset, now())
    }
}
