package cl.tacticaldev.visitas

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import cl.tacticaldev.visitas.data.local.AppDatabase
import cl.tacticaldev.visitas.data.sesion.AlmacenPreferencias
import cl.tacticaldev.visitas.data.sesion.SesionRepository
import cl.tacticaldev.visitas.navegacion.AppNavigation
import cl.tacticaldev.visitas.network.ApiClient
import cl.tacticaldev.visitas.repository.AuthRepository
import cl.tacticaldev.visitas.repository.ClimaRepository
import cl.tacticaldev.visitas.repository.EquipoRepository
import cl.tacticaldev.visitas.repository.VisitaRepository
import cl.tacticaldev.visitas.ui.theme.TacticalDEVTheme
import cl.tacticaldev.visitas.util.ConectividadAndroid
import cl.tacticaldev.visitas.viewmodel.EquipoViewModel
import cl.tacticaldev.visitas.viewmodel.EquipoViewModelFactory
import cl.tacticaldev.visitas.viewmodel.HistorialViewModel
import cl.tacticaldev.visitas.viewmodel.HistorialViewModelFactory

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Sesión guardada en el teléfono; el token viaja en cada petición.
        val sesion = SesionRepository(
            AlmacenPreferencias(getSharedPreferences("sesion", MODE_PRIVATE))
        )
        ApiClient.configurar(token = { sesion.token }, alVencer = { sesion.marcarVencida() })
        val authRepository = AuthRepository(ApiClient.usuariosApi, sesion)

        val db = AppDatabase.obtener(applicationContext)
        val equipoRepository = EquipoRepository(ApiClient.equiposApi, db.equipoDao())
        val visitaRepository = VisitaRepository(ApiClient.visitasApi, db.visitaDao())
        val climaRepository = ClimaRepository(ApiClient.climaApi)

        val equipoViewModel = ViewModelProvider(
            this, EquipoViewModelFactory(equipoRepository, sesion.usuario)
        )[EquipoViewModel::class.java]

        val historialViewModel = ViewModelProvider(
            this, HistorialViewModelFactory(
                visitaRepository,
                equipoRepository,
                climaRepository,
                ConectividadAndroid(applicationContext),
                sesion.usuario
            )
        )[HistorialViewModel::class.java]

        setContent {
            TacticalDEVTheme {
                AppNavigation(
                    equipoViewModel = equipoViewModel,
                    historialViewModel = historialViewModel,
                    authRepository = authRepository,
                    sesion = sesion
                )
            }
        }
    }
}
