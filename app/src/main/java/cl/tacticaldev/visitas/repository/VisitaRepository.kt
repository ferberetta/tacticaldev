package cl.tacticaldev.visitas.repository

import cl.tacticaldev.visitas.data.local.VisitaDao
import cl.tacticaldev.visitas.data.local.VisitaEntity
import cl.tacticaldev.visitas.model.Visita
import cl.tacticaldev.visitas.network.VisitasApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException
import java.io.IOException
import java.util.UUID

// Resultado de guardar una visita: la pantalla solo informa cuando lo conoce.
sealed class ResultadoGuardado {
    data class Enviada(val visita: Visita) : ResultadoGuardado()
    data class PendienteDeEnvio(val visita: Visita) : ResultadoGuardado()
}

// Visita tal como se muestra: el modelo más si falta enviarla al servidor.
data class VisitaLocal(
    val visita: Visita,
    val pendienteEnvio: Boolean
) {
    val clave: String get() = visita.clienteId ?: "srv-${visita.id}"
}

// Repositorio de visitas: Room es la fuente de verdad de la pantalla y
// Retrofit la sincroniza con el microservicio.
class VisitaRepository(
    private val api: VisitasApi,
    private val dao: VisitaDao,
    private val generarId: () -> String = { UUID.randomUUID().toString() }
) {
    private val mutexSync = Mutex()

    fun observar(): Flow<List<VisitaLocal>> =
        dao.observarTodas().map { lista ->
            lista.map { VisitaLocal(it.aModelo(), it.pendienteEnvio) }
        }

    // Descarga las visitas del servidor y reemplaza la copia local enviada.
    suspend fun refrescar() {
        val remotas = api.obtenerTodos()
        dao.reemplazarEnviadas(remotas.map { VisitaEntity.desde(it, pendienteEnvio = false) })
    }

    // Guarda primero en Room y después intenta enviarla. Sin red, queda
    // pendiente y se reintenta en sincronizarPendientes().
    suspend fun crear(visita: Visita): ResultadoGuardado {
        val conId = visita.copy(id = 0, clienteId = visita.clienteId ?: generarId())
        dao.guardar(VisitaEntity.desde(conId, pendienteEnvio = true))

        return try {
            val enviada = enviar(conId)
            ResultadoGuardado.Enviada(enviada)
        } catch (e: IOException) {
            ResultadoGuardado.PendienteDeEnvio(conId)
        } catch (e: HttpException) {
            if (e.code() >= 500 || e.code() == 401) {
                // Falla temporal o sesión vencida: se conserva para reintentar.
                ResultadoGuardado.PendienteDeEnvio(conId)
            } else {
                // Rechazo definitivo (datos inválidos o sin permiso): no se reintenta.
                dao.eliminar(VisitaEntity.claveDe(conId))
                throw e
            }
        }
    }

    // Envía las visitas pendientes. El Mutex evita dos sincronizaciones a la
    // vez y el clienteId evita duplicados si el servidor ya la había recibido.
    // Solo se envían las del usuario con sesión, porque el backend toma el
    // autor desde el token.
    suspend fun sincronizarPendientes(rutUsuario: String? = null): Int = mutexSync.withLock {
        var enviadas = 0
        val pendientes = dao.pendientes().filter {
            rutUsuario == null || it.usuarioRegistroId == rutUsuario
        }
        for (pendiente in pendientes) {
            try {
                enviar(pendiente.aModelo())
                enviadas++
            } catch (e: IOException) {
                break // sin red: se reintenta cuando vuelva la conexión
            } catch (e: HttpException) {
                if (e.code() in 400..499 && e.code() != 401) {
                    dao.eliminar(pendiente.clave)
                }
            }
        }
        enviadas
    }

    suspend fun pendientes(): Int = dao.pendientes().size

    // Marca una visita como completada. Si aún no se envía, basta con
    // cambiarla en Room: el dato viaja al servidor al sincronizar.
    suspend fun completar(visita: Visita) {
        val clave = VisitaEntity.claveDe(visita)
        val local = dao.buscar(clave)
        if (local != null && local.pendienteEnvio) {
            dao.guardar(local.copy(completada = true))
            return
        }
        val actualizada = api.actualizar(visita.id, visita.copy(sincronizada = true))
        dao.guardar(VisitaEntity.desde(actualizada.conClave(clave), pendienteEnvio = false))
    }

    suspend fun eliminar(visita: Visita) {
        val clave = VisitaEntity.claveDe(visita)
        val local = dao.buscar(clave)
        if (local == null || !local.pendienteEnvio) {
            api.eliminar(visita.id)
        }
        dao.eliminar(clave)
    }

    // Borra la copia local (al cambiar de usuario) conservando lo no enviado.
    suspend fun limpiarCache() = dao.eliminarEnviadas()

    private suspend fun enviar(visita: Visita): Visita {
        val clave = VisitaEntity.claveDe(visita)
        val respuesta = api.crear(visita)
        val guardada = respuesta.conClave(clave)
        dao.guardar(VisitaEntity.desde(guardada, pendienteEnvio = false))
        return guardada
    }

    // Conserva la clave local aunque el servidor no devuelva clienteId.
    private fun Visita.conClave(clave: String): Visita =
        if (clave.startsWith("srv-")) this else copy(clienteId = clave)
}
