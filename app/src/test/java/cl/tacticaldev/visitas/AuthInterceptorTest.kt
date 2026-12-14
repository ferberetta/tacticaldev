package cl.tacticaldev.visitas

import cl.tacticaldev.visitas.network.AuthInterceptor
import io.mockk.CapturingSlot
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import okhttp3.Interceptor
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AuthInterceptorTest {

    private fun cadena(codigo: Int, capturada: CapturingSlot<Request>): Interceptor.Chain {
        val original = Request.Builder().url("http://10.0.2.2:8081/api/equipos").build()
        val chain = mockk<Interceptor.Chain>()
        every { chain.request() } returns original
        every { chain.proceed(capture(capturada)) } answers {
            Response.Builder()
                .request(capturada.captured)
                .protocol(Protocol.HTTP_1_1)
                .code(codigo)
                .message("x")
                .build()
        }
        return chain
    }

    @Test
    fun `agrega el token cuando hay sesion`() {
        val capturada = slot<Request>()
        AuthInterceptor({ "abc" }, {}).intercept(cadena(200, capturada))

        assertEquals("Bearer abc", capturada.captured.header("Authorization"))
    }

    @Test
    fun `sin sesion no agrega cabecera ni marca vencida`() {
        val capturada = slot<Request>()
        var vencida = false
        AuthInterceptor({ null }, { vencida = true }).intercept(cadena(401, capturada))

        assertNull(capturada.captured.header("Authorization"))
        assertEquals(false, vencida)
    }

    @Test
    fun `un 401 con token avisa que la sesion vencio`() {
        var vencida = false
        AuthInterceptor({ "abc" }, { vencida = true }).intercept(cadena(401, slot()))

        assertEquals(true, vencida)
    }
}
