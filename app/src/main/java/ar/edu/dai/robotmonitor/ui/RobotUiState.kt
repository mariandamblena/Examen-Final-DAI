package ar.edu.dai.robotmonitor.ui

import ar.edu.dai.robotmonitor.domain.EstadoSolicitud
import ar.edu.dai.robotmonitor.domain.FallaComunicacion
import ar.edu.dai.robotmonitor.domain.MotivoBloqueo
import ar.edu.dai.robotmonitor.domain.ResultadoOperador
import ar.edu.dai.robotmonitor.domain.Robot

data class RobotUiState(
    val contenido: ContenidoFlota = ContenidoFlota.CargaInicial,
    val actualizando: Boolean = false,
    val soloCriticos: Boolean = false
)

/** Situaciones excluyentes de la flota. */
sealed interface ContenidoFlota {
    data object CargaInicial : ContenidoFlota

    data class ErrorSinDatos(val causa: FallaComunicacion) : ContenidoFlota

    /** Hubo al menos una consulta exitosa. Si la última falló, [falla] avisa sin ocultar los datos. */
    sealed interface Sincronizada : ContenidoFlota {
        val sincronizadaEn: Long
        val falla: FallaComunicacion?
    }

    data class VaciaConfirmada(
        override val sincronizadaEn: Long,
        override val falla: FallaComunicacion?
    ) : Sincronizada

    data class ConDatos(
        override val sincronizadaEn: Long,
        override val falla: FallaComunicacion?,
        val visibles: List<RobotItem>,
        val total: Int
    ) : Sincronizada
}

data class RobotItem(
    val robot: Robot,
    val antiguedadSegundos: Long,
    val motivosBloqueo: List<MotivoBloqueo>,
    val solicitud: EstadoSolicitud?
)

data class OperadorUiState(
    val consultando: Boolean = false,
    val resultado: ResultadoOperador? = null
)
