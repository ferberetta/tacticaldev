package cl.tacticaldev.visitas

import cl.tacticaldev.visitas.data.error.AppException
import cl.tacticaldev.visitas.model.Usuario
import cl.tacticaldev.visitas.model.perfil.PerfilUsuario
import cl.tacticaldev.visitas.repository.AuthRepository
import cl.tacticaldev.visitas.repository.CuentaUsuario
import cl.tacticaldev.visitas.viewmodel.GestionUsuariosViewModel
import cl.tacticaldev.visitas.viewmodel.PerfilViewModel
import cl.tacticaldev.visitas.viewmodel.RecuperarViewModel
import cl.tacticaldev.visitas.viewmodel.RegistroViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class FormulariosViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repo = mockk<AuthRepository>()
    private val ana = Usuario(id = 1, rut = "123456785", perfil = PerfilUsuario.Tecnico, nombre = "Ana", apellido = "Rojas")

    // ---------- Registro ----------

    private fun RegistroViewModel.completar() {
        cambiarNombre("Ana")
        cambiarApellido("Rojas")
        cambiarRut("12.345.678-5")
        cambiarPassword("clave1234")
        cambiarConfirmar("clave1234")
        cambiarPerfil(PerfilUsuario.Tecnico)
        cambiarPregunta("Color favorito")
        cambiarRespuesta("azul")
    }

    @Test
    fun `registro vacio muestra un error por campo y no llama al servidor`() {
        val vm = RegistroViewModel(repo)

        vm.enviar()

        with(vm.state.value) {
            assertEquals("Ingresa el nombre", errorNombre)
            assertEquals("Ingresa el apellido", errorApellido)
            assertEquals("Ingresa el RUT", errorRut)
            assertEquals("Ingresa una contraseña", errorPassword)
            assertEquals("Repite la contraseña", errorConfirmar)
            assertEquals("Elige un perfil", errorPerfil)
            assertEquals("Escribe una pregunta de seguridad", errorPregunta)
            assertEquals("Escribe la respuesta", errorRespuesta)
        }
        coVerify(exactly = 0) { repo.registrar(any(), any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun `sin intento no se muestran errores`() {
        val vm = RegistroViewModel(repo)
        assertNull(vm.state.value.errorNombre)
        assertFalse(vm.state.value.esValido)
    }

    @Test
    fun `registro no permite elegir supervisor ni administrador`() {
        val vm = RegistroViewModel(repo)

        vm.cambiarPerfil(PerfilUsuario.Supervisor)
        vm.cambiarPerfil(PerfilUsuario.Administrador)

        assertNull(vm.state.value.perfil)
        assertEquals(listOf(PerfilUsuario.Tecnico, PerfilUsuario.Vendedor), vm.perfilesDisponibles)
    }

    @Test
    fun `registro valido llama al repositorio y marca exito`() {
        coEvery { repo.registrar(any(), any(), any(), any(), any(), any(), any()) } returns ana
        val vm = RegistroViewModel(repo)
        vm.completar()

        vm.enviar()

        coVerify {
            repo.registrar("Ana", "Rojas", "123456785", "clave1234", PerfilUsuario.Tecnico, "Color favorito", "azul")
        }
        assertTrue(vm.state.value.exito)
        assertFalse(vm.state.value.enviando)
    }

    @Test
    fun `registro con error del servidor lo muestra y editar lo limpia`() {
        coEvery { repo.registrar(any(), any(), any(), any(), any(), any(), any()) } throws
                AppException.Validacion("El RUT ya esta registrado")
        val vm = RegistroViewModel(repo)
        vm.completar()

        vm.enviar()
        assertEquals("El RUT ya esta registrado", vm.state.value.mensajeError)

        vm.cambiarNombre("Ana María")
        assertNull(vm.state.value.mensajeError)
    }

    @Test
    fun `no se envia dos veces mientras espera`() {
        val respuesta = CompletableDeferred<Usuario>()
        coEvery { repo.registrar(any(), any(), any(), any(), any(), any(), any()) } coAnswers { respuesta.await() }
        val vm = RegistroViewModel(repo)
        vm.completar()

        vm.enviar()
        assertTrue(vm.state.value.enviando)
        vm.enviar()
        respuesta.complete(ana)

        coVerify(exactly = 1) { repo.registrar(any(), any(), any(), any(), any(), any(), any()) }
    }

    // ---------- Recuperar ----------

    @Test
    fun `recuperar valida el rut antes de pedir la pregunta`() {
        coEvery { repo.obtenerPregunta("123456785") } returns "Color favorito"
        val vm = RecuperarViewModel(repo)

        vm.buscarPregunta()
        assertEquals("Ingresa el RUT", vm.state.value.errorRut)

        vm.cambiarRut("123456785")
        vm.buscarPregunta()
        assertEquals("Color favorito", vm.state.value.pregunta)
        assertFalse(vm.state.value.buscandoPregunta)
    }

    @Test
    fun `recuperar con rut sin pregunta muestra el error`() {
        coEvery { repo.obtenerPregunta(any()) } throws AppException.NoEncontrado("No hay una pregunta")
        val vm = RecuperarViewModel(repo)
        vm.cambiarRut("123456785")

        vm.buscarPregunta()

        assertNull(vm.state.value.pregunta)
        assertEquals("No hay una pregunta", vm.state.value.mensajeError)
    }

    @Test
    fun `recuperar cambia la clave con respuesta correcta`() {
        coEvery { repo.obtenerPregunta(any()) } returns "Color"
        coEvery { repo.recuperarPassword(any(), any(), any()) } returns Unit
        val vm = RecuperarViewModel(repo)
        vm.cambiarRut("123456785")
        vm.buscarPregunta()

        vm.enviar()
        assertEquals("Escribe la respuesta", vm.state.value.errorRespuesta)
        assertEquals("Ingresa una contraseña", vm.state.value.errorPassword)
        assertEquals("Repite la contraseña", vm.state.value.errorConfirmar)

        vm.cambiarRespuesta("azul")
        vm.cambiarPassword("nueva1234")
        vm.cambiarConfirmar("nueva1234")
        vm.enviar()

        coVerify { repo.recuperarPassword("123456785", "azul", "nueva1234") }
        assertTrue(vm.state.value.exito)
    }

    @Test
    fun `cambiar el rut borra la pregunta encontrada`() {
        coEvery { repo.obtenerPregunta(any()) } returns "Color"
        val vm = RecuperarViewModel(repo)
        vm.cambiarRut("123456785")
        vm.buscarPregunta()

        vm.cambiarRut("12345670K")

        assertNull(vm.state.value.pregunta)
        assertFalse(vm.state.value.esValido)
    }

    // ---------- Perfil ----------

    @Test
    fun `perfil parte con los datos del usuario y guarda el nombre sin pedir clave`() {
        coEvery { repo.actualizarPerfil(any(), any(), any(), any(), any(), any()) } returns ana.copy(nombre = "Ana María")
        val vm = PerfilViewModel(repo, ana)
        assertEquals("Ana", vm.state.value.nombre)

        vm.cambiarNombre("Ana María")
        vm.enviar()

        assertTrue(vm.state.value.exito)
        coVerify { repo.actualizarPerfil("Ana María", "Rojas", "", "", "", "") }
    }

    @Test
    fun `cambiar la clave exige la actual y la confirmacion`() {
        val vm = PerfilViewModel(repo, ana)

        vm.cambiarPasswordNueva("nueva1234")
        vm.enviar()

        with(vm.state.value) {
            assertEquals("Ingresa tu contraseña actual para confirmar", errorPasswordActual)
            assertEquals("Repite la contraseña", errorConfirmar)
            assertNull(errorPasswordNueva)
        }
        coVerify(exactly = 0) { repo.actualizarPerfil(any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun `cambiar la pregunta exige respuesta y limpia los campos al guardar`() {
        coEvery { repo.actualizarPerfil(any(), any(), any(), any(), any(), any()) } returns
                ana.copy(preguntaSeguridad = "Ciudad natal")
        val vm = PerfilViewModel(repo, ana)

        vm.cambiarPregunta("Ciudad natal")
        vm.cambiarPasswordActual("clave1234")
        vm.enviar()
        assertEquals("Escribe la respuesta", vm.state.value.errorRespuesta)

        vm.cambiarRespuesta("Talca")
        vm.enviar()

        with(vm.state.value) {
            assertTrue(exito)
            assertEquals("Ciudad natal", preguntaActual)
            assertEquals("", passwordActual)
            assertEquals("", respuesta)
        }
    }

    @Test
    fun `perfil invalido muestra errores de nombre`() {
        val vm = PerfilViewModel(repo, ana)
        vm.cambiarNombre("")
        vm.cambiarApellido("R2")
        vm.cambiarConfirmar("x")
        vm.enviar()

        assertEquals("Ingresa el nombre", vm.state.value.errorNombre)
        assertEquals("No debe contener números", vm.state.value.errorApellido)
        assertEquals("Ingresa una contraseña", vm.state.value.errorPasswordNueva)
        assertNull(vm.state.value.errorPregunta)
    }

    @Test
    fun `perfil con error del servidor lo muestra`() {
        coEvery { repo.actualizarPerfil(any(), any(), any(), any(), any(), any()) } throws
                AppException.Validacion("La contrasena actual no es correcta")
        val vm = PerfilViewModel(repo, ana)
        vm.cambiarPasswordActual("mala")
        vm.cambiarPasswordNueva("nueva1234")
        vm.cambiarConfirmar("nueva1234")

        vm.enviar()

        assertEquals("La contrasena actual no es correcta", vm.state.value.mensajeError)
    }

    // ---------- Gestion de usuarios ----------

    @Test
    fun `gestion carga la lista y crea un supervisor`() {
        coEvery { repo.listarUsuarios() } returns listOf(CuentaUsuario(ana, true))
        coEvery { repo.crearUsuario(any(), any(), any(), any(), any()) } returns ana
        val vm = GestionUsuariosViewModel(repo)
        assertEquals(1, vm.usuarios.value.size)

        vm.cambiarNombre("Sara")
        vm.cambiarApellido("Diaz")
        vm.cambiarRut("12345670K")
        vm.cambiarPassword("clave1234")
        vm.cambiarPerfil(PerfilUsuario.Supervisor)
        vm.cambiarPerfil(PerfilUsuario.Administrador)
        vm.enviar()

        coVerify { repo.crearUsuario("Sara", "Diaz", "12345670K", "clave1234", PerfilUsuario.Supervisor) }
        assertTrue(vm.state.value.exito)
        assertEquals("", vm.state.value.nombre)
        coVerify(exactly = 2) { repo.listarUsuarios() }
    }

    @Test
    fun `gestion valida cada campo`() {
        coEvery { repo.listarUsuarios() } returns emptyList()
        val vm = GestionUsuariosViewModel(repo)

        vm.enviar()

        with(vm.state.value) {
            assertEquals("Ingresa el nombre", errorNombre)
            assertEquals("Ingresa el apellido", errorApellido)
            assertEquals("Ingresa el RUT", errorRut)
            assertEquals("Ingresa una contraseña", errorPassword)
        }
    }

    @Test
    fun `gestion activa y desactiva cuentas pero no al administrador`() {
        val admin = CuentaUsuario(ana.copy(id = 9, perfil = PerfilUsuario.Administrador), true)
        val tecnico = CuentaUsuario(ana, true)
        coEvery { repo.listarUsuarios() } returns listOf(admin, tecnico)
        coEvery { repo.cambiarEstado(1, false) } returns tecnico.copy(activo = false)
        val vm = GestionUsuariosViewModel(repo)

        vm.cambiarEstado(admin)
        vm.cambiarEstado(tecnico)

        coVerify(exactly = 0) { repo.cambiarEstado(9, any()) }
        assertFalse(vm.usuarios.value[1].activo)
        assertTrue(vm.usuarios.value[0].activo)
    }

    @Test
    fun `gestion sin permiso o sin red muestra el error de la lista`() {
        coEvery { repo.listarUsuarios() } throws AppException.AccesoDenegado("Sin permiso")
        val vm = GestionUsuariosViewModel(repo)

        assertEquals("Sin permiso", vm.errorLista.value)

        coEvery { repo.cambiarEstado(any(), any()) } throws AppException.SinConexion()
        vm.cambiarEstado(CuentaUsuario(ana, true))
        assertEquals("No se pudo conectar con el servidor. Revisa tu conexión.", vm.errorLista.value)
    }
}
