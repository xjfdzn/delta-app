package app.delta.data

/** Dados de referência de um país, embutidos no app (fonte: world-countries / REST Countries). */
data class Country(
    val cca2: String,
    val cca3: String,
    val namePt: String,
    val nameEn: String,
    val capitals: List<String>,
    val region: String,
    val subregion: String,
    val currencies: List<Currency>,
    val languages: List<String>,
    val ddi: String,
    val tld: List<String>,
    val flag: String,
    val lat: Double?,
    val lng: Double?,
    val borders: List<String>,
    val landlocked: Boolean,
    val areaKm2: Double,
)

data class Currency(val code: String, val name: String, val symbol: String)
