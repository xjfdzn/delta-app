package app.delta.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import app.delta.data.Country
import app.delta.data.db.CountryStatus
import app.delta.data.db.ItemStatus
import app.delta.ui.Routes
import app.delta.ui.components.InfoCard
import app.delta.ui.components.MapPoint
import app.delta.ui.components.OsmMap
import app.delta.ui.components.Pill
import app.delta.ui.components.SectionLabel
import app.delta.ui.components.countryStatusColors
import app.delta.ui.graph

/** Mapa-múndi do cofre e estatísticas de viagem. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorldScreen(nav: NavController) {
    val g = graph()
    val vault by g.vault.vault.countries().collectAsState(initial = emptyList())
    val items by g.vault.vault.allItems().collectAsState(initial = emptyList())
    var countries by remember { mutableStateOf<Map<String, Country>>(emptyMap()) }
    LaunchedEffect(Unit) { countries = g.countries.all().associateBy { it.cca2 } }

    val points = vault.mapNotNull { v ->
        val c = countries[v.cca2] ?: return@mapNotNull null
        if (c.lat == null || c.lng == null) return@mapNotNull null
        MapPoint(v.cca2, c.lat, c.lng, "${c.flag} ${c.namePt}", CountryStatus.of(v.status).label)
    }
    val visited = vault.filter { it.status == CountryStatus.VISITADO.key }
    val continents = visited.mapNotNull { countries[it.cca2]?.region }.distinct()
    val visitedItems = items.count { it.status == ItemStatus.VISITADO.key }
    val totalCountries = countries.values.count { it.cca2.length == 2 }.coerceAtLeast(1)

    Scaffold(topBar = { TopAppBar(title = { Text("Mapa-múndi") }, navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } }) }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
        // O mapa fica fora da lista para os gestos de arrastar não brigarem com a rolagem.
        OsmMap(
            points = points,
            modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(300.dp).clip(RoundedCornerShape(16.dp)),
            fallbackCenter = -15.0 to -47.0,
            fallbackZoom = 2.0,
            singleZoom = 4.0,
            onPointClick = { nav.navigate(Routes.country(it)) },
        )
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Stat("${visited.size}", "países visitados", Modifier.weight(1f))
                    Stat("${continents.size}", "continentes", Modifier.weight(1f))
                    Stat("$visitedItems", "lugares feitos", Modifier.weight(1f))
                }
            }
            item {
                val pct = visited.size * 100.0 / totalCountries
                Text(
                    "Você conhece ${String.format(java.util.Locale("pt", "BR"), "%.1f", pct)}% dos países do mundo." +
                        if (continents.isNotEmpty()) " Continentes: ${continents.joinToString(", ")}." else "",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            CountryStatus.entries.forEach { st ->
                val list = vault.filter { it.status == st.key }
                if (list.isNotEmpty()) {
                    item(key = "h" + st.key) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Pill(st.label, countryStatusColors(st.key))
                            Text("${list.size}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    items(list, key = { "c" + it.cca2 }) { v ->
                        val c = countries[v.cca2]
                        val n = items.count { it.cca2 == v.cca2 }
                        Row(
                            Modifier.fillMaxWidth().clickable { nav.navigate(Routes.country(v.cca2)) }.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(c?.flag ?: "🏳️", fontSize = 22.sp)
                            Column(Modifier.weight(1f)) {
                                Text(c?.namePt ?: v.cca2, fontWeight = FontWeight.Medium)
                                Text("${c?.region ?: ""} · $n itens no cofre", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            if (vault.isEmpty()) {
                item {
                    InfoCard("Seu mapa está vazio") {
                        Text("Adicione países na aba Início. Eles aparecem aqui com a cor do status: sonho, planejando, viagem marcada ou visitado.")
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = modifier) {
        Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
