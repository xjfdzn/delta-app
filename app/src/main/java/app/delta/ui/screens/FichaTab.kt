package app.delta.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.delta.data.Country
import app.delta.data.Dates
import app.delta.data.InfoRepository
import app.delta.data.brl
import app.delta.data.db.CountryInfo
import app.delta.ui.components.InfoCard
import app.delta.ui.components.KeyValue
import app.delta.ui.components.openUrl
import app.delta.ui.graph
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

private fun ago(ms: Long): String {
    if (ms <= 0) return ""
    val h = (System.currentTimeMillis() - ms) / 3_600_000
    return when {
        h < 1 -> "atualizado agora"
        h < 24 -> "atualizado há ${h}h"
        else -> "atualizado há ${h / 24} dias"
    }
}

private fun json(v: String?): JSONObject? = try {
    if (v.isNullOrBlank()) null else JSONObject(v)
} catch (_: Exception) {
    null
}

/** Tela 4: Ficha do país, montada com dados públicos e guardada para uso offline. */
@Composable
fun FichaTab(country: Country) {
    val g = graph()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val infos by g.info.observe(country.cca2).collectAsState(initial = emptyList())
    val rates by g.info.rates().collectAsState(initial = emptyList())
    val trips by g.vault.trips.trips().collectAsState(initial = emptyList())
    var loading by remember { mutableStateOf(false) }
    var errors by remember { mutableStateOf<List<String>>(emptyList()) }
    var editKey by remember { mutableStateOf<String?>(null) }
    var climate by remember { mutableStateOf<Pair<Double, Double>?>(null) }

    val byKey = infos.associateBy { it.key }
    val nextTrip = trips.filter { country.cca2 in it.countries.split(",") }
        .filter { (Dates.parse(it.endDate)?.isBefore(Dates.today())) == false }
        .minByOrNull { it.startDate }
    val tripMonth = nextTrip?.let { Dates.parse(it.startDate)?.monthValue }

    suspend fun refresh(force: Boolean) {
        loading = true
        errors = g.info.refreshCountry(country.cca2, force)
        if (tripMonth != null) {
            climate = try {
                g.info.monthlyClimate(country.cca2, tripMonth)
            } catch (_: Exception) {
                null
            }
        }
        loading = false
    }
    LaunchedEffect(country.cca2) { refresh(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())

        // Resumo rápido
        val visa = byKey[InfoRepository.KEY_VISA]
        val visaText = visa?.let { if (it.manual) it.value else json(it.value)?.optString("raw")?.let { r -> InfoRepository.visaLabel(r) } }
        val currency = country.currencies.firstOrNull()
        val rate = currency?.let { c -> rates.firstOrNull { it.currency == c.code } }
        val weather = json(byKey[InfoRepository.KEY_WEATHER]?.value)
        val offsetH = weather?.optInt("utcOffsetSeconds")?.let { it / 3600.0 + 3 }
        val energy = byKey[InfoRepository.KEY_ENERGY]
        val energyJson = if (energy?.manual == true) null else json(energy?.value)
        val plugs = energyJson?.optJSONArray("plugs")?.let { a -> List(a.length()) { a.getString(it) } } ?: emptyList()
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickChip("Visto", visaText ?: "…", Modifier.weight(1f), good = visaText?.startsWith("Isento") == true)
            QuickChip(
                "Moeda",
                if (currency != null && rate != null) "1 ${currency.symbol.ifBlank { currency.code }} = ${(1 / rate.perBrl).brl()}" else currency?.code ?: "…",
                Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickChip(
                "Fuso",
                offsetH?.let { h ->
                    val v = if (h == Math.floor(h)) h.toInt().toString() else String.format("%.1f", h)
                    when {
                        h == 0.0 -> "Igual a Brasília"
                        h > 0 -> "+${v}h de Brasília"
                        else -> "${v}h de Brasília"
                    }
                } ?: "…",
                Modifier.weight(1f),
            )
            val brazilOk = plugs.any { p -> listOf("Type C", "Type N", "tipo C", "tipo N", "Europlug").any { p.contains(it, true) } }
            QuickChip(
                "Tomada",
                if (energy?.manual == true) energy.value else plugs.joinToString().ifBlank { "…" },
                Modifier.weight(1f),
                warn = plugs.isNotEmpty() && !brazilOk,
            )
        }
        if (errors.isNotEmpty()) {
            Text(
                "Sem conexão com algumas fontes; mostrando o último dado salvo.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        InfoCard("Geral") {
            KeyValue(if (country.capitals.size > 1) "Capitais" else "Capital", country.capitals.joinToString().ifBlank { "—" })
            KeyValue("Região", listOf(country.region, country.subregion).filter { it.isNotBlank() }.joinToString(" · "))
            KeyValue("Idiomas", country.languages.joinToString().ifBlank { "—" })
            KeyValue("DDI", country.ddi.ifBlank { "—" })
            KeyValue("Domínio", country.tld.joinToString().ifBlank { "—" })
            if (country.landlocked) KeyValue("Litoral", "Sem saída para o mar")
        }

        MoneyCard(country, rate?.perBrl, rate?.updatedAt ?: 0L)

        InfoCard("Entrada", trailing = visa?.let { if (it.manual) "corrigido por você" else ago(it.updatedAt) }) {
            Text(visaText ?: "Carregando dados de visto…")
            Text(
                "Confirme sempre na fonte oficial antes de viajar.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { context.openUrl("https://www.gov.br/mre/pt-br/assuntos/portal-consular/vistos-para-cidadaos-brasileiros") }) {
                    Text("Portal Consular")
                }
                TextButton(onClick = { editKey = InfoRepository.KEY_VISA }) { Text("Corrigir") }
            }
        }

        InfoCard("Energia e emergência", trailing = energy?.let { if (it.manual) "corrigido por você" else ago(it.updatedAt) }) {
            if (energy?.manual == true) {
                Text(energy.value)
            } else {
                KeyValue("Tomadas", plugs.joinToString().ifBlank { "—" })
                KeyValue("Voltagem", energyJson?.optString("voltage")?.ifBlank { null } ?: "—")
                val em = energyJson?.optJSONArray("emergency")?.let { a -> List(a.length()) { a.getString(it) } } ?: emptyList()
                KeyValue("Emergência", em.joinToString().ifBlank { "—" })
                if (plugs.isNotEmpty() && !brazilOk) {
                    Text("Leve adaptador: as tomadas são diferentes das do Brasil.", color = Color(0xFFC2410C), style = MaterialTheme.typography.bodySmall)
                }
            }
            TextButton(onClick = { editKey = InfoRepository.KEY_ENERGY }) { Text("Corrigir") }
        }

        WeatherCard(weather, byKey[InfoRepository.KEY_WEATHER]?.updatedAt ?: 0L, country.capitals.firstOrNull(), nextTrip?.startDate, climate)

        HolidaysCard(byKey, nextTrip?.startDate, nextTrip?.endDate)

        val wiki = json(byKey[InfoRepository.KEY_WIKI]?.value)
        val voyage = json(byKey[InfoRepository.KEY_VOYAGE]?.value)
        if (wiki != null || voyage != null) {
            InfoCard("Leitura") {
                wiki?.optString("extract")?.takeIf { it.isNotBlank() }?.let {
                    Text(it, maxLines = 8)
                    TextButton(onClick = { context.openUrl(wiki.optString("url")) }) { Text("Abrir na Wikipédia") }
                }
                voyage?.optString("extract")?.takeIf { it.isNotBlank() }?.let {
                    Text(it, maxLines = 5, style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { context.openUrl(voyage.optString("url")) }) { Text("Guia no Wikivoyage") }
                }
            }
        }

        TextButton(onClick = { scope.launch { refresh(true) } }) { Text("Atualizar tudo agora") }
        Text(
            "Fontes: world-countries, ExchangeRate-API, Passport Index, Wikidata, Open-Meteo, Nager.Date, Wikipédia, Wikivoyage.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    editKey?.let { key ->
        val cur = byKey[key]
        var text by remember(key) { mutableStateOf(if (cur?.manual == true) cur.value else "") }
        AlertDialog(
            onDismissRequest = { editKey = null },
            title = { Text(if (key == InfoRepository.KEY_VISA) "Corrigir visto" else "Corrigir energia e emergência") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("O que você escrever aqui passa a valer e não é sobrescrito pela internet. Deixe vazio para voltar ao dado automático.")
                    OutlinedTextField(text, { text = it }, minLines = 2)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    editKey = null
                    scope.launch {
                        g.info.setManual(country.cca2, key, text)
                        if (text.isBlank()) refresh(false)
                    }
                }) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = { editKey = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun QuickChip(label: String, value: String, modifier: Modifier, good: Boolean = false, warn: Boolean = false) {
    val bg = when {
        good -> Color(0xFFE8F5EE)
        warn -> Color(0xFFFFF4E5)
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val fg = when {
        good -> Color(0xFF1F4F37)
        warn -> Color(0xFF6B3A08)
        else -> MaterialTheme.colorScheme.onSurface
    }
    Surface(shape = RoundedCornerShape(12.dp), color = bg, contentColor = fg, modifier = modifier) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 2)
        }
    }
}

@Composable
private fun MoneyCard(country: Country, perBrl: Double?, updatedAt: Long) {
    val currency = country.currencies.firstOrNull()
    var amount by remember { mutableStateOf("100") }
    InfoCard("Dinheiro", trailing = if (updatedAt > 0) ago(updatedAt) else null) {
        if (currency == null) {
            Text("Sem moeda registrada.")
            return@InfoCard
        }
        country.currencies.forEach { KeyValue("${it.code} ${it.symbol}".trim(), it.name) }
        if (perBrl != null && perBrl > 0) {
            KeyValue("Cotação", "1 ${currency.code} = ${(1 / perBrl).brl()}")
            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it.filter { ch -> ch.isDigit() || ch == ',' || ch == '.' } },
                label = { Text("Valor em ${currency.code}") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            val v = amount.replace(',', '.').toDoubleOrNull()
            if (v != null) Text("= ${(v / perBrl).brl()}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        } else {
            Text("Cotação indisponível offline até a primeira atualização.", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun WeatherCard(weather: JSONObject?, updatedAt: Long, capital: String?, tripStart: String?, climate: Pair<Double, Double>?) {
    InfoCard("Clima${capital?.let { " em $it" } ?: ""}", trailing = if (updatedAt > 0) ago(updatedAt) else null) {
        val daily = weather?.optJSONObject("daily")
        if (daily == null) {
            Text("Previsão indisponível.")
        } else {
            val t = daily.optJSONArray("time") ?: JSONArray()
            val mx = daily.optJSONArray("temperature_2m_max")
            val mn = daily.optJSONArray("temperature_2m_min")
            val pr = daily.optJSONArray("precipitation_probability_max")
            for (i in 0 until minOf(t.length(), 7)) {
                val d = Dates.parse(t.getString(i)) ?: continue
                val rain = pr?.optInt(i, -1) ?: -1
                KeyValue(
                    "${Dates.weekday(d)} ${Dates.short(d)}",
                    "${mn?.optDouble(i)?.toInt()}° / ${mx?.optDouble(i)?.toInt()}°" + if (rain >= 0) " · chuva $rain%" else "",
                )
            }
        }
        if (tripStart != null && climate != null) {
            val m = Dates.parse(tripStart)
            Text(
                "Média histórica em ${m?.month?.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale("pt", "BR"))}: " +
                    "${climate.second.toInt()}° a ${climate.first.toInt()}°",
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun HolidaysCard(byKey: Map<String, CountryInfo>, tripStart: String?, tripEnd: String?) {
    val year = LocalDate.now().year
    val all = listOf(year, year + 1).flatMap { y ->
        val v = byKey[InfoRepository.holidaysKey(y)]?.value
        try {
            val a = JSONArray(v ?: "[]")
            List(a.length()) { a.getJSONObject(it).let { h -> h.getString("date") to h.getString("name") } }
        } catch (_: Exception) {
            emptyList()
        }
    }
    val sourceMissing = byKey[InfoRepository.holidaysKey(year)] != null && all.isEmpty()
    InfoCard("Feriados") {
        if (sourceMissing) {
            Text("A fonte de feriados não cobre este país.")
            return@InfoCard
        }
        if (tripStart != null && tripEnd != null) {
            val a = Dates.parse(tripStart)
            val b = Dates.parse(tripEnd)
            val inTrip = all.filter { (d, _) -> Dates.parse(d)?.let { a != null && b != null && !it.isBefore(a) && !it.isAfter(b) } == true }
            Text(
                if (inTrip.isEmpty()) "Nenhum feriado nas datas da viagem." else "Na viagem: " + inTrip.joinToString { "${it.second} (${Dates.parse(it.first)?.let(Dates::short)})" },
                fontWeight = FontWeight.Medium,
            )
        }
        all.filter { Dates.parse(it.first)?.isBefore(LocalDate.now()) == false }.take(6).forEach { (d, n) ->
            KeyValue(Dates.parse(d)?.let { Dates.full(it) } ?: d, n)
        }
    }
}
