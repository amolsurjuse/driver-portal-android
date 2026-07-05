package com.electrahub.driverportal.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.electrahub.driverportal.data.model.LiveChargingSession
import com.electrahub.driverportal.data.model.SimulatorAccess
import com.electrahub.driverportal.ui.components.EmptyState
import com.electrahub.driverportal.ui.components.MetricTile
import com.electrahub.driverportal.ui.components.SectionHeader
import com.electrahub.driverportal.ui.components.StatusPill

@Composable
fun ChargingScreen(
    session: LiveChargingSession?,
    loading: Boolean,
    onStop: () -> Unit,
    openUrl: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SectionHeader("Charging")
        if (session == null) {
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            EmptyState("No active session", "Start charging from the map to see live status here.")
            return@Column
        }

        Surface(shape = RoundedCornerShape(8.dp), tonalElevation = 1.dp) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(session.stationName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("Connector ${session.connectorId}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusPill(session.status.name)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricTile("Power", "${"%.1f".format(session.currentPowerKw)} kW", Modifier.weight(1f))
                    MetricTile("Energy", "${"%.1f".format(session.energyDeliveredKwh)} kWh", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricTile("Cost", "${'$'}${"%.2f".format(session.estimatedCost)}", Modifier.weight(1f))
                    MetricTile("Battery", session.batteryPercent?.let { "$it%" } ?: "-", Modifier.weight(1f))
                }

                if (session.idleFeeEnabled == true) {
                    AssistChip(
                        onClick = {},
                        leadingIcon = { Icon(Icons.Default.Timer, contentDescription = null) },
                        label = {
                            Text("Idle fee: ${'$'}${"%.2f".format(session.idleFeePerMinute ?: 0.0)}/min after grace period")
                        }
                    )
                }

                session.simulator?.takeIf { it.securityCode.isNotBlank() }?.let {
                    SimulatorPanel(it, openUrl)
                }

                if (!session.requiresUnplugToStop) {
                    OutlinedButton(
                        onClick = onStop,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Default.BatteryChargingFull, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Stop charging")
                    }
                } else {
                    Text(
                        "Unplug from the simulator to finish the session and generate the receipt.",
                        color = MaterialTheme.colorScheme.tertiary,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun SimulatorPanel(
    simulator: SimulatorAccess,
    openUrl: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Simulator access", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile("Charger", simulator.chargerId ?: "-", Modifier.weight(1f))
                MetricTile("Connector", simulator.connectorId ?: "-", Modifier.weight(1f))
            }
            Text("Security code", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                simulator.securityCode,
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Button(onClick = { openUrl(simulator.url) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.OpenInNew, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Open simulator")
            }
        }
    }
}
