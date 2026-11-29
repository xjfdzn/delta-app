package app.delta.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import app.delta.data.Country
import app.delta.ui.Routes
import app.delta.ui.components.SectionLabel
import app.delta.ui.components.normalizedForSearch
import app.delta.ui.graph

/** Busca em todo o cofre: países, itens e pesquisas. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(nav: NavController) {
    val g = graph()
    val items by g.vault.vault.allItems().collectAsState(initial = emptyList())
    val research by g.vault.vault.allResearch().collectAsState(initial = emptyList())
    val vaultCountries by g.vault.vault.countries().collectAsState(initial = emptyList())
    var countries by remember { mutableStateOf<Map<String, Country>>(emptyMap()) }
    var q by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        countries = g.countries.all().associateBy { it.cca2 }
        focus.requestFocus()
    }
    val n = q.normalizedForSearch()
    val inVault = vaultCountries.map { it.cca2 }.toSet()
    val cHits = if (n.length < 2) emptyList() else countries.values.filter {
        it.namePt.normalizedForSearch().contains(n) || it.nameEn.normalizedForSearch().contains(n) ||
            it.capitals.any { c -> c.normalizedForSearch().contains(n) }
    }.sortedByDescending { it.cca2 in inVault }.take(8)
    val iHits = if (n.length < 2) emptyList() else items.filter {
        "${it.name} ${it.city} ${it.description} ${it.tags} ${it.address}".normalizedForSearch().contains(n)
    }.take(60)
    val rHits = if (n.length < 2) emptyList() else research.filter {
        "${it.title} ${it.body} ${it.note}".normalizedForSearch().contains(n)
    }.take(30)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    TextField(
                        value = q, onValueChange = { q = it }, singleLine = true,
                        placeholder = { Text("Buscar países, lugares, pesquisas") },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        ),
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    )
                },
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
            )
        },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (n.length >= 2 && cHits.isEmpty() && iHits.isEmpty() && rHits.isEmpty()) {
                item { Text("Nada encontrado para \"$q\".", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            if (cHits.isNotEmpty()) item { SectionLabel("Países") }
            items(cHits, key = { "c" + it.cca2 }) { c ->
                Row(
                    Modifier.fillMaxWidth().clickable { nav.navigate(if (c.cca2 in inVault) Routes.country(c.cca2) else "addCountry") }.padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(c.flag, fontSize = 22.sp)
                    Column {
                        Text(c.namePt, fontWeight = FontWeight.Medium)
                        Text(if (c.cca2 in inVault) "No seu cofre" else "Ainda não está no cofre", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (iHits.isNotEmpty()) item { SectionLabel("Lugares e itens") }
            items(iHits, key = { "i" + it.id }) { x ->
                val c = countries[x.cca2]
                ItemRow(x, onClick = { nav.navigate(Routes.item(x.id)) }, subtitle = listOfNotNull(c?.flag, c?.namePt, x.city.ifBlank { null }).joinToString(" "))
            }
            if (rHits.isNotEmpty()) item { SectionLabel("Pesquisas") }
            items(rHits, key = { "r" + it.id }) { r ->
                val c = countries[r.cca2]
                Column(Modifier.fillMaxWidth().clickable { nav.navigate(Routes.research(r.cca2, r.id)) }.padding(vertical = 8.dp)) {
                    Text(r.title, fontWeight = FontWeight.Medium)
                    Text("${c?.flag ?: ""} ${r.topic} · ${r.body.take(80)}", fontSize = 12.sp, maxLines = 2, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
