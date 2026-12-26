package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.*
import com.example.ui.BartaViewModel
import com.example.ui.components.*
import com.example.ui.theme.BartaCobalt
import com.example.ui.theme.BartaError

@Composable
fun HomeFeedScreen(
    viewModel: BartaViewModel,
    onOpenProfile: (String) -> Unit,
    onStartChatWith: (UserProfile) -> Unit
) {
    val myProfileState by viewModel.myProfile.collectAsStateWithLifecycle()
    val postsState by viewModel.publicPosts.collectAsStateWithLifecycle()
    val myPostsState by viewModel.myPosts.collectAsStateWithLifecycle()
    val pagesState by viewModel.pages.collectAsStateWithLifecycle()
    val profilesState by viewModel.allProfiles.collectAsStateWithLifecycle()
    val follows by viewModel.follows.collectAsStateWithLifecycle()
    val savedIds by viewModel.savedPostIds.collectAsStateWithLifecycle()
    val hiddenIds by viewModel.hiddenPostIds.collectAsStateWithLifecycle()
    val blockedUids by viewModel.blockedUids.collectAsStateWithLifecycle()
    val mutedUids by viewModel.mutedUids.collectAsStateWithLifecycle()

    val myProfile = (myProfileState as? UiState.Success)?.data ?: viewModel.currentProfileOrFallback()
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = For You, 1 = Following, 2 = Pages
    var showComposer by remember { mutableStateOf(false) }
    var editingPost by remember { mutableStateOf<Post?>(null) }
    var commentPost by remember { mutableStateOf<Post?>(null) }
    var reportPost by remember { mutableStateOf<Post?>(null) }
    var showCreatePage by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }

    val allFeedPosts = remember(postsState, myPostsState, hiddenIds, blockedUids, mutedUids) {
        val pub = (postsState as? UiState.Success)?.data.orEmpty()
        val mine = (myPostsState as? UiState.Success)?.data.orEmpty()
        (pub + mine)
            .distinctBy { it.id }
            .filter { it.id !in hiddenIds && it.authorId !in blockedUids && it.authorId !in mutedUids }
            .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
    }

    val displayedPosts = remember(allFeedPosts, selectedTab, follows, viewModel.currentUserId) {
        when (selectedTab) {
            1 -> allFeedPosts.filter { it.authorId in follows || it.pageId in follows || it.authorId == viewModel.currentUserId }
            else -> allFeedPosts
        }
    }

    val pages = (pagesState as? UiState.Success)?.data.orEmpty()
    val directory = (profilesState as? UiState.Success)?.data.orEmpty()

    if (showSearch) {
        SearchOverlayScreen(
            profiles = directory,
            pages = pages,
            posts = allFeedPosts,
            follows = follows,
            currentUid = viewModel.currentUserId,
            onClose = { showSearch = false },
            onOpenProfile = {
                showSearch = false
                onOpenProfile(it)
            },
            onToggleFollow = { id, type, following -> viewModel.toggleFollow(id, type, following) },
            onStartChat = {
                showSearch = false
                onStartChatWith(it)
            }
        )
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    if (selectedTab == 2) showCreatePage = true else showComposer = true
                },
                icon = { Icon(if (selectedTab == 2) Icons.Outlined.AddBusiness else Icons.Outlined.Edit, contentDescription = null) },
                text = { Text(if (selectedTab == 2) "New Page" else "Post") },
                containerColor = BartaCobalt,
                contentColor = Color.White,
                modifier = Modifier.testTag("home_compose_fab")
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            // Sticky modern brand top bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AsyncImage(
                                model = R.drawable.ic_barta_logo,
                                contentDescription = "Barta logo",
                                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp))
                            )
                            Text(
                                text = "Barta",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { showSearch = true },
                                modifier = Modifier.testTag("home_search_button")
                            ) {
                                Icon(Icons.Outlined.Search, contentDescription = "Search Barta")
                            }
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .clickable { onOpenProfile(viewModel.currentUserId) }
                                    .padding(4.dp)
                                    .testTag("home_profile_avatar")
                            ) {
                                BartaAvatar(myProfile.fullName, myProfile.avatarUrl, size = 34.dp)
                            }
                        }
                    }

                    // Segmented Feed Tabs
                    TabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.primary
                    ) {
                        listOf("For You", "Following", "Pages").forEachIndexed { idx, title ->
                            Tab(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                text = { Text(title, style = MaterialTheme.typography.labelLarge) },
                                modifier = Modifier.testTag("feed_tab_$idx")
                            )
                        }
                    }
                }
            }

            if (selectedTab == 2) {
                PagesDirectoryContent(
                    pages = pages,
                    follows = follows,
                    currentUid = viewModel.currentUserId,
                    onCreatePage = { showCreatePage = true },
                    onToggleFollowPage = { page, isFollowing ->
                        viewModel.toggleFollow(page.id, "PAGE", isFollowing)
                    }
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp, start = 12.dp, end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Quick compose card
                    item(key = "quick_compose") {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(18.dp),
                            tonalElevation = 1.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                                .clickable { showComposer = true }
                                .padding(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                BartaAvatar(myProfile.fullName, myProfile.avatarUrl, size = 40.dp)
                                Text(
                                    text = "Share something with your community...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    Icons.Outlined.PhotoLibrary,
                                    contentDescription = "Add media",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    // People to connect strip
                    val suggestedPeople = directory.filter { it.userId != viewModel.currentUserId && it.userId !in follows }.take(10)
                    if (suggestedPeople.isNotEmpty() && selectedTab == 0) {
                        item(key = "people_strip") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    "People on Barta",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(suggestedPeople, key = { it.userId }) { person ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.surface,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier
                                                .width(156.dp)
                                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                                                .clickable { onOpenProfile(person.userId) }
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                BartaAvatar(person.fullName, person.avatarUrl, size = 48.dp)
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        person.fullName,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    VerifiedBadge(person.verified, person.fullName)
                                                }
                                                Text(
                                                    "@${person.username}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                                FilledTonalButton(
                                                    onClick = { viewModel.toggleFollow(person.userId, "USER", false) },
                                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                                ) {
                                                    Text("Follow", style = MaterialTheme.typography.labelLarge)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    when (postsState) {
                        is UiState.Loading -> {
                            item {
                                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator()
                                }
                            }
                        }
                        is UiState.Error -> {
                            item {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        (postsState as UiState.Error).message,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                        }
                        is UiState.Success -> {
                            if (displayedPosts.isEmpty()) {
                                item {
                                    BartaEmptyState(
                                        title = if (selectedTab == 1) "Your following feed is quiet" else "Start the conversation",
                                        subtitle = if (selectedTab == 1) "Follow people or pages to see their latest posts here." else "Publish Barta's first live post with text, photos, video, hashtags, or mentions.",
                                        actionLabel = "Create Post",
                                        onAction = { showComposer = true }
                                    )
                                }
                            } else {
                                items(displayedPosts, key = { it.id }) { post ->
                                    PostCard(
                                        post = post,
                                        viewModel = viewModel,
                                        isOwner = post.authorId == viewModel.currentUserId,
                                        isSaved = post.id in savedIds,
                                        onOpenAuthor = { onOpenProfile(post.authorId) },
                                        onComment = { commentPost = post },
                                        onEdit = { editingPost = post },
                                        onDelete = { viewModel.deletePost(post.id) },
                                        onReport = { reportPost = post },
                                        onHide = { viewModel.hidePost(post.id) },
                                        onToggleSave = { viewModel.toggleSavePost(post.id, post.id in savedIds) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showComposer || editingPost != null) {
        PostComposerDialog(
            editing = editingPost,
            myPages = pages.filter { viewModel.currentUserId in it.adminUids },
            onDismiss = {
                showComposer = false
                editingPost = null
            },
            onSubmit = { content, mediaUrls, mediaType, visibility, selectedPage ->
                val edit = editingPost
                if (edit != null) {
                    viewModel.editPost(edit.id, content, visibility) { editingPost = null }
                } else {
                    viewModel.createPost(content, mediaUrls, mediaType, visibility, selectedPage) { showComposer = false }
                }
            }
        )
    }

    commentPost?.let { post ->
        CommentsSheetDialog(
            post = post,
            viewModel = viewModel,
            onDismiss = { commentPost = null }
        )
    }

    reportPost?.let { post ->
        ReportDialog(
            targetLabel = "post",
            onDismiss = { reportPost = null },
            onSubmit = { reason, details ->
                viewModel.submitReport("POST", post.id, post.authorId, reason, details) { reportPost = null }
            }
        )
    }

    if (showCreatePage) {
        CreatePageDialog(
            onDismiss = { showCreatePage = false },
            onCreate = { name, handle, desc, cat, priv ->
                viewModel.createPage(name, handle, desc, cat, priv) { showCreatePage = false }
            }
        )
    }
}

@Composable
fun PostCard(
    post: Post,
    viewModel: BartaViewModel,
    isOwner: Boolean,
    isSaved: Boolean,
    onOpenAuthor: () -> Unit,
    onComment: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onReport: () -> Unit,
    onHide: () -> Unit,
    onToggleSave: () -> Unit
) {
    val liked by remember(post.id) { viewModel.isPostLikedFlow(post.id) }
        .collectAsStateWithLifecycle(initialValue = false)
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
            .testTag("post_card_${post.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                BartaAvatar(
                    name = post.authorName,
                    avatarUrl = post.authorAvatar,
                    size = 42.dp,
                    modifier = Modifier.clickable(onClick = onOpenAuthor)
                )
                Column(modifier = Modifier.weight(1f).clickable(onClick = onOpenAuthor)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = post.authorName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        VerifiedBadge(post.authorVerified, post.authorName)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "@${post.authorUsername}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (post.pageName.isNotBlank()) {
                            Text("• ${post.pageName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(
                            text = "• ${SecurityUtils.formatRelativeTime(post.createdAt?.toDate()?.time ?: 0L)}${if (post.edited) " (edited)" else ""}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "Post options")
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text(if (isSaved) "Remove saved" else "Save post") },
                            leadingIcon = { Icon(if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder, null) },
                            onClick = { menuExpanded = false; onToggleSave() }
                        )
                        if (isOwner) {
                            DropdownMenuItem(
                                text = { Text("Edit post") },
                                leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                                onClick = { menuExpanded = false; onEdit() }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete post", color = BartaError) },
                                leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = BartaError) },
                                onClick = { menuExpanded = false; onDelete() }
                            )
                        } else {
                            DropdownMenuItem(
                                text = { Text("Hide post") },
                                leadingIcon = { Icon(Icons.Outlined.VisibilityOff, null) },
                                onClick = { menuExpanded = false; onHide() }
                            )
                            DropdownMenuItem(
                                text = { Text("Report post", color = BartaError) },
                                leadingIcon = { Icon(Icons.Outlined.Flag, null, tint = BartaError) },
                                onClick = { menuExpanded = false; onReport() }
                            )
                        }
                    }
                }
            }

            if (post.content.isNotBlank()) {
                Text(
                    text = post.content,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (post.hashtags.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    post.hashtags.forEach { tag ->
                        StatusPill(
                            label = "#$tag",
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (post.mediaUrls.isNotEmpty()) {
                if (post.mediaUrls.size == 1) {
                    AsyncImage(
                        model = post.mediaUrls.first(),
                        contentDescription = "Post attachment",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(post.mediaUrls) { url ->
                            AsyncImage(
                                model = url,
                                contentDescription = "Post media",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .width(200.dp)
                                    .height(180.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Action Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { viewModel.toggleLike(post, liked) },
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(
                        imageVector = if (liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Like post",
                        tint = if (liked) BartaError else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("${post.likesCount}", color = if (liked) BartaError else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = onComment, modifier = Modifier.height(48.dp)) {
                    Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = "Comments", modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("${post.commentsCount}")
                }
                TextButton(onClick = { viewModel.sharePost(post.id) }, modifier = Modifier.height(48.dp)) {
                    Icon(Icons.Outlined.Share, contentDescription = "Share post", modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("${post.sharesCount}")
                }
                IconButton(onClick = onToggleSave) {
                    Icon(
                        imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = "Save post",
                        tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun PostComposerDialog(
    editing: Post?,
    myPages: List<BartaPage>,
    onDismiss: () -> Unit,
    onSubmit: (content: String, mediaUrls: List<String>, mediaType: String, visibility: String, selectedPage: BartaPage?) -> Unit
) {
    var content by remember { mutableStateOf(editing?.content.orEmpty()) }
    var visibility by remember { mutableStateOf(editing?.visibility ?: "PUBLIC") }
    var mediaUrls by remember { mutableStateOf(editing?.mediaUrls.orEmpty()) }
    var mediaType by remember { mutableStateOf(editing?.mediaType ?: "TEXT") }
    var selectedPage by remember { mutableStateOf<BartaPage?>(null) }

    val multiPhotoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(6)) { uris ->
        if (uris.isNotEmpty()) {
            mediaUrls = uris.map { it.toString() }
            mediaType = if (uris.size > 1) "MULTI_PHOTO" else "PHOTO"
        }
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            mediaUrls = listOf(uri.toString())
            mediaType = "VIDEO"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editing != null) "Edit Post" else "Create Post") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it.take(3000) },
                    label = { Text("What's happening? Use #hashtags or @mentions") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth().testTag("post_composer_input")
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("PUBLIC", "FOLLOWERS", "PRIVATE").forEach { vis ->
                        FilterChip(
                            selected = visibility == vis,
                            onClick = { visibility = vis },
                            label = { Text(vis.lowercase().replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }

                if (editing == null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                multiPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.PhotoLibrary, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Photos")
                        }
                        OutlinedButton(
                            onClick = {
                                videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Videocam, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Video")
                        }
                    }

                    if (mediaUrls.isNotEmpty()) {
                        Text("${mediaUrls.size} ${mediaType.lowercase().replace('_', ' ')} attached", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }

                    if (myPages.isNotEmpty()) {
                        Text("Post as Page (optional)", style = MaterialTheme.typography.labelMedium)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedPage == null,
                                onClick = { selectedPage = null },
                                label = { Text("Personal") }
                            )
                            myPages.forEach { page ->
                                FilterChip(
                                    selected = selectedPage?.id == page.id,
                                    onClick = { selectedPage = page },
                                    label = { Text(page.name) }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(content, mediaUrls, mediaType, visibility, selectedPage) },
                enabled = content.isNotBlank() || mediaUrls.isNotEmpty(),
                modifier = Modifier.testTag("post_publish_button")
            ) {
                Text(if (editing != null) "Save" else "Publish")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun CommentsSheetDialog(
    post: Post,
    viewModel: BartaViewModel,
    onDismiss: () -> Unit
) {
    val comments by remember(post.id) { viewModel.commentsFlow(post.id) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    var commentText by remember { mutableStateOf("") }
    var replyingTo by remember { mutableStateOf<CommentItem?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Comments (${post.commentsCount})") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (comments.isEmpty()) {
                        item {
                            Text(
                                "No comments yet. Be the first to reply!",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(comments, key = { it.id }) { comment ->
                            CommentBlock(
                                postId = post.id,
                                comment = comment,
                                viewModel = viewModel,
                                onReplyClick = { replyingTo = comment }
                            )
                        }
                    }
                }

                replyingTo?.let { target ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("Replying to ${target.authorName}", style = MaterialTheme.typography.labelMedium)
                        TextButton(onClick = { replyingTo = null }) { Text("Cancel") }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = commentText,
                        onValueChange = { commentText = it.take(1000) },
                        placeholder = { Text(if (replyingTo != null) "Write a reply..." else "Add a comment...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            val target = replyingTo
                            if (target != null) {
                                viewModel.addReply(post.id, target, commentText) {
                                    commentText = ""
                                    replyingTo = null
                                }
                            } else {
                                viewModel.addComment(post, commentText) { commentText = "" }
                            }
                        },
                        enabled = commentText.isNotBlank()
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send comment", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

@Composable
private fun CommentBlock(
    postId: String,
    comment: CommentItem,
    viewModel: BartaViewModel,
    onReplyClick: () -> Unit
) {
    val replies by remember(postId, comment.id) { viewModel.repliesFlow(postId, comment.id) }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(comment.authorName, style = MaterialTheme.typography.titleSmall)
            VerifiedBadge(comment.authorVerified, comment.authorName)
        }
        Text(comment.content, style = MaterialTheme.typography.bodyMedium)
        TextButton(
            onClick = onReplyClick,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
            modifier = Modifier.height(48.dp)
        ) {
            Text("Reply", style = MaterialTheme.typography.labelMedium)
        }
        if (replies.isNotEmpty()) {
            Column(
                modifier = Modifier.padding(start = 14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                replies.forEach { reply ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(reply.authorName, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                VerifiedBadge(reply.authorVerified, reply.authorName)
                            }
                            Text(reply.content, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PagesDirectoryContent(
    pages: List<BartaPage>,
    follows: Set<String>,
    currentUid: String,
    onCreatePage: () -> Unit,
    onToggleFollowPage: (BartaPage, Boolean) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp, 12.dp, 12.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (pages.isEmpty()) {
            item {
                BartaEmptyState(
                    title = "Create your first Page",
                    subtitle = "Launch a brand, creator hub, publication, or community page with followers and admins.",
                    actionLabel = "Create Page",
                    onAction = onCreatePage
                )
            }
        } else {
            items(pages, key = { it.id }) { page ->
                val isFollowing = page.id in follows
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BartaAvatar(page.name, page.avatarUrl, size = 48.dp)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(page.name, style = MaterialTheme.typography.titleMedium)
                            Text("@${page.handle} • ${page.category}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            if (page.description.isNotBlank()) {
                                Text(page.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            Text("${page.followersCount} followers", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (page.ownerId != currentUid) {
                            if (isFollowing) {
                                OutlinedButton(onClick = { onToggleFollowPage(page, true) }) { Text("Following") }
                            } else {
                                Button(onClick = { onToggleFollowPage(page, false) }) { Text("Follow") }
                            }
                        } else {
                            StatusPill("Owner", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreatePageDialog(
    onDismiss: () -> Unit,
    onCreate: (name: String, handle: String, description: String, category: String, privatePage: Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var handle by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Community") }
    var privatePage by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Barta Page") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Page name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = handle, onValueChange = { handle = it.lowercase().replace(Regex("[^a-z0-9_]"), "") }, label = { Text("Handle *") }, prefix = { Text("@") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it.take(500) }, label = { Text("Description") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Private page", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = privatePage, onCheckedChange = { privatePage = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name, handle, desc, category, privatePage) },
                enabled = name.trim().length >= 2 && handle.trim().length >= 3
            ) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun SearchOverlayScreen(
    profiles: List<UserProfile>,
    pages: List<BartaPage>,
    posts: List<Post>,
    follows: Set<String>,
    currentUid: String,
    onClose: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onToggleFollow: (String, String, Boolean) -> Unit,
    onStartChat: (UserProfile) -> Unit
) {
    BackHandler { onClose() }
    var query by remember { mutableStateOf("") }
    val q = query.trim().lowercase()
    val matchedPeople = profiles.filter { q.isBlank() || it.fullName.lowercase().contains(q) || it.username.lowercase().contains(q) || it.bartaId.lowercase().contains(q) }
    val matchedPages = pages.filter { q.isBlank() || it.name.lowercase().contains(q) || it.handle.lowercase().contains(q) }
    val matchedPosts = if (q.isBlank()) emptyList() else posts.filter { it.content.lowercase().contains(q) || it.hashtags.any { h -> h.contains(q) } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Outlined.ArrowBack, contentDescription = "Back")
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search people, @username, BRT-ID, pages, #tags") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        LazyColumn(
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { Text("People", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary) }
            items(matchedPeople.take(20), key = { "u_${it.userId}" }) { user ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().clickable { onOpenProfile(user.userId) }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BartaAvatar(user.fullName, user.avatarUrl, size = 40.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(user.fullName, style = MaterialTheme.typography.titleMedium)
                                VerifiedBadge(user.verified, user.fullName)
                            }
                            Text("@${user.username} • ${user.bartaId}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (user.userId != currentUid) {
                            IconButton(onClick = { onStartChat(user) }) {
                                Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = "Message")
                            }
                            FilledTonalButton(
                                onClick = { onToggleFollow(user.userId, "USER", user.userId in follows) },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(if (user.userId in follows) "Following" else "Follow")
                            }
                        }
                    }
                }
            }
            if (matchedPages.isNotEmpty()) {
                item { Text("Pages", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary) }
                items(matchedPages.take(10), key = { "p_${it.id}" }) { page ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BartaAvatar(page.name, page.avatarUrl, size = 38.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(page.name, style = MaterialTheme.typography.titleSmall)
                                Text("@${page.handle} • ${page.followersCount} followers", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { onToggleFollow(page.id, "PAGE", page.id in follows) }) {
                                Text(if (page.id in follows) "Following" else "Follow")
                            }
                        }
                    }
                }
            }
            if (matchedPosts.isNotEmpty()) {
                item { Text("Posts", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary) }
                items(matchedPosts.take(10), key = { "post_${it.id}" }) { post ->
                    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(post.authorName, style = MaterialTheme.typography.titleSmall)
                            Text(post.content, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}
