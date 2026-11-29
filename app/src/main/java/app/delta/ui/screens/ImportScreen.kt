package app.delta.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import app.delta.data.Country
import app.delta.data.Geocoder
import app.delta.data.TakeoutImporter
import app.delta.data.TakeoutPlace
import app.delta.data.db.Category
import app.delta.data.db.Item
import app.delta.data.db.ItemStatus
import app.delta.data.newId
import app.delta.ui.Routes
import app.delta.ui.components.CountryPickerDialog
import app.delta.ui.components.toast
import app.delta.ui.graph
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Importa a lista "Quero viajar" exportada pelo Google Takeout (CSV). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportScreen(nav: NavController) {
    val g = graph()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var places by remember { mutableStateOf<List<TakeoutPlace>>(emptyList()) }
    var countries by remember { mutableStateOf<Map<String, Country>>(emptyMap()) }
    var progress by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var already by remember { mutableStateOf<Set<String>>(emptySet()) }
    var fixing by remember { mutableStateOf<TakeoutPlace?>(null) }
    var version by remember { mutableIntStateOf(0) }
    var fileName by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { countries = g.countries.all().associateBy { it.cca2 } }

    fun resolve(list: List<TakeoutPlace>) {
        scope.launch {
            already = withContext(Dispatchers.IO) { g.vault.vault.sourceUrls().toSet() }
            val todo = list.filter { it.url !in already && it.countryCode == null }
            var done = 0
            progress = 0 to todo.size
            for (p in todo) {
                try {
                    val r = withContext(Dispatchers.IO) {
                        if (p.lat != null && p.lng != null) Geocoder.reverse(p.lat!!, p.lng!!)
                        else Geocoder.search(p.title, limit = 1).firstOrNull()
                    }
                    if (r != null) {
                        p.countryCode = r.countryCode
                        p.city = r.city
                        if (p.lat == null) { p.lat = r.lat; p.lng = r.lng }
                    }
                } catch (_: Exception) {
                }
                done++
                progress = done to todo.size
                version++
            }
            progress = null
            selected = list.mapNotNull { it.countryCode }.toSet()
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        fileName = uri.lastPathSegment?.substringAfterLast('/') ?: "arquivo"
        val list = try { TakeoutImporter.parse(context, uri) } catch (e: Exception) { emptyList() }
        if (list.isEmpty()) {
            context.toast("Não encontrei lugares nesse arquivo")
        } else {
            places = list
            resolve(list)
        }
    }

    // `version` força a recomposição quando os lugares são resolvidos (campos mutáveis).
    val snapshot = remember(places, version, already) { places.filter { it.url.isBlank() || it.url !in already } }
    val byCountry = snapshot.filter { it.countryCode != null }.groupBy { it.countryCode!! }
    val unresolved = snapshot.filter { it.countryCode == null }
    val duplicates = places.size - snapshot.size

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Importar do Google Maps") },
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
            )
        },
        bottomBar = {
            if (places.isNotEmpty() && progress == null) {
                val n = byCountry.filterKeys { it in selected }.values.sumOf { it.size }
                Button(
                    onClick = {
                        scope.launch {
                            val items = byCountry.filterKeys { it in selected }.values.flatten().map { p ->
                                Item(
                                    id = newId(), cca2 = p.countryCode!!, category = Category.INBOX.key, name = p.title,
                                    description = p.note, city = p.city, lat = p.lat, lng = p.lng,
                                    status = ItemStatus.QUERO.key, sourceUrl = p.url.ifBlank { null },
                                )
                            }
                            items.map { it.cca2 }.distinct().forEach { g.vault.ensureCountry(it) }
                            g.vault.vault.upsertItems(items)
                            context.toast("${items.size} lugares importados")
                            nav.navigate(Routes.HOME) { popUpTo(Routes.HOME) { inclusive = true } }
                        }
                    },
                    enabled = n > 0,
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp).height(52.dp),
                ) { Text("Importar $n lugares de ${selected.intersect(byCountry.keys).size} países") }
            }
        },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("1. No computador ou celular, abra takeout.google.com, desmarque tudo e marque só \"Salvos\".")
                    Text("2. Baixe o arquivo e abra a pasta Salvos: cada lista vira um CSV (por exemplo \"Quero viajar.csv\").")
                    Text("3. Escolha o CSV aqui. O Delta separa os lugares por país.")
                    OutlinedButton(onClick = { picker.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*")) }) {
                        Text(if (places.isEmpty()) "Escolher arquivo CSV" else "Escolher outro arquivo")
                    }
                    if (fileName.isNotBlank()) Text("Arquivo: $fileName · ${places.size} lugares", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (duplicates > 0) Text("$duplicates já estavam no cofre e foram ignorados.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            progress?.let { (d, t) ->
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Localizando lugares no mapa: $d de $t")
                        LinearProgressIndicator(progress = { if (t == 0) 1f else d / t.toFloat() }, modifier = Modifier.fillMaxWidth())
                        Text("Leva cerca de 1 segundo por lugar (limite do serviço gratuito).", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (byCountry.isNotEmpty()) item { Text("Lugares por país", fontWeight = FontWeight.SemiBold) }
            items(byCountry.entries.sortedByDescending { it.value.size }.toList(), key = { it.key }) { (cc, list) ->
                val c = countries[cc]
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Checkbox(checked = cc in selected, onCheckedChange = { selected = if (it) selected + cc else selected - cc })
                        Text(c?.flag ?: "🏳️", fontSize = 24.sp)
                        Column(Modifier.weight(1f)) {
                            Text(c?.namePt ?: cc, fontWeight = FontWeight.SemiBold)
                            Text(list.take(3).joinToString(", ") { it.title }, maxLines = 1, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("${list.size}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (unresolved.isNotEmpty() && progress == null) {
                item {
                    Text("Sem país definido (${unresolved.size}) · toque para escolher", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
                }
                items(unresolved, key = { "u" + it.title + it.url }) { p ->
                    OutlinedCard(onClick = { fixing = p }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text(p.title, fontWeight = FontWeight.Medium)
                            if (p.note.isNotBlank()) Text(p.note, fontSize = 12.sp, maxLines = 2)
                        }
                    }
                }
            }
            item {
                Text(
                    "Os lugares entram como \"A classificar\" com status Quero ir. Depois você muda a categoria.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    fixing?.let { p ->
        CountryPickerDialog(title = p.title, onDismiss = { fixing = null }, onPick = { c ->
            p.countryCode = c.cca2
            selected = selected + c.cca2
            fixing = null
            version++
        })
    }
}
