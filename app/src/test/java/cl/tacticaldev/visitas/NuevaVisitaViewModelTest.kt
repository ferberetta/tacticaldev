package cl.tacticaldev.visitas

import cl.tacticaldev.visitas.viewmodel.NuevaVisitaViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class NuevaVisitaViewModelTest {

    private lateinit var viewModel: NuevaVisitaViewModel

    @Before
    fun setup() {
        viewModel = NuevaVisitaViewModel()
    }

    @Test
    fun `formulario vacio no es valido`() {
        assertFalse(viewModel.state.value.esValido)
        assertFalse(viewModel.guardar())
        assertTrue(viewModel.state.value.intentoGuardar)
    }

    @Test
    fun `formulario completo es valido`() {
        viewModel.cambiarEquipo(cl.tacticaldev.visitas.model.Equipo(id = 1, nombre = "Equipo 1", ubicacion = "Local", estado = "Operativo"))
        viewModel.cambiarEstado("Operativo")
        viewModel.cambiarProcedencia("Lugar test")
        viewModel.cambiarCargo("Técnico")
        viewModel.cambiarTelefono("123456789")
        viewModel.cambiarRut("123456785")
        viewModel.cambiarObservaciones("Observaciones largas de prueba")

        assertTrue(viewModel.state.value.esValido)
        assertTrue(viewModel.guardar())
    }

    @Test
    fun `cambiarTelefono limpia no digitos y corta en 9`() {
        viewModel.cambiarTelefono("123abc456def789000")
        assertEquals("123456789", viewModel.state.value.telefono)
    }

    @Test
    fun `cambiarRut permite k y numeros y pasa a mayusculas limitando a 9`() {
        viewModel.cambiarRut("12345670k2")
        assertEquals("12345670K", viewModel.state.value.rut)
    }

    @Test
    fun `al guardar vacio cada campo muestra su error`() {
        viewModel.guardar()

        with(viewModel.state.value) {
            assertEquals("Selecciona un equipo", errorEquipo)
            assertEquals("Selecciona el estado", errorEstado)
            assertEquals("Escribe la procedencia del lugar", errorProcedencia)
            assertEquals("Ingresa el teléfono de contacto", errorTelefono)
            assertEquals("Selecciona el cargo", errorCargo)
            assertEquals("Ingresa tu RUT", errorRut)
            assertEquals("Escribe al menos 5 caracteres", errorObservaciones)
        }
    }

    @Test
    fun `antes de guardar no se muestran errores`() {
        with(viewModel.state.value) {
            assertNull(errorEquipo)
            assertNull(errorTelefono)
            assertNull(errorRut)
        }
    }

    @Test
    fun `telefono incompleto y rut invalido tienen su propio mensaje`() {
        viewModel.cambiarTelefono("1234")
        viewModel.cambiarRut("123456786")
        viewModel.guardar()

        assertEquals("Debe tener 9 dígitos", viewModel.state.value.errorTelefono)
        assertEquals("RUT no válido", viewModel.state.value.errorRut)
    }

    @Test
    fun `elegir equipo guarda su id y nombre`() {
        viewModel.cambiarEquipo(cl.tacticaldev.visitas.model.Equipo(id = 7, nombre = "Vitrina", ubicacion = "L", estado = "Operativo"))

        assertEquals(7, viewModel.state.value.equipoId)
        assertEquals("Vitrina", viewModel.state.value.equipo)
    }
}
