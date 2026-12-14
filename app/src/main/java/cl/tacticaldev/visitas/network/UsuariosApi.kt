package cl.tacticaldev.visitas.network

import cl.tacticaldev.visitas.dto.LoginRequest
import cl.tacticaldev.visitas.dto.LoginResponse
import cl.tacticaldev.visitas.dto.PerfilRequest
import cl.tacticaldev.visitas.dto.PreguntaRequest
import cl.tacticaldev.visitas.dto.PreguntaResponse
import cl.tacticaldev.visitas.dto.RecuperacionRequest
import cl.tacticaldev.visitas.dto.UsuarioRequest
import cl.tacticaldev.visitas.dto.UsuarioResponse
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface UsuariosApi {

    // Registro público: solo Técnico o Vendedor.
    @POST("api/usuarios")
    suspend fun registrar(@Body request: UsuarioRequest): UsuarioResponse

    @POST("api/usuarios/login")
    suspend fun iniciarSesion(@Body request: LoginRequest): LoginResponse

    @POST("api/usuarios/recuperacion/pregunta")
    suspend fun obtenerPregunta(@Body request: PreguntaRequest): PreguntaResponse

    @POST("api/usuarios/recuperacion")
    suspend fun recuperar(@Body request: RecuperacionRequest): Map<String, String>

    @GET("api/usuarios/perfil")
    suspend fun obtenerPerfil(): UsuarioResponse

    @PUT("api/usuarios/perfil")
    suspend fun actualizarPerfil(@Body request: PerfilRequest): UsuarioResponse

    // Solo Administrador.
    @POST("api/usuarios/admin")
    suspend fun crearPorAdministrador(@Body request: UsuarioRequest): UsuarioResponse

    @GET("api/usuarios")
    suspend fun listar(): List<UsuarioResponse>

    @PATCH("api/usuarios/{id}/estado")
    suspend fun cambiarEstado(@Path("id") id: Long, @Query("activo") activo: Boolean): UsuarioResponse
}
