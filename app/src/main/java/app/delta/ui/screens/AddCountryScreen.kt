package app.delta.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.delta.data.Country
import app.delta.ui.components.normalizedForSearch
import app.delta.ui.graph
import kotlinx.coroutines.launch

/** Tela 2: escolher um país para criar o cofre dele. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun AddCountryScreen(onBack: () -> Unit, onPicked: (String) -> Unit) {
    val g = graph()
    val scope = rememberCoroutineScope()
    var countries by remember { mutableStateOf<List<Country>>(emptyList()) }
    val vault by g.vault.vault.countries().collectAsState(initial = emptyList())
    val inVault = vault.map { it.cca2 }.toSet()
    var query by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) { countries = g.countries.all() }

    val needle = query.normalizedForSearch()
    val filtered = countries.filter {
        needle.isBlank() ||
            it.namePt.normalizedForSearch().contains(needle) ||
            it.nameEn.normalizedForSearch().contains(needle) ||
            it.cca2.equals(query.trim(), ignoreCase = true) ||
            it.cca3.equals(query.trim(), ignoreCase = true)
    }
    val grouped = filtered.groupBy { it.region }.toSortedMap(compareBy { it.normalizedForSearch() })

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Adicionar país") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar") }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                placeholder = { Text("Buscar país (Japão, Japan, JP)") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
            )
            LazyColumn(Modifier.fillMaxSize()) {
                grouped.forEach { (region, list) ->
                    stickyHeader(key = "header-$region") {
                        Text(
                            "$region · ${list.size}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(horizontal = 20.dp, vertical = 8.dp),
                        )
                    }
                    items(list, key = { it.cca2 }) { country ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    scope.launch {
                                        g.vault.ensureCountry(country.cca2)
                                        onPicked(country.cca2)
                                    }
                                }
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Text(country.flag, fontSize = 28.sp)
                            Column(Modifier.weight(1f)) {
                                Text(country.namePt, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                if (country.capitals.isNotEmpty()) {
                                    Text(
                                        country.capitals.joinToString(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (country.cca2 in inVault) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = "Já no cofre", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}
