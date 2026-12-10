package app.delta.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.delta.data.Country
import app.delta.data.Dates
import app.delta.data.db.Category
import app.delta.data.db.Research
import app.delta.data.newId
import app.delta.ui.Routes
import app.delta.ui.components.EmptyState
import app.delta.ui.components.MapPoint
import app.delta.ui.components.OsmMap
import app.delta.ui.components.Pill
import app.delta.ui.components.openUrl
import app.delta.ui.components.toast
import app.delta.ui.graph
import kotlinx.coroutines.launch

/** Anotações da viagem: textos escritos à mão ou colados de outros apps. */
@Composable
fun TripNotesTab(nav: NavController, trip: app.delta.data.db.Trip, countries: Map<String, Country>) {
    val g = graph()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val codes = trip.countries.split(",").filter { it.isNotBlank() }
    val list by remember(trip.id, trip.countries) { g.vault.vault.tripResearch(trip.id, codes) }.collectAsState(initial = null)
    val single = codes.singleOrNull() ?: ""
    var expanded by remember { mutableStateOf<String?>(null) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Text(
                    "Suas anotações da viagem: escreva ou cole o que pesquisou. Ficam separadas por assunto e por país.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (list?.isEmpty() == true) item { EmptyState("Nenhuma anotação ainda", "Toque em Nova, ou copie um texto e toque em Colar.") }
            items(list ?: emptyList(), key = { it.id }) { r ->
                val open = expanded == r.id
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth().clickable { expanded = if (open) null else r.id },
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Pill(r.topic, MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer)
                            if (codes.size > 1 && r.cca2.isNotBlank()) {
                                Pill("${countries[r.cca2]?.flag ?: ""} ${countries[r.cca2]?.namePt ?: r.cca2}", MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurface)
                            }
                        }
                        Text(r.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(r.body, maxLines = if (open) Int.MAX_VALUE else 3)
                        if (r.note.isNotBlank()) {
                            Text("Minha nota: ${r.note}", color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = if (open) Int.MAX_VALUE else 2)
                        }
                        if (open) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { nav.navigate(Routes.research(r.cca2, r.id, trip.id)) }) { Text("Editar") }
                                if (!r.sourceUrl.isNullOrBlank()) {
                                    OutlinedButton(onClick = { context.openUrl(r.sourceUrl ?: "") }) { Text("Abrir origem") }
                                }
                            }
                        }
                        Text(
                            "Salvo em " + Dates.full(java.time.Instant.ofEpochMilli(r.createdAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate()),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(80.dp)) }
        }
        Row(
            Modifier.align(Alignment.BottomEnd).padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ExtendedFloatingActionButton(
                onClick = { nav.navigate(Routes.research(single, null, trip.id)) },
                icon = { Icon(Icons.Filled.Add, null) },
                text = { Text("Nova") },
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
            )
            ExtendedFloatingActionButton(
                onClick = {
                    val clip = (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip
                    val text = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                    if (text.isBlank()) {
                        context.toast("Copie um texto primeiro")
                    } else {
                        scope.launch {
                            val id = newId()
                            val url = Regex("https?://\\S+").find(text)?.value
                            g.vault.saveResearch(
                                Research(id, single, tripId = trip.id, title = text.lineSequence().first().take(60), body = text, sourceUrl = url),
                            )
                            nav.navigate(Routes.research(single, id, trip.id))
                        }
                    }
                },
                icon = { Text("📋") },
                text = { Text("Colar") },
            )
        }
    }
}

/** Tela 8: mapa do país com os itens do cofre. Toque e segure para criar um item no ponto. */
@Composable
fun CountryMapTab(nav: NavController, country: Country) {
    val g = graph()
    val items by g.vault.vault.items(country.cca2).collectAsState(initial = emptyList())
    var lines by remember { mutableStateOf<List<List<Pair<Double, Double>>>>(emptyList()) }
    val withCoords = items.filter { it.lat != null && it.lng != null }
    LaunchedEffect(items) {
        val trails = items.filter { it.category == Category.TRILHA.key }
        val all = mutableListOf<List<Pair<Double, Double>>>()
        trails.forEach { t ->
            g.vault.vault.allAttachmentsNow().filter { it.itemId == t.id && it.kind == "gpx" }.forEach { a ->
                all += g.files.gpxPoints(a.path)
            }
        }
        lines = all
    }
    Column(Modifier.fillMaxSize()) {
        Text(
            "${withCoords.size} de ${items.size} itens com localização. Toque num pino duas vezes para abrir; segure no mapa para criar um item ali.",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        OsmMap(
            points = withCoords.map { MapPoint(it.id, it.lat!!, it.lng!!, "${Category.of(it.category).emoji} ${it.name}", it.city) },
            lines = lines,
            fallbackCenter = if (country.lat != null && country.lng != null) country.lat to country.lng else null,
            fallbackZoom = 5.0,
            onPointClick = { nav.navigate(Routes.item(it)) },
            onLongPress = { lat, lng -> nav.navigate(Routes.itemEdit(cca2 = country.cca2) + "&lat=$lat&lng=$lng") },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** Aba Viagens do país. */
@Composable
fun CountryTripsTab(nav: NavController, country: Country) {
    val g = graph()
    val trips by g.vault.trips.trips().collectAsState(initial = emptyList())
    val mine = trips.filter { country.cca2 in it.countries.split(",") }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (mine.isEmpty()) item { EmptyState("Nenhuma viagem para ${country.namePt}", "Crie uma viagem e monte o roteiro com os lugares salvos.") }
        items(mine, key = { it.id }) { t -> TripCard(t) { nav.navigate(Routes.trip(t.id)) } }
        item {
            OutlinedButton(onClick = { nav.navigate(Routes.tripEdit(cca2 = country.cca2)) }, modifier = Modifier.fillMaxWidth()) {
                Text("Nova viagem")
            }
        }
    }
}

@Composable
fun TripCard(t: app.delta.data.db.Trip, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(t.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(Dates.range(t.startDate, t.endDate), color = MaterialTheme.colorScheme.onSurfaceVariant)
            val d = Dates.daysUntil(t.startDate)
            val end = Dates.daysUntil(t.endDate)
            Text(
                when {
                    d == null -> ""
                    d > 0 -> if (d == 1L) "falta 1 dia" else "faltam $d dias"
                    end != null && end >= 0 -> "em andamento"
                    else -> "concluída"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
