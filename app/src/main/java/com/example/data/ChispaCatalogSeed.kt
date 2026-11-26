package com.example.data

import com.example.model.Episode
import com.example.model.Series
import com.example.model.SubtitleCue
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object ChispaCatalogSeed {
    private val json = Json { ignoreUnknownKeys = true }

    const val SERIES_CENIZAS_ID = "series_cenizas"
    const val SERIES_MARIDO_ID = "series_marido_millonario"
    const val SERIES_NUERA_ID = "series_venganza_nuera"

    val defaultSeries: List<Series> = listOf(
        Series(
            id = SERIES_CENIZAS_ID,
            title = "Cenizas de un Secreto",
            description = "Tras el incendio de la torre Valmont, Elena descubre que el heredero que la despidió oculta la verdadera causa del siniestro. Diez episodios de traición, alianzas prohibidas y verdades al límite.",
            posterUrl = "",
            posterKey = "img_poster_cenizas",
            category = "Drama y Suspense",
            castSummary = "Elena Vargas · Mateo Valmont · Valeria Montes · Don Héctor Valmont",
            freeEpisodesCount = 9L,
            tags = listOf("Drama", "Suspense", "Traición", "Millonarios"),
            status = "published",
            visibility = "public",
            episodeCount = 10L,
            popularityScore = 9840L,
            featuredRank = 1L
        ),
        Series(
            id = SERIES_MARIDO_ID,
            title = "Mi marido secreto es millonario",
            description = "Un matrimonio de conveniencia para salvar la clínica familiar esconde al magnate más discreto de Madrid. Serie en producción — estreno próximo en CHISPA.",
            posterUrl = "",
            posterKey = "img_poster_marido_millonario",
            category = "Romance Corporativo",
            castSummary = "Lucía Navarro · Alejandro Serrano · Beatriz Cortázar",
            freeEpisodesCount = 3L,
            tags = listOf("Romance", "Millonarios", "Drama", "Historias familiares"),
            status = "coming_soon",
            visibility = "public",
            episodeCount = 0L,
            popularityScore = 7620L,
            featuredRank = 2L
        ),
        Series(
            id = SERIES_NUERA_ID,
            title = "La venganza de la nuera",
            description = "Humillada durante cinco años por el clan Santamaría, Sofía regresa convertida en la socia mayoritaria que puede arruinarlos en una sola junta. Próximamente.",
            posterUrl = "",
            posterKey = "img_poster_venganza_nuera",
            category = "Venganza y Lujo",
            castSummary = "Sofía Mendoza · Rodrigo Santamaría · Carmen Del Valle",
            freeEpisodesCount = 3L,
            tags = listOf("Venganza", "Traición", "Millonarios", "Historias familiares"),
            status = "coming_soon",
            visibility = "public",
            episodeCount = 0L,
            popularityScore = 6950L,
            featuredRank = 3L
        )
    )

    private fun cues(vararg items: SubtitleCue): String = json.encodeToString(items.toList())

    val defaultEpisodes: List<Episode> = listOf(
        Episode(
            id = "cenizas_ep_01",
            seriesId = SERIES_CENIZAS_ID,
            episodeNumber = 1L,
            title = "Contrato bajo la lluvia",
            description = "Elena irrumpe en el ático de Mateo Valmont con una carpeta sellada y una acusación que puede hundir el consejo.",
            videoUrl = "",
            durationSeconds = 90L,
            premium = false,
            status = "pending_video",
            visibility = "public",
            subtitlesJson = cues(
                SubtitleCue(0, 14, "Narrador", "narrator", "Escena 1 · Ático Torre Valmont, 23:40", "La lluvia golpea los ventanales mientras las sirenas aún resuenan tres calles más abajo."),
                SubtitleCue(14, 30, "Elena", "elena", "Escena 1 · Confrontación", "No fue un cortocircuito, Mateo. La alarma de la planta doce fue desactivada diez minutos antes."),
                SubtitleCue(30, 48, "Mateo", "mateo", "Escena 2 · El despacho", "¿Y vienes aquí sin abogados a acusar al único hombre que todavía firma tu nómina?"),
                SubtitleCue(48, 68, "Elena", "elena", "Escena 2 · La prueba", "Mi hermano estaba en ese archivo. Si no abres la caja fuerte esta noche, mañana esto sale en prensa."),
                SubtitleCue(68, 90, "Mateo", "mateo", "Escena 3 · Pacto inesperado", "Cierra la puerta. Hay alguien escuchando en el pasillo y ninguno de los dos saldrá ileso.")
            )
        ),
        Episode(
            id = "cenizas_ep_02",
            seriesId = SERIES_CENIZAS_ID,
            episodeNumber = 2L,
            title = "El código de la planta doce",
            description = "Una grabación de seguridad borrada a medias señala a alguien dentro del propio círculo familiar.",
            videoUrl = "",
            durationSeconds = 85L,
            premium = false,
            status = "pending_video",
            visibility = "public",
            subtitlesJson = cues(
                SubtitleCue(0, 18, "Valeria", "valeria", "Escena 1 · Vestíbulo privado", "Mateo, ¿por qué sigue esa becaria dentro de tu oficina a medianoche?"),
                SubtitleCue(18, 38, "Mateo", "mateo", "Escena 1 · Tensión", "Elena está revisando las pólizas de seguro antes de la auditoría de mañana."),
                SubtitleCue(38, 60, "Elena", "elena", "Escena 2 · Servidor auxiliar", "El registro biométrico no miente: alguien usó la tarjeta maestra de Don Héctor."),
                SubtitleCue(60, 85, "Narrador", "narrator", "Escena 3 · Corte de energía", "Las luces del piso entero caen de golpe; solo la pantalla del portátil ilumina la contraseña.")
            )
        ),
        Episode(
            id = "cenizas_ep_03",
            seriesId = SERIES_CENIZAS_ID,
            episodeNumber = 3L,
            title = "Invitación sin remitente",
            description = "Valeria organiza una gala benéfica para desviar la atención mientras Elena recibe un sobre negro.",
            videoUrl = "",
            durationSeconds = 92L,
            premium = false,
            status = "pending_video",
            visibility = "public",
            subtitlesJson = cues(
                SubtitleCue(0, 20, "Valeria", "valeria", "Escena 1 · Salón Dorado", "Esta noche sonreímos para las cámaras. Mañana nadie recordará el incendio."),
                SubtitleCue(20, 44, "Elena", "elena", "Escena 2 · Terraza sur", "Alguien dejó esta llave en mi bolso con una nota: 'Pregunta por el ala oeste'."),
                SubtitleCue(44, 68, "Mateo", "mateo", "Escena 2 · Advertencia", "No bajes al sótano sola. Ese sobre lleva el sello antiguo de mi padre."),
                SubtitleCue(68, 92, "Don Héctor", "hector", "Escena 3 · Entrada sorpresa", "Qué agradable veros tan unidos... justo antes de la votación.")
            )
        ),
        Episode(
            id = "cenizas_ep_04",
            seriesId = SERIES_CENIZAS_ID,
            episodeNumber = 4L,
            title = "Huellas en el cristal",
            description = "Un testigo desaparecido contacta con Elena desde la estación y exige un intercambio en treinta minutos.",
            videoUrl = "",
            durationSeconds = 95L,
            premium = false,
            status = "pending_video",
            visibility = "public",
            subtitlesJson = cues(
                SubtitleCue(0, 22, "Elena", "elena", "Escena 1 · Aparcamiento subterráneo", "Mateo, si arrancas ahora llegamos al andén cuatro antes que los guardias de tu tío."),
                SubtitleCue(22, 46, "Mateo", "mateo", "Escena 1 · En marcha", "Sube. Pero si es una trampa, esta vez no me quedo mirando desde fuera."),
                SubtitleCue(46, 72, "Narrador", "narrator", "Escena 2 · Estación Norte", "Un tren nocturno cruza la vía y en el reflejo del cristal aparece una figura conocida."),
                SubtitleCue(72, 95, "Elena", "elena", "Escena 3 · El encuentro", "Ese hombre lleva el reloj de mi hermano.")
            )
        ),
        Episode(
            id = "cenizas_ep_05",
            seriesId = SERIES_CENIZAS_ID,
            episodeNumber = 5L,
            title = "Mitad de la verdad",
            description = "El testigo revela que el incendio ocultaba una transferencia millonaria a una cuenta fantasma.",
            videoUrl = "",
            durationSeconds = 100L,
            premium = false,
            status = "pending_video",
            visibility = "public",
            subtitlesJson = cues(
                SubtitleCue(0, 25, "Don Héctor", "hector", "Escena 1 · Llamada cifrada", "Tenéis hasta el amanecer para recuperar ese disco duro."),
                SubtitleCue(25, 52, "Elena", "elena", "Escena 2 · Hotel Mirador", "Doce millones desviados el mismo día en que cerraron la planta de archivos."),
                SubtitleCue(52, 76, "Mateo", "mateo", "Escena 2 · Confesión", "Mi firma aparece en la orden... pero yo estaba en Zúrich cuando se autorizó."),
                SubtitleCue(76, 100, "Valeria", "valeria", "Escena 3 · Golpe en la puerta", "Abrid. La policía financiera ya tiene una orden de registro.")
            )
        ),
        Episode(
            id = "cenizas_ep_06",
            seriesId = SERIES_CENIZAS_ID,
            episodeNumber = 6L,
            title = "Alianza bajo sospecha",
            description = "Mateo entrega su despacho a la inspección para proteger a Elena, desatando la furia del consejo.",
            videoUrl = "",
            durationSeconds = 88L,
            premium = false,
            status = "pending_video",
            visibility = "public",
            subtitlesJson = cues(
                SubtitleCue(0, 22, "Valeria", "valeria", "Escena 1 · Sala de juntas", "¿Has perdido el juicio, Mateo? Acabas de abrirles la puerta a nuestros rivales."),
                SubtitleCue(22, 45, "Mateo", "mateo", "Escena 1 · Firmeza", "Si nadie tiene nada que ocultar, nadie debería temer una auditoría."),
                SubtitleCue(45, 68, "Elena", "elena", "Escena 2 · Pasillo oeste", "Gracias por cubrirme. Pero encontré un segundo contrato con tus iniciales."),
                SubtitleCue(68, 88, "Narrador", "narrator", "Escena 3 · Silencio", "La confianza recién construida vuelve a pender de un hilo.")
            )
        ),
        Episode(
            id = "cenizas_ep_07",
            seriesId = SERIES_CENIZAS_ID,
            episodeNumber = 7L,
            title = "El nombre en el acta",
            description = "Un perito independiente reconstruye la firma digital y apunta directamente hacia Valeria.",
            videoUrl = "",
            durationSeconds = 94L,
            premium = false,
            status = "pending_video",
            visibility = "public",
            subtitlesJson = cues(
                SubtitleCue(0, 24, "Elena", "elena", "Escena 1 · Laboratorio forense", "La dirección IP no salió de Zúrich. Salió del apartamento privado de Valeria."),
                SubtitleCue(24, 48, "Mateo", "mateo", "Escena 2 · Desengaño", "Crecimos juntos. No quiero creer que me usó como coartada."),
                SubtitleCue(48, 72, "Valeria", "valeria", "Escena 3 · Azotea", "Todo lo hice para evitar que Don Héctor vendiera la empresa por piezas."),
                SubtitleCue(72, 94, "Elena", "elena", "Escena 3 · Últimatum", "No era tu empresa, Valeria. Y mi hermano casi muere ahí dentro.")
            )
        ),
        Episode(
            id = "cenizas_ep_08",
            seriesId = SERIES_CENIZAS_ID,
            episodeNumber = 8L,
            title = "La noche del apagón",
            description = "Mientras la ciudad sufre un corte eléctrico en el distrito financiero, alguien intenta destruir las copias originales.",
            videoUrl = "",
            durationSeconds = 96L,
            premium = false,
            status = "pending_video",
            visibility = "public",
            subtitlesJson = cues(
                SubtitleCue(0, 24, "Narrador", "narrator", "Escena 1 · Distrito Financiero, 22:15", "Las torres del paseo quedan a oscuras; las luces de emergencia tiñen el pasillo de rojo."),
                SubtitleCue(24, 48, "Mateo", "mateo", "Escena 1 · Escaleras de servicio", "Elena, quédate detrás de mí. Están en la cámara acorazada."),
                SubtitleCue(48, 74, "Don Héctor", "hector", "Escena 2 · Cámara B", "Llegáis tarde, sobrino. El pasado siempre termina ardiendo."),
                SubtitleCue(74, 96, "Elena", "elena", "Escena 3 · Respaldo en la nube", "Te equivocas. Esta vez hicimos copia antes de entrar.")
            )
        ),
        Episode(
            id = "cenizas_ep_09",
            seriesId = SERIES_CENIZAS_ID,
            episodeNumber = 9L,
            title = "La llave de la caja fuerte",
            description = "Elena accede a la bóveda principal y descubre la carta que explica por qué Mateo guardó silencio durante años.",
            videoUrl = "",
            durationSeconds = 105L,
            premium = false,
            status = "pending_video",
            visibility = "public",
            subtitlesJson = cues(
                SubtitleCue(0, 24, "Elena", "elena", "Escena 1 · Cámara acorazada", "La combinación no es una fecha... es el número de expediente del hospital."),
                SubtitleCue(24, 50, "Mateo", "mateo", "Escena 1 · La verdad", "Hace tres años tu hermano me entregó esa llave antes de desaparecer."),
                SubtitleCue(50, 78, "Elena", "elena", "Escena 2 · El sobre sellado", "Él firmó como testigo protegido... estaba vivo todo este tiempo."),
                SubtitleCue(78, 105, "Narrador", "narrator", "Escena 3 · Rumbo al final", "Con la última prueba en la mano, la junta extraordinaria comienza en menos de una hora.")
            )
        ),
        Episode(
            id = "cenizas_ep_10",
            seriesId = SERIES_CENIZAS_ID,
            episodeNumber = 10L,
            title = "Juicio ante el consejo",
            description = "Final de temporada: Elena y Mateo presentan las pruebas definitivas frente a toda la junta directiva.",
            videoUrl = "",
            durationSeconds = 120L,
            premium = true,
            status = "pending_video",
            visibility = "public",
            subtitlesJson = cues(
                SubtitleCue(0, 26, "Don Héctor", "hector", "Escena 1 · Gran Auditorio", "Declaro abierta la sesión. Nadie entra sin autorización de presidencia."),
                SubtitleCue(26, 54, "Mateo", "mateo", "Escena 2 · Irrupción", "Entonces empieza por explicar estas transferencias frente a los accionistas."),
                SubtitleCue(54, 86, "Elena", "elena", "Escena 2 · El veredicto", "La policía económica acaba de validar la cadena de custodia. Se acabó el silencio."),
                SubtitleCue(86, 120, "Narrador", "narrator", "Escena 3 · Epílogo", "Cuando las puertas del edificio se abren al amanecer, una nueva etapa empieza entre las cenizas.")
            )
        )
    )

    fun parseCues(subtitlesJson: String): List<SubtitleCue> {
        if (subtitlesJson.isBlank()) return emptyList()
        return try {
            json.decodeFromString<List<SubtitleCue>>(subtitlesJson)
        } catch (_: Exception) {
            emptyList()
        }
    }
}
