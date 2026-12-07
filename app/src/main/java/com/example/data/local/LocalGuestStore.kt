package com.example.data.local

import android.content.Context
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
import com.example.data.repository.RaphaelRepository
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Date
import java.util.UUID

data class LocalGuestSnapshot(
    val conversations: List<Conversation> = emptyList(),
    val messagesByConversation: Map<String, List<ChatMessage>> = emptyMap(),
    val tasks: List<TaskItem> = emptyList(),
    val automations: List<AutomationRule> = emptyList(),
    val memories: List<MemoryItem> = emptyList(),
    val customPrompts: List<CustomPrompt> = emptyList(),
    val activityLogs: List<ActivityLog> = emptyList(),
    val backgroundJobs: List<BackgroundJob> = emptyList(),
    val agentRuns: List<AgentRun> = emptyList(),
    val plugins: List<PluginConnection> = emptyList(),
)

/**
 * Persistent device-local storage for Guest Mode sessions.
 * Preserves guest history, tasks, memories, prompts, and logs across app restarts
 * and exports a snapshot for conflict-free Guest-to-Google upgrade migration.
 */
class LocalGuestStore(context: Context) {

    private val storeFile = File(context.applicationContext.filesDir, "raphael_guest_store.json")
    private val mutex = Mutex()
    private val state = MutableStateFlow(loadFromDiskSync())

    fun observeConversations(): Flow<List<Conversation>> = state.map { it.conversations }
    fun observeMessages(conversationId: String): Flow<List<ChatMessage>> =
        state.map { it.messagesByConversation[conversationId].orEmpty() }
    fun observeTasks(): Flow<List<TaskItem>> = state.map { it.tasks }
    fun observeAutomations(): Flow<List<AutomationRule>> = state.map { it.automations }
    fun observeMemories(): Flow<List<MemoryItem>> = state.map { it.memories }
    fun observeCustomPrompts(): Flow<List<CustomPrompt>> = state.map { it.customPrompts }
    fun observeActivityLogs(): Flow<List<ActivityLog>> = state.map { it.activityLogs }
    fun observeBackgroundJobs(): Flow<List<BackgroundJob>> = state.map { it.backgroundJobs }
    fun observeAgentRuns(): Flow<List<AgentRun>> = state.map { it.agentRuns }
    fun observePlugins(): Flow<List<PluginConnection>> = state.map { snap ->
        if (snap.plugins.isNotEmpty()) snap.plugins else defaultPlugins("guest")
    }

    fun getSnapshot(): LocalGuestSnapshot = state.value

    fun hasPendingUpgradeData(): Boolean {
        val snap = state.value
        return snap.conversations.isNotEmpty() ||
            snap.tasks.isNotEmpty() ||
            snap.memories.isNotEmpty() ||
            snap.automations.isNotEmpty() ||
            snap.customPrompts.isNotEmpty()
    }

    suspend fun createConversation(uid: String, title: String, providerUsed: String): String {
        val id = "gconv_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val now = Timestamp(Date())
        updateState { snap ->
            val conv = Conversation(
                id = id,
                userId = uid,
                title = title.ifBlank { "New Conversation" }.take(120),
                lastMessagePreview = "",
                providerUsed = providerUsed.ifBlank { "Gemini" }.take(40),
                archived = false,
                messageCount = 0L,
                createdAt = now,
                updatedAt = now,
            )
            snap.copy(conversations = listOf(conv) + snap.conversations)
        }
        return id
    }

    suspend fun updateConversation(
        conversationId: String,
        title: String? = null,
        archived: Boolean? = null,
    ) {
        val now = Timestamp(Date())
        updateState { snap ->
            snap.copy(
                conversations = snap.conversations.map { conv ->
                    if (conv.id == conversationId) {
                        conv.copy(
                            title = title ?: conv.title,
                            archived = archived ?: conv.archived,
                            updatedAt = now,
                        )
                    } else conv
                }
            )
        }
    }

    suspend fun deleteConversation(conversationId: String) {
        updateState { snap ->
            snap.copy(
                conversations = snap.conversations.filterNot { it.id == conversationId },
                messagesByConversation = snap.messagesByConversation - conversationId,
            )
        }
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
    ): String {
        val msgId = "gmsg_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val now = Timestamp(Date())
        updateState { snap ->
            val existing = snap.messagesByConversation[conversationId].orEmpty()
            val msg = ChatMessage(
                id = msgId,
                userId = uid,
                conversationId = conversationId,
                role = role,
                content = content,
                attachmentLabel = attachmentLabel,
                attachmentType = attachmentType,
                providerName = providerName,
                modelName = modelName,
                failed = failed,
                errorMessage = errorMessage,
                createdAt = now,
            )
            val updatedMsgs = existing + msg
            val updatedConvs = snap.conversations.map { c ->
                if (c.id == conversationId) {
                    c.copy(
                        lastMessagePreview = content.take(140),
                        providerUsed = providerName,
                        messageCount = updatedMsgs.size.toLong(),
                        updatedAt = now,
                    )
                } else c
            }
            snap.copy(
                conversations = updatedConvs,
                messagesByConversation = snap.messagesByConversation + (conversationId to updatedMsgs),
            )
        }
        return msgId
    }

    suspend fun createTask(
        uid: String,
        title: String,
        notes: String,
        priority: String,
        dueAtMillis: Long,
        reminderEnabled: Boolean,
    ): String {
        val id = "gtask_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val now = Timestamp(Date())
        updateState { snap ->
            val item = TaskItem(
                id = id,
                userId = uid,
                title = title.trim().ifBlank { "Untitled Task" }.take(160),
                notes = notes.trim().take(1000),
                priority = priority,
                dueAtMillis = dueAtMillis.coerceAtLeast(0L),
                reminderEnabled = reminderEnabled,
                completed = false,
                createdAt = now,
                updatedAt = now,
            )
            snap.copy(tasks = listOf(item) + snap.tasks)
        }
        return id
    }

    suspend fun updateTask(
        taskId: String,
        title: String,
        notes: String,
        priority: String,
        dueAtMillis: Long,
        reminderEnabled: Boolean,
        completed: Boolean,
    ) {
        val now = Timestamp(Date())
        updateState { snap ->
            snap.copy(
                tasks = snap.tasks.map { t ->
                    if (t.id == taskId) {
                        t.copy(
                            title = title.trim().ifBlank { "Untitled Task" }.take(160),
                            notes = notes.trim().take(1000),
                            priority = priority,
                            dueAtMillis = dueAtMillis.coerceAtLeast(0L),
                            reminderEnabled = reminderEnabled,
                            completed = completed,
                            updatedAt = now,
                        )
                    } else t
                }
            )
        }
    }

    suspend fun deleteTask(taskId: String) {
        updateState { snap -> snap.copy(tasks = snap.tasks.filterNot { it.id == taskId }) }
    }

    suspend fun createAutomation(
        uid: String,
        name: String,
        triggerType: String,
        triggerValue: String,
        actionType: String,
        actionPayload: String,
        requiresConfirmation: Boolean,
    ): String {
        val id = "gauto_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val now = Timestamp(Date())
        updateState { snap ->
            val rule = AutomationRule(
                id = id,
                userId = uid,
                name = name.trim().ifBlank { "Automation Rule" },
                triggerType = triggerType,
                triggerValue = triggerValue.ifBlank { "Manual" },
                actionType = actionType,
                actionPayload = actionPayload,
                enabled = true,
                requiresConfirmation = requiresConfirmation,
                lastRunStatus = "IDLE",
                createdAt = now,
                updatedAt = now,
            )
            snap.copy(automations = listOf(rule) + snap.automations)
        }
        return id
    }

    suspend fun updateAutomation(automationId: String, enabled: Boolean?, lastRunStatus: String?) {
        val now = Timestamp(Date())
        updateState { snap ->
            snap.copy(
                automations = snap.automations.map { r ->
                    if (r.id == automationId) {
                        r.copy(
                            enabled = enabled ?: r.enabled,
                            lastRunStatus = lastRunStatus ?: r.lastRunStatus,
                            updatedAt = now,
                        )
                    } else r
                }
            )
        }
    }

    suspend fun deleteAutomation(automationId: String) {
        updateState { snap -> snap.copy(automations = snap.automations.filterNot { it.id == automationId }) }
    }

    suspend fun createMemory(
        uid: String,
        category: String,
        content: String,
        source: String,
        pinned: Boolean,
    ): String {
        val id = "gmem_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val now = Timestamp(Date())
        updateState { snap ->
            val mem = MemoryItem(
                id = id,
                userId = uid,
                category = category,
                content = content.trim(),
                source = source,
                pinned = pinned,
                createdAt = now,
                updatedAt = now,
            )
            snap.copy(memories = listOf(mem) + snap.memories)
        }
        return id
    }

    suspend fun updateMemory(memoryId: String, category: String, content: String, pinned: Boolean) {
        val now = Timestamp(Date())
        updateState { snap ->
            snap.copy(
                memories = snap.memories.map { m ->
                    if (m.id == memoryId) m.copy(category = category, content = content, pinned = pinned, updatedAt = now)
                    else m
                }
            )
        }
    }

    suspend fun deleteMemory(memoryId: String) {
        updateState { snap -> snap.copy(memories = snap.memories.filterNot { it.id == memoryId }) }
    }

    suspend fun clearAllMemories() {
        updateState { snap -> snap.copy(memories = emptyList()) }
    }

    suspend fun createCustomPrompt(uid: String, title: String, promptText: String, category: String, active: Boolean): String {
        val id = "gprompt_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val now = Timestamp(Date())
        updateState { snap ->
            val item = CustomPrompt(
                id = id,
                userId = uid,
                title = title,
                promptText = promptText,
                category = category,
                active = active,
                createdAt = now,
                updatedAt = now,
            )
            snap.copy(customPrompts = listOf(item) + snap.customPrompts)
        }
        return id
    }

    suspend fun updateCustomPrompt(promptId: String, title: String, promptText: String, category: String, active: Boolean) {
        val now = Timestamp(Date())
        updateState { snap ->
            snap.copy(
                customPrompts = snap.customPrompts.map { p ->
                    if (p.id == promptId) p.copy(title = title, promptText = promptText, category = category, active = active, updatedAt = now)
                    else p
                }
            )
        }
    }

    suspend fun deleteCustomPrompt(promptId: String) {
        updateState { snap -> snap.copy(customPrompts = snap.customPrompts.filterNot { it.id == promptId }) }
    }

    suspend fun logActivity(uid: String, category: String, title: String, detail: String, status: String) {
        val id = "glog_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val now = Timestamp(Date())
        updateState { snap ->
            val log = ActivityLog(id = id, userId = uid, category = category, title = title, detail = detail, status = status, createdAt = now)
            snap.copy(activityLogs = (listOf(log) + snap.activityLogs).take(120))
        }
    }

    suspend fun createBackgroundJob(uid: String, title: String, jobType: String): String {
        val id = "gjob_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val now = Timestamp(Date())
        updateState { snap ->
            val job = BackgroundJob(
                id = id,
                userId = uid,
                title = title,
                jobType = jobType,
                status = "QUEUED",
                progress = 0L,
                resultSummary = "Queued for execution",
                createdAt = now,
                updatedAt = now,
            )
            snap.copy(backgroundJobs = (listOf(job) + snap.backgroundJobs).take(60))
        }
        return id
    }

    suspend fun updateBackgroundJob(jobId: String, status: String, progress: Long, resultSummary: String, errorMessage: String?) {
        val now = Timestamp(Date())
        updateState { snap ->
            snap.copy(
                backgroundJobs = snap.backgroundJobs.map { j ->
                    if (j.id == jobId) j.copy(status = status, progress = progress, resultSummary = resultSummary, errorMessage = errorMessage, updatedAt = now)
                    else j
                }
            )
        }
    }

    suspend fun createAgentRun(uid: String, agentType: AgentType, taskInput: String): String {
        val id = "grun_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val now = Timestamp(Date())
        updateState { snap ->
            val run = AgentRun(
                id = id,
                userId = uid,
                agentType = agentType.name,
                taskInput = taskInput,
                status = "RUNNING",
                output = "",
                createdAt = now,
                updatedAt = now,
            )
            snap.copy(agentRuns = (listOf(run) + snap.agentRuns).take(60))
        }
        return id
    }

    suspend fun updateAgentRun(runId: String, status: String, output: String, errorMessage: String?) {
        val now = Timestamp(Date())
        updateState { snap ->
            snap.copy(
                agentRuns = snap.agentRuns.map { r ->
                    if (r.id == runId) r.copy(status = status, output = output, errorMessage = errorMessage, updatedAt = now)
                    else r
                }
            )
        }
    }

    suspend fun updatePluginConnection(uid: String, pluginKey: String, connected: Boolean, statusMessage: String) {
        val now = Timestamp(Date())
        updateState { snap ->
            val base = if (snap.plugins.isEmpty()) defaultPlugins(uid) else snap.plugins
            snap.copy(
                plugins = base.map { p ->
                    if (p.pluginKey == pluginKey) {
                        p.copy(
                            connected = connected,
                            statusMessage = statusMessage,
                            lastTestedAtMillis = System.currentTimeMillis(),
                            updatedAt = now,
                        )
                    } else p
                }
            )
        }
    }

    suspend fun clearAllGuestData() {
        updateState { LocalGuestSnapshot() }
    }

    private fun defaultPlugins(uid: String): List<PluginConnection> =
        RaphaelRepository.DEFAULT_PLUGINS.map { d ->
            PluginConnection(
                id = d.key,
                userId = uid,
                pluginKey = d.key,
                name = d.name,
                category = d.category,
                connected = false,
                statusMessage = "Not connected — configure & test to connect",
                permissionsSummary = d.permissionsSummary,
                lastTestedAtMillis = 0L,
            )
        }

    private suspend fun updateState(transform: (LocalGuestSnapshot) -> LocalGuestSnapshot) {
        mutex.withLock {
            val next = transform(state.value)
            state.value = next
            withContext(Dispatchers.IO) {
                persistToDisk(next)
            }
        }
    }

    private fun persistToDisk(snap: LocalGuestSnapshot) {
        try {
            val root = JSONObject()
            root.put("conversations", JSONArray().apply {
                snap.conversations.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("userId", c.userId)
                        put("title", c.title)
                        put("lastMessagePreview", c.lastMessagePreview)
                        put("providerUsed", c.providerUsed)
                        put("archived", c.archived)
                        put("messageCount", c.messageCount)
                        put("updatedAtMillis", c.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                    })
                }
            })
            val msgsObj = JSONObject()
            snap.messagesByConversation.forEach { (convId, msgs) ->
                msgsObj.put(convId, JSONArray().apply {
                    msgs.forEach { m ->
                        put(JSONObject().apply {
                            put("id", m.id)
                            put("userId", m.userId)
                            put("conversationId", m.conversationId)
                            put("role", m.role)
                            put("content", m.content)
                            put("attachmentLabel", m.attachmentLabel ?: JSONObject.NULL)
                            put("attachmentType", m.attachmentType ?: JSONObject.NULL)
                            put("providerName", m.providerName)
                            put("modelName", m.modelName)
                            put("failed", m.failed)
                            put("errorMessage", m.errorMessage ?: JSONObject.NULL)
                            put("createdAtMillis", m.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                        })
                    }
                })
            }
            root.put("messagesByConversation", msgsObj)
            root.put("tasks", JSONArray().apply {
                snap.tasks.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("userId", t.userId)
                        put("title", t.title)
                        put("notes", t.notes)
                        put("priority", t.priority)
                        put("dueAtMillis", t.dueAtMillis)
                        put("reminderEnabled", t.reminderEnabled)
                        put("completed", t.completed)
                    })
                }
            })
            root.put("memories", JSONArray().apply {
                snap.memories.forEach { m ->
                    put(JSONObject().apply {
                        put("id", m.id)
                        put("userId", m.userId)
                        put("category", m.category)
                        put("content", m.content)
                        put("source", m.source)
                        put("pinned", m.pinned)
                    })
                }
            })
            root.put("automations", JSONArray().apply {
                snap.automations.forEach { a ->
                    put(JSONObject().apply {
                        put("id", a.id)
                        put("userId", a.userId)
                        put("name", a.name)
                        put("triggerType", a.triggerType)
                        put("triggerValue", a.triggerValue)
                        put("actionType", a.actionType)
                        put("actionPayload", a.actionPayload)
                        put("enabled", a.enabled)
                        put("requiresConfirmation", a.requiresConfirmation)
                        put("lastRunStatus", a.lastRunStatus)
                    })
                }
            })
            root.put("customPrompts", JSONArray().apply {
                snap.customPrompts.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id)
                        put("userId", p.userId)
                        put("title", p.title)
                        put("promptText", p.promptText)
                        put("category", p.category)
                        put("active", p.active)
                    })
                }
            })
            storeFile.writeText(root.toString())
        } catch (_: Exception) {
        }
    }

    private fun loadFromDiskSync(): LocalGuestSnapshot {
        if (!storeFile.exists()) return LocalGuestSnapshot()
        return try {
            val root = JSONObject(storeFile.readText())
            val convs = mutableListOf<Conversation>()
            val convArr = root.optJSONArray("conversations") ?: JSONArray()
            for (i in 0 until convArr.length()) {
                val o = convArr.getJSONObject(i)
                val ts = Timestamp(Date(o.optLong("updatedAtMillis", System.currentTimeMillis())))
                convs += Conversation(
                    id = o.optString("id"),
                    userId = o.optString("userId"),
                    title = o.optString("title", "Conversation"),
                    lastMessagePreview = o.optString("lastMessagePreview"),
                    providerUsed = o.optString("providerUsed", "Gemini"),
                    archived = o.optBoolean("archived", false),
                    messageCount = o.optLong("messageCount", 0L),
                    createdAt = ts,
                    updatedAt = ts,
                )
            }
            val msgsMap = mutableMapOf<String, List<ChatMessage>>()
            val msgsObj = root.optJSONObject("messagesByConversation") ?: JSONObject()
            msgsObj.keys().forEach { convId ->
                val arr = msgsObj.getJSONArray(convId)
                val list = mutableListOf<ChatMessage>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val ts = Timestamp(Date(o.optLong("createdAtMillis", System.currentTimeMillis())))
                    list += ChatMessage(
                        id = o.optString("id"),
                        userId = o.optString("userId"),
                        conversationId = convId,
                        role = o.optString("role", "user"),
                        content = o.optString("content"),
                        attachmentLabel = o.optString("attachmentLabel").takeIf { it.isNotBlank() && it != "null" },
                        attachmentType = o.optString("attachmentType").takeIf { it.isNotBlank() && it != "null" },
                        providerName = o.optString("providerName", "Gemini"),
                        modelName = o.optString("modelName", "gemini-4-hydrogen"),
                        failed = o.optBoolean("failed", false),
                        errorMessage = o.optString("errorMessage").takeIf { it.isNotBlank() && it != "null" },
                        createdAt = ts,
                    )
                }
                msgsMap[convId] = list
            }
            val tasks = mutableListOf<TaskItem>()
            val taskArr = root.optJSONArray("tasks") ?: JSONArray()
            for (i in 0 until taskArr.length()) {
                val o = taskArr.getJSONObject(i)
                tasks += TaskItem(
                    id = o.optString("id"),
                    userId = o.optString("userId"),
                    title = o.optString("title"),
                    notes = o.optString("notes"),
                    priority = o.optString("priority", "MEDIUM"),
                    dueAtMillis = o.optLong("dueAtMillis", 0L),
                    reminderEnabled = o.optBoolean("reminderEnabled", false),
                    completed = o.optBoolean("completed", false),
                )
            }
            val memories = mutableListOf<MemoryItem>()
            val memArr = root.optJSONArray("memories") ?: JSONArray()
            for (i in 0 until memArr.length()) {
                val o = memArr.getJSONObject(i)
                memories += MemoryItem(
                    id = o.optString("id"),
                    userId = o.optString("userId"),
                    category = o.optString("category", "PREFERENCE"),
                    content = o.optString("content"),
                    source = o.optString("source", "User"),
                    pinned = o.optBoolean("pinned", false),
                )
            }
            val autos = mutableListOf<AutomationRule>()
            val autoArr = root.optJSONArray("automations") ?: JSONArray()
            for (i in 0 until autoArr.length()) {
                val o = autoArr.getJSONObject(i)
                autos += AutomationRule(
                    id = o.optString("id"),
                    userId = o.optString("userId"),
                    name = o.optString("name"),
                    triggerType = o.optString("triggerType", "MANUAL"),
                    triggerValue = o.optString("triggerValue", "Manual"),
                    actionType = o.optString("actionType", "AI_BRIEFING"),
                    actionPayload = o.optString("actionPayload"),
                    enabled = o.optBoolean("enabled", true),
                    requiresConfirmation = o.optBoolean("requiresConfirmation", true),
                    lastRunStatus = o.optString("lastRunStatus", "IDLE"),
                )
            }
            val prompts = mutableListOf<CustomPrompt>()
            val promptArr = root.optJSONArray("customPrompts") ?: JSONArray()
            for (i in 0 until promptArr.length()) {
                val o = promptArr.getJSONObject(i)
                prompts += CustomPrompt(
                    id = o.optString("id"),
                    userId = o.optString("userId"),
                    title = o.optString("title"),
                    promptText = o.optString("promptText"),
                    category = o.optString("category", "General"),
                    active = o.optBoolean("active", true),
                )
            }
            LocalGuestSnapshot(
                conversations = convs,
                messagesByConversation = msgsMap,
                tasks = tasks,
                automations = autos,
                memories = memories,
                customPrompts = prompts,
            )
        } catch (_: Exception) {
            LocalGuestSnapshot()
        }
    }
}
