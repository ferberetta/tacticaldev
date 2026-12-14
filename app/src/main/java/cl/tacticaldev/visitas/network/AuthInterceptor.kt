package cl.tacticaldev.visitas.network

import okhttp3.Interceptor
import okhttp3.Response

// Agrega "Authorization: Bearer <token>" a cada petición a los
// microservicios y avisa cuando el servidor rechaza el token (401).
class AuthInterceptor(
    private val token: () -> String?,
    private val alVencer: () -> Unit
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val valor = token()
        val peticion = if (valor.isNullOrBlank()) original else
            original.newBuilder().header("Authorization", "Bearer $valor").build()

        val respuesta = chain.proceed(peticion)
        if (respuesta.code == 401 && !valor.isNullOrBlank()) {
            alVencer()
        }
        return respuesta
    }
}
