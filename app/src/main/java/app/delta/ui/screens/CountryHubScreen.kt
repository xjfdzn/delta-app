package app.delta.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import app.delta.data.Country
import app.delta.data.db.Category
import app.delta.data.db.CountryStatus
import app.delta.ui.components.Pill
import app.delta.ui.components.countryStatusColors
import app.delta.ui.components.shareText
import app.delta.ui.graph
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Tela 3: Painel do país com as abas Ficha, Cofre, Pesquisas, Mapa e Viagens. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CountryHubScreen(nav: NavController, cca2: String, initialTab: Int) {
    val g = graph()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var country by remember { mutableStateOf<Country?>(null) }
    val vc by g.vault.vault.country(cca2).collectAsState(initial = null)
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    var menu by remember { mutableStateOf(false) }
    var statusMenu by remember { mutableStateOf(false) }
    var notesOpen by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf(false) }
    LaunchedEffect(cca2) {
        country = g.countries.byCode(cca2)
        g.vault.ensureCountry(cca2)
    }
    val tabs = listOf("Ficha", "Cofre", "Pesquisas", "Mapa", "Viagens")

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(country?.flag ?: "", fontSize = 26.sp)
                        Text("  " + (country?.namePt ?: cca2), fontWeight = FontWeight.Bold)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") }
                },
                actions = {
                    vc?.let { v ->
                        Box {
                            Pill(
                                CountryStatus.of(v.status).label,
                                countryStatusColors(v.status),
                                Modifier.clickable { statusMenu = true },
                            )
                            DropdownMenu(expanded = statusMenu, onDismissRequest = { statusMenu = false }) {
                                CountryStatus.entries.forEach { s ->
                                    DropdownMenuItem(text = { Text(s.label) }, onClick = {
                                        statusMenu = false
                                        scope.launch { g.vault.vault.upsertCountry(v.copy(status = s.key, updatedAt = System.currentTimeMillis())) }
                                    })
                                }
                            }
                        }
                    }
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Mais") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        val v = vc
                        if (v != null) {
                            DropdownMenuItem(text = { Text(if (v.pinned) "Desafixar do topo" else "Fixar no topo") }, onClick = {
                                menu = false
                                scope.launch { g.vault.vault.upsertCountry(v.copy(pinned = !v.pinned)) }
                            })
                            DropdownMenuItem(text = { Text(if (v.archived) "Desarquivar" else "Arquivar") }, onClick = {
                                menu = false
                                scope.launch { g.vault.vault.upsertCountry(v.copy(archived = !v.archived)) }
                            })
                        }
                        DropdownMenuItem(text = { Text("Anotações do país") }, onClick = { menu = false; notesOpen = true })
                        DropdownMenuItem(text = { Text("Compartilhar resumo") }, onClick = {
                            menu = false
                            scope.launch {
                                val items = g.vault.vault.items(cca2).first()
                                val text = buildString {
                                    appendLine("${country?.flag} ${country?.namePt}: ${items.size} itens no Delta")
                                    items.groupBy { it.city.ifBlank { "Sem cidade" } }.forEach { (city, list) ->
                                        appendLine()
                                        appendLine(city)
                                        list.forEach { appendLine("- ${Category.of(it.category).emoji} ${it.name}") }
                                    }
                                }
                                context.shareText(text, country?.namePt ?: "Delta")
                            }
                        })
                        DropdownMenuItem(text = { Text("Remover país do cofre") }, onClick = { menu = false; confirmRemove = true })
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            ScrollableTabRow(selectedTabIndex = tab, edgePadding = 12.dp) {
                tabs.forEachIndexed { i, t -> Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) }) }
            }
            val c = country
            if (c != null) {
                when (tab) {
                    0 -> FichaTab(c)
                    1 -> CofreTab(nav, c)
                    2 -> ResearchTab(nav, c)
                    3 -> CountryMapTab(nav, c)
                    else -> CountryTripsTab(nav, c)
                }
            }
        }
    }

    if (notesOpen) {
        var text by remember { mutableStateOf(vc?.notes ?: "") }
        AlertDialog(
            onDismissRequest = { notesOpen = false },
            title = { Text("Anotações do país") },
            text = { OutlinedTextField(text, { text = it }, minLines = 5, modifier = Modifier) },
            confirmButton = {
                TextButton(onClick = {
                    notesOpen = false
                    vc?.let { v -> scope.launch { g.vault.vault.upsertCountry(v.copy(notes = text)) } }
                }) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = { notesOpen = false }) { Text("Cancelar") } },
        )
    }
    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text("Remover ${country?.namePt}?") },
            text = { Text("O país sai da tela inicial. Itens e pesquisas continuam guardados e voltam se você adicionar o país de novo.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmRemove = false
                    scope.launch {
                        g.vault.vault.deleteCountry(cca2)
                        nav.popBackStack()
                    }
                }) { Text("Remover") }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
fun TabBody(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Top) { content() }
}
