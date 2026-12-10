package app.delta.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import app.delta.data.db.ItemStatus
import app.delta.ui.Routes
import app.delta.ui.components.EmptyState
import app.delta.ui.components.FilterPill
import app.delta.ui.components.SectionLabel
import app.delta.ui.graph
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class AgendaRow(
    val date: LocalDate,
    val end: LocalDate?,
    val kind: String, // trip, event, holiday
    val title: String,
    val subtitle: String,
    val target: String?,
    val warn: Boolean = false,
)

/** Calendário: viagens, eventos do cofre e feriados durante as viagens. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(nav: NavController) {
    val g = graph()
    val trips by g.vault.trips.trips().collectAsState(initial = emptyList())
    val items by g.vault.vault.allItems().collectAsState(initial = emptyList())
    var countries by remember { mutableStateOf<Map<String, Country>>(emptyMap()) }
    var holidayRows by remember { mutableStateOf<List<AgendaRow>>(emptyList()) }
    var filter by remember { mutableStateOf("all") }
    LaunchedEffect(Unit) { countries = g.countries.all().associateBy { it.cca2 } }

    val today = Dates.today()
    val horizon = today.plusMonths(18)

    LaunchedEffect(trips, countries) {
        val out = mutableListOf<AgendaRow>()
        for (t in trips) {
            val days = Dates.days(t.startDate, t.endDate)
            if (days.isEmpty() || days.last().isBefore(today)) continue
            val codes = t.countries.split(",").filter { it.isNotBlank() }
            val dates = days.map { it.toString() }.toSet()
            for (c in codes) for (y in days.map { it.year }.distinct()) {
                g.info.holidays(c, y).filter { it.first in dates }.forEach { (d, name) ->
                    out += AgendaRow(LocalDate.parse(d), null, "holiday", name, "${countries[c]?.flag ?: c} Feriado durante \"${t.name}\"", Routes.trip(t.id), warn = true)
                }
            }
        }
        holidayRows = out
    }

    val tripRows = trips.mapNotNull { t ->
        val s = Dates.parse(t.startDate) ?: return@mapNotNull null
        val e = Dates.parse(t.endDate) ?: s
        if (e.isBefore(today)) return@mapNotNull null
        val flags = t.countries.split(",").filter { it.isNotBlank() }.joinToString(" ") { countries[it]?.flag ?: it }
        val d = Dates.daysUntil(t.startDate) ?: 0
        AgendaRow(s, e, "trip", t.name, "$flags · " + if (d > 0) "faltam $d dias" else "em andamento", Routes.trip(t.id))
    }
    val eventRows = items.filter { it.startDate != null && it.status != ItemStatus.DESCARTADO.key }.mapNotNull { i ->
        var s = Dates.parse(i.startDate) ?: return@mapNotNull null
        var e = Dates.parse(i.endDate) ?: s
        if (i.recurringYearly) {
            val span = java.time.temporal.ChronoUnit.DAYS.between(s, e)
            s = s.withYear(today.year)
            if (s.plusDays(span).isBefore(today)) s = s.plusYears(1)
            e = s.plusDays(span)
        }
        if (e.isBefore(today) || s.isAfter(horizon)) return@mapNotNull null
        val inTrip = trips.any { t ->
            t.countries.contains(i.cca2) && t.startDate <= e.toString() && t.endDate >= s.toString()
        }
        val c = countries[i.cca2]
        AgendaRow(
            s, if (e != s) e else null, "event", i.name,
            listOfNotNull(c?.flag, c?.namePt, i.city.ifBlank { null }).joinToString(" ") +
                if (inTrip) " · durante uma viagem" else "",
            Routes.item(i.id),
        )
    }
    val all = (tripRows + eventRows + holidayRows)
        .filter { filter == "all" || it.kind == filter }
        .sortedWith(compareBy({ it.date }, { it.kind != "trip" }))
    val months = all.groupBy { it.date.withDayOfMonth(1) }
    val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy", Locale("pt", "BR"))

    Scaffold(
        topBar = { TopAppBar(title = { Text("Calendário") }, navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { nav.navigate(Routes.tripEdit()) }, icon = { Icon(Icons.Filled.Add, null) }, text = { Text("Viagem") })
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterPill("Tudo", filter == "all") { filter = "all" }
                FilterPill("Viagens", filter == "trip") { filter = "trip" }
                FilterPill("Eventos", filter == "event") { filter = "event" }
                FilterPill("Feriados", filter == "holiday") { filter = "holiday" }
            }
            if (all.isEmpty()) {
                EmptyState(
                    "Nada no calendário",
                    "Crie uma viagem ou salve eventos com data no cofre (festivais, shows, temporadas).",
                )
            } else {
                LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    months.forEach { (m, rows) ->
                        item(key = "m$m") {
                            SectionLabel(m.format(monthFmt).replaceFirstChar { it.uppercase() }, Modifier.padding(top = 12.dp))
                        }
                        items(rows, key = { it.kind + it.target + it.date + it.title + it.subtitle }) { r -> AgendaItem(r) { r.target?.let { nav.navigate(it) } } }
                    }
                }
            }
        }
    }
}

@Composable
private fun AgendaItem(r: AgendaRow, onClick: () -> Unit) {
    val accent = when (r.kind) {
        "trip" -> MaterialTheme.colorScheme.primary
        "holiday" -> Color(0xFFC2410C)
        else -> MaterialTheme.colorScheme.tertiary
    }
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(Modifier.width(44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(r.date.dayOfMonth.toString(), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = accent)
            Text(Dates.weekday(r.date), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(Modifier.weight(1f)) {
            Text(
                when (r.kind) {
                    "trip" -> "✈ "
                    "holiday" -> "⚑ "
                    else -> "🎟 "
                } + r.title,
                fontWeight = FontWeight.Medium,
            )
            val range = r.end?.let { "até ${Dates.short(it)} · " } ?: ""
            Text(range + r.subtitle, fontSize = 12.sp, color = if (r.warn) accent else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
