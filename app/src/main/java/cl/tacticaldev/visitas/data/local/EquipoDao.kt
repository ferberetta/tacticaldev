package cl.tacticaldev.visitas.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface EquipoDao {

    @Query("SELECT * FROM equipos ORDER BY nombre")
    suspend fun obtenerTodos(): List<EquipoEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertarTodos(equipos: List<EquipoEntity>)

    @Query("DELETE FROM equipos")
    suspend fun eliminarTodos()

    @Transaction
    suspend fun reemplazar(equipos: List<EquipoEntity>) {
        eliminarTodos()
        insertarTodos(equipos)
    }
}
