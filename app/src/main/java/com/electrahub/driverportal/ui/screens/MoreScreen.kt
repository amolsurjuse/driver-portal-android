package com.electrahub.driverportal.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.electrahub.driverportal.DriverPortalUiState
import com.electrahub.driverportal.data.model.SubscriptionPlan
import com.electrahub.driverportal.ui.components.SectionHeader

@Composable
fun MoreRouter(
    screen: String,
    state: DriverPortalUiState,
    onNavigate: (String) -> Unit,
    onLogout: () -> Unit,
    onSendChat: (String) -> Unit
) {
    when (screen) {
        "history" -> HistoryScreen(state, onBack = { onNavigate("more") })
        "subscriptions" -> SubscriptionsScreen(state.subscriptions, onBack = { onNavigate("more") })
        "notifications" -> NotificationsScreen(state, onBack = { onNavigate("more") })
        "chat" -> ChatScreen(state = state, onBack = { onNavigate("more") }, onSend = onSendChat)
        "profile" -> ProfileScreen(state.email, onBack = { onNavigate("more") }, onLogout = onLogout)
        "terms" -> TermsScreen(onBack = { onNavigate("more") })
        else -> MoreScreen(onNavigate = onNavigate, onLogout = onLogout)
    }
}

@Composable
private fun MoreScreen(onNavigate: (String) -> Unit, onLogout: () -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { SectionHeader("More") }
        item { MoreRow(Icons.Default.History, "History") { onNavigate("history") } }
        item { MoreRow(Icons.Default.CardMembership, "Subscriptions") { onNavigate("subscriptions") } }
        item { MoreRow(Icons.Default.Notifications, "Notifications") { onNavigate("notifications") } }
        item { MoreRow(Icons.Default.SmartToy, "Sparky chat") { onNavigate("chat") } }
        item { MoreRow(Icons.Default.Person, "Profile") { onNavigate("profile") } }
        item { MoreRow(Icons.Default.Gavel, "Terms") { onNavigate("terms") } }
        item {
            OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) {
                Text("Sign out")
            }
        }
    }
}

@Composable
private fun MoreRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Surface(shape = RoundedCornerShape(8.dp), tonalElevation = 1.dp, modifier = Modifier.clickable(onClick = onClick)) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(label, fontWeight = FontWeight.SemiBold)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null)
        }
    }
}

@Composable
private fun HistoryScreen(state: DriverPortalUiState, onBack: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { BackHeader("History", onBack) }
        items(state.history) {
            Text("${it.station} · ${it.startedAt} · ${'$'}${"%.2f".format(it.costUsd)}")
        }
    }
}

@Composable
private fun SubscriptionsScreen(plans: List<SubscriptionPlan>, onBack: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { BackHeader("Subscriptions", onBack) }
        items(plans) {
            Surface(shape = RoundedCornerShape(8.dp), tonalElevation = 1.dp) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(it.name, fontWeight = FontWeight.Bold)
                    Text(it.description, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${it.quota ?: 0.0} ${it.quotaUnit ?: ""}", color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun NotificationsScreen(state: DriverPortalUiState, onBack: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { BackHeader("Notifications", onBack) }
        items(state.notifications) {
            Surface(shape = RoundedCornerShape(8.dp), tonalElevation = 1.dp) {
                Column(Modifier.padding(16.dp)) {
                    Text(it.displayTitle, fontWeight = FontWeight.Bold)
                    Text(it.displayBody, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun ChatScreen(state: DriverPortalUiState, onBack: () -> Unit, onSend: (String) -> Unit) {
    var draft by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        BackHeader("Sparky chat", onBack)
        Surface(shape = RoundedCornerShape(8.dp), tonalElevation = 1.dp) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Sparky", fontWeight = FontWeight.Bold)
                Text("Ask about charging status, station availability, receipts, subscriptions, or account help.")
                state.chatMessages.takeLast(8).forEach {
                    Text("${it.role}: ${it.content}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedTextField(value = draft, onValueChange = { draft = it }, label = { Text("Message") }, modifier = Modifier.fillMaxWidth())
                Button(
                    onClick = {
                        onSend(draft)
                        draft = ""
                    },
                    enabled = draft.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Send")
                }
            }
        }
    }
}

@Composable
private fun ProfileScreen(email: String, onBack: () -> Unit, onLogout: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        BackHeader("Profile", onBack)
        Text(email.ifBlank { "Driver" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("Manage your driver account, app settings, and environment.")
        OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) { Text("Sign out") }
    }
}

@Composable
private fun TermsScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        BackHeader("Terms", onBack)
        Text("Terms and Conditions", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("Review and accept updated driver terms when required by the backend.")
        Button(onClick = {}, modifier = Modifier.fillMaxWidth()) { Text("Accept latest terms") }
    }
}

@Composable
private fun BackHeader(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
}
