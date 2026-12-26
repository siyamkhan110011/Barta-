package com.example.data

import android.content.Context
import android.os.Build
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
import java.util.Locale

class BartaSocialRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUid(): String = auth.currentUser?.uid
        ?: throw IllegalStateException("Please sign in with Google to continue.")

    private fun <T> Flow<T>.logFirestoreErrors(op: OperationType, path: String, expectedUid: String): Flow<T> =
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

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("user_profiles").document(userId)
                .snapshots()
                .map { snap -> snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.GET, "user_profiles/$userId", uid)
        )
    }

    fun observeAllProfiles(): Flow<List<UserProfile>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("user_profiles")
                .whereEqualTo("suspended", false)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.followersCount }
                }
                .logFirestoreErrors(OperationType.LIST, "user_profiles", uid)
        )
    }

    fun observePrivateInfo(userId: String): Flow<UserPrivateInfo?> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("users").document(userId).collection("private").document("info")
                .snapshots()
                .map { snap -> snap.toObject(UserPrivateInfo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.GET, "users/$userId/private/info", uid)
        )
    }

    fun observePublicPosts(): Flow<List<Post>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("posts")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, "posts", uid)
        )
    }

    fun observeMyPosts(userId: String): Flow<List<Post>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("posts")
                .whereEqualTo("authorId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, "posts", uid)
        )
    }

    fun observeComments(postId: String): Flow<List<CommentItem>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("posts").document(postId).collection("comments")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CommentItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, "posts/$postId/comments", uid)
        )
    }

    fun observeReplies(postId: String, commentId: String): Flow<List<CommentItem>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("posts").document(postId).collection("comments").document(commentId).collection("replies")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CommentItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, "posts/$postId/comments/$commentId/replies", uid)
        )
    }

    fun observeMyLikes(postId: String, userId: String): Flow<Boolean> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("posts").document(postId).collection("likes").document(userId)
                .snapshots()
                .map { it.exists() }
                .logFirestoreErrors(OperationType.GET, "posts/$postId/likes/$userId", uid)
        )
    }

    fun observeMyFollows(userId: String): Flow<Set<String>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("follows")
                .whereEqualTo("followerId", userId)
                .snapshots()
                .map { snap -> snap.documents.mapNotNull { it.getString("targetId") }.toSet() }
                .logFirestoreErrors(OperationType.LIST, "follows", uid)
        )
    }

    fun observePages(): Flow<List<BartaPage>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("pages")
                .whereEqualTo("privatePage", false)
                .snapshots()
                .map { snap ->
                    snap.toObjects(BartaPage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.followersCount }
                }
                .logFirestoreErrors(OperationType.LIST, "pages", uid)
        )
    }

    fun observeNotifications(userId: String): Flow<List<NotificationItem>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("users").document(userId).collection("notifications")
                .snapshots()
                .map { snap ->
                    snap.toObjects(NotificationItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, "users/$userId/notifications", uid)
        )
    }

    fun observeSavedPostIds(userId: String): Flow<Set<String>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("users").document(userId).collection("saved_posts")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .logFirestoreErrors(OperationType.LIST, "users/$userId/saved_posts", uid)
        )
    }

    fun observeBlockedUids(userId: String): Flow<Set<String>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("users").document(userId).collection("blocked_users")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .logFirestoreErrors(OperationType.LIST, "users/$userId/blocked_users", uid)
        )
    }

    fun observeMutedUids(userId: String): Flow<Set<String>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("users").document(userId).collection("muted_accounts")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .logFirestoreErrors(OperationType.LIST, "users/$userId/muted_accounts", uid)
        )
    }

    fun observeHiddenPostIds(userId: String): Flow<Set<String>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("users").document(userId).collection("hidden_posts")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .logFirestoreErrors(OperationType.LIST, "users/$userId/hidden_posts", uid)
        )
    }

    fun observeSessions(userId: String): Flow<List<UserSessionRecord>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("users").document(userId).collection("sessions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserSessionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.lastActiveAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, "users/$userId/sessions", uid)
        )
    }

    fun observeMyVerificationRequests(userId: String): Flow<List<VerificationRequest>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("verification_requests")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(VerificationRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, "verification_requests", uid)
        )
    }

    // Admin Streams
    fun observeAllVerificationRequestsForAdmin(): Flow<List<VerificationRequest>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("verification_requests")
                .snapshots()
                .map { snap ->
                    snap.toObjects(VerificationRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, "verification_requests", uid)
        )
    }

    fun observeAllReportsForAdmin(): Flow<List<SafetyReport>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("reports")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SafetyReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, "reports", uid)
        )
    }

    fun observePlatformAuditLogs(): Flow<List<PlatformAuditLog>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("platform_audit_logs")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PlatformAuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, "platform_audit_logs", uid)
        )
    }

    suspend fun completeOnboardingProfile(
        fullName: String,
        username: String,
        phoneNumber: String,
        birthDate: String,
        gender: String,
        bio: String,
        avatarUrl: String
    ): Result<Unit> = runMutation(OperationType.CREATE, "user_profiles") {
        val uid = requireUid()
        val email = auth.currentUser?.email.orEmpty()
        val cleanName = fullName.trim().take(80)
        val cleanHandle = username.trim().lowercase(Locale.US).replace(Regex("[^a-z0-9_]"), "").take(30)
        require(cleanName.length >= 2) { "Enter your full name (at least 2 characters)." }
        require(cleanHandle.length >= 3) { "Username must be at least 3 characters (letters, numbers, _)." }

        val minor = SecurityUtils.isMinorFromBirthDate(birthDate.trim())
        val bartaId = SecurityUtils.generateBartaId(uid)

        val publicPayload = mapOf<String, Any?>(
            "userId" to uid,
            "bartaId" to bartaId,
            "fullName" to cleanName,
            "username" to cleanHandle,
            "bio" to bio.trim().take(300),
            "avatarUrl" to avatarUrl.trim().take(600),
            "verified" to false,
            "privateProfile" to minor,
            "followersCount" to 0L,
            "followingCount" to 0L,
            "postsCount" to 0L,
            "suspended" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }

        val privatePayload = mapOf<String, Any?>(
            "userId" to uid,
            "email" to email.take(160),
            "phoneNumber" to phoneNumber.trim().take(24),
            "phoneVerified" to false,
            "birthDate" to birthDate.trim().take(20),
            "minorAccount" to minor,
            "gender" to gender.trim().take(40),
            "whoCanMessage" to if (minor) "FOLLOWERS" else "EVERYONE",
            "whoCanComment" to if (minor) "FOLLOWERS" else "EVERYONE",
            "whoCanMention" to if (minor) "FOLLOWERS" else "EVERYONE",
            "showFollowers" to !minor,
            "showFollowing" to !minor,
            "showJoinedDate" to true,
            "notifLikes" to true,
            "notifComments" to true,
            "notifFollows" to true,
            "notifMessages" to true,
            "notifServers" to true,
            "notifMentions" to true,
            "pushEnabled" to true,
            "twoFactorEnabled" to false,
            "themeMode" to "SYSTEM",
            "sensitiveContentMode" to if (minor) "STRICT" else "STANDARD",
            "accountStatus" to "ACTIVE",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }

        val sessionPayload = mapOf(
            "userId" to uid,
            "deviceName" to "${Build.MANUFACTURER} ${Build.MODEL}".take(100),
            "platform" to "Android ${Build.VERSION.RELEASE}",
            "lastActiveAt" to FieldValue.serverTimestamp()
        )

        val batch = db.batch()
        batch.set(db.collection("user_profiles").document(uid), publicPayload)
        batch.set(db.collection("users").document(uid).collection("private").document("info"), privatePayload)
        batch.set(db.collection("users").document(uid).collection("sessions").document("current_android"), sessionPayload)
        batch.commit().await()
    }

    suspend fun updateProfile(
        fullName: String,
        username: String,
        bio: String,
        avatarUrl: String,
        coverUrl: String,
        privateProfile: Boolean
    ): Result<Unit> = runMutation(OperationType.UPDATE, "user_profiles") {
        val uid = requireUid()
        val cleanName = fullName.trim().take(80)
        val cleanHandle = username.trim().lowercase(Locale.US).replace(Regex("[^a-z0-9_]"), "").take(30)
        require(cleanName.length >= 2) { "Full name is too short." }
        require(cleanHandle.length >= 3) { "Username must be at least 3 characters." }

        db.collection("user_profiles").document(uid).update(
            mapOf(
                "fullName" to cleanName,
                "username" to cleanHandle,
                "bio" to bio.trim().take(300),
                "avatarUrl" to avatarUrl.trim().take(600),
                "coverUrl" to coverUrl.trim().take(600),
                "privateProfile" to privateProfile,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    suspend fun updatePrivateSettings(fields: Map<String, Any>): Result<Unit> =
        runMutation(OperationType.UPDATE, "users/private/info") {
            val uid = requireUid()
            val clean = fields.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("users").document(uid).collection("private").document("info")
                .update(clean).await()
        }

    suspend fun createPost(
        author: UserProfile,
        content: String,
        mediaUrls: List<String>,
        mediaType: String,
        visibility: String,
        pageId: String = "",
        pageName: String = ""
    ): Result<Unit> = runMutation(OperationType.CREATE, "posts") {
        val uid = requireUid()
        val cleanContent = content.trim().take(3000)
        require(cleanContent.isNotEmpty() || mediaUrls.isNotEmpty()) { "Write something or attach media first." }
        val safeMedia = mediaUrls.filter { it.isNotBlank() }.take(6)
        val hashtags = SecurityUtils.extractHashtags(cleanContent)
        val mentions = SecurityUtils.extractMentions(cleanContent)
        val postRef = db.collection("posts").document()

        val payload = mapOf<String, Any?>(
            "authorId" to uid,
            "authorName" to author.fullName.ifBlank { "Barta User" }.take(80),
            "authorUsername" to author.username.ifBlank { "barta_user" }.take(32),
            "authorAvatar" to author.avatarUrl.take(600),
            "authorVerified" to author.verified,
            "pageId" to pageId.take(128).ifBlank { null },
            "pageName" to pageName.take(80).ifBlank { null },
            "content" to cleanContent,
            "mediaUrls" to safeMedia,
            "mediaType" to mediaType,
            "visibility" to visibility,
            "hashtags" to hashtags,
            "mentions" to mentions,
            "likesCount" to 0L,
            "commentsCount" to 0L,
            "sharesCount" to 0L,
            "edited" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }

        val batch = db.batch()
        batch.set(postRef, payload)
        batch.update(
            db.collection("user_profiles").document(uid),
            mapOf("postsCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
        )
        batch.commit().await()
    }

    suspend fun editPost(postId: String, content: String, visibility: String): Result<Unit> =
        runMutation(OperationType.UPDATE, "posts/$postId") {
            requireUid()
            val clean = content.trim().take(3000)
            require(clean.isNotEmpty()) { "Post content cannot be empty." }
            db.collection("posts").document(postId).update(
                mapOf(
                    "content" to clean,
                    "visibility" to visibility,
                    "hashtags" to SecurityUtils.extractHashtags(clean),
                    "mentions" to SecurityUtils.extractMentions(clean),
                    "edited" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }

    suspend fun deletePost(postId: String): Result<Unit> =
        runMutation(OperationType.DELETE, "posts/$postId") {
            val uid = requireUid()
            val batch = db.batch()
            batch.delete(db.collection("posts").document(postId))
            batch.update(
                db.collection("user_profiles").document(uid),
                mapOf("postsCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.commit().await()
        }

    suspend fun toggleLike(post: Post, actor: UserProfile, currentlyLiked: Boolean): Result<Unit> =
        runMutation(OperationType.WRITE, "posts/${post.id}/likes") {
            val uid = requireUid()
            val likeRef = db.collection("posts").document(post.id).collection("likes").document(uid)
            val postRef = db.collection("posts").document(post.id)
            val batch = db.batch()
            if (currentlyLiked) {
                batch.delete(likeRef)
                if (post.likesCount > 0L) {
                    batch.update(postRef, mapOf("likesCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp()))
                }
            } else {
                batch.set(likeRef, mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp()))
                batch.update(postRef, mapOf("likesCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp()))
                if (post.authorId != uid) {
                    enqueueNotification(
                        recipientId = post.authorId,
                        actorId = uid,
                        actorName = actor.fullName,
                        category = "LIKE",
                        title = "New like",
                        body = "${actor.fullName} liked your post.",
                        targetId = post.id
                    )
                }
            }
            batch.commit().await()
        }

    suspend fun incrementShare(postId: String): Result<Unit> =
        runMutation(OperationType.UPDATE, "posts/$postId") {
            requireUid()
            db.collection("posts").document(postId)
                .update(mapOf("sharesCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp()))
                .await()
        }

    suspend fun addComment(post: Post, actor: UserProfile, content: String): Result<Unit> =
        runMutation(OperationType.CREATE, "posts/${post.id}/comments") {
            val uid = requireUid()
            val clean = content.trim().take(1000)
            require(clean.isNotEmpty()) { "Comment cannot be empty." }
            val commentRef = db.collection("posts").document(post.id).collection("comments").document()
            val batch = db.batch()
            batch.set(
                commentRef,
                mapOf(
                    "authorId" to uid,
                    "authorName" to actor.fullName.take(80),
                    "authorUsername" to actor.username.take(32),
                    "authorAvatar" to actor.avatarUrl.take(600),
                    "authorVerified" to actor.verified,
                    "content" to clean,
                    "repliesCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                db.collection("posts").document(post.id),
                mapOf("commentsCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.commit().await()
            if (post.authorId != uid) {
                enqueueNotification(
                    recipientId = post.authorId,
                    actorId = uid,
                    actorName = actor.fullName,
                    category = "COMMENT",
                    title = "New comment",
                    body = "${actor.fullName} commented: ${clean.take(60)}",
                    targetId = post.id
                )
            }
        }

    suspend fun addReply(postId: String, comment: CommentItem, actor: UserProfile, content: String): Result<Unit> =
        runMutation(OperationType.CREATE, "posts/$postId/comments/${comment.id}/replies") {
            val uid = requireUid()
            val clean = content.trim().take(1000)
            require(clean.isNotEmpty()) { "Reply cannot be empty." }
            val replyRef = db.collection("posts").document(postId)
                .collection("comments").document(comment.id)
                .collection("replies").document()
            val batch = db.batch()
            batch.set(
                replyRef,
                mapOf(
                    "authorId" to uid,
                    "authorName" to actor.fullName.take(80),
                    "authorUsername" to actor.username.take(32),
                    "authorAvatar" to actor.avatarUrl.take(600),
                    "authorVerified" to actor.verified,
                    "content" to clean,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                db.collection("posts").document(postId).collection("comments").document(comment.id),
                mapOf("repliesCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.commit().await()
            if (comment.authorId != uid) {
                enqueueNotification(
                    recipientId = comment.authorId,
                    actorId = uid,
                    actorName = actor.fullName,
                    category = "REPLY",
                    title = "New reply",
                    body = "${actor.fullName} replied: ${clean.take(60)}",
                    targetId = postId
                )
            }
        }

    suspend fun toggleFollow(
        actor: UserProfile,
        targetId: String,
        targetType: String,
        currentlyFollowing: Boolean
    ): Result<Unit> = runMutation(OperationType.WRITE, "follows") {
        val uid = requireUid()
        val followDocId = "${SecurityUtils.sanitizeId(uid)}_${SecurityUtils.sanitizeId(targetId)}".take(120)
        val followRef = db.collection("follows").document(followDocId)
        val batch = db.batch()
        if (currentlyFollowing) {
            batch.delete(followRef)
            batch.update(
                db.collection("user_profiles").document(uid),
                mapOf("followingCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp())
            )
            if (targetType == "USER") {
                batch.update(
                    db.collection("user_profiles").document(targetId),
                    mapOf("followersCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp())
                )
            } else {
                batch.update(
                    db.collection("pages").document(targetId),
                    mapOf("followersCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp())
                )
            }
        } else {
            batch.set(
                followRef,
                mapOf(
                    "followerId" to uid,
                    "targetId" to targetId,
                    "targetType" to targetType,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                db.collection("user_profiles").document(uid),
                mapOf("followingCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
            )
            if (targetType == "USER") {
                batch.update(
                    db.collection("user_profiles").document(targetId),
                    mapOf("followersCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
                )
                enqueueNotification(
                    recipientId = targetId,
                    actorId = uid,
                    actorName = actor.fullName,
                    category = "FOLLOW",
                    title = "New follower",
                    body = "${actor.fullName} started following you.",
                    targetId = uid
                )
            } else {
                batch.update(
                    db.collection("pages").document(targetId),
                    mapOf("followersCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
                )
            }
        }
        batch.commit().await()
    }

    suspend fun createPage(
        name: String,
        handle: String,
        description: String,
        category: String,
        privatePage: Boolean
    ): Result<Unit> = runMutation(OperationType.CREATE, "pages") {
        val uid = requireUid()
        val cleanName = name.trim().take(80)
        val cleanHandle = handle.trim().lowercase(Locale.US).replace(Regex("[^a-z0-9_]"), "").take(30)
        require(cleanName.length >= 2) { "Page name must be at least 2 characters." }
        require(cleanHandle.length >= 3) { "Page handle must be at least 3 characters." }

        db.collection("pages").document().set(
            mapOf(
                "ownerId" to uid,
                "name" to cleanName,
                "handle" to cleanHandle,
                "description" to description.trim().take(500),
                "category" to category.trim().ifBlank { "Community" }.take(40),
                "adminUids" to listOf(uid),
                "followersCount" to 0L,
                "postsCount" to 0L,
                "privatePage" to privatePage,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    suspend fun toggleSavePost(postId: String, saved: Boolean): Result<Unit> =
        runMutation(OperationType.WRITE, "users/saved_posts/$postId") {
            val uid = requireUid()
            val ref = db.collection("users").document(uid).collection("saved_posts").document(postId)
            if (saved) ref.delete().await()
            else ref.set(mapOf("postId" to postId, "createdAt" to FieldValue.serverTimestamp())).await()
        }

    suspend fun hidePost(postId: String): Result<Unit> =
        runMutation(OperationType.CREATE, "users/hidden_posts/$postId") {
            val uid = requireUid()
            db.collection("users").document(uid).collection("hidden_posts").document(postId)
                .set(mapOf("postId" to postId, "createdAt" to FieldValue.serverTimestamp())).await()
        }

    suspend fun toggleBlockUser(targetUid: String, blocked: Boolean): Result<Unit> =
        runMutation(OperationType.WRITE, "users/blocked_users/$targetUid") {
            val uid = requireUid()
            val ref = db.collection("users").document(uid).collection("blocked_users").document(targetUid)
            if (blocked) ref.delete().await()
            else ref.set(mapOf("targetUid" to targetUid, "createdAt" to FieldValue.serverTimestamp())).await()
        }

    suspend fun toggleMuteUser(targetUid: String, muted: Boolean): Result<Unit> =
        runMutation(OperationType.WRITE, "users/muted_accounts/$targetUid") {
            val uid = requireUid()
            val ref = db.collection("users").document(uid).collection("muted_accounts").document(targetUid)
            if (muted) ref.delete().await()
            else ref.set(mapOf("targetUid" to targetUid, "createdAt" to FieldValue.serverTimestamp())).await()
        }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> =
        runMutation(OperationType.UPDATE, "users/notifications/$notificationId") {
            val uid = requireUid()
            db.collection("users").document(uid).collection("notifications").document(notificationId)
                .update(mapOf("read" to true)).await()
        }

    suspend fun markAllNotificationsRead(ids: List<String>): Result<Unit> =
        runMutation(OperationType.UPDATE, "users/notifications") {
            val uid = requireUid()
            val batch = db.batch()
            ids.take(200).forEach { id ->
                batch.update(
                    db.collection("users").document(uid).collection("notifications").document(id),
                    mapOf("read" to true)
                )
            }
            batch.commit().await()
        }

    suspend fun submitVerificationRequest(
        profile: UserProfile,
        requestType: String,
        consentAccepted: Boolean,
        livenessFramesCount: Long,
        note: String = ""
    ): Result<Unit> = runMutation(OperationType.CREATE, "verification_requests") {
        val uid = requireUid()
        require(consentAccepted) { "Explicit consent is required before verification." }
        val configured = ExternalProviderConfig.faceVerifyConfigured
        val status = when {
            requestType == "APPEAL" -> "APPEAL_PENDING"
            configured -> "PENDING_REVIEW"
            else -> "PENDING_PROVIDER"
        }
        val payload = mapOf<String, Any?>(
            "userId" to uid,
            "userName" to profile.fullName.take(80),
            "username" to profile.username.take(32),
            "requestType" to requestType,
            "consentAccepted" to true,
            "livenessFramesCount" to livenessFramesCount.coerceIn(0L, 20L),
            "providerConfigured" to configured,
            "status" to status,
            "reviewNote" to note.trim().take(500).ifBlank { null },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
        db.collection("verification_requests").document().set(payload).await()
    }

    suspend fun submitReport(
        targetType: String,
        targetId: String,
        targetOwnerId: String,
        reason: String,
        details: String
    ): Result<Unit> = runMutation(OperationType.CREATE, "reports") {
        val uid = requireUid()
        require(reason.trim().length >= 2) { "Please select or enter a reason." }
        val payload = mapOf<String, Any?>(
            "reporterId" to uid,
            "targetType" to targetType,
            "targetId" to targetId.take(128),
            "targetOwnerId" to targetOwnerId.take(128).ifBlank { null },
            "reason" to reason.trim().take(120),
            "details" to details.trim().take(1000).ifBlank { null },
            "status" to "OPEN",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
        db.collection("reports").document().set(payload).await()
    }

    // --- Platform Admin Actions ---
    suspend fun adminReviewVerification(request: VerificationRequest, approve: Boolean, note: String): Result<Unit> =
        runMutation(OperationType.UPDATE, "verification_requests/${request.id}") {
            val uid = requireUid()
            val email = auth.currentUser?.email.orEmpty()
            val batch = db.batch()
            batch.update(
                db.collection("verification_requests").document(request.id),
                mapOf(
                    "status" to if (approve) "APPROVED" else "REJECTED",
                    "reviewNote" to note.trim().take(500),
                    "reviewedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                db.collection("user_profiles").document(request.userId),
                mapOf(
                    "verified" to approve,
                    "verificationLabel" to if (approve) "Face verified" else "",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                db.collection("platform_audit_logs").document(),
                mapOf(
                    "actorId" to uid,
                    "actorEmail" to email,
                    "action" to if (approve) "APPROVE_VERIFICATION" else "REJECT_VERIFICATION",
                    "targetType" to "USER",
                    "targetId" to request.userId,
                    "summary" to "${if (approve) "Granted" else "Declined"} blue badge for @${request.username}",
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            enqueueNotification(
                recipientId = request.userId,
                actorId = uid,
                actorName = "Barta Verification",
                category = "VERIFICATION",
                title = if (approve) "Blue badge granted" else "Verification update",
                body = if (approve) "Your free Barta blue verification badge is now active." else note.ifBlank { "Your verification could not be approved. You may submit an appeal." },
                targetId = request.id
            )
        }

    suspend fun adminResolveReport(report: SafetyReport, status: String, note: String): Result<Unit> =
        runMutation(OperationType.UPDATE, "reports/${report.id}") {
            val uid = requireUid()
            val email = auth.currentUser?.email.orEmpty()
            val batch = db.batch()
            batch.update(
                db.collection("reports").document(report.id),
                mapOf(
                    "status" to status,
                    "resolutionNote" to note.trim().take(500),
                    "resolvedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                db.collection("platform_audit_logs").document(),
                mapOf(
                    "actorId" to uid,
                    "actorEmail" to email,
                    "action" to "RESOLVE_REPORT",
                    "targetType" to report.targetType,
                    "targetId" to report.targetId,
                    "summary" to "Marked report $status: ${report.reason}",
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
        }

    suspend fun adminSetUserSuspended(targetUid: String, suspended: Boolean): Result<Unit> =
        runMutation(OperationType.UPDATE, "user_profiles/$targetUid") {
            val uid = requireUid()
            val email = auth.currentUser?.email.orEmpty()
            val batch = db.batch()
            batch.update(
                db.collection("user_profiles").document(targetUid),
                mapOf("suspended" to suspended, "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.set(
                db.collection("platform_audit_logs").document(),
                mapOf(
                    "actorId" to uid,
                    "actorEmail" to email,
                    "action" to if (suspended) "SUSPEND_USER" else "RESTORE_USER",
                    "targetType" to "USER",
                    "targetId" to targetUid,
                    "summary" to "${if (suspended) "Suspended" else "Restored"} account $targetUid",
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
        }

    suspend fun enqueueNotification(
        recipientId: String,
        actorId: String,
        actorName: String,
        category: String,
        title: String,
        body: String,
        targetId: String
    ) {
        if (recipientId.isBlank() || recipientId == actorId) return
        try {
            db.collection("users").document(recipientId).collection("notifications").document().set(
                mapOf(
                    "recipientId" to recipientId,
                    "actorId" to actorId,
                    "actorName" to actorName.ifBlank { "Barta" }.take(80),
                    "category" to category,
                    "title" to title.take(100),
                    "body" to body.take(300),
                    "targetId" to targetId.take(128),
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } catch (_: Exception) {
            // Non-fatal side-effect
        }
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
