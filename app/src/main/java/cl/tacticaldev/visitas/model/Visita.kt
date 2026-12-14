package cl.tacticaldev.visitas.model

// Modelo de visita técnica recibido y enviado al microservicio de visitas.
data class Visita(
    val id: Int = 0,
    val equipoId: Int,

    // Fecha de registro.
    val fecha: String,

    // Información de la visita.
    val observaciones: String,
    val tecnico: String,

    // Usuario de la aplicación que registró la visita.
    val usuarioRegistro: String? = null,
    val usuarioRegistroId: String? = "",

    // Estado de la visita: true = completada.
    val sincronizada: Boolean = false,

    // Información adicional.
    val rutaFoto: String? = null,
    val latitud: Double? = null,
    val longitud: Double? = null,

    // Datos del lugar y del equipo pedidos en el formulario.
    val estadoEquipo: String? = null,
    val procedencia: String? = null,
    val telefono: String? = null,

    // UUID generado en el teléfono. El backend lo usa para no duplicar
    // una visita que se reenvía después de estar sin conexión.
    val clienteId: String? = null
)
