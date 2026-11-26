package com.example.data

import android.util.Log
import com.example.model.CharacterRelationship
import com.example.model.CharacterSheet
import com.example.model.SeasonArcPhase
import com.example.model.SeriesBible
import com.example.model.StudioBrief
import com.example.model.StudioDialogueLine
import com.example.model.StudioEpisodeDraft
import com.example.model.StudioProject
import com.example.model.StudioScene
import com.example.model.StudioSerialization
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable

private const val TAG = "ChispaAiStudio"
private const val MODEL_NAME = "gemini-3.8-flash"
private const val AI_TIMEOUT_MS = 60_000L

@Serializable
data class AiSeriesBlueprintResult(
    val commercialTitle: String = "",
    val concept: String = "",
    val synopsis: String = "",
    val narrativeHook: String = "",
    val mainConflict: String = "",
    val castSummary: String = "",
    val characters: List<CharacterSheet> = emptyList(),
    val relationships: List<CharacterRelationship> = emptyList(),
    val locations: List<String> = emptyList(),
    val chronology: List<String> = emptyList(),
    val keyEvents: List<String> = emptyList(),
    val secrets: List<String> = emptyList(),
    val pendingPlotThreads: List<String> = emptyList(),
    val seasonStructure: List<SeasonArcPhase> = emptyList(),
    val episodeOne: AiGeneratedEpisodeResult = AiGeneratedEpisodeResult()
)

@Serializable
data class AiGeneratedEpisodeResult(
    val episodeNumber: Int = 1,
    val title: String = "",
    val synopsis: String = "",
    val openingHook: String = "",
    val cliffhanger: String = "",
    val durationSeconds: Int = 90,
    val scenes: List<StudioScene> = emptyList(),
    val newBibleEvent: String = "",
    val newPendingThread: String = ""
)

class ChispaAiGenerator {

    private val sceneSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "sceneNumber" to Schema.integer("Número secuencial de escena"),
                "charactersPresent" to Schema.array(Schema.string(), "Personajes en escena"),
                "location" to Schema.string("Localización exacta"),
                "visualDescription" to Schema.string("Descripción visual y acción narrativa"),
                "dialogues" to Schema.array(
                    Schema.obj(
                        properties = mapOf(
                            "speaker" to Schema.string("Nombre del personaje"),
                            "speakerColorKey" to Schema.enumeration(
                                listOf("elena", "mateo", "valeria", "hector", "narrator"),
                                "Clave de color del personaje"
                            ),
                            "text" to Schema.string("Diálogo completo dramático"),
                            "emotion" to Schema.string("Tono o emoción de interpretación")
                        )
                    ),
                    "Líneas de diálogo"
                ),
                "estimatedSeconds" to Schema.integer("Duración estimada en segundos"),
                "shotType" to Schema.string("Tipo de plano cinematográfico vertical 9:16"),
                "cameraMovement" to Schema.string("Movimiento de cámara"),
                "musicAndAmbiance" to Schema.string("Música y sonido ambiente"),
                "visualPrompt" to Schema.string("Prompt visual detallado en inglés para generación de imagen/vídeo 9:16"),
                "audioPrompt" to Schema.string("Prompt de voz/música para producción")
            )
        )
    }

    private val episodeSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "episodeNumber" to Schema.integer("Número del episodio"),
                "title" to Schema.string("Título comercial del episodio"),
                "synopsis" to Schema.string("Sinopsis del episodio"),
                "openingHook" to Schema.string("Gancho narrativo potente para los primeros 5 segundos"),
                "cliffhanger" to Schema.string("Final impactante que obligue a ver el siguiente episodio"),
                "durationSeconds" to Schema.integer("Duración total estimada en segundos"),
                "scenes" to Schema.array(sceneSchema, "Escenas completas listas para rodaje/IA"),
                "newBibleEvent" to Schema.string("Evento canon añadido a la Biblia de la serie"),
                "newPendingThread" to Schema.string("Nueva trama abierta o secreto pendiente")
            ),
            optionalProperties = listOf("newBibleEvent", "newPendingThread")
        )
    }

    private val blueprintSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "commercialTitle" to Schema.string("Título comercial potente"),
                "concept" to Schema.string("Concepto original de la serie"),
                "synopsis" to Schema.string("Sinopsis general comercial"),
                "narrativeHook" to Schema.string("Gancho narrativo principal de la serie"),
                "mainConflict" to Schema.string("Conflicto central entre protagonista y antagonistas"),
                "castSummary" to Schema.string("Reparto principal resumido en una línea"),
                "characters" to Schema.array(
                    Schema.obj(
                        properties = mapOf(
                            "name" to Schema.string(),
                            "role" to Schema.string(),
                            "appearance" to Schema.string(),
                            "personality" to Schema.string(),
                            "secret" to Schema.string(),
                            "arc" to Schema.string(),
                            "colorKey" to Schema.enumeration(listOf("elena", "mateo", "valeria", "hector", "narrator"))
                        )
                    )
                ),
                "relationships" to Schema.array(
                    Schema.obj(
                        properties = mapOf(
                            "from" to Schema.string(),
                            "to" to Schema.string(),
                            "dynamic" to Schema.string(),
                            "tension" to Schema.string()
                        )
                    )
                ),
                "locations" to Schema.array(Schema.string()),
                "chronology" to Schema.array(Schema.string()),
                "keyEvents" to Schema.array(Schema.string()),
                "secrets" to Schema.array(Schema.string()),
                "pendingPlotThreads" to Schema.array(Schema.string()),
                "seasonStructure" to Schema.array(
                    Schema.obj(
                        properties = mapOf(
                            "phaseTitle" to Schema.string(),
                            "episodeRange" to Schema.string(),
                            "goal" to Schema.string(),
                            "climaxTwist" to Schema.string()
                        )
                    )
                ),
                "episodeOne" to episodeSchema
            )
        )
    }

    private val blueprintModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = blueprintSchema
            }
        )
    }

    private val episodeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = episodeSchema
            }
        )
    }

    private val sceneModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = sceneSchema
            }
        )
    }

    suspend fun generateSeriesBlueprint(brief: StudioBrief): Result<AiSeriesBlueprintResult> {
        val prompt = buildString {
            appendLine("Eres el Showrunner y Guionista Jefe de CHISPA, una plataforma líder de microdramas verticales 9:16 al estilo DramaBox / ReelShort.")
            appendLine("Idioma de salida: ${brief.language}. Mercado objetivo: ${brief.countryMarket}.")
            if (brief.simpleIdeaMode) {
                appendLine("MODO IDEA RÁPIDA: El propietario solo dio esta idea base:")
                appendLine("\"${brief.mainIdea.ifBlank { brief.provisionalTitle }}\"")
                appendLine("Desarrolla todo lo demás con nivel comercial profesional.")
            } else {
                appendLine("BRIEF COMPLETO DEL PROPIETARIO:")
                appendLine("- Nombre provisional: ${brief.provisionalTitle}")
                appendLine("- Género: ${brief.genre}")
                appendLine("- Público objetivo: ${brief.targetAudience}")
                appendLine("- Episodios planificados: ${brief.plannedEpisodes}")
                appendLine("- Duración aproximada por episodio: ${brief.episodeDurationSeconds} segundos")
                appendLine("- Estilo visual: ${brief.visualStyle}")
                appendLine("- Tipo de historia: ${brief.storyType}")
                appendLine("- Personajes principales sugeridos: ${brief.mainCharacters}")
                appendLine("- Nivel de intensidad dramática: ${brief.dramaticIntensity}")
                appendLine("- Final deseado: ${brief.desiredEnding}")
                if (brief.mainIdea.isNotBlank()) {
                    appendLine("- Idea adicional: ${brief.mainIdea}")
                }
            }
            appendLine("REGLAS CRÍTICAS:")
            appendLine("1. Diseña la Biblia completa (personajes memorables, secretos, relaciones, lugares, cronología, arco completo de temporada en 3-4 bloques).")
            appendLine("2. Escribe el guion completo del Episodio 1 dividido en 3 o 4 escenas verticales 9:16 listas para producir.")
            appendLine("3. El Episodio 1 DEBE abrir con un gancho impactante en los primeros 5 segundos y terminar con un cliffhanger adictivo.")
            appendLine("4. Cada escena debe incluir tipo de plano, movimiento de cámara, música/ambiente y un visualPrompt detallado en inglés para generación 9:16.")
        }
        return runStructuredCall(prompt) { text ->
            StudioSerialization.json.decodeFromString<AiSeriesBlueprintResult>(text)
        }
    }

    suspend fun generateNextEpisodeScript(
        project: StudioProject,
        bible: SeriesBible,
        episodeNumber: Int,
        previousEpisodes: List<StudioEpisodeDraft>,
        directorNotes: String
    ): Result<AiGeneratedEpisodeResult> {
        val bibleJson = StudioSerialization.encodeBible(bible)
        val recentHistory = previousEpisodes
            .sortedBy { it.episodeNumber }
            .takeLast(5)
            .joinToString("\n") { ep ->
                "Ep.${ep.episodeNumber} «${ep.title}»: ${ep.synopsis} | Cliffhanger: ${ep.cliffhanger}"
            }
        val prompt = buildString {
            appendLine("Eres guionista jefe de microdramas verticales 9:16 para la serie «${project.title}» (${project.genre}).")
            appendLine("Idioma: ${project.language}. Duración objetivo: ${project.episodeDurationSeconds}s. Estilo visual: ${project.visualStyle}.")
            appendLine("CONSULTA OBLIGATORIA DE LA BIBLIA DE LA SERIE (respetar coherencia estricta sin contradicciones):")
            appendLine(bibleJson.take(12000))
            if (recentHistory.isNotBlank()) {
                appendLine("\nEPISODIOS ANTERIORES:")
                appendLine(recentHistory)
            }
            appendLine("\nTAREA: Escribe el guion completo del EPISODIO $episodeNumber de ${project.plannedEpisodes}.")
            if (directorNotes.isNotBlank()) {
                appendLine("INDICACIONES DEL DIRECTOR/PROPIETARIO: $directorNotes")
            }
            appendLine("REQUISITOS: Comienza resolviendo o escalando el cliffhanger anterior en los primeros 5 segundos, mantén fidelidad total a personajes/secretos de la Biblia, incluye diálogos completos, cámara, música y visualPrompts 9:16, y cierra con un nuevo cliffhanger explosivo.")
        }
        return runEpisodeCall(prompt)
    }

    suspend fun regenerateScene(
        project: StudioProject,
        bible: SeriesBible,
        episode: StudioEpisodeDraft,
        sceneNumber: Int,
        instruction: String
    ): Result<StudioScene> {
        val currentScenes = StudioSerialization.decodeScenes(episode.scenesJson)
        val targetScene = currentScenes.firstOrNull { it.sceneNumber == sceneNumber }
        val prompt = buildString {
            appendLine("Reescribe ÚNICAMENTE la Escena $sceneNumber del Episodio ${episode.episodeNumber} («${episode.title}») de «${project.title}» (${project.genre}).")
            appendLine("Biblia narrativa a respetar:")
            appendLine(StudioSerialization.encodeBible(bible).take(9000))
            appendLine("Escena actual: ${targetScene?.visualDescription.orEmpty()}")
            appendLine("Instrucción del propietario: ${instruction.ifBlank { "Hazla más intensa, visualmente cinematográfica 9:16 y con diálogos más afilados." }}")
            appendLine("Mantén sceneNumber = $sceneNumber y coherencia con el resto del episodio.")
        }
        return runSceneCall(prompt)
    }

    suspend fun rewriteEpisodeConflictOrEnding(
        project: StudioProject,
        bible: SeriesBible,
        episode: StudioEpisodeDraft,
        instruction: String
    ): Result<AiGeneratedEpisodeResult> {
        val prompt = buildString {
            appendLine("Reescribe el Episodio ${episode.episodeNumber} («${episode.title}») de «${project.title}» aplicando este cambio creativo solicitado explícitamente por el propietario:")
            appendLine("\"$instruction\"")
            appendLine("Sinopsis actual: ${episode.synopsis}")
            appendLine("Cliffhanger actual: ${episode.cliffhanger}")
            appendLine("Biblia narrativa a respetar:")
            appendLine(StudioSerialization.encodeBible(bible).take(9000))
            appendLine("Devuelve episodeNumber = ${episode.episodeNumber} con todas sus escenas, diálogos, planos, visualPrompts y nuevo cliffhanger.")
        }
        return runEpisodeCall(prompt)
    }

    private suspend inline fun <reified T> runStructuredCall(
        prompt: String,
        crossinline parser: (String) -> T
    ): Result<T> {
        return try {
            val response = withTimeout(AI_TIMEOUT_MS) {
                blueprintModel.generateContent(prompt)
            }
            val text = response.text?.takeIf { it.isNotBlank() }
                ?: return Result.failure(IllegalStateException("Gemini AI devolvió una respuesta vacía."))
            Result.success(parser(text))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI blueprint generation timed out", e)
            Result.failure(IllegalStateException("La IA superó el tiempo límite de 60 segundos. Reinténtalo."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI blueprint generation failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Error en Firebase AI Logic."))
        }
    }

    private suspend fun runEpisodeCall(prompt: String): Result<AiGeneratedEpisodeResult> {
        return try {
            val response = withTimeout(AI_TIMEOUT_MS) {
                episodeModel.generateContent(prompt)
            }
            val text = response.text?.takeIf { it.isNotBlank() }
                ?: return Result.failure(IllegalStateException("Gemini AI devolvió una respuesta vacía para el episodio."))
            Result.success(StudioSerialization.json.decodeFromString<AiGeneratedEpisodeResult>(text))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI episode generation timed out", e)
            Result.failure(IllegalStateException("La generación de guion superó los 60 segundos. Reinténtalo."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI episode generation failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Error al generar episodio con IA."))
        }
    }

    private suspend fun runSceneCall(prompt: String): Result<StudioScene> {
        return try {
            val response = withTimeout(AI_TIMEOUT_MS) {
                sceneModel.generateContent(prompt)
            }
            val text = response.text?.takeIf { it.isNotBlank() }
                ?: return Result.failure(IllegalStateException("Gemini AI devolvió una escena vacía."))
            Result.success(StudioSerialization.json.decodeFromString<StudioScene>(text))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI scene regeneration timed out", e)
            Result.failure(IllegalStateException("La regeneración de escena superó los 60 segundos."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI scene regeneration failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Error al regenerar escena con IA."))
        }
    }
}
