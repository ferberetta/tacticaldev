package cl.tacticaldev.visitas

import cl.tacticaldev.visitas.data.error.AppException
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class AppExceptionTest {

    private fun http(codigo: Int, cuerpo: String) =
        HttpException(Response.error<Any>(codigo, cuerpo.toResponseBody(null)))

    @Test
    fun `cada codigo http tiene su tipo`() {
        assertTrue(AppException.desdeHttp(401, null) is AppException.NoAutorizado)
        assertTrue(AppException.desdeHttp(403, null) is AppException.AccesoDenegado)
        assertTrue(AppException.desdeHttp(404, null) is AppException.NoEncontrado)
        assertTrue(AppException.desdeHttp(409, null) is AppException.Validacion)
        assertTrue(AppException.desdeHttp(503, null) is AppException.Servidor)
    }

    @Test
    fun `usa el mensaje del backend con sus detalles`() {
        val e = AppException.desde(
            http(400, """{"error":"Datos no validos","detalles":{"rut":"obligatorio"}}""")
        )
        assertTrue(e is AppException.Validacion)
        assertEquals("Datos no validos. rut: obligatorio", e.mensajeUsuario)
    }

    @Test
    fun `cuerpo que no es json deja el mensaje por defecto`() {
        assertNull(AppException.extraerMensaje("<html>"))
        assertNull(AppException.extraerMensaje(null))
        assertEquals(
            "Tu perfil no tiene permiso para esta acción.",
            AppException.desde(http(403, "x")).mensajeUsuario
        )
    }

    @Test
    fun `red, propia y desconocida`() {
        assertTrue(AppException.desde(IOException()) is AppException.SinConexion)
        val propia = AppException.NoEncontrado("no")
        assertSame(propia, AppException.desde(propia))
        val otra = AppException.desde(IllegalStateException("raro"))
        assertTrue(otra is AppException.Desconocido)
        assertEquals("raro", otra.mensajeUsuario)
        assertEquals(
            "Ocurrió un error inesperado",
            AppException.desde(IllegalStateException()).mensajeUsuario
        )
    }
}
