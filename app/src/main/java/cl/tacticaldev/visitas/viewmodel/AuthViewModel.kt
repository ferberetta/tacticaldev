package cl.tacticaldev.visitas.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import cl.tacticaldev.visitas.data.error.AppException
import cl.tacticaldev.visitas.model.Usuario
import cl.tacticaldev.visitas.repository.AuthRepository
import cl.tacticaldev.visitas.util.Validador
import cl.tacticaldev.visitas.util.rutValido
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthState(
    val rut: String = "",
    val password: String = "",
    val intento: Boolean = false,
    val mensaje: String? = null,
    val usuario: Usuario? = null,
    val cargando: Boolean = false
) {
    val errorRut: String?
        get() = when {
            !intento -> null
            rut.isBlank() -> "Ingresa tu RUT"
            else -> Validador.rut(rut)
        }

    val errorPassword: String?
        get() = if (intento && password.isBlank()) {
            "Ingresa tu contraseña"
        } else null

    val esValido: Boolean
        get() = rutValido(rut) && password.isNotBlank()
}

class AuthViewModel(
    private val repo: AuthRepository
) : ViewModel() {

    private val _state = MutableStateFlow(AuthState())
    val state: StateFlow<AuthState> = _state.asStateFlow()

    fun cambiarRut(valor: String) {
        val limpio = Validador.limpiarRut(valor)

        _state.update { it.copy(rut = limpio, mensaje = null) }
    }

    fun cambiarPassword(valor: String) {
        _state.update { it.copy(password = valor, mensaje = null) }
    }

    fun enviar() {
        _state.update {
            it.copy(intento = true, mensaje = null)
        }

        val s = _state.value
        if (!s.esValido || s.cargando) return

        viewModelScope.launch {
            _state.update { it.copy(cargando = true) }

            try {
                val usuario = repo.iniciarSesion(s.rut, s.password)
                _state.update { it.copy(usuario = usuario, mensaje = null) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        mensaje = when (val error = AppException.desde(e)) {
                            is AppException.NoAutorizado -> "RUT o contraseña incorrectos"
                            else -> error.mensajeUsuario
                        }
                    )
                }
            } finally {
                _state.update { it.copy(cargando = false) }
            }
        }
    }
}

class AuthViewModelFactory(
    private val repo: AuthRepository
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return AuthViewModel(repo) as T
    }
}