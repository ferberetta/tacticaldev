package cl.tacticaldev.visitas.data.sesion

import android.content.SharedPreferences
import cl.tacticaldev.visitas.model.Usuario
import cl.tacticaldev.visitas.model.perfil.PerfilUsuario
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// Almacén clave-valor. Interfaz para poder probar la sesión sin Android.
interface AlmacenSesion {
    fun leer(clave: String): String?
    fun guardar(valores: Map<String, String?>)
    fun borrarTodo()
}

class AlmacenPreferencias(private val prefs: SharedPreferences) : AlmacenSesion {
    override fun leer(clave: String): String? = prefs.getString(clave, null)

    override fun guardar(valores: Map<String, String?>) {
        prefs.edit().apply {
            valores.forEach { (clave, valor) -> putString(clave, valor) }
        }.apply()
    }

    override fun borrarTodo() {
        prefs.edit().clear().apply()
    }
}

// Guarda el usuario y el token del login. Así la app sigue abierta sin
// conexión (por ejemplo, en terreno) y la sincronización usa el token.
class SesionRepository(private val almacen: AlmacenSesion) {

    private val _usuario = MutableStateFlow(leerUsuario())
    val usuario: StateFlow<Usuario?> = _usuario.asStateFlow()

    // Se activa cuando el servidor responde 401 a una petición con token.
    private val _vencida = MutableStateFlow(false)
    val vencida: StateFlow<Boolean> = _vencida.asStateFlow()

    val token: String? get() = almacen.leer(TOKEN)

    fun iniciar(usuario: Usuario, token: String) {
        almacen.guardar(
            mapOf(
                TOKEN to token,
                ID to usuario.id.toString(),
                RUT to usuario.rut,
                ROL to usuario.perfil.codigo,
                NOMBRE to usuario.nombre,
                APELLIDO to usuario.apellido,
                PREGUNTA to usuario.preguntaSeguridad
            )
        )
        _vencida.value = false
        _usuario.value = usuario
    }

    fun actualizarUsuario(usuario: Usuario) {
        val token = token ?: return
        iniciar(usuario, token)
    }

    fun cerrar() {
        almacen.borrarTodo()
        _usuario.value = null
    }

    fun marcarVencida() {
        if (_usuario.value != null) {
            cerrar()
            _vencida.value = true
        }
    }

    fun avisoVencidaMostrado() {
        _vencida.value = false
    }

    private fun leerUsuario(): Usuario? {
        if (almacen.leer(TOKEN).isNullOrBlank()) return null
        val perfil = PerfilUsuario.desdeCodigo(almacen.leer(ROL)) ?: return null
        val rut = almacen.leer(RUT) ?: return null
        return Usuario(
            id = almacen.leer(ID)?.toLongOrNull() ?: 0,
            rut = rut,
            perfil = perfil,
            nombre = almacen.leer(NOMBRE).orEmpty(),
            apellido = almacen.leer(APELLIDO).orEmpty(),
            preguntaSeguridad = almacen.leer(PREGUNTA)
        )
    }

    private companion object {
        const val TOKEN = "token"
        const val ID = "id"
        const val RUT = "rut"
        const val ROL = "rol"
        const val NOMBRE = "nombre"
        const val APELLIDO = "apellido"
        const val PREGUNTA = "pregunta"
    }
}
