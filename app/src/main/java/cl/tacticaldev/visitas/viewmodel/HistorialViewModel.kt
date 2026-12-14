package cl.tacticaldev.visitas.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import cl.tacticaldev.visitas.data.error.AppException
import cl.tacticaldev.visitas.model.Equipo
import cl.tacticaldev.visitas.model.Usuario
import cl.tacticaldev.visitas.model.Visita
import cl.tacticaldev.visitas.repository.ClimaRepository
import cl.tacticaldev.visitas.repository.EquipoRepository
import cl.tacticaldev.visitas.repository.ResultadoGuardado
import cl.tacticaldev.visitas.repository.VisitaLocal
import cl.tacticaldev.visitas.repository.VisitaRepository
import cl.tacticaldev.visitas.util.Conectividad
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class FiltroHistorial {
    TODAS,
    COMPLETADAS,
    PENDIENTES
}

// Visita + datos del equipo, listo para mostrar en pantalla
data class VisitaUi(
    val visita: Visita,
    val equipoNombre: String,
    val puntoVenta: String,
    val clave: String = visita.clienteId ?: "srv-${visita.id}",
    // true si la visita todavía no llega al servidor (creada sin conexión).
    val pendienteEnvio: Boolean = false
)

// Estado del guardado de una visita nueva. La pantalla muestra "Visita
// guardada" solo cuando llega Exito, nunca antes de conocer el resultado.
sealed class EstadoGuardado {
    object Inactivo : EstadoGuardado()
    object Guardando : EstadoGuardado()
    data class Exito(val enviadaAlServidor: Boolean) : EstadoGuardado()
    data class Error(val mensaje: String) : EstadoGuardado()
}

// Temperatura asociada a la visita para la que se pidió, para que el valor
// de una visita nunca aparezca en el detalle de otra.
data class TemperaturaVisita(val clave: String, val valor: Double?)

class HistorialViewModel(
    private val visitaRepository: VisitaRepository,
    private val equipoRepository: EquipoRepository,
    private val climaRepository: ClimaRepository,
    private val conectividad: Conectividad? = null,
    // Usuario con sesión: define qué visitas ve (permisos de su perfil).
    // null = sin control de sesión (se carga una vez al iniciar).
    private val sesion: StateFlow<Usuario?>? = null,
    private val fecha: () -> String = {
        SimpleDateFormat("dd-MM-yyyy HH:mm", Locale.getDefault()).format(Date())
    }
) : ViewModel() {

    private val _equipos = MutableStateFlow<List<Equipo>>(emptyList())

    private val _filtro = MutableStateFlow(FiltroHistorial.TODAS)
    val filtro: StateFlow<FiltroHistorial> = _filtro.asStateFlow()

    private val _locales = MutableStateFlow<List<VisitaLocal>>(emptyList())

    private val _todas = MutableStateFlow<List<VisitaUi>>(emptyList())
    val todas: StateFlow<List<VisitaUi>> = _todas.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _temperatura = MutableStateFlow<TemperaturaVisita?>(null)
    val temperatura: StateFlow<TemperaturaVisita?> = _temperatura.asStateFlow()
    private var trabajoTemperatura: Job? = null

    // true mientras se descarga el historial (muestra el indicador de
    // "deslizar para actualizar").
    private val _actualizando = MutableStateFlow(false)
    val actualizando: StateFlow<Boolean> = _actualizando.asStateFlow()

    private val _guardado = MutableStateFlow<EstadoGuardado>(EstadoGuardado.Inactivo)
    val guardado: StateFlow<EstadoGuardado> = _guardado.asStateFlow()

    // Lista filtrada según la pestaña
    val visitasFiltradas: StateFlow<List<VisitaUi>> =
        combine(_todas, _filtro) { lista, f ->
            when (f) {
                FiltroHistorial.TODAS -> lista
                FiltroHistorial.COMPLETADAS -> lista.filter { it.visita.sincronizada }
                FiltroHistorial.PENDIENTES -> lista.filter { !it.visita.sincronizada }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        // Room es la fuente de verdad: cualquier cambio local se ve al instante.
        viewModelScope.launch {
            visitaRepository.observar().collect { lista ->
                _locales.value = lista
                publicar()
            }
        }
        // Al volver la red se envían las visitas pendientes y se refresca.
        conectividad?.let { monitor ->
            viewModelScope.launch {
                monitor.disponible.collect { hayRed -> if (hayRed) sincronizar() }
            }
        }
        if (sesion == null) {
            cargar()
        } else {
            // Al cambiar de usuario se descarta la copia del anterior y se recarga.
            viewModelScope.launch {
                var anterior: String? = null
                sesion.collect { actual ->
                    val rut = actual?.rut
                    if (anterior != null && rut != anterior) {
                        runCatching { visitaRepository.limpiarCache() }
                    }
                    anterior = rut
                    publicar()
                    if (actual != null) cargar()
                }
            }
        }
    }

    fun cambiarFiltro(nuevo: FiltroHistorial) {
        _filtro.value = nuevo
    }

    // Vuelve a pedir al servidor visitas y equipos. Se llama al abrir el
    // historial y al deslizar hacia abajo, para ver lo que registraron
    // otros usuarios sin reiniciar la app.
    fun actualizar() {
        if (sesion != null && sesion.value == null) return
        cargar()
    }

    fun cargar() {
        if (_actualizando.value) return
        _actualizando.value = true
        viewModelScope.launch {
            try {
                cargarEquipos()
                descargarVisitas()
            } finally {
                _actualizando.value = false
            }
        }
    }

    private suspend fun descargarVisitas() {
        try {
            // Si quedaron visitas sin enviar (por ejemplo, el servidor estaba
            // caído aunque hubiera red), se intentan enviar antes de descargar.
            visitaRepository.sincronizarPendientes(sesion?.value?.rut)
            visitaRepository.refrescar()
        } catch (e: Exception) {
            Log.e("HISTORIAL", "Error al cargar visitas", e)
            _error.value = when (val error = AppException.desde(e)) {
                is AppException.SinConexion -> "Sin conexión con el servidor. Mostrando visitas guardadas."
                else -> error.mensajeUsuario
            }
        }
    }

    // Envía las visitas creadas sin conexión y vuelve a descargar el historial.
    fun sincronizar() {
        viewModelScope.launch {
            try {
                if (sesion != null && sesion.value == null) return@launch
                val enviadas = visitaRepository.sincronizarPendientes(sesion?.value?.rut)
                if (enviadas > 0) {
                    _error.value = "Se sincronizaron $enviadas visita(s) pendientes"
                }
                cargarEquipos()
                visitaRepository.refrescar()
            } catch (e: Exception) {
                Log.e("HISTORIAL", "Error al sincronizar", e)
            }
        }
    }

    // CREAR VISITA
    fun crearVisita(
        equipoId: Int,
        estadoEquipo: String,
        procedencia: String,
        telefono: String,
        cargo: String,
        rut: String,
        observaciones: String,
        rutaFoto: String?,
        latitud: Double?,
        longitud: Double?,
        usuarioRegistro: String,
        usuarioRegistroId: String
    ) {
        if (_guardado.value is EstadoGuardado.Guardando) return
        _guardado.value = EstadoGuardado.Guardando

        viewModelScope.launch {
            val nuevaVisita = Visita(
                equipoId = equipoId,
                fecha = fecha(),
                observaciones = observaciones,
                tecnico = "$cargo $rut",
                usuarioRegistro = usuarioRegistro,
                usuarioRegistroId = usuarioRegistroId,
                sincronizada = false,
                rutaFoto = rutaFoto,
                latitud = latitud,
                longitud = longitud,
                estadoEquipo = estadoEquipo,
                procedencia = procedencia,
                telefono = telefono
            )

            _guardado.value = try {
                when (visitaRepository.crear(nuevaVisita)) {
                    is ResultadoGuardado.Enviada -> EstadoGuardado.Exito(enviadaAlServidor = true)
                    is ResultadoGuardado.PendienteDeEnvio -> EstadoGuardado.Exito(enviadaAlServidor = false)
                }
            } catch (e: Exception) {
                Log.e("HISTORIAL", "Error al crear visita", e)
                EstadoGuardado.Error("No se pudo guardar la visita: ${AppException.desde(e).mensajeUsuario}")
            }
        }
    }

    fun reiniciarGuardado() {
        _guardado.value = EstadoGuardado.Inactivo
    }

    // MARCAR VISITA COMO COMPLETADA
    fun marcarCompletada(visita: Visita) {
        viewModelScope.launch {
            try {
                _error.value = null
                visitaRepository.completar(visita)
            } catch (e: Exception) {
                Log.e("HISTORIAL", "Error al completar visita", e)
                _error.value = when (val error = AppException.desde(e)) {
                    is AppException.SinConexion -> "Se necesita conexión para completar una visita ya enviada"
                    else -> "No se pudo completar la visita: ${error.mensajeUsuario}"
                }
            }
        }
    }

    // ELIMINAR VISITA
    fun eliminar(visita: Visita) {
        viewModelScope.launch {
            try {
                _error.value = null
                visitaRepository.eliminar(visita)
            } catch (e: Exception) {
                Log.e("HISTORIAL", "Error al eliminar visita", e)
                _error.value = when (val error = AppException.desde(e)) {
                    is AppException.SinConexion -> "Se necesita conexión para eliminar una visita ya enviada"
                    else -> "No se pudo eliminar la visita: ${error.mensajeUsuario}"
                }
            }
        }
    }

    fun limpiarError() {
        _error.value = null
    }

    // OBTENER TEMPERATURA
    fun cargarTemperatura(clave: String, latitud: Double?, longitud: Double?) {
        // Se cancela la consulta anterior y se limpia el valor antes de pedir
        // el nuevo, para no mostrar la temperatura de otra visita.
        trabajoTemperatura?.cancel()
        _temperatura.value = TemperaturaVisita(clave, null)

        if (latitud == null || longitud == null) return

        trabajoTemperatura = viewModelScope.launch {
            val valor = try {
                climaRepository.obtenerTemperatura(latitud, longitud)
            } catch (e: Exception) {
                Log.e("HISTORIAL", "Error al obtener temperatura", e)
                null
            }
            _temperatura.value = TemperaturaVisita(clave, valor)
        }
    }

    private suspend fun cargarEquipos() {
        _equipos.value = try {
            equipoRepository.obtenerTodos()
        } catch (e: Exception) {
            Log.e("HISTORIAL", "Error al cargar equipos", e)
            runCatching { equipoRepository.obtenerGuardados() }.getOrDefault(_equipos.value)
        }
        publicar()
    }

    private fun publicar() {
        val equiposPorId = _equipos.value.associateBy { it.id }
        val actual = sesion?.value
        _todas.value = _locales.value.filter { local ->
            // Técnico y Vendedor solo ven sus visitas, también las locales.
            actual == null || actual.perfil.puedeVer(local.visita, actual.rut)
        }.map { local ->
            val equipo = equiposPorId[local.visita.equipoId]
            VisitaUi(
                visita = local.visita,
                equipoNombre = equipo?.nombre ?: "Equipo desconocido",
                puntoVenta = equipo?.ubicacion ?: "",
                clave = local.clave,
                pendienteEnvio = local.pendienteEnvio
            )
        }
    }
}

class HistorialViewModelFactory(
    private val visitaRepository: VisitaRepository,
    private val equipoRepository: EquipoRepository,
    private val climaRepository: ClimaRepository,
    private val conectividad: Conectividad? = null,
    private val sesion: StateFlow<Usuario?>? = null
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return HistorialViewModel(
            visitaRepository,
            equipoRepository,
            climaRepository,
            conectividad,
            sesion
        ) as T
    }
}
