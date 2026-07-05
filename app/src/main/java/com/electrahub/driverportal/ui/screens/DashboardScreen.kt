package com.electrahub.driverportal.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.electrahub.driverportal.DriverPortalUiState
import com.electrahub.driverportal.ui.components.MetricTile
import com.electrahub.driverportal.ui.components.SectionHeader

@Composable
fun DashboardScreen(state: DriverPortalUiState) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SectionHeader("Dashboard")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            MetricTile("Sessions", state.dashboard.totalSessions.toString(), Modifier.weight(1f))
            MetricTile("Energy", "${"%.1f".format(state.dashboard.energyKwh)} kWh", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            MetricTile("Spend", "${'$'}${"%.2f".format(state.dashboard.totalCostUsd)}", Modifier.weight(1f))
            MetricTile("CO2 saved", "${"%.1f".format(state.dashboard.co2SavedKg)} kg", Modifier.weight(1f))
        }
        Text("Recent sessions", fontWeight = FontWeight.Bold)
        state.history.take(4).forEach {
            Text("${it.station} · ${"%.1f".format(it.energyKwh)} kWh · ${'$'}${"%.2f".format(it.costUsd)}")
        }
    }
}
