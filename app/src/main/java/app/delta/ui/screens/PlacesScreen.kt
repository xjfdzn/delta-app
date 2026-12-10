package app.delta.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import app.delta.data.Country
import app.delta.data.db.Category
import app.delta.data.db.ItemStatus
import app.delta.ui.Routes
import app.delta.ui.components.CountryPickerDialog
import app.delta.ui.components.EmptyState
import app.delta.ui.components.FilterPill
import app.delta.ui.graph

/** Aba Lugares: tudo que você salvou, separado por país, antes mesmo de existir viagem. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlacesScreen(nav: NavController) {
    val g = graph()
    val items by g.vault.vault.allItems().collectAsState(initial = null)
    var countries by remember { mutableStateOf<Map<String, Country>>(emptyMap()) }
    var filter by rememberSaveable { mutableStateOf("todos") }
    var menu by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { countries = g.countries.all().associateBy { it.cca2 } }

    val list = (items ?: emptyList()).filter {
        when (filter) {
            "todos" -> it.status != ItemStatus.DESCARTADO.key
            "inbox" -> it.category == Category.INBOX.key
            else -> it.status == filter
        }
    }
    val byCountry = list.groupBy { it.cca2 }.entries
        .sortedWith(compareByDescending<Map.Entry<String, List<app.delta.data.db.Item>>> { it.value.size }.thenBy { countries[it.key]?.namePt ?: it.key })
    val inboxCount = (items ?: emptyList()).count { it.category == Category.INBOX.key }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Lugares", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { nav.navigate("search") }) { Icon(Icons.Filled.Search, "Buscar") }
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Mais") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) { AppMenuItems(nav) { menu = false } }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { picking = true }, icon = { Icon(Icons.Filled.Add, null) }, text = { Text("Lugar") })
        },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterPill("Todos", filter == "todos") { filter = "todos" }
                    if (inboxCount > 0) FilterPill("📥 A classificar · $inboxCount", filter == "inbox") { filter = "inbox" }
                    listOf(ItemStatus.QUERO, ItemStatus.TALVEZ, ItemStatus.AGENDADO, ItemStatus.VISITADO).forEach { s ->
                        FilterPill(s.label, filter == s.key) { filter = s.key }
                    }
                }
            }
            if (items != null && list.isEmpty()) {
                item {
                    EmptyState(
                        if (filter == "todos") "Nenhum lugar salvo" else "Nada com esse filtro",
                        "No Instagram ou TikTok, toque em Compartilhar e escolha Delta. Ou importe sua lista do Google Maps pelos três pontinhos.",
                    )
                }
            }
            byCountry.forEach { (cc, places) ->
                val c = countries[cc]
                item(key = "h$cc") {
                    Row(
                        Modifier.fillMaxWidth().clickable { nav.navigate(Routes.country(cc, 1)) }.padding(top = 12.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(c?.flag ?: "🏳️", fontSize = 22.sp)
                        Text(c?.namePt ?: cc, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text("${places.size} ›", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                items(places.sortedWith(compareByDescending<app.delta.data.db.Item> { it.priority }.thenBy { it.city }.thenBy { it.name }), key = { it.id }) { p ->
                    ItemRow(p, onClick = { nav.navigate(Routes.item(p.id)) }, subtitle = listOf(p.city, Category.of(p.category).label).filter { it.isNotBlank() }.joinToString(" · "))
                }
            }
            item { Spacer(Modifier.height(80.dp)) }
        }
    }
    if (picking) {
        CountryPickerDialog(title = "Lugar em qual país?", onDismiss = { picking = false }, onPick = { c ->
            picking = false
            nav.navigate(Routes.itemEdit(cca2 = c.cca2))
        })
    }
}
