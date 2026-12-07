package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.ActivityLog
import com.example.data.model.AgentRun
import com.example.data.model.AgentType
import com.example.data.model.AutomationRule
import com.example.data.model.BackgroundJob
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.CustomPrompt
import com.example.data.model.MemoryItem
import com.example.data.model.PluginConnection
import com.example.data.model.TaskItem
import com.example.data.local.LocalGuestSnapshot
import com.example.data.model.UserProfile
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

data class PagedResult<T>(
    val items: List<T>,
    val lastSnapshot: DocumentSnapshot?,
    val hasMore: Boolean,
)

data class PluginCatalogDescriptor(
    val key: String,
    val name: String,
    val category: String,
    val permissionsSummary: String,
    val authMode: String,
    val description: String,
)

class RaphaelRepository(private val dbProvider: () -> FirebaseFirestore) {

    constructor(db: FirebaseFirestore) : this({ db })

    constructor(context: Context) : this({
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    })

    private val db: FirebaseFirestore get() = dbProvider()
    private val auth get() = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    // --- Profile ---

    suspend fun ensureUserProfile(
        uid: String,
        displayName: String,
        email: String,
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "Signed-in user mismatch" }
            val ref = userDoc(uid)
            val snap = ref.get().await()
            val safeName = displayName.ifBlank { "RAPHAEL Operator" }.take(80)
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to email.take(120),
                    "preferredLanguage" to "English",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.set(payload).await()
            } else {
                ref.update(
                    mapOf(
                        "displayName" to safeName,
                        "email" to email.take(120),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid) { "Signed-in user mismatch" }
        emitAll(
            userDoc(uid).snapshots().map { snapshot ->
                snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        )
    }

    // --- Conversations & Messages ---

    fun observeConversations(uid: String, limit: Int = 26): Flow<List<Conversation>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid) { "Signed-in user mismatch" }
        emitAll(
            userDoc(uid).collection("conversations")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(limit.toLong())
                .snapshots()
                .map { it.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        )
    }

    suspend fun loadConversationsPage(
        uid: String,
        pageSize: Int = 26,
        cursor: DocumentSnapshot? = null,
    ): Result<PagedResult<Conversation>> {
        val path = "users/$uid/conversations"
        return try {
            requireUserId()
            var query: Query = userDoc(uid).collection("conversations")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(pageSize.toLong())
            if (cursor != null) {
                query = query.startAfter(cursor)
            }
            val snap = query.get().await()
            val items = snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(
                PagedResult(
                    items = items,
                    lastSnapshot = snap.documents.lastOrNull(),
                    hasMore = snap.documents.size >= pageSize,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun createConversation(
        uid: String,
        title: String,
        providerUsed: String,
    ): Result<String> {
        val id = "conv_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "users/$uid/conversations/$id"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "Signed-in user mismatch" }
            val payload = mapOf(
                "userId" to uid,
                "title" to title.ifBlank { "New Conversation" }.take(120),
                "lastMessagePreview" to "",
                "providerUsed" to providerUsed.ifBlank { "Gemini" }.take(40),
                "archived" to false,
                "messageCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            userDoc(uid).collection("conversations").document(id).set(payload).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateConversation(
        uid: String,
        conversationId: String,
        title: String? = null,
        archived: Boolean? = null,
        lastMessagePreview: String? = null,
        providerUsed: String? = null,
        messageCountDelta: Long? = null,
    ): Result<Unit> {
        val path = "users/$uid/conversations/$conversationId"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "Signed-in user mismatch" }
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            title?.let { updates["title"] = it.ifBlank { "Conversation" }.take(120) }
            archived?.let { updates["archived"] = it }
            lastMessagePreview?.let { updates["lastMessagePreview"] = it.take(300) }
            providerUsed?.let { updates["providerUsed"] = it.take(40) }
            messageCountDelta?.let { updates["messageCount"] = FieldValue.increment(it) }
            userDoc(uid).collection("conversations").document(conversationId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteConversation(uid: String, conversationId: String): Result<Unit> {
        val path = "users/$uid/conversations/$conversationId"
        return try {
            requireUserId()
            val msgs = userDoc(uid).collection("conversations").document(conversationId)
                .collection("messages").get().await()
            val batch = db.batch()
            msgs.documents.forEach { batch.delete(it.reference) }
            batch.delete(userDoc(uid).collection("conversations").document(conversationId))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeMessages(uid: String, conversationId: String): Flow<List<ChatMessage>> = flow {
        requireUserId()
        emitAll(
            userDoc(uid).collection("conversations").document(conversationId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { it.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        )
    }

    suspend fun addMessage(
        uid: String,
        conversationId: String,
        role: String,
        content: String,
        providerName: String,
        modelName: String,
        attachmentLabel: String? = null,
        attachmentType: String? = null,
        failed: Boolean = false,
        errorMessage: String? = null,
    ): Result<String> {
        val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "users/$uid/conversations/$conversationId/messages/$msgId"
        return try {
            requireUserId()
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "conversationId" to conversationId,
                "role" to role,
                "content" to content.ifBlank { " " }.take(32000),
                "attachmentLabel" to attachmentLabel?.take(200),
                "attachmentType" to attachmentType,
                "providerName" to providerName.ifBlank { "Gemini" }.take(40),
                "modelName" to modelName.ifBlank { "gemini-4-hydrogen" }.take(80),
                "failed" to failed,
                "errorMessage" to errorMessage?.take(500),
                "createdAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null } as Map<String, Any>

            userDoc(uid).collection("conversations").document(conversationId)
                .collection("messages").document(msgId)
                .set(payload)
                .await()

            updateConversation(
                uid = uid,
                conversationId = conversationId,
                lastMessagePreview = content.take(140),
                providerUsed = providerName,
                messageCountDelta = 1L,
            )
            Result.success(msgId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMessageStatus(
        uid: String,
        conversationId: String,
        messageId: String,
        content: String,
        providerName: String,
        modelName: String,
        failed: Boolean,
        errorMessage: String? = null,
    ): Result<Unit> {
        val path = "users/$uid/conversations/$conversationId/messages/$messageId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "content" to content.ifBlank { " " }.take(32000),
                "providerName" to providerName.take(40),
                "modelName" to modelName.take(80),
                "failed" to failed,
            )
            if (!errorMessage.isNullOrBlank()) {
                updates["errorMessage"] = errorMessage.take(500)
            }
            userDoc(uid).collection("conversations").document(conversationId)
                .collection("messages").document(messageId)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Tasks ---

    fun observeTasks(uid: String, limit: Int = 26): Flow<List<TaskItem>> = flow {
        requireUserId()
        emitAll(
            userDoc(uid).collection("tasks")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limit.toLong())
                .snapshots()
                .map { it.toObjects(TaskItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        )
    }

    suspend fun loadTasksPage(
        uid: String,
        pageSize: Int = 26,
        cursor: DocumentSnapshot? = null,
    ): Result<PagedResult<TaskItem>> {
        val path = "users/$uid/tasks"
        return try {
            requireUserId()
            var query: Query = userDoc(uid).collection("tasks")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(pageSize.toLong())
            if (cursor != null) query = query.startAfter(cursor)
            val snap = query.get().await()
            val items = snap.toObjects(TaskItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(PagedResult(items, snap.documents.lastOrNull(), snap.documents.size >= pageSize))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun createTask(
        uid: String,
        title: String,
        notes: String,
        priority: String,
        dueAtMillis: Long,
        reminderEnabled: Boolean,
    ): Result<String> {
        val id = "task_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "users/$uid/tasks/$id"
        return try {
            requireUserId()
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().ifBlank { "Untitled Task" }.take(160),
                "notes" to notes.trim().take(1000),
                "priority" to priority.uppercase().takeIf { it in setOf("LOW", "MEDIUM", "HIGH", "CRITICAL") }.orEmpty().ifBlank { "MEDIUM" },
                "dueAtMillis" to dueAtMillis.coerceAtLeast(0L),
                "reminderEnabled" to reminderEnabled,
                "completed" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            userDoc(uid).collection("tasks").document(id).set(payload).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTask(
        uid: String,
        taskId: String,
        title: String,
        notes: String,
        priority: String,
        dueAtMillis: Long,
        reminderEnabled: Boolean,
        completed: Boolean,
    ): Result<Unit> {
        val path = "users/$uid/tasks/$taskId"
        return try {
            requireUserId()
            userDoc(uid).collection("tasks").document(taskId).update(
                mapOf(
                    "title" to title.trim().ifBlank { "Untitled Task" }.take(160),
                    "notes" to notes.trim().take(1000),
                    "priority" to priority,
                    "dueAtMillis" to dueAtMillis.coerceAtLeast(0L),
                    "reminderEnabled" to reminderEnabled,
                    "completed" to completed,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(uid: String, taskId: String): Result<Unit> {
        val path = "users/$uid/tasks/$taskId"
        return try {
            requireUserId()
            userDoc(uid).collection("tasks").document(taskId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Automations ---

    fun observeAutomations(uid: String, limit: Int = 26): Flow<List<AutomationRule>> = flow {
        requireUserId()
        emitAll(
            userDoc(uid).collection("automations")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limit.toLong())
                .snapshots()
                .map { it.toObjects(AutomationRule::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        )
    }

    suspend fun createAutomation(
        uid: String,
        name: String,
        triggerType: String,
        triggerValue: String,
        actionType: String,
        actionPayload: String,
        requiresConfirmation: Boolean,
    ): Result<String> {
        val id = "auto_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "users/$uid/automations/$id"
        return try {
            requireUserId()
            val payload = mapOf(
                "userId" to uid,
                "name" to name.trim().ifBlank { "Automation Rule" }.take(120),
                "triggerType" to triggerType,
                "triggerValue" to triggerValue.trim().ifBlank { "Manual" }.take(200),
                "actionType" to actionType,
                "actionPayload" to actionPayload.trim().take(500),
                "enabled" to true,
                "requiresConfirmation" to requiresConfirmation,
                "lastRunStatus" to "IDLE",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            userDoc(uid).collection("automations").document(id).set(payload).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAutomation(
        uid: String,
        automationId: String,
        enabled: Boolean? = null,
        lastRunStatus: String? = null,
    ): Result<Unit> {
        val path = "users/$uid/automations/$automationId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            enabled?.let { updates["enabled"] = it }
            lastRunStatus?.let { updates["lastRunStatus"] = it }
            userDoc(uid).collection("automations").document(automationId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAutomation(uid: String, automationId: String): Result<Unit> {
        val path = "users/$uid/automations/$automationId"
        return try {
            requireUserId()
            userDoc(uid).collection("automations").document(automationId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Memories ---

    fun observeMemories(uid: String, limit: Int = 26): Flow<List<MemoryItem>> = flow {
        requireUserId()
        emitAll(
            userDoc(uid).collection("memories")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(limit.toLong())
                .snapshots()
                .map { it.toObjects(MemoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        )
    }

    suspend fun loadMemoriesPage(
        uid: String,
        pageSize: Int = 26,
        cursor: DocumentSnapshot? = null,
    ): Result<PagedResult<MemoryItem>> {
        val path = "users/$uid/memories"
        return try {
            requireUserId()
            var query: Query = userDoc(uid).collection("memories")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(pageSize.toLong())
            if (cursor != null) query = query.startAfter(cursor)
            val snap = query.get().await()
            val items = snap.toObjects(MemoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(PagedResult(items, snap.documents.lastOrNull(), snap.documents.size >= pageSize))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun createMemory(
        uid: String,
        category: String,
        content: String,
        source: String = "User",
        pinned: Boolean = false,
    ): Result<String> {
        val id = "mem_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "users/$uid/memories/$id"
        return try {
            requireUserId()
            val payload = mapOf(
                "userId" to uid,
                "category" to category,
                "content" to content.trim().ifBlank { "Memory" }.take(1000),
                "source" to source.take(80),
                "pinned" to pinned,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            userDoc(uid).collection("memories").document(id).set(payload).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMemory(
        uid: String,
        memoryId: String,
        category: String,
        content: String,
        pinned: Boolean,
    ): Result<Unit> {
        val path = "users/$uid/memories/$memoryId"
        return try {
            requireUserId()
            userDoc(uid).collection("memories").document(memoryId).update(
                mapOf(
                    "category" to category,
                    "content" to content.trim().ifBlank { "Memory" }.take(1000),
                    "pinned" to pinned,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMemory(uid: String, memoryId: String): Result<Unit> {
        val path = "users/$uid/memories/$memoryId"
        return try {
            requireUserId()
            userDoc(uid).collection("memories").document(memoryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun clearAllMemories(uid: String): Result<Unit> {
        val path = "users/$uid/memories"
        return try {
            requireUserId()
            val snap = userDoc(uid).collection("memories").get().await()
            val batch = db.batch()
            snap.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Custom Prompts ---

    fun observeCustomPrompts(uid: String, limit: Int = 26): Flow<List<CustomPrompt>> = flow {
        requireUserId()
        emitAll(
            userDoc(uid).collection("custom_prompts")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(limit.toLong())
                .snapshots()
                .map { it.toObjects(CustomPrompt::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        )
    }

    suspend fun createCustomPrompt(
        uid: String,
        title: String,
        promptText: String,
        category: String,
        active: Boolean = true,
    ): Result<String> {
        val id = "prompt_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "users/$uid/custom_prompts/$id"
        return try {
            requireUserId()
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().ifBlank { "Custom Directive" }.take(100),
                "promptText" to promptText.trim().ifBlank { "Be concise." }.take(4000),
                "category" to category.ifBlank { "General" }.take(40),
                "active" to active,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            userDoc(uid).collection("custom_prompts").document(id).set(payload).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCustomPrompt(
        uid: String,
        promptId: String,
        title: String,
        promptText: String,
        category: String,
        active: Boolean,
    ): Result<Unit> {
        val path = "users/$uid/custom_prompts/$promptId"
        return try {
            requireUserId()
            userDoc(uid).collection("custom_prompts").document(promptId).update(
                mapOf(
                    "title" to title.trim().ifBlank { "Custom Directive" }.take(100),
                    "promptText" to promptText.trim().ifBlank { "Be concise." }.take(4000),
                    "category" to category.ifBlank { "General" }.take(40),
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomPrompt(uid: String, promptId: String): Result<Unit> {
        val path = "users/$uid/custom_prompts/$promptId"
        return try {
            requireUserId()
            userDoc(uid).collection("custom_prompts").document(promptId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Activity Logs ---

    fun observeActivityLogs(uid: String, limit: Int = 26): Flow<List<ActivityLog>> = flow {
        requireUserId()
        emitAll(
            userDoc(uid).collection("activity_logs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limit.toLong())
                .snapshots()
                .map { it.toObjects(ActivityLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        )
    }

    suspend fun loadActivityLogsPage(
        uid: String,
        pageSize: Int = 26,
        cursor: DocumentSnapshot? = null,
    ): Result<PagedResult<ActivityLog>> {
        val path = "users/$uid/activity_logs"
        return try {
            requireUserId()
            var query: Query = userDoc(uid).collection("activity_logs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(pageSize.toLong())
            if (cursor != null) query = query.startAfter(cursor)
            val snap = query.get().await()
            val items = snap.toObjects(ActivityLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(PagedResult(items, snap.documents.lastOrNull(), snap.documents.size >= pageSize))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun logActivity(
        uid: String,
        category: String,
        title: String,
        detail: String,
        status: String = "SUCCESS",
    ): Result<Unit> {
        val id = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "users/$uid/activity_logs/$id"
        return try {
            requireUserId()
            val payload = mapOf(
                "userId" to uid,
                "category" to category,
                "title" to title.ifBlank { "Activity" }.take(160),
                "detail" to detail.take(1000),
                "status" to status,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            userDoc(uid).collection("activity_logs").document(id).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Background Jobs ---

    fun observeBackgroundJobs(uid: String, limit: Int = 26): Flow<List<BackgroundJob>> = flow {
        requireUserId()
        emitAll(
            userDoc(uid).collection("background_jobs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limit.toLong())
                .snapshots()
                .map { it.toObjects(BackgroundJob::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        )
    }

    suspend fun createBackgroundJob(
        uid: String,
        title: String,
        jobType: String,
    ): Result<String> {
        val id = "job_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "users/$uid/background_jobs/$id"
        return try {
            requireUserId()
            val payload = mapOf(
                "userId" to uid,
                "title" to title.ifBlank { "Job" }.take(160),
                "jobType" to jobType.ifBlank { "SYNC" }.take(60),
                "status" to "QUEUED",
                "progress" to 0L,
                "resultSummary" to "Queued for execution",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            userDoc(uid).collection("background_jobs").document(id).set(payload).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateBackgroundJob(
        uid: String,
        jobId: String,
        status: String,
        progress: Long,
        resultSummary: String,
        errorMessage: String? = null,
    ): Result<Unit> {
        val path = "users/$uid/background_jobs/$jobId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "status" to status,
                "progress" to progress.coerceIn(0L, 100L),
                "resultSummary" to resultSummary.take(1000),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (!errorMessage.isNullOrBlank()) {
                updates["errorMessage"] = errorMessage.take(500)
            }
            userDoc(uid).collection("background_jobs").document(jobId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Agent Runs ---

    fun observeAgentRuns(uid: String, limit: Int = 26): Flow<List<AgentRun>> = flow {
        requireUserId()
        emitAll(
            userDoc(uid).collection("agent_runs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limit.toLong())
                .snapshots()
                .map { it.toObjects(AgentRun::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        )
    }

    suspend fun createAgentRun(
        uid: String,
        agentType: AgentType,
        taskInput: String,
    ): Result<String> {
        val id = "run_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "users/$uid/agent_runs/$id"
        return try {
            requireUserId()
            val payload = mapOf(
                "userId" to uid,
                "agentType" to agentType.name,
                "taskInput" to taskInput.trim().ifBlank { "Task" }.take(2000),
                "status" to "RUNNING",
                "output" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            userDoc(uid).collection("agent_runs").document(id).set(payload).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAgentRun(
        uid: String,
        runId: String,
        status: String,
        output: String,
        errorMessage: String? = null,
    ): Result<Unit> {
        val path = "users/$uid/agent_runs/$runId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "status" to status,
                "output" to output.take(16000),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (!errorMessage.isNullOrBlank()) {
                updates["errorMessage"] = errorMessage.take(500)
            }
            userDoc(uid).collection("agent_runs").document(runId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Plugins & Connectors ---

    fun observePlugins(uid: String): Flow<List<PluginConnection>> = flow {
        requireUserId()
        emitAll(
            userDoc(uid).collection("plugins")
                .orderBy("name", Query.Direction.ASCENDING)
                .snapshots()
                .map { it.toObjects(PluginConnection::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        )
    }

    suspend fun seedPluginCatalogIfEmpty(uid: String): Result<Unit> {
        val path = "users/$uid/plugins"
        return try {
            requireUserId()
            val existingSnap = userDoc(uid).collection("plugins").limit(1).get().await()
            if (!existingSnap.isEmpty) return Result.success(Unit)

            val batch = db.batch()
            DEFAULT_PLUGINS.forEach { plugin ->
                val ref = userDoc(uid).collection("plugins").document(plugin.key)
                batch.set(
                    ref,
                    mapOf(
                        "userId" to uid,
                        "pluginKey" to plugin.key,
                        "name" to plugin.name,
                        "category" to plugin.category,
                        "connected" to false,
                        "statusMessage" to "Not connected — configure & test to connect",
                        "permissionsSummary" to plugin.permissionsSummary,
                        "lastTestedAtMillis" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePluginConnection(
        uid: String,
        pluginKey: String,
        connected: Boolean,
        statusMessage: String,
    ): Result<Unit> {
        val path = "users/$uid/plugins/$pluginKey"
        return try {
            requireUserId()
            userDoc(uid).collection("plugins").document(pluginKey).update(
                mapOf(
                    "connected" to connected,
                    "statusMessage" to statusMessage.take(200),
                    "lastTestedAtMillis" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Guest-to-Google Upgrade Migration & Account Deletion ---

    data class GuestMigrationSummary(
        val migratedConversations: Int,
        val migratedTasks: Int,
        val migratedMemories: Int,
        val migratedAutomations: Int,
        val migratedPrompts: Int,
        val failedItems: Int,
    )

    suspend fun migrateGuestSnapshotToFirestore(
        uid: String,
        snapshot: LocalGuestSnapshot,
        displayName: String,
        email: String,
    ): Result<GuestMigrationSummary> {
        val path = "users/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "Signed-in user mismatch" }
            ensureUserProfile(uid, displayName, email).getOrThrow()

            var convCount = 0
            var taskCount = 0
            var memCount = 0
            var autoCount = 0
            var promptCount = 0
            var failedCount = 0

            // Migrate conversations and their messages while avoiding duplicates by deterministic prefix
            for (conv in snapshot.conversations) {
                try {
                    val existingSnap = userDoc(uid).collection("conversations").document(conv.id).get().await()
                    if (!existingSnap.exists()) {
                        val msgs = snapshot.messagesByConversation[conv.id].orEmpty()
                        userDoc(uid).collection("conversations").document(conv.id).set(
                            mapOf(
                                "userId" to uid,
                                "title" to conv.title.ifBlank { "Guest Conversation" }.take(120),
                                "lastMessagePreview" to conv.lastMessagePreview.take(300),
                                "providerUsed" to conv.providerUsed.ifBlank { "Gemini" }.take(40),
                                "archived" to conv.archived,
                                "messageCount" to msgs.size.toLong(),
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                        for (msg in msgs) {
                            val payload = mutableMapOf<String, Any?>(
                                "userId" to uid,
                                "conversationId" to conv.id,
                                "role" to msg.role,
                                "content" to msg.content.ifBlank { " " }.take(32000),
                                "attachmentLabel" to msg.attachmentLabel?.take(200),
                                "attachmentType" to msg.attachmentType,
                                "providerName" to msg.providerName.ifBlank { "Gemini" }.take(40),
                                "modelName" to msg.modelName.ifBlank { "gemini-4-hydrogen" }.take(80),
                                "failed" to msg.failed,
                                "errorMessage" to msg.errorMessage?.take(500),
                                "createdAt" to FieldValue.serverTimestamp(),
                            ).filterValues { it != null } as Map<String, Any>
                            userDoc(uid).collection("conversations").document(conv.id)
                                .collection("messages").document(msg.id).set(payload).await()
                        }
                        convCount++
                    }
                } catch (_: Exception) {
                    failedCount++
                }
            }

            for (task in snapshot.tasks) {
                try {
                    val ref = userDoc(uid).collection("tasks").document(task.id)
                    if (!ref.get().await().exists()) {
                        ref.set(
                            mapOf(
                                "userId" to uid,
                                "title" to task.title.ifBlank { "Task" }.take(160),
                                "notes" to task.notes.take(1000),
                                "priority" to task.priority,
                                "dueAtMillis" to task.dueAtMillis.coerceAtLeast(0L),
                                "reminderEnabled" to task.reminderEnabled,
                                "completed" to task.completed,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                        taskCount++
                    }
                } catch (_: Exception) {
                    failedCount++
                }
            }

            for (mem in snapshot.memories) {
                try {
                    val ref = userDoc(uid).collection("memories").document(mem.id)
                    if (!ref.get().await().exists()) {
                        ref.set(
                            mapOf(
                                "userId" to uid,
                                "category" to mem.category,
                                "content" to mem.content.take(1000),
                                "source" to mem.source.ifBlank { "Guest Upgrade" }.take(80),
                                "pinned" to mem.pinned,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                        memCount++
                    }
                } catch (_: Exception) {
                    failedCount++
                }
            }

            for (rule in snapshot.automations) {
                try {
                    val ref = userDoc(uid).collection("automations").document(rule.id)
                    if (!ref.get().await().exists()) {
                        ref.set(
                            mapOf(
                                "userId" to uid,
                                "name" to rule.name.take(120),
                                "triggerType" to rule.triggerType,
                                "triggerValue" to rule.triggerValue.take(200),
                                "actionType" to rule.actionType,
                                "actionPayload" to rule.actionPayload.take(500),
                                "enabled" to rule.enabled,
                                "requiresConfirmation" to rule.requiresConfirmation,
                                "lastRunStatus" to rule.lastRunStatus,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                        autoCount++
                    }
                } catch (_: Exception) {
                    failedCount++
                }
            }

            for (prompt in snapshot.customPrompts) {
                try {
                    val ref = userDoc(uid).collection("custom_prompts").document(prompt.id)
                    if (!ref.get().await().exists()) {
                        ref.set(
                            mapOf(
                                "userId" to uid,
                                "title" to prompt.title.take(100),
                                "promptText" to prompt.promptText.take(4000),
                                "category" to prompt.category.take(40),
                                "active" to prompt.active,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                        promptCount++
                    }
                } catch (_: Exception) {
                    failedCount++
                }
            }

            Result.success(
                GuestMigrationSummary(
                    migratedConversations = convCount,
                    migratedTasks = taskCount,
                    migratedMemories = memCount,
                    migratedAutomations = autoCount,
                    migratedPrompts = promptCount,
                    failedItems = failedCount,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserData(uid: String): Result<Unit> {
        val path = "users/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "Signed-in user mismatch" }

            val convs = userDoc(uid).collection("conversations").get().await()
            for (conv in convs.documents) {
                val msgs = conv.reference.collection("messages").get().await()
                if (!msgs.isEmpty) {
                    val msgBatch = db.batch()
                    msgs.documents.forEach { msgBatch.delete(it.reference) }
                    msgBatch.commit().await()
                }
                conv.reference.delete().await()
            }

            val subCollections = listOf(
                "tasks", "automations", "memories", "custom_prompts",
                "activity_logs", "background_jobs", "agent_runs", "plugins"
            )
            for (col in subCollections) {
                val snap = userDoc(uid).collection(col).get().await()
                if (!snap.isEmpty) {
                    val batch = db.batch()
                    snap.documents.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
            userDoc(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    companion object {
        val DEFAULT_PLUGINS = listOf(
            PluginCatalogDescriptor(
                key = "github",
                name = "GitHub",
                category = "Developer",
                permissionsSummary = "Read repositories, issues, and user profile via GitHub REST API",
                authMode = "Personal Access Token / Public API",
                description = "Query GitHub repositories, inspect code metadata, and test live API access.",
            ),
            PluginCatalogDescriptor(
                key = "web_search",
                name = "Web Search",
                category = "Research",
                permissionsSummary = "HTTPS outbound query to instant answer & reference endpoints",
                authMode = "Public HTTPS Endpoint",
                description = "Fetch real-time public topic summaries and reference links for the Research Agent.",
            ),
            PluginCatalogDescriptor(
                key = "google_drive",
                name = "Google Drive",
                category = "Storage",
                permissionsSummary = "Drive OAuth scope (drive.readonly) — requires Cloud OAuth Client",
                authMode = "OAuth 2.0",
                description = "Browse and attach Drive documents when OAuth client credentials are linked.",
            ),
            PluginCatalogDescriptor(
                key = "dropbox",
                name = "Dropbox",
                category = "Storage",
                permissionsSummary = "Files metadata & content read via Dropbox Bearer token",
                authMode = "OAuth / Access Token",
                description = "Inspect and retrieve files from Dropbox via verified Bearer token.",
            ),
            PluginCatalogDescriptor(
                key = "gmail",
                name = "Gmail",
                category = "Communication",
                permissionsSummary = "Gmail OAuth scope (gmail.readonly) — requires Workspace OAuth",
                authMode = "OAuth 2.0",
                description = "Summarize unread threads and draft replies once Google Workspace OAuth is linked.",
            ),
            PluginCatalogDescriptor(
                key = "google_calendar",
                name = "Google Calendar",
                category = "Productivity",
                permissionsSummary = "Android Calendar intent & optional Calendar OAuth",
                authMode = "Android Intent / OAuth 2.0",
                description = "Create events directly via Android Calendar app or sync schedule via OAuth.",
            ),
            PluginCatalogDescriptor(
                key = "slack",
                name = "Slack",
                category = "Communication",
                permissionsSummary = "Slack Bot/User token (auth.test verification)",
                authMode = "Bearer Token",
                description = "Verify workspace connection and post summaries via Slack Web API.",
            ),
            PluginCatalogDescriptor(
                key = "notion",
                name = "Notion",
                category = "Knowledge",
                permissionsSummary = "Notion Integration Token (v1/users/me verification)",
                authMode = "Internal Integration Secret",
                description = "Search Notion pages and append notes using a verified integration secret.",
            ),
            PluginCatalogDescriptor(
                key = "discord",
                name = "Discord",
                category = "Communication",
                permissionsSummary = "Discord Webhook URL validation",
                authMode = "Webhook URL",
                description = "Send structured briefings or alerts to a verified Discord webhook.",
            ),
            PluginCatalogDescriptor(
                key = "telegram",
                name = "Telegram",
                category = "Communication",
                permissionsSummary = "Telegram Bot Token (getMe verification)",
                authMode = "Bot Token",
                description = "Validate Telegram Bot API connectivity via getMe endpoint.",
            ),
            PluginCatalogDescriptor(
                key = "database_connector",
                name = "Database Connector",
                category = "Data",
                permissionsSummary = "HTTPS REST/PostgREST endpoint with Bearer header",
                authMode = "Endpoint URL + Token",
                description = "Test and query external REST database endpoints securely.",
            ),
        )
    }
}
