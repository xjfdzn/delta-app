package app.delta.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        VaultCountry::class, Item::class, Attachment::class, Research::class,
        Trip::class, TripEntry::class, CountryInfo::class, ExchangeRate::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class DeltaDatabase : RoomDatabase() {
    abstract fun vault(): VaultDao
    abstract fun trips(): TripDao
    abstract fun info(): InfoDao

    companion object {
        const val NAME = "delta.db"

        /** v2: a viagem vira o centro do app (tipo, fase, dias por país) e anotações por viagem. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE trip ADD COLUMN type TEXT NOT NULL DEFAULT 'unico'")
                db.execSQL("ALTER TABLE trip ADD COLUMN stage TEXT NOT NULL DEFAULT 'planejando'")
                db.execSQL("ALTER TABLE trip ADD COLUMN countryDays TEXT NOT NULL DEFAULT '{}'")
                db.execSQL("ALTER TABLE trip ADD COLUMN budget REAL")
                db.execSQL("ALTER TABLE trip ADD COLUMN companions TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE research ADD COLUMN tripId TEXT")
                // Viagens antigas com mais de um país viram "Vários países".
                db.execSQL("UPDATE trip SET type = 'multiplos' WHERE countries LIKE '%,%'")
            }
        }

        fun build(context: Context): DeltaDatabase =
            Room.databaseBuilder(context, DeltaDatabase::class.java, NAME)
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
