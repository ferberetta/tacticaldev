package cl.tacticaldev.visitas.dto

data class UsuarioRequest(
    val nombre: String,
    val apellido: String,
    val rut: String,
    val password: String,
    val rol: String,
    val preguntaSeguridad: String? = null,
    val respuestaSeguridad: String? = null
)

data class UsuarioResponse(
    val id: Long,
    val nombre: String?,
    val apellido: String?,
    val rut: String,
    val rol: String,
    val activo: Boolean?,
    val fechaCreacion: String?,
    val preguntaSeguridad: String? = null
)

data class LoginResponse(
    val usuario: UsuarioResponse,
    val token: String
)

data class PerfilRequest(
    val nombre: String,
    val apellido: String,
    val passwordActual: String? = null,
    val passwordNueva: String? = null,
    val preguntaSeguridad: String? = null,
    val respuestaSeguridad: String? = null
)

data class PreguntaRequest(val rut: String)

data class PreguntaResponse(val pregunta: String)

data class RecuperacionRequest(
    val rut: String,
    val respuesta: String,
    val passwordNueva: String
)
