package ar.edu.dai.robotmonitor.domain

/** Consulta auxiliar de un directorio ficticio. No autentica ni autoriza operaciones. */
interface OperatorRepository {
    suspend fun consultarOperador(): ResultadoOperador
}

sealed interface ResultadoOperador {
    data class Encontrado(
        val nombre: String,
        val usuario: String,
        val origenPublico: Boolean
    ) : ResultadoOperador

    data class Falla(val causa: FallaComunicacion) : ResultadoOperador
}
