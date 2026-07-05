package com.electrahub.driverportal.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Navigation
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
    loading: Boolean,
    onRefresh: () -> Unit,
    onStartCharging: (StationLocation, ConnectorSummary) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader("Nearby chargers") {
                TextButton(onClick = onRefresh) { Text("Refresh") }
            }
        }
        if (loading && stations.isEmpty()) {
            item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        }
        if (stations.isEmpty()) {
            item { EmptyState("No chargers found", "Refresh after location permission is available.") }
        }
        items(stations) { station ->
            StationCard(station = station, onStartCharging = onStartCharging)
        }
    }
}

@Composable
private fun StationCard(
    station: StationLocation,
    onStartCharging: (StationLocation, ConnectorSummary) -> Unit
) {
    var selectedConnector by remember(station.id) { mutableStateOf(station.connectors.firstOrNull()) }
    Surface(shape = RoundedCornerShape(8.dp), tonalElevation = 1.dp) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(station.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("${station.address}, ${station.city}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                StatusPill("${station.availableConnectors}/${station.totalConnectors} open")
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Navigation, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("${station.latitude}, ${station.longitude}", style = MaterialTheme.typography.bodySmall)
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
