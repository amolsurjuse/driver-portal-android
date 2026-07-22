package com.electrahub.driverportal.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.electrahub.driverportal.data.model.ConnectorSummary
import com.electrahub.driverportal.data.model.StationLocation
import com.electrahub.driverportal.ui.components.EmptyState
import com.electrahub.driverportal.ui.components.SectionHeader
import com.electrahub.driverportal.ui.components.StatusPill

@Composable
fun MapScreen(
    stations: List<StationLocation>,
    recentStations: List<StationLocation>,
    favoriteStations: List<StationLocation>,
    userLatitude: Double?,
    userLongitude: Double?,
    authenticated: Boolean,
    loading: Boolean,
    error: String?,
    onRefresh: () -> Unit,
    onSearchStations: (String) -> Unit,
    onToggleFavorite: (StationLocation) -> Unit,
    onStartCharging: (StationLocation, ConnectorSummary) -> Unit,
    onAuthenticate: () -> Unit
) {
    var selectedList by remember { mutableStateOf(ChargerListMode.Nearby) }
    var searchQuery by remember { mutableStateOf("") }
    val submitGlobalSearch = {
        selectedList = ChargerListMode.Nearby
        onSearchStations(searchQuery)
    }
    LaunchedEffect(authenticated) {
        if (!authenticated) selectedList = ChargerListMode.Nearby
    }
    val displayedStations = when (selectedList) {
        ChargerListMode.Nearby -> stations
        ChargerListMode.Recent -> recentStations
        ChargerListMode.Favorites -> favoriteStations
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(selectedList.title) {
                TextButton(onClick = {
                    searchQuery = ""
                    onRefresh()
                }) { Text("Refresh") }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Search chargers worldwide") },
                    placeholder = { Text("City, country, station, or charger ID") },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            Row {
                                IconButton(onClick = submitGlobalSearch) {
                                    Icon(Icons.Default.Search, contentDescription = "Search chargers worldwide")
                                }
                                IconButton(onClick = {
                                    searchQuery = ""
                                    onRefresh()
                                }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear charger search")
                                }
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submitGlobalSearch() })
                )
                Text(
                    "Search covers all ElectraHub countries, while nearby results stay local.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (authenticated) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ChargerListMode.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedList == mode,
                            onClick = { selectedList = mode },
                            label = { Text(mode.title) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        } else {
            item {
                Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Sign in or register to start charging.",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onAuthenticate) { Text("Continue") }
                    }
                }
            }
        }
        if (loading && stations.isEmpty()) {
            item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        }
        if (displayedStations.isEmpty() && error != null) {
            item {
                EmptyState("Unable to load chargers", error)
            }
        } else if (displayedStations.isEmpty()) {
            item {
                val message = when (selectedList) {
                    ChargerListMode.Nearby -> "Refresh after location permission is available."
                    ChargerListMode.Recent -> "Chargers you start charging at will appear here."
                    ChargerListMode.Favorites -> "Tap the star on a charger to save it here."
                }
                EmptyState("No ${selectedList.title.lowercase()} chargers", message)
            }
        }
        items(displayedStations) { station ->
            StationCard(
                station = station,
                isFavorite = authenticated && favoriteStations.any { it.id == station.id },
                authenticated = authenticated,
                userLatitude = userLatitude,
                userLongitude = userLongitude,
                onToggleFavorite = { onToggleFavorite(station) },
                onStartCharging = onStartCharging
            )
        }
    }
}

private enum class ChargerListMode(val title: String) {
    Nearby("Nearby chargers"),
    Recent("Recently used"),
    Favorites("Favorites")
}

@Composable
private fun StationCard(
    station: StationLocation,
    isFavorite: Boolean,
    authenticated: Boolean,
    userLatitude: Double?,
    userLongitude: Double?,
    onToggleFavorite: () -> Unit,
    onStartCharging: (StationLocation, ConnectorSummary) -> Unit
) {
    val context = LocalContext.current
    var selectedConnector by remember(station.id) { mutableStateOf(station.connectors.firstOrNull()) }
    val stationAddress = remember(station) {
        listOf(station.address, station.city, station.state, station.countryCode.orEmpty())
            .filter(String::isNotBlank)
            .distinct()
            .joinToString(", ")
    }
    val distanceText = remember(station, userLatitude, userLongitude) {
        formatStationDistance(station, userLatitude, userLongitude)
    }
    Surface(shape = RoundedCornerShape(8.dp), tonalElevation = 1.dp) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(station.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (stationAddress.isNotBlank() && stationAddress != station.name) {
                        Text(stationAddress, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (authenticated) {
                        IconButton(onClick = onToggleFavorite) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = if (isFavorite) "Remove favorite" else "Add favorite",
                                tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                            )
                        }
                    }
                    StatusPill("${station.availableConnectors}/${station.totalConnectors} open")
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Navigation, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    distanceText ?: "Distance unavailable",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            station.connectors.forEach { connector ->
                FilterChip(
                    selected = selectedConnector == connector,
                    onClick = { selectedConnector = connector },
                    label = { Text(connectorPricingLabel(connector)) }
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { openDirections(context, station) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Navigation, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Directions")
                }
                if (authenticated) {
                    Button(
                        onClick = { selectedConnector?.let { onStartCharging(station, it) } },
                        enabled = selectedConnector != null,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Start charging")
                    }
                }
            }
        }
    }
}

private fun connectorPricingLabel(connector: ConnectorSummary): String {
    val components = buildList {
        if (connector.tariffPerKwh > 0) add("${money(connector.tariffPerKwh, connector.currency)}/kWh")
        connector.timePricePerMinute?.takeIf { it > 0 }?.let { add("${money(it, connector.currency)}/min") }
        connector.sessionFee?.takeIf { it > 0 }?.let { add("${money(it, connector.currency)} session") }
        connector.idleFeePerMinute?.takeIf { it > 0 }?.let { add("${money(it, connector.currency)}/min idle") }
    }
    val pricing = components.takeIf { it.isNotEmpty() }?.joinToString(" + ") ?: "Pricing unavailable"
    return "${connector.id} | ${connector.power} kW | $pricing"
}

private fun money(value: Double, currency: String): String {
    val symbol = when (currency.uppercase()) {
        "EUR" -> "€"
        "GBP" -> "£"
        "USD" -> "$"
        else -> "${currency.uppercase()} "
    }
    return "$symbol${"%.2f".format(value)}"
}

private fun openDirections(context: Context, station: StationLocation) {
    val label = Uri.encode(station.name)
    val uri = Uri.parse("geo:0,0?q=${station.latitude},${station.longitude}($label)")
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    } catch (_: ActivityNotFoundException) {
        val browserUri = Uri.parse(
            "https://www.google.com/maps/search/?api=1&query=${station.latitude},${station.longitude}"
        )
        context.startActivity(Intent(Intent.ACTION_VIEW, browserUri))
    }
}
