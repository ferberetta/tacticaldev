package cl.tacticaldev.visitas.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.tacticaldev.visitas.data.error.AppException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Estado mínimo de todo formulario que se envía al servidor.
interface EstadoFormulario {
    // true cuando el usuario ya intentó enviar: desde ahí se muestran errores.
    val intento: Boolean
    val enviando: Boolean
    val mensajeError: String?
    val exito: Boolean

    // true si ningún campo tiene error.
    val esValido: Boolean
}

// Base de los ViewModels de formularios (herencia): concentra el flujo
// "marcar intento -> validar -> enviar -> manejar errores" para que cada
// formulario solo defina sus campos, sus reglas y qué hace al enviar.
abstract class FormularioViewModel<S : EstadoFormulario>(inicial: S) : ViewModel() {

    protected val _state = MutableStateFlow(inicial)
    val state: StateFlow<S> = _state.asStateFlow()

    protected abstract fun S.conIntento(): S
    protected abstract fun S.conEnvio(enviando: Boolean, error: String?, exito: Boolean): S

    // Acción concreta de cada formulario (polimorfismo).
    protected abstract suspend fun ejecutar(estado: S)

    // Permite personalizar el mensaje de un error según el formulario.
    protected open fun mensajePara(error: AppException): String = error.mensajeUsuario

    fun enviar() {
        _state.update { it.conIntento() }
        val actual = _state.value
        if (!actual.esValido || actual.enviando) return

        _state.update { it.conEnvio(enviando = true, error = null, exito = false) }
        viewModelScope.launch {
            try {
                ejecutar(_state.value)
                _state.update { it.conEnvio(enviando = false, error = null, exito = true) }
            } catch (e: Exception) {
                val error = AppException.desde(e)
                _state.update { it.conEnvio(enviando = false, error = mensajePara(error), exito = false) }
            }
        }
    }

    protected fun actualizar(cambio: (S) -> S) {
        _state.update { cambio(it).conEnvio(enviando = it.enviando, error = null, exito = false) }
    }
}
