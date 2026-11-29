package app.delta.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.delta.data.Country
import app.delta.data.CountryRepository

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CountryDetailScreen(repository: CountryRepository, cca2: String, onBack: () -> Unit) {
    var country by remember { mutableStateOf<Country?>(null) }
    LaunchedEffect(cca2) { country = repository.byCode(cca2) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(country?.namePt ?: "") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
            )
        },
    ) { padding ->
        val c = country ?: return@Scaffold
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(c.flag, fontSize = 56.sp)
                Column {
                    Text(c.namePt, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(
                        listOf(c.region, c.subregion).filter { it.isNotBlank() }.joinToString(" · "),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            InfoCard(
                "Geral",
                listOf(
                    "Capital" to c.capitals.joinToString().ifBlank { "—" },
                    "Idiomas" to c.languages.joinToString().ifBlank { "—" },
                    "DDI" to c.ddi.ifBlank { "—" },
                    "Domínio" to c.tld.joinToString().ifBlank { "—" },
                    "Fronteiras" to if (c.landlocked) "${c.borders.size} países, sem litoral" else "${c.borders.size} países",
                ),
            )
            InfoCard(
                "Dinheiro",
                c.currencies.map { "${it.code} ${it.symbol}".trim() to it.name }.ifEmpty { listOf("Moeda" to "—") },
            )
            Text(
                "Na fase 1 esta tela ganha visto, cotação, tomada, clima, feriados, o Cofre e as Pesquisas.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun InfoCard(title: String, rows: List<Pair<String, String>>) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title.uppercase(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            rows.forEach { (label, value) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(value, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 16.dp))
                }
            }
        }
    }
}
