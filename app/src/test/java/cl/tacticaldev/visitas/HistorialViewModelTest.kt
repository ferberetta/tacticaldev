package cl.tacticaldev.visitas

import cl.tacticaldev.visitas.model.Equipo
import cl.tacticaldev.visitas.model.Visita
import cl.tacticaldev.visitas.repository.ClimaRepository
import cl.tacticaldev.visitas.repository.EquipoRepository
import cl.tacticaldev.visitas.repository.ResultadoGuardado
import cl.tacticaldev.visitas.repository.VisitaLocal
import cl.tacticaldev.visitas.repository.VisitaRepository
import cl.tacticaldev.visitas.util.Conectividad
import cl.tacticaldev.visitas.viewmodel.EstadoGuardado
import cl.tacticaldev.visitas.viewmodel.FiltroHistorial
import cl.tacticaldev.visitas.viewmodel.HistorialViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class HistorialViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val visitaRepo = mockk<VisitaRepository>(relaxUnitFun = true)
    private val equipoRepo = mockk<EquipoRepository>()
    private val climaRepo = mockk<ClimaRepository>()

    private val freezer = Equipo(id = 1, nombre = "Freezer A", ubicacion = "Minimarket Maipú", estado = "Operativo")
    private val conservadora = Equipo(id = 2, nombre = "Conservadora B", ubicacion = "Local Centro", estado = "Operativo")

    private val v1 = Visita(id = 1, equipoId = 1, fecha = "01-01-2026 10:00", observaciones = "Revisión", tecnico = "Técnico 1-9", sincronizada = false, clienteId = "c1")
    private val v2 = Visita(id = 2, equipoId = 2, fecha = "02-01-2026 11:00", observaciones = "Limpieza", tecnico = "Técnico 2-7", sincronizada = true, clienteId = "c2")
    private val v3 = Visita(id = 3, equipoId = 1, fecha = "03-01-2026 12:00", observaciones = "Cambio filtro", tecnico = "Técnico 3-5", sincronizada = true, clienteId = "c3")

    private val locales = MutableStateFlow(
        listOf(VisitaLocal(v3, false), VisitaLocal(v2, false), VisitaLocal(v1, true))
    )

    private fun crearViewModel(
        equipos: List<Equipo> = listOf(freezer, conservadora),
        conectividad: Conectividad? = null
    ): HistorialViewModel {
        coEvery { equipoRepo.obtenerTodos() } returns equipos
        every { visitaRepo.observar() } returns locales
        coEvery { visitaRepo.refrescar() } returns Unit
        coEvery { visitaRepo.sincronizarPendientes(any()) } returns 0
        return HistorialViewModel(visitaRepo, equipoRepo, climaRepo, conectividad, fecha = { "13-12-2026 10:00" })
    }

    private fun TestScope.mantenerSuscrito(vm: HistorialViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.visitasFiltradas.collect { }
        }
    }

    private fun http(codigo: Int) =
        HttpException(Response.error<Any>(codigo, "".toResponseBody(null)))

    // ---------- Carga ----------

    @Test
    fun `muestra las visitas de Room con el equipo de cada una`() {
        val vm = crearViewModel()

        assertEquals(listOf("c3", "c2", "c1"), vm.todas.value.map { it.clave })
        val ultima = vm.todas.value.first()
        assertEquals("Freezer A", ultima.equipoNombre)
        assertEquals("Minimarket Maipú", ultima.puntoVenta)
        assertTrue(vm.todas.value.last().pendienteEnvio)
    }

    @Test
    fun `al iniciar envia las pendientes y refresca desde el servidor`() {
        crearViewModel()

        coVerify(exactly = 1) { visitaRepo.sincronizarPendientes(null) }
        coVerify(exactly = 1) { visitaRepo.refrescar() }
    }

    @Test
    fun `visita de un equipo inexistente muestra equipo desconocido`() {
        locales.value = listOf(VisitaLocal(v1.copy(equipoId = 99), false))
        val vm = crearViewModel()

        assertEquals("Equipo desconocido", vm.todas.value[0].equipoNombre)
        assertEquals("", vm.todas.value[0].puntoVenta)
    }

    @Test
    fun `sin conexion usa los equipos guardados y avisa`() {
        coEvery { equipoRepo.obtenerGuardados() } returns listOf(freezer)
        every { visitaRepo.observar() } returns locales
        coEvery { equipoRepo.obtenerTodos() } throws IOException("sin red")
        coEvery { visitaRepo.refrescar() } throws IOException("sin red")
        coEvery { visitaRepo.sincronizarPendientes(any()) } returns 0

        val vm = HistorialViewModel(visitaRepo, equipoRepo, climaRepo)

        assertEquals("Freezer A", vm.todas.value.first().equipoNombre)
        assertEquals("Sin conexión con el servidor. Mostrando visitas guardadas.", vm.error.value)
    }

    @Test
    fun `al volver la red sincroniza las pendientes`() {
        val red = MutableStateFlow(false)
        val vm = crearViewModel(conectividad = object : Conectividad {
            override val disponible = red
        })
        coEvery { visitaRepo.sincronizarPendientes(any()) } returns 2

        red.value = true

        // Una vez al cargar y otra al volver la red.
        coVerify(exactly = 2) { visitaRepo.sincronizarPendientes(null) }
        assertEquals("Se sincronizaron 2 visita(s) pendientes", vm.error.value)
    }

    // ---------- Filtros ----------

    @Test
    fun `filtros por estado`() = runTest {
        val vm = crearViewModel()
        mantenerSuscrito(vm)

        assertEquals(FiltroHistorial.TODAS, vm.filtro.value)
        assertEquals(3, vm.visitasFiltradas.value.size)

        vm.cambiarFiltro(FiltroHistorial.COMPLETADAS)
        assertEquals(listOf("c3", "c2"), vm.visitasFiltradas.value.map { it.clave })

        vm.cambiarFiltro(FiltroHistorial.PENDIENTES)
        assertEquals(listOf("c1"), vm.visitasFiltradas.value.map { it.clave })
    }

    // ---------- Crear ----------

    private fun HistorialViewModel.crearDePrueba() = crearVisita(
        equipoId = 1,
        estadoEquipo = "Con falla",
        procedencia = "Almacén",
        telefono = "912345678",
        cargo = "Técnico",
        rut = "12.345.678-5",
        observaciones = "Todo ok",
        rutaFoto = "foto.jpg",
        latitud = -33.5,
        longitud = -70.7,
        usuarioRegistro = "Juan Pérez",
        usuarioRegistroId = "123456785"
    )

    @Test
    fun `crear visita envia todos los campos al repositorio`() {
        val vm = crearViewModel()
        val capturada = slot<Visita>()
        coEvery { visitaRepo.crear(capture(capturada)) } answers { ResultadoGuardado.Enviada(capturada.captured) }

        vm.crearDePrueba()

        with(capturada.captured) {
            assertEquals(1, equipoId)
            assertEquals("13-12-2026 10:00", fecha)
            assertEquals("Técnico 12.345.678-5", tecnico)
            assertEquals("Con falla", estadoEquipo)
            assertEquals("Almacén", procedencia)
            assertEquals("912345678", telefono)
            assertEquals("Juan Pérez", usuarioRegistro)
            assertEquals("123456785", usuarioRegistroId)
            assertEquals("foto.jpg", rutaFoto)
            assertEquals(-33.5, latitud)
        }
        assertEquals(EstadoGuardado.Exito(enviadaAlServidor = true), vm.guardado.value)
    }

    @Test
    fun `el estado es Guardando hasta conocer el resultado`() {
        val vm = crearViewModel()
        val respuesta = CompletableDeferred<ResultadoGuardado>()
        coEvery { visitaRepo.crear(any()) } coAnswers { respuesta.await() }

        vm.crearDePrueba()
        assertEquals(EstadoGuardado.Guardando, vm.guardado.value)

        respuesta.complete(ResultadoGuardado.PendienteDeEnvio(v1))
        assertEquals(EstadoGuardado.Exito(enviadaAlServidor = false), vm.guardado.value)
    }

    @Test
    fun `no permite guardar dos veces mientras guarda`() {
        val vm = crearViewModel()
        val respuesta = CompletableDeferred<ResultadoGuardado>()
        coEvery { visitaRepo.crear(any()) } coAnswers { respuesta.await() }

        vm.crearDePrueba()
        vm.crearDePrueba()
        respuesta.complete(ResultadoGuardado.Enviada(v1))

        coVerify(exactly = 1) { visitaRepo.crear(any()) }
    }

    @Test
    fun `crear rechazado por el servidor informa el error`() {
        val vm = crearViewModel()
        coEvery { visitaRepo.crear(any()) } throws http(400)

        vm.crearDePrueba()

        assertEquals(
            EstadoGuardado.Error("No se pudo guardar la visita: Los datos enviados no son válidos."),
            vm.guardado.value
        )
    }

    @Test
    fun `crear con error inesperado informa el error y se puede reiniciar`() {
        val vm = crearViewModel()
        coEvery { visitaRepo.crear(any()) } throws IllegalStateException("disco lleno")

        vm.crearDePrueba()
        assertEquals(EstadoGuardado.Error("No se pudo guardar la visita: disco lleno"), vm.guardado.value)

        vm.reiniciarGuardado()
        assertEquals(EstadoGuardado.Inactivo, vm.guardado.value)
    }

    // ---------- Completar y eliminar ----------

    @Test
    fun `marcar completada llama al repositorio`() {
        val vm = crearViewModel()

        vm.marcarCompletada(v1)

        coVerify(exactly = 1) { visitaRepo.completar(v1) }
        assertNull(vm.error.value)
    }

    @Test
    fun `marcar completada sin red avisa`() {
        val vm = crearViewModel()
        coEvery { visitaRepo.completar(any()) } throws IOException("sin red")

        vm.marcarCompletada(v2)

        assertEquals("Se necesita conexión para completar una visita ya enviada", vm.error.value)
    }

    @Test
    fun `marcar completada con error http avisa el codigo`() {
        val vm = crearViewModel()
        coEvery { visitaRepo.completar(any()) } throws http(403)

        vm.marcarCompletada(v2)

        assertEquals(
            "No se pudo completar la visita: Tu perfil no tiene permiso para esta acción.",
            vm.error.value
        )
    }

    @Test
    fun `eliminar sin permiso muestra el motivo`() {
        val vm = crearViewModel()
        coEvery { visitaRepo.eliminar(any()) } throws http(403)

        vm.eliminar(v2)

        assertEquals(
            "No se pudo eliminar la visita: Tu perfil no tiene permiso para esta acción.",
            vm.error.value
        )
    }

    @Test
    fun `al cargar con sesion vencida muestra el mensaje del servidor`() {
        every { visitaRepo.observar() } returns locales
        coEvery { equipoRepo.obtenerTodos() } returns emptyList()
        coEvery { visitaRepo.refrescar() } throws http(401)
        coEvery { visitaRepo.sincronizarPendientes(any()) } returns 0

        val vm = HistorialViewModel(visitaRepo, equipoRepo, climaRepo)

        assertEquals("Tu sesión no es válida. Inicia sesión nuevamente.", vm.error.value)
    }

    @Test
    fun `eliminar llama al repositorio y sin red avisa`() {
        val vm = crearViewModel()
        vm.eliminar(v1)
        coVerify(exactly = 1) { visitaRepo.eliminar(v1) }

        coEvery { visitaRepo.eliminar(any()) } throws IOException("sin red")
        vm.eliminar(v2)
        assertEquals("Se necesita conexión para eliminar una visita ya enviada", vm.error.value)

        vm.limpiarError()
        assertNull(vm.error.value)
    }

    // ---------- Clima ----------

    @Test
    fun `la temperatura queda asociada a la visita que la pidio`() {
        val vm = crearViewModel()
        coEvery { climaRepo.obtenerTemperatura(-33.5, -70.7) } returns 18.5

        vm.cargarTemperatura("c1", -33.5, -70.7)

        assertEquals("c1", vm.temperatura.value?.clave)
        assertEquals(18.5, vm.temperatura.value?.valor)
    }

    @Test
    fun `al abrir otra visita se limpia la temperatura anterior antes de cargar`() {
        val vm = crearViewModel()
        val segunda = CompletableDeferred<Double?>()
        coEvery { climaRepo.obtenerTemperatura(-33.5, -70.7) } returns 18.5
        coEvery { climaRepo.obtenerTemperatura(-20.0, -70.0) } coAnswers { segunda.await() }

        vm.cargarTemperatura("c1", -33.5, -70.7)
        vm.cargarTemperatura("c2", -20.0, -70.0)

        // Mientras carga la segunda, no queda el valor de la primera.
        assertEquals("c2", vm.temperatura.value?.clave)
        assertNull(vm.temperatura.value?.valor)

        segunda.complete(25.0)
        assertEquals(25.0, vm.temperatura.value?.valor)
    }

    @Test
    fun `sin coordenadas o con error de API la temperatura es null`() {
        val vm = crearViewModel()
        coEvery { climaRepo.obtenerTemperatura(any(), any()) } throws IOException("falla")

        vm.cargarTemperatura("c1", null, null)
        assertNull(vm.temperatura.value?.valor)
        coVerify(exactly = 0) { climaRepo.obtenerTemperatura(any(), any()) }

        vm.cargarTemperatura("c1", -33.5, -70.7)
        assertNull(vm.temperatura.value?.valor)
    }
}
