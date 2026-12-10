package app.delta.data.db


import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** País adicionado ao cofre. Os dados de referência ficam em assets/countries.json. */
@Entity(tableName = "vault_country")
data class VaultCountry(
    @PrimaryKey val cca2: String,
    val status: String = CountryStatus.SONHO.key,
    val notes: String = "",
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

/** Um lugar, trilha, evento etc. guardado no cofre de um país. */
@Entity(tableName = "item", indices = [Index("cca2")])
data class Item(
    @PrimaryKey val id: String,
    val cca2: String,
    val category: String = Category.INBOX.key,
    val name: String,
    val description: String = "",
    val city: String = "",
    val lat: Double? = null,
    val lng: Double? = null,
    val address: String = "",
    val status: String = ItemStatus.QUERO.key,
    val priority: Int = 0,
    val price: Double? = null,
    val priceCurrency: String? = null,
    val durationMin: Int? = null,
    val hours: String = "",
    val needsBooking: Boolean = false,
    val startDate: String? = null,
    val endDate: String? = null,
    val recurringYearly: Boolean = false,
    val extras: String = "{}",
    val links: String = "",
    val sourceUrl: String? = null,
    val tags: String = "",
    val visitedAt: String? = null,
    val rating: Int? = null,
    val comment: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deletedAt: Long? = null,
)

/** Foto ou arquivo GPX ligado a um item. O arquivo fica na pasta interna do app. */
@Entity(tableName = "attachment", indices = [Index("itemId")])
data class Attachment(
    @PrimaryKey val id: String,
    val itemId: String,
    val kind: String,
    val path: String,
    val caption: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

/** Uma pesquisa colada (modo IA do Google, sites etc.) guardada no país. */
@Entity(tableName = "research", indices = [Index("cca2")])
data class Research(
    @PrimaryKey val id: String,
    /** País a que a anotação se refere, ou vazio. */
    val cca2: String,
    /** Viagem dona da anotação; nulo nas anotações antigas, feitas por país. */
    val tripId: String? = null,
    val title: String,
    val topic: String = "Dicas",
    val body: String = "",
    val note: String = "",
    val sourceUrl: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deletedAt: Long? = null,
)

@Entity(tableName = "trip")
data class Trip(
    @PrimaryKey val id: String,
    val name: String,
    /** Data de ida (yyyy-MM-dd) ou vazio quando a viagem ainda é só uma ideia. */
    val startDate: String,
    val endDate: String,
    /** Países na ordem da rota, separados por vírgula. */
    val countries: String,
    val checklist: String = "[]",
    val notes: String = "",
    val type: String = TripType.UNICO.key,
    val stage: String = TripStage.PLANEJANDO.key,
    /** Dias em cada país, JSON {"IT":5,"FR":4}. */
    val countryDays: String = "{}",
    val budget: Double? = null,
    val companions: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "trip_entry", indices = [Index("tripId"), Index("itemId")])
data class TripEntry(
    @PrimaryKey val id: String,
    val tripId: String,
    val itemId: String,
    val day: Int,
    val position: Int,
    val time: String = "",
    val note: String = "",
)

/** Dado da ficha do país vindo da internet (ou corrigido por você, quando manual = true). */
@Entity(tableName = "country_info", primaryKeys = ["cca2", "key"])
data class CountryInfo(
    val cca2: String,
    val key: String,
    val value: String,
    val source: String,
    val updatedAt: Long = System.currentTimeMillis(),
    val manual: Boolean = false,
)

/** Quantas unidades da moeda valem 1 real. */
@Entity(tableName = "exchange_rate")
data class ExchangeRate(
    @PrimaryKey val currency: String,
    val perBrl: Double,
    val updatedAt: Long = System.currentTimeMillis(),
)
