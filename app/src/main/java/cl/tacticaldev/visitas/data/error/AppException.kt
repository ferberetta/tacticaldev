package cl.tacticaldev.visitas.data.error

import com.google.gson.JsonParser
import retrofit2.HttpException
import java.io.IOException

// Errores de la app con un mensaje listo para mostrar. Cada subclase
// representa un caso distinto y los ViewModels deciden con "when" qué hacer,
// en vez de revisar códigos HTTP o tipos de excepción sueltos.
sealed class AppException(val mensajeUsuario: String, causa: Throwable? = null) :
    Exception(mensajeUsuario, causa) {

    class SinConexion(causa: Throwable? = null) :
        AppException("No se pudo conectar con el servidor. Revisa tu conexión.", causa)

    class NoAutorizado(mensaje: String) : AppException(mensaje)

    class AccesoDenegado(mensaje: String) : AppException(mensaje)

    class NoEncontrado(mensaje: String) : AppException(mensaje)

    // Datos rechazados por el servidor (400/409/422) con su explicación.
    class Validacion(mensaje: String) : AppException(mensaje)

    class Servidor(codigo: Int) :
        AppException("El servidor tuvo un problema (HTTP $codigo). Intenta más tarde.")

    class Desconocido(causa: Throwable) :
        AppException(causa.message ?: "Ocurrió un error inesperado", causa)

    companion object {
        // Convierte cualquier excepción de red o de Retrofit en AppException.
        fun desde(error: Throwable): AppException = when (error) {
            is AppException -> error
            is IOException -> SinConexion(error)
            is HttpException -> desdeHttp(error.code(), leerMensaje(error))
            else -> Desconocido(error)
        }

        fun desdeHttp(codigo: Int, mensajeServidor: String?): AppException = when (codigo) {
            401 -> NoAutorizado(mensajeServidor ?: "Tu sesión no es válida. Inicia sesión nuevamente.")
            403 -> AccesoDenegado(mensajeServidor ?: "Tu perfil no tiene permiso para esta acción.")
            404 -> NoEncontrado(mensajeServidor ?: "No se encontró lo que buscabas.")
            in 400..499 -> Validacion(mensajeServidor ?: "Los datos enviados no son válidos.")
            else -> Servidor(codigo)
        }

        // El backend responde {"error": "...", "detalles": {...}}.
        internal fun extraerMensaje(cuerpo: String?): String? = runCatching {
            val json = JsonParser.parseString(cuerpo ?: return null).asJsonObject
            val error = json.get("error")?.asString
            val detalles = json.getAsJsonObject("detalles")
                ?.entrySet()
                ?.joinToString("; ") { "${it.key}: ${it.value.asString}" }
            listOfNotNull(error, detalles?.takeIf { it.isNotBlank() }).joinToString(". ")
                .takeIf { it.isNotBlank() }
        }.getOrNull()

        private fun leerMensaje(error: HttpException): String? =
            extraerMensaje(runCatching { error.response()?.errorBody()?.string() }.getOrNull())
    }
}
