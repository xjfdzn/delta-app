package app.delta.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import app.delta.data.Country
import app.delta.data.Dates
import app.delta.data.countryCodes
import app.delta.data.daysJson
import app.delta.data.daysPerCountry
import app.delta.data.db.Trip
import app.delta.data.db.TripStage
import app.delta.data.db.TripType
import app.delta.data.newId
import app.delta.ui.Routes
import app.delta.ui.components.CountryPickerDialog
import app.delta.ui.components.DateField
import app.delta.ui.components.FilterPill
import app.delta.ui.components.SectionLabel
import app.delta.ui.components.toast
import app.delta.ui.graph
import kotlinx.coroutines.launch

/** Nova viagem ou edição: tipo, países na ordem da rota, datas (opcionais) e orçamento. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TripEditScreen(nav: NavController, id: String, cca2: String) {
    val g = graph()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var original by remember { mutableStateOf<Trip?>(null) }
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(TripType.UNICO.key) }
    var stage by remember { mutableStateOf(TripStage.PLANEJANDO.key) }
    var start by remember { mutableStateOf<String?>(null) }
    var end by remember { mutableStateOf<String?>(null) }
    var codes by remember { mutableStateOf(if (cca2.isBlank()) emptyList() else listOf(cca2)) }
    var days by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var budget by remember { mutableStateOf("") }
    var companions by remember { mutableStateOf("") }
    var all by remember { mutableStateOf<Map<String, Country>>(emptyMap()) }
    var picking by remember { mutableStateOf(false) }
    var nameTouched by remember { mutableStateOf(false) }
    val vaultCountries by g.vault.vault.countries().collectAsState(initial = emptyList())

    LaunchedEffect(id) {
        all = g.countries.all().associateBy { it.cca2 }
        if (id.isNotBlank()) {
            g.vault.trips.tripNow(id)?.let { t ->
                original = t
                name = t.name; type = t.type; stage = t.stage
                start = t.startDate.ifBlank { null }; end = t.endDate.ifBlank { null }
                codes = t.countryCodes(); days = t.daysPerCountry()
                budget = t.budget?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: ""
                companions = t.companions
                nameTouched = true
            }
        }
    }
    // Sugere um nome enquanto a pessoa não escreveu o dela.
    LaunchedEffect(codes, type, start, all) {
        if (nameTouched || all.isEmpty()) return@LaunchedEffect
        val year = Dates.parse(start)?.year?.let { " $it" } ?: ""
        name = when {
            codes.isEmpty() -> ""
            type == TripType.MOCHILAO.key -> "Mochilão" + (if (codes.size == 1) " ${all[codes[0]]?.namePt}" else "") + year
            codes.size == 1 -> (all[codes[0]]?.namePt ?: "") + year
            codes.all { all[it]?.region == "Europa" } -> "Eurotrip$year"
            else -> codes.take(3).joinToString(", ") { all[it]?.namePt ?: it } + year
        }
    }

    val isSingleType = type == TripType.UNICO.key || type == TripType.BATEVOLTA.key
    val totalDays = if (start != null) Dates.days(start!!, end ?: start!!).size else 0

    fun save() {
        val s = start
        val e = end ?: start
        when {
            codes.isEmpty() -> return context.toast("Escolha pelo menos um país")
            name.isBlank() -> return context.toast("Dê um nome para a viagem")
            s != null && e != null && e < s -> return context.toast("A volta é antes da ida")
        }
        val t = (original ?: Trip(newId(), name, "", "", "")).copy(
            name = name.trim(), startDate = s ?: "", endDate = e ?: "", countries = codes.joinToString(","),
            type = type, stage = if (s == null && stage == TripStage.MARCADA.key) TripStage.PLANEJANDO.key else stage,
            countryDays = daysJson(days.filterKeys { it in codes }),
            budget = budget.replace(",", ".").toDoubleOrNull(), companions = companions.trim(),
        )
        scope.launch {
            // Se a viagem ficou mais curta, entradas de dias que não existem mais vão para o último dia.
            val lastDay = Dates.days(t.startDate, t.endDate).size - 1
            if (lastDay >= 0) g.vault.trips.entriesNow(t.id).filter { it.day > lastDay }.forEach { g.vault.moveEntryToDay(t.id, it, lastDay) }
            g.vault.saveTrip(t)
            nav.popBackStack()
            if (original == null) nav.navigate(Routes.trip(t.id, app.delta.ui.TRIP_TAB_PLACES))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (id.isBlank()) "Nova viagem" else "Editar viagem") },
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
                actions = { TextButton(onClick = { save() }) { Text("Salvar") } },
            )
        },
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionLabel("Tipo de viagem")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TripType.entries.forEach { t ->
                    FilterPill("${t.emoji} ${t.label}", type == t.key) {
                        type = t.key
                        if ((t == TripType.UNICO || t == TripType.BATEVOLTA) && codes.size > 1) codes = codes.take(1)
                    }
                }
            }

            SectionLabel(if (isSingleType) "País" else "Países, na ordem da rota")
            codes.forEachIndexed { i, c ->
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (!isSingleType) Text("${i + 1}.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(24.dp))
                        Text(all[c]?.flag ?: "", fontSize = 22.sp)
                        Text("  " + (all[c]?.namePt ?: c), fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        if (!isSingleType) {
                            OutlinedTextField(
                                value = days[c]?.toString() ?: "",
                                onValueChange = { v -> days = days + (c to (v.filter { it.isDigit() }.take(3).toIntOrNull() ?: 0)) },
                                placeholder = { Text("dias", fontSize = 12.sp) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.width(72.dp),
                            )
                            Column {
                                Text("▲", Modifier.clickable(enabled = i > 0) { codes = codes.toMutableList().also { l -> l.add(i - 1, l.removeAt(i)) } }.padding(horizontal = 8.dp))
                                Text("▼", Modifier.clickable(enabled = i < codes.size - 1) { codes = codes.toMutableList().also { l -> l.add(i + 1, l.removeAt(i)) } }.padding(horizontal = 8.dp))
                            }
                        }
                        TextButton(onClick = { codes = codes - c }) { Text("✕") }
                    }
                }
            }
            if (!isSingleType || codes.isEmpty()) {
                OutlinedButton(onClick = { picking = true }) { Text(if (codes.isEmpty()) "Escolher país" else "+ Adicionar país") }
                val suggestions = vaultCountries.map { it.cca2 }.filter { it !in codes }.take(8)
                if (suggestions.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        suggestions.forEach { c ->
                            SuggestionChip(
                                onClick = { codes = if (isSingleType) listOf(c) else codes + c },
                                label = { Text("${all[c]?.flag ?: ""} ${all[c]?.namePt ?: c}") },
                            )
                        }
                    }
                }
            }
            if (!isSingleType && totalDays > 0 && days.filterKeys { it in codes }.values.sum() > 0) {
                val sum = days.filterKeys { it in codes }.values.sum()
                Text(
                    "$sum de $totalDays dias distribuídos",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (sum > totalDays) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            SectionLabel("Quando")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DateField("Ida", start, { start = it; if (end == null || (it != null && end!! < it)) end = it }, Modifier.weight(1f))
                if (type != TripType.BATEVOLTA.key) DateField("Volta", end, { end = it }, Modifier.weight(1f))
            }
            Text(
                if (start == null) "Sem data por enquanto: a viagem fica como ideia ou em planejamento." else "$totalDays ${if (totalDays == 1) "dia" else "dias"}",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (start != null) TextButton(onClick = { start = null; end = null }) { Text("Tirar as datas") }

            SectionLabel("Fase")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TripStage.entries.forEach { st ->
                    FilterPill(st.label, stage == st.key) { stage = st.key }
                }
            }
            if (stage == TripStage.MARCADA.key && start == null) {
                Text("Para marcar a viagem, escolha as datas.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            SectionLabel("Detalhes")
            OutlinedTextField(name, { name = it; nameTouched = true }, label = { Text("Nome da viagem") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                budget, { budget = it.filter { ch -> ch.isDigit() || ch == ',' || ch == '.' } },
                label = { Text("Orçamento previsto (R$, opcional)") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(companions, { companions = it }, label = { Text("Com quem (opcional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(onClick = { save() }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(if (id.isBlank()) "Criar viagem" else "Salvar") }
            Spacer(Modifier.height(24.dp))
        }
    }
    if (picking) {
        CountryPickerDialog(onDismiss = { picking = false }, onPick = { c ->
            codes = if (isSingleType) listOf(c.cca2) else if (c.cca2 !in codes) codes + c.cca2 else codes
            picking = false
        })
    }
}
