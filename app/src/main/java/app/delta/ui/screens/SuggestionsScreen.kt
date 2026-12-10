package app.delta.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import app.delta.data.db.Category
import app.delta.data.db.Item
import app.delta.data.db.ItemStatus
import app.delta.data.newId
import app.delta.ui.components.EmptyState
import app.delta.ui.components.openUrl
import app.delta.ui.components.toast
import app.delta.ui.graph
import kotlinx.coroutines.launch
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private fun distanceKm(a: Double, b: Double, c: Double, d: Double): Double {
    val r = 6371.0
    val dLat = Math.toRadians(c - a)
    val dLng = Math.toRadians(d - b)
    val h = sin(dLat / 2).pow(2) + cos(Math.toRadians(a)) * cos(Math.toRadians(c)) * sin(dLng / 2).pow(2)
    return 2 * r * asin(sqrt(h))
}

/** Lugares conhecidos perto da capital (artigos da Wikipédia com coordenadas). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuggestionsScreen(nav: NavController, cca2: String) {
    val g = graph()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var country by remember { mutableStateOf<Country?>(null) }
    var center by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var list by remember { mutableStateOf<List<Triple<String, Double, Double>>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var added by remember { mutableStateOf<Set<String>>(emptySet()) }
    val items by g.vault.vault.items(cca2).collectAsState(initial = emptyList())
    val existing = items.map { it.name.lowercase() }.toSet()

    LaunchedEffect(cca2) {
        country = g.countries.byCode(cca2)
        try {
            val geo = g.info.capitalGeo(cca2) ?: country?.let { c -> if (c.lat != null && c.lng != null) c.lat to c.lng else null }
            center = geo
            list = if (geo == null) emptyList() else g.info.nearbySuggestions(geo.first, geo.second)
        } catch (e: Exception) {
            error = e.message ?: "sem conexão"
            list = emptyList()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Sugestões · ${country?.capitals?.firstOrNull() ?: country?.namePt ?: ""}") },
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
            )
        },
    ) { pad ->
        val l = list
        when {
            l == null -> Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            l.isEmpty() -> EmptyState("Sem sugestões", error?.let { "Não consegui buscar agora ($it)." } ?: "Não achei lugares conhecidos perto da capital.", Modifier.padding(pad))
            else -> LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                item {
                    Text(
                        "Lugares com artigo na Wikipédia num raio de 10 km da capital. Toque em + para guardar como \"Talvez\" em Lugares.",
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(l, key = { it.first }) { (title, lat, lng) ->
                    val km = center?.let { distanceKm(it.first, it.second, lat, lng) }
                    val inVault = title.lowercase() in existing || title in added
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(title, fontWeight = FontWeight.Medium)
                            Text(
                                (km?.let { String.format(java.util.Locale("pt", "BR"), "%.1f km do centro", it) } ?: "") +
                                    if (inVault) " · já salvo" else "",
                                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { context.openUrl("https://pt.wikipedia.org/wiki/" + title.replace(' ', '_')) }) { Text("Ler") }
                        FilledTonalButton(enabled = !inVault, onClick = {
                            scope.launch {
                                g.vault.saveItem(
                                    Item(
                                        id = newId(), cca2 = cca2, category = Category.PONTO.key, name = title,
                                        city = country?.capitals?.firstOrNull() ?: "", lat = lat, lng = lng,
                                        status = ItemStatus.TALVEZ.key,
                                        links = "https://pt.wikipedia.org/wiki/" + title.replace(' ', '_'),
                                    ),
                                )
                                added = added + title
                                context.toast("Salvo em Lugares")
                            }
                        }) { Text(if (inVault) "✓" else "+") }
                    }
                }
            }
        }
    }
}
