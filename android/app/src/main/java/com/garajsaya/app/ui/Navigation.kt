package com.garajsaya.app.ui

import com.garajsaya.app.util.t
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.garajsaya.app.AppViewModel
import com.garajsaya.app.ui.screens.DashboardScreen
import com.garajsaya.app.ui.screens.FuelEditScreen
import com.garajsaya.app.ui.screens.MaintenanceEditScreen
import com.garajsaya.app.ui.screens.RecordsScreen
import com.garajsaya.app.ui.screens.ReminderEditScreen
import com.garajsaya.app.ui.screens.SettingsScreen
import com.garajsaya.app.ui.screens.StatsScreen
import com.garajsaya.app.ui.screens.VehicleDetailScreen
import com.garajsaya.app.ui.screens.VehicleEditScreen
import com.garajsaya.app.ui.screens.VehiclesScreen

object Routes {
    const val DASHBOARD = "dashboard"
    const val VEHICLES = "vehicles"
    const val RECORDS = "records"
    const val STATS = "stats"
    const val SETTINGS = "settings"
    fun vehicle(id: Long) = "vehicle/$id"
    fun editVehicle(id: Long = 0) = "vehicle_edit/$id"
    fun editMaintenance(vehicleId: Long = 0, id: Long = 0) = "maintenance_edit/$vehicleId/$id"
    fun editFuel(vehicleId: Long = 0, id: Long = 0) = "fuel_edit/$vehicleId/$id"
    fun editReminder(vehicleId: Long = 0, id: Long = 0) = "reminder_edit/$vehicleId/$id"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs: List<Tab> get() = listOf(
    Tab(Routes.DASHBOARD, t("Utama", "Home"), Icons.Rounded.Home),
    Tab(Routes.VEHICLES, t("Kenderaan", "Vehicles"), Icons.Rounded.DirectionsCar),
    Tab(Routes.RECORDS, t("Rekod", "Records"), Icons.Rounded.History),
    Tab(Routes.STATS, t("Statistik", "Statistics"), Icons.Rounded.BarChart),
)

class Nav(private val c: NavHostController) {
    fun go(route: String) = c.navigate(route) { launchSingleTop = true }
    fun back() { c.popBackStack() }
    fun tab(route: String) = c.navigate(route) {
        popUpTo(c.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
fun GarajNavHost() {
    val vm: AppViewModel = viewModel()
    val controller = rememberNavController()
    val nav = Nav(controller)
    val entry by controller.currentBackStackEntryAsState()
    val current = entry?.destination?.route
    val showBar = tabs.any { it.route == current }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBar) NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest) {
                tabs.forEach { t ->
                    NavigationBarItem(
                        selected = current == t.route,
                        onClick = { nav.tab(t.route) },
                        icon = { Icon(t.icon, null) },
                        label = { Text(t.label) },
                        modifier = Modifier.testTag("tab_${t.route}")
                    )
                }
            }
        }
    ) { pad ->
        Box(Modifier.fillMaxSize()) {
            val idArg = { name: String -> navArgument(name) { type = NavType.LongType } }
            NavHost(
                controller, startDestination = Routes.DASHBOARD,
                enterTransition = { fadeIn() + slideInHorizontally { it / 12 } },
                exitTransition = { fadeOut() },
                popEnterTransition = { fadeIn() },
                popExitTransition = { fadeOut() + slideOutHorizontally { it / 12 } },
            ) {
                composable(Routes.DASHBOARD) { DashboardScreen(vm, nav, pad) }
                composable(Routes.VEHICLES) { VehiclesScreen(vm, nav, pad) }
                composable(Routes.RECORDS) { RecordsScreen(vm, nav, pad) }
                composable(Routes.STATS) { StatsScreen(vm, pad) }
                composable(Routes.SETTINGS) { SettingsScreen(vm, nav) }
                composable("vehicle/{id}", listOf(idArg("id"))) {
                    VehicleDetailScreen(vm, nav, it.arguments!!.getLong("id"))
                }
                composable("vehicle_edit/{id}", listOf(idArg("id"))) {
                    VehicleEditScreen(vm, nav, it.arguments!!.getLong("id"))
                }
                composable("maintenance_edit/{v}/{id}", listOf(idArg("v"), idArg("id"))) {
                    MaintenanceEditScreen(vm, nav, it.arguments!!.getLong("v"), it.arguments!!.getLong("id"))
                }
                composable("fuel_edit/{v}/{id}", listOf(idArg("v"), idArg("id"))) {
                    FuelEditScreen(vm, nav, it.arguments!!.getLong("v"), it.arguments!!.getLong("id"))
                }
                composable("reminder_edit/{v}/{id}", listOf(idArg("v"), idArg("id"))) {
                    ReminderEditScreen(vm, nav, it.arguments!!.getLong("v"), it.arguments!!.getLong("id"))
                }
            }
        }
    }
}
