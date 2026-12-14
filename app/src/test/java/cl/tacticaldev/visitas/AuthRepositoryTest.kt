package cl.tacticaldev.visitas

import cl.tacticaldev.visitas.data.error.AppException
import cl.tacticaldev.visitas.data.sesion.SesionRepository
import cl.tacticaldev.visitas.dto.LoginResponse
import cl.tacticaldev.visitas.dto.PreguntaResponse
import cl.tacticaldev.visitas.dto.UsuarioResponse
import cl.tacticaldev.visitas.model.perfil.PerfilUsuario
import cl.tacticaldev.visitas.network.UsuariosApi
import cl.tacticaldev.visitas.repository.AuthRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.io.IOException
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class AuthRepositoryTest {

    private val api = mockk<UsuariosApi>()
    private val sesion = SesionRepository(AlmacenEnMemoria())
    private val repo = AuthRepository(api, sesion)

    private fun respuesta(rol: String = "TECNICO", activo: Boolean? = true) =
        UsuarioResponse(7, "Ana", "Rojas", "123456785", rol, activo, null, "Color")

    private fun http(codigo: Int, cuerpo: String = "") =
        HttpException(Response.error<Any>(codigo, cuerpo.toResponseBody(null)))

    private suspend inline fun <reified E : AppException> esperar(crossinline bloque: suspend () -> Unit): E {
        try {
            bloque()
        } catch (e: AppException) {
            if (e is E) return e
            fail("Se esperaba ${E::class.simpleName} y llegó ${e::class.simpleName}")
        }
        fail("No se lanzó ${E::class.simpleName}")
        throw IllegalStateException()
    }

    @Test
    fun `login guarda la sesion con el perfil del backend`() = runTest {
        coEvery { api.iniciarSesion(any()) } returns LoginResponse(respuesta("SUPERVISOR"), "tok")

        val usuario = repo.iniciarSesion("123456785", "clave")

        assertEquals(PerfilUsuario.Supervisor, usuario.perfil)
        assertEquals("Ana Rojas", usuario.nombreCompleto)
        assertEquals("Supervisor", usuario.cargo)
        assertEquals(usuario, sesion.usuario.value)
        assertEquals("tok", sesion.token)
    }

    @Test
    fun `login con cuenta desactivada o rol desconocido falla`() = runTest {
        coEvery { api.iniciarSesion(any()) } returns LoginResponse(respuesta(activo = false), "tok")
        esperar<AppException.AccesoDenegado> { repo.iniciarSesion("1", "x") }

        coEvery { api.iniciarSesion(any()) } returns LoginResponse(respuesta(rol = "JEFE"), "tok")
        esperar<AppException.Validacion> { repo.iniciarSesion("1", "x") }
        assertNull(sesion.usuario.value)
    }

    @Test
    fun `errores de red y http se convierten en AppException`() = runTest {
        coEvery { api.iniciarSesion(any()) } throws IOException("sin red")
        esperar<AppException.SinConexion> { repo.iniciarSesion("1", "x") }

        coEvery { api.iniciarSesion(any()) } throws http(401, "{\"error\":\"Credenciales incorrectas\"}")
        val e = esperar<AppException.NoAutorizado> { repo.iniciarSesion("1", "x") }
        assertEquals("Credenciales incorrectas", e.mensajeUsuario)
    }

    @Test
    fun `registro publico envia el codigo del perfil y no acepta supervisor`() = runTest {
        coEvery { api.registrar(any()) } returns respuesta()

        repo.registrar("Ana", "Rojas", "123456785", "clave123", PerfilUsuario.Vendedor, "Color", "azul")
        coVerify { api.registrar(match { it.rol == "VENDEDOR" && it.preguntaSeguridad == "Color" }) }

        esperar<AppException.Validacion> {
            repo.registrar("Ana", "Rojas", "1", "x", PerfilUsuario.Supervisor, "p", "r")
        }
    }

    @Test
    fun `el administrador crea supervisores pero no administradores`() = runTest {
        coEvery { api.crearPorAdministrador(any()) } returns respuesta("SUPERVISOR")

        assertEquals(
            PerfilUsuario.Supervisor,
            repo.crearUsuario("A", "B", "1", "c", PerfilUsuario.Supervisor).perfil
        )
        esperar<AppException.Validacion> {
            repo.crearUsuario("A", "B", "1", "c", PerfilUsuario.Administrador)
        }
    }

    @Test
    fun `listar y cambiar estado de usuarios`() = runTest {
        coEvery { api.listar() } returns listOf(respuesta(), respuesta(activo = false))
        coEvery { api.cambiarEstado(7, false) } returns respuesta(activo = false)

        val lista = repo.listarUsuarios()
        assertTrue(lista[0].activo)
        assertFalse(lista[1].activo)
        assertFalse(repo.cambiarEstado(7, false).activo)
    }

    @Test
    fun `recuperacion pide la pregunta y luego cambia la clave`() = runTest {
        coEvery { api.obtenerPregunta(any()) } returns PreguntaResponse("Color")
        coEvery { api.recuperar(any()) } returns mapOf("mensaje" to "ok")

        assertEquals("Color", repo.obtenerPregunta("123456785"))
        repo.recuperarPassword("123456785", "azul", "nueva1234")

        coVerify { api.recuperar(match { it.respuesta == "azul" && it.passwordNueva == "nueva1234" }) }
    }

    @Test
    fun `actualizar perfil envia solo lo escrito y refresca la sesion`() = runTest {
        coEvery { api.iniciarSesion(any()) } returns LoginResponse(respuesta(), "tok")
        repo.iniciarSesion("123456785", "clave")
        coEvery { api.actualizarPerfil(any()) } returns respuesta().copy(nombre = "Ana María")

        repo.actualizarPerfil("Ana María", "Rojas", "", "", " ", null)

        coVerify {
            api.actualizarPerfil(match {
                it.passwordActual == null && it.passwordNueva == null && it.preguntaSeguridad == null
            })
        }
        assertEquals("Ana María", sesion.usuario.value?.nombre)
    }

    @Test
    fun `cerrar sesion limpia la sesion`() = runTest {
        coEvery { api.iniciarSesion(any()) } returns LoginResponse(respuesta(), "tok")
        repo.iniciarSesion("123456785", "clave")

        repo.cerrarSesion()

        assertNull(sesion.usuario.value)
    }
}
