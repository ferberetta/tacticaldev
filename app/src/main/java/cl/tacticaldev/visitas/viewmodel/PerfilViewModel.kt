package cl.tacticaldev.visitas.viewmodel

import cl.tacticaldev.visitas.model.Usuario
import cl.tacticaldev.visitas.repository.AuthRepository
import cl.tacticaldev.visitas.util.Validador

data class PerfilState(
    val nombre: String = "",
    val apellido: String = "",
    val passwordActual: String = "",
    val passwordNueva: String = "",
    val confirmar: String = "",
    val preguntaActual: String? = null,
    val pregunta: String = "",
    val respuesta: String = "",
    override val intento: Boolean = false,
    override val enviando: Boolean = false,
    override val mensajeError: String? = null,
    override val exito: Boolean = false
) : EstadoFormulario {
    private fun si(error: String?) = if (intento) error else null

    private val cambiaPassword get() = passwordNueva.isNotEmpty() || confirmar.isNotEmpty()
    private val cambiaPregunta get() = pregunta.isNotBlank() || respuesta.isNotBlank()

    private val reglaNombre get() = Validador.nombre(nombre)
    private val reglaApellido get() = Validador.nombre(apellido, "el apellido")
    private val reglaActual
        get() = if ((cambiaPassword || cambiaPregunta) && passwordActual.isBlank())
            "Ingresa tu contraseña actual para confirmar" else null
    private val reglaNueva get() = if (cambiaPassword) Validador.passwordNueva(passwordNueva) else null
    private val reglaConfirmar get() = if (cambiaPassword) Validador.confirmacion(passwordNueva, confirmar) else null
    private val reglaPregunta get() = if (cambiaPregunta) Validador.pregunta(pregunta) else null
    private val reglaRespuesta get() = if (cambiaPregunta) Validador.respuesta(respuesta) else null

    val errorNombre get() = si(reglaNombre)
    val errorApellido get() = si(reglaApellido)
    val errorPasswordActual get() = si(reglaActual)
    val errorPasswordNueva get() = si(reglaNueva)
    val errorConfirmar get() = si(reglaConfirmar)
    val errorPregunta get() = si(reglaPregunta)
    val errorRespuesta get() = si(reglaRespuesta)

    override val esValido: Boolean
        get() = listOf(
            reglaNombre, reglaApellido, reglaActual, reglaNueva,
            reglaConfirmar, reglaPregunta, reglaRespuesta
        ).all { it == null }
}

// Edición del perfil propio. Cambiar contraseña o pregunta exige la actual.
class PerfilViewModel(
    private val repo: AuthRepository,
    usuario: Usuario
) : FormularioViewModel<PerfilState>(
    PerfilState(
        nombre = usuario.nombre,
        apellido = usuario.apellido,
        preguntaActual = usuario.preguntaSeguridad
    )
) {
    fun cambiarNombre(v: String) = actualizar { it.copy(nombre = v) }
    fun cambiarApellido(v: String) = actualizar { it.copy(apellido = v) }
    fun cambiarPasswordActual(v: String) = actualizar { it.copy(passwordActual = v) }
    fun cambiarPasswordNueva(v: String) = actualizar { it.copy(passwordNueva = v) }
    fun cambiarConfirmar(v: String) = actualizar { it.copy(confirmar = v) }
    fun cambiarPregunta(v: String) = actualizar { it.copy(pregunta = v) }
    fun cambiarRespuesta(v: String) = actualizar { it.copy(respuesta = v) }

    override fun PerfilState.conIntento() = copy(intento = true)
    override fun PerfilState.conEnvio(enviando: Boolean, error: String?, exito: Boolean) =
        copy(enviando = enviando, mensajeError = error, exito = exito)

    override suspend fun ejecutar(estado: PerfilState) {
        val actualizado = repo.actualizarPerfil(
            nombre = estado.nombre.trim(),
            apellido = estado.apellido.trim(),
            passwordActual = estado.passwordActual,
            passwordNueva = estado.passwordNueva,
            pregunta = estado.pregunta.trim(),
            respuesta = estado.respuesta
        )
        // Limpia las claves escritas y muestra la pregunta vigente.
        _state.value = _state.value.copy(
            passwordActual = "",
            passwordNueva = "",
            confirmar = "",
            pregunta = "",
            respuesta = "",
            intento = false,
            preguntaActual = actualizado.preguntaSeguridad
        )
    }
}
