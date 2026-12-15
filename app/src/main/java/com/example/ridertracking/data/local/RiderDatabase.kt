package com.example.ridertracking.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [TripEntity::class, EventEntity::class], version = 1, exportSchema = false)
abstract class RiderDatabase : RoomDatabase() {
    abstract fun tripDao(): TripDao
    abstract fun eventDao(): EventDao
}
