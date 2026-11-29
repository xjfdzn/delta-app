package app.delta.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.delta.data.ApiCheck
import app.delta.data.CheckResult
import app.delta.data.apiChecks
import app.delta.data.runCheck
import kotlinx.coroutines.launch

/** Testa cada API gratuita prevista no estudo e mostra um valor de exemplo. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiagnosticsScreen(onBack: () -> Unit) {
    val results = remember { mutableStateMapOf<String, CheckResult>() }
    val scope = rememberCoroutineScope()

    fun runAll() {
        apiChecks.forEach { check ->
            results[check.name] = CheckResult.Running
            scope.launch { results[check.name] = runCheck(check) }
        }
    }
    LaunchedEffect(Unit) { runAll() }

    val okCount = results.values.count { it is CheckResult.Ok }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Testar APIs") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                actions = {
                    IconButton(onClick = { runAll() }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Testar de novo")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(
                    "$okCount de ${apiChecks.size} fontes respondendo",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            items(apiChecks, key = { it.name }) { check ->
                CheckCard(check, results[check.name] ?: CheckResult.Idle)
            }
        }
    }
}

@Composable
private fun CheckCard(check: ApiCheck, result: CheckResult) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (result) {
                is CheckResult.Ok -> Icon(Icons.Filled.CheckCircle, contentDescription = "Funcionando", tint = Color(0xFF1F8A4C))
                is CheckResult.Failed -> Icon(Icons.Filled.Warning, contentDescription = "Falhou", tint = Color(0xFFC2410C))
                else -> CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(check.name, fontWeight = FontWeight.SemiBold)
                Text(check.purpose, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                when (result) {
                    is CheckResult.Ok -> Text("${result.sample} · ${result.millis} ms", style = MaterialTheme.typography.bodyMedium)
                    is CheckResult.Failed -> Text(
                        "Falhou: ${result.reason} · ${result.millis} ms",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFC2410C),
                    )
                    else -> Text("Testando…", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
