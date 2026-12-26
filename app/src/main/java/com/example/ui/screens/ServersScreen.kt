package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.*
import com.example.ui.BartaViewModel
import com.example.ui.components.BartaAvatar
import com.example.ui.components.BartaEmptyState
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.BartaCobalt
import com.example.ui.theme.BartaWarning
import com.example.ui.theme.BartaWarningContainer

@Composable
fun ServersDirectorySection(
    viewModel: BartaViewModel,
    myServers: List<BartaServer>,
    discoverServers: List<BartaServer>,
    onOpenServer: (String) -> Unit,
    onCreateServer: () -> Unit
) {
    var joinTarget by remember { mutableStateOf<BartaServer?>(null) }
    val otherPublic = discoverServers.filter { srv -> myServers.none { it.id == srv.id } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp, 12.dp, 12.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (myServers.isEmpty() && otherPublic.isEmpty()) {
            item {
                BartaEmptyState(
                    title = "Launch a Barta Server",
                    subtitle = "Create a customizable community with pinned expiring notices, custom roles, 13 granular permissions, and a moderator approval queue.",
                    actionLabel = "Create Server",
                    onAction = onCreateServer
                )
            }
        }

        if (myServers.isNotEmpty()) {
            item {
                Text(
                    "Your Servers",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            items(myServers, key = { "my_${it.id}" }) { server ->
                ServerCard(
                    server = server,
                    joined = true,
                    onClick = { onOpenServer(server.id) }
                )
            }
        }

        if (otherPublic.isNotEmpty()) {
            item {
                Text(
                    "Discover Servers",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                )
            }
            items(otherPublic, key = { "pub_${it.id}" }) { server ->
                ServerCard(
                    server = server,
                    joined = false,
                    onClick = { joinTarget = server }
                )
            }
        }
    }

    joinTarget?.let { server ->
        ServerJoinDialog(
            server = server,
            myVerified = viewModel.currentProfileOrFallback().verified,
            onDismiss = { joinTarget = null },
            onSubmit = { method, code, note ->
                viewModel.submitServerJoinRequest(server, method, code, note) { joinTarget = null }
            }
        )
    }
}

@Composable
private fun ServerCard(
    server: BartaServer,
    joined: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BartaAvatar(server.name, server.avatarUrl, size = 48.dp)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(server.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${server.serverCode} • ${server.memberCount} members", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                StatusPill(
                    label = if (joined) "Joined" else "Request",
                    containerColor = if (joined) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (joined) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (server.description.isNotBlank()) {
                Text(server.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (server.joinOpenRequest) StatusPill("Open Request", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                if (server.joinPasswordEnabled) StatusPill("Password", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.primary)
                if (server.joinInviteEnabled) StatusPill("Invite", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                if (server.joinFaceVerifyRequired) StatusPill("Face Verified", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
                if (server.joinIdVerifyRequired) StatusPill("ID Verified", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
fun CreateServerDialog(
    onDismiss: () -> Unit,
    onCreate: (
        name: String,
        desc: String,
        discoverable: Boolean,
        openJoin: Boolean,
        password: String,
        invite: Boolean,
        faceReq: Boolean,
        idReq: Boolean
    ) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var discoverable by remember { mutableStateOf(true) }
    var openJoin by remember { mutableStateOf(true) }
    var password by remember { mutableStateOf("") }
    var invite by remember { mutableStateOf(true) }
    var faceReq by remember { mutableStateOf(false) }
    var idReq by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Barta Server") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Server name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it.take(500) }, label = { Text("Description") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                Text("Joining methods", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                ToggleRow("Publicly discoverable", discoverable) { discoverable = it }
                ToggleRow("Open membership request", openJoin) { openJoin = it }
                ToggleRow("Invitation code joining", invite) { invite = it }
                ToggleRow("Require free face verification", faceReq) { faceReq = it }
                ToggleRow("Require platform ID verification", idReq) { idReq = it }
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Server password (optional, salted SHA-256)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name, desc, discoverable, openJoin, password, invite, faceReq, idReq) },
                enabled = name.trim().length >= 2,
                modifier = Modifier.testTag("create_server_confirm")
            ) { Text("Create Server") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ServerJoinDialog(
    server: BartaServer,
    myVerified: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (method: String, code: String, note: String) -> Unit
) {
    val methods = buildList {
        if (server.joinOpenRequest) add("OPEN" to "Open Request")
        if (server.joinPasswordEnabled) add("PASSWORD" to "Password")
        if (server.joinInviteEnabled) add("INVITE" to "Invite Code")
        if (server.joinFaceVerifyRequired) add("FACE_VERIFY" to "Face Verification")
        if (server.joinIdVerifyRequired) add("ID_VERIFY" to "ID Verification")
        if (isEmpty()) add("OPEN" to "Open Request")
    }
    var selected by remember { mutableStateOf(methods.first().first) }
    var code by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Join ${server.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(server.description.ifBlank { "Submit a membership request to the server admins." }, style = MaterialTheme.typography.bodySmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    methods.forEach { (key, label) ->
                        FilterChip(selected = selected == key, onClick = { selected = key }, label = { Text(label) })
                    }
                }
                if (selected == "INVITE" || selected == "PASSWORD") {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it },
                        label = { Text(if (selected == "INVITE") "Invitation code" else "Server password") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (selected == "FACE_VERIFY" && !myVerified) {
                    Text(
                        "You'll need Barta's free blue verification badge before requesting access with this method.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(300) },
                    label = { Text("Message to admins (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(selected, code, note) },
                enabled = !(selected == "FACE_VERIFY" && !myVerified)
            ) { Text("Send Request") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ServerRoomScreen(
    serverId: String,
    viewModel: BartaViewModel,
    onBack: () -> Unit,
    onOpenAdminPanel: (String) -> Unit
) {
    BackHandler { onBack() }
    val server by remember(serverId) { viewModel.serverFlow(serverId) }.collectAsStateWithLifecycle(initialValue = null)
    val members by remember(serverId) { viewModel.serverMembersFlow(serverId) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val roles by remember(serverId) { viewModel.serverRolesFlow(serverId) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val notices by remember(serverId) { viewModel.serverAnnouncementsFlow(serverId) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val messages by remember(serverId) { viewModel.serverMessagesFlow(serverId) }.collectAsStateWithLifecycle(initialValue = emptyList())

    val currentMember = members.firstOrNull { it.userId == viewModel.currentUserId }
    val currentRole = roles.firstOrNull { it.id == currentMember?.roleId }
    val isOwnerOrAdmin = server?.let { it.ownerId == viewModel.currentUserId || viewModel.currentUserId in it.adminUids || viewModel.isPlatformAdmin } == true

    fun canDo(perm: String): Boolean {
        if (isOwnerOrAdmin) return true
        val overrideVal = currentMember?.overridePermissions?.get(perm)
        if (overrideVal != null) return overrideVal
        return currentRole?.permissions?.get(perm) ?: (perm == ServerPermissionKeys.SEND_MOD_REQUESTS)
    }

    val nowMs = System.currentTimeMillis()
    val activeNotices = remember(notices, nowMs) {
        notices.filter { !it.archived && it.expiresAtEpochMs > nowMs }
    }

    var draft by remember { mutableStateOf("") }
    var sendType by remember { mutableStateOf("TEXT") }
    var showModRequestDialog by remember { mutableStateOf(false) }

    val canSendSelected = when (sendType) {
        "PHOTO" -> canDo(ServerPermissionKeys.SEND_PHOTOS)
        "VOICE" -> canDo(ServerPermissionKeys.SEND_VOICE)
        "FILE" -> canDo(ServerPermissionKeys.SEND_FILES)
        "LINK" -> canDo(ServerPermissionKeys.SHARE_LINKS)
        else -> canDo(ServerPermissionKeys.SEND_TEXT)
    }

    val coverPreview = if (LocalInspectionMode.current) painterResource(R.drawable.img_barta_default_cover) else null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
    ) {
        // Server Top Header
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
                BartaAvatar(server?.name ?: "Server", server?.avatarUrl.orEmpty(), size = 38.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(server?.name ?: "Loading server...", style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${server?.serverCode.orEmpty()} • ${server?.memberCount ?: 1} members", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (isOwnerOrAdmin || canDo(ServerPermissionKeys.MODERATE_CONTENT)) {
                    IconButton(
                        onClick = { onOpenAdminPanel(serverId) },
                        modifier = Modifier.testTag("server_admin_button")
                    ) {
                        Icon(Icons.Outlined.AdminPanelSettings, contentDescription = "Server Administration")
                    }
                }
            }
        }

        // === STICKY PINNED NOTICE AREA ===
        // Locked permanently ABOVE the scrolling message feed. New messages NEVER push active notices away.
        if (activeNotices.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                tonalElevation = 3.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                    .testTag("server_pinned_notices_area")
            ) {
                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Outlined.PushPin, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Text(
                            "PINNED ${if (activeNotices.size == 1) "NOTICE" else "NOTICES (${activeNotices.size})"}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(activeNotices, key = { it.id }) { notice ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .widthIn(min = 260.dp, max = 330.dp)
                                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f), RoundedCornerShape(14.dp))
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(notice.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                        StatusPill(
                                            label = SecurityUtils.formatCountdown(notice.expiresAtEpochMs),
                                            containerColor = BartaWarningContainer,
                                            contentColor = BartaWarning
                                        )
                                    }
                                    Text(notice.description, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    if (!notice.imageUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = notice.imageUrl,
                                            contentDescription = "Notice attachment",
                                            placeholder = coverPreview,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxWidth().height(72.dp).clip(RoundedCornerShape(8.dp))
                                        )
                                    }
                                    Text("By ${notice.creatorName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Messages feed (scrolls independently BELOW the pinned notice header)
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text(
                            "No server messages yet. Start the discussion!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(messages, key = { it.id }) { msg ->
                    ServerMessageRow(msg)
                }
            }
        }

        // Permission-Aware Composer
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
            Column(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("TEXT" to "Text", "PHOTO" to "Photo", "VOICE" to "Voice", "FILE" to "File", "LINK" to "Link").forEach { (key, label) ->
                        FilterChip(
                            selected = sendType == key,
                            onClick = { sendType = key },
                            label = { Text(label) }
                        )
                    }
                }

                if (!canSendSelected) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Direct $sendType sending is restricted for your role.",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            Button(onClick = { showModRequestDialog = true }) {
                                Text("Request Review")
                            }
                        }
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it.take(2000) },
                            placeholder = { Text("Message ${server?.name ?: "server"}...") },
                            singleLine = true,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.weight(1f).testTag("server_message_input")
                        )
                        IconButton(
                            onClick = {
                                viewModel.sendServerMessage(
                                    serverId = serverId,
                                    member = currentMember,
                                    messageType = sendType,
                                    text = draft,
                                    voiceDurationSec = if (sendType == "VOICE") 5L else 0L
                                ) { draft = "" }
                            },
                            enabled = draft.isNotBlank()
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send", tint = BartaCobalt)
                        }
                    }
                }
            }
        }
    }

    if (showModRequestDialog) {
        var reqContent by remember { mutableStateOf(draft) }
        AlertDialog(
            onDismissRequest = { showModRequestDialog = false },
            title = { Text("Send $sendType Request to Moderators") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Moderators will review this request and can approve, reject, reply, or block further requests.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = reqContent,
                        onValueChange = { reqContent = it.take(2000) },
                        label = { Text("Message or link for review") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.submitModerationRequest(serverId, sendType, reqContent) {
                            showModRequestDialog = false
                            draft = ""
                        }
                    },
                    enabled = reqContent.isNotBlank()
                ) { Text("Submit Request") }
            },
            dismissButton = { TextButton(onClick = { showModRequestDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ServerMessageRow(msg: ServerMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        BartaAvatar(msg.senderName, msg.senderAvatar, size = 38.dp)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                Text(msg.senderName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                VerifiedBadge(msg.senderVerified, msg.senderName)
                if (msg.senderRoleName.isNotBlank()) {
                    StatusPill(msg.senderRoleName, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
                }
                if (msg.senderPositionTitle.isNotBlank()) {
                    StatusPill(msg.senderPositionTitle, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                }
                if (msg.senderLabel.isNotBlank()) {
                    StatusPill(msg.senderLabel, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    SecurityUtils.formatRelativeTime(msg.createdAt?.toDate()?.time ?: 0L),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(msg.text, style = MaterialTheme.typography.bodyMedium)
            if (msg.messageType != "TEXT") {
                Text(msg.messageType, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
