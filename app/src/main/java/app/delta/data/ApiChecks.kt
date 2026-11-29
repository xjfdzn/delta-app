package app.delta.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Uma fonte de dados externa e como extrair um valor de exemplo da resposta. */
data class ApiCheck(
    val name: String,
    val purpose: String,
    val url: String,
    val extract: (String) -> String,
)

sealed interface CheckResult {
    data object Idle : CheckResult
    data object Running : CheckResult
    data class Ok(val millis: Long, val sample: String) : CheckResult
    data class Failed(val millis: Long, val reason: String) : CheckResult
}

private const val USER_AGENT = "DeltaApp/0.1 (app pessoal de planejamento de viagens)"

private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

/** Todas as APIs gratuitas previstas no estudo, testadas com a Itália como exemplo. */
val apiChecks: List<ApiCheck> = listOf(
    ApiCheck(
        "REST Countries", "Capital, moeda, idiomas",
        "https://restcountries.com/v3.1/alpha/IT?fields=name,capital,currencies",
    ) { body ->
        val o = if (body.trimStart().startsWith("[")) JSONArray(body).getJSONObject(0) else JSONObject(body)
        "Capital: " + o.getJSONArray("capital").getString(0)
    },
    ApiCheck(
        "ExchangeRate-API (aberta)", "Cotação diária",
        "https://open.er-api.com/v6/latest/EUR",
    ) { body -> "€1 = R$ " + "%.2f".format(JSONObject(body).getJSONObject("rates").getDouble("BRL")) },
    ApiCheck(
        "Frankfurter", "Cotação (reserva)",
        "https://api.frankfurter.app/latest?from=EUR&to=BRL",
    ) { body -> "€1 = R$ " + "%.2f".format(JSONObject(body).getJSONObject("rates").getDouble("BRL")) },
    ApiCheck(
        "Passport Index dataset", "Visto para passaporte brasileiro",
        "https://raw.githubusercontent.com/ilyankou/passport-index-dataset/master/passport-index-tidy-iso2.csv",
    ) { body ->
        val line = body.lineSequence().firstOrNull { it.startsWith("BR,IT,") }
            ?: error("linha BR→IT não encontrada")
        "BR → IT: " + line.substringAfter("BR,IT,")
    },
    ApiCheck(
        "Open-Meteo", "Previsão e clima",
        "https://api.open-meteo.com/v1/forecast?latitude=45.46&longitude=9.19&current=temperature_2m",
    ) { body -> "Milão agora: " + JSONObject(body).getJSONObject("current").getDouble("temperature_2m") + " °C" },
    ApiCheck(
        "Nager.Date", "Feriados nacionais",
        "https://date.nager.at/api/v3/PublicHolidays/2027/IT",
    ) { body -> JSONArray(body).length().toString() + " feriados na Itália em 2027" },
    ApiCheck(
        "Wikipédia", "Resumo do país",
        "https://pt.wikipedia.org/api/rest_v1/page/summary/" + enc("Itália"),
    ) { body -> JSONObject(body).getString("extract").take(80) + "…" },
    ApiCheck(
        "Wikivoyage", "Guia de viagem",
        "https://en.wikivoyage.org/api/rest_v1/page/summary/Italy",
    ) { body -> JSONObject(body).getString("extract").take(80) + "…" },
    ApiCheck(
        "Wikidata", "Tomada e número de emergência",
        "https://query.wikidata.org/sparql?format=json&query=" + enc(
            "SELECT ?plugLabel WHERE { wd:Q38 wdt:P2853 ?plug. " +
                "SERVICE wikibase:label { bd:serviceParam wikibase:language \"pt,en\". } }"
        ),
    ) { body ->
        val rows = JSONObject(body).getJSONObject("results").getJSONArray("bindings")
        "Tomadas: " + List(rows.length()) {
            rows.getJSONObject(it).getJSONObject("plugLabel").getString("value")
        }.joinToString()
    },
    ApiCheck(
        "Nominatim (OpenStreetMap)", "Endereço e coordenadas",
        "https://nominatim.openstreetmap.org/search?format=json&limit=1&q=" + enc("Piazza degli Affari, Milano"),
    ) { body -> JSONArray(body).getJSONObject(0).getString("display_name").take(80) },
    ApiCheck(
        "Photon", "Busca de lugares (reserva)",
        "https://photon.komoot.io/api/?limit=1&q=" + enc("Piazza degli Affari"),
    ) { body ->
        val p = JSONObject(body).getJSONArray("features").getJSONObject(0).getJSONObject("properties")
        p.optString("name") + ", " + p.optString("country")
    },
    ApiCheck(
        "OpenFreeMap", "Mapa",
        "https://tiles.openfreemap.org/styles/liberty",
    ) { body -> "Estilo: " + JSONObject(body).optString("name", "ok") },
)

suspend fun runCheck(check: ApiCheck): CheckResult = withContext(Dispatchers.IO) {
    val start = System.currentTimeMillis()
    try {
        val conn = URL(check.url).openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 15_000
        conn.setRequestProperty("User-Agent", USER_AGENT)
        conn.setRequestProperty("Accept", "application/json, text/csv, */*")
        val code = conn.responseCode
        if (code !in 200..299) {
            conn.disconnect()
            return@withContext CheckResult.Failed(System.currentTimeMillis() - start, "HTTP $code")
        }
        val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        conn.disconnect()
        val sample = check.extract(body)
        CheckResult.Ok(System.currentTimeMillis() - start, sample)
    } catch (e: Exception) {
        CheckResult.Failed(System.currentTimeMillis() - start, e.message ?: e.javaClass.simpleName)
    }
}
