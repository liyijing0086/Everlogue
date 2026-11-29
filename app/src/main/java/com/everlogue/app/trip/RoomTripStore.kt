package com.everlogue.app.trip

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import everlogue.trip.StoredTrip
import everlogue.trip.TripStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Entity(tableName = "trip_records")
data class TripRecord(
    @PrimaryKey val tripId: String,
    val sceneJson: String,
    val scriptJson: String,
    val startJson: String,
    val eventsJson: String,
) {
    fun stored() = StoredTrip(tripId, sceneJson, scriptJson, startJson, eventsJson)
}

@Dao
interface TripRecordDao {
    @Query("SELECT * FROM trip_records WHERE tripId = :tripId")
    suspend fun get(tripId: String): TripRecord?

    @Query("SELECT * FROM trip_records WHERE tripId = :tripId")
    fun observe(tripId: String): Flow<TripRecord?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(record: TripRecord)
}

@Database(entities = [TripRecord::class], version = 1, exportSchema = false)
abstract class TripDatabase : RoomDatabase() {
    abstract fun trips(): TripRecordDao

    companion object {
        fun open(context: Context): TripDatabase = Room.databaseBuilder(
            context.applicationContext, TripDatabase::class.java, "everlogue-trips.db"
        ).build()
    }
}

class RoomTripStore(private val database: TripDatabase) : TripStore {
    override suspend fun <T> transaction(block: suspend TripStore.() -> T): T =
        database.withTransaction { block(this@RoomTripStore) }

    override suspend fun read(tripId: String): StoredTrip? = database.trips().get(tripId)?.stored()

    override suspend fun write(record: StoredTrip) = database.trips().put(
        TripRecord(record.tripId, record.sceneJson, record.scriptJson, record.startJson, record.eventsJson)
    )

    override fun observe(tripId: String): Flow<StoredTrip?> = database.trips().observe(tripId).map { it?.stored() }
}
