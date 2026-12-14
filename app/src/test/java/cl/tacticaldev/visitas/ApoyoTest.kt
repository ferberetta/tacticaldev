package cl.tacticaldev.visitas

import cl.tacticaldev.visitas.data.local.EquipoDao
import cl.tacticaldev.visitas.data.local.EquipoEntity
import cl.tacticaldev.visitas.data.local.VisitaEntity
import cl.tacticaldev.visitas.model.Visita
import cl.tacticaldev.visitas.model.clima.ClimaResponse
import cl.tacticaldev.visitas.model.clima.CurrentWeather
import cl.tacticaldev.visitas.network.ClimaApi
import cl.tacticaldev.visitas.repository.AuthRepository
import cl.tacticaldev.visitas.repository.ClimaRepository
import cl.tacticaldev.visitas.repository.EquipoRepository
import cl.tacticaldev.visitas.repository.VisitaLocal
import cl.tacticaldev.visitas.viewmodel.AuthViewModel
import cl.tacticaldev.visitas.viewmodel.AuthViewModelFactory
import cl.tacticaldev.visitas.viewmodel.EquipoViewModel
import cl.tacticaldev.visitas.viewmodel.EquipoViewModelFactory
import cl.tacticaldev.visitas.viewmodel.RegistroViewModel
import cl.tacticaldev.visitas.viewmodel.fabrica
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ApoyoTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `clima devuelve la temperatura actual o null`() = runTest {
        val api = mockk<ClimaApi>()
        coEvery { api.obtenerClima(-33.4, -70.6, true) } returns ClimaResponse(CurrentWeather(21.5))
        coEvery { api.obtenerClima(0.0, 0.0, true) } returns ClimaResponse(null)
        val repo = ClimaRepository(api)

        assertEquals(21.5, repo.obtenerTemperatura(-33.4, -70.6))
        assertNull(repo.obtenerTemperatura(0.0, 0.0))
    }

    @Test
    fun `las fabricas crean el ViewModel pedido`() {
        val auth = mockk<AuthRepository>(relaxed = true)
        val equipos = mockk<EquipoRepository>()
        coEvery { equipos.obtenerTodos() } returns emptyList()

        assertTrue(AuthViewModelFactory(auth).create(AuthViewModel::class.java) is AuthViewModel)
        assertTrue(EquipoViewModelFactory(equipos).create(EquipoViewModel::class.java) is EquipoViewModel)
        assertTrue(fabrica { RegistroViewModel(auth) }.create(RegistroViewModel::class.java) is RegistroViewModel)
    }

    @Test
    fun `reemplazar equipos borra y vuelve a insertar`() = runTest {
        val llamadas = mutableListOf<String>()
        val dao = object : EquipoDao {
            override suspend fun obtenerTodos() = emptyList<EquipoEntity>()
            override suspend fun insertarTodos(equipos: List<EquipoEntity>) { llamadas += "insertar ${equipos.size}" }
            override suspend fun eliminarTodos() { llamadas += "eliminar" }
        }

        dao.reemplazar(listOf(EquipoEntity(1, "a", "b", "c")))

        assertEquals(listOf("eliminar", "insertar 1"), llamadas)
    }

    @Test
    fun `reemplazar visitas enviadas borra las enviadas y guarda las nuevas`() = runTest {
        val dao = DaoEnMemoria()
        val base = Visita(id = 1, equipoId = 1, fecha = "", observaciones = "", tecnico = "")
        dao.guardar(VisitaEntity.desde(base, pendienteEnvio = false))
        dao.guardar(VisitaEntity.desde(base.copy(clienteId = "p"), pendienteEnvio = true))

        dao.reemplazarEnviadas(listOf(VisitaEntity.desde(base.copy(id = 2), pendienteEnvio = false)))
        assertEquals(setOf("p", "srv-2"), dao.filas.keys)

        dao.eliminarTodas()
        assertTrue(dao.filas.isEmpty())
    }

    @Test
    fun `visita local calcula su clave aunque no tenga clienteId`() {
        val base = Visita(id = 4, equipoId = 1, fecha = "", observaciones = "", tecnico = "")
        assertEquals("srv-4", VisitaLocal(base, false).clave)
        assertEquals("x", VisitaLocal(base.copy(clienteId = "x"), true).clave)
        assertEquals(base.copy(clienteId = "srv-4"), VisitaEntity.desde(base, false).aModelo().copy(clienteId = "srv-4"))
    }
}
