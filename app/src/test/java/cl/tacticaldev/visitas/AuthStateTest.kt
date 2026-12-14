package cl.tacticaldev.visitas

import cl.tacticaldev.visitas.viewmodel.AuthState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthStateTest {

    @Test
    fun `login valido con rut y password`() {
        val state = AuthState(rut = "123456785", password = "123", intento = true)
        assertTrue(state.esValido)
        assertNull(state.errorRut)
        assertNull(state.errorPassword)
    }

    @Test
    fun `sin intento no muestra errores`() {
        val state = AuthState()
        assertNull(state.errorRut)
        assertNull(state.errorPassword)
        assertFalse(state.esValido)
    }

    @Test
    fun `rut vacio y password vacia muestran error`() {
        val state = AuthState(intento = true)
        assertEquals("Ingresa tu RUT", state.errorRut)
        assertEquals("Ingresa tu contraseña", state.errorPassword)
    }

    @Test
    fun `rut invalido muestra error`() {
        val state = AuthState(rut = "123456786", password = "x", intento = true)
        assertEquals("RUT no válido", state.errorRut)
        assertFalse(state.esValido)
    }
}
