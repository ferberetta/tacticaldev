package cl.tacticaldev.visitas.viewmodel

import androidx.lifecycle.viewModelScope
import cl.tacticaldev.visitas.data.error.AppException
import cl.tacticaldev.visitas.model.perfil.PerfilUsuario
import cl.tacticaldev.visitas.repository.AuthRepository
import cl.tacticaldev.visitas.repository.CuentaUsuario
import cl.tacticaldev.visitas.util.Validador
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class NuevoUsuarioState(
    val nombre: String = "",
    val apellido: String = "",
    val rut: String = "",
    val password: String = "",
    val perfil: PerfilUsuario = PerfilUsuario.Tecnico,
    override val intento: Boolean = false,
    override val enviando: Boolean = false,
    override val mensajeError: String? = null,
    override val exito: Boolean = false
) : EstadoFormulario {
    private fun si(error: String?) = if (intento) error else null

    val errorNombre get() = si(Validador.nombre(nombre))
    val errorApellido get() = si(Validador.nombre(apellido, "el apellido"))
    val errorRut get() = si(Validador.rut(rut))
    val errorPassword get() = si(Validador.passwordNueva(password))

    override val esValido: Boolean
        get() = Validador.nombre(nombre) == null &&
                Validador.nombre(apellido, "el apellido") == null &&
                Validador.rut(rut) == null &&
                Validador.passwordNueva(password) == null
}

// Lógica de la pantalla de gestión de usuarios (antes estaba dentro del
// Composable): alta de usuarios y activar/desactivar cuentas.
class GestionUsuariosViewModel(private val repo: AuthRepository) :
    FormularioViewModel<NuevoUsuarioState>(NuevoUsuarioState()) {

    val perfilesDisponibles = PerfilUsuario.creablesPorAdministrador

    private val _usuarios = MutableStateFlow<List<CuentaUsuario>>(emptyList())
    val usuarios: StateFlow<List<CuentaUsuario>> = _usuarios.asStateFlow()

    private val _errorLista = MutableStateFlow<String?>(null)
    val errorLista: StateFlow<String?> = _errorLista.asStateFlow()

    init {
        cargarUsuarios()
    }

    fun cambiarNombre(v: String) = actualizar { it.copy(nombre = v) }
    fun cambiarApellido(v: String) = actualizar { it.copy(apellido = v) }
    fun cambiarRut(v: String) = actualizar { it.copy(rut = Validador.limpiarRut(v)) }
    fun cambiarPassword(v: String) = actualizar { it.copy(password = v) }

    fun cambiarPerfil(perfil: PerfilUsuario) {
        if (perfil in perfilesDisponibles) actualizar { it.copy(perfil = perfil) }
    }

    fun cargarUsuarios() {
        viewModelScope.launch {
            try {
                _errorLista.value = null
                _usuarios.value = repo.listarUsuarios()
            } catch (e: Exception) {
                _errorLista.value = AppException.desde(e).mensajeUsuario
            }
        }
    }

    fun cambiarEstado(cuenta: CuentaUsuario) {
        // El administrador no puede desactivarse a sí mismo desde aquí.
        if (cuenta.usuario.perfil == PerfilUsuario.Administrador) return
        viewModelScope.launch {
            try {
                val actualizada = repo.cambiarEstado(cuenta.usuario.id, !cuenta.activo)
                _usuarios.value = _usuarios.value.map {
                    if (it.usuario.id == actualizada.usuario.id) actualizada else it
                }
            } catch (e: Exception) {
                _errorLista.value = AppException.desde(e).mensajeUsuario
            }
        }
    }

    override fun NuevoUsuarioState.conIntento() = copy(intento = true)
    override fun NuevoUsuarioState.conEnvio(enviando: Boolean, error: String?, exito: Boolean) =
        copy(enviando = enviando, mensajeError = error, exito = exito)

    override suspend fun ejecutar(estado: NuevoUsuarioState) {
        repo.crearUsuario(
            nombre = estado.nombre.trim(),
            apellido = estado.apellido.trim(),
            rut = estado.rut,
            password = estado.password,
            perfil = estado.perfil
        )
        // Formulario limpio para el siguiente usuario y lista actualizada.
        _state.value = NuevoUsuarioState()
        cargarUsuarios()
    }
}
