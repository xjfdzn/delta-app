package app.delta.ui.screens

import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import app.delta.ui.Routes

/** Itens do menu dos três pontinhos, iguais nas três abas. */
@Composable
fun AppMenuItems(nav: NavController, close: () -> Unit) {
    fun go(route: String) {
        close()
        nav.navigate(route)
    }
    DropdownMenuItem(text = { Text("Calendário") }, onClick = { go(Routes.CALENDAR) })
    DropdownMenuItem(text = { Text("Mapa-múndi") }, onClick = { go(Routes.WORLD) })
    DropdownMenuItem(text = { Text("Importar do Google Maps") }, onClick = { go("import") })
    DropdownMenuItem(text = { Text("Lixeira") }, onClick = { go("trash") })
    HorizontalDivider()
    DropdownMenuItem(text = { Text("Ajustes") }, onClick = { go(Routes.SETTINGS) })
}
