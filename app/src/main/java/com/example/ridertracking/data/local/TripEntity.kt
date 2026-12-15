package com.example.ridertracking.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.ridertracking.model.TripStatus

@Entity(tableName = "Trips")
data class TripEntity(
    @PrimaryKey val tripId: Int,
    val status: TripStatus,
    val startedAt: Long,
    val completedAt: Long? = null,
)
