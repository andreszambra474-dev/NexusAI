package com.example.data.repository

import com.example.base.FirestoreEmulatorTestBase
import com.example.data.FirestoreRepository
import com.example.domain.AgentRole
import com.example.domain.PlanTier
import com.example.domain.SavedCreation
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class NexusRepositoryRuleTest : FirestoreEmulatorTestBase() {

    @Test
    fun ensureUserProfile_andUpdatePlanTier_succeedsForOwner() = runBlocking {
        val uid = signInTestUser("alice_${UUID.randomUUID()}@test.com")
        val repo = FirestoreRepository(firestore)

        val profile = withTimeout(5000L) {
            repo.ensureUserProfile(uid, "alice@test.com", "Alice")
        }
        assertEquals(uid, profile.userId)
        assertEquals(PlanTier.FREE.id, profile.planTier)

        withTimeout(5000L) {
            repo.updatePlanTier(uid, PlanTier.PRO)
        }

        val updated = withTimeout(3000L) {
            repo.observeUserProfile(uid).first { it?.planTier == PlanTier.PRO.id }
        }
        assertEquals(PlanTier.PRO.id, updated?.planTier)
    }

    @Test
    fun createChatAndMessages_andSaveCreation_succeedsForOwner() = runBlocking {
        val uid = signInTestUser("creator_${UUID.randomUUID()}@test.com")
        val repo = FirestoreRepository(firestore)
        withTimeout(5000L) { repo.ensureUserProfile(uid, "creator@test.com", "Creator") }

        val chatId = withTimeout(5000L) {
            repo.createChatSession(uid, "Guión 45s", AgentRole.VIDEO_DIRECTOR)
        }
        assertTrue(chatId.isNotBlank())

        withTimeout(5000L) {
            repo.addMessageToSession(uid, chatId, "user", AgentRole.VIDEO_DIRECTOR, "Haz un guión corto")
        }

        val messages = withTimeout(3000L) {
            repo.observeMessages(uid, chatId).first { it.isNotEmpty() }
        }
        assertEquals(1, messages.size)

        val creationId = withTimeout(5000L) {
            repo.saveCreation(
                uid,
                SavedCreation(
                    userId = uid,
                    toolId = "short_video_script",
                    toolTitle = "Guión Video Corto",
                    category = "Video",
                    promptInput = "IA Productiva",
                    outputText = "0:00 - Gancho...",
                    isFavorite = false
                )
            )
        }
        assertTrue(creationId.isNotBlank())
    }

    @Test
    fun crossUserAccess_andUnauthenticatedAccess_rejectedWithPermissionDenied() = runBlocking {
        val aliceUid = signInTestUser("alice_iso_${UUID.randomUUID()}@test.com")
        val repo = FirestoreRepository(firestore)
        withTimeout(5000L) { repo.ensureUserProfile(aliceUid, "alice@test.com", "Alice") }

        // Bob tries to read Alice's creations
        signInTestUser("bob_iso_${UUID.randomUUID()}@test.com")
        var crossUserDenied = false
        try {
            withTimeout(3000L) {
                repo.observeCreations(aliceUid).first()
            }
        } catch (e: Exception) {
            val fsEx = e.unwrapFirestoreException()
            crossUserDenied = fsEx?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
        }
        assertTrue("Cross-user access must fail with PERMISSION_DENIED", crossUserDenied)

        // Unauthenticated caller tries to observe Alice's profile
        auth.signOut()
        var unauthDenied = false
        try {
            withTimeout(3000L) {
                repo.observeUserProfile(aliceUid).first()
            }
        } catch (e: Exception) {
            val fsEx = e.unwrapFirestoreException()
            unauthDenied = fsEx?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
        }
        assertTrue("Unauthenticated access must fail with PERMISSION_DENIED", unauthDenied)
    }
}
