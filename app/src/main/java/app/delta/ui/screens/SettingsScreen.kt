package app.delta.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import app.delta.BuildConfig
import app.delta.data.BackupManager
import app.delta.data.Country
import app.delta.data.Dates
import app.delta.ui.components.CountryPickerDialog
import app.delta.ui.components.SectionLabel
import app.delta.ui.components.openUrl
import app.delta.ui.components.toast
import app.delta.ui.graph
import app.delta.work.Workers
import kotlinx.coroutines.launch

/** Ajustes: passaporte, atualização, backup, lixeira e créditos. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(nav: NavController) {
    val g = graph()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val passport by g.settings.passport.collectAsState()
    var passportCountry by remember { mutableStateOf<Country?>(null) }
    var pickPassport by remember { mutableStateOf(false) }
    var wifiOnly by remember { mutableStateOf(g.settings.wifiOnly) }
    var tree by remember { mutableStateOf(g.settings.autoBackupTreeUri) }
    var busy by remember { mutableStateOf<String?>(null) }
    var restoreUri by remember { mutableStateOf<Uri?>(null) }
    var restoreInfo by remember { mutableStateOf("") }

    LaunchedEffect(passport) { passportCountry = g.countries.byCode(passport) }

    fun run(label: String, block: suspend () -> String) {
        if (busy != null) return
        busy = label
        scope.launch {
            val msg = try { block() } catch (e: Exception) { "Falhou: ${e.message ?: e.javaClass.simpleName}" }
            busy = null
            context.toast(msg)
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) run("Exportando") { BackupManager.exportTo(context, uri); "Backup salvo" }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    restoreInfo = BackupManager.inspect(context, uri)
                    restoreUri = uri
                } catch (e: Exception) {
                    context.toast(e.message ?: "Arquivo inválido")
                }
            }
        }
    }
    val treeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            context.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
            g.settings.autoBackupTreeUri = uri.toString()
            tree = uri.toString()
            context.toast("Backup semanal ativado")
        }
    }

    Scaffold(topBar = { TopAppBar(title = { Text("Ajustes") }, navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } }) }) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            busy?.let {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text("$it…")
                }
            }

            SectionLabel("Viajante")
            SettingRow("Passaporte", "${passportCountry?.flag ?: ""} ${passportCountry?.namePt ?: passport} · usado para a regra de visto") { pickPassport = true }

            SectionLabel("Dados da internet")
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Atualizar só no Wi-Fi")
                    Text("Câmbio e fichas são atualizados uma vez por dia em segundo plano", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = wifiOnly, onCheckedChange = {
                    wifiOnly = it
                    g.settings.wifiOnly = it
                    Workers.schedule(context)
                })
            }
            SettingRow("Atualizar tudo agora", "Câmbio, vistos e fichas de todos os seus países") {
                run("Atualizando") {
                    g.info.refreshRates()
                    g.info.refreshVisaTable()
                    val errors = g.vault.vault.countriesNow().flatMap { g.info.refreshCountry(it.cca2, force = true) }
                    if (errors.isEmpty()) "Tudo atualizado" else "Atualizado com ${errors.size} falhas"
                }
            }
            SettingRow("Limpar cache", "Apaga dados baixados (não apaga seus dados nem suas correções)") {
                run("Limpando") { g.info.clearCache(); "Cache limpo" }
            }
            SettingRow("Testar APIs", "Verifica se cada fonte gratuita responde") { nav.navigate("diagnostics") }

            SectionLabel("Backup")
            SettingRow("Exportar backup", "Um arquivo .zip com viagens, lugares, fotos e trilhas") { exportLauncher.launch(BackupManager.fileName()) }
            SettingRow("Restaurar backup", "Substitui todos os dados atuais pelo arquivo escolhido") {
                restoreLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
            }
            SettingRow(
                "Backup automático semanal",
                if (tree == null) "Desligado · toque para escolher uma pasta (ex.: Google Drive)" else
                    "Ligado · último: " + (g.settings.lastAutoBackup.takeIf { it > 0 }?.let { Dates.fromEpochMillisUtc(it) } ?: "ainda não"),
            ) { treeLauncher.launch(null) }
            if (tree != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        run("Fazendo backup") {
                            BackupManager.autoBackup(context, Uri.parse(tree))
                            g.settings.lastAutoBackup = System.currentTimeMillis()
                            "Backup feito"
                        }
                    }) { Text("Fazer agora") }
                    TextButton(onClick = { g.settings.autoBackupTreeUri = null; tree = null }) { Text("Desligar") }
                }
            }

            SectionLabel("Dados")
            SettingRow("Lixeira", "Itens apagados ficam 30 dias antes de sumir") { nav.navigate("trash") }
            SettingRow("Importar do Google Maps", "Lista \"Quero viajar\" via Google Takeout") { nav.navigate("import") }

            SectionLabel("Sobre")
            SettingRow("Delta ${BuildConfig.VERSION_NAME}", "App pessoal, instalado fora da Play Store") {}
            Text(
                "Fontes gratuitas: REST Countries (embutido), ExchangeRate-API e Frankfurter (câmbio), Passport Index (vistos), " +
                    "Wikidata (tomadas e emergência), Open-Meteo (clima), Nager.Date (feriados), Wikipédia e Wikivoyage (leitura), " +
                    "OpenStreetMap e Nominatim (mapas). Dados de visto são indicativos: confirme no Portal Consular antes de viajar.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp),
            )
            TextButton(onClick = { context.openUrl("https://www.openstreetmap.org/copyright") }) { Text("© colaboradores do OpenStreetMap") }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (pickPassport) {
        CountryPickerDialog(title = "País do passaporte", onDismiss = { pickPassport = false }, onPick = { c ->
            pickPassport = false
            g.settings.passportCode = c.cca2
            run("Atualizando vistos") { g.info.refreshVisaTable(); "Vistos atualizados para ${c.namePt}" }
        })
    }
    restoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { restoreUri = null },
            title = { Text("Restaurar backup?") },
            text = { Text("$restoreInfo Tudo que está no app agora será substituído e o Delta vai reiniciar.") },
            confirmButton = {
                TextButton(onClick = {
                    restoreUri = null
                    run("Restaurando") { BackupManager.restore(context, uri); "Restaurado" }
                }) { Text("Restaurar") }
            },
            dismissButton = { TextButton(onClick = { restoreUri = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun SettingRow(title: String, subtitle: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp)) {
        Text(title, fontWeight = FontWeight.Medium)
        Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
