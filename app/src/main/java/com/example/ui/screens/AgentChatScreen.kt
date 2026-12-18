package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.GeminiLiveVoice
import com.example.domain.AgentRole
import com.example.domain.ChatMessageEntity
import com.example.domain.ChatSession
import com.example.ui.components.FormattedAiText
import com.example.ui.components.stripMarkdownForPreview
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldOnline
import com.example.ui.viewmodel.LiveCallUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentChatScreen(
    activeAgentRole: AgentRole,
    sessions: List<ChatSession>,
    activeChatId: String?,
    messages: List<ChatMessageEntity>,
    streamingReply: String?,
    isAgentTyping: Boolean,
    chatError: String?,
    liveCallState: LiveCallUiState,
    selectedLiveVoice: GeminiLiveVoice,
    onSelectLiveVoice: (GeminiLiveVoice) -> Unit,
    onStartLiveCall: () -> Unit,
    onStopLiveCall: () -> Unit,
    onDismissLiveError: () -> Unit,
    onSelectAgentRole: (AgentRole) -> Unit,
    onNewChat: (AgentRole) -> Unit,
    onSelectSession: (ChatSession) -> Unit,
    onDeleteSession: (String) -> Unit,
    onSendMessage: (String) -> Unit,
    onNotifyCopied: () -> Unit
) {
    val context = LocalContext.current
    var inputText by remember { mutableStateOf("") }
    var lastAttemptedPrompt by remember { mutableStateOf<String?>(null) }
    var showSessionsSheet by remember { mutableStateOf(false) }
    var showLiveSheet by remember { mutableStateOf(false) }
    var micPermissionDeniedMsg by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micPermissionDeniedMsg = null
            showLiveSheet = true
            onStartLiveCall()
        } else {
            micPermissionDeniedMsg = "Se necesita permiso de micrófono para hablar en llamada en vivo con Gemini Live."
        }
    }

    val launchVoiceCall = {
        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasMic) {
            micPermissionDeniedMsg = null
            showLiveSheet = true
            onStartLiveCall()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val quickPrompts = remember(activeAgentRole) {
        when (activeAgentRole) {
            AgentRole.VIDEO_DIRECTOR -> listOf(
                "Guión viral de 45 segundos sobre productividad con IA",
                "Guión de 3 minutos para YouTube sobre tecnología futura",
                "Dame 5 hooks para videos cortos"
            )
            AgentRole.NOVELIST -> listOf(
                "Escribe la escena inicial de una novela de suspenso",
                "Crea 3 personajes con conflicto dramático",
                "Escaleta de capítulo 1 de ciencia ficción"
            )
            AgentRole.PROMPT_ENGINEER -> listOf(
                "Prompt 4K cinematográfico para portada futurista",
                "5 prompts encadenados para video corto cyberpunk",
                "Prompt para video largo de naturaleza espacial"
            )
            AgentRole.SUPPORT -> listOf(
                "¿Qué incluye el Plan Pro de $19.99?",
                "Diferencias entre Plan Spark ($11.99) y Plan Pro ($19.99)",
                "¿Qué herramientas tiene LuminAI?"
            )
            AgentRole.GENERAL -> listOf(
                "Guión corto de 40s para presentar mi marca",
                "Redacta un texto persuasivo de ventas",
                "Ayúdame a organizar mi semana de contenido"
            )
        }
    }

    LaunchedEffect(messages.size, streamingReply) {
        val total = messages.size + (if (streamingReply != null) 1 else 0) + 1
        if (total > 0) {
            listState.animateScrollToItem((total - 1).coerceAtLeast(0))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .testTag("agent_chat_screen")
    ) {
        // Attending Agent Header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box {
                        Image(
                            painter = painterResource(id = R.drawable.img_agent_avatar),
                            contentDescription = "Avatar de ${activeAgentRole.displayName}",
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(EmeraldOnline)
                                .align(Alignment.BottomEnd)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeAgentRole.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isAgentTyping) "Escribiendo respuesta..." else "En línea atendiendo • ${activeAgentRole.subtitle}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isAgentTyping) ElectricCyan else EmeraldOnline,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        color = if (liveCallState is LiveCallUiState.Active || liveCallState is LiveCallUiState.Connecting) {
                            EmeraldOnline.copy(alpha = 0.22f)
                        } else {
                            ElectricCyan.copy(alpha = 0.16f)
                        },
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(
                            1.dp,
                            if (liveCallState is LiveCallUiState.Active) EmeraldOnline else ElectricCyan.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                if (liveCallState is LiveCallUiState.Active || liveCallState is LiveCallUiState.Connecting) {
                                    showLiveSheet = true
                                } else {
                                    launchVoiceCall()
                                }
                            }
                            .testTag("gemini_live_call_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Call,
                                contentDescription = "Llamada Gemini Live por voz",
                                tint = if (liveCallState is LiveCallUiState.Active) EmeraldOnline else ElectricCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (liveCallState is LiveCallUiState.Active) "En vivo" else "Live",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (liveCallState is LiveCallUiState.Active) EmeraldOnline else ElectricCyan,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    IconButton(
                        onClick = { showSessionsSheet = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("chat_history_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = "Historial de chats",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { onNewChat(activeAgentRole) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("new_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddComment,
                            contentDescription = "Nueva conversación",
                            tint = ElectricCyan
                        )
                    }
                }

                if (micPermissionDeniedMsg != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = micPermissionDeniedMsg ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                // Agent Specialties Strip
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(AgentRole.entries, key = { it.id }) { role ->
                        val selected = role == activeAgentRole
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectAgentRole(role) },
                            label = {
                                Text(
                                    text = role.displayName.removePrefix("Agente "),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricCyan.copy(alpha = 0.2f),
                                selectedLabelColor = ElectricCyan
                            ),
                            modifier = Modifier.testTag("agent_role_${role.id}")
                        )
                    }
                }
                if (isAgentTyping) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = ElectricCyan
                    )
                }
            }
        }

        // Messages List
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Live Agent Greeting Bubble
            item(key = "agent_greeting") {
                AgentBubble(
                    senderLabel = activeAgentRole.displayName,
                    text = activeAgentRole.greeting,
                    onCopy = {
                        clipboard.setText(AnnotatedString(activeAgentRole.greeting))
                        onNotifyCopied()
                    }
                )
            }

            items(messages, key = { it.id.ifBlank { "${it.sender}_${it.text.hashCode()}" } }) { msg ->
                if (msg.sender == "user") {
                    UserBubble(text = msg.text)
                } else {
                    AgentBubble(
                        senderLabel = AgentRole.fromId(msg.agentRole).displayName,
                        text = msg.text,
                        onCopy = {
                            clipboard.setText(AnnotatedString(msg.text))
                            onNotifyCopied()
                        }
                    )
                }
            }

            if (!streamingReply.isNullOrEmpty()) {
                item(key = "streaming_reply") {
                    AgentBubble(
                        senderLabel = activeAgentRole.displayName,
                        text = streamingReply,
                        onCopy = {
                            clipboard.setText(AnnotatedString(streamingReply))
                            onNotifyCopied()
                        }
                    )
                }
            }

            if (chatError != null) {
                item(key = "chat_error") {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = chatError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            val retryText = lastAttemptedPrompt
                                ?: messages.lastOrNull { it.sender == "user" }?.text
                            if (!retryText.isNullOrBlank() && !isAgentTyping) {
                                Spacer(modifier = Modifier.height(6.dp))
                                TextButton(
                                    onClick = { onSendMessage(retryText) },
                                    modifier = Modifier.testTag("retry_chat_button")
                                ) {
                                    Text(
                                        text = "Reintentar",
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick-start Suggestions
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(quickPrompts) { prompt ->
                SuggestionChip(
                    onClick = {
                        lastAttemptedPrompt = prompt
                        onSendMessage(prompt)
                    },
                    label = {
                        Text(
                            text = prompt,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                )
            }
        }

        // Bottom Composer Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text("Pregúntale al ${activeAgentRole.displayName}...")
                    },
                    maxLines = 4,
                    shape = RoundedCornerShape(22.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricCyan,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_input_field")
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    color = if (inputText.isNotBlank() && !isAgentTyping) ElectricCyan else MaterialTheme.colorScheme.surfaceVariant,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(enabled = inputText.isNotBlank() && !isAgentTyping) {
                            val toSend = inputText
                            lastAttemptedPrompt = toSend
                            inputText = ""
                            onSendMessage(toSend)
                        }
                        .testTag("send_chat_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Enviar mensaje",
                            tint = if (inputText.isNotBlank() && !isAgentTyping) Color(0xFF070B16) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showLiveSheet || liveCallState !is LiveCallUiState.Idle) {
        if (showLiveSheet) {
            ModalBottomSheet(
                onDismissRequest = {
                    if (liveCallState is LiveCallUiState.Error) {
                        onDismissLiveError()
                    }
                    showLiveSheet = false
                },
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = ElectricCyan
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Llamada Gemini Live",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${activeAgentRole.displayName} • Audio bidireccional en vivo",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(GeminiLiveVoice.entries, key = { it.id }) { voice ->
                            FilterChip(
                                selected = selectedLiveVoice == voice,
                                onClick = {
                                    if (liveCallState is LiveCallUiState.Idle || liveCallState is LiveCallUiState.Error) {
                                        onSelectLiveVoice(voice)
                                    }
                                },
                                label = { Text(voice.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricCyan.copy(alpha = 0.2f),
                                    selectedLabelColor = ElectricCyan
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    when (val state = liveCallState) {
                        is LiveCallUiState.Idle -> {
                            Button(
                                onClick = launchVoiceCall,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElectricCyan,
                                    contentColor = Color(0xFF070B16)
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                            ) {
                                Icon(Icons.Default.Mic, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Iniciar Llamada de Voz", fontWeight = FontWeight.Bold)
                            }
                        }
                        is LiveCallUiState.Connecting -> {
                            CircularProgressIndicator(color = ElectricCyan)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Conectando con Gemini Live (${state.voice.label})...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = {
                                    onStopLiveCall()
                                    showLiveSheet = false
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                            ) {
                                Icon(Icons.Default.CallEnd, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Cancelar")
                            }
                        }
                        is LiveCallUiState.Active -> {
                            Surface(
                                color = EmeraldOnline.copy(alpha = 0.14f),
                                shape = CircleShape,
                                border = BorderStroke(2.dp, EmeraldOnline),
                                modifier = Modifier.size(84.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Mic,
                                        contentDescription = "Micrófono activo",
                                        tint = EmeraldOnline,
                                        modifier = Modifier.size(38.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "En llamada en vivo • Habla normalmente",
                                style = MaterialTheme.typography.titleSmall,
                                color = EmeraldOnline,
                                fontWeight = FontWeight.Bold
                            )
                            if (state.userTranscript.isNotBlank() || state.agentTranscript.isNotBlank()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        if (state.userTranscript.isNotBlank()) {
                                            Text(
                                                text = "Tú: ${state.userTranscript}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                        }
                                        if (state.agentTranscript.isNotBlank()) {
                                            Text(
                                                text = "${state.agentRole.displayName}: ${state.agentTranscript}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = {
                                    onStopLiveCall()
                                    showLiveSheet = false
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("end_live_call_button")
                            ) {
                                Icon(Icons.Default.CallEnd, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Colgar Llamada", fontWeight = FontWeight.Bold)
                            }
                        }
                        is LiveCallUiState.Error -> {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = launchVoiceCall,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElectricCyan,
                                    contentColor = Color(0xFF070B16)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Reintentar Llamada", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }

    if (showSessionsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSessionsSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Conversaciones con Agente LuminAI",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (sessions.isEmpty()) {
                    Text(
                        text = "Envía un mensaje para iniciar tu primera sesión.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    sessions.forEach { session ->
                        val isActive = session.id == activeChatId
                        Surface(
                            color = if (isActive) ElectricCyan.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            border = if (isActive) BorderStroke(1.dp, ElectricCyan) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable {
                                    onSelectSession(session)
                                    showSessionsSheet = false
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = session.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = stripMarkdownForPreview(session.lastMessage),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteSession(session.id) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Eliminar sesión",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun UserBubble(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Surface(
            color = AuroraViolet.copy(alpha = 0.28f),
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
            border = BorderStroke(1.dp, AuroraViolet.copy(alpha = 0.5f)),
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun AgentBubble(
    senderLabel: String,
    text: String,
    onCopy: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(topStart = 6.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
            modifier = Modifier.widthIn(max = 330.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = senderLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan,
                        fontWeight = FontWeight.Bold
                    )
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Copiar respuesta",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable(onClick = onCopy)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                FormattedAiText(
                    text = text,
                    textColor = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
