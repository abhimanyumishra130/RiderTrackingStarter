package com.example.ridertracking.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.ridertracking.model.EventType
import com.example.ridertracking.model.SyncStatus

@Entity(
    tableName = "TripEvents",
    foreignKeys = [
        ForeignKey(
            entity = TripEntity::class,
            parentColumns = ["tripId"],
            childColumns = ["tripId"],
        ),
    ],
    indices = [Index(value = ["tripId", "sequence"], unique = true)],
)
data class EventEntity(
    @PrimaryKey val eventId: String,
    val tripId: Int,
    val eventType: EventType,
    val createdAt: Long,
    val sequence: Int,
    val syncStatus: SyncStatus = SyncStatus.PENDING,
)
