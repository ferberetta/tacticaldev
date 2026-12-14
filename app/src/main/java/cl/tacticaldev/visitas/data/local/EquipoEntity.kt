package cl.tacticaldev.visitas.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import cl.tacticaldev.visitas.model.Equipo

// Copia local del catálogo de equipos para usarlo sin conexión.
@Entity(tableName = "equipos")
data class EquipoEntity(
    @PrimaryKey val id: Int,
    val nombre: String,
    val ubicacion: String,
    val estado: String
) {
    fun aModelo() = Equipo(id = id, nombre = nombre, ubicacion = ubicacion, estado = estado)

    companion object {
        fun desde(equipo: Equipo) = EquipoEntity(
            id = equipo.id,
            nombre = equipo.nombre,
            ubicacion = equipo.ubicacion,
            estado = equipo.estado
        )
    }
}
