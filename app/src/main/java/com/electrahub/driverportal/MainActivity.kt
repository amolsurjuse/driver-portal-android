package com.electrahub.driverportal

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ElectraHubTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                DriverPortalApp(
                    state = state,
                    viewModel = viewModel,
                    openUrl = { url -> startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                )
            }
        }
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
private fun DriverPortalApp(
    state: DriverPortalUiState,
    viewModel: AppViewModel,
    openUrl: (String) -> Unit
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
                    loading = state.loading,
                    onRefresh = viewModel::refreshStations,
                    onStartCharging = viewModel::startCharging
                )
                Tab.Dashboard -> DashboardScreen(state)
                Tab.Charging -> ChargingScreen(
                    session = state.activeSession,
                    loading = state.loading,
                    onStop = viewModel::stopCharging,
                    openUrl = openUrl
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
