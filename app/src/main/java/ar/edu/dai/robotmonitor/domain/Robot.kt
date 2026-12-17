package ar.edu.dai.robotmonitor.domain

const val BATERIA_MINIMA = 20
const val ANTIGUEDAD_MAXIMA_MS = 30_000L

private const val ESTADO_DISPONIBLE = "IDLE"
private const val ESTADO_ERROR = "ERROR"

data class Robot(
    val id: String,
    val name: String,
    val sector: String,
    val battery: Int,
    val status: String,
    val updatedAt: Long
) {
    val esCritico: Boolean
        get() = status == ESTADO_ERROR || battery < BATERIA_MINIMA

    fun antiguedadMs(ahora: Long): Long = ahora - updatedAt
}

enum class MotivoBloqueo { SOLICITUD_EN_CURSO, NO_DISPONIBLE, BATERIA_BAJA, TELEMETRIA_VENCIDA }

/**
 * Única definición de las cuatro condiciones para solicitar una operación. La usan la pantalla,
 * para habilitar el botón y explicar el motivo, y el ViewModel, al procesar la acción.
 * Una lista vacía significa que se puede solicitar.
 */
fun Robot.motivosBloqueo(ahora: Long, solicitudEnCurso: Boolean): List<MotivoBloqueo> = buildList {
    if (solicitudEnCurso) add(MotivoBloqueo.SOLICITUD_EN_CURSO)
    if (status != ESTADO_DISPONIBLE) add(MotivoBloqueo.NO_DISPONIBLE)
    if (battery < BATERIA_MINIMA) add(MotivoBloqueo.BATERIA_BAJA)
    if (antiguedadMs(ahora) > ANTIGUEDAD_MAXIMA_MS) add(MotivoBloqueo.TELEMETRIA_VENCIDA)
}
