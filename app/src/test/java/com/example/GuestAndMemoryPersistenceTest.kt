package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.LocalGuestStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GuestAndMemoryPersistenceTest {

    private lateinit var context: Context

    @Before
    fun cleanDiskStore() {
        context = ApplicationProvider.getApplicationContext()
        File(context.filesDir, "raphael_guest_store.json").delete()
    }

    @Test
    fun guestStorePersistsAcrossStoreReinstantiationAndPreparesMigrationSnapshot() = runBlocking {
        val store1 = LocalGuestStore(context)
        assertFalse(store1.hasPendingUpgradeData())

        val convId = store1.createConversation("guest_local_123", "Mars & Weather Plan", "Gemini")
        store1.addMessage(
            uid = "guest_local_123",
            conversationId = convId,
            role = "user",
            content = "Check Mars news and Mumbai weather",
            providerName = "Gemini",
            modelName = "gemini-4-hydrogen",
        )
        store1.createTask(
            uid = "guest_local_123",
            title = "Review Mars PDF",
            notes = "Synthesized note",
            priority = "HIGH",
            dueAtMillis = 0L,
            reminderEnabled = true,
        )
        store1.createMemory(
            uid = "guest_local_123",
            category = "PREFERENCE",
            content = "Prefer concise Kotlin Coroutine examples",
            source = "User",
            pinned = true,
        )
        store1.createAutomation(
            uid = "guest_local_123",
            name = "Morning Briefing",
            triggerType = "MANUAL",
            triggerValue = "Manual",
            actionType = "AI_BRIEFING",
            actionPayload = "Top 3 priorities",
            requiresConfirmation = true,
        )
        store1.createCustomPrompt(
            uid = "guest_local_123",
            title = "Architecture Auditor",
            promptText = "Always report concrete failure modes.",
            category = "Engineering",
            active = true,
        )

        // Simulate app restart by instantiating a brand new LocalGuestStore reading from filesDir JSON
        val store2 = LocalGuestStore(context)
        assertTrue(store2.hasPendingUpgradeData())

        val snapshot = store2.getSnapshot()
        assertEquals(1, snapshot.conversations.size)
        assertEquals("Mars & Weather Plan", snapshot.conversations.first().title)
        assertEquals(1, snapshot.messagesByConversation[convId]?.size)
        assertEquals(1, snapshot.tasks.size)
        assertEquals(1, snapshot.memories.size)
        assertEquals(1, snapshot.automations.size)
        assertEquals(1, snapshot.customPrompts.size)

        // Ensure Flows reflect restored records
        assertEquals(1, store2.observeConversations().first().size)
        assertEquals(1, store2.observeMemories().first().size)

        // Clear after simulated Guest-to-Google upgrade
        store2.clearAllGuestData()
        assertFalse(store2.hasPendingUpgradeData())
        assertTrue(LocalGuestStore(context).getSnapshot().conversations.isEmpty())
    }
}
