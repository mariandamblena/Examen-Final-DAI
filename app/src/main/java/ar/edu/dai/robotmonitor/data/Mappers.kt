package ar.edu.dai.robotmonitor.data

import ar.edu.dai.robotmonitor.domain.FallaComunicacion
import ar.edu.dai.robotmonitor.domain.Robot
import ar.edu.dai.robotmonitor.local.RobotEntity
import ar.edu.dai.robotmonitor.remote.RobotDto
import retrofit2.HttpException
import java.io.IOException
import java.io.InterruptedIOException

internal fun RobotDto.toEntity() = RobotEntity(id, name, sector, battery, status, updatedAt)

internal fun RobotEntity.toDomain() = Robot(id, name, sector, battery, status, updatedAt)

/** Traduce las excepciones de red para que Retrofit y OkHttp no se conozcan fuera de esta capa. */
internal fun Exception.toFalla(): FallaComunicacion = when (this) {
    is InterruptedIOException -> FallaComunicacion.SIN_RESPUESTA // Incluye SocketTimeoutException.
    is IOException -> FallaComunicacion.SIN_CONEXION
    is HttpException -> FallaComunicacion.ERROR_DEL_SERVIDOR
    else -> FallaComunicacion.RESPUESTA_INVALIDA
}
