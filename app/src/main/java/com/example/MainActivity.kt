package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import com.example.data.CafeRepository
import com.example.ui.screens.*
import com.example.ui.theme.MyApplicationTheme
import com.example.utils.NotificationHelper
import com.example.viewmodel.CafeViewModel
import com.example.viewmodel.CafeViewModelFactory
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState

class MainActivity : ComponentActivity() {
    private lateinit var notificationHelper: NotificationHelper

    @OptIn(ExperimentalPermissionsApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val application = application as CafeApplication
        val repository = CafeRepository(application.database.cafeDao())
        val factory = CafeViewModelFactory(repository)
        val viewModel = ViewModelProvider(this, factory)[CafeViewModel::class.java]

        notificationHelper = NotificationHelper(this)

        // Seed mock data
        viewModel.seedData(
            R.drawable.img_coffee_placeholder_1779334405129,
            R.drawable.img_pastry_placeholder_1779334420692
        )

        setContent {
            MyApplicationTheme {
                val navController = rememberNavController()

                // Request Notification Permission
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val permissionState = rememberPermissionState(Manifest.permission.POST_NOTIFICATIONS)
                    LaunchedEffect(Unit) {
                        if (!permissionState.status.isGranted) {
                            permissionState.launchPermissionRequest()
                        }
                    }
                }

                // Listen for low stock securely
                val lowStockItems by viewModel.lowStockItems.collectAsState()
                LaunchedEffect(lowStockItems.size) {
                    if (lowStockItems.isNotEmpty()) {
                        notificationHelper.showNotification(
                            "Low Stock Alert",
                            "${lowStockItems.size} items are currently critically low on stock!"
                        )
                    }
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    bottomBar = {
                        val navBackStackEntry by navController.currentBackStackEntryAsState()
                        val currentDestination = navBackStackEntry?.destination

                        val items = listOf(
                            Triple("dashboard", "Dashboard", Icons.Default.Home),
                            Triple("pos", "Point of Sale", Icons.Default.PointOfSale),
                            Triple("inventory", "Inventory", Icons.Default.Inventory)
                        )

                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ) {
                            items.forEach { (route, title, icon) ->
                                NavigationBarItem(
                                    icon = { Icon(icon, contentDescription = title) },
                                    label = { Text(title) },
                                    selected = currentDestination?.hierarchy?.any { it.route == route } == true,
                                    onClick = {
                                        navController.navigate(route) {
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
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = "dashboard",
                        modifier = Modifier.padding(innerPadding)
                    ) {
                        composable("dashboard") { DashboardScreen(viewModel) }
                        composable("pos") { 
                            PosScreen(viewModel = viewModel, onCheckoutSuccess = {
                                notificationHelper.showNotification("Order Successful", "Payment processed and order recorded safely.")
                            })
                        }
                        composable("inventory") { InventoryScreen(viewModel) }
                    }
                }
            }
        }
    }
}
