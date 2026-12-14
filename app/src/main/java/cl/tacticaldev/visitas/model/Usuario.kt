package cl.tacticaldev.visitas.model

import cl.tacticaldev.visitas.model.perfil.PerfilUsuario

// Usuario con sesión iniciada.
data class Usuario(
    val id: Long = 0,
    val rut: String,
    val perfil: PerfilUsuario,
    val nombre: String = "",
    val apellido: String = "",
    val preguntaSeguridad: String? = null
) {
    val nombreCompleto: String get() = "$nombre $apellido".trim()

    // Texto del perfil, como lo mostraba la app antes de los permisos por clase.
    val cargo: String get() = perfil.nombreVisible
}
