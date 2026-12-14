package cl.tacticaldev.visitas.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import cl.tacticaldev.visitas.model.Visita

// Copia local de una visita. La clave es el clienteId (UUID), que existe
// antes de que el servidor asigne un id: así una visita creada sin conexión
// tiene identidad propia y no se duplica al sincronizar.
@Entity(tableName = "visitas")
data class VisitaEntity(
    @PrimaryKey val clave: String,
    val remoteId: Int?,
    val equipoId: Int,
    val fecha: String,
    val observaciones: String,
    val tecnico: String,
    val usuarioRegistro: String?,
    val usuarioRegistroId: String?,
    val completada: Boolean,
    val rutaFoto: String?,
    val latitud: Double?,
    val longitud: Double?,
    val estadoEquipo: String?,
    val procedencia: String?,
    val telefono: String?,
    // true mientras la visita no se ha enviado al servidor.
    val pendienteEnvio: Boolean
) {
    fun aModelo(): Visita = Visita(
        id = remoteId ?: 0,
        equipoId = equipoId,
        fecha = fecha,
        observaciones = observaciones,
        tecnico = tecnico,
        usuarioRegistro = usuarioRegistro,
        usuarioRegistroId = usuarioRegistroId,
        sincronizada = completada,
        rutaFoto = rutaFoto,
        latitud = latitud,
        longitud = longitud,
        estadoEquipo = estadoEquipo,
        procedencia = procedencia,
        telefono = telefono,
        clienteId = clave
    )

    companion object {
        // Las visitas antiguas del servidor no traen clienteId: se usa su id.
        fun claveDe(visita: Visita): String =
            visita.clienteId?.takeIf { it.isNotBlank() } ?: "srv-${visita.id}"

        // Gson puede dejar en null campos no nulos si el JSON los omite,
        // por eso se usa orEmpty() en los textos.
        fun desde(visita: Visita, pendienteEnvio: Boolean): VisitaEntity = VisitaEntity(
            clave = claveDe(visita),
            remoteId = visita.id.takeIf { it > 0 },
            equipoId = visita.equipoId,
            fecha = visita.fecha.orEmpty(),
            observaciones = visita.observaciones.orEmpty(),
            tecnico = visita.tecnico.orEmpty(),
            usuarioRegistro = visita.usuarioRegistro,
            usuarioRegistroId = visita.usuarioRegistroId,
            completada = visita.sincronizada,
            rutaFoto = visita.rutaFoto,
            latitud = visita.latitud,
            longitud = visita.longitud,
            estadoEquipo = visita.estadoEquipo,
            procedencia = visita.procedencia,
            telefono = visita.telefono,
            pendienteEnvio = pendienteEnvio
        )
    }
}

