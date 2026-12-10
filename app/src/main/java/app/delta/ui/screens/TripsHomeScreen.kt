package app.delta.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import app.delta.data.Country
import app.delta.data.Dates
import app.delta.data.TripPhase
import app.delta.data.countryCodes
import app.delta.data.db.Trip
import app.delta.data.db.TripType
import app.delta.data.phase
import app.delta.data.whenLabel
import app.delta.ui.Routes
import app.delta.ui.components.EmptyState
import app.delta.ui.components.SectionLabel
import app.delta.ui.graph
import app.delta.widget.NextTripWidget

/** Início: as viagens, da que está acontecendo às já concluídas. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripsHomeScreen(nav: NavController) {
    val g = graph()
    val context = LocalContext.current
    val trips by g.vault.trips.trips().collectAsState(initial = null)
    val items by g.vault.vault.allItems().collectAsState(initial = emptyList())
    val entries by g.vault.trips.allEntries().collectAsState(initial = emptyList())
    var countries by remember { mutableStateOf<Map<String, Country>>(emptyMap()) }
    var menu by remember { mutableStateOf(false) }
    var showDone by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        countries = g.countries.all().associateBy { it.cca2 }
        NextTripWidget.updateAll(context)
    }
    val groups = (trips ?: emptyList()).groupBy { it.phase() }.toSortedMap(compareBy { it.order })
    val inbox = items.count { it.category == app.delta.data.db.Category.INBOX.key }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Delta", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { nav.navigate("search") }) { Icon(Icons.Filled.Search, "Buscar") }
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Mais") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) { AppMenuItems(nav) { menu = false } }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { nav.navigate(Routes.tripEdit()) },
                icon = { Icon(Icons.Filled.Add, null) },
                text = { Text("Nova viagem") },
            )
        },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (trips?.isEmpty() == true) {
                item {
                    EmptyState(
                        "Qual a próxima viagem?",
                        "Toque em Nova viagem. Pode ser só uma ideia, sem data: um país, uma eurotrip, um mochilão, um bate e volta.",
                    )
                }
            }
            groups.forEach { (phase, list) ->
                if (phase == TripPhase.CONCLUIDA && !showDone) {
                    item(key = "done") {
                        TextButton(onClick = { showDone = true }) { Text("Ver ${list.size} ${if (list.size == 1) "viagem concluída" else "viagens concluídas"}") }
                    }
                    return@forEach
                }
                item(key = "h" + phase.name) { SectionLabel(phase.label, Modifier.padding(top = 6.dp)) }
                items(list, key = { it.id }) { t ->
                    val tripItems = entries.count { it.tripId == t.id }
                    TripHomeCard(t, phase, countries, tripItems, highlight = phase == TripPhase.EM_VIAGEM || t == groups[TripPhase.MARCADA]?.firstOrNull()) {
                        nav.navigate(Routes.trip(t.id))
                    }
                }
            }
            if (inbox > 0) {
                item {
                    OutlinedCard(onClick = { nav.navigate(Routes.PLACES) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        Text(
                            "📥 $inbox ${if (inbox == 1) "lugar salvo espera" else "lugares salvos esperam"} uma categoria em Lugares",
                            Modifier.padding(14.dp),
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(80.dp)) }
        }
    }
}

@Composable
private fun TripHomeCard(t: Trip, phase: TripPhase, countries: Map<String, Country>, scheduled: Int, highlight: Boolean, onClick: () -> Unit) {
    val type = TripType.of(t.type)
    val codes = t.countryCodes()
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = if (highlight) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${type.emoji} ${type.label}".uppercase(), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                val d = Dates.daysUntil(t.startDate)
                val label = when {
                    phase == TripPhase.EM_VIAGEM -> "dia ${Dates.days(t.startDate, t.endDate).indexOf(Dates.today()) + 1}"
                    d != null && d > 0 -> if (d == 1L) "amanhã" else "em $d dias"
                    else -> ""
                }
                if (label.isNotBlank()) Text(label, fontWeight = FontWeight.SemiBold)
            }
            Text(t.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(codes.joinToString("  ") { (countries[it]?.flag ?: "") + " " + (countries[it]?.namePt ?: it) }, maxLines = 2)
            Text(
                listOf(t.whenLabel(), if (scheduled > 0) "$scheduled no roteiro" else "").filter { it.isNotBlank() }.joinToString(" · "),
                fontSize = 13.sp,
                color = if (highlight) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
