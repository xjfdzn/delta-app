package app.delta.data

import app.delta.data.db.CountryInfo
import app.delta.data.db.ExchangeRate
import app.delta.data.db.InfoDao
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * Busca e guarda em cache os dados da ficha do país.
 * Cada dado guarda a fonte e a data; dados corrigidos à mão (manual) nunca são sobrescritos.
 */
class InfoRepository(
    private val dao: InfoDao,
    private val countries: CountryRepository,
    private val settings: Settings,
) {
    companion object {
        const val DAY = 24L * 60 * 60 * 1000
        const val KEY_VISA = "visa"
        const val KEY_ENERGY = "energy"
        const val KEY_GEO = "capital_geo"
        const val KEY_WEATHER = "weather"
        const val KEY_WIKI = "wiki"
        const val KEY_VOYAGE = "voyage"
        fun holidaysKey(year: Int) = "holidays:$year"

        private val ttl = mapOf(
            KEY_VISA to 30 * DAY,
            KEY_ENERGY to 90 * DAY,
            KEY_GEO to 365 * DAY,
            KEY_WEATHER to DAY / 4,
            KEY_WIKI to 30 * DAY,
            KEY_VOYAGE to 30 * DAY,
        )

        fun visaLabel(raw: String): String {
            val t = raw.trim().lowercase()
            t.toIntOrNull()?.let { n -> return if (n < 0) "Seu próprio país" else "Isento de visto até $n dias" }
            return when (t) {
                "visa free" -> "Isento de visto"
                "visa on arrival" -> "Visto na chegada"
                "e-visa" -> "Visto eletrônico (e-visa)"
                "eta" -> "Autorização eletrônica (ETA)"
                "visa required" -> "Visto exigido"
                "no admission", "covid ban" -> "Entrada não permitida"
                else -> raw
            }
        }
    }

    fun observe(cca2: String) = dao.info(cca2)
    fun rates() = dao.rates()

    suspend fun valueOf(cca2: String, key: String): String? = dao.infoNow(cca2, key)?.value

    private suspend fun fresh(cca2: String, key: String, maxAge: Long): Boolean {
        val cur = dao.infoNow(cca2, key) ?: return false
        return cur.manual || System.currentTimeMillis() - cur.updatedAt < maxAge
    }

    private suspend fun save(cca2: String, key: String, value: String, source: String) {
        val cur = dao.infoNow(cca2, key)
        if (cur?.manual == true) return
        dao.upsertInfo(CountryInfo(cca2, key, value, source))
    }

    suspend fun setManual(cca2: String, key: String, value: String?) {
        if (value.isNullOrBlank()) {
            // Volta a usar o dado da internet na próxima atualização.
            dao.upsertInfo(CountryInfo(cca2, key, "", "manual removido", 0L, false))
        } else {
            dao.upsertInfo(CountryInfo(cca2, key, value, "Corrigido por você", System.currentTimeMillis(), true))
        }
    }

    /** Atualiza o que estiver velho. Cada fonte falha sozinha sem derrubar as outras. */
    suspend fun refreshCountry(cca2: String, force: Boolean = false): List<String> {
        val errors = mutableListOf<String>()
        suspend fun step(name: String, key: String, block: suspend () -> Unit) {
            if (!force && fresh(cca2, key, ttl[key] ?: if (key.startsWith("holidays")) 180 * DAY else DAY)) return
            try {
                block()
            } catch (e: Exception) {
                errors += "$name: ${e.message ?: e.javaClass.simpleName}"
            }
        }
        val country = countries.byCode(cca2) ?: return listOf("país desconhecido")

        step("Visto", KEY_VISA) { refreshVisaTable() }
        step("Energia", KEY_ENERGY) { fetchEnergy(cca2) }
        step("Capital", KEY_GEO) { fetchCapitalGeo(cca2, country.capitals.firstOrNull(), country.lat, country.lng) }
        step("Clima", KEY_WEATHER) { fetchWeather(cca2) }
        step("Wikipédia", KEY_WIKI) { fetchWiki(cca2, country.namePt, country.nameEn) }
        step("Wikivoyage", KEY_VOYAGE) { fetchVoyage(cca2, country.nameEn) }
        val year = LocalDate.now().year
        for (y in listOf(year, year + 1)) {
            step("Feriados $y", holidaysKey(y)) { fetchHolidays(cca2, y) }
        }
        if (force || ratesAreStale()) {
            try {
                refreshRates()
            } catch (e: Exception) {
                errors += "Câmbio: ${e.message}"
            }
        }
        return errors
    }

    suspend fun ratesAreStale(): Boolean {
        val r = dao.ratesNow()
        return r.isEmpty() || System.currentTimeMillis() - r.maxOf { it.updatedAt } > DAY
    }

    /** Cotação: quantas unidades de cada moeda valem 1 real. Fonte principal e reserva. */
    suspend fun refreshRates() {
        val now = System.currentTimeMillis()
        try {
            val o = JSONObject(Http.get("https://open.er-api.com/v6/latest/BRL")).getJSONObject("rates")
            dao.upsertRates(o.keys().asSequence().map { ExchangeRate(it, o.getDouble(it), now) }.toList())
        } catch (e: Exception) {
            val o = JSONObject(Http.get("https://api.frankfurter.app/latest?from=BRL")).getJSONObject("rates")
            dao.upsertRates(o.keys().asSequence().map { ExchangeRate(it, o.getDouble(it), now) }.toList() + ExchangeRate("BRL", 1.0, now))
        }
    }

    /** Tabela de vistos do Passport Index para o passaporte escolhido nas configurações. */
    suspend fun refreshVisaTable() {
        val passport = settings.passportCode
        val csv = Http.get(
            "https://raw.githubusercontent.com/ilyankou/passport-index-dataset/master/passport-index-tidy-iso2.csv",
            readTimeoutMs = 60_000,
        )
        val rows = csv.lineSequence()
            .filter { it.startsWith("$passport,") }
            .mapNotNull { line ->
                val parts = line.split(",")
                if (parts.size < 3) null else parts[1] to parts.drop(2).joinToString(",")
            }
            .toList()
        if (rows.isEmpty()) throw IllegalStateException("passaporte $passport não encontrado")
        val manual = dao.infoByKey(KEY_VISA).filter { it.manual }.map { it.cca2 }.toSet()
        val now = System.currentTimeMillis()
        dao.upsertInfos(
            rows.filter { it.first !in manual }.map { (dest, req) ->
                CountryInfo(dest, KEY_VISA, JSONObject().put("raw", req).put("passport", passport).toString(), "Passport Index", now)
            },
        )
    }

    private suspend fun fetchEnergy(cca2: String) {
        val q = """
            SELECT ?plugLabel ?volt ?freq ?emergLabel WHERE {
              ?c wdt:P297 "$cca2" .
              OPTIONAL { ?c wdt:P2853 ?plug . }
              OPTIONAL { ?c wdt:P2884 ?volt . }
              OPTIONAL { ?c wdt:P2848 ?freq . }
              OPTIONAL { ?c wdt:P2852 ?emerg . }
              SERVICE wikibase:label { bd:serviceParam wikibase:language "pt,en". }
            }
        """.trimIndent()
        val body = Http.get("https://query.wikidata.org/sparql?format=json&query=" + Http.enc(q), 30_000)
        val rows = JSONObject(body).getJSONObject("results").getJSONArray("bindings")
        val plugs = linkedSetOf<String>()
        val volts = linkedSetOf<String>()
        val freqs = linkedSetOf<String>()
        val emerg = linkedSetOf<String>()
        for (i in 0 until rows.length()) {
            val r = rows.getJSONObject(i)
            r.optJSONObject("plugLabel")?.optString("value")?.let { plugs += it.replace("AC power plugs and sockets: ", "") }
            r.optJSONObject("volt")?.optString("value")?.let { v -> v.toDoubleOrNull()?.let { volts += it.toInt().toString() + " V" } }
            r.optJSONObject("freq")?.optString("value")?.let { v -> v.toDoubleOrNull()?.let { freqs += it.toInt().toString() + " Hz" } }
            r.optJSONObject("emergLabel")?.optString("value")?.let { emerg += it }
        }
        val o = JSONObject()
            .put("plugs", JSONArray(plugs.toList()))
            .put("voltage", volts.joinToString(" / "))
            .put("frequency", freqs.joinToString(" / "))
            .put("emergency", JSONArray(emerg.toList()))
        save(cca2, KEY_ENERGY, o.toString(), "Wikidata")
    }

    private suspend fun fetchCapitalGeo(cca2: String, capital: String?, lat: Double?, lng: Double?) {
        if (capital != null) {
            val body = Http.get("https://geocoding-api.open-meteo.com/v1/search?count=10&language=pt&name=" + Http.enc(capital))
            val results = JSONObject(body).optJSONArray("results")
            if (results != null) {
                for (i in 0 until results.length()) {
                    val r = results.getJSONObject(i)
                    if (r.optString("country_code").equals(cca2, ignoreCase = true)) {
                        save(
                            cca2, KEY_GEO,
                            JSONObject().put("name", capital).put("lat", r.getDouble("latitude")).put("lng", r.getDouble("longitude")).toString(),
                            "Open-Meteo",
                        )
                        return
                    }
                }
            }
        }
        if (lat != null && lng != null) {
            save(cca2, KEY_GEO, JSONObject().put("name", capital ?: "").put("lat", lat).put("lng", lng).toString(), "Centro do país")
        }
    }

    suspend fun capitalGeo(cca2: String): Pair<Double, Double>? {
        val v = dao.infoNow(cca2, KEY_GEO)?.value ?: return null
        return try {
            val o = JSONObject(v)
            o.getDouble("lat") to o.getDouble("lng")
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun fetchWeather(cca2: String) {
        val geo = capitalGeo(cca2) ?: return
        val url = "https://api.open-meteo.com/v1/forecast?latitude=${geo.first}&longitude=${geo.second}" +
            "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=auto&forecast_days=7"
        val o = JSONObject(Http.get(url))
        val out = JSONObject()
            .put("daily", o.getJSONObject("daily"))
            .put("utcOffsetSeconds", o.optInt("utc_offset_seconds", 0))
            .put("timezone", o.optString("timezone"))
        save(cca2, KEY_WEATHER, out.toString(), "Open-Meteo")
    }

    /** Médias de um mês (máx./mín.) a partir do histórico dos últimos 5 anos. Usado para viagens distantes. */
    suspend fun monthlyClimate(cca2: String, month: Int): Pair<Double, Double>? {
        val key = "climate:$month"
        dao.infoNow(cca2, key)?.let { cached ->
            return try {
                val o = JSONObject(cached.value)
                o.getDouble("max") to o.getDouble("min")
            } catch (_: Exception) {
                null
            }
        }
        val geo = capitalGeo(cca2) ?: return null
        val year = LocalDate.now().year - 1
        val start = LocalDate.of(year - 4, 1, 1)
        val end = LocalDate.of(year, 12, 31)
        val url = "https://archive-api.open-meteo.com/v1/archive?latitude=${geo.first}&longitude=${geo.second}" +
            "&start_date=$start&end_date=$end&daily=temperature_2m_max,temperature_2m_min&timezone=auto"
        val daily = JSONObject(Http.get(url, 60_000)).getJSONObject("daily")
        val times = daily.getJSONArray("time")
        val maxs = daily.getJSONArray("temperature_2m_max")
        val mins = daily.getJSONArray("temperature_2m_min")
        var sMax = 0.0
        var sMin = 0.0
        var n = 0
        for (i in 0 until times.length()) {
            if (times.getString(i).substring(5, 7).toInt() == month && !maxs.isNull(i) && !mins.isNull(i)) {
                sMax += maxs.getDouble(i)
                sMin += mins.getDouble(i)
                n++
            }
        }
        if (n == 0) return null
        val result = (sMax / n) to (sMin / n)
        save(cca2, key, JSONObject().put("max", result.first).put("min", result.second).toString(), "Open-Meteo (histórico)")
        return result
    }

    private suspend fun fetchWiki(cca2: String, namePt: String, nameEn: String) {
        val body = try {
            Http.get("https://pt.wikipedia.org/api/rest_v1/page/summary/" + Http.enc(namePt.replace(' ', '_')))
        } catch (e: Exception) {
            Http.get("https://en.wikipedia.org/api/rest_v1/page/summary/" + Http.enc(nameEn.replace(' ', '_')))
        }
        val o = JSONObject(body)
        val out = JSONObject()
            .put("extract", o.optString("extract"))
            .put("url", o.optJSONObject("content_urls")?.optJSONObject("mobile")?.optString("page") ?: "")
            .put("image", o.optJSONObject("thumbnail")?.optString("source") ?: "")
        save(cca2, KEY_WIKI, out.toString(), "Wikipédia")
    }

    private suspend fun fetchVoyage(cca2: String, nameEn: String) {
        val o = JSONObject(Http.get("https://en.wikivoyage.org/api/rest_v1/page/summary/" + Http.enc(nameEn.replace(' ', '_'))))
        val out = JSONObject()
            .put("extract", o.optString("extract"))
            .put("url", o.optJSONObject("content_urls")?.optJSONObject("mobile")?.optString("page") ?: "")
        save(cca2, KEY_VOYAGE, out.toString(), "Wikivoyage")
    }

    private suspend fun fetchHolidays(cca2: String, year: Int) {
        val body = try {
            Http.get("https://date.nager.at/api/v3/PublicHolidays/$year/$cca2")
        } catch (e: Exception) {
            if (e.message?.contains("404") == true) "[]" else throw e
        }
        val arr = if (body.isBlank()) JSONArray() else JSONArray(body)
        val out = JSONArray()
        for (i in 0 until arr.length()) {
            val h = arr.getJSONObject(i)
            out.put(JSONObject().put("date", h.optString("date")).put("name", h.optString("localName")).put("nameEn", h.optString("name")))
        }
        save(cca2, holidaysKey(year), out.toString(), "Nager.Date")
    }

    suspend fun holidays(cca2: String, year: Int): List<Pair<String, String>> {
        val v = dao.infoNow(cca2, holidaysKey(year))?.value ?: return emptyList()
        return try {
            val a = JSONArray(v)
            List(a.length()) { a.getJSONObject(it).let { h -> h.getString("date") to h.getString("name") } }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun clearCache() = dao.clearCache()

    /** Lugares conhecidos perto de um ponto (Wikipédia geosearch), para sugestões do cofre. */
    suspend fun nearbySuggestions(lat: Double, lng: Double): List<Triple<String, Double, Double>> {
        val url = "https://pt.wikipedia.org/w/api.php?action=query&list=geosearch&gsradius=10000&gslimit=40&format=json&gscoord=" +
            Http.enc("$lat|$lng")
        val arr = JSONObject(Http.get(url)).getJSONObject("query").getJSONArray("geosearch")
        return List(arr.length()) {
            val o = arr.getJSONObject(it)
            Triple(o.getString("title"), o.getDouble("lat"), o.getDouble("lon"))
        }
    }
}
