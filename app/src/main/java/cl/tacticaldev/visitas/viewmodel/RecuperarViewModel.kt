package cl.tacticaldev.visitas.viewmodel

import androidx.lifecycle.viewModelScope
import cl.tacticaldev.visitas.data.error.AppException
import cl.tacticaldev.visitas.repository.AuthRepository
import cl.tacticaldev.visitas.util.Validador
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RecuperarState(
    val rut: String = "",
    // null hasta que el servidor entrega la pregunta del RUT (paso 1).
    val pregunta: String? = null,
    val buscandoPregunta: Boolean = false,
    val intentoRut: Boolean = false,
    val respuesta: String = "",
    val password: String = "",
    val confirmar: String = "",
    override val intento: Boolean = false,
    override val enviando: Boolean = false,
    override val mensajeError: String? = null,
    override val exito: Boolean = false
) : EstadoFormulario {
    val errorRut get() = if (intentoRut) Validador.rut(rut) else null
    val errorRespuesta get() = if (intento) Validador.respuesta(respuesta) else null
    val errorPassword get() = if (intento) Validador.passwordNueva(password) else null
    val errorConfirmar get() = if (intento) Validador.confirmacion(password, confirmar) else null

    override val esValido: Boolean
        get() = pregunta != null &&
                Validador.respuesta(respuesta) == null &&
                Validador.passwordNueva(password) == null &&
                Validador.confirmacion(password, confirmar) == null
}

// Recuperación en dos pasos: 1) RUT -> pregunta; 2) respuesta + nueva clave.
class RecuperarViewModel(private val repo: AuthRepository) :
    FormularioViewModel<RecuperarState>(RecuperarState()) {

    fun cambiarRut(v: String) = actualizar { it.copy(rut = Validador.limpiarRut(v), pregunta = null) }
    fun cambiarRespuesta(v: String) = actualizar { it.copy(respuesta = v) }
    fun cambiarPassword(v: String) = actualizar { it.copy(password = v) }
    fun cambiarConfirmar(v: String) = actualizar { it.copy(confirmar = v) }

    fun buscarPregunta() {
        _state.update { it.copy(intentoRut = true, mensajeError = null) }
        val actual = _state.value
        if (actual.errorRut != null || actual.buscandoPregunta) return

        _state.update { it.copy(buscandoPregunta = true) }
        viewModelScope.launch {
            try {
                val pregunta = repo.obtenerPregunta(actual.rut)
                _state.update { it.copy(pregunta = pregunta, buscandoPregunta = false) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(buscandoPregunta = false, mensajeError = AppException.desde(e).mensajeUsuario)
                }
            }
        }
    }

    override fun RecuperarState.conIntento() = copy(intento = true)
    override fun RecuperarState.conEnvio(enviando: Boolean, error: String?, exito: Boolean) =
        copy(enviando = enviando, mensajeError = error, exito = exito)

    override suspend fun ejecutar(estado: RecuperarState) {
        repo.recuperarPassword(estado.rut, estado.respuesta, estado.password)
    }
}
