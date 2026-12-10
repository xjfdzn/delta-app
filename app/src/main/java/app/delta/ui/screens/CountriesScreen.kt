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

/** Aba Países: guia de consulta com a ficha de cada país. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CountriesScreen(nav: NavController) {
    val g = graph()
    val vault by g.vault.vault.countries().collectAsState(initial = null)
    val itemCounts by g.vault.vault.itemCounts().collectAsState(initial = emptyList())
    val trips by g.vault.trips.trips().collectAsState(initial = emptyList())
    var ref by remember { mutableStateOf<Map<String, Country>>(emptyMap()) }
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) {
        ref = g.countries.all().associateBy { it.cca2 }
    }

    val list = (vault ?: emptyList()).filter { !it.archived && (filter == null || it.status == filter) }
    val ic = itemCounts.associate { it.cca2 to it.n }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Países", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { nav.navigate("search") }) { Icon(Icons.Filled.Search, contentDescription = "Buscar") }
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "Mais") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        AppMenuItems(nav) { menu = false }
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
            item(span = { GridItemSpan(2) }) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterPill("Todos · ${vault?.count { !it.archived } ?: 0}", filter == null) { filter = null }
                    CountryStatus.entries.forEach { s -> FilterPill(s.label, filter == s.key) { filter = s.key } }
                }
            }
            if (vault != null && list.isEmpty()) {
                item(span = { GridItemSpan(2) }) {
                    EmptyState(
                        if (filter == null) "Nenhum país ainda" else "Nenhum país aqui",
                        "Os países das suas viagens e dos lugares salvos aparecem aqui. Toque em + País para consultar outro.",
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
                        val tc = trips.count { vc.cca2 in it.countries.split(",") }
                        Text(
                            "$n ${if (n == 1) "lugar" else "lugares"}" + if (tc > 0) " · $tc ${if (tc == 1) "viagem" else "viagens"}" else "",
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
