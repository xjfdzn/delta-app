package app.delta.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.delta.data.Country
import app.delta.data.Dates
import app.delta.data.db.Trip
import app.delta.data.newId
import app.delta.ui.Routes
import app.delta.ui.components.CountryPickerDialog
import app.delta.ui.components.DateField
import app.delta.ui.components.SectionLabel
import app.delta.ui.components.toast
import app.delta.ui.graph
import kotlinx.coroutines.launch

/** Criar ou editar uma viagem (nome, datas e países). */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TripEditScreen(nav: NavController, id: String, cca2: String) {
    val g = graph()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var original by remember { mutableStateOf<Trip?>(null) }
    var name by remember { mutableStateOf("") }
    var start by remember { mutableStateOf<String?>(null) }
    var end by remember { mutableStateOf<String?>(null) }
    var codes by remember { mutableStateOf(if (cca2.isBlank()) emptyList() else listOf(cca2)) }
    var all by remember { mutableStateOf<Map<String, Country>>(emptyMap()) }
    var picking by remember { mutableStateOf(false) }
    val vaultCountries by g.vault.vault.countries().collectAsState(initial = emptyList())

    LaunchedEffect(id) {
        all = g.countries.all().associateBy { it.cca2 }
        if (id.isNotBlank()) {
            g.vault.trips.tripNow(id)?.let { t ->
                original = t
                name = t.name; start = t.startDate; end = t.endDate
                codes = t.countries.split(",").filter { it.isNotBlank() }
            }
        } else if (cca2.isNotBlank() && name.isBlank()) {
            name = all[cca2]?.namePt ?: ""
        }
    }

    fun save() {
        val s = start
        val e = end ?: start
        when {
            name.isBlank() -> return context.toast("Dê um nome para a viagem")
            s == null || e == null -> return context.toast("Escolha as datas")
            e < s -> return context.toast("A volta é antes da ida")
            codes.isEmpty() -> return context.toast("Escolha pelo menos um país")
        }
        val t = (original ?: Trip(newId(), name, s!!, e!!, "")).copy(
            name = name.trim(), startDate = s!!, endDate = e!!, countries = codes.joinToString(","),
        )
        scope.launch {
            // Se a viagem ficou mais curta, entradas de dias que não existem mais vão para o último dia.
            val lastDay = Dates.days(t.startDate, t.endDate).size - 1
            g.vault.trips.entriesNow(t.id).filter { it.day > lastDay }.forEach { g.vault.moveEntryToDay(t.id, it, lastDay) }
            g.vault.saveTrip(t)
            nav.popBackStack()
            if (original == null) nav.navigate(Routes.trip(t.id))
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
            OutlinedTextField(name, { name = it }, label = { Text("Nome") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DateField("Ida", start, { start = it; if (end == null || (it != null && end!! < it)) end = it }, Modifier.weight(1f))
                DateField("Volta", end, { end = it }, Modifier.weight(1f))
            }
            if (start != null && end != null) {
                Text("${Dates.days(start!!, end!!).size} dias", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            SectionLabel("Países")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                codes.forEach { c ->
                    InputChip(
                        selected = true, onClick = { codes = codes - c },
                        label = { Text("${all[c]?.flag ?: ""} ${all[c]?.namePt ?: c}  ✕") },
                    )
                }
                AssistChip(onClick = { picking = true }, label = { Text("+ País") })
            }
            val suggestions = vaultCountries.map { it.cca2 }.filter { it !in codes }.take(8)
            if (suggestions.isNotEmpty()) {
                Text("Do seu cofre", color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    suggestions.forEach { c ->
                        SuggestionChip(onClick = { codes = codes + c }, label = { Text("${all[c]?.flag ?: ""} ${all[c]?.namePt ?: c}") })
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Os países da viagem passam para \"Viagem marcada\". Itens do cofre entram no roteiro pela tela da viagem.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
    if (picking) {
        CountryPickerDialog(onDismiss = { picking = false }, onPick = { c ->
            if (c.cca2 !in codes) codes = codes + c.cca2
            picking = false
        })
    }
}
