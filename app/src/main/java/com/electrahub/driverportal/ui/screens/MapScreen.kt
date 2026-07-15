package com.electrahub.driverportal.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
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
    loading: Boolean,
    onRefresh: () -> Unit,
    onToggleFavorite: (StationLocation) -> Unit,
    onStartCharging: (StationLocation, ConnectorSummary) -> Unit
) {
    var selectedList by remember { mutableStateOf(ChargerListMode.Nearby) }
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
                TextButton(onClick = onRefresh) { Text("Refresh") }
            }
        }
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
        if (loading && stations.isEmpty()) {
            item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        }
        if (displayedStations.isEmpty()) {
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
                isFavorite = favoriteStations.any { it.id == station.id },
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
    userLatitude: Double?,
    userLongitude: Double?,
    onToggleFavorite: () -> Unit,
    onStartCharging: (StationLocation, ConnectorSummary) -> Unit
) {
    var selectedConnector by remember(station.id) { mutableStateOf(station.connectors.firstOrNull()) }
    val distanceText = remember(station, userLatitude, userLongitude) {
        formatStationDistance(station, userLatitude, userLongitude)
    }
    Surface(shape = RoundedCornerShape(8.dp), tonalElevation = 1.dp) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(station.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("${station.address}, ${station.city}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = if (isFavorite) "Remove favorite" else "Add favorite",
                            tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                        )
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
                    label = { Text("${connector.id} · ${connector.power} kW · ${'$'}${"%.2f".format(connector.tariffPerKwh)}/kWh") }
                )
            }
            Button(
                onClick = { selectedConnector?.let { onStartCharging(station, it) } },
                enabled = selectedConnector != null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Bolt, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Start charging")
            }
        }
    }
}
