package com.electrahub.driverportal.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.electrahub.driverportal.DriverPortalUiState
import com.electrahub.driverportal.data.model.SubscriptionPlan
import com.electrahub.driverportal.ui.components.SectionHeader
import kotlin.math.sin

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
                state.chatMessages.takeLast(8).forEach { message ->
                    val isUser = message.role.equals("USER", ignoreCase = true)
                    Surface(
                        color = if (isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(if (isUser) "You" else "Sparky", fontWeight = FontWeight.SemiBold)
                            if (message.content.isNotBlank()) {
                                Text(message.content, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                if (state.chatThinking) {
                    SparkyThinkingRow(
                        writing = state.chatMessages.lastOrNull()?.role.equals("ASSISTANT", ignoreCase = true)
                            && state.chatMessages.lastOrNull()?.content?.isNotBlank() == true
                    )
                }
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text("Message") },
                    enabled = !state.chatThinking,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        onSend(draft)
                        draft = ""
                    },
                    enabled = draft.isNotBlank() && !state.chatThinking,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Send")
                }
            }
        }
    }
}

@Composable
private fun SparkyThinkingRow(writing: Boolean) {
    val transition = rememberInfiniteTransition(label = "sparky-thinking")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing)),
        label = "sparky-thinking-phase"
    )
    val colors = listOf(
        Color(0xFF0A66C2),
        Color(0xFF06B6D4),
        Color(0xFF12A969),
        Color(0xFFF59E0B)
    )

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .height(30.dp)
                    .width(52.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                colors.forEachIndexed { index, color ->
                    val wave = sin(phase.toDouble() + index * 0.9).toFloat()
                    val scale = 0.76f + ((wave + 1f) * 0.13f)
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .graphicsLayer {
                                translationY = wave * -4f
                                scaleX = scale
                                scaleY = scale
                            }
                            .background(color, CircleShape)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    if (writing) "Sparky is writing" else "Sparky is thinking",
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    if (writing) "Streaming the response..." else "Reviewing live context...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
