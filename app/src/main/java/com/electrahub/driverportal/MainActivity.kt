package com.electrahub.driverportal

import android.Manifest
import android.annotation.SuppressLint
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
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels()
    private val fusedLocationClient by lazy { LocationServices.getFusedLocationProviderClient(this) }
    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.ensurePushRegistration()
    }
    private val locationPermission = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
            || permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            refreshDriverLocation()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ElectraHubTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                DriverPortalApp(
                    state = state,
                    viewModel = viewModel,
                    onRequestLocation = ::requestDriverLocation,
                    onRequestNotifications = ::requestNotificationPermission
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.ensurePushRegistration()
        if (hasLocationPermission()) refreshDriverLocation()
    }

    private fun requestDriverLocation() {
        if (hasLocationPermission()) {
            refreshDriverLocation()
        } else {
            locationPermission.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.ensurePushRegistration()
        }
    }

    private fun hasLocationPermission(): Boolean =
        checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            || checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    private fun refreshDriverLocation() {
        val cancellation = CancellationTokenSource()
        fusedLocationClient
            .getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cancellation.token)
            .addOnSuccessListener { location ->
                if (location != null) {
                    viewModel.updateUserLocation(location.latitude, location.longitude)
                } else {
                    fusedLocationClient.lastLocation.addOnSuccessListener { lastLocation ->
                        lastLocation?.let {
                            viewModel.updateUserLocation(it.latitude, it.longitude)
                        }
                    }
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
@OptIn(ExperimentalMaterial3Api::class)
private fun DriverPortalApp(
    state: DriverPortalUiState,
    viewModel: AppViewModel,
    onRequestLocation: () -> Unit,
    onRequestNotifications: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(Tab.Map) }
    var moreScreen by remember { mutableStateOf("more") }
    var showAuthSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        onRequestLocation()
    }
    LaunchedEffect(state.authenticated) {
        if (state.authenticated) {
            showAuthSheet = false
            onRequestNotifications()
        } else {
            selectedTab = Tab.Map
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.authenticated) "ElectraHub" else "Chargers") },
                actions = {
                    if (state.authenticated) {
                        IconButton(onClick = viewModel::refreshAll) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                        }
                    } else {
                        TextButton(onClick = { showAuthSheet = true }) {
                            Icon(Icons.Default.AccountCircle, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Sign in")
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (state.authenticated) {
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
        }
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (selectedTab) {
                Tab.Map -> MapScreen(
                    stations = state.stations,
                    recentStations = state.recentStations,
                    favoriteStations = state.favoriteStations,
                    userLatitude = state.userLatitude,
                    userLongitude = state.userLongitude,
                    authenticated = state.authenticated,
                    loading = state.loading,
                    error = state.stationError,
                    onRefresh = viewModel::refreshStations,
                    onSearchStations = viewModel::searchStations,
                    onToggleFavorite = viewModel::toggleFavoriteStation,
                    onStartCharging = viewModel::startCharging,
                    onAuthenticate = { showAuthSheet = true }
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

    if (showAuthSheet && !state.authenticated) {
        ModalBottomSheet(onDismissRequest = { showAuthSheet = false }) {
            AuthScreen(
                loading = state.loading,
                error = state.error,
                onLogin = viewModel::login,
                onRegister = viewModel::register
            )
        }
    }
}
