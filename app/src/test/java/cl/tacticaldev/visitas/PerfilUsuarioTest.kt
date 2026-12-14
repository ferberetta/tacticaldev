package cl.tacticaldev.visitas

import cl.tacticaldev.visitas.model.Visita
import cl.tacticaldev.visitas.model.perfil.PerfilUsuario
import cl.tacticaldev.visitas.model.perfil.PerfilUsuario.Administrador
import cl.tacticaldev.visitas.model.perfil.PerfilUsuario.Supervisor
import cl.tacticaldev.visitas.model.perfil.PerfilUsuario.Tecnico
import cl.tacticaldev.visitas.model.perfil.PerfilUsuario.Vendedor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PerfilUsuarioTest {

    private val propia = Visita(equipoId = 1, fecha = "", observaciones = "", tecnico = "", usuarioRegistroId = "111")
    private val ajena = propia.copy(usuarioRegistroId = "222")

    @Test
    fun `administrador puede todo`() {
        with(Administrador) {
            assertTrue(puedeGestionarUsuarios)
            assertTrue(puedeGestionarEquipos)
            assertTrue(puedeVerTodoElHistorial)
            assertTrue(puedeEliminarVisitas)
            assertTrue(puedeRegistrarVisitas)
            assertTrue(puedeCompletar(ajena, "111"))
        }
    }

    @Test
    fun `supervisor gestiona equipos y ve todo pero no gestiona usuarios`() {
        with(Supervisor) {
            assertFalse(puedeGestionarUsuarios)
            assertTrue(puedeGestionarEquipos)
            assertTrue(puedeVerTodoElHistorial)
            assertTrue(puedeEliminarVisitas)
            assertTrue(puedeCompletar(ajena, "111"))
            assertTrue(puedeVer(ajena, "111"))
        }
    }

    @Test
    fun `tecnico ve y completa solo sus visitas`() {
        with(Tecnico) {
            assertFalse(puedeGestionarUsuarios)
            assertFalse(puedeGestionarEquipos)
            assertFalse(puedeEliminarVisitas)
            assertTrue(puedeCompletar(propia, "111"))
            assertFalse(puedeCompletar(ajena, "111"))
            assertTrue(puedeVer(propia, "111"))
            assertFalse(puedeVer(ajena, "111"))
        }
    }

    @Test
    fun `vendedor solo registra y consulta las suyas`() {
        with(Vendedor) {
            assertTrue(puedeRegistrarVisitas)
            assertFalse(puedeCompletar(propia, "111"))
            assertFalse(puedeEliminarVisitas)
            assertFalse(puedeVer(ajena, "111"))
        }
    }

    @Test
    fun `conversion desde el codigo del backend`() {
        assertEquals(Supervisor, PerfilUsuario.desdeCodigo("SUPERVISOR"))
        assertEquals(Tecnico, PerfilUsuario.desdeCodigo("tecnico"))
        assertNull(PerfilUsuario.desdeCodigo("JEFE"))
        assertNull(PerfilUsuario.desdeCodigo(null))
    }

    @Test
    fun `listas de perfiles permitidos`() {
        assertEquals(listOf(Tecnico, Vendedor), PerfilUsuario.registroPublico)
        assertFalse(Administrador in PerfilUsuario.creablesPorAdministrador)
        assertTrue(Supervisor in PerfilUsuario.creablesPorAdministrador)
        assertEquals(4, PerfilUsuario.todos.size)
        assertEquals("Técnico", Tecnico.nombreVisible)
    }
}
