package cl.tacticaldev.visitas

import cl.tacticaldev.visitas.util.Validador
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ValidadorTest {

    @Test
    fun rut() {
        assertEquals("Ingresa el RUT", Validador.rut(""))
        assertEquals("RUT no válido", Validador.rut("123456786"))
        assertNull(Validador.rut("123456785"))
        assertEquals("12345670K", Validador.limpiarRut("12.345.670-k99"))
    }

    @Test
    fun nombres() {
        assertEquals("Ingresa el nombre", Validador.nombre(" "))
        assertEquals("Ingresa el apellido", Validador.nombre("", "el apellido"))
        assertEquals("Debe tener al menos 2 letras", Validador.nombre("A"))
        assertEquals("No debe contener números", Validador.nombre("Ana2"))
        assertNull(Validador.nombre("Ana"))
        assertEquals("Falta", Validador.requerido("", "Falta"))
        assertNull(Validador.requerido("x", "Falta"))
    }

    @Test
    fun contrasenas() {
        assertEquals("Ingresa una contraseña", Validador.passwordNueva(""))
        assertEquals("Mínimo 8 caracteres", Validador.passwordNueva("abc1"))
        assertEquals("Usa letras y números", Validador.passwordNueva("abcdefgh"))
        assertEquals("Usa letras y números", Validador.passwordNueva("12345678"))
        assertNull(Validador.passwordNueva("clave1234"))
        assertEquals("Repite la contraseña", Validador.confirmacion("a", ""))
        assertEquals("Las contraseñas no coinciden", Validador.confirmacion("a", "b"))
        assertNull(Validador.confirmacion("a", "a"))
    }

    @Test
    fun preguntaYRespuesta() {
        assertEquals("Escribe una pregunta de seguridad", Validador.pregunta(""))
        assertEquals("La pregunta es muy corta", Validador.pregunta("abc"))
        assertNull(Validador.pregunta("Color favorito"))
        assertEquals("Escribe la respuesta", Validador.respuesta(""))
        assertEquals("La respuesta es muy corta", Validador.respuesta("a"))
        assertNull(Validador.respuesta("azul"))
    }
}
