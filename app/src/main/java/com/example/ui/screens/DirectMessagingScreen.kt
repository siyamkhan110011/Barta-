package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.*
import com.example.ui.BartaViewModel
import com.example.ui.components.BartaAvatar
import com.example.ui.components.BartaEmptyState
import com.example.ui.components.ReportDialog
import com.example.ui.components.StatusPill
import com.example.ui.theme.BartaCobalt
import com.example.ui.theme.BartaError

@Composable
fun MessagesHubScreen(
    viewModel: BartaViewModel,
    initialTab: Int = 0,
    onOpenConversation: (Conversation, UserProfile?) -> Unit,
    onOpenServer: (String) -> Unit
) {
    var tabIndex by remember { mutableIntStateOf(initialTab) } // 0 = Chats, 1 = Servers
    var showNewChat by remember { mutableStateOf(false) }
    var showCreateServer by remember { mutableStateOf(false) }
    var showRequestsOnly by remember { mutableStateOf(false) }

    val convsState by viewModel.conversations.collectAsStateWithLifecycle()
    val directoryState by viewModel.allProfiles.collectAsStateWithLifecycle()
    val myServersState by viewModel.myServers.collectAsStateWithLifecycle()
    val discoverServersState by viewModel.discoverServers.collectAsStateWithLifecycle()

    val directory = (directoryState as? UiState.Success)?.data.orEmpty()
    val allConvs = (convsState as? UiState.Success)?.data.orEmpty()
    val pendingReqCount = allConvs.count { it.requestStatus == "PENDING" && it.initiatorId != viewModel.currentUserId }
    val filteredConvs = if (showRequestsOnly) {
        allConvs.filter { it.requestStatus == "PENDING" }
    } else {
        allConvs.filter { it.requestStatus != "DECLINED" }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { if (tabIndex == 1) showCreateServer = true else showNewChat = true },
                icon = { Icon(if (tabIndex == 1) Icons.Outlined.AddModerator else Icons.Outlined.Chat, null) },
                text = { Text(if (tabIndex == 1) "New Server" else "New Chat") },
                containerColor = BartaCobalt,
                contentColor = Color.White
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (tabIndex == 1) "Barta Servers" else "Messages",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (tabIndex == 0 && pendingReqCount > 0) {
                            FilterChip(
                                selected = showRequestsOnly,
                                onClick = { showRequestsOnly = !showRequestsOnly },
                                label = { Text("Requests ($pendingReqCount)") }
                            )
                        }
                    }
                    TabRow(selectedTabIndex = tabIndex) {
                        Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("Direct Chats") })
                        Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("Servers") })
                    }
                }
            }

            if (tabIndex == 0) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp, 12.dp, 12.dp, 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (filteredConvs.isEmpty()) {
                        item {
                            BartaEmptyState(
                                title = "No conversations yet",
                                subtitle = "Start a private real-time chat with anyone on Barta using text, photos, or voice messages.",
                                actionLabel = "Start a Chat",
                                onAction = { showNewChat = true }
                            )
                        }
                    } else {
                        items(filteredConvs, key = { it.id }) { conv ->
                            val otherUid = conv.participantUids.firstOrNull { it != viewModel.currentUserId }.orEmpty()
                            val otherName = conv.participantNames[otherUid]
                                ?: directory.firstOrNull { it.userId == otherUid }?.fullName
                                ?: "Barta Member"
                            val otherAvatar = conv.participantAvatars[otherUid]
                                ?: directory.firstOrNull { it.userId == otherUid }?.avatarUrl.orEmpty()
                            val recipient = directory.firstOrNull { it.userId == otherUid }
                                ?: UserProfile(userId = otherUid, fullName = otherName, avatarUrl = otherAvatar)

                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                                    .clickable { onOpenConversation(conv, recipient) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    BartaAvatar(otherName, otherAvatar, size = 48.dp)
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(otherName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            if (conv.requestStatus == "PENDING") {
                                                StatusPill("Request", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                        Text(
                                            conv.lastMessage.ifBlank { "No messages yet" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        SecurityUtils.formatRelativeTime(conv.updatedAt?.toDate()?.time ?: 0L),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                ServersDirectorySection(
                    viewModel = viewModel,
                    myServers = (myServersState as? UiState.Success)?.data.orEmpty(),
                    discoverServers = (discoverServersState as? UiState.Success)?.data.orEmpty(),
                    onOpenServer = onOpenServer,
                    onCreateServer = { showCreateServer = true }
                )
            }
        }
    }

    if (showNewChat) {
        val candidates = directory.filter { it.userId != viewModel.currentUserId }
        AlertDialog(
            onDismissRequest = { showNewChat = false },
            title = { Text("Start a Conversation") },
            text = {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (candidates.isEmpty()) {
                        item { Text("No other members found yet. Invite friends to join Barta!", style = MaterialTheme.typography.bodySmall) }
                    } else {
                        items(candidates, key = { it.userId }) { user ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().clickable {
                                    showNewChat = false
                                    val convId = SecurityUtils.conversationIdFor(viewModel.currentUserId, user.userId)
                                    onOpenConversation(
                                        Conversation(
                                            id = convId,
                                            participantUids = listOf(viewModel.currentUserId, user.userId).sorted(),
                                            participantNames = mapOf(user.userId to user.fullName),
                                            participantAvatars = mapOf(user.userId to user.avatarUrl),
                                            initiatorId = viewModel.currentUserId
                                        ),
                                        user
                                    )
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    BartaAvatar(user.fullName, user.avatarUrl, size = 38.dp)
                                    Column {
                                        Text(user.fullName, style = MaterialTheme.typography.titleSmall)
                                        Text("@${user.username}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showNewChat = false }) { Text("Close") } }
        )
    }

    if (showCreateServer) {
        CreateServerDialog(
            onDismiss = { showCreateServer = false },
            onCreate = { name, desc, discoverable, openJoin, password, invite, faceReq, idReq ->
                viewModel.createServer(name, desc, discoverable, openJoin, password, invite, faceReq, idReq) { serverId ->
                    showCreateServer = false
                    onOpenServer(serverId)
                }
            }
        )
    }
}

@Composable
fun DirectChatDetailScreen(
    conversation: Conversation,
    recipient: UserProfile,
    viewModel: BartaViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val messages by remember(conversation.id) { viewModel.directMessagesFlow(conversation.id) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val blockedUids by viewModel.blockedUids.collectAsStateWithLifecycle()

    var draft by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<DirectMessage?>(null) }
    var reportMsg by remember { mutableStateOf<DirectMessage?>(null) }
    var recordingVoice by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            viewModel.sendDirectMessage(
                recipient = recipient,
                messageType = "PHOTO",
                text = draft.ifBlank { "Sent a photo" },
                mediaUrl = uri.toString(),
                replyToId = replyTarget?.id.orEmpty(),
                replyPreview = replyTarget?.text.orEmpty()
            )
            draft = ""
            replyTarget = null
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            recordingVoice = true
        } else {
            viewModel.showToast("Microphone permission is needed to record voice messages.")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
                BartaAvatar(recipient.fullName, recipient.avatarUrl, size = 38.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(recipient.fullName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("@${recipient.username}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { viewModel.toggleBlockUser(recipient.userId, recipient.userId in blockedUids) }) {
                    Icon(Icons.Outlined.Block, contentDescription = "Block user", tint = if (recipient.userId in blockedUids) BartaError else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Message request banner
        if (conversation.requestStatus == "PENDING" && conversation.initiatorId != viewModel.currentUserId) {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Accept message request?", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = { viewModel.updateConversationStatus(conversation.id, "DECLINED"); onBack() }) { Text("Decline") }
                    Button(onClick = { viewModel.updateConversationStatus(conversation.id, "ACCEPTED") }) { Text("Accept") }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                        Text("Say hello to ${recipient.fullName}.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                items(messages, key = { it.id }) { msg ->
                    val mine = msg.senderId == viewModel.currentUserId
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (mine) Alignment.End else Alignment.Start
                    ) {
                        Surface(
                            color = if (mine) BartaCobalt else MaterialTheme.colorScheme.surface,
                            contentColor = if (mine) Color.White else MaterialTheme.colorScheme.onSurface,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .widthIn(max = 290.dp)
                                .clickable { replyTarget = msg }
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (msg.replyPreview.isNotBlank()) {
                                    Text(
                                        "↪ ${msg.replyPreview}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (mine) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (msg.messageType == "PHOTO" && msg.mediaUrl.isNotBlank() && !msg.deleted) {
                                    AsyncImage(
                                        model = msg.mediaUrl,
                                        contentDescription = "Photo message",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(12.dp))
                                    )
                                }
                                if (msg.messageType == "VOICE" && !msg.deleted) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Outlined.Mic, null, modifier = Modifier.size(18.dp))
                                        Text("Voice clip • ${msg.voiceDurationSec}s", style = MaterialTheme.typography.bodyMedium)
                                    }
                                } else {
                                    Text(msg.text, style = MaterialTheme.typography.bodyMedium)
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        SecurityUtils.formatRelativeTime(msg.createdAt?.toDate()?.time ?: 0L),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (mine) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (mine && !msg.deleted) {
                                        Text(
                                            msg.deliveryStatus.lowercase().replaceFirstChar { it.uppercase() },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.75f)
                                        )
                                    }
                                }
                            }
                        }
                        if (!msg.deleted) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (mine) {
                                    TextButton(
                                        onClick = { viewModel.deleteDirectMessage(conversation.id, msg.id) },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                        modifier = Modifier.height(48.dp)
                                    ) { Text("Delete", style = MaterialTheme.typography.labelSmall) }
                                } else {
                                    TextButton(
                                        onClick = { reportMsg = msg },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                        modifier = Modifier.height(48.dp)
                                    ) { Text("Report", style = MaterialTheme.typography.labelSmall) }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Reply indicator
        replyTarget?.let { target ->
            Row(
                modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Replying to: ${target.text.take(40)}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                TextButton(onClick = { replyTarget = null }) { Text("Cancel") }
            }
        }

        if (recordingVoice) {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Mic, null, tint = MaterialTheme.colorScheme.primary)
                        Text("Voice clip ready to attach", style = MaterialTheme.typography.bodyMedium)
                    }
                    Row {
                        TextButton(onClick = { recordingVoice = false }) { Text("Discard") }
                        Button(onClick = {
                            recordingVoice = false
                            viewModel.sendDirectMessage(recipient, "VOICE", "Voice message", voiceDurationSec = 5L)
                        }) { Text("Send") }
                    }
                }
            }
        }

        // Composer
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                    Icon(Icons.Outlined.PhotoLibrary, contentDescription = "Attach photo")
                }
                IconButton(onClick = {
                    val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                    if (hasPerm) recordingVoice = true else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }) {
                    Icon(Icons.Outlined.Mic, contentDescription = "Record voice message")
                }
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(2000) },
                    placeholder = { Text("Write a message...") },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        viewModel.sendDirectMessage(
                            recipient = recipient,
                            messageType = "TEXT",
                            text = draft,
                            replyToId = replyTarget?.id.orEmpty(),
                            replyPreview = replyTarget?.text.orEmpty()
                        )
                        draft = ""
                        replyTarget = null
                    },
                    enabled = draft.isNotBlank()
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }

    reportMsg?.let { msg ->
        ReportDialog(
            targetLabel = "message",
            onDismiss = { reportMsg = null },
            onSubmit = { reason, details ->
                viewModel.submitReport("MESSAGE", msg.id, msg.senderId, reason, details) { reportMsg = null }
            }
        )
    }
}
