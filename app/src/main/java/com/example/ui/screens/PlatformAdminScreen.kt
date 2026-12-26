package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.UiState
import com.example.ui.BartaViewModel
import com.example.ui.components.BartaAvatar
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.BartaError
import com.example.ui.theme.BartaSuccess
import com.example.ui.theme.BartaSuccessContainer

@Composable
fun PlatformAdminScreen(
    viewModel: BartaViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val verifState by remember { viewModel.adminVerificationsFlow() }
        .collectAsStateWithLifecycle(initialValue = UiState.Loading)
    val reportsState by remember { viewModel.adminReportsFlow() }
        .collectAsStateWithLifecycle(initialValue = UiState.Loading)
    val auditLogs by remember { viewModel.adminAuditLogsFlow() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val profilesState by viewModel.allProfiles.collectAsStateWithLifecycle()

    val verifs = (verifState as? UiState.Success)?.data.orEmpty()
    val reports = (reportsState as? UiState.Success)?.data.orEmpty()
    val profiles = (profilesState as? UiState.Success)?.data.orEmpty()
    var activeTab by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                    Column {
                        Text("Platform Admin Dashboard", style = MaterialTheme.typography.titleLarge)
                        Text("Authorized operator: ${viewModel.currentUserEmail}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
                ScrollableTabRow(selectedTabIndex = activeTab, edgePadding = 12.dp) {
                    listOf("Health", "Verifications (${verifs.size})", "Reports (${reports.size})", "Users", "Audit").forEachIndexed { idx, title ->
                        Tab(selected = activeTab == idx, onClick = { activeTab = idx }, text = { Text(title) })
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp, 12.dp, 12.dp, 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (activeTab) {
                0 -> {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            HealthMetric("Active Users", profiles.size.toString(), Modifier.weight(1f))
                            HealthMetric("Open Reports", reports.count { it.status == "OPEN" }.toString(), Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            HealthMetric("Pending Badges", verifs.count { it.status in listOf("PENDING_PROVIDER", "PENDING_REVIEW", "APPEAL_PENDING") }.toString(), Modifier.weight(1f))
                            HealthMetric("Audit Actions", auditLogs.size.toString(), Modifier.weight(1f))
                        }
                    }
                }
                1 -> {
                    if (verifs.isEmpty()) {
                        item { Text("No verification requests yet.", style = MaterialTheme.typography.bodyMedium) }
                    } else {
                        items(verifs, key = { it.id }) { req ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                        Text("${req.userName} (@${req.username})", style = MaterialTheme.typography.titleMedium)
                                        StatusPill(req.status, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
                                    }
                                    Text("${req.requestType} • Consent=${req.consentAccepted} • Frames=${req.livenessFramesCount}", style = MaterialTheme.typography.bodySmall)
                                    if (req.reviewNote.isNotBlank()) Text("Note: ${req.reviewNote}", style = MaterialTheme.typography.bodySmall)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = { viewModel.adminReviewVerification(req, true, "Approved by verification review") }) { Text("Grant Blue Badge") }
                                        OutlinedButton(onClick = { viewModel.adminReviewVerification(req, false, "Additional selfie check required") }) { Text("Decline") }
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    if (reports.isEmpty()) {
                        item { Text("No safety reports submitted.", style = MaterialTheme.typography.bodyMedium) }
                    } else {
                        items(reports, key = { it.id }) { r ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                        Text("${r.targetType}: ${r.reason}", style = MaterialTheme.typography.titleSmall)
                                        StatusPill(r.status, if (r.status == "RESOLVED") BartaSuccessContainer else MaterialTheme.colorScheme.errorContainer, if (r.status == "RESOLVED") BartaSuccess else BartaError)
                                    }
                                    if (r.details.isNotBlank()) Text(r.details, style = MaterialTheme.typography.bodySmall)
                                    if (r.status == "OPEN" || r.status == "IN_REVIEW") {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(onClick = { viewModel.adminResolveReport(r, "RESOLVED", "Reviewed and resolved") }) { Text("Resolve") }
                                            OutlinedButton(onClick = { viewModel.adminResolveReport(r, "DISMISSED", "No policy violation found") }) { Text("Dismiss") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                3 -> {
                    items(profiles, key = { it.userId }) { user ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                BartaAvatar(user.fullName, user.avatarUrl, size = 40.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(user.fullName, style = MaterialTheme.typography.titleSmall)
                                        VerifiedBadge(user.verified, user.fullName)
                                    }
                                    Text("@${user.username} • ${user.bartaId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                OutlinedButton(onClick = { viewModel.adminSetUserSuspended(user.userId, !user.suspended) }) {
                                    Text(if (user.suspended) "Restore" else "Suspend")
                                }
                            }
                        }
                    }
                }
                4 -> {
                    items(auditLogs, key = { it.id }) { log ->
                        Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("${log.action} • ${log.actorEmail}", style = MaterialTheme.typography.titleSmall)
                                Text(log.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HealthMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(value, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
