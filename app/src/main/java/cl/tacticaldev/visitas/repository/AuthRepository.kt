package cl.tacticaldev.visitas.repository

import cl.tacticaldev.visitas.data.error.AppException
import cl.tacticaldev.visitas.data.sesion.SesionRepository
import cl.tacticaldev.visitas.dto.LoginRequest
import cl.tacticaldev.visitas.dto.PerfilRequest
import cl.tacticaldev.visitas.dto.PreguntaRequest
import cl.tacticaldev.visitas.dto.RecuperacionRequest
import cl.tacticaldev.visitas.dto.UsuarioRequest
import cl.tacticaldev.visitas.dto.UsuarioResponse
import cl.tacticaldev.visitas.model.Usuario
import cl.tacticaldev.visitas.model.perfil.PerfilUsuario
import cl.tacticaldev.visitas.network.UsuariosApi

// Cuentas y sesión contra ms-usuarios. Ya no existe un administrador local
// con clave fija en el teléfono: el administrador inicial lo crea el backend.
// Todos los errores salen como AppException con un mensaje para el usuario.
class AuthRepository(
    private val api: UsuariosApi,
    private val sesion: SesionRepository
) {

    suspend fun iniciarSesion(rut: String, password: String): Usuario = llamar {
        val respuesta = api.iniciarSesion(LoginRequest(rut, password))
        if (respuesta.usuario.activo == false) {
            throw AppException.AccesoDenegado("La cuenta está desactivada")
        }
        val usuario = respuesta.usuario.aModelo()
        sesion.iniciar(usuario, respuesta.token)
        usuario
    }

    fun cerrarSesion() = sesion.cerrar()

    // Registro público desde la pantalla de inicio.
    suspend fun registrar(
        nombre: String,
        apellido: String,
        rut: String,
        password: String,
        perfil: PerfilUsuario,
        pregunta: String,
        respuesta: String
    ): Usuario = llamar {
        require(perfil in PerfilUsuario.registroPublico) {
            "El registro público solo permite Técnico o Vendedor"
        }
        api.registrar(
            UsuarioRequest(nombre, apellido, rut, password, perfil.codigo, pregunta, respuesta)
        ).aModelo()
    }

    // Alta hecha por el administrador (puede crear Supervisores).
    suspend fun crearUsuario(
        nombre: String,
        apellido: String,
        rut: String,
        password: String,
        perfil: PerfilUsuario
    ): Usuario = llamar {
        require(perfil in PerfilUsuario.creablesPorAdministrador) {
            "No está permitido crear ese perfil"
        }
        api.crearPorAdministrador(
            UsuarioRequest(nombre, apellido, rut, password, perfil.codigo)
        ).aModelo()
    }

    suspend fun listarUsuarios(): List<CuentaUsuario> = llamar {
        api.listar().map { CuentaUsuario(it.aModelo(), it.activo != false) }
    }

    suspend fun cambiarEstado(id: Long, activo: Boolean): CuentaUsuario = llamar {
        val r = api.cambiarEstado(id, activo)
        CuentaUsuario(r.aModelo(), r.activo != false)
    }

    suspend fun obtenerPregunta(rut: String): String = llamar {
        api.obtenerPregunta(PreguntaRequest(rut)).pregunta
    }

    suspend fun recuperarPassword(rut: String, respuesta: String, nueva: String) = llamar {
        api.recuperar(RecuperacionRequest(rut, respuesta, nueva))
        Unit
    }

    suspend fun actualizarPerfil(
        nombre: String,
        apellido: String,
        passwordActual: String?,
        passwordNueva: String?,
        pregunta: String?,
        respuesta: String?
    ): Usuario = llamar {
        val actualizado = api.actualizarPerfil(
            PerfilRequest(
                nombre = nombre,
                apellido = apellido,
                passwordActual = passwordActual?.takeIf { it.isNotBlank() },
                passwordNueva = passwordNueva?.takeIf { it.isNotBlank() },
                preguntaSeguridad = pregunta?.takeIf { it.isNotBlank() },
                respuestaSeguridad = respuesta?.takeIf { it.isNotBlank() }
            )
        ).aModelo()
        sesion.actualizarUsuario(actualizado)
        actualizado
    }

    private suspend fun <T> llamar(bloque: suspend () -> T): T =
        try {
            bloque()
        } catch (e: IllegalArgumentException) {
            throw AppException.Validacion(e.message ?: "Datos no válidos")
        } catch (e: Exception) {
            throw AppException.desde(e)
        }
}

// Usuario listado en la gestión de usuarios, con su estado.
data class CuentaUsuario(val usuario: Usuario, val activo: Boolean)

internal fun UsuarioResponse.aModelo(): Usuario = Usuario(
    id = id,
    rut = rut,
    perfil = PerfilUsuario.desdeCodigo(rol)
        ?: throw AppException.Validacion("Perfil desconocido: $rol"),
    nombre = nombre.orEmpty(),
    apellido = apellido.orEmpty(),
    preguntaSeguridad = preguntaSeguridad
)
