package com.electrahub.driverportal

import android.Manifest
import android.os.Bundle
import android.os.Build
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.electrahub.driverportal.ui.screens.*
import com.electrahub.driverportal.ui.theme.ElectraHubTheme

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels()
    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.ensurePushRegistration()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            ElectraHubTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                DriverPortalApp(
                    state = state,
                    viewModel = viewModel
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.ensurePushRegistration()
    }
}

private enum class Tab(val label: String, val icon: ImageVector) {
    Map("Map", Icons.Default.Map),
    Dashboard("Dashboard", Icons.Default.ShowChart),
    Charging("Charging", Icons.Default.EvStation),
    Payments("Payments", Icons.Default.CreditCard),
    More("More", Icons.Default.MoreHoriz)
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun DriverPortalApp(
    state: DriverPortalUiState,
    viewModel: AppViewModel
) {
    if (!state.authenticated) {
        AuthScreen(
            loading = state.loading,
            error = state.error,
            onLogin = viewModel::login,
            onDemo = viewModel::demoMode
        )
        return
    }

    var selectedTab by remember { mutableStateOf(Tab.Map) }
    var moreScreen by remember { mutableStateOf("more") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ElectraHub") },
                actions = {
                    IconButton(onClick = viewModel::refreshAll) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = {
                            selectedTab = tab
                            if (tab == Tab.More) moreScreen = "more"
                        },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (selectedTab) {
                Tab.Map -> MapScreen(
                    stations = state.stations,
                    recentStations = state.recentStations,
                    favoriteStations = state.favoriteStations,
                    loading = state.loading,
                    onRefresh = viewModel::refreshStations,
                    onToggleFavorite = viewModel::toggleFavoriteStation,
                    onStartCharging = viewModel::startCharging
                )
                Tab.Dashboard -> DashboardScreen(state)
                Tab.Charging -> ChargingScreen(
                    session = state.activeSession,
                    loading = state.loading,
                    onStop = viewModel::stopCharging
                )
                Tab.Payments -> PaymentsScreen(state.paymentMethods, state.history)
                Tab.More -> MoreRouter(
                    screen = moreScreen,
                    state = state,
                    onNavigate = { moreScreen = it },
                    onLogout = viewModel::logout,
                    onSendChat = viewModel::sendChatMessage
                )
            }
        }
    }
}
