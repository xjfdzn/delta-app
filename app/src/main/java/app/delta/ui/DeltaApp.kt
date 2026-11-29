package app.delta.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.delta.ui.screens.AddCountryScreen
import app.delta.ui.screens.CalendarScreen
import app.delta.ui.screens.CountryHubScreen
import app.delta.ui.screens.DiagnosticsScreen
import app.delta.ui.screens.HomeScreen
import app.delta.ui.screens.ImportScreen
import app.delta.ui.screens.ItemDetailScreen
import app.delta.ui.screens.ItemEditScreen
import app.delta.ui.screens.ResearchEditScreen
import app.delta.ui.screens.SearchScreen
import app.delta.ui.screens.SettingsScreen
import app.delta.ui.screens.ShareScreen
import app.delta.ui.screens.SuggestionsScreen
import app.delta.ui.screens.TrashScreen
import app.delta.ui.screens.TripEditScreen
import app.delta.ui.screens.TripScreen
import app.delta.ui.screens.WorldScreen

object Routes {
    const val HOME = "home"
    const val CALENDAR = "calendar"
    const val WORLD = "world"
    const val SETTINGS = "settings"
    fun country(cca2: String, tab: Int = 0) = "country/$cca2?tab=$tab"
    fun item(id: String) = "item/$id"
    fun itemEdit(cca2: String? = null, id: String? = null) = "itemEdit?cca2=${cca2 ?: ""}&id=${id ?: ""}"
    fun research(cca2: String, id: String? = null) = "research?cca2=$cca2&id=${id ?: ""}"
    fun trip(id: String) = "trip/$id"
    fun tripEdit(id: String? = null, cca2: String? = null) = "tripEdit?id=${id ?: ""}&cca2=${cca2 ?: ""}"
    fun suggestions(cca2: String) = "suggestions/$cca2"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.HOME, "Início", Icons.Filled.Home),
    Tab(Routes.CALENDAR, "Calendário", Icons.Filled.DateRange),
    Tab(Routes.WORLD, "Mundo", Icons.Filled.Place),
    Tab(Routes.SETTINGS, "Ajustes", Icons.Filled.Settings),
)

@Composable
fun DeltaApp() {
    val nav = rememberNavController()
    val shared by ShareInbox.pending.collectAsState()
    LaunchedEffect(shared) {
        if (shared != null) nav.navigate("share")
    }
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showBar = tabs.any { it.route == route }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBar) {
                NavigationBar {
                    tabs.forEach { t ->
                        NavigationBarItem(
                            selected = route == t.route,
                            onClick = {
                                nav.navigate(t.route) {
                                    popUpTo(Routes.HOME) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(t.icon, contentDescription = null) },
                            label = { Text(t.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        DeltaNavHost(nav, Modifier.padding(bottom = if (showBar) padding.calculateBottomPadding() else 0.dp))
    }
}

@Composable
private fun DeltaNavHost(nav: NavHostController, modifier: Modifier) {
    val back: () -> Unit = { nav.popBackStack() }
    NavHost(nav, startDestination = Routes.HOME, modifier = modifier) {
        composable(Routes.HOME) { HomeScreen(nav) }
        composable(Routes.CALENDAR) { CalendarScreen(nav) }
        composable(Routes.WORLD) { WorldScreen(nav) }
        composable(Routes.SETTINGS) { SettingsScreen(nav) }
        composable("addCountry") {
            AddCountryScreen(onBack = back, onPicked = { cca2 ->
                nav.navigate(Routes.country(cca2)) { popUpTo(Routes.HOME) }
            })
        }
        composable(
            "country/{cca2}?tab={tab}",
            arguments = listOf(
                navArgument("cca2") { type = NavType.StringType },
                navArgument("tab") { type = NavType.IntType; defaultValue = 0 },
            ),
        ) { e ->
            CountryHubScreen(nav, e.arguments?.getString("cca2") ?: "", e.arguments?.getInt("tab") ?: 0)
        }
        composable("item/{id}") { e -> ItemDetailScreen(nav, e.arguments?.getString("id") ?: "") }
        composable(
            "itemEdit?cca2={cca2}&id={id}&lat={lat}&lng={lng}",
            arguments = listOf(
                navArgument("cca2") { type = NavType.StringType; defaultValue = "" },
                navArgument("id") { type = NavType.StringType; defaultValue = "" },
                navArgument("lat") { type = NavType.StringType; defaultValue = "" },
                navArgument("lng") { type = NavType.StringType; defaultValue = "" },
            ),
        ) { e ->
            ItemEditScreen(
                nav,
                e.arguments?.getString("cca2").orEmpty(),
                e.arguments?.getString("id").orEmpty(),
                e.arguments?.getString("lat")?.toDoubleOrNull(),
                e.arguments?.getString("lng")?.toDoubleOrNull(),
            )
        }
        composable(
            "research?cca2={cca2}&id={id}",
            arguments = listOf(
                navArgument("cca2") { type = NavType.StringType; defaultValue = "" },
                navArgument("id") { type = NavType.StringType; defaultValue = "" },
            ),
        ) { e ->
            ResearchEditScreen(nav, e.arguments?.getString("cca2").orEmpty(), e.arguments?.getString("id").orEmpty())
        }
        composable("trip/{id}") { e -> TripScreen(nav, e.arguments?.getString("id") ?: "") }
        composable(
            "tripEdit?id={id}&cca2={cca2}",
            arguments = listOf(
                navArgument("id") { type = NavType.StringType; defaultValue = "" },
                navArgument("cca2") { type = NavType.StringType; defaultValue = "" },
            ),
        ) { e ->
            TripEditScreen(nav, e.arguments?.getString("id").orEmpty(), e.arguments?.getString("cca2").orEmpty())
        }
        composable("suggestions/{cca2}") { e -> SuggestionsScreen(nav, e.arguments?.getString("cca2") ?: "") }
        composable("import") { ImportScreen(nav) }
        composable("search") { SearchScreen(nav) }
        composable("trash") { TrashScreen(nav) }
        composable("share") { ShareScreen(nav) }
        composable("diagnostics") { DiagnosticsScreen(onBack = back) }
    }
}
