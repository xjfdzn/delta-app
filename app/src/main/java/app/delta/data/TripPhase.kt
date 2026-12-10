package app.delta.data

import app.delta.data.db.Trip
import app.delta.data.db.TripStage
import org.json.JSONObject

/** Em que momento a viagem está, combinando a fase escolhida com as datas. */
enum class TripPhase(val label: String, val order: Int) {
    EM_VIAGEM("Em viagem", 0),
    MARCADA("Marcadas", 1),
    PLANEJANDO("Planejando", 2),
    IDEIA("Ideias", 3),
    CONCLUIDA("Concluídas", 4),
}

fun Trip.hasDates(): Boolean = Dates.parse(startDate) != null

fun Trip.phase(): TripPhase {
    val today = Dates.today()
    val a = Dates.parse(startDate)
    val b = Dates.parse(endDate) ?: a
    if (a != null && b != null) {
        if (today.isAfter(b)) return TripPhase.CONCLUIDA
        if (!today.isBefore(a)) return TripPhase.EM_VIAGEM
    }
    return when (TripStage.of(stage)) {
        TripStage.IDEIA -> TripPhase.IDEIA
        TripStage.MARCADA -> TripPhase.MARCADA
        TripStage.PLANEJANDO -> TripPhase.PLANEJANDO
    }
}

fun Trip.countryCodes(): List<String> = countries.split(",").map { it.trim() }.filter { it.isNotBlank() }

fun Trip.daysPerCountry(): Map<String, Int> = try {
    val o = JSONObject(countryDays)
    o.keys().asSequence().associateWith { o.optInt(it) }.filterValues { it > 0 }
} catch (_: Exception) {
    emptyMap()
}

fun daysJson(map: Map<String, Int>): String = JSONObject(map.filterValues { it > 0 }).toString()

/** Texto curto de datas: "12 mar a 20 mar 2027" ou "Sem data". */
fun Trip.whenLabel(): String = if (hasDates()) Dates.range(startDate, endDate) else "Sem data"
