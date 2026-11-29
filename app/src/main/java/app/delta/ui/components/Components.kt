package app.delta.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.delta.data.Country
import app.delta.data.Dates
import app.delta.data.db.Category
import app.delta.data.db.CountryStatus
import app.delta.data.db.ItemStatus
import app.delta.ui.graph
import java.text.Normalizer

fun String.normalizedForSearch(): String =
    Normalizer.normalize(trim().lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

fun Context.toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

fun Context.openUrl(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: ActivityNotFoundException) {
        toast("Nenhum app para abrir o link")
    }
}

fun Context.shareText(text: String, subject: String = "Delta") {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    startActivity(Intent.createChooser(send, "Compartilhar"))
}

fun countryStatusColors(key: String): Pair<Color, Color> = when (CountryStatus.of(key)) {
    CountryStatus.SONHO -> Color(0xFFFFF1E6) to Color(0xFF9A3412)
    CountryStatus.PLANEJANDO -> Color(0xFFE0F2F1) to Color(0xFF0F5E58)
    CountryStatus.MARCADA -> Color(0xFFE6EEFB) to Color(0xFF1E3A8A)
    CountryStatus.VISITADO -> Color(0xFFECEFF1) to Color(0xFF37474F)
}

fun itemStatusColors(key: String): Pair<Color, Color> = when (ItemStatus.of(key)) {
    ItemStatus.QUERO -> Color(0xFFFFF1E6) to Color(0xFF9A3412)
    ItemStatus.TALVEZ -> Color(0xFFECEFF1) to Color(0xFF37474F)
    ItemStatus.AGENDADO -> Color(0xFFE0F2F1) to Color(0xFF0F5E58)
    ItemStatus.VISITADO -> Color(0xFFE8F5EE) to Color(0xFF1F6B45)
    ItemStatus.DESCARTADO -> Color(0xFFF1F1F1) to Color(0xFF616161)
}

@Composable
fun Pill(text: String, colors: Pair<Color, Color>, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier
            .background(colors.first, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        color = colors.second,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
fun CategoryBadge(categoryKey: String, size: Int = 44) {
    val c = Category.of(categoryKey)
    Box(
        Modifier
            .size(size.dp)
            .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(c.emoji, fontSize = (size / 2).sp)
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier = modifier,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
fun InfoCard(title: String, trailing: String? = null, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                SectionLabel(title)
                if (trailing != null) {
                    Text(trailing, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            content()
        }
    }
}

@Composable
fun KeyValue(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 16.dp))
    }
}

@Composable
fun EmptyState(title: String, body: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Δ", fontSize = 40.sp, color = MaterialTheme.colorScheme.primary)
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun FilterPill(text: String, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) MaterialTheme.colorScheme.inverseSurface else MaterialTheme.colorScheme.surfaceContainerHigh
    val fg = if (selected) MaterialTheme.colorScheme.inverseOnSurface else MaterialTheme.colorScheme.onSurface
    Text(
        text,
        modifier = Modifier
            .background(bg, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        color = fg,
        fontSize = 13.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
    )
}

/** Campo de data que abre o calendário do Material 3. Valor em AAAA-MM-DD. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(label: String, value: String?, onChange: (String?) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = Dates.parse(value)?.let { Dates.full(it) } ?: "",
        onValueChange = {},
        readOnly = true,
        label = { Text(label) },
        trailingIcon = {
            IconButton(onClick = { open = true }) { Icon(Icons.Filled.DateRange, contentDescription = "Escolher data") }
        },
        modifier = modifier,
    )
    if (open) {
        val state = rememberDatePickerState(initialSelectedDateMillis = Dates.toEpochMillisUtc(value))
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    onChange(state.selectedDateMillis?.let { Dates.fromEpochMillisUtc(it) })
                    open = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = {
                    onChange(null)
                    open = false
                }) { Text("Limpar") }
            },
        ) { DatePicker(state = state) }
    }
}

/** Diálogo para escolher um país da lista completa, com busca. */
@Composable
fun CountryPickerDialog(title: String = "Escolha o país", onDismiss: () -> Unit, onPick: (Country) -> Unit) {
    val repo = graph().countries
    var all by remember { mutableStateOf<List<Country>>(emptyList()) }
    var q by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { all = repo.all() }
    val n = q.normalizedForSearch()
    val list = all.filter {
        n.isBlank() || it.namePt.normalizedForSearch().contains(n) || it.nameEn.normalizedForSearch().contains(n) ||
            it.cca2.equals(q.trim(), true)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = q, onValueChange = { q = it }, singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    placeholder = { Text("Buscar") }, modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(Modifier.heightIn(max = 400.dp)) {
                    items(list, key = { it.cca2 }) { c ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onPick(c) }.padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(c.flag, fontSize = 22.sp)
                            Text(c.namePt)
                        }
                    }
                }
            }
        },
    )
}

@Composable
fun Dot(color: Color) {
    Box(Modifier.size(8.dp).background(color, CircleShape))
}
