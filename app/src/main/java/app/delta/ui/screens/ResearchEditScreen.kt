package app.delta.ui.screens

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.delta.data.db.Item
import app.delta.data.db.Research
import app.delta.data.db.researchTopics
import app.delta.data.newId
import app.delta.ui.Routes
import app.delta.ui.components.FilterPill
import app.delta.ui.components.SectionLabel
import app.delta.ui.components.toast
import app.delta.ui.graph
import kotlinx.coroutines.launch

/** Criar ou editar uma anotação da viagem (ou, nas antigas, do país). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResearchEditScreen(nav: NavController, initialCca2: String, id: String, tripId: String = "") {
    val g = graph()
    var cca2 by remember { mutableStateOf(initialCca2) }
    var tripCodes by remember { mutableStateOf<List<String>>(emptyList()) }
    var refs by remember { mutableStateOf<Map<String, app.delta.data.Country>>(emptyMap()) }
    LaunchedEffect(tripId) {
        refs = g.countries.all().associateBy { it.cca2 }
        if (tripId.isNotBlank()) {
            g.vault.trips.tripNow(tripId)?.let { t ->
                tripCodes = t.countries.split(",").filter { it.isNotBlank() }
                if (cca2.isBlank() && id.isBlank() && tripCodes.size == 1) cca2 = tripCodes.first()
            }
        }
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var original by remember { mutableStateOf<Research?>(null) }
    var title by remember { mutableStateOf("") }
    var topic by remember { mutableStateOf("Dicas") }
    var body by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    LaunchedEffect(id) {
        if (id.isNotBlank()) {
            g.vault.vault.researchNow(id)?.let {
                original = it
                title = it.title; topic = it.topic; body = it.body; note = it.note; url = it.sourceUrl ?: ""
                cca2 = it.cca2
            }
        }
    }
    fun save(then: () -> Unit) {
        if (title.isBlank() && body.isBlank()) return context.toast("Escreva algo primeiro")
        val r = (original ?: Research(newId(), cca2, tripId = tripId.ifBlank { null }, title = title)).copy(
            cca2 = cca2, title = title.ifBlank { body.take(60) }, topic = topic, body = body, note = note, sourceUrl = url.ifBlank { null },
        )
        scope.launch {
            g.vault.saveResearch(r)
            then()
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (id.isBlank()) "Nova anotação" else "Anotação") },
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
                actions = {
                    if (original != null) {
                        IconButton(onClick = {
                            scope.launch {
                                g.vault.deleteResearch(id)
                                nav.popBackStack()
                            }
                        }) { Icon(Icons.Filled.Delete, "Excluir") }
                    }
                    if (cca2.isNotBlank()) TextButton(onClick = { save { nav.popBackStack() } }) { Text("Salvar") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(title, { title = it }, label = { Text("Título") }, modifier = Modifier.fillMaxWidth())
            if (tripCodes.size > 1 || (tripCodes.isNotEmpty() && cca2 !in tripCodes && cca2.isNotBlank())) {
                SectionLabel("Sobre qual país")
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterPill("Viagem toda", cca2.isBlank()) { cca2 = "" }
                    (tripCodes + listOfNotNull(cca2.takeIf { it.isNotBlank() && it !in tripCodes })).forEach { c ->
                        FilterPill("${refs[c]?.flag ?: ""} ${refs[c]?.namePt ?: c}", cca2 == c) { cca2 = c }
                    }
                }
            }
            SectionLabel("Assunto")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                researchTopics.forEach { t -> FilterPill(t, topic == t) { topic = t } }
            }
            OutlinedTextField(body, { body = it }, label = { Text("Texto") }, minLines = 8, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(note, { note = it }, label = { Text("Minha nota") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(url, { url = it }, label = { Text("Link de origem") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(onClick = { save { nav.popBackStack() } }, modifier = Modifier.fillMaxWidth()) { Text("Salvar") }
            if (cca2.isNotBlank()) TextButton(onClick = {
                // Transforma a pesquisa em um item do cofre (ex.: um lugar citado no texto).
                val item = Item(newId(), cca2, name = title.ifBlank { "Novo item" }, description = body.take(2000), sourceUrl = url.ifBlank { null })
                scope.launch {
                    g.vault.saveItem(item)
                    nav.navigate(Routes.itemEdit(id = item.id))
                }
            }) { Text("Criar um lugar a partir desta anotação") }
        }
    }
}
