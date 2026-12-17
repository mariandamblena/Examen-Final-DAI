package ar.edu.dai.robotmonitor.domain

import kotlinx.coroutines.flow.Flow

/** Contrato de la flota. Quien lo usa no sabe si los datos vienen de Room o de Retrofit. */
interface RobotRepository {
    /** Última flota válida guardada en el dispositivo; emite de nuevo cada vez que cambia. */
    fun observarFlota(): Flow<Flota>

    /** Pide la flota completa al servidor y, solo si la respuesta es válida, reemplaza la guardada. */
    suspend fun actualizarFlota(): ResultadoConsulta

    /** Envía una única solicitud, sin reintentos. */
    suspend fun solicitarOperacion(id: String): EstadoSolicitud.Resultado
}

/**
 * [sincronizadaEn] es null si nunca hubo una consulta exitosa. Permite distinguir
 * "todavía no hay datos" de "el servidor confirmó que la flota está vacía".
 */
data class Flota(val robots: List<Robot>, val sincronizadaEn: Long?)

enum class FallaComunicacion { SIN_RESPUESTA, SIN_CONEXION, ERROR_DEL_SERVIDOR, RESPUESTA_INVALIDA }

sealed interface ResultadoConsulta {
    data object Exito : ResultadoConsulta
    data class Falla(val causa: FallaComunicacion) : ResultadoConsulta
}

sealed interface EstadoSolicitud {
    data object EnCurso : EstadoSolicitud

    sealed interface Resultado : EstadoSolicitud

    /** El gateway aceptó la solicitud. No demuestra que el robot la haya ejecutado. */
    data class Aceptada(val detalle: String) : Resultado

    data class Rechazada(val detalle: String) : Resultado

    /** Falló la comunicación: la solicitud pudo haber llegado o no. */
    data object Desconocida : Resultado
}
