package com.electrahub.driverportal.ui.screens

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
    onStop: () -> Unit
) {
    var simulatorUrl by remember { mutableStateOf<String?>(null) }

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
                    StatusPill(session.status.displayName)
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
                    SimulatorPanel(
                        simulator = it,
                        onOpenSimulator = { simulatorUrl = normalizeSimulatorUrl(it) }
                    )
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

    simulatorUrl?.let { url ->
        SimulatorWebDialog(
            url = url,
            onDismiss = { simulatorUrl = null }
        )
    }
}

@Composable
private fun SimulatorPanel(
    simulator: SimulatorAccess,
    onOpenSimulator: () -> Unit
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
            Button(onClick = onOpenSimulator, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.OpenInNew, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Open simulator")
            }
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun SimulatorWebDialog(
    url: String,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(0.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(Modifier.fillMaxSize()) {
                TopAppBar(
                    title = { Text("Simulator") },
                    actions = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close simulator")
                        }
                    }
                )
                SimulatorWebView(
                    url = url,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SimulatorWebView(
    url: String,
    modifier: Modifier = Modifier
) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                webViewClient = WebViewClient()
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                loadUrl(url)
            }
        },
        update = { webView ->
            if (webView.url != url) {
                webView.loadUrl(url)
            }
        }
    )
}

private fun normalizeSimulatorUrl(simulator: SimulatorAccess): String {
    val uri = runCatching { Uri.parse(simulator.url) }.getOrNull() ?: return simulator.url
    var builder = uri.buildUpon()

    if (uri.host == "api.electrahub.net" && uri.path?.startsWith("/ocpp-simulator-ui") == true) {
        builder = builder.authority("ocpp-simulator.electrahub.net")
    } else if (uri.host == "api.dev.electrahub.net" && uri.path?.startsWith("/ocpp-simulator-ui") == true) {
        builder = builder.authority("ocpp-simulator-dev.electrahub.net")
    }

    if (uri.path?.startsWith("/ocpp-simulator-ui") == true) {
        val chargerId = simulator.chargerId ?: uri.getQueryParameter("chargerId")
        val connectorId = simulator.connectorId ?: uri.getQueryParameter("connectorId")
        if (!chargerId.isNullOrBlank() && !connectorId.isNullOrBlank()) {
            val sessionId = simulator.sessionId ?: uri.getQueryParameter("sessionId")
            val fragment = buildString {
                append("charger/")
                append(Uri.encode(chargerId))
                append("/connector/")
                append(Uri.encode(connectorId))
                if (!sessionId.isNullOrBlank()) {
                    append("?sessionId=")
                    append(Uri.encode(sessionId))
                }
            }
            builder = builder
                .path("/")
                .clearQuery()
                .encodedFragment(fragment)
        }
    }

    return builder.build().toString()
}
