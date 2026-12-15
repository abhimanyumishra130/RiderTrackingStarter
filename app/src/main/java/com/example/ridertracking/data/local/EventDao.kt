package com.example.ridertracking.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface EventDao {
    @Insert
    suspend fun insert(event: EventEntity)

    @Query("SELECT * FROM TripEvents WHERE syncStatus = 'PENDING' ORDER BY tripId, sequence LIMIT 1")
    suspend fun nextPending(): EventEntity?

    @Query("UPDATE TripEvents SET syncStatus = 'SENT' WHERE eventId = :eventId")
    suspend fun markSent(eventId: String)

    @Query("SELECT * FROM TripEvents ORDER BY tripId, sequence")
    suspend fun getEvents(): List<EventEntity>
}
