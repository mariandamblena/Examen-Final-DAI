package ar.edu.dai.robotmonitor.data

import ar.edu.dai.robotmonitor.domain.EstadoSolicitud
import ar.edu.dai.robotmonitor.domain.Flota
import ar.edu.dai.robotmonitor.domain.ResultadoConsulta
import ar.edu.dai.robotmonitor.domain.RobotRepository
import ar.edu.dai.robotmonitor.local.RobotDao
import ar.edu.dai.robotmonitor.remote.RobotApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class DefaultRobotRepository(
    private val api: RobotApi,
    private val dao: RobotDao,
    private val ahora: () -> Long = System::currentTimeMillis
) : RobotRepository {

    override fun observarFlota(): Flow<Flota> = dao.observarFlota().map { filas ->
        Flota(
            robots = filas.mapNotNull { it.robot?.toDomain() },
            sincronizadaEn = filas.firstOrNull()?.sincronizadaEn
        )
    }

    override suspend fun actualizarFlota(): ResultadoConsulta = try {
        // Room se toca recién cuando la respuesta completa llegó y se pudo convertir:
        // cualquier falla anterior deja intacta la última información válida.
        val robots = api.obtenerRobots().map { it.toEntity() }
        dao.reemplazarFlota(robots, ahora())
        ResultadoConsulta.Exito
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        ResultadoConsulta.Falla(e.toFalla())
    }

    override suspend fun solicitarOperacion(id: String): EstadoSolicitud.Resultado = try {
        val respuesta = api.solicitarOperacion(id)
        if (respuesta.accepted) EstadoSolicitud.Aceptada(respuesta.detail)
        else EstadoSolicitud.Rechazada(respuesta.detail)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // Sin una respuesta explícita no se puede afirmar que fue rechazada.
        EstadoSolicitud.Desconocida
    }
}
