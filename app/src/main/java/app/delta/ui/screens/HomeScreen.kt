package app.delta.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import app.delta.data.Country
import app.delta.data.Dates
import app.delta.data.db.CountryStatus
import app.delta.data.db.Trip
import app.delta.ui.Routes
import app.delta.ui.components.EmptyState
import app.delta.ui.components.FilterPill
import app.delta.ui.components.Pill
import app.delta.ui.components.countryStatusColors
import app.delta.ui.graph
import app.delta.widget.NextTripWidget

/** Tela 1: Meus países. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(nav: NavController) {
    val g = graph()
    val vault by g.vault.vault.countries().collectAsState(initial = null)
    val itemCounts by g.vault.vault.itemCounts().collectAsState(initial = emptyList())
    val researchCounts by g.vault.vault.researchCounts().collectAsState(initial = emptyList())
    val trips by g.vault.trips.trips().collectAsState(initial = emptyList())
    var ref by remember { mutableStateOf<Map<String, Country>>(emptyMap()) }
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) {
        ref = g.countries.all().associateBy { it.cca2 }
        NextTripWidget.updateAll(context)
    }

    val today = Dates.today()
    val current = trips.firstOrNull {
        val a = Dates.parse(it.startDate)
        val b = Dates.parse(it.endDate)
        a != null && b != null && !today.isBefore(a) && !today.isAfter(b)
    }
    val next = trips.filter { Dates.parse(it.startDate)?.isAfter(today) == true }.minByOrNull { it.startDate }
    val list = (vault ?: emptyList()).filter { !it.archived && (filter == null || it.status == filter) }
    val ic = itemCounts.associate { it.cca2 to it.n }
    val rc = researchCounts.associate { it.cca2 to it.n }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Delta", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { nav.navigate("search") }) { Icon(Icons.Filled.Search, contentDescription = "Buscar") }
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "Mais") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Importar do Google Maps") }, onClick = { menu = false; nav.navigate("import") })
                        DropdownMenuItem(text = { Text("Nova viagem") }, onClick = { menu = false; nav.navigate(Routes.tripEdit()) })
                        DropdownMenuItem(text = { Text("Testar APIs") }, onClick = { menu = false; nav.navigate("diagnostics") })
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { nav.navigate("addCountry") },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("País") },
            )
        },
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val banner = current ?: next
            if (banner != null) {
                item(span = { GridItemSpan(2) }) { TripBanner(banner, isCurrent = banner == current) { nav.navigate(Routes.trip(banner.id)) } }
            }
            item(span = { GridItemSpan(2) }) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterPill("Todos · ${vault?.count { !it.archived } ?: 0}", filter == null) { filter = null }
                    CountryStatus.entries.forEach { s -> FilterPill(s.label, filter == s.key) { filter = s.key } }
                }
            }
            if (vault != null && list.isEmpty()) {
                item(span = { GridItemSpan(2) }) {
                    EmptyState(
                        if (filter == null) "Escolha seu primeiro país" else "Nenhum país aqui",
                        "Toque em + País, importe sua lista do Google Maps ou compartilhe um lugar de outro app para o Delta.",
                    )
                }
            }
            items(list, key = { it.cca2 }) { vc ->
                val c = ref[vc.cca2]
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.clickable { nav.navigate(Routes.country(vc.cca2)) },
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(c?.flag ?: "🏳️", fontSize = 34.sp)
                        Text(
                            (if (vc.pinned) "📌 " else "") + (c?.namePt ?: vc.cca2),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                        val n = ic[vc.cca2] ?: 0
                        val r = rc[vc.cca2] ?: 0
                        Text(
                            "$n ${if (n == 1) "item" else "itens"}" + if (r > 0) " · $r ${if (r == 1) "pesquisa" else "pesquisas"}" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Pill(CountryStatus.of(vc.status).label, countryStatusColors(vc.status))
                    }
                }
            }
            item(span = { GridItemSpan(2) }) { Spacer(Modifier.height(72.dp)) }
        }
    }
}

@Composable
private fun TripBanner(trip: Trip, isCurrent: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                if (isCurrent) "VIAGEM EM ANDAMENTO" else "PRÓXIMA VIAGEM",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(trip.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                val d = Dates.daysUntil(trip.startDate)
                if (!isCurrent && d != null) {
                    Text(if (d == 1L) "falta 1 dia" else "faltam $d dias", fontWeight = FontWeight.SemiBold)
                }
            }
            Text(Dates.range(trip.startDate, trip.endDate))
            if (isCurrent) Text("Toque para ver o roteiro de hoje", style = MaterialTheme.typography.bodySmall)
        }
    }
}
