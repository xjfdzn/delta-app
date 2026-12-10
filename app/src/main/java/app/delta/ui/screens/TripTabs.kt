package app.delta.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import app.delta.data.Country
import app.delta.data.Dates
import app.delta.data.InfoRepository
import app.delta.data.brl
import app.delta.data.daysPerCountry
import app.delta.data.db.ExchangeRate
import app.delta.data.db.Item
import app.delta.data.db.Trip
import app.delta.data.db.TripEntry
import app.delta.ui.Routes
import app.delta.ui.components.EmptyState
import app.delta.ui.components.InfoCard
import app.delta.ui.components.KeyValue
import app.delta.ui.graph
import org.json.JSONObject
import java.time.LocalDate

/** Lugares salvos dos países da viagem, para escolher o que entra no roteiro. */
@Composable
fun TripPlacesTab(
    nav: NavController,
    t: Trip,
    codes: List<String>,
    countries: Map<String, Country>,
    places: List<Item>,
    entries: List<TripEntry>,
    days: List<LocalDate>,
    onSchedule: (Item, Int) -> Unit,
) {
    val dayOf = entries.associate { it.itemId to it.day }
    var scheduling by remember { mutableStateOf<Item?>(null) }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text(
                if (days.isEmpty()) "Os lugares que você salvou nesses países. Quando a viagem tiver datas, toque em + para pôr no roteiro."
                else "Os lugares que você salvou nesses países. Toque em + para escolher o dia.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        codes.forEach { cc ->
            val c = countries[cc]
            val list = places.filter { it.cca2 == cc }
                .sortedWith(compareBy<Item>({ it.id in dayOf }, { -it.priority }, { it.city }, { it.name }))
            item(key = "h$cc") {
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${c?.flag ?: ""} ${c?.namePt ?: cc}", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    TextButton(onClick = { nav.navigate(Routes.itemEdit(cca2 = cc)) }) { Text("+ Novo lugar") }
                }
            }
            if (list.isEmpty()) {
                item(key = "e$cc") {
                    Text(
                        "Nenhum lugar salvo aqui. Compartilhe um reel com o Delta, importe do Google Maps ou toque em Novo lugar.",
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(list, key = { it.id }) { p ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        val d = dayOf[p.id]
                        ItemRow(
                            p, onClick = { nav.navigate(Routes.item(p.id)) },
                            subtitle = listOfNotNull(
                                p.city.ifBlank { null },
                                d?.let { day -> "no roteiro, dia ${day + 1}" },
                            ).joinToString(" · ").ifBlank { null },
                        )
                    }
                    if (days.isNotEmpty() && dayOf[p.id] == null) {
                        FilledTonalButton(onClick = { scheduling = p }, modifier = Modifier.padding(start = 8.dp)) { Text("+") }
                    }
                }
            }
        }
        if (places.isEmpty() && codes.isEmpty()) item { EmptyState("Sem países", "Edite a viagem e escolha os países.") }
        item { Spacer(Modifier.height(32.dp)) }
    }
    scheduling?.let { p ->
        val perCountry = t.daysPerCountry()
        val dayCountry: List<String?> = if (codes.size > 1 && perCountry.isNotEmpty()) {
            codes.flatMap { c -> List(perCountry[c] ?: 0) { c } }.let { l -> days.indices.map { l.getOrNull(it) } }
        } else days.map { null }
        AlertDialog(
            onDismissRequest = { scheduling = null },
            title = { Text("Em qual dia?") },
            text = {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(days.indices.toList()) { i ->
                        val dc = dayCountry.getOrNull(i)
                        val n = entries.count { it.day == i }
                        Text(
                            "Dia ${i + 1} · ${Dates.weekday(days[i])}, ${Dates.short(days[i])}" +
                                (dc?.let { "  ${countries[it]?.flag ?: ""}" } ?: "") +
                                (if (n > 0) "  ($n)" else ""),
                            fontWeight = if (dc == p.cca2) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.fillMaxWidth().clickable {
                                scheduling = null
                                onSchedule(p, i)
                            }.padding(vertical = 12.dp),
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { scheduling = null }) { Text("Cancelar") } },
        )
    }
}

private data class Summary(val visa: String?, val plugs: List<String>, val climate: Pair<Double, Double>?)

private fun json(v: String?): JSONObject? = try {
    if (v.isNullOrBlank()) null else JSONObject(v)
} catch (_: Exception) {
    null
}

/** Resumo de cada país da rota: visto, moeda, tomada e clima nas datas da viagem. */
@Composable
fun TripCountriesTab(nav: NavController, t: Trip, codes: List<String>, countries: Map<String, Country>, rates: List<ExchangeRate>) {
    val g = graph()
    val month = Dates.parse(t.startDate)?.monthValue
    val perCountry = t.daysPerCountry()
    var data by remember { mutableStateOf<Map<String, Summary>>(emptyMap()) }
    LaunchedEffect(t.countries, month) {
        for (c in codes) {
            try { g.info.refreshCountry(c) } catch (_: Exception) { }
            val visaInfo = g.info.valueOf(c, InfoRepository.KEY_VISA)
            val visa = visaInfo?.let { v -> json(v)?.optString("raw")?.let { InfoRepository.visaLabel(it) } ?: v }
            val plugs = json(g.info.valueOf(c, InfoRepository.KEY_ENERGY))?.optJSONArray("plugs")?.let { a -> List(a.length()) { a.getString(it) } } ?: emptyList()
            val climate = month?.let { m -> try { g.info.monthlyClimate(c, m) } catch (_: Exception) { null } }
            data = data + (c to Summary(visa, plugs, climate))
        }
    }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(codes, key = { it }) { cc ->
            val c = countries[cc]
            val s = data[cc]
            val cur = c?.currencies?.firstOrNull()
            val rate = cur?.let { x -> rates.firstOrNull { it.currency == x.code } }
            InfoCard("${c?.flag ?: ""} ${c?.namePt ?: cc}", trailing = perCountry[cc]?.let { "$it dias" }) {
                KeyValue("Entrada", s?.visa ?: "carregando…")
                KeyValue(
                    "Moeda",
                    if (cur != null && rate != null) "${cur.code} · 1 ${cur.symbol.ifBlank { cur.code }} = ${(1 / rate.perBrl).brl()}" else cur?.code ?: "—",
                )
                val ok = s?.plugs?.any { p -> listOf("Type C", "Type N", "tipo C", "tipo N", "Europlug").any { p.contains(it, true) } } == true
                KeyValue("Tomadas", s?.plugs?.joinToString()?.ifBlank { null } ?: "—")
                if (s != null && s.plugs.isNotEmpty() && !ok) {
                    Text("Leve adaptador.", color = Color(0xFFC2410C), style = MaterialTheme.typography.bodySmall)
                }
                s?.climate?.let { (max, min) -> KeyValue("Clima no mês da viagem", "${min.toInt()}° a ${max.toInt()}° (média)") }
                if (month == null) Text("Defina as datas para ver o clima da época.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { nav.navigate(Routes.country(cc)) }) { Text("Ver ficha completa") }
            }
        }
    }
}
