package cl.tacticaldev.visitas.network

import cl.tacticaldev.visitas.BuildConfig
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {

    // Las URL propias vienen de BuildConfig (ver app/build.gradle.kts):
    // se cambian desde local.properties o gradle.properties sin tocar código.
    private val URL_EQUIPOS = BuildConfig.URL_EQUIPOS
    private val URL_VISITAS = BuildConfig.URL_VISITAS
    private val URL_USUARIOS = BuildConfig.URL_USUARIOS
    private const val URL_CLIMA = "https://api.open-meteo.com/"

    // Se configura una vez al iniciar la app (MainActivity) con la sesión.
    @Volatile
    private var proveedorToken: () -> String? = { null }

    @Volatile
    private var alVencerSesion: () -> Unit = {}

    fun configurar(token: () -> String?, alVencer: () -> Unit) {
        proveedorToken = token
        alVencerSesion = alVencer
    }

    // Cliente para los microservicios propios: lleva el token de sesión.
    private val okHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor({ proveedorToken() }, { alVencerSesion() }))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    // Cliente para la API externa del clima: sin token.
    private val okHttpExterno by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    val equiposApi: EquiposApi by lazy {
        Retrofit.Builder()
            .baseUrl(URL_EQUIPOS)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(EquiposApi::class.java)
    }

    val visitasApi: VisitasApi by lazy {
        Retrofit.Builder()
            .baseUrl(URL_VISITAS)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(VisitasApi::class.java)
    }

    val climaApi: ClimaApi by lazy {
        Retrofit.Builder()
            .baseUrl(URL_CLIMA)
            .client(okHttpExterno)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ClimaApi::class.java)
    }

    val usuariosApi: UsuariosApi by lazy {
        Retrofit.Builder()
            .baseUrl(URL_USUARIOS)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(UsuariosApi::class.java)
    }
}