package cl.tacticaldev.visitas.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.tacticaldev.visitas.model.Equipo
import cl.tacticaldev.visitas.model.Usuario
import cl.tacticaldev.visitas.repository.EquipoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import cl.tacticaldev.visitas.data.error.AppException
import cl.tacticaldev.visitas.util.Validador
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

// Formulario de crear/editar equipo. La validación vive aquí, no en el diálogo.
data class EquipoFormState(
    val abierto: Boolean = false,
    val equipoId: Int? = null,
    val nombre: String = "",
    val ubicacion: String = "",
    val estado: String = "",
    val intento: Boolean = false
) {
    val esEdicion get() = equipoId != null

    val errorNombre get() = if (intento) Validador.requerido(nombre, "Ingresa el nombre del equipo") else null
    val errorUbicacion get() = if (intento) Validador.requerido(ubicacion, "Ingresa la ubicación") else null
    val errorEstado get() = if (intento && estado.isBlank()) "Selecciona el estado" else null

    val esValido get() = nombre.isNotBlank() && ubicacion.isNotBlank() && estado.isNotBlank()
}

// ViewModel de equipos: obtiene la lista desde el servidor (o desde Room
// sin conexión) y la filtra en memoria.
class EquipoViewModel(
    private val repository: EquipoRepository,
    // null = sin control de sesión (carga al iniciar). Con sesión, carga al
    // iniciarla, porque el backend exige el token.
    private val sesion: StateFlow<Usuario?>? = null
) : ViewModel() {

    private var listaCompleta: List<Equipo> = emptyList()

    private val _equipos = MutableStateFlow<List<Equipo>>(emptyList())
    val equipos: StateFlow<List<Equipo>> = _equipos

    private val _textoBusqueda = MutableStateFlow("")
    val textoBusqueda: StateFlow<String> = _textoBusqueda

    private val _filtroActual = MutableStateFlow("Todos")
    val filtroActual: StateFlow<String> = _filtroActual

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val _formulario = MutableStateFlow(EquipoFormState())
    val formulario: StateFlow<EquipoFormState> = _formulario.asStateFlow()

    val estadosPosibles = listOf("Operativo", "Con falla", "Sin conexión")

    init {
        if (sesion == null) {
            cargarEquipos()
        } else {
            viewModelScope.launch {
                sesion.collect { usuario ->
                    if (usuario != null) cargarEquipos() else {
                        listaCompleta = emptyList()
                        aplicarFiltros()
                    }
                }
            }
        }
    }

    fun abrirFormulario(equipo: Equipo?) {
        _formulario.value = EquipoFormState(
            abierto = true,
            equipoId = equipo?.id,
            nombre = equipo?.nombre.orEmpty(),
            ubicacion = equipo?.ubicacion.orEmpty(),
            estado = equipo?.estado.orEmpty()
        )
    }

    fun cerrarFormulario() {
        _formulario.value = EquipoFormState()
    }

    fun cambiarNombreForm(v: String) = _formulario.update { it.copy(nombre = v) }
    fun cambiarUbicacionForm(v: String) = _formulario.update { it.copy(ubicacion = v) }
    fun cambiarEstadoForm(v: String) = _formulario.update { it.copy(estado = v) }

    // Valida y, si está todo bien, crea o actualiza. Devuelve si se envió.
    fun guardarFormulario(): Boolean {
        _formulario.update { it.copy(intento = true) }
        val f = _formulario.value
        if (!f.esValido) return false
        val id = f.equipoId
        if (id == null) {
            crearEquipo(f.nombre.trim(), f.ubicacion.trim(), f.estado)
        } else {
            actualizarEquipo(Equipo(id = id, nombre = f.nombre.trim(), ubicacion = f.ubicacion.trim(), estado = f.estado))
        }
        cerrarFormulario()
        return true
    }

    fun eliminarDesdeFormulario() {
        _formulario.value.equipoId?.let { eliminarEquipo(it) }
        cerrarFormulario()
    }

    fun cambiarBusqueda(nuevoTexto: String) {
        _textoBusqueda.value = nuevoTexto
        aplicarFiltros()
    }

    fun cambiarFiltro(nuevoFiltro: String) {
        _filtroActual.value = nuevoFiltro
        aplicarFiltros()
    }

    fun cargarEquipos() {
        viewModelScope.launch {
            try {
                _error.value = null
                listaCompleta = repository.obtenerTodos()
            } catch (e: Exception) {
                // Sin conexión: se usa la copia guardada en Room.
                listaCompleta = runCatching { repository.obtenerGuardados() }.getOrDefault(emptyList())
                _error.value = if (listaCompleta.isEmpty())
                    "Sin conexión y sin equipos guardados en el teléfono."
                else
                    "Sin conexión. Mostrando equipos guardados."
            }
            aplicarFiltros()
        }
    }

    fun crearEquipo(nombre: String, ubicacion: String, estado: String) {
        viewModelScope.launch {
            try {
                _error.value = null
                repository.crear(Equipo(nombre = nombre, ubicacion = ubicacion, estado = estado))
                listaCompleta = repository.obtenerTodos()
                aplicarFiltros()
            } catch (e: Exception) {
                _error.value = AppException.desde(e).mensajeUsuario
            }
        }
    }

    fun actualizarEquipo(equipo: Equipo) {
        viewModelScope.launch {
            try {
                _error.value = null
                repository.actualizar(equipo)
                listaCompleta = repository.obtenerTodos()
                aplicarFiltros()
            } catch (e: Exception) {
                _error.value = AppException.desde(e).mensajeUsuario
            }
        }
    }

    fun eliminarEquipo(id: Int) {
        viewModelScope.launch {
            try {
                _error.value = null
                repository.eliminar(id)
                listaCompleta = repository.obtenerTodos()
                aplicarFiltros()
            } catch (e: Exception) {
                _error.value = AppException.desde(e).mensajeUsuario
            }
        }
    }

    fun limpiarError() {
        _error.value = null
    }

    private fun aplicarFiltros() {
        val texto = _textoBusqueda.value.trim()
        val filtro = _filtroActual.value

        _equipos.value = listaCompleta.filter { equipo ->
            val coincideTexto = texto.isEmpty() ||
                equipo.nombre.contains(texto, ignoreCase = true) ||
                equipo.ubicacion.contains(texto, ignoreCase = true)
            val coincideEstado = filtro == "Todos" || equipo.estado == filtro
            coincideTexto && coincideEstado
        }
    }
}
