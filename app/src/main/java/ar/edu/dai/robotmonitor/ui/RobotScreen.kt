package ar.edu.dai.robotmonitor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.edu.dai.robotmonitor.domain.ANTIGUEDAD_MAXIMA_MS
import ar.edu.dai.robotmonitor.domain.BATERIA_MINIMA
import ar.edu.dai.robotmonitor.domain.EstadoSolicitud
import ar.edu.dai.robotmonitor.domain.FallaComunicacion
import ar.edu.dai.robotmonitor.domain.MotivoBloqueo
import ar.edu.dai.robotmonitor.domain.ResultadoOperador
import ar.edu.dai.robotmonitor.domain.Robot
import java.text.DateFormat
import java.util.Date

/** Conecta el ViewModel con la pantalla: observa estado y entrega acciones. */
@Composable
fun RobotRoute(viewModel: RobotViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val busqueda by viewModel.busqueda.collectAsStateWithLifecycle()
    val operador by viewModel.operador.collectAsStateWithLifecycle()
    RobotScreen(
        state = state,
        busqueda = busqueda,
        operador = operador,
        onActualizar = viewModel::actualizar,
        onBuscar = viewModel::cambiarBusqueda,
        onSoloCriticos = viewModel::mostrarSoloCriticos,
        onSolicitar = viewModel::solicitarOperacion,
        onConsultarOperador = viewModel::consultarOperador
    )
}

@Composable
fun RobotScreen(
    state: RobotUiState,
    busqueda: String,
    operador: OperadorUiState,
    onActualizar: () -> Unit,
    onBuscar: (String) -> Unit,
    onSoloCriticos: (Boolean) -> Unit,
    onSolicitar: (String) -> Unit,
    onConsultarOperador: () -> Unit
) {
    Scaffold { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { Text("Robot Operations Monitor", style = MaterialTheme.typography.headlineSmall) }
            item { OperadorCard(operador, onConsultarOperador) }
            item {
                OutlinedTextField(value = busqueda, onValueChange = onBuscar,
                    label = { Text("Buscar por nombre o ID") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth())
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !state.soloCriticos, onClick = { onSoloCriticos(false) },
                        label = { Text("Todos") })
                    FilterChip(selected = state.soloCriticos, onClick = { onSoloCriticos(true) },
                        label = { Text("Condición crítica") })
                }
            }
            item {
                Button(onClick = onActualizar, enabled = !state.actualizando,
                    modifier = Modifier.fillMaxWidth()) { Text("Actualizar") }
                if (state.actualizando) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            item { EstadoFlota(state.contenido) }

            val contenido = state.contenido
            if (contenido is ContenidoFlota.ConDatos) {
                item {
                    Text("Robots: ${contenido.visibles.size} de ${contenido.total}",
                        style = MaterialTheme.typography.titleMedium)
                    if (contenido.visibles.isEmpty()) Text("Ningún robot coincide con el filtro.")
                }
                items(contenido.visibles, key = { it.robot.id }) { item ->
                    RobotCard(item, onSolicitar = { onSolicitar(item.robot.id) })
                }
            }
        }
    }
}

@Composable
private fun OperadorCard(operador: OperadorUiState, onConsultar: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("Operador", style = MaterialTheme.typography.titleSmall)
            OutlinedButton(onClick = onConsultar, enabled = !operador.consultando) {
                Text("Consultar operador")
            }
            if (operador.consultando) LinearProgressIndicator(Modifier.fillMaxWidth())
            val texto = when (val resultado = operador.resultado) {
                null -> if (operador.consultando) "Consultando operador..." else "Sin consulta"
                is ResultadoOperador.Encontrado -> {
                    val origen = if (resultado.origenPublico) "HTTPS público" else "Mock local"
                    "$origen: ${resultado.nombre} (${resultado.usuario})"
                }
                is ResultadoOperador.Falla -> "No se pudo consultar el operador. ${resultado.causa.texto()}"
            }
            Text(texto, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun EstadoFlota(contenido: ContenidoFlota) {
    when (contenido) {
        ContenidoFlota.CargaInicial -> Text("Cargando la flota por primera vez...")
        is ContenidoFlota.ErrorSinDatos ->
            Aviso("No se pudo obtener la flota. ${contenido.causa.texto()} Todavía no hay datos guardados.")
        is ContenidoFlota.Sincronizada -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            contenido.falla?.let {
                Aviso("No se pudo actualizar. ${it.texto()} Se muestra la última información válida.")
            }
            if (contenido is ContenidoFlota.VaciaConfirmada) {
                Text("Flota vacía: el servidor confirmó que no hay robots.")
            }
            Text("Última consulta exitosa: ${contenido.sincronizadaEn.comoFecha()}",
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Aviso(texto: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) { Text(texto, Modifier.padding(12.dp)) }
}

@Composable
private fun RobotCard(item: RobotItem, onSolicitar: () -> Unit) {
    val robot = item.robot
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("${robot.id} · ${robot.name}", style = MaterialTheme.typography.titleMedium)
            if (robot.esCritico) {
                Text("Condición crítica", color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelLarge)
            }
            Text("Sector: ${robot.sector}")
            Text("Batería: ${robot.battery}% · Estado: ${robot.status}")
            LinearProgressIndicator(progress = { (robot.battery / 100f).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth())
            Text("Antigüedad de la telemetría: ${item.antiguedadSegundos} s",
                style = MaterialTheme.typography.bodySmall)
            Button(onClick = onSolicitar, enabled = item.motivosBloqueo.isEmpty(),
                modifier = Modifier.fillMaxWidth()) { Text("Solicitar operación") }
            if (item.motivosBloqueo.isNotEmpty()) {
                Text("No se puede solicitar: ${item.motivosBloqueo.joinToString("; ") { it.texto(robot) }}.",
                    style = MaterialTheme.typography.bodySmall)
            }
            item.solicitud?.let {
                Text("Última solicitud: ${it.texto()}", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

private fun MotivoBloqueo.texto(robot: Robot): String = when (this) {
    MotivoBloqueo.SOLICITUD_EN_CURSO -> "ya hay una solicitud en curso"
    MotivoBloqueo.NO_DISPONIBLE -> "el estado es ${robot.status} y debe ser IDLE"
    MotivoBloqueo.BATERIA_BAJA -> "la batería es menor al $BATERIA_MINIMA%"
    MotivoBloqueo.TELEMETRIA_VENCIDA ->
        "la telemetría tiene más de ${ANTIGUEDAD_MAXIMA_MS / 1000} s, hay que actualizar"
}

private fun EstadoSolicitud.texto(): String = when (this) {
    EstadoSolicitud.EnCurso -> "en curso, esperando respuesta..."
    is EstadoSolicitud.Aceptada -> "aceptada ($detalle). No confirma que el robot la haya ejecutado."
    is EstadoSolicitud.Rechazada -> "rechazada ($detalle)."
    EstadoSolicitud.Desconocida -> "resultado desconocido, no llegó la respuesta. " +
        "No se reenvía sola: verificá el robot antes de repetirla."
}

private fun FallaComunicacion.texto(): String = when (this) {
    FallaComunicacion.SIN_RESPUESTA -> "El servidor no respondió a tiempo."
    FallaComunicacion.SIN_CONEXION -> "Falló la comunicación."
    FallaComunicacion.ERROR_DEL_SERVIDOR -> "El servidor informó un error."
    FallaComunicacion.RESPUESTA_INVALIDA -> "La respuesta no se pudo procesar."
}

private fun Long.comoFecha(): String =
    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM).format(Date(this))
