package cl.tacticaldev.visitas

import cl.tacticaldev.visitas.data.error.AppException
import cl.tacticaldev.visitas.model.Usuario
import cl.tacticaldev.visitas.model.perfil.PerfilUsuario
import cl.tacticaldev.visitas.repository.AuthRepository
import cl.tacticaldev.visitas.viewmodel.AuthViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class AuthViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repo = mockk<AuthRepository>()
    private lateinit var viewModel: AuthViewModel

    @Before
    fun setup() {
        viewModel = AuthViewModel(repo)
    }

    @Test
    fun `login correcto devuelve usuario y limpia el rut`() {
        coEvery { repo.iniciarSesion("123456785", "pass") } returns
                Usuario(rut = "123456785", perfil = PerfilUsuario.Tecnico)

        viewModel.cambiarRut("12.345.678-5")
        viewModel.cambiarPassword("pass")
        viewModel.enviar()

        assertNotNull(viewModel.state.value.usuario)
        assertNull(viewModel.state.value.mensaje)
        assertFalse(viewModel.state.value.cargando)
    }

    @Test
    fun `credenciales incorrectas muestran mensaje propio`() {
        coEvery { repo.iniciarSesion(any(), any()) } throws AppException.NoAutorizado("Credenciales incorrectas")

        viewModel.cambiarRut("123456785")
        viewModel.cambiarPassword("pass")
        viewModel.enviar()

        assertNull(viewModel.state.value.usuario)
        assertEquals("RUT o contraseña incorrectos", viewModel.state.value.mensaje)
    }

    @Test
    fun `sin conexion o cuenta desactivada muestran el mensaje del error`() {
        coEvery { repo.iniciarSesion(any(), any()) } throws AppException.SinConexion()

        viewModel.cambiarRut("123456785")
        viewModel.cambiarPassword("pass")
        viewModel.enviar()
        assertEquals("No se pudo conectar con el servidor. Revisa tu conexión.", viewModel.state.value.mensaje)

        coEvery { repo.iniciarSesion(any(), any()) } throws AppException.AccesoDenegado("La cuenta está desactivada")
        viewModel.enviar()
        assertEquals("La cuenta está desactivada", viewModel.state.value.mensaje)
    }

    @Test
    fun `formulario invalido no llama al repositorio`() {
        viewModel.enviar()

        coVerify(exactly = 0) { repo.iniciarSesion(any(), any()) }
        assertEquals("Ingresa tu RUT", viewModel.state.value.errorRut)
    }
}
