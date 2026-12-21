package com.widgetstudio.app.ui

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.widgetstudio.app.ui.screens.CategoriesScreen
import com.widgetstudio.app.ui.screens.CategoryScreen
import com.widgetstudio.app.ui.screens.DetailScreen
import com.widgetstudio.app.ui.screens.DiscoverScreen
import com.widgetstudio.app.ui.screens.FavoritesScreen
import com.widgetstudio.app.ui.screens.InstancesScreen
import com.widgetstudio.app.ui.screens.MarketplaceScreen
import com.widgetstudio.app.ui.screens.NoteEditorScreen
import com.widgetstudio.app.ui.screens.NotesScreen
import com.widgetstudio.app.ui.screens.PrivacyScreen
import com.widgetstudio.app.ui.screens.SettingsScreen
import com.widgetstudio.app.ui.screens.SpecialDaysScreen
import com.widgetstudio.app.ui.screens.StudioEditorScreen
import com.widgetstudio.app.ui.screens.StudioScreen
import com.widgetstudio.app.ui.screens.WeatherScreen

private data class Tab(val route: String, val title: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("home", "Keşfet", Icons.Outlined.Explore),
    Tab("categories", "Kategoriler", Icons.Outlined.GridView),
    Tab("favorites", "Favoriler", Icons.Outlined.FavoriteBorder),
    Tab("studio", "Stüdyo", Icons.Outlined.Brush),
    Tab("settings", "Ayarlar", Icons.Outlined.Settings),
)

@Composable
fun AppRoot(vm: MainViewModel, pendingRoute: String?, consumeRoute: () -> Unit) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val current = entry?.destination?.route
    LaunchedEffect(pendingRoute) {
        if (pendingRoute != null) {
            runCatching { nav.navigate(pendingRoute) }
            consumeRoute()
        }
    }
    val go: (String) -> Unit = { r -> runCatching { nav.navigate(r) } }
    val back: () -> Unit = { if (!nav.popBackStack()) nav.navigate("home") }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (tabs.any { it.route == current }) NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                tabs.forEach { t ->
                    NavigationBarItem(
                        selected = current == t.route,
                        onClick = {
                            nav.navigate(t.route) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true; restoreState = true
                            }
                        },
                        icon = { Icon(t.icon, t.title) },
                        label = { Text(t.title, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }
        },
    ) { pad ->
        NavHost(nav, startDestination = "home", modifier = Modifier.padding(pad), enterTransition = { fadeIn() }, exitTransition = { fadeOut() }) {
            composable("home") { DiscoverScreen(vm, go) }
            composable("categories") { CategoriesScreen(vm, go) }
            composable("category/{key}") { CategoryScreen(vm, it.arguments?.getString("key") ?: "", go, back) }
            composable("favorites") { FavoritesScreen(vm, go) }
            composable("studio") { StudioScreen(vm, go) }
            composable("studio/{id}") { StudioEditorScreen(vm, it.arguments?.getString("id")?.toLongOrNull() ?: 0L, back) }
            composable("settings") { SettingsScreen(vm, go) }
            composable("detail/{id}") { DetailScreen(vm, it.arguments?.getString("id") ?: "", go, back) }
            composable("market") { MarketplaceScreen(vm, back) }
            composable("weather") { WeatherScreen(vm, back) }
            composable("notes") { NotesScreen(vm, go, back) }
            composable("note/{id}") { NoteEditorScreen(vm, it.arguments?.getString("id")?.toLongOrNull() ?: 0L, back) }
            composable("specialdays") { SpecialDaysScreen(vm, back) }
            composable("instances") { InstancesScreen(vm, go, back) }
            composable("privacy") { PrivacyScreen(back) }
            composable("rss") { com.widgetstudio.app.ui.screens.RssScreen(vm, back) }
        }
    }
}
