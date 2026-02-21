package com.example.gestionrutas.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.gestionrutas.viewmodel.UbicacionViewModel

sealed class Screen(val route: String, val icon: @Composable () -> Unit) {
    object Map : Screen("Mapa", { Icon(Icons.Default.Place, contentDescription = "Mapa") })
    object Routes : Screen("Rutas", { Icon(Icons.AutoMirrored.Filled.List, contentDescription = "Rutas") })
}

val items = listOf(
    Screen.Map,
    Screen.Routes,
)

@Composable
fun MainScreen(viewModel: UbicacionViewModel) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    // Ocultar barra de navegación cuando se está en la pantalla de detalle
    val showBottomBar = currentRoute?.startsWith("routeDetail/") != true

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    val currentDestination = navBackStackEntry?.destination
                    items.forEach { screen ->
                        NavigationBarItem(
                            icon = { screen.icon() },
                            label = { Text(screen.route) },
                            selected = currentDestination?.hierarchy?.any { it.route == screen.route } == true,
                            onClick = {
                                navController.navigate(screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            NavHost(navController, startDestination = Screen.Map.route) {
                composable(Screen.Map.route) {
                    MapScreen(viewModel)
                }
                composable(Screen.Routes.route) {
                    RoutesScreen(
                        viewModel = viewModel,
                        onRutaClick = { rutaId ->
                            navController.navigate("routeDetail/$rutaId")
                        }
                    )
                }
                composable(
                    route = "routeDetail/{rutaId}",
                    arguments = listOf(navArgument("rutaId") { type = NavType.LongType })
                ) { backStackEntry ->
                    val rutaId = backStackEntry.arguments?.getLong("rutaId") ?: 0L
                    RouteDetailScreen(
                        rutaId = rutaId,
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}