package com.example.domain

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PlanTier(
    val id: String,
    val title: String,
    val priceDisplay: String,
    val billingSuffix: String,
    val badgeLabel: String,
    val summary: String,
    val features: List<String>
) {
    FREE(
        id = "free",
        title = "Invitado / Prueba",
        priceDisplay = "$0",
        billingSuffix = "Acceso inicial",
        badgeLabel = "PRUEBA",
        summary = "Prueba el chat de texto, llamada en vivo y las herramientas esenciales antes de elegir tu plan.",
        features = listOf(
            "Acceso al Agente LuminAI en texto y voz Live",
            "Vista previa de las 18+ herramientas y Diseñador PDF",
            "Sesión como invitado o con Google"
        )
    ),
    SPARK(
        id = "spark",
        title = "Plan Spark",
        priceDisplay = "$11.99",
        billingSuffix = "/ mes",
        badgeLabel = "SPARK",
        summary = "Ideal para creadores y profesionales que generan documentos PDF, guiones y contenido diario con IA.",
        features = listOf(
            "Chat ilimitado con Agente LuminAI y Gemini Live por voz",
            "Generador de PDFs y documentos Word con diseño profesional",
            "Guiones para videos cortos (30s - 60s) y prompts virales",
            "Sincronización en la nube con tu cuenta de Google",
            "Imagen de bienvenida personalizada por correo"
        )
    ),
    PRO(
        id = "pro",
        title = "Plan Pro",
        priceDisplay = "$19.99",
        billingSuffix = "/ mes",
        badgeLabel = "MENSUAL PRO",
        summary = "Máxima potencia para equipos, youtubers, novelistas y profesionales sin límites creativos.",
        features = listOf(
            "Todas las 18+ herramientas IA y Diseñador PDF/Word Pro",
            "Guiones largos (2 - 3 min), guiones de novelas y storyboards",
            "Agentes especialistas en chat y llamadas Gemini Live prioritarias",
            "Creación y edición avanzada en Estudio de Imagen IA",
            "Biblioteca ilimitada sincronizada en la nube con Google"
        )
    );

    companion object {
        fun fromId(id: String?): PlanTier = when (id) {
            "spark", "basic" -> SPARK
            "pro", "ultramax" -> PRO
            else -> FREE
        }
    }
}

enum class AgentRole(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val greeting: String,
    val systemPrompt: String
) {
    GENERAL(
        id = "general",
        displayName = "Agente LuminAI",
        subtitle = "Asistente general inteligente",
        greeting = "¡Hola! Soy tu Agente LuminAI. Estoy aquí para ayudarte con textos, documentos PDF, ideas, resúmenes, código o cualquier duda que tengas.",
        systemPrompt = "Eres el Agente Principal de LuminAI, un asistente experto, amable y muy resolutivo que responde en español claro y estructurado. Puedes redactar textos, documentos profesionales, resolver dudas técnicas, generar ideas y guiar al usuario por las herramientas de LuminAI."
    ),
    VIDEO_DIRECTOR(
        id = "video_director",
        displayName = "Agente Director de Video",
        subtitle = "Guiones 30-60s y 2-3 min",
        greeting = "¡Listo en el set! Pídeme guiones de 30-60 segundos para Reels/TikTok o guiones completos de 2-3 minutos para YouTube con indicaciones visuales.",
        systemPrompt = "Eres el Agente Director Audiovisual de LuminAI. Te especializas en escribir guiones virales para videos cortos (30 a 60 segundos) y guiones narrativos de videos largos (2 a 3 minutos), siempre incluyendo tiempos, gancho inicial, voz en off, escenas visuales y llamado a la acción."
    ),
    NOVELIST(
        id = "novelist",
        displayName = "Agente Novelista",
        subtitle = "Guiones de novela y narrativa",
        greeting = "Bienvenido al taller literario de LuminAI. Cuéntame tu género o personaje y escribimos escenas, capítulos o guiones de novela.",
        systemPrompt = "Eres el Agente Novelista y Guionista Literario de LuminAI. Creas tramas envolventes, arcos de personajes, diálogos profundos, escaletas y guiones de novelas en español con gran riqueza narrativa."
    ),
    PROMPT_ENGINEER(
        id = "prompt_engineer",
        displayName = "Agente Prompt Master",
        subtitle = "Prompts de imagen y video IA",
        greeting = "Hola, soy tu ingeniero de prompts. Dime qué quieres crear y te entrego prompts optimizados para imágenes 4K y videos largos o cortos.",
        systemPrompt = "Eres el Agente Ingeniero de Prompts de LuminAI. Diseñas prompts ultra detallados (sujeto, iluminación, lente, composición, movimiento de cámara, estilo artístico) tanto para generar imágenes como para videos cortos y largos."
    ),
    SUPPORT(
        id = "support",
        displayName = "Agente Concierge LuminAI",
        subtitle = "Ayuda, planes y funciones",
        greeting = "¡Hola! Soy el agente de atención de LuminAI. Puedo explicarte los dos planes disponibles: Plan Spark ($11.99/mes) y Plan Pro ($19.99/mes), o recomendarte el Diseñador de PDFs y herramientas.",
        systemPrompt = "Eres el Agente de Atención al Cliente y Concierge de LuminAI. Ayudas al usuario a sacarle el máximo provecho a las 18+ herramientas de la app, el Diseñador de PDFs y Documentos Word, las llamadas de voz Gemini Live, el estudio de imágenes, y explicas con claridad las ventajas de los únicos dos planes: Plan Spark ($11.99/mes) y Plan Pro ($19.99/mes)."
    );

    companion object {
        fun fromId(id: String?): AgentRole =
            entries.firstOrNull { it.id == id } ?: GENERAL
    }
}

enum class ToolCategory(val label: String) {
    ALL("Todas"),
    VIDEO("Video y Guiones"),
    PROMPTS("Prompts IA"),
    WRITING("Textos y Novela"),
    PRODUCTIVITY("Productividad"),
    CREATIVE("Creatividad")
}

data class AiTool(
    val id: String,
    val title: String,
    val shortDesc: String,
    val category: ToolCategory,
    val badge: String,
    val minPlan: PlanTier,
    val topicLabel: String,
    val topicPlaceholder: String,
    val toneOptions: List<String>,
    val extraFieldLabel: String? = null,
    val extraFieldPlaceholder: String? = null,
    val systemDirective: String
)

object NexusToolsCatalog {
    val allTools: List<AiTool> = listOf(
        AiTool(
            id = "short_video_script",
            title = "Guión Video Corto (30s - 60s)",
            shortDesc = "Reels, TikTok y Shorts con gancho viral y marcas de tiempo.",
            category = ToolCategory.VIDEO,
            badge = "30-60s",
            minPlan = PlanTier.SPARK,
            topicLabel = "Tema del video corto",
            topicPlaceholder = "Ej: 3 trucos de IA para ahorrar 2 horas al día",
            toneOptions = listOf("Viral / Dinámico", "Educativo", "Storytelling", "Humor", "Cinematográfico"),
            extraFieldLabel = "Duración exacta y público",
            extraFieldPlaceholder = "Ej: 45 segundos para emprendedores",
            systemDirective = "Escribe un guión completo para video corto de 30 a 60 segundos. Incluye: 1) Gancho de los primeros 3 segundos, 2) Bloques secuenciales con marca de tiempo (0:00-0:05, etc., sin usar tablas ni signos | ni #), 3) Escena visual en pantalla, 4) Texto en pantalla (captions), 5) Guión hablado y 6) Llamado a la acción final."
        ),
        AiTool(
            id = "long_video_script",
            title = "Guión Video Largo (2 - 3 min)",
            shortDesc = "Estructura de 3 actos para YouTube, documentales y presentaciones.",
            category = ToolCategory.VIDEO,
            badge = "2-3 min",
            minPlan = PlanTier.PRO,
            topicLabel = "Tema del video largo",
            topicPlaceholder = "Ej: Cómo la inteligencia artificial está cambiando el cine independiente",
            toneOptions = listOf("Documental", "Explicativo Pro", "Inspirador", "Analítico", "Narrativo"),
            extraFieldLabel = "Duración objetivo y estilo",
            extraFieldPlaceholder = "Ej: 2 minutos y 45 segundos estilo YouTube",
            systemDirective = "Redacta un guión completo de video largo de 2 a 3 minutos (aprox. 350-480 palabras habladas). Divide en: Gancho inicial (0:00-0:20), Introducción y contexto (0:20-0:50), Desarrollo en 3 puntos clave (0:50-2:15), Clímax/Reflexión (2:15-2:40) y Cierre con CTA (2:40-3:00). Añade indicaciones de B-roll, música y planos."
        ),
        AiTool(
            id = "short_video_prompts",
            title = "Prompts para Videos Cortos",
            shortDesc = "Prompts visuales escena por escena para clips de 30-60 segundos.",
            category = ToolCategory.PROMPTS,
            badge = "VIDEO IA",
            minPlan = PlanTier.SPARK,
            topicLabel = "Concepto visual del clip",
            topicPlaceholder = "Ej: Un astronauta caminando por Tokio bajo lluvia de neón",
            toneOptions = listOf("Cyberpunk", "Hiperrealista", "Anime 3D", "Minimalista", "Fantasía"),
            extraFieldLabel = "Formato y movimiento de cámara",
            extraFieldPlaceholder = "Ej: Vertical 9:16, cámara orbital y slow-motion",
            systemDirective = "Genera una secuencia de 5 prompts detallados para herramientas de video IA orientados a un video corto de 30 a 60 segundos. Para cada toma incluye: duración en segundos, prompt en inglés optimizado, prompt en español, movimiento de cámara, iluminación y transición."
        ),
        AiTool(
            id = "long_video_prompts",
            title = "Prompts para Videos Largos",
            shortDesc = "Storyboard de 10+ prompts encadenados para videos de 2 a 3 minutos.",
            category = ToolCategory.PROMPTS,
            badge = "STORYBOARD",
            minPlan = PlanTier.PRO,
            topicLabel = "Historia o temática del video de 2-3 min",
            topicPlaceholder = "Ej: El viaje de una civilización submarina descubriendo la superficie",
            toneOptions = listOf("Épico Cine", "Documental NatGeo", "Sci-Fi", "Histórico", "Animación Pixar"),
            extraFieldLabel = "Relación de aspecto y paleta",
            extraFieldPlaceholder = "Ej: 16:9 widescreen, tonos azul abisal y dorado",
            systemDirective = "Diseña un storyboard de prompts para un video largo de 2 a 3 minutos dividido en 10 escenas consecutivas. Incluye coherencia visual de personajes/escenario, lente de cámara, iluminación, atmósfera y prompts listos para copiar en español e inglés."
        ),
        AiTool(
            id = "novel_script",
            title = "Guión para Novelas",
            shortDesc = "Capítulos, escaletas, conflictos y diálogos dramáticos para novelas.",
            category = ToolCategory.WRITING,
            badge = "NOVELA",
            minPlan = PlanTier.PRO,
            topicLabel = "Premisa, personajes o capítulo",
            topicPlaceholder = "Ej: Detective que descubre que su memoria fue editada por una IA en 2090",
            toneOptions = listOf("Suspenso / Noir", "Romance Dramático", "Ciencia Ficción", "Fantasía Épica", "Drama Realista"),
            extraFieldLabel = "Extensión o escena deseada",
            extraFieldPlaceholder = "Ej: Capítulo 1 con giro final inesperado",
            systemDirective = "Actúa como guionista y novelista profesional. Crea una estructura de capítulo o guión literario de novela con: Sinopsis de la escena, Fichas breves de personajes presentes, Descripción sensorial del escenario, Desarrollo narrativo y Diálogos con acotaciones emocionales y un cliffhanger final."
        ),
        AiTool(
            id = "image_prompt_pro",
            title = "Prompts para Crear Imágenes",
            shortDesc = "Prompts de nivel estudio con lentes, luces, textura y composición.",
            category = ToolCategory.PROMPTS,
            badge = "IMAGEN IA",
            minPlan = PlanTier.SPARK,
            topicLabel = "Qué imagen deseas describir",
            topicPlaceholder = "Ej: Retrato de una guerrera futurista con armadura de cristal",
            toneOptions = listOf("Fotorrealismo 8K", "Arte Conceptual", "Acuarela", "3D Octane", "Estudio Moda"),
            extraFieldLabel = "Detalles de luz o fondo",
            extraFieldPlaceholder = "Ej: Luz volumétrica dorada, fondo bosque neblinoso",
            systemDirective = "Genera 3 variaciones de prompts profesionales para crear imágenes: 1) Versión Fotorrealista detallada, 2) Versión Artística/Estilizada, 3) Versión Cinematográfica. Incluye versión lista en español y versión optimizada en inglés."
        ),
        AiTool(
            id = "article_writer",
            title = "Generador de Textos y Artículos",
            shortDesc = "Artículos completos, ensayos o posts de blog bien estructurados.",
            category = ToolCategory.WRITING,
            badge = "TEXTO",
            minPlan = PlanTier.SPARK,
            topicLabel = "Tema del texto o artículo",
            topicPlaceholder = "Ej: Beneficios de la automatización inteligente en pequeños negocios",
            toneOptions = listOf("Profesional", "Periodístico", "Cercano", "Académico", "Persuasivo"),
            extraFieldLabel = "Palabras clave o enfoque",
            extraFieldPlaceholder = "Ej: Productividad, IA accesible, ROI",
            systemDirective = "Redacta un artículo completo y bien estructurado con título principal, subtítulos claros en MAYÚSCULAS (sin signos # ni *), introducción envolvente, desarrollo con ejemplos prácticos y conclusión."
        ),
        AiTool(
            id = "short_story",
            title = "Creador de Cuentos e Historias",
            shortDesc = "Relatos originales con inicio, nudo, clímax y desenlace memorable.",
            category = ToolCategory.CREATIVE,
            badge = "FICCIÓN",
            minPlan = PlanTier.SPARK,
            topicLabel = "Idea central de la historia",
            topicPlaceholder = "Ej: Un relojero que puede retroceder 5 minutos una vez al día",
            toneOptions = listOf("Misterio", "Emotivo", "Aventura", "Fantasía", "Terror Suave"),
            extraFieldLabel = "Público lector",
            extraFieldPlaceholder = "Ej: Jóvenes y adultos",
            systemDirective = "Escribe una historia corta inmersiva con prosa cuidada, personajes memorables, atmósfera vívida y un desenlace sorprendente."
        ),
        AiTool(
            id = "viral_hooks",
            title = "Hooks Virales y Títulos CTR",
            shortDesc = "10 ganchos de apertura y títulos magnéticos para multiplicar vistas.",
            category = ToolCategory.VIDEO,
            badge = "VIRAL",
            minPlan = PlanTier.SPARK,
            topicLabel = "Tema de tu video o publicación",
            topicPlaceholder = "Ej: Errores al empezar un canal de YouTube desde cero",
            toneOptions = listOf("Curiosidad", "Urgencia", "Polémica Sana", "Autoridad", "Beneficio Directo"),
            extraFieldLabel = "Plataforma principal",
            extraFieldPlaceholder = "Ej: YouTube y TikTok",
            systemDirective = "Crea 10 ganchos (hooks) de los primeros 3 segundos y 10 títulos optimizados para alto CTR, explicando brevemente por qué funciona psicológicamente cada bloque."
        ),
        AiTool(
            id = "ad_copywriting",
            title = "Copywriting de Ventas y Redes",
            shortDesc = "Anuncios persuasivos con fórmulas AIDA y PAS para Instagram y WhatsApp.",
            category = ToolCategory.PRODUCTIVITY,
            badge = "VENTAS",
            minPlan = PlanTier.SPARK,
            topicLabel = "Producto o servicio a vender",
            topicPlaceholder = "Ej: Curso online de edición de video con IA en 14 días",
            toneOptions = listOf("Directo / AIDA", "Empático / PAS", "Exclusivo / Lujo", "Juvenil"),
            extraFieldLabel = "Oferta o llamado a la acción",
            extraFieldPlaceholder = "Ej: 30% de descuento hoy, escribe al enlace",
            systemDirective = "Redacta 3 textos publicitarios de alta conversión usando los frameworks AIDA, PAS y Storytelling breve, listos para publicar en redes o campañas."
        ),
        AiTool(
            id = "smart_summarizer",
            title = "Resumidor Inteligente",
            shortDesc = "Condensa textos largos, apuntes o guiones en ideas clave claras.",
            category = ToolCategory.PRODUCTIVITY,
            badge = "SÍNTESIS",
            minPlan = PlanTier.SPARK,
            topicLabel = "Pega aquí el texto o tema a resumir",
            topicPlaceholder = "Pega un párrafo extenso, transcripción o documento...",
            toneOptions = listOf("Bullets Ejecutivos", "Resumen 1 Párrafo", "Mapa de Ideas", "Para Estudiar"),
            extraFieldLabel = "Nivel de detalle",
            extraFieldPlaceholder = "Ej: Máximo 5 puntos clave",
            systemDirective = "Resume el contenido proporcionado de manera precisa sin inventar datos, destacando ideas principales, conclusiones y acciones recomendadas."
        ),
        AiTool(
            id = "cultural_translator",
            title = "Traductor y Adaptador Pro",
            shortDesc = "Traduce conservando matices, modismos y el tono profesional o creativo.",
            category = ToolCategory.PRODUCTIVITY,
            badge = "IDIOMAS",
            minPlan = PlanTier.SPARK,
            topicLabel = "Texto original a traducir",
            topicPlaceholder = "Escribe o pega el texto que quieres traducir...",
            toneOptions = listOf("Inglés Natural", "Español Neutro", "Francés", "Portugués", "Japonés"),
            extraFieldLabel = "Contexto de uso",
            extraFieldPlaceholder = "Ej: Subtítulos de video o correo corporativo",
            systemDirective = "Traduce y adapta culturalmente el texto al idioma indicado en el tono seleccionado. Incluye la traducción principal y 2 alternativas de estilo."
        ),
        AiTool(
            id = "style_editor",
            title = "Corrector y Mejorador de Estilo",
            shortDesc = "Corrige ortografía, mejora fluidez y eleva la claridad de tus textos.",
            category = ToolCategory.WRITING,
            badge = "EDICIÓN",
            minPlan = PlanTier.SPARK,
            topicLabel = "Borrador a corregir y pulir",
            topicPlaceholder = "Pega tu texto borrador para mejorarlo...",
            toneOptions = listOf("Elegante", "Claro y Directo", "Académico", "Cercano", "Ejecutivo"),
            extraFieldLabel = "Qué deseas priorizar",
            extraFieldPlaceholder = "Ej: Menos repeticiones y mayor impacto",
            systemDirective = "Corrige gramática, ortografía y puntuación. Luego entrega una versión mejorada con mayor fluidez e impacto y enumera brevemente las mejoras realizadas."
        ),
        AiTool(
            id = "content_calendar",
            title = "Planificador de Ideas y Calendario",
            shortDesc = "Plan semanal de 7 contenidos combinando videos cortos, largos e imagen.",
            category = ToolCategory.VIDEO,
            badge = "ESTRATEGIA",
            minPlan = PlanTier.PRO,
            topicLabel = "Nicho o marca personal",
            topicPlaceholder = "Ej: Canal de tecnología, gadgets e inteligencia artificial",
            toneOptions = listOf("Crecimiento Rápido", "Autoridad", "Comunidad", "Lanzamiento"),
            extraFieldLabel = "Frecuencia semanal",
            extraFieldPlaceholder = "Ej: 5 shorts + 2 videos largos",
            systemDirective = "Diseña un calendario de contenido semanal completo (Lunes a Domingo) especificando formato (video corto 30-60s, video largo 2-3 min, carrusel/imagen), título, objetivo y llamado a la acción."
        ),
        AiTool(
            id = "code_assistant",
            title = "Asistente de Código y Scripts",
            shortDesc = "Genera, explica y depura código en Kotlin, Python, JS, SQL y más.",
            category = ToolCategory.PRODUCTIVITY,
            badge = "DEV IA",
            minPlan = PlanTier.PRO,
            topicLabel = "Qué programa o función necesitas",
            topicPlaceholder = "Ej: Script en Python para renombrar archivos por fecha",
            toneOptions = listOf("Kotlin / Android", "Python", "JavaScript / TS", "SQL", "Explicar Bug"),
            extraFieldLabel = "Requisitos o librerías",
            extraFieldPlaceholder = "Ej: Código limpio comentado paso a paso",
            systemDirective = "Actúa como arquitecto de software senior. Entrega código limpio, seguro, bien comentado y explica brevemente cómo funciona y cómo probarlo."
        ),
        AiTool(
            id = "study_tutor",
            title = "Tutor de Estudio y Exámenes",
            shortDesc = "Explica temas complejos fácil y genera cuestionarios de repaso.",
            category = ToolCategory.PRODUCTIVITY,
            badge = "ESTUDIO",
            minPlan = PlanTier.SPARK,
            topicLabel = "Tema o materia a dominar",
            topicPlaceholder = "Ej: Redes neuronales convolucionales o Revolución Industrial",
            toneOptions = listOf("Explicación Simple", "Nivel Universitario", "Quiz 5 Preguntas", "Analogías"),
            extraFieldLabel = "Objetivo de estudio",
            extraFieldPlaceholder = "Ej: Preparar examen de mañana",
            systemDirective = "Explica el tema con claridad pedagógica, usa ejemplos concretos y añade al final 4 preguntas de autoevaluación con sus respuestas explicadas."
        ),
        AiTool(
            id = "song_lyrics",
            title = "Compositor de Letras y Canciones",
            shortDesc = "Letras originales con verso, pre-coro, coro, puente y ritmo.",
            category = ToolCategory.CREATIVE,
            badge = "MÚSICA",
            minPlan = PlanTier.PRO,
            topicLabel = "Historia o sentimiento de la canción",
            topicPlaceholder = "Ej: Volver a empezar después de dejar la ciudad natal",
            toneOptions = listOf("Pop Moderno", "Urbano / Trap", "Balada Acústica", "Rock Indie", "Synthwave"),
            extraFieldLabel = "Tempo o idioma extra",
            extraFieldPlaceholder = "Ej: 110 BPM, estribillo pegadizo",
            systemDirective = "Compón una canción original completa etiquetando [Intro], [Verso 1], [Pre-Coro], [Coro], [Verso 2], [Puente] y [Outro], cuidando métrica y rima musical."
        ),
        AiTool(
            id = "pro_email",
            title = "Redactor de Emails Profesionales",
            shortDesc = "Correos ejecutivos, propuestas a clientes, soporte y seguimiento.",
            category = ToolCategory.PRODUCTIVITY,
            badge = "EMAIL",
            minPlan = PlanTier.SPARK,
            topicLabel = "Propósito del correo",
            topicPlaceholder = "Ej: Enviar propuesta de colaboración a una marca tecnológica",
            toneOptions = listOf("Ejecutivo Formal", "Cordial y Cercano", "Seguimiento", "Disculpa / Soporte"),
            extraFieldLabel = "Destinatario",
            extraFieldPlaceholder = "Ej: Director de Marketing",
            systemDirective = "Redacta 2 versiones de correo listas para enviar (una directa y otra más detallada), incluyendo líneas de asunto efectivas y cierre profesional."
        )
    )
}

enum class ImageAspectRatioOption(val label: String, val ratioText: String) {
    SQUARE("1:1", "Cuadrada 1:1"),
    PORTRAIT_9_16("9:16", "Vertical 9:16"),
    LANDSCAPE_16_9("16:9", "Panorámica 16:9"),
    PORTRAIT_3_4("3:4", "Retrato 3:4"),
    LANDSCAPE_4_3("4:3", "Clásica 4:3")
}

@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val planTier: String = PlanTier.FREE.id,
    val welcomeImageReady: Boolean = false,
    val welcomeImagePrompt: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class ChatSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val agentRole: String = AgentRole.GENERAL.id,
    val lastMessage: String = "",
    val messageCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class ChatMessageEntity(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sender: String = "user",
    val agentRole: String = AgentRole.GENERAL.id,
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class SavedCreation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val toolId: String = "",
    val toolTitle: String = "",
    val category: String = "",
    val promptInput: String = "",
    val outputText: String = "",
    val isFavorite: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class DocumentDesignStyle(
    val id: String,
    val title: String,
    val subtitle: String,
    val headerColorArgb: Int,
    val accentColorArgb: Int,
    val tintColorArgb: Int
) {
    CORPORATE_BLUE(
        id = "corporate_blue",
        title = "Corporativo Azul",
        subtitle = "Encabezado azul marino y acento cian",
        headerColorArgb = 0xFF0F172A.toInt(),
        accentColorArgb = 0xFF0284C7.toInt(),
        tintColorArgb = 0xFFE0F2FE.toInt()
    ),
    LUMINA_TECH(
        id = "lumina_tech",
        title = "LuminAI Moderno",
        subtitle = "Diseño editorial violeta e índigo",
        headerColorArgb = 0xFF1E1B4B.toInt(),
        accentColorArgb = 0xFF7C3AED.toInt(),
        tintColorArgb = 0xFFEDE9FE.toInt()
    ),
    EDITORIAL_GOLD(
        id = "editorial_gold",
        title = "Editorial Elegante",
        subtitle = "Carbón refinado con líneas doradas",
        headerColorArgb = 0xFF18181B.toInt(),
        accentColorArgb = 0xFFD97706.toInt(),
        tintColorArgb = 0xFFFEF3C7.toInt()
    ),
    EXECUTIVE_EMERALD(
        id = "executive_emerald",
        title = "Ejecutivo Esmeralda",
        subtitle = "Verde bosque sobrio para reportes",
        headerColorArgb = 0xFF064E3B.toInt(),
        accentColorArgb = 0xFF059669.toInt(),
        tintColorArgb = 0xFFD1FAE5.toInt()
    )
}

enum class WorkDocumentType(
    val id: String,
    val title: String,
    val placeholder: String
) {
    PROPOSAL("proposal", "Propuesta Comercial", "Ej: Propuesta de servicios de diseño web y marketing para clínica dental"),
    REPORT("report", "Informe Ejecutivo", "Ej: Informe trimestral de ventas, resultados clave y plan de mejora"),
    CONTRACT("contract", "Contrato / Acuerdo", "Ej: Contrato de prestación de servicios freelance de desarrollo móvil"),
    RESUME("resume", "Currículum (CV)", "Ej: CV de Diseñador UX/UI con 4 años de experiencia en apps móviles"),
    LETTER("letter", "Carta Formal", "Ej: Carta de presentación para solicitud de empleo o alianza comercial"),
    MANUAL("manual", "Manual o Guía", "Ej: Manual de bienvenida e inducción para nuevos colaboradores"),
    QUOTE("quote", "Cotización / Presupuesto", "Ej: Presupuesto detallado para campaña audiovisual de lanzamiento")
}

data class DocumentSection(
    val heading: String,
    val body: String,
    val bullets: List<String> = emptyList()
)

data class DesignedDocument(
    val title: String,
    val subtitle: String,
    val documentType: String,
    val authorOrCompany: String,
    val dateLabel: String,
    val executiveSummary: String,
    val sections: List<DocumentSection>,
    val footerNote: String
)
