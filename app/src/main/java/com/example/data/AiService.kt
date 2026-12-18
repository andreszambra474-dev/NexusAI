package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.example.domain.AgentRole
import com.example.domain.AiTool
import com.example.domain.ChatMessageEntity
import com.example.domain.DesignedDocument
import com.example.domain.DocumentDesignStyle
import com.example.domain.DocumentSection
import com.example.domain.ImageAspectRatioOption
import com.example.domain.PlanTier
import com.example.domain.WorkDocumentType
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

private const val TAG = "AiService"

private const val CLEAN_FORMAT_DIRECTIVE =
    "IMPORTANTE SOBRE FORMATO: Escribe en español natural y limpio. NO uses signos de numeral (#, ##, ###), NO uses asteriscos (** o *), NO uses guiones repetidos (---), NO uses tablas markdown con barras (|) ni bloques de código markdown (```). Usa MAYÚSCULAS o saltos de línea para títulos de secciones, y usa viñetas simples (•) para listas."

class AiService {

    private val fastFallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            systemInstruction = content {
                text("Eres LuminAI, asistente inteligente en español. $CLEAN_FORMAT_DIRECTIVE")
            }
        )
    }

    private val promptPolishModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite"
        )
    }

    private fun buildTextModel(systemInstructionText: String) =
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            systemInstruction = content {
                text("$systemInstructionText\n\n$CLEAN_FORMAT_DIRECTIVE")
            }
        )

    private fun buildImageModel(aspectRatioOption: ImageAspectRatioOption? = null) =
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                if (aspectRatioOption != null && aspectRatioOption != ImageAspectRatioOption.SQUARE) {
                    val ratio = when (aspectRatioOption) {
                        ImageAspectRatioOption.PORTRAIT_9_16 -> AspectRatio.PORTRAIT_9x16
                        ImageAspectRatioOption.LANDSCAPE_16_9 -> AspectRatio.LANDSCAPE_16x9
                        ImageAspectRatioOption.PORTRAIT_3_4 -> AspectRatio.PORTRAIT_3x4
                        ImageAspectRatioOption.LANDSCAPE_4_3 -> AspectRatio.LANDSCAPE_4x3
                        ImageAspectRatioOption.SQUARE -> AspectRatio.SQUARE_1x1
                    }
                    imageConfig = ImageConfig.builder()
                        .setAspectRatio(ratio)
                        .build()
                }
            }
        )

    fun streamAgentReply(
        agentRole: AgentRole,
        history: List<ChatMessageEntity>,
        userMessage: String,
        planTier: PlanTier
    ): Flow<String> = flow {
        val tierContext = when (planTier) {
            PlanTier.PRO -> "El usuario tiene el Plan Pro ($19.99/mes): entrega respuestas profundas, detalladas y de nivel profesional."
            PlanTier.SPARK -> "El usuario tiene el Plan Spark ($11.99/mes): entrega respuestas completas, claras y muy prácticas."
            PlanTier.FREE -> "El usuario está en modo Invitado/Prueba."
        }
        val model = buildTextModel("${agentRole.systemPrompt}\n\n$tierContext")

        // Keep recent turns alternating user/model and starting with user
        val recentTurns = history
            .takeLast(12)
            .dropWhile { it.sender != "user" }
            .fold(mutableListOf<ChatMessageEntity>()) { acc, msg ->
                val expectedRole = if (acc.isEmpty() || acc.last().sender == "agent") "user" else "agent"
                if (msg.sender == expectedRole && msg.text.isNotBlank()) {
                    acc.add(msg)
                }
                acc
            }
            .toMutableList()

        // Ensure history ends on model before appending the new user turn
        if (recentTurns.isNotEmpty() && recentTurns.last().sender == "user") {
            recentTurns.removeAt(recentTurns.lastIndex)
        }

        val conversationContents = recentTurns.map { msg ->
            val role = if (msg.sender == "user") "user" else "model"
            content(role) { text(msg.text) }
        } + content("user") { text(userMessage) }

        val accumulated = StringBuilder()
        try {
            withTimeout(45_000L) {
                model.generateContentStream(conversationContents).collect { chunk ->
                    val chunkText = chunk.text.orEmpty()
                    if (chunkText.isNotEmpty()) {
                        accumulated.append(chunkText)
                        emit(accumulated.toString())
                    }
                }
            }
        } catch (e: TimeoutCancellationException) {
            if (accumulated.isNotBlank()) {
                return@flow
            }
            Log.w(TAG, "Primary stream timed out at 45s, falling back to gemini-3.5-flash-lite", e)
            val fallbackPrompt = buildString {
                appendLine(agentRole.systemPrompt)
                appendLine(CLEAN_FORMAT_DIRECTIVE)
                if (recentTurns.isNotEmpty()) {
                    appendLine("\nContexto reciente:")
                    recentTurns.takeLast(4).forEach { turn ->
                        appendLine("${if (turn.sender == "user") "Usuario" else "Agente"}: ${turn.text.take(400)}")
                    }
                }
                appendLine("\nUsuario: $userMessage")
            }
            val fallbackResponse = withTimeout(30_000L) {
                fastFallbackModel.generateContent(fallbackPrompt)
            }
            val fallbackText = fallbackResponse.text
            if (!fallbackText.isNullOrBlank()) {
                emit(fallbackText)
                return@flow
            } else {
                throw e
            }
        } catch (e: CancellationException) {
            throw e
        }

        if (accumulated.isBlank()) {
            throw IllegalStateException("El agente no generó texto en la respuesta.")
        }
    }.flowOn(Dispatchers.IO)

    fun streamToolOutput(
        tool: AiTool,
        topic: String,
        selectedTone: String,
        extraDetails: String
    ): Flow<String> = flow {
        val model = buildTextModel(
            "Eres el motor especializado de LuminAI. Responde en español salvo cuando el usuario pida traducción o prompts en inglés."
        )
        val composedPrompt = buildString {
            appendLine("Herramienta: ${tool.title}")
            appendLine("Directiva: ${tool.systemDirective}")
            appendLine("Tono / Estilo seleccionado: $selectedTone")
            appendLine("${tool.topicLabel}: $topic")
            if (extraDetails.isNotBlank() && tool.extraFieldLabel != null) {
                appendLine("${tool.extraFieldLabel}: $extraDetails")
            }
        }

        val accumulated = StringBuilder()
        try {
            withTimeout(55_000L) {
                model.generateContentStream(composedPrompt).collect { chunk ->
                    val chunkText = chunk.text.orEmpty()
                    if (chunkText.isNotEmpty()) {
                        accumulated.append(chunkText)
                        emit(accumulated.toString())
                    }
                }
            }
        } catch (e: TimeoutCancellationException) {
            if (accumulated.isNotBlank()) return@flow
            Log.w(TAG, "Tool stream timed out, falling back to gemini-3.5-flash-lite", e)
            val fallbackResponse = withTimeout(30_000L) {
                fastFallbackModel.generateContent(composedPrompt)
            }
            val fallbackText = fallbackResponse.text
            if (!fallbackText.isNullOrBlank()) {
                emit(fallbackText)
                return@flow
            } else {
                throw e
            }
        } catch (e: CancellationException) {
            throw e
        }

        if (accumulated.isBlank()) {
            throw IllegalStateException("El modelo devolvió una respuesta vacía.")
        }
    }.flowOn(Dispatchers.IO)

    suspend fun enhanceImagePrompt(rawIdea: String): String = withContext(Dispatchers.IO) {
        val response = withTimeout(45_000L) {
            promptPolishModel.generateContent(
                "Mejora esta idea en un solo prompt visual profesional y detallado (sin símbolos # ni *, solo texto limpio) para generar una imagen espectacular: $rawIdea"
            )
        }
        response.text?.trim()?.takeIf { it.isNotBlank() } ?: rawIdea
    }

    suspend fun generateImage(
        prompt: String,
        aspectRatio: ImageAspectRatioOption
    ): Bitmap = withContext(Dispatchers.IO) {
        val model = buildImageModel(aspectRatio)
        val response = withTimeout(60_000L) {
            model.generateContent(prompt)
        }
        val imagePart = response.candidates.firstOrNull()
            ?.content?.parts?.filterIsInstance<ImagePart>()
            ?.firstOrNull()
        imagePart?.image
            ?: throw IllegalStateException("No se recibió ninguna imagen del modelo.")
    }

    suspend fun editImage(
        sourceBitmap: Bitmap,
        instruction: String
    ): Bitmap = withContext(Dispatchers.IO) {
        val model = buildImageModel(null)
        val response = withTimeout(60_000L) {
            model.generateContent(
                content {
                    image(sourceBitmap)
                    text(instruction)
                }
            )
        }
        val imagePart = response.candidates.firstOrNull()
            ?.content?.parts?.filterIsInstance<ImagePart>()
            ?.firstOrNull()
        imagePart?.image
            ?: throw IllegalStateException("El modelo no devolvió la imagen editada.")
    }

    suspend fun generatePersonalizedWelcomeImage(
        email: String,
        displayName: String
    ): Pair<Bitmap, String> = withContext(Dispatchers.IO) {
        val seedTag = email.lowercase().trim()
        val paletteHint = when (Math.abs(seedTag.hashCode()) % 4) {
            0 -> "electric cyan, deep sapphire, and luminous crystal aurora"
            1 -> "emerald neon, cosmic indigo, and radiant gold filaments"
            2 -> "aurora violet, iridescent magenta, and obsidian glass"
            else -> "cobalt blue, silver holograms, and warm amber plasma"
        }
        val prompt = "A unique futuristic LuminAI welcome portal artwork personalized for user $displayName ($seedTag), featuring $paletteHint, sleek holographic prism architecture, welcoming luminous atmosphere, high-craft digital art, no text or letters."
        val model = buildImageModel(ImageAspectRatioOption.LANDSCAPE_16_9)
        val response = withTimeout(60_000L) {
            model.generateContent(prompt)
        }
        val imagePart = response.candidates.firstOrNull()
            ?.content?.parts?.filterIsInstance<ImagePart>()
            ?.firstOrNull()
        val bitmap = imagePart?.image
            ?: throw IllegalStateException("No se pudo generar la imagen de bienvenida para $email.")
        bitmap to prompt
    }

    suspend fun generateDesignedDocument(
        docType: WorkDocumentType,
        designStyle: DocumentDesignStyle,
        topic: String,
        extraDetails: String,
        authorOrCompany: String
    ): DesignedDocument = withContext(Dispatchers.IO) {
        val dateLabel = SimpleDateFormat("dd 'de' MMMM, yyyy", Locale("es", "ES")).format(Date())
        val safeAuthor = authorOrCompany.trim().ifBlank { "LuminAI Studio" }
        val jsonPrompt = buildString {
            appendLine("Genera un documento de trabajo profesional en español listo para diseñar en PDF y Word.")
            appendLine("Tipo de documento: ${docType.title}")
            appendLine("Estilo visual: ${designStyle.title} (${designStyle.subtitle})")
            appendLine("Autor / Empresa: $safeAuthor")
            appendLine("Tema o contenido solicitado: $topic")
            if (extraDetails.isNotBlank()) {
                appendLine("Detalles adicionales / Destinatario: $extraDetails")
            }
            appendLine()
            appendLine("Devuelve ÚNICAMENTE un objeto JSON válido con exactamente estas claves:")
            appendLine("""{
  "title": "Título principal claro y profesional",
  "subtitle": "Subtítulo ejecutivo breve",
  "executiveSummary": "Párrafo resumen de 3 a 4 líneas destacando el propósito y valor clave",
  "sections": [
    {
      "heading": "1. Título de la sección",
      "body": "Párrafo profesional detallado y sin signos # ni *",
      "bullets": ["Punto clave 1", "Punto clave 2", "Punto clave 3"]
    }
  ],
  "footerNote": "Nota de cierre, vigencia o bloque de firma"
}""")
            appendLine("Incluye entre 4 y 5 secciones completas, bien redactadas, sin símbolos markdown (#, *, ```).")
        }

        val docModel = Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
            }
        )

        val rawJson = try {
            withTimeout(50_000L) {
                docModel.generateContent(jsonPrompt).text.orEmpty()
            }
        } catch (e: TimeoutCancellationException) {
            Log.w(TAG, "Document JSON gen timed out, falling back to gemini-3.5-flash-lite", e)
            withTimeout(30_000L) {
                Firebase.ai.generativeModel(
                    modelName = "gemini-3.5-flash-lite",
                    generationConfig = generationConfig {
                        responseMimeType = "application/json"
                    }
                ).generateContent(jsonPrompt).text.orEmpty()
            }
        }

        parseDesignedDocumentJson(
            rawText = rawJson,
            docType = docType,
            authorOrCompany = safeAuthor,
            dateLabel = dateLabel,
            fallbackTopic = topic
        )
    }

    private fun parseDesignedDocumentJson(
        rawText: String,
        docType: WorkDocumentType,
        authorOrCompany: String,
        dateLabel: String,
        fallbackTopic: String
    ): DesignedDocument {
        val cleaned = rawText
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        val jsonPayload = if (start >= 0 && end > start) cleaned.substring(start, end + 1) else cleaned

        return try {
            val obj = JSONObject(jsonPayload)
            val sectionsArr = obj.optJSONArray("sections")
            val sections = buildList {
                if (sectionsArr != null) {
                    for (i in 0 until sectionsArr.length()) {
                        val secObj = sectionsArr.optJSONObject(i) ?: continue
                        val heading = secObj.optString("heading").trim()
                        val body = secObj.optString("body").trim()
                        val bulletsArr = secObj.optJSONArray("bullets")
                        val bullets = buildList {
                            if (bulletsArr != null) {
                                for (j in 0 until bulletsArr.length()) {
                                    val b = bulletsArr.optString(j).trim()
                                    if (b.isNotBlank()) add(b)
                                }
                            }
                        }
                        if (heading.isNotBlank() || body.isNotBlank()) {
                            add(DocumentSection(heading = heading.ifBlank { "Sección ${i + 1}" }, body = body, bullets = bullets))
                        }
                    }
                }
            }.ifEmpty {
                listOf(
                    DocumentSection(
                        heading = "Desarrollo del Documento",
                        body = cleaned.ifBlank { fallbackTopic }
                    )
                )
            }

            DesignedDocument(
                title = obj.optString("title").trim().ifBlank { "${docType.title}: ${fallbackTopic.take(48)}" },
                subtitle = obj.optString("subtitle").trim().ifBlank { docType.title },
                documentType = docType.title,
                authorOrCompany = authorOrCompany,
                dateLabel = dateLabel,
                executiveSummary = obj.optString("executiveSummary").trim()
                    .ifBlank { "Documento diseñado con LuminAI sobre: $fallbackTopic." },
                sections = sections,
                footerNote = obj.optString("footerNote").trim()
                    .ifBlank { "Elaborado por $authorOrCompany • $dateLabel" }
            )
        } catch (e: Exception) {
            Log.w(TAG, "Fallback plain parsing for DesignedDocument", e)
            DesignedDocument(
                title = "${docType.title}: ${fallbackTopic.take(48)}",
                subtitle = "Documento profesional diseñado con LuminAI",
                documentType = docType.title,
                authorOrCompany = authorOrCompany,
                dateLabel = dateLabel,
                executiveSummary = fallbackTopic,
                sections = listOf(
                    DocumentSection(
                        heading = "Contenido Principal",
                        body = cleaned.ifBlank { fallbackTopic }
                    )
                ),
                footerNote = "Elaborado por $authorOrCompany • $dateLabel"
            )
        }
    }
}
