package com.example.ridertracking.di

import android.content.Context
import androidx.room.Room
import com.example.ridertracking.data.FakeBackend
import com.example.ridertracking.data.RiderRepository
import com.example.ridertracking.data.local.EventDao
import com.example.ridertracking.data.local.RiderDatabase
import com.example.ridertracking.data.local.TripDao
import com.example.ridertracking.tracking.EventSyncManager
import com.example.ridertracking.tracking.LocationProducer
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): RiderDatabase =
        Room.databaseBuilder(context, RiderDatabase::class.java, "rider_tracking.db").build()

    @Provides
    fun trips(database: RiderDatabase): TripDao = database.tripDao()

    @Provides
    fun events(database: RiderDatabase): EventDao = database.eventDao()

    @Provides
    @Singleton
    fun applicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Provides
    fun clock(): () -> Long = System::currentTimeMillis

    @Provides
    fun backend(): FakeBackend = FakeBackend()

    @Provides
    fun locationProducer(scope: CoroutineScope, now: () -> Long): LocationProducer =
        LocationProducer(scope, now)

    @Provides
    fun syncManager(events: EventDao, backend: FakeBackend): EventSyncManager =
        EventSyncManager(events, backend)

    @Provides
    @Singleton
    fun repository(
        database: RiderDatabase,
        trips: TripDao,
        events: EventDao,
        locationProducer: LocationProducer,
        syncManager: EventSyncManager,
        scope: CoroutineScope,
        now: () -> Long,
    ): RiderRepository = RiderRepository(database, trips, events, locationProducer, syncManager, scope, now)
}
