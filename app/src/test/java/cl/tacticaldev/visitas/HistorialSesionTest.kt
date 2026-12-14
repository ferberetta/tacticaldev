package cl.tacticaldev.visitas

import cl.tacticaldev.visitas.model.Equipo
import cl.tacticaldev.visitas.model.Usuario
import cl.tacticaldev.visitas.model.Visita
import cl.tacticaldev.visitas.model.perfil.PerfilUsuario
import cl.tacticaldev.visitas.repository.ClimaRepository
import cl.tacticaldev.visitas.repository.EquipoRepository
import cl.tacticaldev.visitas.repository.VisitaLocal
import cl.tacticaldev.visitas.repository.VisitaRepository
import cl.tacticaldev.visitas.util.Conectividad
import cl.tacticaldev.visitas.viewmodel.HistorialViewModel
import cl.tacticaldev.visitas.viewmodel.HistorialViewModelFactory
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// Historial con sesión: qué ve cada perfil y qué pasa al cambiar de usuario.
class HistorialSesionTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val visitaRepo = mockk<VisitaRepository>(relaxUnitFun = true)
    private val equipoRepo = mockk<EquipoRepository>()
    private val climaRepo = mockk<ClimaRepository>()

    private val tecnico = Usuario(rut = "111", perfil = PerfilUsuario.Tecnico)
    private val supervisor = Usuario(rut = "999", perfil = PerfilUsuario.Supervisor)

    private val deTecnico = Visita(id = 1, equipoId = 1, fecha = "", observaciones = "", tecnico = "", usuarioRegistroId = "111", clienteId = "a")
    private val deOtro = deTecnico.copy(id = 2, usuarioRegistroId = "222", clienteId = "b")

    private val sesion = MutableStateFlow<Usuario?>(null)

    private fun crear(red: Conectividad? = null): HistorialViewModel {
        coEvery { equipoRepo.obtenerTodos() } returns listOf(Equipo(1, "Freezer", "Local", "Operativo"))
        every { visitaRepo.observar() } returns MutableStateFlow(
            listOf(VisitaLocal(deTecnico, false), VisitaLocal(deOtro, false))
        )
        coEvery { visitaRepo.refrescar() } returns Unit
        coEvery { visitaRepo.sincronizarPendientes(any()) } returns 0
        return HistorialViewModelFactory(visitaRepo, equipoRepo, climaRepo, red, sesion)
            .create(HistorialViewModel::class.java)
    }

    @Test
    fun `sin sesion no se pide nada al servidor`() {
        val vm = crear()

        coVerify(exactly = 0) { visitaRepo.refrescar() }
        assertEquals(2, vm.todas.value.size)
    }

    @Test
    fun `el tecnico solo ve sus visitas`() {
        val vm = crear()

        sesion.value = tecnico

        assertEquals(listOf("a"), vm.todas.value.map { it.clave })
        coVerify(exactly = 1) { visitaRepo.refrescar() }
    }

    @Test
    fun `el supervisor ve todas`() {
        val vm = crear()

        sesion.value = supervisor

        assertEquals(2, vm.todas.value.size)
    }

    @Test
    fun `al cambiar de usuario se limpia la copia del anterior`() {
        crear()

        sesion.value = tecnico
        sesion.value = supervisor

        coVerify(exactly = 1) { visitaRepo.limpiarCache() }
    }

    @Test
    fun `con red sincroniza solo las pendientes del usuario con sesion`() {
        val red = MutableStateFlow(false)
        crear(object : Conectividad { override val disponible = red })

        // Sin sesión, volver la red no envía nada.
        red.value = true
        coVerify(exactly = 0) { visitaRepo.sincronizarPendientes(any()) }

        red.value = false
        sesion.value = tecnico          // al iniciar sesión: 1 envío
        red.value = true                // al volver la red: otro envío
        coVerify(exactly = 2) { visitaRepo.sincronizarPendientes("111") }
    }

    @Test
    fun `si sincronizar falla no se cae`() {
        val red = MutableStateFlow(false)
        val vm = crear(object : Conectividad { override val disponible = red })
        sesion.value = tecnico
        coEvery { visitaRepo.sincronizarPendientes(any()) } throws IllegalStateException("x")

        red.value = true

        assertTrue(vm.todas.value.isNotEmpty())
    }

    @Test
    fun `actualizar sin sesion no pide nada y con sesion vuelve a descargar`() {
        val vm = crear()

        vm.actualizar()
        coVerify(exactly = 0) { visitaRepo.refrescar() }

        sesion.value = supervisor        // 1 descarga al iniciar sesión
        vm.actualizar()                  // 1 descarga al abrir o deslizar
        coVerify(exactly = 2) { visitaRepo.refrescar() }
        assertEquals(false, vm.actualizando.value)
    }

    @Test
    fun `mientras descarga marca actualizando y no repite la descarga`() {
        val vm = crear()
        sesion.value = supervisor
        val espera = kotlinx.coroutines.CompletableDeferred<Unit>()
        coEvery { visitaRepo.refrescar() } coAnswers { espera.await() }

        vm.actualizar()
        assertEquals(true, vm.actualizando.value)
        vm.actualizar()
        espera.complete(Unit)

        assertEquals(false, vm.actualizando.value)
        coVerify(exactly = 2) { visitaRepo.refrescar() }
    }
}
