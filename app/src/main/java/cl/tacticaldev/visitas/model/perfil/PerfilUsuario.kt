package cl.tacticaldev.visitas.model.perfil

import cl.tacticaldev.visitas.model.Visita

// Permisos por rol con herencia y polimorfismo: la clase base define qué
// puede hacer cualquier usuario y cada perfil sobrescribe solo lo que cambia.
// Las pantallas preguntan al perfil ("¿puedes...?") en vez de comparar textos.
// El backend valida los mismos permisos con el token, así que ocultar un
// botón aquí es comodidad, no la única protección.
sealed class PerfilUsuario(
    // Valor que usa el backend (enum Rol de ms-usuarios).
    val codigo: String,
    // Texto que se muestra en pantalla.
    val nombreVisible: String
) {
    // Todos los perfiles registran visitas.
    open val puedeRegistrarVisitas: Boolean = true
    open val puedeGestionarUsuarios: Boolean = false
    open val puedeGestionarEquipos: Boolean = false
    open val puedeVerTodoElHistorial: Boolean = false
    open val puedeEliminarVisitas: Boolean = false

    // Por defecto nadie completa visitas; cada perfil decide.
    open fun puedeCompletar(visita: Visita, rutUsuario: String): Boolean = false

    // ¿Puede ver esta visita en su historial?
    fun puedeVer(visita: Visita, rutUsuario: String): Boolean =
        puedeVerTodoElHistorial || visita.usuarioRegistroId == rutUsuario

    object Administrador : PerfilUsuario("ADMINISTRADOR", "Administrador") {
        override val puedeGestionarUsuarios = true
        override val puedeGestionarEquipos = true
        override val puedeVerTodoElHistorial = true
        override val puedeEliminarVisitas = true
        override fun puedeCompletar(visita: Visita, rutUsuario: String) = true
    }

    // Igual que el administrador, pero sin gestionar usuarios.
    object Supervisor : PerfilUsuario("SUPERVISOR", "Supervisor") {
        override val puedeGestionarEquipos = true
        override val puedeVerTodoElHistorial = true
        override val puedeEliminarVisitas = true
        override fun puedeCompletar(visita: Visita, rutUsuario: String) = true
    }

    // Ve y completa solo sus propias visitas.
    object Tecnico : PerfilUsuario("TECNICO", "Técnico") {
        override fun puedeCompletar(visita: Visita, rutUsuario: String) =
            visita.usuarioRegistroId == rutUsuario
    }

    // Registra visitas y consulta las suyas; no las completa ni elimina.
    object Vendedor : PerfilUsuario("VENDEDOR", "Vendedor")

    companion object {
        val todos: List<PerfilUsuario> get() = listOf(Administrador, Supervisor, Tecnico, Vendedor)

        // Perfiles que se pueden elegir en el registro público.
        val registroPublico: List<PerfilUsuario> get() = listOf(Tecnico, Vendedor)

        // Perfiles que el administrador puede crear (nunca otro administrador).
        val creablesPorAdministrador: List<PerfilUsuario> get() = listOf(Supervisor, Tecnico, Vendedor)

        fun desdeCodigo(codigo: String?): PerfilUsuario? =
            todos.firstOrNull { it.codigo.equals(codigo, ignoreCase = true) }
    }
}
