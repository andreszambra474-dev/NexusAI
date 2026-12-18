package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import android.content.Intent
import com.example.data.AiService
import com.example.data.DocumentExporter
import com.example.data.FirestoreRepository
import com.example.data.GeminiLiveManager
import com.example.data.GeminiLiveVoice
import com.example.data.WelcomeImageStorage
import com.example.domain.AgentRole
import com.example.domain.AiTool
import com.example.domain.ChatMessageEntity
import com.example.domain.ChatSession
import com.example.domain.DesignedDocument
import com.example.domain.DocumentDesignStyle
import com.example.domain.ImageAspectRatioOption
import com.example.domain.PlanTier
import com.example.domain.SavedCreation
import com.example.domain.UserProfile
import com.example.domain.WorkDocumentType
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

private const val TAG = "NexusViewModel"

sealed interface WelcomeImageUiState {
    data object Idle : WelcomeImageUiState
    data object Loading : WelcomeImageUiState
    data class Ready(val bitmap: Bitmap, val email: String, val prompt: String) : WelcomeImageUiState
    data class Error(val message: String) : WelcomeImageUiState
}

sealed interface ToolGenUiState {
    data object Idle : ToolGenUiState
    data class Streaming(val text: String) : ToolGenUiState
    data class Success(val text: String) : ToolGenUiState
    data class Error(val message: String) : ToolGenUiState
}

sealed interface ImageStudioUiState {
    data object Idle : ImageStudioUiState
    data class Loading(val statusMessage: String) : ImageStudioUiState
    data class Success(val bitmap: Bitmap, val description: String, val isEdited: Boolean) : ImageStudioUiState
    data class Error(val message: String) : ImageStudioUiState
}

sealed interface LiveCallUiState {
    data object Idle : LiveCallUiState
    data class Connecting(val agentRole: AgentRole, val voice: GeminiLiveVoice) : LiveCallUiState
    data class Active(
        val agentRole: AgentRole,
        val voice: GeminiLiveVoice,
        val userTranscript: String,
        val agentTranscript: String
    ) : LiveCallUiState
    data class Error(val message: String) : LiveCallUiState
}

sealed interface DocumentDesignerUiState {
    data object Idle : DocumentDesignerUiState
    data object Loading : DocumentDesignerUiState
    data class Ready(val document: DesignedDocument) : DocumentDesignerUiState
    data class Error(val message: String) : DocumentDesignerUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class NexusViewModel(
    private val currentUserId: String?,
    private val userEmail: String,
    private val userDisplayName: String,
    private val firestoreRepository: FirestoreRepository?,
    private val aiService: AiService,
    private val welcomeImageStorage: WelcomeImageStorage,
    private val geminiLiveManager: GeminiLiveManager = GeminiLiveManager()
) : ViewModel() {

    val isGuest: Boolean = currentUserId == null

    // Local fallback state for Guest mode (never touches Firestore when unauthenticated)
    private val _guestPlanTier = MutableStateFlow(PlanTier.FREE)
    private val _guestSessions = MutableStateFlow<List<ChatSession>>(
        listOf(
            ChatSession(
                id = "guest_session_1",
                userId = "guest",
                title = "Chat con Agente LuminAI",
                agentRole = AgentRole.GENERAL.id,
                lastMessage = AgentRole.GENERAL.greeting,
                messageCount = 0L,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
        )
    )
    private val _guestMessagesMap = MutableStateFlow<Map<String, List<ChatMessageEntity>>>(emptyMap())
    private val _guestCreations = MutableStateFlow<List<SavedCreation>>(emptyList())

    val userProfile: StateFlow<UserProfile?> = if (currentUserId != null && firestoreRepository != null) {
        firestoreRepository.observeUserProfile(currentUserId)
            .catch { error ->
                val fsEx = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsEx == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing user profile", fsEx ?: error)
                emit(null)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)
    } else {
        MutableStateFlow(
            UserProfile(
                id = "guest",
                userId = "guest",
                email = "Invitado",
                displayName = "Invitado",
                planTier = PlanTier.FREE.id,
                welcomeImageReady = false
            )
        ).asStateFlow()
    }

    private val _selectedPlan = MutableStateFlow(PlanTier.FREE)
    val selectedPlan: StateFlow<PlanTier> = _selectedPlan.asStateFlow()

    val chatSessions: StateFlow<List<ChatSession>> = if (currentUserId != null && firestoreRepository != null) {
        firestoreRepository.observeChatSessions(currentUserId)
            .catch { error ->
                val fsEx = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsEx == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing chat sessions", fsEx ?: error)
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    } else {
        _guestSessions.asStateFlow()
    }

    private val _activeChatId = MutableStateFlow<String?>(if (isGuest) "guest_session_1" else null)
    val activeChatId: StateFlow<String?> = _activeChatId.asStateFlow()

    private val _activeAgentRole = MutableStateFlow(AgentRole.GENERAL)
    val activeAgentRole: StateFlow<AgentRole> = _activeAgentRole.asStateFlow()

    val messages: StateFlow<List<ChatMessageEntity>> = _activeChatId
        .flatMapLatest { chatId ->
            if (chatId == null) {
                flowOf(emptyList())
            } else if (currentUserId != null && firestoreRepository != null) {
                firestoreRepository.observeMessages(currentUserId, chatId)
                    .catch { error ->
                        val fsEx = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fsEx == null && error is CancellationException) throw error
                        Log.w(TAG, "Error observing messages", fsEx ?: error)
                        emit(emptyList())
                    }
            } else {
                _guestMessagesMap.flatMapLatest { map ->
                    flowOf(map[chatId].orEmpty())
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val savedCreations: StateFlow<List<SavedCreation>> = if (currentUserId != null && firestoreRepository != null) {
        firestoreRepository.observeCreations(currentUserId)
            .catch { error ->
                val fsEx = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsEx == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing creations", fsEx ?: error)
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    } else {
        _guestCreations.asStateFlow()
    }

    private val _welcomeImageState = MutableStateFlow<WelcomeImageUiState>(WelcomeImageUiState.Idle)
    val welcomeImageState: StateFlow<WelcomeImageUiState> = _welcomeImageState.asStateFlow()

    private val _streamingReply = MutableStateFlow<String?>(null)
    val streamingReply: StateFlow<String?> = _streamingReply.asStateFlow()

    private val _isAgentTyping = MutableStateFlow(false)
    val isAgentTyping: StateFlow<Boolean> = _isAgentTyping.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _toolGenState = MutableStateFlow<ToolGenUiState>(ToolGenUiState.Idle)
    val toolGenState: StateFlow<ToolGenUiState> = _toolGenState.asStateFlow()

    private val _imageStudioState = MutableStateFlow<ImageStudioUiState>(ImageStudioUiState.Idle)
    val imageStudioState: StateFlow<ImageStudioUiState> = _imageStudioState.asStateFlow()

    private val _editorSourceBitmap = MutableStateFlow<Bitmap?>(null)
    val editorSourceBitmap: StateFlow<Bitmap?> = _editorSourceBitmap.asStateFlow()

    private val _statusToast = MutableStateFlow<String?>(null)
    val statusToast: StateFlow<String?> = _statusToast.asStateFlow()

    private val _selectedLiveVoice = MutableStateFlow(GeminiLiveVoice.AOEDE)
    val selectedLiveVoice: StateFlow<GeminiLiveVoice> = _selectedLiveVoice.asStateFlow()

    private val _liveCallState = MutableStateFlow<LiveCallUiState>(LiveCallUiState.Idle)
    val liveCallState: StateFlow<LiveCallUiState> = _liveCallState.asStateFlow()

    private val _documentDesignerState = MutableStateFlow<DocumentDesignerUiState>(DocumentDesignerUiState.Idle)
    val documentDesignerState: StateFlow<DocumentDesignerUiState> = _documentDesignerState.asStateFlow()

    private val _selectedDocStyle = MutableStateFlow(DocumentDesignStyle.CORPORATE_BLUE)
    val selectedDocStyle: StateFlow<DocumentDesignStyle> = _selectedDocStyle.asStateFlow()

    private val liveUserTranscriptBuffer = StringBuilder()
    private val liveAgentTranscriptBuffer = StringBuilder()

    init {
        if (currentUserId != null && firestoreRepository != null) {
            viewModelScope.launch {
                try {
                    val profile = firestoreRepository.ensureUserProfile(
                        uid = currentUserId,
                        email = userEmail,
                        displayName = userDisplayName
                    )
                    _selectedPlan.value = PlanTier.fromId(profile.planTier)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to initialize user profile", e)
                }
            }
            viewModelScope.launch {
                userProfile.collect { profile ->
                    if (profile != null) {
                        _selectedPlan.value = PlanTier.fromId(profile.planTier)
                    }
                }
            }
            viewModelScope.launch {
                chatSessions.collect { sessions ->
                    if (_activeChatId.value == null && sessions.isNotEmpty()) {
                        val first = sessions.first()
                        _activeChatId.value = first.id
                        _activeAgentRole.value = AgentRole.fromId(first.agentRole)
                    }
                }
            }
            generateOrLoadWelcomeImage(forceRegenerate = false)
        }
    }

    fun clearStatusToast() {
        _statusToast.value = null
    }

    fun generateOrLoadWelcomeImage(forceRegenerate: Boolean) {
        val uid = currentUserId ?: return
        val email = userEmail.ifBlank { "usuario@nexus.ai" }
        val name = userDisplayName.ifBlank { email.substringBefore("@") }

        viewModelScope.launch {
            if (!forceRegenerate) {
                val cached = welcomeImageStorage.loadWelcomeImage(uid, email)
                if (cached != null) {
                    _welcomeImageState.value = WelcomeImageUiState.Ready(
                        bitmap = cached,
                        email = email,
                        prompt = "Imagen personalizada guardada para $email"
                    )
                    return@launch
                }
            }

            _welcomeImageState.value = WelcomeImageUiState.Loading
            try {
                val (bitmap, prompt) = aiService.generatePersonalizedWelcomeImage(email, name)
                welcomeImageStorage.saveWelcomeImage(uid, email, bitmap)
                firestoreRepository?.markWelcomeImageReady(uid, prompt)
                _welcomeImageState.value = WelcomeImageUiState.Ready(
                    bitmap = bitmap,
                    email = email,
                    prompt = prompt
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Welcome image generation timed out", e)
                _welcomeImageState.value = WelcomeImageUiState.Error(
                    "La generación de tu imagen de bienvenida tardó más de 60s. Toca reintentar."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Welcome image generation failed", e)
                _welcomeImageState.value = WelcomeImageUiState.Error(
                    formatImageError(e, "No se pudo generar la imagen de bienvenida.")
                )
            }
        }
    }

    fun selectPlan(planTier: PlanTier) {
        _selectedPlan.value = planTier
        if (currentUserId != null && firestoreRepository != null) {
            viewModelScope.launch {
                try {
                    firestoreRepository.updatePlanTier(currentUserId, planTier)
                    _statusToast.value = "${planTier.title} (${planTier.priceDisplay}) activado en tu cuenta."
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _statusToast.value = "Error al guardar el plan: ${e.localizedMessage}"
                }
            }
        } else {
            _guestPlanTier.value = planTier
            _statusToast.value = "${planTier.title} (${planTier.priceDisplay}) activado en modo prueba."
        }
    }

    fun selectAgentRole(role: AgentRole) {
        _activeAgentRole.value = role
    }

    fun startNewChat(role: AgentRole = _activeAgentRole.value) {
        _activeAgentRole.value = role
        _chatError.value = null
        if (currentUserId != null && firestoreRepository != null) {
            viewModelScope.launch {
                try {
                    val chatId = firestoreRepository.createChatSession(
                        uid = currentUserId,
                        title = "Chat con ${role.displayName}",
                        agentRole = role
                    )
                    _activeChatId.value = chatId
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _chatError.value = e.localizedMessage ?: "No se pudo crear la conversación."
                }
            }
        } else {
            val newId = "guest_${UUID.randomUUID()}"
            val newSession = ChatSession(
                id = newId,
                userId = "guest",
                title = "Chat con ${role.displayName}",
                agentRole = role.id,
                lastMessage = role.greeting,
                messageCount = 0L,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            _guestSessions.value = listOf(newSession) + _guestSessions.value
            _activeChatId.value = newId
        }
    }

    fun selectChatSession(session: ChatSession) {
        _activeChatId.value = session.id
        _activeAgentRole.value = AgentRole.fromId(session.agentRole)
        _chatError.value = null
    }

    fun deleteChatSession(chatId: String) {
        if (currentUserId != null && firestoreRepository != null) {
            viewModelScope.launch {
                try {
                    firestoreRepository.deleteChatSession(currentUserId, chatId)
                    if (_activeChatId.value == chatId) {
                        _activeChatId.value = null
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _statusToast.value = "No se pudo eliminar el chat."
                }
            }
        } else {
            _guestSessions.value = _guestSessions.value.filterNot { it.id == chatId }
            _guestMessagesMap.value = _guestMessagesMap.value - chatId
            if (_activeChatId.value == chatId) {
                _activeChatId.value = _guestSessions.value.firstOrNull()?.id
            }
        }
    }

    fun sendMessageToAgent(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || _isAgentTyping.value) return

        val role = _activeAgentRole.value
        val plan = _selectedPlan.value
        val historySnapshot = messages.value

        viewModelScope.launch {
            _isAgentTyping.value = true
            _chatError.value = null
            _streamingReply.value = ""

            try {
                var targetChatId = _activeChatId.value
                val isFirstUserMessage = historySnapshot.none { it.sender == "user" }
                val autoTitle = text.take(42).let { if (text.length > 42) "$it…" else it }

                if (currentUserId != null && firestoreRepository != null) {
                    if (targetChatId == null) {
                        targetChatId = firestoreRepository.createChatSession(
                            uid = currentUserId,
                            title = autoTitle,
                            agentRole = role
                        )
                        _activeChatId.value = targetChatId
                    }
                    firestoreRepository.addMessageToSession(
                        uid = currentUserId,
                        chatId = targetChatId,
                        sender = "user",
                        agentRole = role,
                        text = text,
                        newTitleIfFirst = if (isFirstUserMessage) autoTitle else null
                    )
                } else {
                    if (targetChatId == null) {
                        targetChatId = "guest_${UUID.randomUUID()}"
                        _activeChatId.value = targetChatId
                        _guestSessions.value = listOf(
                            ChatSession(
                                id = targetChatId,
                                userId = "guest",
                                title = autoTitle,
                                agentRole = role.id,
                                lastMessage = text,
                                messageCount = 1L,
                                createdAt = Timestamp.now(),
                                updatedAt = Timestamp.now()
                            )
                        ) + _guestSessions.value
                    }
                    val userMsg = ChatMessageEntity(
                        id = UUID.randomUUID().toString(),
                        userId = "guest",
                        sender = "user",
                        agentRole = role.id,
                        text = text,
                        createdAt = Timestamp.now()
                    )
                    val currentList = _guestMessagesMap.value[targetChatId].orEmpty()
                    _guestMessagesMap.value = _guestMessagesMap.value + (targetChatId to (currentList + userMsg))
                }

                var finalReply = ""
                aiService.streamAgentReply(
                    agentRole = role,
                    history = historySnapshot,
                    userMessage = text,
                    planTier = plan
                ).collect { partial ->
                    finalReply = partial
                    _streamingReply.value = partial
                }

                _streamingReply.value = null

                val resolvedChatId = targetChatId
                if (currentUserId != null && firestoreRepository != null) {
                    firestoreRepository.addMessageToSession(
                        uid = currentUserId,
                        chatId = resolvedChatId,
                        sender = "agent",
                        agentRole = role,
                        text = finalReply
                    )
                } else {
                    val agentMsg = ChatMessageEntity(
                        id = UUID.randomUUID().toString(),
                        userId = "guest",
                        sender = "agent",
                        agentRole = role.id,
                        text = finalReply,
                        createdAt = Timestamp.now()
                    )
                    val currentList = _guestMessagesMap.value[resolvedChatId].orEmpty()
                    _guestMessagesMap.value = _guestMessagesMap.value + (resolvedChatId to (currentList + agentMsg))
                    _guestSessions.value = _guestSessions.value.map { s ->
                        if (s.id == resolvedChatId) {
                            s.copy(
                                title = if (isFirstUserMessage) autoTitle else s.title,
                                agentRole = role.id,
                                lastMessage = finalReply.take(120),
                                messageCount = s.messageCount + 2,
                                updatedAt = Timestamp.now()
                            )
                        } else s
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Agent reply timed out", e)
                _streamingReply.value = null
                _chatError.value = "El agente tardó demasiado en responder. Toca Reintentar o envía una consulta más breve."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Agent reply failed", e)
                _streamingReply.value = null
                _chatError.value = e.localizedMessage ?: "Ocurrió un error al consultar al agente."
            } finally {
                _isAgentTyping.value = false
            }
        }
    }

    fun resetToolState() {
        _toolGenState.value = ToolGenUiState.Idle
    }

    fun runAiTool(tool: AiTool, topic: String, selectedTone: String, extraDetails: String) {
        if (topic.isBlank()) return
        viewModelScope.launch {
            _toolGenState.value = ToolGenUiState.Streaming("")
            try {
                var finalOutput = ""
                aiService.streamToolOutput(tool, topic.trim(), selectedTone, extraDetails.trim())
                    .collect { partial ->
                        finalOutput = partial
                        _toolGenState.value = ToolGenUiState.Streaming(partial)
                    }
                _toolGenState.value = ToolGenUiState.Success(finalOutput)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Tool generation timed out", e)
                _toolGenState.value = ToolGenUiState.Error("La generación tardó más de 60 segundos. Reintenta.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Tool generation failed", e)
                _toolGenState.value = ToolGenUiState.Error(e.localizedMessage ?: "Error al generar contenido.")
            }
        }
    }

    fun saveToolOutput(tool: AiTool, promptInput: String, outputText: String) {
        val creation = SavedCreation(
            id = if (isGuest) UUID.randomUUID().toString() else "",
            userId = currentUserId ?: "guest",
            toolId = tool.id,
            toolTitle = tool.title,
            category = tool.category.label,
            promptInput = promptInput.take(4000),
            outputText = outputText.take(30000),
            isFavorite = false,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
        if (currentUserId != null && firestoreRepository != null) {
            viewModelScope.launch {
                try {
                    firestoreRepository.saveCreation(currentUserId, creation)
                    _statusToast.value = "Guardado en tu biblioteca de LuminAI."
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _statusToast.value = "No se pudo guardar: ${e.localizedMessage}"
                }
            }
        } else {
            _guestCreations.value = listOf(creation) + _guestCreations.value
            _statusToast.value = "Guardado en esta sesión (Invitado)."
        }
    }

    fun toggleCreationFavorite(creation: SavedCreation) {
        if (currentUserId != null && firestoreRepository != null) {
            viewModelScope.launch {
                try {
                    firestoreRepository.toggleFavorite(currentUserId, creation)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _statusToast.value = "Error al actualizar favorito."
                }
            }
        } else {
            _guestCreations.value = _guestCreations.value.map {
                if (it.id == creation.id) it.copy(isFavorite = !it.isFavorite) else it
            }
        }
    }

    fun deleteCreation(creationId: String) {
        if (currentUserId != null && firestoreRepository != null) {
            viewModelScope.launch {
                try {
                    firestoreRepository.deleteCreation(currentUserId, creationId)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _statusToast.value = "No se pudo eliminar el elemento."
                }
            }
        } else {
            _guestCreations.value = _guestCreations.value.filterNot { it.id == creationId }
        }
    }

    fun enhancePrompt(rawIdea: String, onEnhanced: (String) -> Unit) {
        if (rawIdea.isBlank()) return
        viewModelScope.launch {
            try {
                val polished = aiService.enhanceImagePrompt(rawIdea.trim())
                onEnhanced(polished)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusToast.value = "No se pudo mejorar el prompt: ${e.localizedMessage}"
            }
        }
    }

    fun generateStudioImage(prompt: String, stylePreset: String, aspectRatio: ImageAspectRatioOption) {
        if (prompt.isBlank()) return
        val fullPrompt = if (stylePreset == "Libre") prompt.trim() else "${prompt.trim()}, estilo $stylePreset, alta calidad"
        viewModelScope.launch {
            _imageStudioState.value = ImageStudioUiState.Loading("Creando imagen con Gemini Nano Banana (30-60s)...")
            try {
                val bitmap = aiService.generateImage(fullPrompt, aspectRatio)
                _imageStudioState.value = ImageStudioUiState.Success(
                    bitmap = bitmap,
                    description = fullPrompt,
                    isEdited = false
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Image generation timed out", e)
                _imageStudioState.value = ImageStudioUiState.Error("La generación tardó más de 60 segundos.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image generation failed", e)
                _imageStudioState.value = ImageStudioUiState.Error(
                    formatImageError(e, "No se pudo crear la imagen.")
                )
            }
        }
    }

    fun setEditorSourceBitmap(bitmap: Bitmap?) {
        _editorSourceBitmap.value = bitmap
    }

    fun loadEditorImageFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                val decoded = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val original = BitmapFactory.decodeStream(stream)
                        original?.let { scaleDownIfNeeded(it, 1536) }
                    }
                }
                if (decoded != null) {
                    _editorSourceBitmap.value = decoded
                } else {
                    _statusToast.value = "No se pudo leer la imagen seleccionada."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusToast.value = "Error al cargar la imagen: ${e.localizedMessage}"
            }
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxDimension && height <= maxDimension) return bitmap
        val ratio = minOf(maxDimension.toFloat() / width, maxDimension.toFloat() / height)
        val newW = (width * ratio).toInt().coerceAtLeast(1)
        val newH = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    fun editStudioImage(instruction: String) {
        val source = _editorSourceBitmap.value
        if (source == null || instruction.isBlank()) return
        viewModelScope.launch {
            _imageStudioState.value = ImageStudioUiState.Loading("Editando imagen con IA (30-60s)...")
            try {
                val edited = aiService.editImage(source, instruction.trim())
                _editorSourceBitmap.value = edited
                _imageStudioState.value = ImageStudioUiState.Success(
                    bitmap = edited,
                    description = instruction.trim(),
                    isEdited = true
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Image editing timed out", e)
                _imageStudioState.value = ImageStudioUiState.Error("La edición tardó más de 60 segundos.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image editing failed", e)
                _imageStudioState.value = ImageStudioUiState.Error(
                    formatImageError(e, "No se pudo editar la imagen.")
                )
            }
        }
    }

    private fun formatImageError(e: Exception, defaultMsg: String): String {
        val raw = e.localizedMessage ?: e.message.orEmpty()
        val lower = raw.lowercase()
        return when {
            lower.contains("billing") || lower.contains("blaze") || lower.contains("quota") ||
                lower.contains("payment") || lower.contains("exceeded") || lower.contains("tier") ->
                "La creación y edición de imágenes con Gemini Nano Banana requiere activar el plan de facturación Blaze en Firebase (o se alcanzó la cuota disponible). Detalle: $raw"
            lower.contains("403") || lower.contains("app check") || lower.contains("attestation") ||
                lower.contains("permission") ->
                "Acceso rechazado al servicio de imágenes (App Check o permisos del proyecto Firebase). Detalle: $raw"
            lower.contains("not found") || lower.contains("404") || lower.contains("model") ->
                "El modelo de imagen no está habilitado actualmente en este proyecto Firebase (puede requerir plan Blaze). Detalle: $raw"
            raw.isNotBlank() -> "$defaultMsg ($raw)"
            else -> defaultMsg
        }
    }

    fun saveCurrentStudioImageToGallery() {
        val current = _imageStudioState.value
        if (current !is ImageStudioUiState.Success) return
        viewModelScope.launch {
            try {
                val filename = welcomeImageStorage.saveBitmapToGallery(current.bitmap, current.description)
                _statusToast.value = "Imagen guardada en Galería: $filename"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusToast.value = "No se pudo guardar en galería: ${e.localizedMessage}"
            }
        }
    }

    fun selectLiveVoice(voice: GeminiLiveVoice) {
        _selectedLiveVoice.value = voice
    }

    @Suppress("MissingPermission")
    fun startLiveCall() {
        if (_liveCallState.value is LiveCallUiState.Connecting || _liveCallState.value is LiveCallUiState.Active) {
            return
        }
        val role = _activeAgentRole.value
        val voice = _selectedLiveVoice.value
        liveUserTranscriptBuffer.clear()
        liveAgentTranscriptBuffer.clear()

        viewModelScope.launch {
            _liveCallState.value = LiveCallUiState.Connecting(role, voice)
            try {
                geminiLiveManager.startVoiceCall(
                    agentRole = role,
                    voice = voice,
                    onTranscriptUpdate = { userChunk, modelChunk ->
                        if (!userChunk.isNullOrBlank()) {
                            if (liveUserTranscriptBuffer.isNotEmpty()) liveUserTranscriptBuffer.append(" ")
                            liveUserTranscriptBuffer.append(userChunk.trim())
                        }
                        if (!modelChunk.isNullOrBlank()) {
                            if (liveAgentTranscriptBuffer.isNotEmpty()) liveAgentTranscriptBuffer.append(" ")
                            liveAgentTranscriptBuffer.append(modelChunk.trim())
                        }
                        _liveCallState.value = LiveCallUiState.Active(
                            agentRole = role,
                            voice = voice,
                            userTranscript = liveUserTranscriptBuffer.toString().takeLast(500),
                            agentTranscript = liveAgentTranscriptBuffer.toString().takeLast(700)
                        )
                    }
                )
                _liveCallState.value = LiveCallUiState.Active(
                    agentRole = role,
                    voice = voice,
                    userTranscript = liveUserTranscriptBuffer.toString(),
                    agentTranscript = liveAgentTranscriptBuffer.toString()
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini Live call timed out connecting", e)
                _liveCallState.value = LiveCallUiState.Error(
                    "La llamada con Gemini Live tardó demasiado en conectar. Reintenta."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini Live call failed", e)
                val detail = e.localizedMessage ?: e.message.orEmpty()
                _liveCallState.value = LiveCallUiState.Error(
                    "No se pudo iniciar la llamada Gemini Live. ${detail.ifBlank { "Verifica tu conexión e intenta de nuevo." }}"
                )
            }
        }
    }

    fun stopLiveCall() {
        viewModelScope.launch {
            geminiLiveManager.stopVoiceCall()
            _liveCallState.value = LiveCallUiState.Idle
        }
    }

    fun dismissLiveCallError() {
        if (_liveCallState.value is LiveCallUiState.Error) {
            _liveCallState.value = LiveCallUiState.Idle
        }
    }

    fun selectDocumentStyle(style: DocumentDesignStyle) {
        _selectedDocStyle.value = style
    }

    fun generateDesignedDocument(
        docType: WorkDocumentType,
        topic: String,
        extraDetails: String,
        authorOrCompany: String
    ) {
        if (topic.isBlank()) return
        val style = _selectedDocStyle.value
        viewModelScope.launch {
            _documentDesignerState.value = DocumentDesignerUiState.Loading
            try {
                val doc = aiService.generateDesignedDocument(
                    docType = docType,
                    designStyle = style,
                    topic = topic.trim(),
                    extraDetails = extraDetails.trim(),
                    authorOrCompany = authorOrCompany.trim()
                )
                _documentDesignerState.value = DocumentDesignerUiState.Ready(doc)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Designed document timed out", e)
                _documentDesignerState.value = DocumentDesignerUiState.Error(
                    "El diseño del documento tardó demasiado. Intenta de nuevo."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Designed document failed", e)
                _documentDesignerState.value = DocumentDesignerUiState.Error(
                    e.localizedMessage ?: "No se pudo diseñar el documento."
                )
            }
        }
    }

    fun updateDesignedDocument(updated: DesignedDocument) {
        _documentDesignerState.value = DocumentDesignerUiState.Ready(updated)
    }

    fun resetDocumentDesigner() {
        _documentDesignerState.value = DocumentDesignerUiState.Idle
    }

    fun exportDocumentPdf(context: Context, uri: Uri) {
        val current = _documentDesignerState.value as? DocumentDesignerUiState.Ready ?: return
        val style = _selectedDocStyle.value
        viewModelScope.launch {
            try {
                DocumentExporter.writePdfToUri(context, uri, current.document, style)
                _statusToast.value = "PDF con diseño guardado correctamente."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "PDF export failed", e)
                _statusToast.value = "No se pudo guardar el PDF: ${e.localizedMessage}"
            }
        }
    }

    fun shareDocumentPdf(context: Context) {
        val current = _documentDesignerState.value as? DocumentDesignerUiState.Ready ?: return
        val style = _selectedDocStyle.value
        viewModelScope.launch {
            try {
                val shareUri = DocumentExporter.createShareablePdfUri(context, current.document, style)
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, shareUri)
                    putExtra(Intent.EXTRA_SUBJECT, current.document.title)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(
                    Intent.createChooser(shareIntent, "Compartir PDF diseñado con LuminAI")
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "PDF share failed", e)
                _statusToast.value = "No se pudo compartir el PDF: ${e.localizedMessage}"
            }
        }
    }

    fun exportDocumentWord(context: Context, uri: Uri) {
        val current = _documentDesignerState.value as? DocumentDesignerUiState.Ready ?: return
        val style = _selectedDocStyle.value
        viewModelScope.launch {
            try {
                DocumentExporter.writeWordDocToUri(context, uri, current.document, style)
                _statusToast.value = "Documento Word (.doc) guardado correctamente."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Word export failed", e)
                _statusToast.value = "No se pudo guardar el documento Word: ${e.localizedMessage}"
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        // Best-effort cleanup if ViewModel is destroyed during a live call
        kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
            geminiLiveManager.stopVoiceCall()
        }
    }

    companion object {
        fun provideFactory(
            context: Context,
            currentUserId: String?,
            userEmail: String,
            userDisplayName: String
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                val repo = if (currentUserId != null) FirestoreRepository(appContext) else null
                NexusViewModel(
                    currentUserId = currentUserId,
                    userEmail = userEmail,
                    userDisplayName = userDisplayName,
                    firestoreRepository = repo,
                    aiService = AiService(),
                    welcomeImageStorage = WelcomeImageStorage(appContext),
                    geminiLiveManager = GeminiLiveManager()
                )
            }
        }
    }
}
