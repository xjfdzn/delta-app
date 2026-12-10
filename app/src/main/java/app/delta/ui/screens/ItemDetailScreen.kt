package app.delta.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.delta.data.Dates
import app.delta.data.brl
import app.delta.data.db.Category
import app.delta.data.db.ItemStatus
import app.delta.data.money
import app.delta.data.newId
import app.delta.ui.Routes
import app.delta.ui.components.CategoryBadge
import app.delta.ui.components.CountryPickerDialog
import app.delta.ui.components.InfoCard
import app.delta.ui.components.KeyValue
import app.delta.ui.components.MapPoint
import app.delta.ui.components.OsmMap
import app.delta.ui.components.Pill
import app.delta.ui.components.itemStatusColors
import app.delta.ui.components.openUrl
import app.delta.ui.components.toast
import app.delta.ui.graph
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File

/** Tela 7: detalhe do item. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ItemDetailScreen(nav: NavController, id: String) {
    val g = graph()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val item by g.vault.vault.item(id).collectAsState(initial = null)
    val attachments by g.vault.vault.attachments(id).collectAsState(initial = emptyList())
    val rates by g.info.rates().collectAsState(initial = emptyList())
    val trips by g.vault.trips.trips().collectAsState(initial = emptyList())
    var menu by remember { mutableStateOf(false) }
    var visitedDialog by remember { mutableStateOf(false) }
    var tripDialog by remember { mutableStateOf(false) }
    var moveDialog by remember { mutableStateOf(false) }
    var flag by remember { mutableStateOf("") }
    LaunchedEffect(item?.cca2) { item?.let { flag = g.countries.byCode(it.cca2)?.flag ?: "" } }

    val i = item
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(i?.name ?: "", maxLines = 1) },
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
                actions = {
                    IconButton(onClick = { nav.navigate(Routes.itemEdit(id = id)) }) { Icon(Icons.Filled.Edit, "Editar") }
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Mais") }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem(text = { Text("Duplicar") }, onClick = {
                            menu = false
                            i?.let { scope.launch { g.vault.saveItem(it.copy(id = newId(), name = it.name + " (cópia)", createdAt = System.currentTimeMillis())) } }
                        })
                        DropdownMenuItem(text = { Text("Mover para outro país") }, onClick = { menu = false; moveDialog = true })
                        DropdownMenuItem(text = { Text("Excluir (vai para a lixeira)") }, onClick = {
                            menu = false
                            scope.launch {
                                g.vault.softDeleteItem(id)
                                context.toast("Item na lixeira por 30 dias")
                                nav.popBackStack()
                            }
                        })
                    }
                },
            )
        },
    ) { padding ->
        if (i == null) return@Scaffold
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val photos = attachments.filter { it.kind == "photo" }
            if (photos.isNotEmpty()) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    photos.forEach { p ->
                        AsyncImage(
                            model = File(p.path), contentDescription = p.caption.ifBlank { null },
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(220.dp, 160.dp).clip(RoundedCornerShape(12.dp)),
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CategoryBadge(i.category, 52)
                Column {
                    Text(i.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        listOfNotNull(Category.of(i.category).label, i.city.ifBlank { null }, flag.ifBlank { null }).joinToString(" · "),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(ItemStatus.of(i.status).label, itemStatusColors(i.status))
                if (i.priority > 0) Pill("★".repeat(i.priority), MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer)
                if (i.needsBooking) Pill("Precisa de reserva", MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer)
                i.tags.split(",").map { it.trim() }.filter { it.isNotBlank() }.forEach {
                    Pill("#$it", MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurface)
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (i.lat != null && i.lng != null) {
                    Button(onClick = {
                        val uri = Uri.parse("geo:${i.lat},${i.lng}?q=${i.lat},${i.lng}(${Uri.encode(i.name)})")
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                        } catch (_: Exception) {
                            context.openUrl("https://www.google.com/maps/search/?api=1&query=${i.lat},${i.lng}")
                        }
                    }) { Text("Como chegar") }
                } else if (i.address.isNotBlank() || i.name.isNotBlank()) {
                    Button(onClick = {
                        context.openUrl("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(listOf(i.name, i.city).joinToString(" ")))
                    }) { Text("Ver no Google Maps") }
                }
                OutlinedButton(onClick = { visitedDialog = true }) { Text(if (i.status == ItemStatus.VISITADO.key) "Editar visita" else "Marcar visitado") }
                OutlinedButton(onClick = { tripDialog = true }) { Text("Adicionar à viagem") }
                if (i.startDate != null) {
                    OutlinedButton(onClick = {
                        val start = Dates.toEpochMillisUtc(i.startDate) ?: return@OutlinedButton
                        val end = Dates.toEpochMillisUtc(i.endDate ?: i.startDate)?.plus(24 * 3600 * 1000L) ?: start
                        val intent = Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI)
                            .putExtra(CalendarContract.Events.TITLE, i.name)
                            .putExtra(CalendarContract.Events.EVENT_LOCATION, listOf(i.city, i.address).filter { it.isNotBlank() }.joinToString(", "))
                            .putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
                            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
                            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, end)
                        try {
                            context.startActivity(intent)
                        } catch (_: Exception) {
                            context.toast("Nenhum app de agenda encontrado")
                        }
                    }) { Text("Pôr na agenda") }
                }
            }

            if (i.description.isNotBlank()) InfoCard("Descrição") { Text(i.description) }

            InfoCard("Detalhes") {
                i.price?.let { p ->
                    val cur = i.priceCurrency
                    val rate = rates.firstOrNull { it.currency == cur }?.perBrl
                    KeyValue("Preço", "${cur ?: ""} ${p.money()}".trim() + (rate?.let { " ≈ ${(p / it).brl()}" } ?: ""))
                }
                i.durationMin?.let { KeyValue("Duração", if (it >= 60) "${it / 60}h${(it % 60).takeIf { m -> m > 0 }?.let { m -> " ${m}min" } ?: ""}" else "$it min") }
                if (i.hours.isNotBlank()) KeyValue("Horário", i.hours)
                if (i.startDate != null) {
                    KeyValue(
                        "Data",
                        Dates.range(i.startDate, i.endDate ?: i.startDate) + if (i.recurringYearly) " (todo ano)" else "",
                    )
                }
                if (i.address.isNotBlank()) KeyValue("Endereço", i.address)
                val labels = categoryExtras[i.category]?.toMap() ?: emptyMap()
                parseExtras(i.extras).forEach { (k, v) -> KeyValue(labels[k]?.substringBefore(" (") ?: k, v) }
                if (i.visitedAt != null) {
                    KeyValue("Visitado em", Dates.parse(i.visitedAt)?.let { Dates.full(it) } ?: i.visitedAt)
                    i.rating?.let { KeyValue("Nota", "★".repeat(it) + "☆".repeat(5 - it)) }
                    if (i.comment.isNotBlank()) Text(i.comment)
                }
            }

            val linkList = (i.links.lines() + listOfNotNull(i.sourceUrl)).map { it.trim() }.filter { it.startsWith("http") }.distinct()
            if (linkList.isNotEmpty()) {
                InfoCard("Links") {
                    linkList.forEach { l ->
                        Text(
                            l, color = MaterialTheme.colorScheme.primary, maxLines = 1,
                            modifier = Modifier.fillMaxWidth().clickable { context.openUrl(l) }.padding(vertical = 4.dp),
                        )
                    }
                }
            }

            if (i.lat != null && i.lng != null) {
                val gpx = attachments.filter { it.kind == "gpx" }.map { g.files.gpxPoints(it.path) }
                OsmMap(
                    points = listOf(MapPoint(i.id, i.lat, i.lng, i.name)),
                    lines = gpx,
                    modifier = Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(16.dp)),
                )
            }
        }
    }

    if (visitedDialog && i != null) {
        var rating by remember { mutableStateOf(i.rating ?: 0) }
        var comment by remember { mutableStateOf(i.comment) }
        var date by remember { mutableStateOf<String?>(i.visitedAt ?: Dates.today().toString()) }
        AlertDialog(
            onDismissRequest = { visitedDialog = false },
            title = { Text("Como foi?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    app.delta.ui.components.DateField("Data da visita", date, { date = it })
                    Row {
                        (1..5).forEach { n ->
                            Text(
                                if (rating >= n) "★" else "☆", style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable { rating = n }.padding(4.dp),
                            )
                        }
                    }
                    OutlinedTextField(comment, { comment = it }, label = { Text("Comentário") }, minLines = 2)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    visitedDialog = false
                    scope.launch { g.vault.markVisited(i.id, date ?: Dates.today().toString(), rating.takeIf { it > 0 }, comment) }
                }) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = { visitedDialog = false }) { Text("Cancelar") } },
        )
    }

    if (tripDialog && i != null) {
        val options = trips.filter { i.cca2 in it.countries.split(",") }
        AlertDialog(
            onDismissRequest = { tripDialog = false },
            title = { Text("Adicionar a qual dia?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (options.isEmpty()) Text("Nenhuma viagem inclui este país. Crie uma na aba Viagens.")
                    options.forEach { t ->
                        Text(t.name, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
                        if (Dates.parse(t.startDate) == null) {
                            Text("Essa viagem ainda não tem datas.", style = MaterialTheme.typography.bodySmall)
                        }
                        Dates.days(t.startDate, t.endDate).forEachIndexed { idx, d ->
                            Text(
                                "Dia ${idx + 1} · ${Dates.weekday(d)} ${Dates.short(d)}",
                                modifier = Modifier.fillMaxWidth().clickable {
                                    tripDialog = false
                                    scope.launch {
                                        g.vault.addToTrip(t.id, i.id, idx)
                                        context.toast("Adicionado ao dia ${idx + 1}")
                                    }
                                }.padding(vertical = 8.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { tripDialog = false }) { Text("Fechar") } },
        )
    }

    if (moveDialog && i != null) {
        CountryPickerDialog(title = "Mover para", onDismiss = { moveDialog = false }, onPick = { c ->
            moveDialog = false
            scope.launch { g.vault.saveItem(i.copy(cca2 = c.cca2)) }
        })
    }
}

fun parseExtras(json: String): List<Pair<String, String>> = try {
    val o = JSONObject(json)
    o.keys().asSequence().map { it to o.optString(it) }.filter { it.second.isNotBlank() }.toList()
} catch (_: Exception) {
    emptyList()
}
