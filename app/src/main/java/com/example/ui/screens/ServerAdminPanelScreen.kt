package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.*
import com.example.ui.BartaViewModel
import com.example.ui.components.BartaAvatar
import com.example.ui.components.StatusPill
import com.example.ui.theme.BartaError
import com.example.ui.theme.BartaSuccess
import com.example.ui.theme.BartaSuccessContainer

@Composable
fun ServerAdminPanelScreen(
    serverId: String,
    viewModel: BartaViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val server by remember(serverId) { viewModel.serverFlow(serverId) }.collectAsStateWithLifecycle(initialValue = null)
    val members by remember(serverId) { viewModel.serverMembersFlow(serverId) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val roles by remember(serverId) { viewModel.serverRolesFlow(serverId) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val notices by remember(serverId) { viewModel.serverAnnouncementsFlow(serverId) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val modQueue by remember(serverId) { viewModel.modRequestsFlow(serverId, true) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val joinQueue by remember(serverId) { viewModel.joinRequestsFlow(serverId) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val invites by remember(serverId) { viewModel.invitationsFlow(serverId) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val logs by remember(serverId) { viewModel.modLogsFlow(serverId) }.collectAsStateWithLifecycle(initialValue = emptyList())

    var activeTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Queue", "Joins", "Members", "Roles", "Notices", "Settings")

    var showCreateRole by remember { mutableStateOf(false) }
    var editingRole by remember { mutableStateOf<ServerRole?>(null) }
    var showCreateNotice by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<ServerMember?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                    Column {
                        Text("Server Admin Panel", style = MaterialTheme.typography.titleLarge)
                        Text(server?.name.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
                ScrollableTabRow(selectedTabIndex = activeTab, edgePadding = 12.dp) {
                    tabs.forEachIndexed { idx, title ->
                        Tab(selected = activeTab == idx, onClick = { activeTab = idx }, text = { Text(title) })
                    }
                }
            }
        }

        val s = server ?: return@Column
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp, 12.dp, 12.dp, 40.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (activeTab) {
                0 -> { // Moderation Queue
                    val pending = modQueue
                    if (pending.isEmpty()) {
                        item { AdminEmptyCard("Moderation queue is clear", "Restricted member text, photo, voice, file, and link requests appear here.") }
                    } else {
                        items(pending, key = { it.id }) { req ->
                            var replyText by remember(req.id) { mutableStateOf(req.moderatorReply) }
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                        Text("${req.userName} • ${req.requestType}", style = MaterialTheme.typography.titleSmall)
                                        StatusPill(req.status, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
                                    }
                                    Text(req.content, style = MaterialTheme.typography.bodyMedium)
                                    if (req.status == "PENDING") {
                                        OutlinedTextField(
                                            value = replyText,
                                            onValueChange = { replyText = it },
                                            label = { Text("Moderator reply (optional)") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Button(onClick = { viewModel.reviewModerationRequest(s, req, "APPROVED", replyText) }) { Text("Accept") }
                                            OutlinedButton(onClick = { viewModel.reviewModerationRequest(s, req, "REJECTED", replyText) }) { Text("Reject") }
                                            TextButton(onClick = { viewModel.reviewModerationRequest(s, req, "BLOCKED", replyText) }) { Text("Block", color = BartaError) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> { // Join Requests
                    if (joinQueue.isEmpty()) {
                        item { AdminEmptyCard("No pending join requests", "Requests submitted via open, password, invite, face, or ID verification show here.") }
                    } else {
                        items(joinQueue, key = { it.id }) { req ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                        Column {
                                            Text(req.userName, style = MaterialTheme.typography.titleMedium)
                                            Text("Method: ${req.method}${if (req.inviteCode.isNotBlank()) " (${req.inviteCode})" else ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                        StatusPill(req.status, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (req.note.isNotBlank()) Text(req.note, style = MaterialTheme.typography.bodySmall)
                                    if (req.status == "PENDING") {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(onClick = { viewModel.reviewServerJoinRequest(s, req, true, "Welcome!") }) { Text("Approve") }
                                            OutlinedButton(onClick = { viewModel.reviewServerJoinRequest(s, req, false, "Declined") }) { Text("Reject") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> { // Members
                    items(members, key = { it.userId }) { member ->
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
                                BartaAvatar(member.displayName, member.avatarUrl, size = 40.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(member.displayName, style = MaterialTheme.typography.titleSmall)
                                    Text("${member.roleName}${if (member.positionTitle.isNotBlank()) " • ${member.positionTitle}" else ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    Text("Status: ${member.status}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                OutlinedButton(onClick = { editingMember = member }) { Text("Manage") }
                            }
                        }
                    }
                }
                3 -> { // Roles & 13 Permissions
                    item {
                        Button(onClick = { editingRole = null; showCreateRole = true }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Outlined.Add, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Create Custom Role")
                        }
                    }
                    items(roles, key = { it.id }) { role ->
                        val enabledCount = role.permissions.count { it.value }
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(role.name, style = MaterialTheme.typography.titleMedium)
                                    Text("$enabledCount / 13 permissions enabled • Priority ${role.priority}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                OutlinedButton(onClick = { editingRole = role; showCreateRole = true }) { Text("Permissions") }
                            }
                        }
                    }
                }
                4 -> { // Notices
                    item {
                        Button(onClick = { showCreateNotice = true }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Outlined.PushPin, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Publish Pinned Notice")
                        }
                    }
                    items(notices, key = { it.id }) { notice ->
                        val expired = notice.expiresAtEpochMs <= System.currentTimeMillis() || notice.archived
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(notice.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                    StatusPill(
                                        if (expired) "Archived" else SecurityUtils.formatCountdown(notice.expiresAtEpochMs),
                                        if (expired) MaterialTheme.colorScheme.surfaceVariant else BartaSuccessContainer,
                                        if (expired) MaterialTheme.colorScheme.onSurfaceVariant else BartaSuccess
                                    )
                                }
                                Text(notice.description, style = MaterialTheme.typography.bodySmall)
                                if (!expired) {
                                    TextButton(onClick = { viewModel.archiveNotice(s.id, notice.id) }) {
                                        Text("Archive now")
                                    }
                                }
                            }
                        }
                    }
                }
                5 -> { // Settings, Invites & Audit Logs
                    item {
                        ServerJoinSettingsCard(s, viewModel)
                    }
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Invitation Codes", style = MaterialTheme.typography.titleMedium)
                                    Button(onClick = { viewModel.createInviteCode(s.id, 25L) }) { Text("Generate") }
                                }
                                invites.forEach { inv ->
                                    Text("${inv.code} • ${inv.usedCount}/${inv.maxUses} uses", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                    item { Text("Moderation Audit Log", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary) }
                    items(logs.take(30), key = { it.id }) { log ->
                        Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("${log.action} • ${log.actorName}", style = MaterialTheme.typography.titleSmall)
                                Text(log.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateRole) {
        RoleEditorDialog(
            existing = editingRole,
            onDismiss = { showCreateRole = false },
            onSave = { name, colorHex, priority, perms ->
                viewModel.saveCustomRole(serverId, editingRole?.id, name, colorHex, priority, perms) {
                    showCreateRole = false
                }
            }
        )
    }

    if (showCreateNotice && server != null) {
        NoticeComposerDialog(
            onDismiss = { showCreateNotice = false },
            onPublish = { title, desc, hours, imageUrl ->
                viewModel.publishNotice(server!!, title, desc, hours, imageUrl) {
                    showCreateNotice = false
                }
            }
        )
    }

    editingMember?.let { member ->
        val s = server ?: return@let
        ManageMemberDialog(
            member = member,
            roles = roles,
            isOwner = s.ownerId == viewModel.currentUserId,
            onDismiss = { editingMember = null },
            onSave = { roleId, roleName, title, label, status ->
                viewModel.updateMemberIdentity(s, member, roleId, roleName, title, label, status)
                editingMember = null
            },
            onRemove = {
                viewModel.removeServerMember(s, member.userId)
                editingMember = null
            },
            onTransferOwner = {
                viewModel.transferOwnership(s, member.userId)
                editingMember = null
            }
        )
    }
}

@Composable
private fun AdminEmptyCard(title: String, subtitle: String) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun RoleEditorDialog(
    existing: ServerRole?,
    onDismiss: () -> Unit,
    onSave: (String, String, Long, Map<String, Boolean>) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var priority by remember { mutableStateOf((existing?.priority ?: 20L).toString()) }
    var perms by remember {
        mutableStateOf(
            ServerPermissionKeys.allWithLabels.associate { (k, _) ->
                k to (existing?.permissions?.get(k) ?: false)
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing != null) "Edit Role: ${existing.name}" else "New Custom Role") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Role name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = priority, onValueChange = { priority = it.filter(Char::isDigit) }, label = { Text("Priority (0–100)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text("13 Independent Permissions", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                ServerPermissionKeys.allWithLabels.forEach { (key, label) ->
                    ToggleRow(label, perms[key] == true) { checked ->
                        perms = perms.toMutableMap().apply { put(key, checked) }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, existing?.colorHex ?: "#1360EC", priority.toLongOrNull() ?: 20L, perms) },
                enabled = name.trim().length >= 2
            ) { Text("Save Role") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun NoticeComposerDialog(
    onDismiss: () -> Unit,
    onPublish: (String, String, Long, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var imageUrl by remember { mutableStateOf("") }
    var hours by remember { mutableLongStateOf(24L) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Publish Pinned Notice") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Stays pinned at the top of the server above all incoming messages until expiration.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it.take(1500) }, label = { Text("Description *") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = imageUrl, onValueChange = { imageUrl = it }, label = { Text("Image URL (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Auto-expires after", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(6L to "6h", 24L to "1d", 72L to "3d", 168L to "7d").forEach { (h, label) ->
                        FilterChip(selected = hours == h, onClick = { hours = h }, label = { Text(label) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onPublish(title, desc, hours, imageUrl) },
                enabled = title.trim().length >= 2 && desc.trim().length >= 2
            ) { Text("Pin Notice") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ManageMemberDialog(
    member: ServerMember,
    roles: List<ServerRole>,
    isOwner: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String) -> Unit,
    onRemove: () -> Unit,
    onTransferOwner: () -> Unit
) {
    var roleId by remember { mutableStateOf(member.roleId) }
    var roleName by remember { mutableStateOf(member.roleName) }
    var title by remember { mutableStateOf(member.positionTitle) }
    var label by remember { mutableStateOf(member.customLabel) }
    var status by remember { mutableStateOf(member.status) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(member.displayName) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Role (scoped strictly to this server)", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    roles.forEach { r ->
                        FilterChip(
                            selected = roleId == r.id,
                            onClick = { roleId = r.id; roleName = r.name },
                            label = { Text(r.name) }
                        )
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it.take(60) }, label = { Text("Designation / Position") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = label, onValueChange = { label = it.take(40) }, label = { Text("Custom Identity Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("ACTIVE", "RESTRICTED", "BANNED").forEach { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st) })
                    }
                }
                if (isOwner && member.roleId != "owner") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = onRemove) { Text("Remove", color = BartaError) }
                        TextButton(onClick = onTransferOwner) { Text("Transfer Ownership") }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = { onSave(roleId, roleName, title, label, status) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ServerJoinSettingsCard(server: BartaServer, viewModel: BartaViewModel) {
    var open by remember(server.id) { mutableStateOf(server.joinOpenRequest) }
    var pwEnabled by remember(server.id) { mutableStateOf(server.joinPasswordEnabled) }
    var newPw by remember { mutableStateOf("") }
    var invite by remember(server.id) { mutableStateOf(server.joinInviteEnabled) }
    var face by remember(server.id) { mutableStateOf(server.joinFaceVerifyRequired) }
    var idReq by remember(server.id) { mutableStateOf(server.joinIdVerifyRequired) }
    var archive by remember(server.id) { mutableStateOf(server.archiveExpiredNotices) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Joining & Security Settings", style = MaterialTheme.typography.titleMedium)
            ToggleRow("Open membership request", open) { open = it }
            ToggleRow("Password-protected joining", pwEnabled) { pwEnabled = it }
            if (pwEnabled) {
                OutlinedTextField(
                    value = newPw,
                    onValueChange = { newPw = it },
                    label = { Text("Rotate password (never displayed back)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            ToggleRow("Special invitation code", invite) { invite = it }
            ToggleRow("Require free face verification", face) { face = it }
            ToggleRow("Require ID card verification", idReq) { idReq = it }
            ToggleRow("Archive expired notices", archive) { archive = it }
            Button(
                onClick = { viewModel.updateServerJoinSettings(server.id, open, pwEnabled, newPw, invite, face, idReq, archive); newPw = "" },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Save Settings") }
        }
    }
}
