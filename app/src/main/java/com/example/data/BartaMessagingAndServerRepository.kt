package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class BartaMessagingAndServerRepository(
    private val db: FirebaseFirestore,
    private val socialRepo: BartaSocialRepository
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        BartaSocialRepository(context)
    )

    private val auth = Firebase.auth

    private fun requireUid(): String = auth.currentUser?.uid
        ?: throw IllegalStateException("Please sign in with Google to continue.")

    private fun <T> Flow<T>.logErrors(op: OperationType, path: String, expectedUid: String): Flow<T> =
        catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val toLog = fsError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == expectedUid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // --- 1:1 Direct Messaging ---
    fun observeConversations(userId: String): Flow<List<Conversation>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("conversations")
                .whereArrayContains("participantUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .logErrors(OperationType.LIST, "conversations", uid)
        )
    }

    fun observeDirectMessages(conversationId: String): Flow<List<DirectMessage>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("conversations").document(conversationId).collection("messages")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(DirectMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logErrors(OperationType.LIST, "conversations/$conversationId/messages", uid)
        )
    }

    suspend fun startOrSendDirectMessage(
        sender: UserProfile,
        recipient: UserProfile,
        messageType: String,
        text: String,
        mediaUrl: String = "",
        voiceDurationSec: Long = 0L,
        replyToId: String = "",
        replyPreview: String = "",
        asRequest: Boolean = false
    ): Result<String> = try {
        val uid = requireUid()
        val cleanText = text.trim().take(2000)
        require(cleanText.isNotEmpty() || mediaUrl.isNotBlank() || messageType == "VOICE") {
            "Enter a message before sending."
        }
        val convId = SecurityUtils.conversationIdFor(uid, recipient.userId)
        val convRef = db.collection("conversations").document(convId)
        val existing = convRef.get().await()
        val preview = when (messageType) {
            "PHOTO" -> "Photo attachment"
            "VOICE" -> "Voice message (${voiceDurationSec}s)"
            else -> cleanText.take(120)
        }
        val participants = listOf(uid, recipient.userId).sorted()

        val msgRef = convRef.collection("messages").document()
        val msgPayload = mapOf<String, Any?>(
            "senderId" to uid,
            "senderName" to sender.fullName.take(80),
            "participantUids" to participants,
            "messageType" to messageType,
            "text" to cleanText,
            "mediaUrl" to mediaUrl.take(600).ifBlank { null },
            "voiceDurationSec" to if (messageType == "VOICE") voiceDurationSec.coerceIn(1L, 600L) else null,
            "replyToId" to replyToId.take(128).ifBlank { null },
            "replyPreview" to replyPreview.take(160).ifBlank { null },
            "deliveryStatus" to "SENT",
            "deleted" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }

        val batch = db.batch()
        if (!existing.exists()) {
            batch.set(
                convRef,
                mapOf(
                    "participantUids" to participants,
                    "participantNames" to mapOf(uid to sender.fullName, recipient.userId to recipient.fullName),
                    "participantAvatars" to mapOf(uid to sender.avatarUrl, recipient.userId to recipient.avatarUrl),
                    "initiatorId" to uid,
                    "lastMessage" to preview,
                    "lastSenderId" to uid,
                    "requestStatus" to if (asRequest) "PENDING" else "ACCEPTED",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
        } else {
            batch.update(
                convRef,
                mapOf(
                    "lastMessage" to preview,
                    "lastSenderId" to uid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
        }
        batch.set(msgRef, msgPayload)
        batch.commit().await()

        socialRepo.enqueueNotification(
            recipientId = recipient.userId,
            actorId = uid,
            actorName = sender.fullName,
            category = if (asRequest) "MESSAGE_REQUEST" else "MESSAGE",
            title = if (asRequest) "New message request" else sender.fullName,
            body = preview,
            targetId = convId
        )
        Result.success(convId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "conversations")
        Result.failure(e)
    }

    suspend fun updateConversationStatus(convId: String, status: String): Result<Unit> =
        runMutation(OperationType.UPDATE, "conversations/$convId") {
            requireUid()
            db.collection("conversations").document(convId)
                .update(mapOf("requestStatus" to status, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
        }

    suspend fun deleteDirectMessage(convId: String, msgId: String): Result<Unit> =
        runMutation(OperationType.UPDATE, "conversations/$convId/messages/$msgId") {
            requireUid()
            db.collection("conversations").document(convId).collection("messages").document(msgId)
                .update(
                    mapOf(
                        "text" to "Message deleted",
                        "deleted" to true,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
        }

    // --- Barta Servers ---
    fun observeMyServers(userId: String): Flow<List<BartaServer>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("servers")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(BartaServer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .logErrors(OperationType.LIST, "servers", uid)
        )
    }

    fun observeDiscoverableServers(): Flow<List<BartaServer>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("servers")
                .whereEqualTo("publicDiscoverable", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(BartaServer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.memberCount }
                }
                .logErrors(OperationType.LIST, "servers", uid)
        )
    }

    fun observeServer(serverId: String): Flow<BartaServer?> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("servers").document(serverId)
                .snapshots()
                .map { it.toObject(BartaServer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logErrors(OperationType.GET, "servers/$serverId", uid)
        )
    }

    fun observeServerMembers(serverId: String): Flow<List<ServerMember>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("servers").document(serverId).collection("members")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ServerMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.roleName }
                }
                .logErrors(OperationType.LIST, "servers/$serverId/members", uid)
        )
    }

    fun observeServerRoles(serverId: String): Flow<List<ServerRole>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("servers").document(serverId).collection("roles")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ServerRole::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.priority }
                }
                .logErrors(OperationType.LIST, "servers/$serverId/roles", uid)
        )
    }

    fun observeServerAnnouncements(serverId: String): Flow<List<ServerNotice>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("servers").document(serverId).collection("announcements")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ServerNotice::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logErrors(OperationType.LIST, "servers/$serverId/announcements", uid)
        )
    }

    fun observeServerMessages(serverId: String): Flow<List<ServerMessage>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("servers").document(serverId).collection("messages")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ServerMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logErrors(OperationType.LIST, "servers/$serverId/messages", uid)
        )
    }

    fun observeModerationRequests(serverId: String): Flow<List<ModerationRequest>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("servers").document(serverId).collection("moderation_requests")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ModerationRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logErrors(OperationType.LIST, "servers/$serverId/moderation_requests", uid)
        )
    }

    fun observeMyModerationRequests(serverId: String, userId: String): Flow<List<ModerationRequest>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("servers").document(serverId).collection("moderation_requests")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ModerationRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logErrors(OperationType.LIST, "servers/$serverId/moderation_requests", uid)
        )
    }

    fun observeJoinRequests(serverId: String): Flow<List<ServerJoinRequest>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("servers").document(serverId).collection("join_requests")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ServerJoinRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logErrors(OperationType.LIST, "servers/$serverId/join_requests", uid)
        )
    }

    fun observeInvitations(serverId: String): Flow<List<ServerInvitation>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("servers").document(serverId).collection("invitations")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ServerInvitation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logErrors(OperationType.LIST, "servers/$serverId/invitations", uid)
        )
    }

    fun observeModerationLogs(serverId: String): Flow<List<ModerationLog>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("servers").document(serverId).collection("moderation_logs")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ModerationLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logErrors(OperationType.LIST, "servers/$serverId/moderation_logs", uid)
        )
    }

    suspend fun createServer(
        owner: UserProfile,
        name: String,
        description: String,
        publicDiscoverable: Boolean,
        joinOpenRequest: Boolean,
        joinPassword: String,
        joinInviteEnabled: Boolean,
        joinFaceVerifyRequired: Boolean,
        joinIdVerifyRequired: Boolean
    ): Result<String> = try {
        val uid = requireUid()
        val cleanName = name.trim().take(80)
        require(cleanName.length >= 2) { "Server name must be at least 2 characters." }
        val serverRef = db.collection("servers").document()
        val serverId = serverRef.id
        val code = SecurityUtils.generateServerCode()
        val passwordEnabled = joinPassword.trim().isNotEmpty()

        val serverPayload = mapOf(
            "serverCode" to code,
            "name" to cleanName,
            "description" to description.trim().take(500),
            "ownerId" to uid,
            "adminUids" to listOf(uid),
            "memberUids" to listOf(uid),
            "publicDiscoverable" to publicDiscoverable,
            "memberCount" to 1L,
            "joinOpenRequest" to joinOpenRequest,
            "joinPasswordEnabled" to passwordEnabled,
            "joinInviteEnabled" to joinInviteEnabled,
            "joinFaceVerifyRequired" to joinFaceVerifyRequired,
            "joinIdVerifyRequired" to joinIdVerifyRequired,
            "archiveExpiredNotices" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        serverRef.set(serverPayload).await()

        val batch = db.batch()
        // Default roles
        val roles = listOf(
            Triple("owner", "Owner", 100L) to Pair("#1360EC", ServerPermissionKeys.ownerDefaults()),
            Triple("moderator", "Moderator", 70L) to Pair("#0E7490", ServerPermissionKeys.moderatorDefaults()),
            Triple("member", "Member", 30L) to Pair("#3B82F6", ServerPermissionKeys.memberDefaults()),
            Triple("guest", "Guest", 10L) to Pair("#64748B", ServerPermissionKeys.guestDefaults()),
        )
        roles.forEach { (meta, style) ->
            batch.set(
                serverRef.collection("roles").document(meta.first),
                mapOf(
                    "serverId" to serverId,
                    "name" to meta.second,
                    "colorHex" to style.first,
                    "priority" to meta.third,
                    "systemRole" to true,
                    "permissions" to style.second,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
        }
        batch.set(
            serverRef.collection("members").document(uid),
            mapOf(
                "serverId" to serverId,
                "userId" to uid,
                "displayName" to owner.fullName.take(80),
                "username" to owner.username.take(32),
                "avatarUrl" to owner.avatarUrl.take(600),
                "verified" to owner.verified,
                "roleId" to "owner",
                "roleName" to "Owner",
                "positionTitle" to "Founder",
                "customLabel" to "Admin",
                "memberBio" to "Server creator",
                "status" to "ACTIVE",
                "overridePermissions" to emptyMap<String, Boolean>(),
                "joinedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        if (passwordEnabled) {
            val salt = SecurityUtils.generateSalt()
            val hash = SecurityUtils.sha256Salted(joinPassword.trim(), salt)
            batch.set(
                serverRef.collection("secrets").document("join"),
                mapOf("salt" to salt, "passwordHash" to hash, "updatedAt" to FieldValue.serverTimestamp())
            )
        }
        val firstInvite = SecurityUtils.generateInviteCode()
        batch.set(
            serverRef.collection("invitations").document(firstInvite),
            mapOf(
                "serverId" to serverId,
                "code" to firstInvite,
                "createdBy" to uid,
                "maxUses" to 50L,
                "usedCount" to 0L,
                "active" to true,
                "expiresAtEpochMs" to (System.currentTimeMillis() + 30L * 86400_000L),
                "createdAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.set(
            serverRef.collection("moderation_logs").document(),
            mapOf(
                "serverId" to serverId,
                "actorId" to uid,
                "actorName" to owner.fullName.take(80),
                "action" to "SERVER_CREATED",
                "targetId" to serverId,
                "details" to "Created server $cleanName ($code)",
                "createdAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.commit().await()
        Result.success(serverId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "servers")
        Result.failure(e)
    }

    suspend fun submitJoinRequest(
        server: BartaServer,
        user: UserProfile,
        method: String,
        inviteCode: String = "",
        note: String = ""
    ): Result<Unit> = runMutation(OperationType.CREATE, "servers/${server.id}/join_requests") {
        val uid = requireUid()
        if (method == "FACE_VERIFY" && !user.verified) {
            error("Complete Barta's free blue face verification before joining with this method.")
        }
        val payload = mapOf<String, Any?>(
            "serverId" to server.id,
            "userId" to uid,
            "userName" to user.fullName.take(80),
            "userAvatar" to user.avatarUrl.take(600),
            "userVerified" to user.verified,
            "method" to method,
            "inviteCode" to inviteCode.trim().uppercase().take(32).ifBlank { null },
            "note" to note.trim().take(300).ifBlank { null },
            "status" to "PENDING",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
        db.collection("servers").document(server.id).collection("join_requests").document(uid)
            .set(payload).await()
    }

    suspend fun reviewJoinRequest(
        server: BartaServer,
        actor: UserProfile,
        request: ServerJoinRequest,
        approve: Boolean,
        note: String = ""
    ): Result<Unit> = runMutation(OperationType.UPDATE, "servers/${server.id}/join_requests/${request.id}") {
        val uid = requireUid()
        val serverRef = db.collection("servers").document(server.id)
        val batch = db.batch()
        batch.update(
            serverRef.collection("join_requests").document(request.id),
            mapOf(
                "status" to if (approve) "APPROVED" else "REJECTED",
                "reviewedBy" to uid,
                "reviewNote" to note.trim().take(240),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        if (approve) {
            batch.update(
                serverRef,
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(request.userId),
                    "memberCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                serverRef.collection("members").document(request.userId),
                mapOf(
                    "serverId" to server.id,
                    "userId" to request.userId,
                    "displayName" to request.userName.take(80),
                    "username" to SecurityUtils.sanitizeId(request.userName.lowercase()).take(32),
                    "avatarUrl" to request.userAvatar.take(600),
                    "verified" to request.userVerified,
                    "roleId" to "member",
                    "roleName" to "Member",
                    "positionTitle" to "",
                    "customLabel" to "",
                    "memberBio" to "",
                    "status" to "ACTIVE",
                    "overridePermissions" to emptyMap<String, Boolean>(),
                    "joinedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
        }
        batch.set(
            serverRef.collection("moderation_logs").document(),
            mapOf(
                "serverId" to server.id,
                "actorId" to uid,
                "actorName" to actor.fullName.take(80),
                "action" to if (approve) "APPROVE_MEMBER" else "REJECT_MEMBER",
                "targetId" to request.userId,
                "details" to "${if (approve) "Approved" else "Rejected"} ${request.userName} (${request.method})",
                "createdAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.commit().await()
        socialRepo.enqueueNotification(
            recipientId = request.userId,
            actorId = uid,
            actorName = server.name,
            category = "SERVER_JOIN",
            title = if (approve) "Server request approved" else "Server request declined",
            body = if (approve) "You are now a member of ${server.name}." else "Your request to join ${server.name} was declined.",
            targetId = server.id
        )
    }

    suspend fun publishAnnouncement(
        serverId: String,
        serverName: String,
        memberUids: List<String>,
        creator: UserProfile,
        title: String,
        description: String,
        expiresAtEpochMs: Long,
        imageUrl: String = ""
    ): Result<Unit> = runMutation(OperationType.CREATE, "servers/$serverId/announcements") {
        val uid = requireUid()
        require(title.trim().length >= 2) { "Announcement title is required." }
        require(description.trim().length >= 2) { "Announcement description is required." }
        require(expiresAtEpochMs > System.currentTimeMillis()) { "Expiration must be in the future." }

        val serverRef = db.collection("servers").document(serverId)
        val batch = db.batch()
        batch.set(
            serverRef.collection("announcements").document(),
            mapOf<String, Any?>(
                "serverId" to serverId,
                "title" to title.trim().take(120),
                "description" to description.trim().take(1500),
                "imageUrl" to imageUrl.trim().take(600).ifBlank { null },
                "creatorId" to uid,
                "creatorName" to creator.fullName.take(80),
                "expiresAtEpochMs" to expiresAtEpochMs,
                "archived" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
        )
        batch.set(
            serverRef.collection("moderation_logs").document(),
            mapOf(
                "serverId" to serverId,
                "actorId" to uid,
                "actorName" to creator.fullName.take(80),
                "action" to "NOTICE_PUBLISHED",
                "targetId" to serverId,
                "details" to "Pinned notice: ${title.trim().take(80)}",
                "createdAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.commit().await()
        memberUids.filter { it != uid }.take(25).forEach { memberUid ->
            socialRepo.enqueueNotification(
                recipientId = memberUid,
                actorId = uid,
                actorName = serverName,
                category = "SERVER_NOTICE",
                title = "Pinned notice in $serverName",
                body = title.trim().take(100),
                targetId = serverId
            )
        }
    }

    suspend fun archiveAnnouncement(serverId: String, noticeId: String): Result<Unit> =
        runMutation(OperationType.UPDATE, "servers/$serverId/announcements/$noticeId") {
            requireUid()
            db.collection("servers").document(serverId).collection("announcements").document(noticeId)
                .update(mapOf("archived" to true, "updatedAt" to FieldValue.serverTimestamp())).await()
        }

    suspend fun sendServerMessage(
        serverId: String,
        sender: UserProfile,
        member: ServerMember?,
        messageType: String,
        text: String,
        mediaUrl: String = "",
        voiceDurationSec: Long = 0L,
        replyToId: String = "",
        replyPreview: String = ""
    ): Result<Unit> = runMutation(OperationType.CREATE, "servers/$serverId/messages") {
        val uid = requireUid()
        val cleanText = text.trim().take(2000)
        require(cleanText.isNotEmpty() || mediaUrl.isNotBlank() || messageType == "VOICE") {
            "Enter a message first."
        }
        val payload = mapOf<String, Any?>(
            "serverId" to serverId,
            "senderId" to uid,
            "senderName" to sender.fullName.take(80),
            "senderAvatar" to sender.avatarUrl.take(600),
            "senderVerified" to sender.verified,
            "senderRoleName" to (member?.roleName ?: "Member").take(40),
            "senderPositionTitle" to (member?.positionTitle ?: "").take(60),
            "senderLabel" to (member?.customLabel ?: "").take(40),
            "messageType" to messageType,
            "text" to cleanText,
            "mediaUrl" to mediaUrl.trim().take(600).ifBlank { null },
            "voiceDurationSec" to if (messageType == "VOICE") voiceDurationSec.coerceIn(1L, 600L) else null,
            "replyToId" to replyToId.take(128).ifBlank { null },
            "replyPreview" to replyPreview.take(160).ifBlank { null },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
        db.collection("servers").document(serverId).collection("messages").document().set(payload).await()
    }

    suspend fun submitModerationRequest(
        serverId: String,
        user: UserProfile,
        requestType: String,
        content: String,
        mediaUrl: String = ""
    ): Result<Unit> = runMutation(OperationType.CREATE, "servers/$serverId/moderation_requests") {
        val uid = requireUid()
        val clean = content.trim().take(2000)
        require(clean.isNotEmpty()) { "Include content or a caption for moderator review." }
        val payload = mapOf<String, Any?>(
            "serverId" to serverId,
            "userId" to uid,
            "userName" to user.fullName.take(80),
            "userAvatar" to user.avatarUrl.take(600),
            "requestType" to requestType,
            "content" to clean,
            "mediaUrl" to mediaUrl.trim().take(600).ifBlank { null },
            "status" to "PENDING",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
        db.collection("servers").document(serverId).collection("moderation_requests").document()
            .set(payload).await()
    }

    suspend fun reviewModerationRequest(
        server: BartaServer,
        moderator: UserProfile,
        request: ModerationRequest,
        decision: String, // APPROVED, REJECTED, BLOCKED
        reply: String
    ): Result<Unit> = runMutation(OperationType.UPDATE, "servers/${server.id}/moderation_requests/${request.id}") {
        val uid = requireUid()
        val serverRef = db.collection("servers").document(server.id)
        val batch = db.batch()
        batch.update(
            serverRef.collection("moderation_requests").document(request.id),
            mapOf(
                "status" to decision,
                "moderatorReply" to reply.trim().take(500),
                "reviewedBy" to uid,
                "reviewedByName" to moderator.fullName.take(80),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        if (decision == "APPROVED") {
            batch.set(
                serverRef.collection("messages").document(),
                mapOf<String, Any?>(
                    "serverId" to server.id,
                    "senderId" to request.userId,
                    "senderName" to request.userName.take(80),
                    "senderAvatar" to request.userAvatar.take(600),
                    "senderVerified" to false,
                    "senderRoleName" to "Approved",
                    "senderPositionTitle" to "Moderator cleared",
                    "senderLabel" to "",
                    "messageType" to request.requestType,
                    "text" to request.content,
                    "mediaUrl" to request.mediaUrl.ifBlank { null },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
            )
        }
        batch.set(
            serverRef.collection("moderation_logs").document(),
            mapOf(
                "serverId" to server.id,
                "actorId" to uid,
                "actorName" to moderator.fullName.take(80),
                "action" to "MOD_QUEUE_$decision",
                "targetId" to request.userId,
                "details" to "$decision ${request.requestType} request from ${request.userName}",
                "createdAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.commit().await()
    }

    suspend fun saveCustomRole(
        serverId: String,
        roleId: String?,
        name: String,
        colorHex: String,
        priority: Long,
        permissions: Map<String, Boolean>,
        actor: UserProfile
    ): Result<Unit> = runMutation(OperationType.WRITE, "servers/$serverId/roles") {
        val uid = requireUid()
        val cleanName = name.trim().take(40)
        require(cleanName.length >= 2) { "Role name must be at least 2 characters." }
        val cleanId = roleId?.takeIf { it.isNotBlank() } ?: SecurityUtils.sanitizeId(cleanName.lowercase()).take(48)
        val serverRef = db.collection("servers").document(serverId)
        val existing = serverRef.collection("roles").document(cleanId).get().await()
        val batch = db.batch()
        if (existing.exists()) {
            batch.update(
                serverRef.collection("roles").document(cleanId),
                mapOf(
                    "name" to cleanName,
                    "colorHex" to colorHex.take(9),
                    "priority" to priority.coerceIn(0L, 100L),
                    "permissions" to permissions,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
        } else {
            batch.set(
                serverRef.collection("roles").document(cleanId),
                mapOf(
                    "serverId" to serverId,
                    "name" to cleanName,
                    "colorHex" to colorHex.take(9),
                    "priority" to priority.coerceIn(0L, 100L),
                    "systemRole" to false,
                    "permissions" to permissions,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
        }
        batch.set(
            serverRef.collection("moderation_logs").document(),
            mapOf(
                "serverId" to serverId,
                "actorId" to uid,
                "actorName" to actor.fullName.take(80),
                "action" to "ROLE_SAVED",
                "targetId" to cleanId,
                "details" to "Updated role '$cleanName' permissions",
                "createdAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.commit().await()
    }

    suspend fun updateMemberIdentityAndRole(
        server: BartaServer,
        actor: UserProfile,
        member: ServerMember,
        roleId: String,
        roleName: String,
        positionTitle: String,
        customLabel: String,
        status: String
    ): Result<Unit> = runMutation(OperationType.UPDATE, "servers/${server.id}/members/${member.userId}") {
        val uid = requireUid()
        val serverRef = db.collection("servers").document(server.id)
        val batch = db.batch()
        batch.update(
            serverRef.collection("members").document(member.userId),
            mapOf(
                "roleId" to roleId.take(64),
                "roleName" to roleName.take(40),
                "positionTitle" to positionTitle.trim().take(60),
                "customLabel" to customLabel.trim().take(40),
                "status" to status,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.set(
            serverRef.collection("moderation_logs").document(),
            mapOf(
                "serverId" to server.id,
                "actorId" to uid,
                "actorName" to actor.fullName.take(80),
                "action" to "MEMBER_UPDATED",
                "targetId" to member.userId,
                "details" to "Set ${member.displayName} role=$roleName, title=$positionTitle, status=$status",
                "createdAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.commit().await()
        socialRepo.enqueueNotification(
            recipientId = member.userId,
            actorId = uid,
            actorName = server.name,
            category = "ROLE_CHANGE",
            title = "Server role updated",
            body = "Your role in ${server.name} is now $roleName${if (positionTitle.isNotBlank()) " • $positionTitle" else ""}.",
            targetId = server.id
        )
    }

    suspend fun createInvitation(serverId: String, maxUses: Long, actor: UserProfile): Result<String> = try {
        val uid = requireUid()
        val code = SecurityUtils.generateInviteCode()
        val serverRef = db.collection("servers").document(serverId)
        val batch = db.batch()
        batch.set(
            serverRef.collection("invitations").document(code),
            mapOf(
                "serverId" to serverId,
                "code" to code,
                "createdBy" to uid,
                "maxUses" to maxUses.coerceIn(1L, 500L),
                "usedCount" to 0L,
                "active" to true,
                "expiresAtEpochMs" to (System.currentTimeMillis() + 14L * 86400_000L),
                "createdAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.set(
            serverRef.collection("moderation_logs").document(),
            mapOf(
                "serverId" to serverId,
                "actorId" to uid,
                "actorName" to actor.fullName.take(80),
                "action" to "INVITE_CREATED",
                "targetId" to code,
                "details" to "Created invite code $code",
                "createdAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.commit().await()
        Result.success(code)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "servers/$serverId/invitations")
        Result.failure(e)
    }

    suspend fun updateServerJoinSettings(
        serverId: String,
        joinOpenRequest: Boolean,
        joinPasswordEnabled: Boolean,
        newPassword: String,
        joinInviteEnabled: Boolean,
        joinFaceVerifyRequired: Boolean,
        joinIdVerifyRequired: Boolean,
        archiveExpiredNotices: Boolean
    ): Result<Unit> = runMutation(OperationType.UPDATE, "servers/$serverId") {
        requireUid()
        val serverRef = db.collection("servers").document(serverId)
        val batch = db.batch()
        batch.update(
            serverRef,
            mapOf(
                "joinOpenRequest" to joinOpenRequest,
                "joinPasswordEnabled" to joinPasswordEnabled,
                "joinInviteEnabled" to joinInviteEnabled,
                "joinFaceVerifyRequired" to joinFaceVerifyRequired,
                "joinIdVerifyRequired" to joinIdVerifyRequired,
                "archiveExpiredNotices" to archiveExpiredNotices,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        if (joinPasswordEnabled && newPassword.trim().isNotEmpty()) {
            val salt = SecurityUtils.generateSalt()
            val hash = SecurityUtils.sha256Salted(newPassword.trim(), salt)
            batch.set(
                serverRef.collection("secrets").document("join"),
                mapOf("salt" to salt, "passwordHash" to hash, "updatedAt" to FieldValue.serverTimestamp())
            )
        }
        batch.commit().await()
    }

    suspend fun transferServerOwnership(server: BartaServer, actor: UserProfile, newOwnerUid: String): Result<Unit> =
        runMutation(OperationType.UPDATE, "servers/${server.id}") {
            val uid = requireUid()
            require(server.ownerId == uid) { "Only the server owner can transfer ownership." }
            val serverRef = db.collection("servers").document(server.id)
            val batch = db.batch()
            batch.update(
                serverRef,
                mapOf(
                    "ownerId" to newOwnerUid,
                    "adminUids" to FieldValue.arrayUnion(newOwnerUid),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                serverRef.collection("moderation_logs").document(),
                mapOf(
                    "serverId" to server.id,
                    "actorId" to uid,
                    "actorName" to actor.fullName.take(80),
                    "action" to "OWNERSHIP_TRANSFER",
                    "targetId" to newOwnerUid,
                    "details" to "Transferred ownership to $newOwnerUid",
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
        }

    suspend fun removeMember(server: BartaServer, actor: UserProfile, targetUid: String): Result<Unit> =
        runMutation(OperationType.DELETE, "servers/${server.id}/members/$targetUid") {
            val uid = requireUid()
            require(targetUid != server.ownerId) { "Server owner cannot be removed." }
            val serverRef = db.collection("servers").document(server.id)
            val batch = db.batch()
            batch.delete(serverRef.collection("members").document(targetUid))
            batch.update(
                serverRef,
                mapOf(
                    "memberUids" to FieldValue.arrayRemove(targetUid),
                    "adminUids" to FieldValue.arrayRemove(targetUid),
                    "memberCount" to FieldValue.increment(-1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                serverRef.collection("moderation_logs").document(),
                mapOf(
                    "serverId" to server.id,
                    "actorId" to uid,
                    "actorName" to actor.fullName.take(80),
                    "action" to "MEMBER_REMOVED",
                    "targetId" to targetUid,
                    "details" to "Removed member $targetUid",
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
        }

    private suspend fun runMutation(op: OperationType, path: String, block: suspend () -> Unit): Result<Unit> =
        try {
            block()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, path)
            Result.failure(e)
        }
}
