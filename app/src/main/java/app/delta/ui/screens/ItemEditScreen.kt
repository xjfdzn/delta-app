package app.delta.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.delta.data.Country
import app.delta.data.GeoResult
import app.delta.data.Geocoder
import app.delta.data.db.Attachment
import app.delta.data.db.Category
import app.delta.data.db.Item
import app.delta.data.db.ItemStatus
import app.delta.data.newId
import app.delta.ui.components.CountryPickerDialog
import app.delta.ui.components.DateField
import app.delta.ui.components.FilterPill
import app.delta.ui.components.SectionLabel
import app.delta.ui.components.toast
import app.delta.ui.graph
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File

/** Campos extras por categoria (guardados no JSON "extras" do item). */
val categoryExtras: Map<String, List<Pair<String, String>>> = mapOf(
    Category.TRILHA.key to listOf(
        "distanciaKm" to "Distância (km)", "elevacaoM" to "Ganho de elevação (m)",
        "dificuldade" to "Dificuldade (fácil, média, difícil)", "tipo" to "Tipo (circular, ida e volta, travessia)",
    ),
    Category.EVENTO.key to listOf("ingressos" to "Link dos ingressos", "aberturaIngressos" to "Quando abrem os ingressos"),
    Category.HOSPEDAGEM.key to listOf("checkin" to "Check-in", "checkout" to "Check-out", "reserva" to "Código da reserva"),
    Category.RESTAURANTE.key to listOf("faixaPreco" to "Faixa de preço ($ a $$$$)", "cozinha" to "Tipo de cozinha"),
)

/** Tela 6: adicionar ou editar item. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemEditScreen(nav: NavController, initialCca2: String, id: String, initLat: Double?, initLng: Double?) {
    val g = graph()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loaded by remember { mutableStateOf(id.isBlank()) }
    var original by remember { mutableStateOf<Item?>(null) }
    var cca2 by remember { mutableStateOf(initialCca2) }
    var country by remember { mutableStateOf<Country?>(null) }
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(Category.PONTO.key) }
    var status by remember { mutableStateOf(ItemStatus.QUERO.key) }
    var priority by remember { mutableStateOf(0) }
    var city by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var lat by remember { mutableStateOf(initLat) }
    var lng by remember { mutableStateOf(initLng) }
    var description by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf("") }
    var duration by remember { mutableStateOf("") }
    var hours by remember { mutableStateOf("") }
    var booking by remember { mutableStateOf(false) }
    var start by remember { mutableStateOf<String?>(null) }
    var end by remember { mutableStateOf<String?>(null) }
    var recurring by remember { mutableStateOf(false) }
    var links by remember { mutableStateOf("") }
    var tags by remember { mutableStateOf("") }
    var sourceUrl by remember { mutableStateOf("") }
    val extras = remember { mutableStateMapOf<String, String>() }
    val newPhotos = remember { mutableStateListOf<String>() }
    val newGpx = remember { mutableStateListOf<String>() }
    var full by remember { mutableStateOf(id.isNotBlank()) }
    var pickCountry by remember { mutableStateOf(false) }
    var catMenu by remember { mutableStateOf(false) }
    var statusMenu by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var geoResults by remember { mutableStateOf<List<GeoResult>?>(null) }

    LaunchedEffect(id) {
        if (id.isNotBlank()) {
            g.vault.vault.itemNow(id)?.let { i ->
                original = i
                cca2 = i.cca2; name = i.name; category = i.category; status = i.status; priority = i.priority
                city = i.city; address = i.address; lat = i.lat; lng = i.lng; description = i.description
                price = i.price?.toString() ?: ""; currency = i.priceCurrency ?: ""
                duration = i.durationMin?.toString() ?: ""; hours = i.hours; booking = i.needsBooking
                start = i.startDate; end = i.endDate; recurring = i.recurringYearly
                links = i.links; tags = i.tags; sourceUrl = i.sourceUrl ?: ""
                try {
                    val o = JSONObject(i.extras)
                    o.keys().forEach { k -> extras[k] = o.optString(k) }
                } catch (_: Exception) {
                }
            }
            loaded = true
        }
    }
    LaunchedEffect(cca2) {
        country = if (cca2.isBlank()) null else g.countries.byCode(cca2)
        if (currency.isBlank()) currency = country?.currencies?.firstOrNull()?.code ?: ""
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris: List<Uri> ->
        scope.launch {
            uris.forEach { u -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { g.files.savePhoto(u) }?.let { newPhotos += it } }
        }
    }
    val gpxPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) g.files.saveGpx(uri)?.let { newGpx += it } ?: context.toast("Não foi possível ler o arquivo")
    }

    fun save() {
        if (name.isBlank()) return context.toast("Dê um nome ao item")
        if (cca2.isBlank()) return context.toast("Escolha o país")
        val o = JSONObject()
        extras.forEach { (k, v) -> if (v.isNotBlank()) o.put(k, v) }
        val base = original ?: Item(id = newId(), cca2 = cca2, name = name)
        val item = base.copy(
            cca2 = cca2, name = name.trim(), category = category, status = status, priority = priority,
            city = city.trim(), address = address.trim(), lat = lat, lng = lng, description = description.trim(),
            price = price.replace(',', '.').toDoubleOrNull(), priceCurrency = currency.ifBlank { null },
            durationMin = duration.toIntOrNull(), hours = hours.trim(), needsBooking = booking,
            startDate = start, endDate = end, recurringYearly = recurring, extras = o.toString(),
            links = links.trim(), tags = tags.trim(), sourceUrl = sourceUrl.ifBlank { null },
        )
        scope.launch {
            g.vault.saveItem(item)
            newPhotos.forEach { g.vault.vault.insertAttachment(Attachment(newId(), item.id, "photo", it)) }
            newGpx.forEach { g.vault.vault.insertAttachment(Attachment(newId(), item.id, "gpx", it)) }
            nav.popBackStack()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (id.isBlank()) "Novo item" else "Editar item") },
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
                actions = { TextButton(onClick = { save() }) { Text("Salvar") } },
            )
        },
    ) { padding ->
        if (!loaded) return@Scaffold
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(name, { name = it }, label = { Text("Nome do lugar") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { pickCountry = true }, modifier = Modifier.weight(1f)) {
                    Text(country?.let { "${it.flag} ${it.namePt}" } ?: "Escolher país")
                }
                OutlinedTextField(city, { city = it }, label = { Text("Cidade") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            SectionLabel("Categoria")
            Box {
                OutlinedButton(onClick = { catMenu = true }) { Text(Category.of(category).let { "${it.emoji} ${it.label}" }) }
                DropdownMenu(catMenu, { catMenu = false }) {
                    Category.entries.forEach { c ->
                        DropdownMenuItem(text = { Text("${c.emoji} ${c.label}") }, onClick = { category = c.key; catMenu = false })
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box {
                    OutlinedButton(onClick = { statusMenu = true }) { Text(ItemStatus.of(status).label) }
                    DropdownMenu(statusMenu, { statusMenu = false }) {
                        ItemStatus.entries.forEach { s -> DropdownMenuItem(text = { Text(s.label) }, onClick = { status = s.key; statusMenu = false }) }
                    }
                }
                Text("Prioridade:")
                (1..3).forEach { n ->
                    Text(
                        if (priority >= n) "★" else "☆",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { priority = if (priority == n) 0 else n }.padding(4.dp),
                    )
                }
            }

            SectionLabel("Localização")
            OutlinedTextField(address, { address = it }, label = { Text("Endereço (opcional)") }, modifier = Modifier.fillMaxWidth())
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = !searching && (name.isNotBlank() || address.isNotBlank()),
                    onClick = {
                        searching = true
                        scope.launch {
                            geoResults = try {
                                val q = listOf(address.ifBlank { name }, city).filter { it.isNotBlank() }.joinToString(", ")
                                Geocoder.search(q, cca2.ifBlank { null })
                            } catch (e: Exception) {
                                context.toast("Sem conexão com o mapa")
                                null
                            }
                            searching = false
                        }
                    },
                ) {
                    if (searching) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Icon(Icons.Filled.LocationOn, null)
                    Text("  Buscar no mapa")
                }
                Text(
                    if (lat != null && lng != null) "%.5f, %.5f".format(lat, lng) else "sem coordenadas",
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            if (!full) {
                TextButton(onClick = { full = true }) { Text("Mais detalhes (descrição, preço, datas, fotos…)") }
            } else {
                OutlinedTextField(description, { description = it }, label = { Text("Descrição / notas") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        price, { price = it }, label = { Text("Preço") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(currency, { currency = it.uppercase().take(3) }, label = { Text("Moeda") }, singleLine = true, modifier = Modifier.weight(0.6f))
                    OutlinedTextField(
                        duration, { duration = it.filter(Char::isDigit) }, label = { Text("Duração (min)") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(hours, { hours = it }, label = { Text("Horário (ex.: seg fechado, 9h-18h)") }, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Precisa de reserva", Modifier.weight(1f))
                    Switch(booking, { booking = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DateField("Data (início)", start, { start = it }, Modifier.weight(1f))
                    DateField("Fim", end, { end = it }, Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Repete todo ano (festival, evento anual)", Modifier.weight(1f))
                    Switch(recurring, { recurring = it })
                }
                categoryExtras[category]?.let { fields ->
                    SectionLabel(Category.of(category).label)
                    fields.forEach { (k, label) ->
                        OutlinedTextField(extras[k] ?: "", { extras[k] = it }, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                }
                OutlinedTextField(links, { links = it }, label = { Text("Links (um por linha)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(tags, { tags = it }, label = { Text("Tags (separadas por vírgula: grátis, chuva…)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(sourceUrl, { sourceUrl = it }, label = { Text("Origem (link do vídeo ou post)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                SectionLabel("Fotos e arquivos")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) { Text("Adicionar fotos") }
                    if (category == Category.TRILHA.key) {
                        OutlinedButton(onClick = { gpxPicker.launch(arrayOf("*/*")) }) { Text("Arquivo GPX") }
                    }
                }
                if (newPhotos.isNotEmpty()) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        newPhotos.forEach { p ->
                            AsyncImage(model = File(p), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(80.dp))
                        }
                    }
                }
                if (newGpx.isNotEmpty()) Text("${newGpx.size} arquivo(s) GPX prontos para salvar")
            }
            Button(onClick = { save() }, modifier = Modifier.fillMaxWidth()) { Text("Salvar") }
        }
    }

    if (pickCountry) {
        CountryPickerDialog(onDismiss = { pickCountry = false }, onPick = { cca2 = it.cca2; currency = ""; pickCountry = false })
    }
    geoResults?.let { results ->
        AlertDialog(
            onDismissRequest = { geoResults = null },
            title = { Text(if (results.isEmpty()) "Nada encontrado" else "Qual destes?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (results.isEmpty()) Text("Tente escrever o endereço ou a cidade.")
                    results.forEach { r ->
                        Text(
                            r.displayName,
                            modifier = Modifier.fillMaxWidth().clickable {
                                lat = r.lat
                                lng = r.lng
                                if (city.isBlank()) city = r.city
                                if (address.isBlank()) address = r.displayName
                                if (cca2.isBlank() && r.countryCode != null) cca2 = r.countryCode
                                geoResults = null
                            }.padding(vertical = 8.dp),
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { geoResults = null }) { Text("Fechar") } },
        )
    }
}
