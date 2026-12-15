package com.example.ridertracking.model

enum class RiderStatus { OFFLINE, ONLINE }
enum class TripStatus { NOT_STARTED, ACTIVE, COMPLETED }
enum class EventType { START_TRIP, COMPLETE_TRIP }
enum class SyncStatus { PENDING, SENT }

data class RiderLocation(
    val latitude: Double,
    val longitude: Double,
    val capturedAt: Long,
)

data class RiderState(
    val riderStatus: RiderStatus = RiderStatus.OFFLINE,
    val tripStatus: TripStatus = TripStatus.NOT_STARTED,
    val location: RiderLocation? = null,
    val pendingCount: Int = 0,
    val syncError: String? = null,
)
