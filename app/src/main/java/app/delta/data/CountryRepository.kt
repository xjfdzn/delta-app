package app.delta.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.text.Collator
import java.util.Locale

/** Lê a lista de países embutida em assets/countries.json. Funciona offline. */
class CountryRepository(private val context: Context) {

    @Volatile
    private var cache: List<Country>? = null

    suspend fun all(): List<Country> = cache ?: withContext(Dispatchers.IO) {
        val text = context.assets.open("countries.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val collator = Collator.getInstance(Locale("pt", "BR"))
        parse(text).sortedWith { a, b -> collator.compare(a.namePt, b.namePt) }
            .also { cache = it }
    }

    suspend fun byCode(cca2: String): Country? = all().firstOrNull { it.cca2 == cca2 }

    private fun parse(text: String): List<Country> {
        val array = JSONArray(text)
        return List(array.length()) { i ->
            val o = array.getJSONObject(i)
            val latlng = o.optJSONArray("latlng")
            val currencies = o.optJSONArray("currencies") ?: JSONArray()
            Country(
                cca2 = o.getString("cca2"),
                cca3 = o.getString("cca3"),
                namePt = o.getString("namePt"),
                nameEn = o.getString("nameEn"),
                capitals = o.optJSONArray("capitals").toStringList(),
                region = o.optString("region"),
                subregion = o.optString("subregion"),
                currencies = List(currencies.length()) { j ->
                    val c = currencies.getJSONObject(j)
                    Currency(c.getString("code"), c.optString("name"), c.optString("symbol"))
                },
                languages = o.optJSONArray("languages").toStringList(),
                ddi = o.optString("ddi"),
                tld = o.optJSONArray("tld").toStringList(),
                flag = o.optString("flag"),
                lat = latlng?.takeIf { it.length() == 2 }?.getDouble(0),
                lng = latlng?.takeIf { it.length() == 2 }?.getDouble(1),
                borders = o.optJSONArray("borders").toStringList(),
                landlocked = o.optBoolean("landlocked"),
                areaKm2 = o.optDouble("area", 0.0),
            )
        }
    }
}

private fun JSONArray?.toStringList(): List<String> =
    if (this == null) emptyList() else List(length()) { getString(it) }
