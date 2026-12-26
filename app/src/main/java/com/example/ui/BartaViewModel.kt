package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class BartaViewModel(
    private val socialRepo: BartaSocialRepository,
    private val serverRepo: BartaMessagingAndServerRepository,
    val currentUserId: String,
    val currentUserEmail: String,
    val currentUserDisplayName: String,
    val currentUserPhotoUrl: String,
    val isPlatformAdmin: Boolean
) : ViewModel() {

    private companion object {
        const val TAG = "BartaVM"
        const val STOP_MS = 5000L
    }

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                Log.w(TAG, "Error observing $label", root)
                emit(UiState.Error(extractFirestoreErrorMessage(root, "Failed to load $label.")))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), UiState.Loading)

    private fun <T> Flow<Set<T>>.toSetState(): StateFlow<Set<T>> =
        catch { error ->
            val fsError = generateSequence<Throwable>(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptySet())

    val myProfile: StateFlow<UiState<UserProfile?>> =
        socialRepo.observeProfile(currentUserId).toUiState("profile")

    val myPrivateInfo: StateFlow<UiState<UserPrivateInfo?>> =
        socialRepo.observePrivateInfo(currentUserId).toUiState("private info")

    val allProfiles: StateFlow<UiState<List<UserProfile>>> =
        socialRepo.observeAllProfiles().toUiState("directory")

    val publicPosts: StateFlow<UiState<List<Post>>> =
        socialRepo.observePublicPosts().toUiState("feed")

    val myPosts: StateFlow<UiState<List<Post>>> =
        socialRepo.observeMyPosts(currentUserId).toUiState("my posts")

    val follows: StateFlow<Set<String>> =
        socialRepo.observeMyFollows(currentUserId).toSetState()

    val pages: StateFlow<UiState<List<BartaPage>>> =
        socialRepo.observePages().toUiState("pages")

    val conversations: StateFlow<UiState<List<Conversation>>> =
        serverRepo.observeConversations(currentUserId).toUiState("conversations")

    val myServers: StateFlow<UiState<List<BartaServer>>> =
        serverRepo.observeMyServers(currentUserId).toUiState("servers")

    val discoverServers: StateFlow<UiState<List<BartaServer>>> =
        serverRepo.observeDiscoverableServers().toUiState("discover servers")

    val notifications: StateFlow<UiState<List<NotificationItem>>> =
        socialRepo.observeNotifications(currentUserId).toUiState("notifications")

    val savedPostIds: StateFlow<Set<String>> =
        socialRepo.observeSavedPostIds(currentUserId).toSetState()

    val blockedUids: StateFlow<Set<String>> =
        socialRepo.observeBlockedUids(currentUserId).toSetState()

    val mutedUids: StateFlow<Set<String>> =
        socialRepo.observeMutedUids(currentUserId).toSetState()

    val hiddenPostIds: StateFlow<Set<String>> =
        socialRepo.observeHiddenPostIds(currentUserId).toSetState()

    val sessions: StateFlow<UiState<List<UserSessionRecord>>> =
        socialRepo.observeSessions(currentUserId).toUiState("sessions")

    val myVerifications: StateFlow<UiState<List<VerificationRequest>>> =
        socialRepo.observeMyVerificationRequests(currentUserId).toUiState("verification requests")

    val unreadNotificationCount: StateFlow<Int> = notifications
        .map { state -> (state as? UiState.Success)?.data?.count { !it.read } ?: 0 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), 0)

    // Admin flows (collected only when Admin screen is opened)
    fun adminVerificationsFlow(): Flow<UiState<List<VerificationRequest>>> =
        socialRepo.observeAllVerificationRequestsForAdmin()
            .map<List<VerificationRequest>, UiState<List<VerificationRequest>>> { UiState.Success(it) }
            .catch { e ->
                val fs = generateSequence(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fs == null && e is CancellationException) throw e
                emit(UiState.Error(extractFirestoreErrorMessage(fs ?: e, "Admin access required.")))
            }

    fun adminReportsFlow(): Flow<UiState<List<SafetyReport>>> =
        socialRepo.observeAllReportsForAdmin()
            .map<List<SafetyReport>, UiState<List<SafetyReport>>> { UiState.Success(it) }
            .catch { e ->
                val fs = generateSequence(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fs == null && e is CancellationException) throw e
                emit(UiState.Error(extractFirestoreErrorMessage(fs ?: e, "Admin access required.")))
            }

    fun adminAuditLogsFlow(): Flow<List<PlatformAuditLog>> =
        socialRepo.observePlatformAuditLogs().catch { emit(emptyList()) }

    // Detail flows
    fun commentsFlow(postId: String): Flow<List<CommentItem>> =
        socialRepo.observeComments(postId).catch { emit(emptyList()) }

    fun repliesFlow(postId: String, commentId: String): Flow<List<CommentItem>> =
        socialRepo.observeReplies(postId, commentId).catch { emit(emptyList()) }

    fun isPostLikedFlow(postId: String): Flow<Boolean> =
        socialRepo.observeMyLikes(postId, currentUserId).catch { emit(false) }

    fun directMessagesFlow(convId: String): Flow<List<DirectMessage>> =
        serverRepo.observeDirectMessages(convId).catch { emit(emptyList()) }

    fun serverFlow(serverId: String): Flow<BartaServer?> =
        serverRepo.observeServer(serverId).catch { emit(null) }

    fun serverMembersFlow(serverId: String): Flow<List<ServerMember>> =
        serverRepo.observeServerMembers(serverId).catch { emit(emptyList()) }

    fun serverRolesFlow(serverId: String): Flow<List<ServerRole>> =
        serverRepo.observeServerRoles(serverId).catch { emit(emptyList()) }

    fun serverAnnouncementsFlow(serverId: String): Flow<List<ServerNotice>> =
        serverRepo.observeServerAnnouncements(serverId).catch { emit(emptyList()) }

    fun serverMessagesFlow(serverId: String): Flow<List<ServerMessage>> =
        serverRepo.observeServerMessages(serverId).catch { emit(emptyList()) }

    fun modRequestsFlow(serverId: String, isAdminOrMod: Boolean): Flow<List<ModerationRequest>> =
        (if (isAdminOrMod) serverRepo.observeModerationRequests(serverId)
        else serverRepo.observeMyModerationRequests(serverId, currentUserId))
            .catch { emit(emptyList()) }

    fun joinRequestsFlow(serverId: String): Flow<List<ServerJoinRequest>> =
        serverRepo.observeJoinRequests(serverId).catch { emit(emptyList()) }

    fun invitationsFlow(serverId: String): Flow<List<ServerInvitation>> =
        serverRepo.observeInvitations(serverId).catch { emit(emptyList()) }

    fun modLogsFlow(serverId: String): Flow<List<ModerationLog>> =
        serverRepo.observeModerationLogs(serverId).catch { emit(emptyList()) }

    // Feedback snackbar state
    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun currentProfileOrFallback(): UserProfile {
        val loaded = (myProfile.value as? UiState.Success)?.data
        return loaded ?: UserProfile(
            id = currentUserId,
            userId = currentUserId,
            bartaId = SecurityUtils.generateBartaId(currentUserId),
            fullName = currentUserDisplayName.ifBlank { "Barta Member" },
            username = currentUserDisplayName.lowercase().replace(Regex("[^a-z0-9_]"), "").take(18).ifBlank { "member" },
            avatarUrl = currentUserPhotoUrl
        )
    }

    private fun launchResult(
        successMsg: String? = null,
        onSuccess: () -> Unit = {},
        block: suspend () -> Result<*>
    ) {
        viewModelScope.launch {
            val res = block()
            if (res.isSuccess) {
                successMsg?.let { _toastMessage.value = it }
                onSuccess()
            } else {
                _toastMessage.value = extractFirestoreErrorMessage(
                    res.exceptionOrNull() ?: Exception("Action failed"),
                    "Action failed"
                )
            }
        }
    }

    fun completeOnboarding(
        fullName: String,
        username: String,
        phoneNumber: String,
        birthDate: String,
        gender: String,
        bio: String,
        avatarUrl: String,
        onDone: () -> Unit
    ) = launchResult("Welcome to Barta!", onDone) {
        socialRepo.completeOnboardingProfile(fullName, username, phoneNumber, birthDate, gender, bio, avatarUrl)
    }

    fun updateProfile(fullName: String, username: String, bio: String, avatarUrl: String, coverUrl: String, privateProfile: Boolean, onDone: () -> Unit) =
        launchResult("Profile updated.", onDone) {
            socialRepo.updateProfile(fullName, username, bio, avatarUrl, coverUrl, privateProfile)
        }

    fun updatePrivateSettings(fields: Map<String, Any>, message: String? = null) =
        launchResult(message) { socialRepo.updatePrivateSettings(fields) }

    fun createPost(content: String, mediaUrls: List<String>, mediaType: String, visibility: String, page: BartaPage? = null, onDone: () -> Unit = {}) =
        launchResult("Post published.", onDone) {
            socialRepo.createPost(
                author = currentProfileOrFallback(),
                content = content,
                mediaUrls = mediaUrls,
                mediaType = mediaType,
                visibility = visibility,
                pageId = page?.id.orEmpty(),
                pageName = page?.name.orEmpty()
            )
        }

    fun editPost(postId: String, content: String, visibility: String, onDone: () -> Unit = {}) =
        launchResult("Post updated.", onDone) { socialRepo.editPost(postId, content, visibility) }

    fun deletePost(postId: String) =
        launchResult("Post deleted.") { socialRepo.deletePost(postId) }

    fun toggleLike(post: Post, currentlyLiked: Boolean) =
        launchResult { socialRepo.toggleLike(post, currentProfileOrFallback(), currentlyLiked) }

    fun sharePost(postId: String) =
        launchResult("Post share count updated.") { socialRepo.incrementShare(postId) }

    fun addComment(post: Post, content: String, onDone: () -> Unit = {}) =
        launchResult("Comment posted.", onDone) { socialRepo.addComment(post, currentProfileOrFallback(), content) }

    fun addReply(postId: String, comment: CommentItem, content: String, onDone: () -> Unit = {}) =
        launchResult("Reply posted.", onDone) { socialRepo.addReply(postId, comment, currentProfileOrFallback(), content) }

    fun toggleFollow(targetId: String, targetType: String, currentlyFollowing: Boolean) =
        launchResult(if (currentlyFollowing) "Unfollowed." else "Following!") {
            socialRepo.toggleFollow(currentProfileOrFallback(), targetId, targetType, currentlyFollowing)
        }

    fun createPage(name: String, handle: String, description: String, category: String, privatePage: Boolean, onDone: () -> Unit = {}) =
        launchResult("Page created!", onDone) {
            socialRepo.createPage(name, handle, description, category, privatePage)
        }

    fun toggleSavePost(postId: String, saved: Boolean) =
        launchResult(if (saved) "Removed from saved." else "Post saved.") {
            socialRepo.toggleSavePost(postId, saved)
        }

    fun hidePost(postId: String) =
        launchResult("Post hidden from your feed.") { socialRepo.hidePost(postId) }

    fun toggleBlockUser(targetUid: String, blocked: Boolean) =
        launchResult(if (blocked) "User unblocked." else "User blocked.") {
            socialRepo.toggleBlockUser(targetUid, blocked)
        }

    fun toggleMuteUser(targetUid: String, muted: Boolean) =
        launchResult(if (muted) "Account unmuted." else "Account muted.") {
            socialRepo.toggleMuteUser(targetUid, muted)
        }

    fun markNotificationRead(id: String) =
        launchResult { socialRepo.markNotificationRead(id) }

    fun markAllNotificationsRead(items: List<NotificationItem>) {
        val unreadIds = items.filter { !it.read }.map { it.id }
        if (unreadIds.isEmpty()) return
        launchResult("All alerts marked as read.") { socialRepo.markAllNotificationsRead(unreadIds) }
    }

    fun submitVerification(requestType: String, consentAccepted: Boolean, framesCount: Long, note: String, onDone: () -> Unit = {}) =
        launchResult(
            if (ExternalProviderConfig.faceVerifyConfigured) "Verification submitted for review."
            else "Audit record saved. Connect a biometric provider URL to enable automated liveness matching.",
            onDone
        ) {
            socialRepo.submitVerificationRequest(currentProfileOrFallback(), requestType, consentAccepted, framesCount, note)
        }

    fun submitReport(targetType: String, targetId: String, targetOwnerId: String, reason: String, details: String, onDone: () -> Unit = {}) =
        launchResult("Report submitted to Barta Safety.", onDone) {
            socialRepo.submitReport(targetType, targetId, targetOwnerId, reason, details)
        }

    // Messaging
    fun sendDirectMessage(
        recipient: UserProfile,
        messageType: String,
        text: String,
        mediaUrl: String = "",
        voiceDurationSec: Long = 0L,
        replyToId: String = "",
        replyPreview: String = "",
        asRequest: Boolean = false,
        onSent: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = serverRepo.startOrSendDirectMessage(
                currentProfileOrFallback(), recipient, messageType, text, mediaUrl, voiceDurationSec, replyToId, replyPreview, asRequest
            )
            res.onSuccess(onSent).onFailure { _toastMessage.value = extractFirestoreErrorMessage(it, "Could not send message.") }
        }
    }

    fun updateConversationStatus(convId: String, status: String) =
        launchResult("Conversation updated.") { serverRepo.updateConversationStatus(convId, status) }

    fun deleteDirectMessage(convId: String, msgId: String) =
        launchResult("Message deleted.") { serverRepo.deleteDirectMessage(convId, msgId) }

    // Servers
    fun createServer(
        name: String,
        description: String,
        publicDiscoverable: Boolean,
        joinOpenRequest: Boolean,
        joinPassword: String,
        joinInviteEnabled: Boolean,
        joinFaceVerifyRequired: Boolean,
        joinIdVerifyRequired: Boolean,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            val res = serverRepo.createServer(
                currentProfileOrFallback(), name, description, publicDiscoverable,
                joinOpenRequest, joinPassword, joinInviteEnabled, joinFaceVerifyRequired, joinIdVerifyRequired
            )
            res.onSuccess { id ->
                _toastMessage.value = "Server created!"
                onCreated(id)
            }.onFailure {
                _toastMessage.value = extractFirestoreErrorMessage(it, "Could not create server.")
            }
        }
    }

    fun submitServerJoinRequest(server: BartaServer, method: String, inviteCode: String, note: String, onDone: () -> Unit = {}) =
        launchResult("Join request sent to server admins.", onDone) {
            serverRepo.submitJoinRequest(server, currentProfileOrFallback(), method, inviteCode, note)
        }

    fun reviewServerJoinRequest(server: BartaServer, request: ServerJoinRequest, approve: Boolean, note: String) =
        launchResult(if (approve) "Member approved!" else "Request declined.") {
            serverRepo.reviewJoinRequest(server, currentProfileOrFallback(), request, approve, note)
        }

    fun publishNotice(server: BartaServer, title: String, description: String, durationHours: Long, imageUrl: String, onDone: () -> Unit = {}) {
        val expiresAt = System.currentTimeMillis() + durationHours * 3600_000L
        launchResult("Pinned notice published.", onDone) {
            serverRepo.publishAnnouncement(server.id, server.name, server.memberUids, currentProfileOrFallback(), title, description, expiresAt, imageUrl)
        }
    }

    fun archiveNotice(serverId: String, noticeId: String) =
        launchResult("Notice archived.") { serverRepo.archiveAnnouncement(serverId, noticeId) }

    fun sendServerMessage(
        serverId: String,
        member: ServerMember?,
        messageType: String,
        text: String,
        mediaUrl: String = "",
        voiceDurationSec: Long = 0L,
        replyToId: String = "",
        replyPreview: String = "",
        onDone: () -> Unit = {}
    ) = launchResult(null, onDone) {
        serverRepo.sendServerMessage(serverId, currentProfileOrFallback(), member, messageType, text, mediaUrl, voiceDurationSec, replyToId, replyPreview)
    }

    fun submitModerationRequest(serverId: String, requestType: String, content: String, mediaUrl: String = "", onDone: () -> Unit = {}) =
        launchResult("Sent to moderation queue for review.", onDone) {
            serverRepo.submitModerationRequest(serverId, currentProfileOrFallback(), requestType, content, mediaUrl)
        }

    fun reviewModerationRequest(server: BartaServer, request: ModerationRequest, decision: String, reply: String) =
        launchResult("Request marked $decision.") {
            serverRepo.reviewModerationRequest(server, currentProfileOrFallback(), request, decision, reply)
        }

    fun saveCustomRole(serverId: String, roleId: String?, name: String, colorHex: String, priority: Long, permissions: Map<String, Boolean>, onDone: () -> Unit = {}) =
        launchResult("Role saved.", onDone) {
            serverRepo.saveCustomRole(serverId, roleId, name, colorHex, priority, permissions, currentProfileOrFallback())
        }

    fun updateMemberIdentity(server: BartaServer, member: ServerMember, roleId: String, roleName: String, title: String, label: String, status: String) =
        launchResult("Member updated.") {
            serverRepo.updateMemberIdentityAndRole(server, currentProfileOrFallback(), member, roleId, roleName, title, label, status)
        }

    fun createInviteCode(serverId: String, maxUses: Long) {
        viewModelScope.launch {
            val res = serverRepo.createInvitation(serverId, maxUses, currentProfileOrFallback())
            res.onSuccess { code -> _toastMessage.value = "Invite code created: $code" }
                .onFailure { _toastMessage.value = extractFirestoreErrorMessage(it, "Could not create invite.") }
        }
    }

    fun updateServerJoinSettings(
        serverId: String,
        open: Boolean,
        pwEnabled: Boolean,
        newPassword: String,
        inviteEnabled: Boolean,
        faceReq: Boolean,
        idReq: Boolean,
        archiveExpired: Boolean
    ) = launchResult("Server settings saved.") {
        serverRepo.updateServerJoinSettings(serverId, open, pwEnabled, newPassword, inviteEnabled, faceReq, idReq, archiveExpired)
    }

    fun removeServerMember(server: BartaServer, targetUid: String) =
        launchResult("Member removed.") { serverRepo.removeMember(server, currentProfileOrFallback(), targetUid) }

    fun transferOwnership(server: BartaServer, newOwnerUid: String) =
        launchResult("Ownership transferred.") { serverRepo.transferServerOwnership(server, currentProfileOrFallback(), newOwnerUid) }

    // Platform Admin
    fun adminReviewVerification(req: VerificationRequest, approve: Boolean, note: String) =
        launchResult(if (approve) "Blue badge granted." else "Verification declined.") {
            socialRepo.adminReviewVerification(req, approve, note)
        }

    fun adminResolveReport(report: SafetyReport, status: String, note: String) =
        launchResult("Report marked $status.") {
            socialRepo.adminResolveReport(report, status, note)
        }

    fun adminSetUserSuspended(targetUid: String, suspended: Boolean) =
        launchResult(if (suspended) "Account suspended." else "Account restored.") {
            socialRepo.adminSetUserSuspended(targetUid, suspended)
        }
}
