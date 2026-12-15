package com.example.ridertracking.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.example.ridertracking.model.TripStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface TripDao {
    @Query("SELECT * FROM Trips ORDER BY tripId DESC LIMIT 1")
    suspend fun getLatestTrip(): TripEntity?

    @Insert
    suspend fun insert(trip: TripEntity)

    @Update
    suspend fun update(trip: TripEntity)

    @Query(
        """
        SELECT (SELECT status FROM Trips ORDER BY tripId DESC LIMIT 1) AS status,
               (SELECT COUNT(*) FROM TripEvents WHERE syncStatus = 'PENDING') AS pendingCount
        """,
    )
    fun observeTripState(): Flow<StoredTripState>
}

data class StoredTripState(val status: TripStatus?, val pendingCount: Int)
