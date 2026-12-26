package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.auth.signOutBarta
import com.example.data.*
import com.example.ui.BartaViewModel
import com.example.ui.components.BartaAvatar
import com.example.ui.components.ProviderNoticeBanner
import com.example.ui.components.ReportDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.BartaCobalt
import com.example.ui.theme.BartaError
import com.example.ui.theme.BartaVerifiedBlue
import com.example.ui.theme.ThemeMode

@Composable
fun SettingsScreen(
    viewModel: BartaViewModel,
    currentThemeMode: ThemeMode,
    onChangeThemeMode: (ThemeMode) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenVerification: () -> Unit,
    onOpenPlatformAdmin: () -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val profileState by viewModel.myProfile.collectAsStateWithLifecycle()
    val privateState by viewModel.myPrivateInfo.collectAsStateWithLifecycle()
    val sessionsState by viewModel.sessions.collectAsStateWithLifecycle()
    val blocked by viewModel.blockedUids.collectAsStateWithLifecycle()
    val muted by viewModel.mutedUids.collectAsStateWithLifecycle()
    val saved by viewModel.savedPostIds.collectAsStateWithLifecycle()
    val hidden by viewModel.hiddenPostIds.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data ?: viewModel.currentProfileOrFallback()
    val priv = (privateState as? UiState.Success)?.data ?: UserPrivateInfo()
    val sessions = (sessionsState as? UiState.Success)?.data.orEmpty()

    var expandedSection by remember { mutableStateOf<String?>("APPEARANCE") }
    var showDataExport by remember { mutableStateOf(false) }
    var showDeactivateConfirm by remember { mutableStateOf(false) }
    var showProblemReport by remember { mutableStateOf(false) }
    var showLegalDialog by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(14.dp, 16.dp, 14.dp, 40.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }

        // Prominent Profile button inside Settings (required)
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(20.dp),
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
                    .clickable(onClick = onOpenProfile)
                    .testTag("settings_profile_button")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    BartaAvatar(profile.fullName, profile.avatarUrl, size = 56.dp)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(profile.fullName, style = MaterialTheme.typography.titleLarge)
                            VerifiedBadge(profile.verified, profile.fullName)
                        }
                        Text("@${profile.username} • ${profile.bartaId}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("View & Edit Profile", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null)
                }
            }
        }

        // Free Blue Verification CTA
        item {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenVerification)
                    .testTag("settings_verification_button")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Filled.Verified, contentDescription = null, tint = BartaVerifiedBlue, modifier = Modifier.size(30.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (profile.verified) "Blue Verified Badge Active" else "Free Blue Verification Badge",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            if (profile.verified) "Tap to manage re-verification or details" else "100% free face verification & appeal workflow",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null)
                }
            }
        }

        // Platform Admin Dashboard entry (for authorized admins)
        if (viewModel.isPlatformAdmin) {
            item {
                Surface(
                    color = BartaCobalt,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenPlatformAdmin)
                        .testTag("settings_platform_admin_button")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Outlined.AdminPanelSettings, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Platform Admin Dashboard", style = MaterialTheme.typography.titleMedium, color = Color.White)
                            Text("Users, verification appeals, safety reports & audit logs", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
                        }
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = Color.White)
                    }
                }
            }
        }

        // 1. Account Settings
        item {
            SettingsAccordion(
                title = "Account Settings",
                subtitle = "Personal info, phone status, private age & gender",
                icon = Icons.Outlined.ManageAccounts,
                expanded = expandedSection == "ACCOUNT",
                onToggle = { expandedSection = if (expandedSection == "ACCOUNT") null else "ACCOUNT" }
            ) {
                Text("Barta User ID: ${profile.bartaId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Text("Email: ${priv.email.ifBlank { viewModel.currentUserEmail }}", style = MaterialTheme.typography.bodySmall)
                Text(
                    "Phone: ${priv.phoneNumber.ifBlank { "Not set" }} (${if (priv.phoneVerified) "Verified" else "Unverified — SMS gateway pending"})",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "Age group: ${if (priv.minorAccount) "Minor safety active (under 18)" else "Adult"} • Exact DOB kept private",
                    style = MaterialTheme.typography.bodySmall
                )
                Text("Gender (private by default): ${priv.gender.ifBlank { "Prefer not to say" }}", style = MaterialTheme.typography.bodySmall)
            }
        }

        // 2. Privacy Settings
        item {
            SettingsAccordion(
                title = "Privacy Settings",
                subtitle = "Visibility, messaging permissions & blocked list",
                icon = Icons.Outlined.Lock,
                expanded = expandedSection == "PRIVACY",
                onToggle = { expandedSection = if (expandedSection == "PRIVACY") null else "PRIVACY" }
            ) {
                ToggleRow("Show followers count publicly", priv.showFollowers) {
                    viewModel.updatePrivateSettings(mapOf("showFollowers" to it), "Privacy updated.")
                }
                ToggleRow("Show following count publicly", priv.showFollowing) {
                    viewModel.updatePrivateSettings(mapOf("showFollowing" to it), "Privacy updated.")
                }
                ToggleRow("Show joined date publicly", priv.showJoinedDate) {
                    viewModel.updatePrivateSettings(mapOf("showJoinedDate" to it), "Privacy updated.")
                }
                PreferenceChoiceRow("Who can message me", priv.whoCanMessage, listOf("EVERYONE", "FOLLOWERS", "NO_ONE")) {
                    viewModel.updatePrivateSettings(mapOf("whoCanMessage" to it), "Messaging rule updated.")
                }
                PreferenceChoiceRow("Who can comment on posts", priv.whoCanComment, listOf("EVERYONE", "FOLLOWERS", "NO_ONE")) {
                    viewModel.updatePrivateSettings(mapOf("whoCanComment" to it), "Comment rule updated.")
                }
                PreferenceChoiceRow("Who can mention me", priv.whoCanMention, listOf("EVERYONE", "FOLLOWERS", "NO_ONE")) {
                    viewModel.updatePrivateSettings(mapOf("whoCanMention" to it), "Mention rule updated.")
                }
                Text("Blocked accounts: ${blocked.size} • Muted accounts: ${muted.size}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // 3. Security Settings
        item {
            SettingsAccordion(
                title = "Security Settings",
                subtitle = "2FA preference, login activity & active devices",
                icon = Icons.Outlined.Security,
                expanded = expandedSection == "SECURITY",
                onToggle = { expandedSection = if (expandedSection == "SECURITY") null else "SECURITY" }
            ) {
                ToggleRow("Two-factor authentication reminder", priv.twoFactorEnabled) {
                    viewModel.updatePrivateSettings(mapOf("twoFactorEnabled" to it), "Security preference updated.")
                }
                Text("Active sessions (${sessions.size})", style = MaterialTheme.typography.titleSmall)
                sessions.forEach { s ->
                    Text("• ${s.deviceName} (${s.platform})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (sessions.isEmpty()) {
                    Text("• Current Android device", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // 4. Notification Settings
        item {
            SettingsAccordion(
                title = "Notification Settings",
                subtitle = "Likes, comments, follows, messages & servers",
                icon = Icons.Outlined.Notifications,
                expanded = expandedSection == "NOTIFICATIONS",
                onToggle = { expandedSection = if (expandedSection == "NOTIFICATIONS") null else "NOTIFICATIONS" }
            ) {
                ToggleRow("Likes", priv.notifLikes) { viewModel.updatePrivateSettings(mapOf("notifLikes" to it)) }
                ToggleRow("Comments & replies", priv.notifComments) { viewModel.updatePrivateSettings(mapOf("notifComments" to it)) }
                ToggleRow("New followers", priv.notifFollows) { viewModel.updatePrivateSettings(mapOf("notifFollows" to it)) }
                ToggleRow("Direct messages", priv.notifMessages) { viewModel.updatePrivateSettings(mapOf("notifMessages" to it)) }
                ToggleRow("Barta Servers & notices", priv.notifServers) { viewModel.updatePrivateSettings(mapOf("notifServers" to it)) }
                ToggleRow("Mentions", priv.notifMentions) { viewModel.updatePrivateSettings(mapOf("notifMentions" to it)) }
                ToggleRow("Push notifications", priv.pushEnabled) { viewModel.updatePrivateSettings(mapOf("pushEnabled" to it)) }
            }
        }

        // 5. Appearance Settings
        item {
            SettingsAccordion(
                title = "Appearance Settings",
                subtitle = "Light mode, Dark mode, or System theme",
                icon = Icons.Outlined.Palette,
                expanded = expandedSection == "APPEARANCE",
                onToggle = { expandedSection = if (expandedSection == "APPEARANCE") null else "APPEARANCE" }
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = currentThemeMode == mode,
                            onClick = {
                                onChangeThemeMode(mode)
                                viewModel.updatePrivateSettings(mapOf("themeMode" to mode.name))
                            },
                            label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) },
                            modifier = Modifier.weight(1f).testTag("theme_${mode.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // 6. Content Settings
        item {
            SettingsAccordion(
                title = "Content Settings",
                subtitle = "Saved posts, hidden posts & sensitive content",
                icon = Icons.Outlined.Tune,
                expanded = expandedSection == "CONTENT",
                onToggle = { expandedSection = if (expandedSection == "CONTENT") null else "CONTENT" }
            ) {
                Text("Saved posts: ${saved.size} • Hidden posts: ${hidden.size} • Muted accounts: ${muted.size}", style = MaterialTheme.typography.bodySmall)
                PreferenceChoiceRow("Sensitive content filter", priv.sensitiveContentMode, listOf("STANDARD", "STRICT")) {
                    viewModel.updatePrivateSettings(mapOf("sensitiveContentMode" to it), "Content filter updated.")
                }
            }
        }

        // 7. Data & Account Management
        item {
            SettingsAccordion(
                title = "Data & Account Management",
                subtitle = "Export data, policy, help, report & deactivation",
                icon = Icons.Outlined.Storage,
                expanded = expandedSection == "DATA",
                onToggle = { expandedSection = if (expandedSection == "DATA") null else "DATA" }
            ) {
                TextButton(onClick = { showDataExport = true }) { Text("View & export personal data summary") }
                TextButton(onClick = { showLegalDialog = "Privacy Policy" }) { Text("Privacy Policy") }
                TextButton(onClick = { showLegalDialog = "Terms of Service" }) { Text("Terms of Service") }
                TextButton(onClick = { showLegalDialog = "Help Center" }) { Text("Help Center") }
                TextButton(onClick = { showProblemReport = true }) { Text("Report a problem") }
                TextButton(onClick = { showDeactivateConfirm = true }) { Text("Deactivate account", color = BartaError) }
            }
        }

        // Sign Out
        item {
            OutlinedButton(
                onClick = {
                    signOutBarta(credentialManager, scope, onSignOutComplete = onSignedOut)
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = BartaError),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Sign Out")
            }
        }
    }

    if (showDataExport) {
        AlertDialog(
            onDismissRequest = { showDataExport = false },
            title = { Text("Your Barta Data Summary") },
            text = {
                Text(
                    "Barta ID: ${profile.bartaId}\nName: ${profile.fullName}\nUsername: @${profile.username}\nEmail: ${priv.email}\nPosts: ${profile.postsCount}\nFollowers: ${profile.followersCount}\nFollowing: ${profile.followingCount}\nSaved posts: ${saved.size}\nBlocked accounts: ${blocked.size}\n\nBiometric selfie images are never retained in Firestore.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = { TextButton(onClick = { showDataExport = false }) { Text("Close") } }
        )
    }

    if (showDeactivateConfirm) {
        AlertDialog(
            onDismissRequest = { showDeactivateConfirm = false },
            title = { Text("Deactivate Account?") },
            text = { Text("Your account status will be set to DEACTIVATED and you can sign back in to request reactivation.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = BartaError),
                    onClick = {
                        showDeactivateConfirm = false
                        viewModel.updatePrivateSettings(mapOf("accountStatus" to "DEACTIVATED"), "Account marked deactivated.")
                    }
                ) { Text("Deactivate") }
            },
            dismissButton = { TextButton(onClick = { showDeactivateConfirm = false }) { Text("Cancel") } }
        )
    }

    if (showProblemReport) {
        ReportDialog(
            targetLabel = "a problem",
            onDismiss = { showProblemReport = false },
            onSubmit = { reason, details ->
                viewModel.submitReport("USER", viewModel.currentUserId, viewModel.currentUserId, reason, details) { showProblemReport = false }
            }
        )
    }

    showLegalDialog?.let { title ->
        AlertDialog(
            onDismissRequest = { showLegalDialog = null },
            title = { Text(title) },
            text = {
                Text(
                    when (title) {
                        "Privacy Policy" -> "Barta isolates private fields (email, phone, birth date, gender) under strict user-only access policies. Public profiles contain zero PII. Face-verification temporary frames are discarded after processing."
                        "Terms of Service" -> "Members must follow community safety guidelines, respect minor privacy protections, and never abuse messaging, OTP, or verification systems. Server admins cannot override platform safety policies."
                        else -> "Need assistance with verification, server permissions, or safety? Submit a report anytime via Settings → Report a problem."
                    },
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = { TextButton(onClick = { showLegalDialog = null }) { Text("Close") } }
        )
    }
}

@Composable
private fun SettingsAccordion(
    title: String,
    subtitle: String,
    icon: ImageVector,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null)
            }
            if (expanded) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    content = content
                )
            }
        }
    }
}

@Composable
private fun PreferenceChoiceRow(
    label: String,
    current: String,
    options: List<String>,
    onPick: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            options.forEach { opt ->
                FilterChip(
                    selected = current == opt,
                    onClick = { onPick(opt) },
                    label = { Text(opt.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }, maxLines = 1) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun VerificationScreen(
    viewModel: BartaViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val profileState by viewModel.myProfile.collectAsStateWithLifecycle()
    val requestsState by viewModel.myVerifications.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data ?: viewModel.currentProfileOrFallback()
    val requests = (requestsState as? UiState.Success)?.data.orEmpty()

    var consentAccepted by remember { mutableStateOf(false) }
    var cameraReady by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var appealNote by remember { mutableStateOf("") }
    var showAppeal by remember { mutableStateOf(false) }
    val previewArt = if (LocalInspectionMode.current) painterResource(R.drawable.img_barta_verified_shield) else null

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        cameraReady = granted
        if (!granted) viewModel.showToast("Camera permission is required for live selfie verification.")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
            }
            Text("Free Blue Verification", style = MaterialTheme.typography.titleLarge)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AsyncImage(
                model = R.drawable.img_barta_verified_shield,
                contentDescription = "Barta blue verification shield",
                placeholder = previewArt,
                error = previewArt,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(164.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(28.dp))
            )

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    if (profile.verified) "You are Verified" else "Free for every real person on Barta",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Barta never charges for blue badges. Face verification confirms a profile matches a real human selfie — without exposing biometric data to anyone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!ExternalProviderConfig.faceVerifyConfigured) {
                ProviderNoticeBanner(
                    title = "Biometric Liveness Provider Not Configured",
                    message = "Submitting creates a real consent-logged verification record in Firestore for audit/review. To enable automated liveness & anti-spoofing matching, configure FACE_VERIFY_API_URL in your build/backend."
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = consentAccepted, onCheckedChange = { consentAccepted = it })
                        Text(
                            "I explicitly consent to biometric face-match review. Temporary images are never shared with users or admins and are deleted after processing.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    OutlinedButton(
                        onClick = { cameraLauncher.launch(Manifest.permission.CAMERA) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.CameraAlt, null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (cameraReady) "Camera Ready for Selfie Check" else "Grant Camera Permission")
                    }
                    Button(
                        onClick = {
                            viewModel.submitVerification("FACE_MATCH", consentAccepted, if (cameraReady) 3L else 0L, "")
                        },
                        enabled = consentAccepted,
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("submit_verification_button")
                    ) {
                        Text(if (profile.verified) "Request Re-Verification" else "Submit Free Verification")
                    }
                    TextButton(onClick = { showAppeal = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Text("Submit a verification appeal")
                    }
                }
            }

            if (requests.isNotEmpty()) {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Your verification history", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    requests.forEach { req ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(req.requestType.replace('_', ' '), style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        req.reviewNote.ifBlank { SecurityUtils.formatRelativeTime(req.createdAt?.toDate()?.time ?: 0L) },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusPill(req.status, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAppeal) {
        AlertDialog(
            onDismissRequest = { showAppeal = false },
            title = { Text("Verification Appeal") },
            text = {
                OutlinedTextField(
                    value = appealNote,
                    onValueChange = { appealNote = it.take(500) },
                    label = { Text("Explain why you're appealing") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.submitVerification("APPEAL", true, 0L, appealNote) {
                            showAppeal = false
                            appealNote = ""
                        }
                    },
                    enabled = appealNote.isNotBlank()
                ) { Text("Submit Appeal") }
            },
            dismissButton = { TextButton(onClick = { showAppeal = false }) { Text("Cancel") } }
        )
    }
}
