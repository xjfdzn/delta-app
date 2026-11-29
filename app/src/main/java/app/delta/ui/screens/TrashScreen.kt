package app.delta.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import app.delta.ui.components.CategoryBadge
import app.delta.ui.components.EmptyState
import app.delta.ui.components.toast
import app.delta.ui.graph
import kotlinx.coroutines.launch

/** Itens apagados nos últimos 30 dias. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(nav: NavController) {
    val g = graph()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val trash by g.vault.vault.trash().collectAsState(initial = emptyList())
    var countries by remember { mutableStateOf<Map<String, Country>>(emptyMap()) }
    LaunchedEffect(Unit) { countries = g.countries.all().associateBy { it.cca2 } }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Lixeira") },
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
            )
        },
    ) { pad ->
        if (trash.isEmpty()) {
            EmptyState("Lixeira vazia", "Itens apagados aparecem aqui por 30 dias.", Modifier.padding(pad))
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(trash, key = { it.id }) { t ->
                    val days = ((System.currentTimeMillis() - (t.deletedAt ?: 0L)) / 86_400_000L).toInt()
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CategoryBadge(t.category, size = 40)
                        Column(Modifier.weight(1f)) {
                            Text(t.name, fontWeight = FontWeight.Medium)
                            Text(
                                "${countries[t.cca2]?.flag ?: ""} ${countries[t.cca2]?.namePt ?: t.cca2} · some em ${(30 - days).coerceAtLeast(0)} dias",
                                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = {
                            scope.launch {
                                g.vault.restoreItem(t.id)
                                context.toast("Restaurado")
                            }
                        }) { Text("Restaurar") }
                    }
                }
            }
        }
    }
}
