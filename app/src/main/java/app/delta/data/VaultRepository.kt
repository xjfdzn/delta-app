package app.delta.data

import app.delta.data.db.CountryStatus
import app.delta.data.db.DeltaDatabase
import app.delta.data.db.Item
import app.delta.data.db.ItemStatus
import app.delta.data.db.Research
import app.delta.data.db.Trip
import app.delta.data.db.TripEntry
import app.delta.data.db.VaultCountry
import androidx.room.withTransaction

/** Regras do cofre que envolvem mais de uma tabela. */
class VaultRepository(private val db: DeltaDatabase) {
    val vault = db.vault()
    val trips = db.trips()

    /** Garante que o país existe no cofre (cria como Sonho). */
    suspend fun ensureCountry(cca2: String) {
        if (vault.countryNow(cca2) == null) vault.upsertCountry(VaultCountry(cca2))
    }

    suspend fun saveItem(item: Item) {
        ensureCountry(item.cca2)
        vault.upsertItem(item.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun softDeleteItem(id: String) {
        val it = vault.itemNow(id) ?: return
        vault.upsertItem(it.copy(deletedAt = System.currentTimeMillis()))
    }

    suspend fun restoreItem(id: String) {
        val it = vault.itemNow(id) ?: return
        vault.upsertItem(it.copy(deletedAt = null))
    }

    suspend fun markVisited(id: String, date: String, rating: Int?, comment: String) {
        val it = vault.itemNow(id) ?: return
        vault.upsertItem(
            it.copy(
                status = ItemStatus.VISITADO.key, visitedAt = date, rating = rating,
                comment = comment, updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun saveResearch(r: Research) {
        if (r.cca2.isNotBlank()) ensureCountry(r.cca2)
        vault.upsertResearch(r.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteResearch(id: String) {
        val r = vault.researchNow(id) ?: return
        vault.upsertResearch(r.copy(deletedAt = System.currentTimeMillis()))
    }

    suspend fun saveTrip(t: Trip) {
        db.withTransaction {
            t.countries.split(",").filter { it.isNotBlank() }.forEach { cca2 ->
                // O país entra no guia "Países"; só vira "Viagem marcada" quando a viagem está marcada.
                val c = vault.countryNow(cca2) ?: VaultCountry(cca2)
                val newStatus = when {
                    c.status == CountryStatus.VISITADO.key -> c.status
                    t.stage == app.delta.data.db.TripStage.MARCADA.key -> CountryStatus.MARCADA.key
                    else -> c.status
                }
                vault.upsertCountry(c.copy(status = newStatus, updatedAt = System.currentTimeMillis()))
            }
            trips.upsertTrip(t.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun deleteTrip(id: String) {
        db.withTransaction {
            trips.deleteEntriesOfTrip(id)
            trips.deleteTrip(id)
        }
    }

    /** Coloca um item num dia do roteiro e marca como Agendado. */
    suspend fun addToTrip(tripId: String, itemId: String, day: Int) {
        db.withTransaction {
            val existing = trips.entriesNow(tripId)
            val pos = existing.filter { it.day == day }.maxOfOrNull { it.position }?.plus(1) ?: 0
            trips.upsertEntry(TripEntry(newId(), tripId, itemId, day, pos))
            vault.itemNow(itemId)?.let {
                if (it.status != ItemStatus.VISITADO.key) {
                    vault.upsertItem(it.copy(status = ItemStatus.AGENDADO.key, updatedAt = System.currentTimeMillis()))
                }
            }
        }
    }

    suspend fun removeEntry(entry: TripEntry) {
        db.withTransaction {
            trips.deleteEntry(entry.id)
            val stillScheduled = trips.entriesOfItem(entry.itemId).any { it.id != entry.id }
            if (!stillScheduled) {
                vault.itemNow(entry.itemId)?.let {
                    if (it.status == ItemStatus.AGENDADO.key) vault.upsertItem(it.copy(status = ItemStatus.QUERO.key))
                }
            }
        }
    }

    /** Move uma entrada para cima (-1) ou para baixo (+1) dentro do dia. */
    suspend fun moveEntry(tripId: String, entry: TripEntry, delta: Int) {
        val sameDay = trips.entriesNow(tripId).filter { it.day == entry.day }.sortedBy { it.position }.toMutableList()
        val i = sameDay.indexOfFirst { it.id == entry.id }
        val j = i + delta
        if (i < 0 || j !in sameDay.indices) return
        val a = sameDay[i]
        sameDay[i] = sameDay[j]
        sameDay[j] = a
        trips.upsertEntries(sameDay.mapIndexed { idx, e -> e.copy(position = idx) })
    }

    suspend fun moveEntryToDay(tripId: String, entry: TripEntry, day: Int) {
        val pos = trips.entriesNow(tripId).filter { it.day == day }.maxOfOrNull { it.position }?.plus(1) ?: 0
        trips.upsertEntry(entry.copy(day = day, position = pos))
    }

    suspend fun purgeTrash(olderThanDays: Int = 30) {
        val before = System.currentTimeMillis() - olderThanDays * 24L * 60 * 60 * 1000
        vault.purgeItems(before)
        vault.purgeResearch(before)
    }
}
