package app.delta.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.delta.data.Country
import app.delta.data.Geocoder
import app.delta.data.db.Category
import app.delta.data.db.Item
import app.delta.data.db.Research
import app.delta.data.db.researchTopics
import app.delta.data.newId
import app.delta.ui.Routes
import app.delta.ui.TRIP_TAB_NOTES
import app.delta.ui.ShareInbox
import app.delta.ui.components.CountryPickerDialog
import app.delta.ui.components.FilterPill
import app.delta.ui.components.SectionLabel
import app.delta.ui.components.toast
import app.delta.ui.graph
import app.delta.data.phase
import kotlinx.coroutines.launch

/** Tela de "Compartilhar > Delta": salva um link/texto de outro app como lugar ou como pesquisa. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareScreen(nav: NavController) {
    val g = graph()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shared by ShareInbox.pending.collectAsState()
    val text = shared ?: ""
    val url = remember(text) { Regex("https?://\\S+").find(text)?.value }
    val lines = remember(text) { text.lines().map { it.trim() }.filter { it.isNotBlank() && !it.startsWith("http") } }
    var asPlace by remember { mutableStateOf(true) }
    var name by remember(text) { mutableStateOf(lines.firstOrNull()?.take(80) ?: "") }
    var city by remember { mutableStateOf("") }
    var country by remember { mutableStateOf<Country?>(null) }
    var category by remember { mutableStateOf(Category.PONTO.key) }
    var note by remember { mutableStateOf("") }
    var topic by remember { mutableStateOf("Dicas") }
    var lat by remember { mutableStateOf<Double?>(null) }
    var lng by remember { mutableStateOf<Double?>(null) }
    var picking by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var found by remember { mutableStateOf<String?>(null) }
    val allTrips by g.vault.trips.trips().collectAsState(initial = emptyList())
    val openTrips = allTrips.filter { it.phase() != app.delta.data.TripPhase.CONCLUIDA }
    var tripId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(country, openTrips.size) {
        val cc = country?.cca2
        if (tripId == null && cc != null) tripId = openTrips.firstOrNull { cc in it.countries.split(",") }?.id
    }

    LaunchedEffect(text) {
        // Links do Google Maps às vezes trazem coordenadas.
        url?.let { app.delta.data.TakeoutImporter.coordsFromUrl(it) }?.let { (a, b) -> lat = a; lng = b }
    }

    fun close() {
        ShareInbox.pending.value = null
        nav.popBackStack()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Salvar no Delta") },
                navigationIcon = { IconButton(onClick = { close() }) { Icon(Icons.Filled.Close, "Cancelar") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.medium) {
                Text(text.take(400), Modifier.padding(12.dp).fillMaxWidth(), style = MaterialTheme.typography.bodySmall)
            }
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(selected = asPlace, onClick = { asPlace = true }, shape = SegmentedButtonDefaults.itemShape(0, 2)) { Text("Lugar") }
                SegmentedButton(selected = !asPlace, onClick = { asPlace = false }, shape = SegmentedButtonDefaults.itemShape(1, 2)) { Text("Anotação") }
            }
            OutlinedTextField(name, { name = it }, label = { Text(if (asPlace) "Nome do lugar" else "Título") }, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { picking = true }, modifier = Modifier.weight(1f)) {
                    Text(country?.let { "${it.flag} ${it.namePt}" } ?: "Escolher país")
                }
                if (asPlace) OutlinedTextField(city, { city = it }, label = { Text("Cidade") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            if (asPlace) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        enabled = name.isNotBlank() && !searching,
                        onClick = {
                            searching = true
                            scope.launch {
                                try {
                                    val r = Geocoder.search(listOf(name, city).filter { it.isNotBlank() }.joinToString(", "), country?.cca2, 1).firstOrNull()
                                    if (r == null) {
                                        found = "Não encontrei no mapa. Você pode ajustar depois."
                                    } else {
                                        lat = r.lat
                                        lng = r.lng
                                        if (city.isBlank()) city = r.city
                                        if (country == null && r.countryCode != null) country = g.countries.byCode(r.countryCode)
                                        found = "Encontrado: " + r.displayName
                                    }
                                } catch (_: Exception) {
                                    found = "Sem conexão com o mapa."
                                }
                                searching = false
                            }
                        },
                    ) {
                        if (searching) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text(" Procurar no mapa")
                    }
                }
                found?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                SectionLabel("Categoria")
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Category.entries.forEach { c -> FilterPill("${c.emoji} ${c.label}", category == c.key) { category = c.key } }
                }
            } else {
                SectionLabel("Em qual viagem")
                if (openTrips.isEmpty()) {
                    Text("Você ainda não tem viagens. A anotação fica guardada no país e aparece quando criar uma viagem para ele.", style = MaterialTheme.typography.bodySmall)
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    openTrips.forEach { t -> FilterPill("${app.delta.data.db.TripType.of(t.type).emoji} ${t.name}", tripId == t.id) { tripId = if (tripId == t.id) null else t.id } }
                }
                SectionLabel("Assunto")
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    researchTopics.forEach { t -> FilterPill(t, topic == t) { topic = t } }
                }
            }
            OutlinedTextField(note, { note = it }, label = { Text("Nota rápida (opcional)") }, modifier = Modifier.fillMaxWidth())
            Button(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val c = country
                    if (c == null && (asPlace || tripId == null)) return@Button context.toast(if (asPlace) "Escolha o país" else "Escolha a viagem ou o país")
                    scope.launch {
                        if (asPlace) {
                            val item = Item(
                                newId(), c!!.cca2, category = category, name = name.ifBlank { "Lugar salvo" }, city = city,
                                lat = lat, lng = lng, description = note, sourceUrl = url,
                            )
                            g.vault.saveItem(item)
                        } else {
                            g.vault.saveResearch(
                                Research(newId(), c?.cca2 ?: "", tripId = tripId, title = name.ifBlank { "Anotação" }, topic = topic, body = text, note = note, sourceUrl = url),
                            )
                        }
                        context.toast("Salvo")
                        ShareInbox.pending.value = null
                        val tid = tripId
                        when {
                            asPlace -> nav.navigate(Routes.country(c!!.cca2, 1)) { popUpTo(Routes.HOME) }
                            tid != null -> nav.navigate(Routes.trip(tid, TRIP_TAB_NOTES)) { popUpTo(Routes.HOME) }
                            else -> nav.navigate(Routes.HOME) { popUpTo(Routes.HOME) { inclusive = true } }
                        }
                    }
                },
            ) { Text(if (asPlace) "Salvar em Lugares" else "Salvar anotação") }
        }
    }
    if (picking) CountryPickerDialog(onDismiss = { picking = false }, onPick = { country = it; picking = false })
}
