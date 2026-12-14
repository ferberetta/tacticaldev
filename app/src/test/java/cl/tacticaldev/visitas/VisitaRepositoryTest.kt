package cl.tacticaldev.visitas

import cl.tacticaldev.visitas.data.local.VisitaDao
import cl.tacticaldev.visitas.data.local.VisitaEntity
import cl.tacticaldev.visitas.model.Visita
import cl.tacticaldev.visitas.network.VisitasApi
import cl.tacticaldev.visitas.repository.ResultadoGuardado
import cl.tacticaldev.visitas.repository.VisitaRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

// DAO en memoria: permite probar el repositorio sin Android ni Room real.
class DaoEnMemoria : VisitaDao {
    val filas = linkedMapOf<String, VisitaEntity>()
    private val flujo = MutableStateFlow<List<VisitaEntity>>(emptyList())
    private fun emitir() { flujo.value = filas.values.toList() }

    override fun observarTodas() = flujo
    override suspend fun buscar(clave: String) = filas[clave]
    override suspend fun pendientes() = filas.values.filter { it.pendienteEnvio }
    override suspend fun guardar(visita: VisitaEntity) { filas[visita.clave] = visita; emitir() }
    override suspend fun guardarTodas(visitas: List<VisitaEntity>) { visitas.forEach { filas[it.clave] = it }; emitir() }
    override suspend fun eliminar(clave: String) { filas.remove(clave); emitir() }
    override suspend fun eliminarEnviadas() { filas.values.removeAll { !it.pendienteEnvio }; emitir() }
    override suspend fun eliminarTodas() { filas.clear(); emitir() }
}

class VisitaRepositoryTest {

    private val api = mockk<VisitasApi>()
    private val dao = DaoEnMemoria()
    private var siguienteId = 0
    private val repo = VisitaRepository(api, dao) { "uuid-${++siguienteId}" }

    private val base = Visita(equipoId = 1, fecha = "13-12-2026", observaciones = "ok", tecnico = "T")

    private fun http(codigo: Int) =
        HttpException(Response.error<Any>(codigo, "".toResponseBody(null)))

    @Test
    fun `crear con red envia la visita con clienteId y la marca enviada`() = runTest {
        coEvery { api.crear(any()) } answers { firstArg<Visita>().copy(id = 10) }

        val resultado = repo.crear(base)

        assertTrue(resultado is ResultadoGuardado.Enviada)
        coVerify { api.crear(match { it.clienteId == "uuid-1" }) }
        val fila = dao.filas.getValue("uuid-1")
        assertFalse(fila.pendienteEnvio)
        assertEquals(10, fila.remoteId)
    }

    @Test
    fun `crear sin red queda pendiente en Room`() = runTest {
        coEvery { api.crear(any()) } throws IOException("sin red")

        val resultado = repo.crear(base)

        assertTrue(resultado is ResultadoGuardado.PendienteDeEnvio)
        assertTrue(dao.filas.getValue("uuid-1").pendienteEnvio)
        assertEquals(1, repo.pendientes())
    }

    @Test
    fun `crear con error 500 o 401 queda pendiente para reintentar`() = runTest {
        coEvery { api.crear(any()) } throws http(503) andThenThrows http(401)

        assertTrue(repo.crear(base) is ResultadoGuardado.PendienteDeEnvio)
        assertTrue(repo.crear(base) is ResultadoGuardado.PendienteDeEnvio)
        assertEquals(2, repo.pendientes())
    }

    @Test(expected = HttpException::class)
    fun `crear rechazado con 400 no queda guardado`() = runTest {
        coEvery { api.crear(any()) } throws http(400)
        try {
            repo.crear(base)
        } finally {
            assertTrue(dao.filas.isEmpty())
        }
    }

    @Test
    fun `sincronizar envia las pendientes una sola vez con el mismo clienteId`() = runTest {
        coEvery { api.crear(any()) } throws IOException("sin red")
        repo.crear(base)
        repo.crear(base)

        coEvery { api.crear(any()) } answers { firstArg<Visita>().copy(id = 20) }
        assertEquals(2, repo.sincronizarPendientes())
        assertEquals(0, repo.sincronizarPendientes())

        // 1 intento fallido al crear + 1 envío al sincronizar; el segundo
        // sincronizar ya no la reenvía.
        coVerify(exactly = 2) { api.crear(match { it.clienteId == "uuid-1" && it.id == 0 }) }
        assertEquals(0, repo.pendientes())
    }

    @Test
    fun `sincronizar se detiene sin red y descarta lo rechazado`() = runTest {
        coEvery { api.crear(any()) } throws IOException("sin red")
        repo.crear(base)
        repo.crear(base)

        assertEquals(0, repo.sincronizarPendientes())
        assertEquals(2, repo.pendientes())

        coEvery { api.crear(any()) } throws http(422)
        repo.sincronizarPendientes()
        assertEquals(0, repo.pendientes())
    }

    @Test
    fun `refrescar reemplaza las enviadas y conserva las pendientes`() = runTest {
        coEvery { api.crear(any()) } throws IOException("sin red")
        repo.crear(base)
        dao.guardar(VisitaEntity.desde(base.copy(id = 99), pendienteEnvio = false))
        coEvery { api.obtenerTodos() } returns listOf(base.copy(id = 5, clienteId = "x"))

        repo.refrescar()

        assertEquals(setOf("uuid-1", "x"), dao.filas.keys)
        val observadas = repo.observar().first()
        assertEquals(2, observadas.size)
    }

    @Test
    fun `completar una pendiente solo cambia Room`() = runTest {
        coEvery { api.crear(any()) } throws IOException("sin red")
        val pendiente = (repo.crear(base) as ResultadoGuardado.PendienteDeEnvio).visita

        repo.completar(pendiente)

        assertTrue(dao.filas.getValue("uuid-1").completada)
        coVerify(exactly = 0) { api.actualizar(any(), any()) }
    }

    @Test
    fun `completar una enviada llama al servidor`() = runTest {
        val enviada = base.copy(id = 7, clienteId = "c7")
        dao.guardar(VisitaEntity.desde(enviada, pendienteEnvio = false))
        coEvery { api.actualizar(7, any()) } answers { secondArg() }

        repo.completar(enviada)

        coVerify { api.actualizar(7, match { it.sincronizada }) }
        assertTrue(dao.filas.getValue("c7").completada)
    }

    @Test
    fun `eliminar una pendiente no llama al servidor`() = runTest {
        coEvery { api.crear(any()) } throws IOException("sin red")
        val pendiente = (repo.crear(base) as ResultadoGuardado.PendienteDeEnvio).visita

        repo.eliminar(pendiente)

        assertNull(dao.filas["uuid-1"])
        coVerify(exactly = 0) { api.eliminar(any()) }
    }

    @Test
    fun `eliminar una enviada llama al servidor y la borra de Room`() = runTest {
        val antigua = base.copy(id = 3)
        dao.guardar(VisitaEntity.desde(antigua, pendienteEnvio = false))
        coEvery { api.eliminar(3) } returns Unit

        repo.eliminar(antigua)

        coVerify { api.eliminar(3) }
        assertNull(dao.filas["srv-3"])
    }

    @Test
    fun `limpiar cache conserva las pendientes`() = runTest {
        coEvery { api.crear(any()) } throws IOException("sin red")
        repo.crear(base)
        dao.guardar(VisitaEntity.desde(base.copy(id = 1), pendienteEnvio = false))

        repo.limpiarCache()

        assertEquals(setOf("uuid-1"), dao.filas.keys)
    }
}
