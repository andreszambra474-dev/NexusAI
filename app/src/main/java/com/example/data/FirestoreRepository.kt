package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.domain.AgentRole
import com.example.domain.ChatMessageEntity
import com.example.domain.ChatSession
import com.example.domain.PlanTier
import com.example.domain.SavedCreation
import com.example.domain.UserProfile
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    suspend fun ensureUserProfile(
        uid: String,
        email: String,
        displayName: String
    ): UserProfile {
        val docRef = db.collection("users").document(uid)
        return try {
            val existing = docRef.get().await()
            if (existing.exists()) {
                val parsed = existing.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (parsed != null) {
                    if (parsed.email != email || parsed.displayName != displayName) {
                        docRef.update(
                            mapOf(
                                "email" to email.take(200),
                                "displayName" to displayName.ifBlank { "Usuario LuminAI" }.take(100),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                    parsed
                } else {
                    UserProfile(id = uid, userId = uid, email = email, displayName = displayName)
                }
            } else {
                val safeName = displayName.ifBlank { email.substringBefore("@").ifBlank { "Usuario LuminAI" } }.take(100)
                val safeEmail = email.take(200)
                val payload = mapOf(
                    "userId" to uid,
                    "email" to safeEmail,
                    "displayName" to safeName,
                    "planTier" to PlanTier.FREE.id,
                    "welcomeImageReady" to false,
                    "welcomeImagePrompt" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                UserProfile(
                    id = uid,
                    userId = uid,
                    email = safeEmail,
                    displayName = safeName,
                    planTier = PlanTier.FREE.id,
                    welcomeImageReady = false
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            throw e
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> {
        val docRef = db.collection("users").document(uid)
        return docRef.snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } else {
                    null
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val ex = firestoreError ?: (error as? Exception)
                if (ex != null) {
                    handleFirestoreError(ex, OperationType.GET, docRef.path)
                }
                throw error
            }
    }

    suspend fun updatePlanTier(uid: String, planTier: PlanTier) {
        val docRef = db.collection("users").document(uid)
        try {
            docRef.update(
                mapOf(
                    "planTier" to planTier.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    suspend fun markWelcomeImageReady(uid: String, prompt: String) {
        val docRef = db.collection("users").document(uid)
        try {
            docRef.update(
                mapOf(
                    "welcomeImageReady" to true,
                    "welcomeImagePrompt" to prompt.take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    fun observeChatSessions(uid: String): Flow<List<ChatSession>> {
        val colRef = db.collection("users").document(uid).collection("chats")
        return colRef.orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    ChatSession::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val ex = firestoreError ?: (error as? Exception)
                if (ex != null) {
                    handleFirestoreError(ex, OperationType.LIST, colRef.path)
                }
                throw error
            }
    }

    fun observeMessages(uid: String, chatId: String): Flow<List<ChatMessageEntity>> {
        val colRef = db.collection("users").document(uid)
            .collection("chats").document(chatId)
            .collection("messages")
        return colRef.orderBy("createdAt", Query.Direction.ASCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    ChatMessageEntity::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val ex = firestoreError ?: (error as? Exception)
                if (ex != null) {
                    handleFirestoreError(ex, OperationType.LIST, colRef.path)
                }
                throw error
            }
    }

    suspend fun createChatSession(uid: String, title: String, agentRole: AgentRole): String {
        val colRef = db.collection("users").document(uid).collection("chats")
        val docRef = colRef.document()
        val payload = mapOf(
            "userId" to uid,
            "title" to title.ifBlank { "Nueva conversación" }.take(120),
            "agentRole" to agentRole.id,
            "lastMessage" to agentRole.greeting.take(500),
            "messageCount" to 0L,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.set(payload).await()
            return docRef.id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            throw e
        }
    }

    suspend fun addMessageToSession(
        uid: String,
        chatId: String,
        sender: String,
        agentRole: AgentRole,
        text: String,
        newTitleIfFirst: String? = null
    ) {
        val chatDocRef = db.collection("users").document(uid)
            .collection("chats").document(chatId)
        val msgDocRef = chatDocRef.collection("messages").document()

        val msgPayload = mapOf(
            "userId" to uid,
            "sender" to sender,
            "agentRole" to agentRole.id,
            "text" to text.take(20000),
            "createdAt" to FieldValue.serverTimestamp()
        )

        val sessionUpdates = mutableMapOf<String, Any>(
            "agentRole" to agentRole.id,
            "lastMessage" to text.take(500),
            "messageCount" to FieldValue.increment(1L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!newTitleIfFirst.isNullOrBlank()) {
            sessionUpdates["title"] = newTitleIfFirst.take(120)
        }

        try {
            msgDocRef.set(msgPayload).await()
            chatDocRef.update(sessionUpdates).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, msgDocRef.path)
            throw e
        }
    }

    suspend fun deleteChatSession(uid: String, chatId: String) {
        val chatDocRef = db.collection("users").document(uid)
            .collection("chats").document(chatId)
        try {
            chatDocRef.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, chatDocRef.path)
            throw e
        }
    }

    fun observeCreations(uid: String): Flow<List<SavedCreation>> {
        val colRef = db.collection("users").document(uid).collection("creations")
        return colRef.orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    SavedCreation::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val ex = firestoreError ?: (error as? Exception)
                if (ex != null) {
                    handleFirestoreError(ex, OperationType.LIST, colRef.path)
                }
                throw error
            }
    }

    suspend fun saveCreation(uid: String, creation: SavedCreation): String {
        val colRef = db.collection("users").document(uid).collection("creations")
        val docRef = colRef.document()
        val payload = mapOf(
            "userId" to uid,
            "toolId" to creation.toolId.take(64),
            "toolTitle" to creation.toolTitle.take(120),
            "category" to creation.category.take(64),
            "promptInput" to creation.promptInput.take(4000),
            "outputText" to creation.outputText.take(30000),
            "isFavorite" to creation.isFavorite,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.set(payload).await()
            return docRef.id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            throw e
        }
    }

    suspend fun toggleFavorite(uid: String, creation: SavedCreation) {
        require(creation.id.isNotBlank()) { "Creation ID must not be blank" }
        val docRef = db.collection("users").document(uid)
            .collection("creations").document(creation.id)
        try {
            docRef.update(
                mapOf(
                    "isFavorite" to !creation.isFavorite,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    suspend fun deleteCreation(uid: String, creationId: String) {
        val docRef = db.collection("users").document(uid)
            .collection("creations").document(creationId)
        try {
            docRef.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            throw e
        }
    }
}
