package com.example.data

import android.Manifest
import android.util.Log
import androidx.annotation.RequiresPermission
import com.example.domain.AgentRole
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AudioTranscriptionConfig
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Transcription
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.liveGenerationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

private const val TAG = "GeminiLiveManager"

enum class GeminiLiveVoice(val id: String, val label: String, val description: String) {
    AOEDE("Aoede", "Aoede", "Voz femenina fluida"),
    PUCK("Puck", "Puck", "Voz masculina dinámica"),
    KORE("Kore", "Kore", "Voz femenina firme"),
    FENRIR("Fenrir", "Fenrir", "Voz masculina expresiva"),
    CHARON("Charon", "Charon", "Voz masculina informativa")
}

@OptIn(PublicPreviewAPI::class)
class GeminiLiveManager {

    private var activeSession: LiveSession? = null

    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    suspend fun startVoiceCall(
        agentRole: AgentRole,
        voice: GeminiLiveVoice,
        onTranscriptUpdate: (userText: String?, modelText: String?) -> Unit
    ) = withContext(Dispatchers.IO) {
        stopVoiceCall()

        val systemText = buildString {
            appendLine(agentRole.systemPrompt)
            appendLine()
            appendLine("Estás atendiendo una llamada de voz en tiempo real en español dentro de Nexus AI.")
            appendLine("Responde de forma natural, conversacional, clara y concisa (como en una llamada telefónica útil).")
        }

        val liveConfig = liveGenerationConfig {
            responseModality = ResponseModality.AUDIO
            speechConfig = SpeechConfig(voice = Voice(voice.id))
            inputAudioTranscription = AudioTranscriptionConfig()
            outputAudioTranscription = AudioTranscriptionConfig()
        }

        val session = connectWithFallback(
            liveConfig = liveConfig,
            systemText = systemText
        )
        activeSession = session

        session.startAudioConversation(
            functionCallHandler = null,
            transcriptHandler = { input: Transcription?, output: Transcription? ->
                val userChunk = input?.text?.takeIf { it.isNotBlank() }
                val modelChunk = output?.text?.takeIf { it.isNotBlank() }
                if (userChunk != null || modelChunk != null) {
                    onTranscriptUpdate(userChunk, modelChunk)
                }
            }
        )
    }

    private suspend fun connectWithFallback(
        liveConfig: com.google.firebase.ai.type.LiveGenerationConfig,
        systemText: String
    ): LiveSession {
        val candidateModels = listOf(
            "gemini-3.1-flash-live-preview",
            "gemini-2.5-flash-native-audio-preview-12-2025"
        )
        var lastError: Exception? = null
        for (modelName in candidateModels) {
            try {
                val model = Firebase.ai(backend = GenerativeBackend.googleAI()).liveModel(
                    modelName = modelName,
                    generationConfig = liveConfig,
                    systemInstruction = content { text(systemText) }
                )
                return withTimeout(25_000L) {
                    model.connect()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Live model $modelName failed to connect: ${e.message}", e)
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("No se pudo conectar con Gemini Live.")
    }

    suspend fun stopVoiceCall() = withContext(Dispatchers.IO) {
        val session = activeSession ?: return@withContext
        activeSession = null
        try {
            session.stopAudioConversation()
        } catch (e: Exception) {
            Log.w(TAG, "stopAudioConversation warning: ${e.message}")
        }
        try {
            session.close()
        } catch (e: Exception) {
            Log.w(TAG, "LiveSession close warning: ${e.message}")
        }
    }
}
