package ar.edu.dai.robotmonitor.data

import ar.edu.dai.robotmonitor.domain.OperatorRepository
import ar.edu.dai.robotmonitor.domain.ResultadoOperador
import ar.edu.dai.robotmonitor.mock.OperatorSource
import ar.edu.dai.robotmonitor.remote.ApiClient
import kotlinx.coroutines.CancellationException

class DefaultOperatorRepository(private val client: ApiClient) : OperatorRepository {

    override suspend fun consultarOperador(): ResultadoOperador = try {
        // El origen lo decide el JSON de configuración y se lee en cada consulta.
        val publico = client.operatorSource() == OperatorSource.PUBLIC
        val api = if (publico) client.publicOperator else client.mockOperator
        val ficha = api.consultarOperador()
        ResultadoOperador.Encontrado(ficha.name, ficha.username, publico)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        ResultadoOperador.Falla(e.toFalla())
    }
}
