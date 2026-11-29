package app.delta.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        VaultCountry::class, Item::class, Attachment::class, Research::class,
        Trip::class, TripEntry::class, CountryInfo::class, ExchangeRate::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class DeltaDatabase : RoomDatabase() {
    abstract fun vault(): VaultDao
    abstract fun trips(): TripDao
    abstract fun info(): InfoDao

    companion object {
        const val NAME = "delta.db"

        fun build(context: Context): DeltaDatabase =
            Room.databaseBuilder(context, DeltaDatabase::class.java, NAME).build()
    }
}
