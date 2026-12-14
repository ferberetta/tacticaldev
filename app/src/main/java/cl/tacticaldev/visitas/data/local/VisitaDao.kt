package cl.tacticaldev.visitas.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface VisitaDao {

    @Query("SELECT * FROM visitas ORDER BY pendienteEnvio DESC, remoteId DESC, fecha DESC")
    fun observarTodas(): Flow<List<VisitaEntity>>

    @Query("SELECT * FROM visitas WHERE clave = :clave")
    suspend fun buscar(clave: String): VisitaEntity?

    @Query("SELECT * FROM visitas WHERE pendienteEnvio = 1")
    suspend fun pendientes(): List<VisitaEntity>

    @Upsert
    suspend fun guardar(visita: VisitaEntity)

    @Upsert
    suspend fun guardarTodas(visitas: List<VisitaEntity>)

    @Query("DELETE FROM visitas WHERE clave = :clave")
    suspend fun eliminar(clave: String)

    @Query("DELETE FROM visitas WHERE pendienteEnvio = 0")
    suspend fun eliminarEnviadas()

    @Query("DELETE FROM visitas")
    suspend fun eliminarTodas()

    // Reemplaza la copia del servidor sin tocar lo que aún no se envía.
    @Transaction
    suspend fun reemplazarEnviadas(visitas: List<VisitaEntity>) {
        eliminarEnviadas()
        guardarTodas(visitas)
    }
}
