package ar.edu.dai.robotmonitor.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ar.edu.dai.robotmonitor.RobotMonitorApp
import ar.edu.dai.robotmonitor.domain.EstadoSolicitud
import ar.edu.dai.robotmonitor.domain.FallaComunicacion
import ar.edu.dai.robotmonitor.domain.Flota
import ar.edu.dai.robotmonitor.domain.OperatorRepository
import ar.edu.dai.robotmonitor.domain.ResultadoConsulta
import ar.edu.dai.robotmonitor.domain.Robot
import ar.edu.dai.robotmonitor.domain.RobotRepository
import ar.edu.dai.robotmonitor.domain.motivosBloqueo
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class RobotViewModel(
    private val robotRepository: RobotRepository,
    private val operatorRepository: OperatorRepository,
    private val savedState: SavedStateHandle,
    private val ahora: () -> Long = System::currentTimeMillis
) : ViewModel() {

    private data class Consulta(val enCurso: Boolean = false, val falla: FallaComunicacion? = null)
    private data class Filtro(val texto: String, val soloCriticos: Boolean)

    /** null hasta la primera lectura de Room. */
    private val flota: StateFlow<Flota?> = robotRepository.observarFlota()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(ESPERA_SIN_UI_MS), null)

    private val consulta = MutableStateFlow(Consulta())
    private val solicitudes = MutableStateFlow<Map<String, EstadoSolicitud>>(emptyMap())

    /** Se expone aparte de [uiState] para que el campo de texto refleje cada tecla sin demora. */
    val busqueda: StateFlow<String> = savedState.getStateFlow(CLAVE_BUSQUEDA, "")
    private val soloCriticos = savedState.getStateFlow(CLAVE_SOLO_CRITICOS, false)

    /** La antigüedad crece aunque no lleguen datos, por eso el estado se recalcula cada segundo. */
    private val reloj = flow {
        while (true) {
            emit(ahora())
            delay(1_000)
        }
    }

    val uiState: StateFlow<RobotUiState> = combine(
        flota, consulta, combine(busqueda, soloCriticos, ::Filtro), solicitudes, reloj
    ) { flota, consulta, filtro, solicitudes, instante ->
        RobotUiState(
            contenido = contenido(flota, consulta.falla, filtro, solicitudes, instante),
            actualizando = consulta.enCurso,
            soloCriticos = filtro.soloCriticos
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(ESPERA_SIN_UI_MS), RobotUiState())

    private val _operador = MutableStateFlow(OperadorUiState())
    val operador: StateFlow<OperadorUiState> = _operador.asStateFlow()

    init {
        // Una vez por ViewModel: no se repite al recomponer ni al rotar.
        actualizar()
    }

    fun actualizar() {
        if (consulta.value.enCurso) return
        consulta.value = Consulta(enCurso = true)
        viewModelScope.launch {
            consulta.value = when (val resultado = robotRepository.actualizarFlota()) {
                ResultadoConsulta.Exito -> Consulta()
                is ResultadoConsulta.Falla -> Consulta(falla = resultado.causa)
            }
        }
    }

    fun cambiarBusqueda(texto: String) {
        savedState[CLAVE_BUSQUEDA] = texto
    }

    fun mostrarSoloCriticos(activo: Boolean) {
        savedState[CLAVE_SOLO_CRITICOS] = activo
    }

    /**
     * Vuelve a validar con la hora y los datos actuales: el botón pudo quedar habilitado un instante
     * de más o recibir dos toques seguidos. La UI llama desde el hilo principal y la marca "en curso"
     * se escribe antes de lanzar la corrutina, así que un segundo toque ya la encuentra.
     */
    fun solicitarOperacion(id: String) {
        val robot = flota.value?.robots?.find { it.id == id } ?: return
        val enCurso = solicitudes.value[id] == EstadoSolicitud.EnCurso
        if (robot.motivosBloqueo(ahora(), enCurso).isNotEmpty()) return

        solicitudes.update { it + (id to EstadoSolicitud.EnCurso) }
        viewModelScope.launch {
            val resultado = robotRepository.solicitarOperacion(id)
            solicitudes.update { it + (id to resultado) }
        }
    }

    fun consultarOperador() {
        if (_operador.value.consultando) return
        _operador.value = OperadorUiState(consultando = true)
        viewModelScope.launch {
            _operador.value = OperadorUiState(resultado = operatorRepository.consultarOperador())
        }
    }

    private fun contenido(
        flota: Flota?,
        falla: FallaComunicacion?,
        filtro: Filtro,
        solicitudes: Map<String, EstadoSolicitud>,
        instante: Long
    ): ContenidoFlota {
        if (flota == null) return ContenidoFlota.CargaInicial
        val sincronizadaEn = flota.sincronizadaEn
            ?: return falla?.let(ContenidoFlota::ErrorSinDatos) ?: ContenidoFlota.CargaInicial
        if (flota.robots.isEmpty()) return ContenidoFlota.VaciaConfirmada(sincronizadaEn, falla)
        return ContenidoFlota.ConDatos(
            sincronizadaEn = sincronizadaEn,
            falla = falla,
            visibles = flota.robots.filter { it.coincideCon(filtro) }
                .map { it.toItem(solicitudes[it.id], instante) },
            total = flota.robots.size
        )
    }

    private fun Robot.coincideCon(filtro: Filtro): Boolean =
        (!filtro.soloCriticos || esCritico) &&
            (name.contains(filtro.texto, ignoreCase = true) || id.contains(filtro.texto, ignoreCase = true))

    private fun Robot.toItem(solicitud: EstadoSolicitud?, instante: Long) = RobotItem(
        robot = this,
        // Se redondea hacia arriba: pasados los 30 s exactos se lee 31 y coincide con el bloqueo.
        antiguedadSegundos = (antiguedadMs(instante).coerceAtLeast(0) + 999) / 1000,
        motivosBloqueo = motivosBloqueo(instante, solicitud == EstadoSolicitud.EnCurso),
        solicitud = solicitud
    )

    companion object {
        private const val CLAVE_BUSQUEDA = "busqueda"
        private const val CLAVE_SOLO_CRITICOS = "soloCriticos"

        /** Cubre una rotación sin cortar la observación; en segundo plano sí se detiene. */
        private const val ESPERA_SIN_UI_MS = 5_000L

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as RobotMonitorApp
                RobotViewModel(app.robotRepository, app.operatorRepository, createSavedStateHandle())
            }
        }
    }
}
