package app.delta.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

data class CountryCount(val cca2: String, val n: Int)

@Dao
interface VaultDao {
    @Query("SELECT * FROM vault_country ORDER BY pinned DESC, updatedAt DESC")
    fun countries(): Flow<List<VaultCountry>>

    @Query("SELECT * FROM vault_country")
    suspend fun countriesNow(): List<VaultCountry>

    @Query("SELECT * FROM vault_country WHERE cca2 = :cca2")
    fun country(cca2: String): Flow<VaultCountry?>

    @Query("SELECT * FROM vault_country WHERE cca2 = :cca2")
    suspend fun countryNow(cca2: String): VaultCountry?

    @Upsert
    suspend fun upsertCountry(c: VaultCountry)

    @Query("DELETE FROM vault_country WHERE cca2 = :cca2")
    suspend fun deleteCountry(cca2: String)

    @Query("SELECT cca2, COUNT(*) AS n FROM item WHERE deletedAt IS NULL GROUP BY cca2")
    fun itemCounts(): Flow<List<CountryCount>>

    @Query("SELECT cca2, COUNT(*) AS n FROM research WHERE deletedAt IS NULL GROUP BY cca2")
    fun researchCounts(): Flow<List<CountryCount>>

    // Itens
    @Query("SELECT * FROM item WHERE cca2 = :cca2 AND deletedAt IS NULL ORDER BY priority DESC, name")
    fun items(cca2: String): Flow<List<Item>>

    @Query("SELECT * FROM item WHERE deletedAt IS NULL")
    fun allItems(): Flow<List<Item>>

    @Query("SELECT * FROM item WHERE deletedAt IS NULL")
    suspend fun allItemsNow(): List<Item>

    @Query("SELECT * FROM item WHERE id = :id")
    fun item(id: String): Flow<Item?>

    @Query("SELECT * FROM item WHERE id = :id")
    suspend fun itemNow(id: String): Item?

    @Upsert
    suspend fun upsertItem(item: Item)

    @Upsert
    suspend fun upsertItems(items: List<Item>)

    @Query("SELECT * FROM item WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun trash(): Flow<List<Item>>

    @Query("DELETE FROM item WHERE deletedAt IS NOT NULL AND deletedAt < :before")
    suspend fun purgeItems(before: Long)

    @Query("SELECT sourceUrl FROM item WHERE sourceUrl IS NOT NULL")
    suspend fun sourceUrls(): List<String>

    // Anexos
    @Query("SELECT * FROM attachment WHERE itemId = :itemId ORDER BY createdAt")
    fun attachments(itemId: String): Flow<List<Attachment>>

    @Query("SELECT * FROM attachment")
    suspend fun allAttachmentsNow(): List<Attachment>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttachment(a: Attachment)

    @Delete
    suspend fun deleteAttachment(a: Attachment)

    // Pesquisas
    @Query("SELECT * FROM research WHERE cca2 = :cca2 AND deletedAt IS NULL ORDER BY updatedAt DESC")
    fun research(cca2: String): Flow<List<Research>>

    @Query("SELECT * FROM research WHERE deletedAt IS NULL")
    fun allResearch(): Flow<List<Research>>

    @Query("SELECT * FROM research WHERE deletedAt IS NULL AND (tripId = :tripId OR (tripId IS NULL AND cca2 IN (:codes))) ORDER BY updatedAt DESC")
    fun tripResearch(tripId: String, codes: List<String>): Flow<List<Research>>

    @Query("SELECT * FROM research WHERE id = :id")
    suspend fun researchNow(id: String): Research?

    @Upsert
    suspend fun upsertResearch(r: Research)

    @Query("DELETE FROM research WHERE deletedAt IS NOT NULL AND deletedAt < :before")
    suspend fun purgeResearch(before: Long)
}

@Dao
interface TripDao {
    @Query("SELECT * FROM trip ORDER BY CASE WHEN startDate = '' THEN 1 ELSE 0 END, startDate")
    fun trips(): Flow<List<Trip>>

    @Query("SELECT * FROM trip ORDER BY startDate")
    suspend fun tripsNow(): List<Trip>

    @Query("SELECT * FROM trip WHERE id = :id")
    fun trip(id: String): Flow<Trip?>

    @Query("SELECT * FROM trip WHERE id = :id")
    suspend fun tripNow(id: String): Trip?

    @Upsert
    suspend fun upsertTrip(t: Trip)

    @Query("DELETE FROM trip WHERE id = :id")
    suspend fun deleteTrip(id: String)

    @Query("DELETE FROM trip_entry WHERE tripId = :tripId")
    suspend fun deleteEntriesOfTrip(tripId: String)

    @Query("SELECT * FROM trip_entry WHERE tripId = :tripId ORDER BY day, position")
    fun entries(tripId: String): Flow<List<TripEntry>>

    @Query("SELECT * FROM trip_entry WHERE tripId = :tripId ORDER BY day, position")
    suspend fun entriesNow(tripId: String): List<TripEntry>

    @Query("SELECT * FROM trip_entry")
    fun allEntries(): Flow<List<TripEntry>>

    @Query("SELECT * FROM trip_entry WHERE itemId = :itemId")
    suspend fun entriesOfItem(itemId: String): List<TripEntry>

    @Upsert
    suspend fun upsertEntry(e: TripEntry)

    @Upsert
    suspend fun upsertEntries(e: List<TripEntry>)

    @Query("DELETE FROM trip_entry WHERE id = :id")
    suspend fun deleteEntry(id: String)
}

@Dao
interface InfoDao {
    @Query("SELECT * FROM country_info WHERE cca2 = :cca2")
    fun info(cca2: String): Flow<List<CountryInfo>>

    @Query("SELECT * FROM country_info WHERE cca2 = :cca2 AND `key` = :key")
    suspend fun infoNow(cca2: String, key: String): CountryInfo?

    @Query("SELECT * FROM country_info WHERE `key` = :key")
    suspend fun infoByKey(key: String): List<CountryInfo>

    @Upsert
    suspend fun upsertInfo(i: CountryInfo)

    @Upsert
    suspend fun upsertInfos(i: List<CountryInfo>)

    @Query("DELETE FROM country_info WHERE manual = 0")
    suspend fun clearCache()

    @Query("SELECT * FROM exchange_rate")
    fun rates(): Flow<List<ExchangeRate>>

    @Query("SELECT * FROM exchange_rate")
    suspend fun ratesNow(): List<ExchangeRate>

    @Upsert
    suspend fun upsertRates(r: List<ExchangeRate>)
}
