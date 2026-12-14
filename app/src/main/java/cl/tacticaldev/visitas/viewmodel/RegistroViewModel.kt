package cl.tacticaldev.visitas.viewmodel

import cl.tacticaldev.visitas.model.perfil.PerfilUsuario
import cl.tacticaldev.visitas.repository.AuthRepository
import cl.tacticaldev.visitas.util.Validador

data class RegistroState(
    val nombre: String = "",
    val apellido: String = "",
    val rut: String = "",
    val password: String = "",
    val confirmar: String = "",
    val perfil: PerfilUsuario? = null,
    val pregunta: String = "",
    val respuesta: String = "",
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
    val errorConfirmar get() = si(Validador.confirmacion(password, confirmar))
    val errorPerfil get() = si(if (perfil == null) "Elige un perfil" else null)
    val errorPregunta get() = si(Validador.pregunta(pregunta))
    val errorRespuesta get() = si(Validador.respuesta(respuesta))

    override val esValido: Boolean
        get() = listOf(
            Validador.nombre(nombre),
            Validador.nombre(apellido, "el apellido"),
            Validador.rut(rut),
            Validador.passwordNueva(password),
            Validador.confirmacion(password, confirmar),
            Validador.pregunta(pregunta),
            Validador.respuesta(respuesta)
        ).all { it == null } && perfil != null
}

// Registro público desde la pantalla de inicio: solo Técnico o Vendedor.
class RegistroViewModel(private val repo: AuthRepository) :
    FormularioViewModel<RegistroState>(RegistroState()) {

    val perfilesDisponibles = PerfilUsuario.registroPublico

    fun cambiarNombre(v: String) = actualizar { it.copy(nombre = v) }
    fun cambiarApellido(v: String) = actualizar { it.copy(apellido = v) }
    fun cambiarRut(v: String) = actualizar { it.copy(rut = Validador.limpiarRut(v)) }
    fun cambiarPassword(v: String) = actualizar { it.copy(password = v) }
    fun cambiarConfirmar(v: String) = actualizar { it.copy(confirmar = v) }
    fun cambiarPregunta(v: String) = actualizar { it.copy(pregunta = v) }
    fun cambiarRespuesta(v: String) = actualizar { it.copy(respuesta = v) }

    fun cambiarPerfil(perfil: PerfilUsuario) {
        // Defensa extra: aunque la UI solo ofrece Técnico y Vendedor.
        if (perfil in perfilesDisponibles) actualizar { it.copy(perfil = perfil) }
    }

    override fun RegistroState.conIntento() = copy(intento = true)
    override fun RegistroState.conEnvio(enviando: Boolean, error: String?, exito: Boolean) =
        copy(enviando = enviando, mensajeError = error, exito = exito)

    override suspend fun ejecutar(estado: RegistroState) {
        repo.registrar(
            nombre = estado.nombre.trim(),
            apellido = estado.apellido.trim(),
            rut = estado.rut,
            password = estado.password,
            perfil = estado.perfil!!,
            pregunta = estado.pregunta.trim(),
            respuesta = estado.respuesta
        )
    }
}
