package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.NotificationItem
import com.example.data.SecurityUtils
import com.example.data.UiState
import com.example.ui.BartaViewModel
import com.example.ui.components.BartaEmptyState

@Composable
fun NotificationsScreen(
    viewModel: BartaViewModel,
    onOpenNotification: (NotificationItem) -> Unit
) {
    val state by viewModel.notifications.collectAsStateWithLifecycle()
    val items = (state as? UiState.Success)?.data.orEmpty()
    val unreadCount = items.count { !it.read }
    var filter by remember { mutableStateOf("ALL") }

    val filtered = remember(items, filter) {
        when (filter) {
            "SOCIAL" -> items.filter { it.category in listOf("LIKE", "COMMENT", "REPLY", "FOLLOW", "MENTION") }
            "MESSAGES" -> items.filter { it.category in listOf("MESSAGE", "MESSAGE_REQUEST") }
            "SERVERS" -> items.filter { it.category in listOf("SERVER_JOIN", "SERVER_INVITE", "SERVER_NOTICE", "ROLE_CHANGE", "VERIFICATION") }
            else -> items
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Alerts", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text(
                            if (unreadCount == 0) "All caught up" else "$unreadCount unread notifications",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (unreadCount > 0) {
                        TextButton(onClick = { viewModel.markAllNotificationsRead(items) }) {
                            Text("Mark all read")
                        }
                    }
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("ALL" to "All", "SOCIAL" to "Social", "MESSAGES" to "Messages", "SERVERS" to "Servers & Badges").forEach { (key, label) ->
                        FilterChip(selected = filter == key, onClick = { filter = key }, label = { Text(label) })
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp, 12.dp, 12.dp, 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    BartaEmptyState(
                        title = "No alerts yet",
                        subtitle = "Likes, comments, replies, follows, messages, server notices, and verification updates will appear here in real time."
                    )
                }
            } else {
                items(filtered, key = { it.id }) { notif ->
                    val icon = when (notif.category) {
                        "LIKE" -> Icons.Outlined.FavoriteBorder
                        "COMMENT", "REPLY" -> Icons.Outlined.ChatBubbleOutline
                        "FOLLOW" -> Icons.Outlined.PersonAdd
                        "MESSAGE", "MESSAGE_REQUEST" -> Icons.Outlined.MailOutline
                        "SERVER_NOTICE" -> Icons.Outlined.PushPin
                        "SERVER_JOIN", "SERVER_INVITE" -> Icons.Outlined.Forum
                        "ROLE_CHANGE" -> Icons.Outlined.AdminPanelSettings
                        "VERIFICATION" -> Icons.Outlined.VerifiedUser
                        else -> Icons.Outlined.Notifications
                    }

                    Surface(
                        color = if (notif.read) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                            .clickable {
                                if (!notif.read) viewModel.markNotificationRead(notif.id)
                                onOpenNotification(notif)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(notif.title, style = MaterialTheme.typography.titleSmall, fontWeight = if (notif.read) FontWeight.Medium else FontWeight.Bold)
                                Text(notif.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    SecurityUtils.formatRelativeTime(notif.createdAt?.toDate()?.time ?: 0L),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (!notif.read) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
