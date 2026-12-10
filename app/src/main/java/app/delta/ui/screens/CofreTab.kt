package app.delta.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.delta.data.Country
import app.delta.data.Dates
import app.delta.data.db.Category
import app.delta.data.db.Item
import app.delta.data.db.ItemStatus
import app.delta.ui.Routes
import app.delta.ui.components.CategoryBadge
import app.delta.ui.components.EmptyState
import app.delta.ui.components.FilterPill
import app.delta.ui.components.Pill
import app.delta.ui.components.SectionLabel
import app.delta.ui.components.itemStatusColors
import app.delta.ui.components.normalizedForSearch
import app.delta.ui.graph
import kotlinx.coroutines.launch

/** Tela 5: o cofre do país. */
@Composable
fun CofreTab(nav: NavController, country: Country) {
    val g = graph()
    val scope = rememberCoroutineScope()
    val items by g.vault.vault.items(country.cca2).collectAsState(initial = null)
    var query by rememberSaveable { mutableStateOf("") }
    var status by rememberSaveable { mutableStateOf<String?>(null) }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var group by rememberSaveable { mutableStateOf("cidade") }
    var catMenu by remember { mutableStateOf(false) }
    var groupMenu by remember { mutableStateOf(false) }

    val n = query.normalizedForSearch()
    val filtered = (items ?: emptyList()).filter { i ->
        (status == null || i.status == status) &&
            (status != null || i.status != ItemStatus.DESCARTADO.key) &&
            (category == null || i.category == category) &&
            (n.isBlank() || listOf(i.name, i.city, i.description, i.tags, i.comment).any { it.normalizedForSearch().contains(n) })
    }
    val groups: List<Pair<String, List<Item>>> = when (group) {
        "cidade" -> filtered.groupBy { it.city.ifBlank { "Sem cidade" } }.toSortedMap().toList()
        "categoria" -> filtered.groupBy { Category.of(it.category).label }.toSortedMap().toList()
        else -> listOf("" to filtered)
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    placeholder = { Text("Buscar nos lugares") },
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box {
                        FilterPill(
                            when (group) {
                                "cidade" -> "Por cidade"
                                "categoria" -> "Por categoria"
                                else -> "Sem grupo"
                            },
                            true,
                        ) { groupMenu = true }
                        DropdownMenu(groupMenu, { groupMenu = false }) {
                            listOf("cidade" to "Por cidade", "categoria" to "Por categoria", "nenhum" to "Sem grupo").forEach { (k, l) ->
                                DropdownMenuItem(text = { Text(l) }, onClick = { group = k; groupMenu = false })
                            }
                        }
                    }
                    Box {
                        FilterPill(category?.let { Category.of(it).let { c -> "${c.emoji} ${c.label}" } } ?: "Categoria", category != null) { catMenu = true }
                        DropdownMenu(catMenu, { catMenu = false }) {
                            DropdownMenuItem(text = { Text("Todas") }, onClick = { category = null; catMenu = false })
                            Category.entries.forEach { c ->
                                DropdownMenuItem(text = { Text("${c.emoji} ${c.label}") }, onClick = { category = c.key; catMenu = false })
                            }
                        }
                    }
                    ItemStatus.entries.forEach { s -> FilterPill(s.label, status == s.key) { status = if (status == s.key) null else s.key } }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${filtered.size} de ${items?.size ?: 0} itens", style = MaterialTheme.typography.labelMedium)
                    androidx.compose.material3.TextButton(onClick = { nav.navigate(Routes.suggestions(country.cca2)) }) { Text("Sugestões perto da capital") }
                }
            }
            if (items != null && items!!.isEmpty()) {
                item {
                    EmptyState(
                        "Nenhum lugar salvo",
                        "Adicione um lugar com + Item, ou compartilhe um link do Google Maps, Instagram ou TikTok para o Delta.",
                    )
                }
            }
            groups.forEach { (title, list) ->
                if (title.isNotBlank()) item(key = "g-$title") { SectionLabel("$title · ${list.size}", Modifier.padding(top = 8.dp)) }
                items(list, key = { it.id }) { item ->
                    ItemRow(item, onClick = { nav.navigate(Routes.item(item.id)) }, onToggleVisited = {
                        scope.launch {
                            if (item.status == ItemStatus.VISITADO.key) {
                                g.vault.saveItem(item.copy(status = ItemStatus.QUERO.key, visitedAt = null))
                            } else {
                                g.vault.markVisited(item.id, Dates.today().toString(), item.rating, item.comment)
                            }
                        }
                    })
                }
            }
            item { Spacer(Modifier.height(80.dp)) }
        }
        ExtendedFloatingActionButton(
            onClick = { nav.navigate(Routes.itemEdit(cca2 = country.cca2)) },
            icon = { Icon(Icons.Filled.Add, null) },
            text = { Text("Item") },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }
}

@Composable
fun ItemRow(item: Item, onClick: () -> Unit, onToggleVisited: (() -> Unit)? = null, subtitle: String? = null) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CategoryBadge(item.category)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "★".repeat(item.priority.coerceIn(0, 3)) + (if (item.priority > 0) " " else "") + item.name,
                    fontWeight = FontWeight.SemiBold, maxLines = 2,
                )
                val meta = subtitle ?: listOfNotNull(
                    Category.of(item.category).label,
                    item.city.ifBlank { null },
                    Dates.parse(item.startDate)?.let { Dates.short(it) },
                    if (item.needsBooking) "reserva" else null,
                ).joinToString(" · ")
                Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                Pill(ItemStatus.of(item.status).label, itemStatusColors(item.status))
            }
            if (onToggleVisited != null) {
                IconButton(onClick = onToggleVisited) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = if (item.status == ItemStatus.VISITADO.key) "Desmarcar visitado" else "Marcar como visitado",
                        tint = if (item.status == ItemStatus.VISITADO.key) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    )
                }
            }
        }
    }
}
