package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.Post
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.BartaViewModel
import com.example.ui.components.*
import com.example.ui.theme.BartaError

@Composable
fun ProfileScreen(
    userId: String,
    viewModel: BartaViewModel,
    onBack: () -> Unit,
    onStartChat: (UserProfile) -> Unit,
    onOpenVerification: () -> Unit
) {
    BackHandler { onBack() }
    val allProfilesState by viewModel.allProfiles.collectAsStateWithLifecycle()
    val myProfileState by viewModel.myProfile.collectAsStateWithLifecycle()
    val publicPostsState by viewModel.publicPosts.collectAsStateWithLifecycle()
    val myPostsState by viewModel.myPosts.collectAsStateWithLifecycle()
    val follows by viewModel.follows.collectAsStateWithLifecycle()
    val savedIds by viewModel.savedPostIds.collectAsStateWithLifecycle()
    val blockedUids by viewModel.blockedUids.collectAsStateWithLifecycle()

    val isMe = userId == viewModel.currentUserId
    val profile = if (isMe) {
        (myProfileState as? UiState.Success)?.data ?: viewModel.currentProfileOrFallback()
    } else {
        (allProfilesState as? UiState.Success)?.data?.firstOrNull { it.userId == userId }
            ?: UserProfile(userId = userId, fullName = "Barta Member", username = "member")
    }

    val postsPool = if (isMe) {
        (myPostsState as? UiState.Success)?.data.orEmpty()
    } else {
        (publicPostsState as? UiState.Success)?.data.orEmpty().filter { it.authorId == userId }
    }
    val allPublicPosts = (publicPostsState as? UiState.Success)?.data.orEmpty()
    val savedPosts = allPublicPosts.filter { it.id in savedIds }

    var activeTab by remember { mutableIntStateOf(0) } // 0=Posts, 1=Media, 2=Saved (if self)
    var showEdit by remember { mutableStateOf(false) }
    var showReport by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val coverPreview = if (LocalInspectionMode.current) painterResource(R.drawable.img_barta_default_cover) else null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
    ) {
        // Top header bar
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
                Text(profile.fullName, style = MaterialTheme.typography.titleLarge)
            }
            if (!isMe) {
                IconButton(onClick = { showReport = true }) {
                    Icon(Icons.Outlined.Flag, contentDescription = "Report user")
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "profile_header") {
                Column {
                    Box(modifier = Modifier.fillMaxWidth().height(170.dp)) {
                        AsyncImage(
                            model = profile.coverUrl.ifBlank { R.drawable.img_barta_default_cover },
                            contentDescription = "Profile cover photo",
                            placeholder = coverPreview,
                            error = coverPreview,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().height(132.dp)
                        )
                        BartaAvatar(
                            name = profile.fullName,
                            avatarUrl = profile.avatarUrl,
                            size = 86.dp,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(start = 16.dp)
                                .border(4.dp, MaterialTheme.colorScheme.background, CircleShape)
                        )
                        if (isMe) {
                            OutlinedButton(
                                onClick = { showEdit = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(end = 16.dp, bottom = 4.dp)
                            ) {
                                Icon(Icons.Outlined.Edit, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Edit Profile")
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = profile.fullName,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold
                            )
                            VerifiedBadge(profile.verified, profile.fullName, profile.verificationLabel)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "@${profile.username}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (profile.bartaId.isNotBlank()) {
                                AssistChip(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(profile.bartaId))
                                        viewModel.showToast("Copied ${profile.bartaId}")
                                    },
                                    label = { Text(profile.bartaId, style = MaterialTheme.typography.labelSmall) },
                                    leadingIcon = { Icon(Icons.Outlined.ContentCopy, null, modifier = Modifier.size(14.dp)) }
                                )
                            }
                        }

                        if (profile.bio.isNotBlank()) {
                            Text(profile.bio, style = MaterialTheme.typography.bodyMedium)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            StatBlock(profile.postsCount.toString(), "Posts")
                            StatBlock(profile.followersCount.toString(), "Followers")
                            StatBlock(profile.followingCount.toString(), "Following")
                        }

                        if (isMe && !profile.verified) {
                            OutlinedButton(
                                onClick = onOpenVerification,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.VerifiedUser, null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text("Get Free Blue Verification Badge")
                            }
                        }

                        if (!isMe) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val following = userId in follows
                                Button(
                                    onClick = { viewModel.toggleFollow(userId, "USER", following) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (following) "Following" else "Follow")
                                }
                                OutlinedButton(
                                    onClick = { onStartChat(profile) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.ChatBubbleOutline, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Message")
                                }
                                IconButton(
                                    onClick = { viewModel.toggleBlockUser(userId, userId in blockedUids) }
                                ) {
                                    Icon(
                                        Icons.Outlined.Block,
                                        contentDescription = "Block user",
                                        tint = if (userId in blockedUids) BartaError else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    val tabs = if (isMe) listOf("Posts", "Media", "Saved") else listOf("Posts", "Media")
                    TabRow(selectedTabIndex = activeTab) {
                        tabs.forEachIndexed { idx, title ->
                            Tab(selected = activeTab == idx, onClick = { activeTab = idx }, text = { Text(title) })
                        }
                    }
                }
            }

            val shownPosts: List<Post> = when (activeTab) {
                1 -> postsPool.filter { it.mediaUrls.isNotEmpty() }
                2 -> savedPosts
                else -> postsPool
            }

            if (shownPosts.isEmpty()) {
                item {
                    BartaEmptyState(
                        title = "Nothing here yet",
                        subtitle = when (activeTab) {
                            1 -> "Shared photos and videos will appear here."
                            2 -> "Save posts from the Home feed to revisit them anytime."
                            else -> "Posts published by ${profile.fullName} will show up here."
                        }
                    )
                }
            } else {
                items(shownPosts, key = { it.id }) { post ->
                    Box(modifier = Modifier.padding(horizontal = 12.dp)) {
                        PostCard(
                            post = post,
                            viewModel = viewModel,
                            isOwner = post.authorId == viewModel.currentUserId,
                            isSaved = post.id in savedIds,
                            onOpenAuthor = {},
                            onComment = {},
                            onEdit = {},
                            onDelete = { viewModel.deletePost(post.id) },
                            onReport = { showReport = true },
                            onHide = { viewModel.hidePost(post.id) },
                            onToggleSave = { viewModel.toggleSavePost(post.id, post.id in savedIds) }
                        )
                    }
                }
            }
        }
    }

    if (showEdit) {
        EditProfileDialog(
            profile = profile,
            onDismiss = { showEdit = false },
            onSave = { name, handle, bio, avatar, cover, priv ->
                viewModel.updateProfile(name, handle, bio, avatar, cover, priv) { showEdit = false }
            }
        )
    }

    if (showReport) {
        ReportDialog(
            targetLabel = profile.fullName,
            onDismiss = { showReport = false },
            onSubmit = { reason, details ->
                viewModel.submitReport("USER", profile.userId, profile.userId, reason, details) { showReport = false }
            }
        )
    }
}

@Composable
private fun StatBlock(value: String, label: String) {
    Column {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun EditProfileDialog(
    profile: UserProfile,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, Boolean) -> Unit
) {
    var name by remember { mutableStateOf(profile.fullName) }
    var handle by remember { mutableStateOf(profile.username) }
    var bio by remember { mutableStateOf(profile.bio) }
    var avatar by remember { mutableStateOf(profile.avatarUrl) }
    var cover by remember { mutableStateOf(profile.coverUrl) }
    var priv by remember { mutableStateOf(profile.privateProfile) }

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) avatar = uri.toString()
    }
    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) cover = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Photo") }
                    OutlinedButton(
                        onClick = { coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Cover") }
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = handle, onValueChange = { handle = it.lowercase().replace(Regex("[^a-z0-9_]"), "") }, label = { Text("Username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = bio, onValueChange = { bio = it.take(300) }, label = { Text("Bio") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Private account", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = priv, onCheckedChange = { priv = it })
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name, handle, bio, avatar, cover, priv) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
