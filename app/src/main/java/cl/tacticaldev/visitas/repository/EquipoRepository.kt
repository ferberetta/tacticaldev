package cl.tacticaldev.visitas.repository

import cl.tacticaldev.visitas.data.local.EquipoDao
import cl.tacticaldev.visitas.data.local.EquipoEntity
import cl.tacticaldev.visitas.model.Equipo
import cl.tacticaldev.visitas.network.EquiposApi

// Repositorio de equipos: consulta el microservicio y guarda una copia en
// Room para poder registrar visitas sin conexión.
class EquipoRepository(
    private val api: EquiposApi,
    private val dao: EquipoDao
) {

    suspend fun obtenerTodos(): List<Equipo> {
        val equipos = api.obtenerTodos()
        dao.reemplazar(equipos.map { EquipoEntity.desde(it) })
        return equipos
    }

    suspend fun obtenerGuardados(): List<Equipo> =
        dao.obtenerTodos().map { it.aModelo() }

    suspend fun crear(equipo: Equipo): Equipo {
        return api.crear(equipo)
    }

    suspend fun actualizar(equipo: Equipo): Equipo {
        return api.actualizar(equipo.id, equipo)
    }

    suspend fun eliminar(id: Int) {
        api.eliminar(id)
    }
}
