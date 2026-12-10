package app.delta.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import app.delta.data.Country
import app.delta.data.Dates
import app.delta.data.InfoRepository
import app.delta.data.brl
import app.delta.data.daysPerCountry
import app.delta.data.whenLabel
import app.delta.data.db.TripType
import app.delta.data.db.Category
import app.delta.data.db.Item
import app.delta.data.db.ItemStatus
import app.delta.data.db.Trip
import app.delta.data.db.TripEntry
import app.delta.ui.Routes
import app.delta.ui.components.CategoryBadge
import app.delta.ui.components.EmptyState
import app.delta.ui.components.InfoCard
import app.delta.ui.components.KeyValue
import app.delta.ui.components.SectionLabel
import app.delta.ui.components.normalizedForSearch
import app.delta.ui.components.shareText
import app.delta.ui.graph
import app.delta.widget.NextTripWidget
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

data class CheckItem(val text: String, val done: Boolean)

private fun parseChecklist(json: String): List<CheckItem> = try {
    val a = JSONArray(json)
    List(a.length()) { a.getJSONObject(it).let { o -> CheckItem(o.optString("t"), o.optBoolean("d")) } }
} catch (_: Exception) {
    emptyList()
}

private fun checklistJson(list: List<CheckItem>): String =
    JSONArray(list.map { JSONObject().put("t", it.text).put("d", it.done) }).toString()

private fun fmtDuration(min: Int): String = when {
    min <= 0 -> ""
    min < 60 -> "${min}min"
    min % 60 == 0 -> "${min / 60}h"
    else -> "${min / 60}h${(min % 60).toString().padStart(2, '0')}"
}

/** Tela da viagem: roteiro, lugares, países, anotações, checklist e orçamento. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripScreen(nav: NavController, id: String, initialTab: Int = 0) {
    val g = graph()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val trip by g.vault.trips.trip(id).collectAsState(initial = null)
    val entries by g.vault.trips.entries(id).collectAsState(initial = emptyList())
    val allItems by g.vault.vault.allItems().collectAsState(initial = emptyList())
    val rates by g.info.rates().collectAsState(initial = emptyList())
    var countries by remember { mutableStateOf<Map<String, Country>>(emptyMap()) }
    var holidays by remember { mutableStateOf<Map<String, List<String>>>(emptyMap()) }
    var tab by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(initialTab) }
    var addToDay by remember { mutableStateOf<Int?>(null) }
    var moving by remember { mutableStateOf<TripEntry?>(null) }
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { countries = g.countries.all().associateBy { it.cca2 } }

    val t = trip
    if (t == null) {
        Scaffold(topBar = {
            TopAppBar(title = { Text("Viagem") }, navigationIcon = {
                IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") }
            })
        }) { pad -> EmptyState("Viagem não encontrada", "Ela pode ter sido apagada.", Modifier.padding(pad)) }
        return
    }
    val codes = t.countries.split(",").filter { it.isNotBlank() }
    val days = Dates.days(t.startDate, t.endDate)
    // Em qual país cada dia cai, pelos dias informados para cada país na ordem da rota.
    val perCountry = t.daysPerCountry()
    val dayCountry: List<String?> = if (codes.size > 1 && perCountry.isNotEmpty()) {
        codes.flatMap { c -> List(perCountry[c] ?: 0) { c } }.let { l -> days.indices.map { l.getOrNull(it) } }
    } else {
        days.map { codes.singleOrNull() }
    }
    val itemsById = allItems.associateBy { it.id }
    val rateMap = rates.associate { it.currency to it.perBrl }
    fun toBrl(i: Item): Double? {
        val p = i.price ?: return null
        val cur = i.priceCurrency ?: return p
        if (cur == "BRL") return p
        return rateMap[cur]?.let { p / it }
    }

    LaunchedEffect(t.countries, t.startDate, t.endDate) {
        val years = days.map { it.year }.distinct()
        val map = mutableMapOf<String, MutableList<String>>()
        for (c in codes) for (y in years) {
            g.info.holidays(c, y).forEach { (date, name) ->
                map.getOrPut(date) { mutableListOf() } += if (codes.size > 1) "${countries[c]?.flag ?: c} $name" else name
            }
        }
        holidays = map
    }

    fun saveChecklist(list: List<CheckItem>) {
        scope.launch { g.vault.trips.upsertTrip(t.copy(checklist = checklistJson(list), updatedAt = System.currentTimeMillis())) }
    }

    fun itineraryText(): String = buildString {
        appendLine("✈ ${t.name} · ${t.whenLabel()}")
        days.forEachIndexed { i, d ->
            appendLine()
            appendLine("Dia ${i + 1} · ${Dates.weekday(d)}, ${Dates.short(d)}")
            entries.filter { it.day == i }.forEach { e ->
                val it = itemsById[e.itemId] ?: return@forEach
                appendLine("• " + listOf(e.time, it.name, it.city).filter { s -> s.isNotBlank() }.joinToString(" · "))
            }
        }
        appendLine()
        append("Planejado no Delta")
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(t.name, maxLines = 1)
                        Text(
                            "${TripType.of(t.type).emoji} " + codes.joinToString(" ") { countries[it]?.flag ?: it } + "  " + t.whenLabel(),
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
                actions = {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Mais") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Editar viagem") }, onClick = { menu = false; nav.navigate(Routes.tripEdit(t.id)) })
                        DropdownMenuItem(text = { Text("Compartilhar roteiro") }, onClick = { menu = false; context.shareText(itineraryText(), t.name) })
                        DropdownMenuItem(text = { Text("Apagar viagem") }, onClick = { menu = false; confirmDelete = true })
                    }
                },
            )
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            ScrollableTabRow(selectedTabIndex = tab, edgePadding = 12.dp) {
                listOf("Roteiro", "Lugares", "Países", "Anotações", "Checklist", "Orçamento").forEachIndexed { i, label ->
                    Tab(selected = tab == i, onClick = { tab = i }, text = { Text(label) })
                }
            }
            when (tab) {
                0 -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (days.isEmpty()) {
                        item {
                            EmptyState("Sem datas ainda", "Quando definir as datas, o roteiro aparece aqui dia a dia. Enquanto isso, escolha os lugares na aba Lugares.")
                        }
                        item {
                            Button(onClick = { nav.navigate(Routes.tripEdit(t.id)) }, modifier = Modifier.fillMaxWidth()) { Text("Definir datas") }
                        }
                    } else item {
                        val d = Dates.daysUntil(t.startDate) ?: 0
                        val end = Dates.daysUntil(t.endDate) ?: 0
                        Text(
                            when {
                                d > 1 -> "Faltam $d dias · ${days.size} dias de viagem"
                                d == 1L -> "É amanhã! · ${days.size} dias de viagem"
                                end >= 0 -> "Em viagem · dia ${days.indexOf(Dates.today()) + 1} de ${days.size}"
                                else -> "Viagem concluída"
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    days.forEachIndexed { i, date ->
                        val dayEntries = entries.filter { it.day == i }.sortedBy { it.position }
                        val dayItems = dayEntries.mapNotNull { itemsById[it.itemId] }
                        val minutes = dayItems.sumOf { it.durationMin ?: 0 }
                        val cost = dayItems.mapNotNull { toBrl(it) }.sum()
                        item(key = "day$i") {
                            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    val dc = dayCountry.getOrNull(i)?.takeIf { codes.size > 1 }
                                    Text(
                                        "Dia ${i + 1} · ${Dates.weekday(date)}, ${Dates.short(date)}" + (dc?.let { "  ${countries[it]?.flag ?: it}" } ?: ""),
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    val totals = listOf(fmtDuration(minutes), if (cost > 0) "≈ ${cost.brl()}" else "").filter { it.isNotBlank() }
                                    if (totals.isNotEmpty()) Text(totals.joinToString(" · "), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (minutes > 10 * 60) Text("Dia cheio: mais de 10 horas de atividades", fontSize = 12.sp, color = Color(0xFFC2410C))
                                }
                                IconButton(onClick = { addToDay = i }) { Icon(Icons.Filled.Add, "Adicionar ao dia") }
                            }
                            holidays[date.toString()]?.let { names ->
                                Text("Feriado: ${names.joinToString(", ")} · lojas e museus podem fechar", fontSize = 12.sp, color = Color(0xFFC2410C))
                            }
                        }
                        if (dayEntries.isEmpty()) {
                            item(key = "empty$i") {
                                Text("Nada planejado. Toque em + para escolher dos seus lugares.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        items(dayEntries, key = { it.id }) { e ->
                            val it = itemsById[e.itemId]
                            EntryRow(
                                entry = e,
                                item = it,
                                date = date,
                                onOpen = { if (it != null) nav.navigate(Routes.item(it.id)) },
                                onUp = { scope.launch { g.vault.moveEntry(t.id, e, -1) } },
                                onDown = { scope.launch { g.vault.moveEntry(t.id, e, +1) } },
                                onMove = { moving = e },
                                onRemove = { scope.launch { g.vault.removeEntry(e); NextTripWidget.updateAll(context) } },
                                onTime = { time -> scope.launch { g.vault.trips.upsertEntry(e.copy(time = time)) } },
                            )
                        }
                    }
                    item { Spacer(Modifier.height(32.dp)) }
                }
                1 -> TripPlacesTab(
                    nav, t, codes, countries,
                    allItems.filter { it.cca2 in codes && it.status != ItemStatus.DESCARTADO.key },
                    entries, days,
                ) { item, day ->
                    scope.launch {
                        g.vault.addToTrip(t.id, item.id, day)
                        NextTripWidget.updateAll(context)
                    }
                }
                2 -> TripCountriesTab(nav, t, codes, countries, rates)
                3 -> TripNotesTab(nav, t, countries)
                4 -> ChecklistTab(t, codes, countries, entries.mapNotNull { itemsById[it.itemId] }, ::saveChecklist)
                else -> BudgetTab(t, entries.mapNotNull { itemsById[it.itemId] }, days.size, ::toBrl)
            }
        }
    }

    addToDay?.let { day ->
        AddItemDialog(
            candidates = allItems.filter { it.cca2 in codes && it.status != ItemStatus.DESCARTADO.key },
            preferCountry = dayCountry.getOrNull(day),
            scheduled = entries.map { it.itemId }.toSet(),
            countries = countries,
            title = "Dia ${day + 1} · ${Dates.short(days[day])}",
            onDismiss = { addToDay = null },
            onPick = { item ->
                scope.launch {
                    g.vault.addToTrip(t.id, item.id, day)
                    NextTripWidget.updateAll(context)
                }
            },
        )
    }
    moving?.let { e ->
        AlertDialog(
            onDismissRequest = { moving = null },
            title = { Text("Mover para qual dia?") },
            text = {
                LazyColumn {
                    items(days.indices.toList()) { i ->
                        Text(
                            "Dia ${i + 1} · ${Dates.weekday(days[i])}, ${Dates.short(days[i])}",
                            fontWeight = if (i == e.day) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.fillMaxWidth().clickable {
                                moving = null
                                scope.launch { g.vault.moveEntryToDay(t.id, e, i) }
                            }.padding(vertical = 12.dp),
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { moving = null }) { Text("Cancelar") } },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Apagar \"${t.name}\"?") },
            text = { Text("O roteiro é apagado. Os itens continuam no cofre.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        g.vault.deleteTrip(t.id)
                        NextTripWidget.updateAll(context)
                        nav.popBackStack()
                    }
                }) { Text("Apagar") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun EntryRow(
    entry: TripEntry,
    item: Item?,
    date: LocalDate,
    onOpen: () -> Unit,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onMove: () -> Unit,
    onRemove: () -> Unit,
    onTime: (String) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    var editTime by remember { mutableStateOf(false) }
    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Row(Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CategoryBadge(item?.category ?: Category.INBOX.key, size = 40)
            Column(Modifier.weight(1f)) {
                Text(
                    (if (entry.time.isNotBlank()) entry.time + "  " else "") + (item?.name ?: "Item apagado"),
                    fontWeight = FontWeight.Medium,
                    textDecoration = if (item?.status == ItemStatus.VISITADO.key) TextDecoration.LineThrough else null,
                )
                val sub = listOfNotNull(
                    item?.city?.ifBlank { null },
                    item?.durationMin?.let { fmtDuration(it) }?.ifBlank { null },
                    if (item?.needsBooking == true) "precisa reserva" else null,
                ).joinToString(" · ")
                if (sub.isNotBlank()) Text(sub, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                // Evento fora da data do dia
                val s = Dates.parse(item?.startDate)
                if (s != null) {
                    val e = Dates.parse(item?.endDate) ?: s
                    val y = date.year
                    val (ss, ee) = if (item?.recurringYearly == true) s.withYear(y) to e.withYear(y) else s to e
                    if (date.isBefore(ss) || date.isAfter(ee)) {
                        Text("Atenção: acontece ${Dates.short(ss)}${if (ee != ss) " a ${Dates.short(ee)}" else ""}", fontSize = 12.sp, color = Color(0xFFC2410C))
                    }
                }
            }
            Column {
                Text("▲", modifier = Modifier.clickable(onClick = onUp).padding(horizontal = 10.dp, vertical = 2.dp))
                Text("▼", modifier = Modifier.clickable(onClick = onDown).padding(horizontal = 10.dp, vertical = 2.dp))
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Opções") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Definir horário") }, onClick = { menu = false; editTime = true })
                    DropdownMenuItem(text = { Text("Mover para outro dia") }, onClick = { menu = false; onMove() })
                    DropdownMenuItem(text = { Text("Tirar do roteiro") }, onClick = { menu = false; onRemove() })
                }
            }
        }
    }
    if (editTime) {
        var v by remember { mutableStateOf(entry.time) }
        AlertDialog(
            onDismissRequest = { editTime = false },
            title = { Text("Horário") },
            text = { OutlinedTextField(v, { v = it.take(5) }, placeholder = { Text("09:30") }, singleLine = true) },
            confirmButton = { TextButton(onClick = { editTime = false; onTime(v.trim()) }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { editTime = false; onTime("") }) { Text("Sem horário") } },
        )
    }
}

@Composable
private fun AddItemDialog(
    candidates: List<Item>,
    scheduled: Set<String>,
    countries: Map<String, Country>,
    preferCountry: String? = null,
    title: String,
    onDismiss: () -> Unit,
    onPick: (Item) -> Unit,
) {
    var q by remember { mutableStateOf("") }
    var added by remember { mutableStateOf<Set<String>>(emptySet()) }
    val n = q.normalizedForSearch()
    val list = candidates
        .filter { n.isBlank() || "${it.name} ${it.city}".normalizedForSearch().contains(n) }
        .sortedWith(compareBy<Item>({ it.id in scheduled }, { it.cca2 != preferCountry }, { -it.priority }, { it.city }, { it.name }))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(q, { q = it }, placeholder = { Text("Buscar no cofre") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (list.isEmpty()) Text("Nenhum item do cofre desses países. Salve lugares primeiro.")
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(list, key = { it.id }) { it ->
                        val done = it.id in added
                        Row(
                            Modifier.fillMaxWidth().clickable(enabled = !done) { added = added + it.id; onPick(it) }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CategoryBadge(it.category, size = 32)
                            Column(Modifier.weight(1f)) {
                                Text(it.name, fontWeight = FontWeight.Medium, maxLines = 1)
                                Text(
                                    listOfNotNull(
                                        countries[it.cca2]?.flag, it.city.ifBlank { null },
                                        if (it.id in scheduled) "já no roteiro" else null,
                                    ).joinToString(" · "),
                                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (done) Text("✓", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Pronto") } },
    )
}

@Composable
private fun ChecklistTab(t: Trip, codes: List<String>, countries: Map<String, Country>, items: List<Item>, save: (List<CheckItem>) -> Unit) {
    val g = graph()
    val scope = rememberCoroutineScope()
    val list = parseChecklist(t.checklist)
    var newText by remember { mutableStateOf("") }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (list.isEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Comece com uma lista sugerida a partir dos países e do roteiro.")
                    Button(onClick = {
                        scope.launch {
                            val out = mutableListOf(
                                "Passaporte válido por pelo menos 6 meses",
                                "Seguro viagem",
                                "Cartão internacional e avisar o banco",
                                "Chip ou eSIM de dados",
                                "Baixar mapas offline",
                                "Cópia digital dos documentos",
                            )
                            for (c in codes) {
                                val name = countries[c]?.namePt ?: c
                                val visa = g.info.valueOf(c, InfoRepository.KEY_VISA)
                                if (visa != null) {
                                    val raw = try { JSONObject(visa).optString("raw", visa) } catch (_: Exception) { visa }
                                    val label = InfoRepository.visaLabel(raw)
                                    if (!label.startsWith("Isento") && !label.startsWith("Seu")) out += "$name: $label"
                                }
                                val energy = g.info.valueOf(c, InfoRepository.KEY_ENERGY)
                                val plugs = try {
                                    JSONObject(energy ?: "{}").optJSONArray("plugs")?.let { a -> List(a.length()) { a.getString(it) } } ?: emptyList()
                                } catch (_: Exception) {
                                    emptyList()
                                }
                                val ok = plugs.any { p -> listOf("Type C", "Type N", "tipo C", "tipo N", "Europlug").any { p.contains(it, true) } }
                                if (plugs.isNotEmpty() && !ok) out += "Adaptador de tomada para $name (${plugs.joinToString()})"
                                countries[c]?.currencies?.firstOrNull()?.let { out += "Um pouco de dinheiro em ${it.code} (${it.name})" }
                            }
                            items.filter { it.needsBooking }.forEach { out += "Reservar: ${it.name}" }
                            save(out.distinct().map { CheckItem(it, false) })
                        }
                    }) { Text("Gerar checklist") }
                }
            }
        } else {
            item { Text("${list.count { it.done }} de ${list.size} prontos", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        items(list.indices.toList()) { i ->
            val c = list[i]
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = c.done, onCheckedChange = { v -> save(list.toMutableList().also { it[i] = c.copy(done = v) }) })
                Text(
                    c.text, Modifier.weight(1f),
                    textDecoration = if (c.done) TextDecoration.LineThrough else null,
                    color = if (c.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                )
                TextButton(onClick = { save(list.toMutableList().also { it.removeAt(i) }) }) { Text("✕") }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                OutlinedTextField(newText, { newText = it }, placeholder = { Text("Novo item") }, singleLine = true, modifier = Modifier.weight(1f))
                Button(onClick = {
                    if (newText.isNotBlank()) {
                        save(list + CheckItem(newText.trim(), false))
                        newText = ""
                    }
                }) { Text("Adicionar") }
            }
        }
    }
}

@Composable
private fun BudgetTab(t: Trip, items: List<Item>, dayCount: Int, toBrl: (Item) -> Double?) {
    val priced = items.mapNotNull { i -> toBrl(i)?.let { i to it } }
    val total = priced.sumOf { it.second }
    val unknown = items.filter { it.price != null && toBrl(it) == null }
    val noPrice = items.count { it.price == null }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        t.budget?.let { b ->
            item {
                InfoCard("Orçamento previsto") {
                    KeyValue("Previsto", b.brl())
                    KeyValue("Atividades do roteiro", total.brl())
                    KeyValue("Sobra para o resto", (b - total).brl())
                    if (dayCount > 0) KeyValue("Previsto por dia", (b / dayCount).brl())
                }
            }
        }
        item {
            InfoCard("Atividades do roteiro") {
                KeyValue("Total estimado", if (total > 0) total.brl() else "—")
                if (dayCount > 0 && total > 0) KeyValue("Por dia", (total / dayCount).brl())
                KeyValue("Itens com preço", "${priced.size} de ${items.size}")
                if (noPrice > 0) Text("$noPrice itens sem preço não entram na conta.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (unknown.isNotEmpty()) Text("Sem cotação para: ${unknown.mapNotNull { it.priceCurrency }.distinct().joinToString()}", fontSize = 12.sp, color = Color(0xFFC2410C))
            }
        }
        val byCat = priced.groupBy { Category.of(it.first.category) }.mapValues { e -> e.value.sumOf { it.second } }
        if (byCat.isNotEmpty()) {
            item { SectionLabel("Por categoria") }
            items(byCat.entries.sortedByDescending { it.value }.toList()) { (cat, v) ->
                Row(Modifier.fillMaxWidth()) {
                    Text("${cat.emoji} ${cat.label}", Modifier.weight(1f))
                    Text(v.brl(), fontWeight = FontWeight.Medium)
                }
            }
        }
        item {
            Text(
                "Valores convertidos para reais com o câmbio do dia salvo no app. Hospedagem e passagens entram se você salvá-las como itens com preço.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
