package app.delta.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import app.delta.data.CountryRepository

/** Telas da fase 0. A navegação completa chega na fase 1. */
sealed interface Screen {
    data object Countries : Screen
    data class Detail(val cca2: String) : Screen
    data object Diagnostics : Screen
}

@Composable
fun DeltaApp() {
    val context = LocalContext.current
    val repository = remember { CountryRepository(context.applicationContext) }
    var screen by remember { mutableStateOf<Screen>(Screen.Countries) }

    BackHandler(enabled = screen != Screen.Countries) { screen = Screen.Countries }

    when (val current = screen) {
        Screen.Countries -> CountriesScreen(
            repository = repository,
            onOpenCountry = { screen = Screen.Detail(it) },
            onOpenDiagnostics = { screen = Screen.Diagnostics },
        )
        is Screen.Detail -> CountryDetailScreen(
            repository = repository,
            cca2 = current.cca2,
            onBack = { screen = Screen.Countries },
        )
        Screen.Diagnostics -> DiagnosticsScreen(onBack = { screen = Screen.Countries })
    }
}
