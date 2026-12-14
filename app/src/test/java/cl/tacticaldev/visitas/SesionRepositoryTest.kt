package cl.tacticaldev.visitas

import android.content.SharedPreferences
import cl.tacticaldev.visitas.data.sesion.AlmacenPreferencias
import cl.tacticaldev.visitas.data.sesion.AlmacenSesion
import cl.tacticaldev.visitas.data.sesion.SesionRepository
import cl.tacticaldev.visitas.model.Usuario
import cl.tacticaldev.visitas.model.perfil.PerfilUsuario
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlmacenEnMemoria : AlmacenSesion {
    val datos = mutableMapOf<String, String?>()
    override fun leer(clave: String) = datos[clave]
    override fun guardar(valores: Map<String, String?>) { datos.putAll(valores) }
    override fun borrarTodo() = datos.clear()
}

class SesionRepositoryTest {

    private val ana = Usuario(
        id = 5, rut = "123456785", perfil = PerfilUsuario.Supervisor,
        nombre = "Ana", apellido = "Rojas", preguntaSeguridad = "Color"
    )

    @Test
    fun `iniciar guarda el usuario y el token y sobrevive a reiniciar la app`() {
        val almacen = AlmacenEnMemoria()
        SesionRepository(almacen).iniciar(ana, "tok")

        val reabierta = SesionRepository(almacen)
        assertEquals(ana, reabierta.usuario.value)
        assertEquals("tok", reabierta.token)
    }

    @Test
    fun `sin token o con rol desconocido no hay sesion`() {
        val almacen = AlmacenEnMemoria()
        assertNull(SesionRepository(almacen).usuario.value)

        almacen.datos.putAll(mapOf("token" to "t", "rol" to "JEFE", "rut" to "1"))
        assertNull(SesionRepository(almacen).usuario.value)

        almacen.datos["rol"] = "TECNICO"
        almacen.datos.remove("rut")
        assertNull(SesionRepository(almacen).usuario.value)
    }

    @Test
    fun `cerrar borra todo`() {
        val sesion = SesionRepository(AlmacenEnMemoria())
        sesion.iniciar(ana, "tok")
        sesion.cerrar()

        assertNull(sesion.usuario.value)
        assertNull(sesion.token)
    }

    @Test
    fun `marcar vencida cierra la sesion y avisa una vez`() {
        val sesion = SesionRepository(AlmacenEnMemoria())
        sesion.marcarVencida()
        assertFalse(sesion.vencida.value)

        sesion.iniciar(ana, "tok")
        sesion.marcarVencida()
        assertTrue(sesion.vencida.value)
        assertNull(sesion.usuario.value)

        sesion.avisoVencidaMostrado()
        assertFalse(sesion.vencida.value)
    }

    @Test
    fun `actualizar usuario conserva el token`() {
        val sesion = SesionRepository(AlmacenEnMemoria())
        sesion.actualizarUsuario(ana)
        assertNull(sesion.usuario.value)

        sesion.iniciar(ana, "tok")
        sesion.actualizarUsuario(ana.copy(nombre = "Ana María"))
        assertEquals("Ana María", sesion.usuario.value?.nombre)
        assertEquals("tok", sesion.token)
    }

    @Test
    fun `almacen de preferencias usa SharedPreferences`() {
        val editor = mockk<SharedPreferences.Editor>(relaxed = true)
        val prefs = mockk<SharedPreferences>()
        every { prefs.getString("token", null) } returns "x"
        every { prefs.edit() } returns editor
        every { editor.putString(any(), any()) } returns editor
        every { editor.clear() } returns editor

        val almacen = AlmacenPreferencias(prefs)
        assertEquals("x", almacen.leer("token"))
        almacen.guardar(mapOf("a" to "1"))
        almacen.borrarTodo()

        verify { editor.putString("a", "1") }
        verify { editor.clear() }
    }
}
