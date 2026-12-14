package cl.tacticaldev.visitas

import cl.tacticaldev.visitas.data.local.EquipoDao
import cl.tacticaldev.visitas.data.local.EquipoEntity
import cl.tacticaldev.visitas.model.Equipo
import cl.tacticaldev.visitas.network.EquiposApi
import cl.tacticaldev.visitas.repository.EquipoRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class EquipoRepositoryTest {

    private val api = mockk<EquiposApi>()
    private val dao = mockk<EquipoDao>(relaxUnitFun = true)
    private val repo = EquipoRepository(api, dao)
    private val freezer = Equipo(id = 1, nombre = "Freezer", ubicacion = "Local", estado = "Operativo")

    @Test
    fun `obtener todos guarda una copia en Room`() = runTest {
        coEvery { api.obtenerTodos() } returns listOf(freezer)

        assertEquals(listOf(freezer), repo.obtenerTodos())
        coVerify { dao.reemplazar(listOf(EquipoEntity.desde(freezer))) }
    }

    @Test
    fun `obtener guardados lee Room`() = runTest {
        coEvery { dao.obtenerTodos() } returns listOf(EquipoEntity.desde(freezer))

        assertEquals(listOf(freezer), repo.obtenerGuardados())
    }

    @Test
    fun `crear actualizar y eliminar delegan en la API`() = runTest {
        coEvery { api.crear(freezer) } returns freezer
        coEvery { api.actualizar(1, freezer) } returns freezer
        coEvery { api.eliminar(1) } returns Unit

        assertEquals(freezer, repo.crear(freezer))
        assertEquals(freezer, repo.actualizar(freezer))
        repo.eliminar(1)

        coVerify { api.eliminar(1) }
    }
}
