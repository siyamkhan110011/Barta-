package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val bartaId: String = "",
    val fullName: String = "",
    val username: String = "",
    val bio: String = "",
    val avatarUrl: String = "",
    val coverUrl: String = "",
    val verified: Boolean = false,
    val verificationLabel: String = "",
    val privateProfile: Boolean = false,
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val postsCount: Long = 0L,
    val suspended: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserPrivateInfo(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val phoneVerified: Boolean = false,
    val birthDate: String = "",
    val minorAccount: Boolean = false,
    val gender: String = "",
    val whoCanMessage: String = "EVERYONE",
    val whoCanComment: String = "EVERYONE",
    val whoCanMention: String = "EVERYONE",
    val showFollowers: Boolean = true,
    val showFollowing: Boolean = true,
    val showJoinedDate: Boolean = true,
    val notifLikes: Boolean = true,
    val notifComments: Boolean = true,
    val notifFollows: Boolean = true,
    val notifMessages: Boolean = true,
    val notifServers: Boolean = true,
    val notifMentions: Boolean = true,
    val pushEnabled: Boolean = true,
    val twoFactorEnabled: Boolean = false,
    val themeMode: String = "SYSTEM",
    val sensitiveContentMode: String = "STANDARD",
    val accountStatus: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Post(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorUsername: String = "",
    val authorAvatar: String = "",
    val authorVerified: Boolean = false,
    val pageId: String = "",
    val pageName: String = "",
    val content: String = "",
    val mediaUrls: List<String> = emptyList(),
    val mediaType: String = "TEXT",
    val visibility: String = "PUBLIC",
    val hashtags: List<String> = emptyList(),
    val mentions: List<String> = emptyList(),
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val sharesCount: Long = 0L,
    val edited: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommentItem(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorUsername: String = "",
    val authorAvatar: String = "",
    val authorVerified: Boolean = false,
    val content: String = "",
    val repliesCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BartaPage(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val handle: String = "",
    val description: String = "",
    val category: String = "Community",
    val avatarUrl: String = "",
    val coverUrl: String = "",
    val adminUids: List<String> = emptyList(),
    val followersCount: Long = 0L,
    val postsCount: Long = 0L,
    val privatePage: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantAvatars: Map<String, String> = emptyMap(),
    val initiatorId: String = "",
    val lastMessage: String = "",
    val lastSenderId: String = "",
    val requestStatus: String = "ACCEPTED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DirectMessage(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val participantUids: List<String> = emptyList(),
    val messageType: String = "TEXT",
    val text: String = "",
    val mediaUrl: String = "",
    val voiceDurationSec: Long = 0L,
    val replyToId: String = "",
    val replyPreview: String = "",
    val deliveryStatus: String = "SENT",
    val deleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BartaServer(
    @DocumentId val id: String = "",
    val serverCode: String = "",
    val name: String = "",
    val description: String = "",
    val avatarUrl: String = "",
    val coverUrl: String = "",
    val ownerId: String = "",
    val adminUids: List<String> = emptyList(),
    val memberUids: List<String> = emptyList(),
    val publicDiscoverable: Boolean = true,
    val memberCount: Long = 1L,
    val joinOpenRequest: Boolean = true,
    val joinPasswordEnabled: Boolean = false,
    val joinInviteEnabled: Boolean = true,
    val joinFaceVerifyRequired: Boolean = false,
    val joinIdVerifyRequired: Boolean = false,
    val archiveExpiredNotices: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

object ServerPermissionKeys {
    const val SEND_TEXT = "sendText"
    const val SEND_PHOTOS = "sendPhotos"
    const val SEND_VOICE = "sendVoice"
    const val SEND_FILES = "sendFiles"
    const val SHARE_LINKS = "shareLinks"
    const val CREATE_POSTS = "createPosts"
    const val REPLY_MESSAGES = "replyMessages"
    const val SEND_MOD_REQUESTS = "sendModRequests"
    const val VIEW_MEMBERS = "viewMembers"
    const val INVITE_MEMBERS = "inviteMembers"
    const val MANAGE_NOTICES = "manageNotices"
    const val MANAGE_ROLES = "manageRoles"
    const val MODERATE_CONTENT = "moderateContent"

    val allWithLabels: List<Pair<String, String>> = listOf(
        SEND_TEXT to "Send text messages",
        SEND_PHOTOS to "Send photos",
        SEND_VOICE to "Send voice messages",
        SEND_FILES to "Send files",
        SHARE_LINKS to "Share links",
        CREATE_POSTS to "Create posts",
        REPLY_MESSAGES to "Reply to messages",
        SEND_MOD_REQUESTS to "Send moderation requests",
        VIEW_MEMBERS to "View member list",
        INVITE_MEMBERS to "Invite members",
        MANAGE_NOTICES to "Manage pinned notices",
        MANAGE_ROLES to "Manage roles & permissions",
        MODERATE_CONTENT to "Moderate content & queue",
    )

    fun ownerDefaults(): Map<String, Boolean> = allWithLabels.associate { it.first to true }

    fun moderatorDefaults(): Map<String, Boolean> = mapOf(
        SEND_TEXT to true,
        SEND_PHOTOS to true,
        SEND_VOICE to true,
        SEND_FILES to true,
        SHARE_LINKS to true,
        CREATE_POSTS to true,
        REPLY_MESSAGES to true,
        SEND_MOD_REQUESTS to true,
        VIEW_MEMBERS to true,
        INVITE_MEMBERS to true,
        MANAGE_NOTICES to true,
        MANAGE_ROLES to false,
        MODERATE_CONTENT to true,
    )

    fun memberDefaults(): Map<String, Boolean> = mapOf(
        SEND_TEXT to true,
        SEND_PHOTOS to true,
        SEND_VOICE to true,
        SEND_FILES to false,
        SHARE_LINKS to false,
        CREATE_POSTS to true,
        REPLY_MESSAGES to true,
        SEND_MOD_REQUESTS to true,
        VIEW_MEMBERS to true,
        INVITE_MEMBERS to false,
        MANAGE_NOTICES to false,
        MANAGE_ROLES to false,
        MODERATE_CONTENT to false,
    )

    fun guestDefaults(): Map<String, Boolean> = mapOf(
        SEND_TEXT to false,
        SEND_PHOTOS to false,
        SEND_VOICE to false,
        SEND_FILES to false,
        SHARE_LINKS to false,
        CREATE_POSTS to false,
        REPLY_MESSAGES to false,
        SEND_MOD_REQUESTS to true,
        VIEW_MEMBERS to true,
        INVITE_MEMBERS to false,
        MANAGE_NOTICES to false,
        MANAGE_ROLES to false,
        MODERATE_CONTENT to false,
    )
}

@Keep
@IgnoreExtraProperties
data class ServerRole(
    @DocumentId val id: String = "",
    val serverId: String = "",
    val name: String = "",
    val colorHex: String = "#1360EC",
    val priority: Long = 10L,
    val systemRole: Boolean = false,
    val permissions: Map<String, Boolean> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ServerMember(
    @DocumentId val id: String = "",
    val serverId: String = "",
    val userId: String = "",
    val displayName: String = "",
    val username: String = "",
    val avatarUrl: String = "",
    val verified: Boolean = false,
    val roleId: String = "member",
    val roleName: String = "Member",
    val positionTitle: String = "",
    val customLabel: String = "",
    val memberBio: String = "",
    val status: String = "ACTIVE",
    val overridePermissions: Map<String, Boolean> = emptyMap(),
    @ServerTimestamp val joinedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ServerNotice(
    @DocumentId val id: String = "",
    val serverId: String = "",
    val title: String = "",
    val description: String = "",
    val imageUrl: String = "",
    val creatorId: String = "",
    val creatorName: String = "",
    val expiresAtEpochMs: Long = 0L,
    val archived: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ServerMessage(
    @DocumentId val id: String = "",
    val serverId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderAvatar: String = "",
    val senderVerified: Boolean = false,
    val senderRoleName: String = "",
    val senderPositionTitle: String = "",
    val senderLabel: String = "",
    val messageType: String = "TEXT",
    val text: String = "",
    val mediaUrl: String = "",
    val voiceDurationSec: Long = 0L,
    val replyToId: String = "",
    val replyPreview: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ModerationRequest(
    @DocumentId val id: String = "",
    val serverId: String = "",
    val userId: String = "",
    val userName: String = "",
    val userAvatar: String = "",
    val requestType: String = "TEXT",
    val content: String = "",
    val mediaUrl: String = "",
    val status: String = "PENDING",
    val moderatorReply: String = "",
    val reviewedBy: String = "",
    val reviewedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ServerJoinRequest(
    @DocumentId val id: String = "",
    val serverId: String = "",
    val userId: String = "",
    val userName: String = "",
    val userAvatar: String = "",
    val userVerified: Boolean = false,
    val method: String = "OPEN",
    val inviteCode: String = "",
    val note: String = "",
    val status: String = "PENDING",
    val reviewedBy: String = "",
    val reviewNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ServerInvitation(
    @DocumentId val id: String = "",
    val serverId: String = "",
    val code: String = "",
    val createdBy: String = "",
    val maxUses: Long = 25L,
    val usedCount: Long = 0L,
    val active: Boolean = true,
    val expiresAtEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ModerationLog(
    @DocumentId val id: String = "",
    val serverId: String = "",
    val actorId: String = "",
    val actorName: String = "",
    val action: String = "",
    val targetId: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NotificationItem(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val actorId: String = "",
    val actorName: String = "",
    val category: String = "FOLLOW",
    val title: String = "",
    val body: String = "",
    val targetId: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VerificationRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val username: String = "",
    val requestType: String = "FACE_MATCH",
    val consentAccepted: Boolean = false,
    val livenessFramesCount: Long = 0L,
    val providerConfigured: Boolean = false,
    val status: String = "PENDING_PROVIDER",
    val reviewNote: String = "",
    val reviewedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SafetyReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val targetType: String = "POST",
    val targetId: String = "",
    val targetOwnerId: String = "",
    val reason: String = "",
    val details: String = "",
    val status: String = "OPEN",
    val resolutionNote: String = "",
    val resolvedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserSessionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deviceName: String = "",
    val platform: String = "Android",
    @ServerTimestamp val lastActiveAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowRecord(
    @DocumentId val id: String = "",
    val followerId: String = "",
    val targetId: String = "",
    val targetType: String = "USER",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlatformAuditLog(
    @DocumentId val id: String = "",
    val actorId: String = "",
    val actorEmail: String = "",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
