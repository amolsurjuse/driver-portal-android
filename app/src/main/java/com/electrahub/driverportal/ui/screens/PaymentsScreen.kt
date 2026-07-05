package com.electrahub.driverportal.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.electrahub.driverportal.data.model.ChargingSessionReceipt
import com.electrahub.driverportal.data.model.PaymentMethod
import com.electrahub.driverportal.ui.components.EmptyState
import com.electrahub.driverportal.ui.components.SectionHeader

@Composable
fun PaymentsScreen(
    methods: List<PaymentMethod>,
    receipts: List<ChargingSessionReceipt>
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { SectionHeader("Payments") }
        if (methods.isEmpty()) {
            item { EmptyState("No payment methods", "Add a card from the driver portal to start charging.") }
        }
        items(methods) { method ->
            Surface(shape = RoundedCornerShape(8.dp), tonalElevation = 1.dp) {
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Default.CreditCard, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("${method.brand.ifBlank { "Card" }} ending ${method.last4}", fontWeight = FontWeight.Bold)
                        Text(
                            listOfNotNull(method.expMonth, method.expYear).joinToString("/"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        item { SectionHeader("Receipts") }
        items(receipts) { receipt ->
            ReceiptCard(receipt)
        }
    }
}

@Composable
private fun ReceiptCard(receipt: ChargingSessionReceipt) {
    Surface(shape = RoundedCornerShape(8.dp), tonalElevation = 1.dp) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(receipt.station, fontWeight = FontWeight.Bold)
                    Text(receipt.connector, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Energy")
                Text("${"%.1f".format(receipt.energyKwh)} kWh", fontWeight = FontWeight.SemiBold)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Tariff")
                Text("${'$'}${"%.2f".format(receipt.tariffPerKwh)} / kWh", fontWeight = FontWeight.SemiBold)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Idle fee")
                Text("${'$'}${"%.2f".format(receipt.idleFee ?: 0.0)}", fontWeight = FontWeight.SemiBold)
            }
            if ((receipt.subscriptionDiscountAmount ?: 0.0) > 0.0) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(receipt.subscriptionPlanName ?: "Subscription discount")
                    Text("-${'$'}${"%.2f".format(receipt.subscriptionDiscountAmount ?: 0.0)}", fontWeight = FontWeight.SemiBold)
                }
            }
            Divider()
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Total paid", fontWeight = FontWeight.Bold)
                Text("${'$'}${"%.2f".format(receipt.costUsd)}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
