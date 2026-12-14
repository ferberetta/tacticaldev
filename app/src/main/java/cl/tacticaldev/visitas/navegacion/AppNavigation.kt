package cl.tacticaldev.visitas.navegacion

import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import cl.tacticaldev.visitas.data.sesion.SesionRepository
import cl.tacticaldev.visitas.repository.AuthRepository
import cl.tacticaldev.visitas.ui.EquiposScreen
import cl.tacticaldev.visitas.ui.HomeScreen
import cl.tacticaldev.visitas.ui.SplashScreen
import cl.tacticaldev.visitas.ui.auth.LoginScreen
import cl.tacticaldev.visitas.ui.auth.RecuperarScreen
import cl.tacticaldev.visitas.ui.auth.RegistroScreen
import cl.tacticaldev.visitas.ui.historial.DetalleVisitaScreen
import cl.tacticaldev.visitas.ui.historial.HistorialScreen
import cl.tacticaldev.visitas.ui.perfil.PerfilScreen
import cl.tacticaldev.visitas.ui.usuarios.GestionUsuariosScreen
import cl.tacticaldev.visitas.ui.visita.NuevaVisitaScreen
import cl.tacticaldev.visitas.viewmodel.AuthViewModel
import cl.tacticaldev.visitas.viewmodel.EquipoViewModel
import cl.tacticaldev.visitas.viewmodel.EstadoGuardado
import cl.tacticaldev.visitas.viewmodel.GestionUsuariosViewModel
import cl.tacticaldev.visitas.viewmodel.HistorialViewModel
import cl.tacticaldev.visitas.viewmodel.PerfilViewModel
import cl.tacticaldev.visitas.viewmodel.RecuperarViewModel
import cl.tacticaldev.visitas.viewmodel.RegistroViewModel
import cl.tacticaldev.visitas.viewmodel.fabrica
import kotlinx.coroutines.delay

object Rutas {
    const val SPLASH = "splash"
    const val LOGIN = "login"
    const val HOME = "home"
    const val HISTORIAL = "historial"
    const val DETALLE = "detalle/{clave}"
    const val NUEVA_VISITA = "nueva_visita"
    const val EQUIPOS = "equipos"
    const val GESTION_USUARIOS = "gestion_usuarios"
    const val REGISTRO = "registro"
    const val RECUPERAR = "recuperar"
    const val PERFIL = "perfil"

    fun detalle(clave: String) = "detalle/${Uri.encode(clave)}"
}

@Composable
fun AppNavigation(
    equipoViewModel: EquipoViewModel,
    historialViewModel: HistorialViewModel,
    authRepository: AuthRepository,
    sesion: SesionRepository
) {
    val navController = rememberNavController()
    val context = LocalContext.current

    val todas by historialViewModel.todas.collectAsState()
    val equipos by equipoViewModel.equipos.collectAsState()
    val errorEquipos by equipoViewModel.error.collectAsState()
    val errorHistorial by historialViewModel.error.collectAsState()

    // La sesión se guarda en el teléfono: si ya había una, se entra directo.
    val usuarioLogueado by sesion.usuario.collectAsState()
    val sesionVencida by sesion.vencida.collectAsState()
    val perfil = usuarioLogueado?.perfil

    // Si el servidor rechaza el token, se vuelve al login con un aviso.
    LaunchedEffect(sesionVencida) {
        if (sesionVencida) {
            navController.navigate(Rutas.LOGIN) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    // ERRORES DE EQUIPOS
    LaunchedEffect(errorEquipos) {
        errorEquipos?.let { mensaje ->
            Toast.makeText(
                context,
                mensaje,
                Toast.LENGTH_SHORT
            ).show()

            equipoViewModel.limpiarError()
        }
    }

    // ERRORES DE HISTORIAL
    LaunchedEffect(errorHistorial) {
        errorHistorial?.let { mensaje ->
            Toast.makeText(
                context,
                mensaje,
                Toast.LENGTH_SHORT
            ).show()

            historialViewModel.limpiarError()
        }
    }

    NavHost(
        navController = navController,
        startDestination = if (usuarioLogueado != null) Rutas.HOME else Rutas.LOGIN
    ) {

        // INICIO DE SESIÓN
        composable(Rutas.LOGIN) {
            val loginViewModel: AuthViewModel = viewModel(factory = fabrica { AuthViewModel(authRepository) })
            LoginScreen(
                viewModel = loginViewModel,
                avisoSesion = if (sesionVencida) "Tu sesión venció. Inicia sesión nuevamente." else null,
                onLoginExitoso = {
                    sesion.avisoVencidaMostrado()
                    navController.navigate(Rutas.HOME) {
                        popUpTo(Rutas.LOGIN) {
                            inclusive = true
                        }
                    }
                },
                onRegistrarse = { navController.navigate(Rutas.REGISTRO) },
                onRecuperar = { navController.navigate(Rutas.RECUPERAR) }
            )
        }

        // REGISTRO PÚBLICO (TÉCNICO O VENDEDOR)
        composable(Rutas.REGISTRO) {
            val registroViewModel: RegistroViewModel =
                viewModel(factory = fabrica { RegistroViewModel(authRepository) })
            RegistroScreen(
                viewModel = registroViewModel,
                onVolver = { navController.popBackStack() },
                onRegistrado = { navController.popBackStack() }
            )
        }

        // RECUPERAR CONTRASEÑA CON PREGUNTA DE SEGURIDAD
        composable(Rutas.RECUPERAR) {
            val recuperarViewModel: RecuperarViewModel =
                viewModel(factory = fabrica { RecuperarViewModel(authRepository) })
            RecuperarScreen(
                viewModel = recuperarViewModel,
                onVolver = { navController.popBackStack() },
                onRecuperado = { navController.popBackStack() }
            )
        }

        // MI PERFIL
        composable(Rutas.PERFIL) {
            val usuario = usuarioLogueado
            if (usuario != null) {
                val perfilViewModel: PerfilViewModel =
                    viewModel(factory = fabrica { PerfilViewModel(authRepository, usuario) })
                PerfilScreen(
                    usuario = usuario,
                    viewModel = perfilViewModel,
                    onVolver = { navController.popBackStack() }
                )
            }
        }

        // PANTALLA PRINCIPAL
        composable(Rutas.HOME) {

            val pendientesCount = todas.count {
                !it.visita.sincronizada
            }

            val equiposFallaCount = equipos.count {
                it.estado.equals("Con falla", ignoreCase = true)
            }

            HomeScreen(
                usuario = usuarioLogueado,
                visitasPendientesCount = pendientesCount,
                equiposConFallaCount = equiposFallaCount,

                onRegistrarVisita = {
                    navController.navigate(Rutas.NUEVA_VISITA)
                },

                // ADMINISTRADOR Y SUPERVISOR ENTRAN A EQUIPOS
                onVerEquipos = {
                    if (perfil?.puedeGestionarEquipos == true) {
                        navController.navigate(Rutas.EQUIPOS)
                    } else {
                        Toast.makeText(
                            context,
                            "No tienes permisos para gestionar equipos",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                },

                onVerHistorial = {
                    navController.navigate(Rutas.HISTORIAL)
                },

                // SOLO ADMINISTRADOR PUEDE GESTIONAR USUARIOS
                onGestionarUsuarios = {
                    if (perfil?.puedeGestionarUsuarios == true) {
                        navController.navigate(Rutas.GESTION_USUARIOS)
                    } else {
                        Toast.makeText(
                            context,
                            "No tienes permisos para gestionar usuarios",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                },

                onVerPerfil = {
                    navController.navigate(Rutas.PERFIL)
                },

                onCerrarSesion = {
                    authRepository.cerrarSesion()

                    navController.navigate(Rutas.LOGIN) {
                        popUpTo(Rutas.HOME) {
                            inclusive = true
                        }
                    }
                }
            )
        }

        // GESTIÓN DE USUARIOS: SOLO ADMINISTRADOR
        composable(Rutas.GESTION_USUARIOS) {
            if (perfil?.puedeGestionarUsuarios == true) {
                val gestionViewModel: GestionUsuariosViewModel =
                    viewModel(factory = fabrica { GestionUsuariosViewModel(authRepository) })
                GestionUsuariosScreen(
                    viewModel = gestionViewModel,
                    onVolver = {
                        navController.popBackStack()
                    }
                )
            } else {
                LaunchedEffect(Unit) {
                    Toast.makeText(
                        context,
                        "Acceso restringido al administrador",
                        Toast.LENGTH_SHORT
                    ).show()

                    navController.popBackStack()
                }
            }
        }

        // PANTALLA DE BIENVENIDA
        composable(Rutas.SPLASH) {
            SplashScreen(
                onTerminar = {
                    navController.navigate(Rutas.LOGIN) {
                        popUpTo(Rutas.SPLASH) {
                            inclusive = true
                        }
                    }
                }
            )
        }

        // NUEVA VISITA
        composable(Rutas.NUEVA_VISITA) {

            var fotoUri by remember {
                mutableStateOf<Uri?>(null)
            }

            var latitud by remember {
                mutableStateOf<Double?>(null)
            }

            var longitud by remember {
                mutableStateOf<Double?>(null)
            }

            val estadoGuardado by historialViewModel.guardado.collectAsState()

            // Cada vez que se abre el formulario parte sin resultado previo.
            LaunchedEffect(Unit) {
                historialViewModel.reiniciarGuardado()
            }

            // Se vuelve atrás solo cuando el guardado terminó bien.
            LaunchedEffect(estadoGuardado) {
                if (estadoGuardado is EstadoGuardado.Exito) {
                    delay(1500)
                    navController.popBackStack()
                    historialViewModel.reiniciarGuardado()
                }
            }

            NuevaVisitaScreen(
                equipos = equipos,
                estadoGuardado = estadoGuardado,

                onFotoCapturada = {
                    fotoUri = it
                },

                onFotoEliminada = {
                    fotoUri = null
                },

                onUbicacionObtenida = { lat, lon ->
                    latitud = lat
                    longitud = lon
                },

                onUbicacionEliminada = {
                    latitud = null
                    longitud = null
                },

                onGuardar = {
                        equipoId,
                        estado,
                        procedencia,
                        telefono,
                        cargo,
                        rut,
                        observaciones ->

                    // DATOS DEL USUARIO QUE INICIÓ SESIÓN
                    val nombreUsuario = usuarioLogueado?.nombreCompleto
                        ?.takeIf { it.isNotBlank() }
                        ?: "Usuario desconocido"

                    val identificadorUsuario = usuarioLogueado?.rut
                        ?.takeIf { it.isNotBlank() }
                        ?: ""

                    // CREAR VISITA CON EL USUARIO REGISTRADOR
                    historialViewModel.crearVisita(
                        equipoId = equipoId,
                        estadoEquipo = estado,
                        procedencia = procedencia,
                        telefono = telefono,
                        cargo = cargo,
                        rut = rut,
                        observaciones = observaciones,
                        rutaFoto = fotoUri?.toString(),
                        latitud = latitud,
                        longitud = longitud,
                        usuarioRegistro = nombreUsuario,
                        usuarioRegistroId = identificadorUsuario
                    )
                }
            )
        }

        // EQUIPOS: ADMINISTRADOR Y SUPERVISOR
        composable(Rutas.EQUIPOS) {
            if (perfil?.puedeGestionarEquipos == true) {

                EquiposScreen(
                    viewModel = equipoViewModel,
                    onVolver = {
                        navController.popBackStack()
                    }
                )

            } else {

                LaunchedEffect(Unit) {
                    Toast.makeText(
                        context,
                        "No tienes permisos para gestionar equipos",
                        Toast.LENGTH_SHORT
                    ).show()

                    navController.popBackStack()
                }
            }
        }

        // HISTORIAL
        composable(Rutas.HISTORIAL) {
            HistorialScreen(
                viewModel = historialViewModel,

                onVolver = {
                    navController.popBackStack()
                },

                onNuevaVisita = {
                    navController.navigate(Rutas.NUEVA_VISITA)
                },

                // PROTECCIÓN TAMBIÉN DESDE EL HISTORIAL
                onVerEquipos = if (perfil?.puedeGestionarEquipos == true) {
                    { navController.navigate(Rutas.EQUIPOS) }
                } else null,

                onVisitaClick = { item ->
                    navController.navigate(
                        Rutas.detalle(item.clave)
                    )
                }
            )
        }

        // DETALLE DE VISITA
        composable(Rutas.DETALLE) { entrada ->

            val clave = entrada.arguments?.getString("clave")

            val item = todas.firstOrNull {
                it.clave == clave
            }

            val temperatura by historialViewModel.temperatura.collectAsState()

            if (item != null) {
                DetalleVisitaScreen(
                    item = item,
                    // Solo se muestra la temperatura pedida para ESTA visita.
                    temperatura = temperatura?.takeIf { it.clave == item.clave }?.valor,

                    onCargarTemperatura = { lat, lon ->
                        historialViewModel.cargarTemperatura(item.clave, lat, lon)
                    },

                    onVolver = {
                        navController.popBackStack()
                    },

                    onCompletar = {
                        historialViewModel.marcarCompletada(item.visita)
                        navController.popBackStack()
                    },

                    onEliminar = {
                        historialViewModel.eliminar(item.visita)
                        navController.popBackStack()
                    },

                    puedeCompletar = usuarioLogueado?.let {
                        it.perfil.puedeCompletar(item.visita, it.rut)
                    } ?: false,
                    puedeEliminar = perfil?.puedeEliminarVisitas == true
                )
            }
        }
    }
}
