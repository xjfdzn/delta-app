package app.delta.data

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray

data class GeoResult(
    val lat: Double,
    val lng: Double,
    val displayName: String,
    val countryCode: String?,
    val city: String,
)

/**
 * Busca de endereços no Nominatim (OpenStreetMap).
 * A política de uso pede no máximo 1 consulta por segundo, então as chamadas são enfileiradas.
 */
object Geocoder {
    private val mutex = Mutex()
    private var last = 0L

    /** País e cidade de uma coordenada. */
    suspend fun reverse(lat: Double, lng: Double): GeoResult? = mutex.withLock {
        val wait = 1100 - (System.currentTimeMillis() - last)
        if (wait > 0) delay(wait)
        last = System.currentTimeMillis()
        val url = "https://nominatim.openstreetmap.org/reverse?format=json&addressdetails=1&accept-language=pt-BR&zoom=10&lat=$lat&lon=$lng"
        val o = org.json.JSONObject(Http.get(url))
        val a = o.optJSONObject("address") ?: return@withLock null
        GeoResult(
            lat = lat,
            lng = lng,
            displayName = o.optString("display_name"),
            countryCode = a.optString("country_code").uppercase().takeIf { it.isNotBlank() },
            city = listOf("city", "town", "village", "municipality", "county", "state")
                .map { k -> a.optString(k) }.firstOrNull { s -> s.isNotBlank() } ?: "",
        )
    }

    suspend fun search(query: String, countryCode: String? = null, limit: Int = 5): List<GeoResult> = mutex.withLock {
        val wait = 1100 - (System.currentTimeMillis() - last)
        if (wait > 0) delay(wait)
        last = System.currentTimeMillis()
        val cc = if (countryCode != null) "&countrycodes=" + countryCode.lowercase() else ""
        val url = "https://nominatim.openstreetmap.org/search?format=json&addressdetails=1&accept-language=pt-BR&limit=$limit$cc&q=" +
            Http.enc(query)
        val arr = JSONArray(Http.get(url))
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val a = o.optJSONObject("address")
            GeoResult(
                lat = o.getString("lat").toDouble(),
                lng = o.getString("lon").toDouble(),
                displayName = o.optString("display_name"),
                countryCode = a?.optString("country_code")?.uppercase()?.takeIf { it.isNotBlank() },
                city = a?.let {
                    listOf("city", "town", "village", "municipality", "county", "state")
                        .map { k -> it.optString(k) }.firstOrNull { s -> s.isNotBlank() }
                } ?: "",
            )
        }
    }
}
