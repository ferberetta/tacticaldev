package cl.tacticaldev.visitas.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cl.tacticaldev.visitas.ui.components.AvisoFormulario
import cl.tacticaldev.visitas.ui.components.BotonEnviar
import cl.tacticaldev.visitas.ui.components.CampoFormulario
import cl.tacticaldev.visitas.ui.components.CampoSeleccion
import cl.tacticaldev.visitas.ui.components.RutVisualTransformation
import cl.tacticaldev.visitas.viewmodel.RegistroViewModel
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegistroScreen(
    viewModel: RegistroViewModel,
    onVolver: () -> Unit,
    onRegistrado: () -> Unit
) {
    val form by viewModel.state.collectAsState()

    LaunchedEffect(form.exito) {
        if (form.exito) {
            delay(1500)
            onRegistrado()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Crear cuenta") },
                navigationIcon = {
                    IconButton(onClick = onVolver) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Registro de usuario",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Las cuentas de Supervisor las crea el administrador.",
                style = MaterialTheme.typography.bodyMedium
            )

            CampoFormulario(form.nombre, viewModel::cambiarNombre, "Nombre", Icons.Default.Person, form.errorNombre)
            CampoFormulario(form.apellido, viewModel::cambiarApellido, "Apellido", Icons.Default.Person, form.errorApellido)
            CampoFormulario(
                form.rut, viewModel::cambiarRut, "RUT", Icons.Default.Badge, form.errorRut,
                placeholder = "Ej. 12.345.678-5",
                tipoTeclado = KeyboardType.Ascii,
                transformacion = RutVisualTransformation()
            )
            CampoSeleccion(
                etiqueta = "Perfil",
                icono = Icons.Default.Work,
                opciones = viewModel.perfilesDisponibles,
                seleccionada = form.perfil,
                texto = { it.nombreVisible },
                onSeleccion = viewModel::cambiarPerfil,
                error = form.errorPerfil
            )
            CampoFormulario(
                form.password, viewModel::cambiarPassword, "Contraseña", Icons.Default.Lock,
                form.errorPassword, esPassword = true
            )
            CampoFormulario(
                form.confirmar, viewModel::cambiarConfirmar, "Repetir contraseña", Icons.Default.LockReset,
                form.errorConfirmar, esPassword = true
            )

            Text(
                text = "Pregunta de seguridad",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Te la pediremos si olvidas tu contraseña.",
                style = MaterialTheme.typography.bodySmall
            )
            CampoFormulario(
                form.pregunta, viewModel::cambiarPregunta, "Pregunta", Icons.Default.Quiz,
                form.errorPregunta, placeholder = "Ej. Nombre de mi primera mascota"
            )
            CampoFormulario(
                form.respuesta, viewModel::cambiarRespuesta, "Respuesta", Icons.Default.QuestionAnswer,
                form.errorRespuesta, esPassword = true
            )

            form.mensajeError?.let { AvisoFormulario(it, exito = false) }
            if (form.exito) {
                AvisoFormulario("Cuenta creada. Ya puedes iniciar sesión.", exito = true)
            }

            BotonEnviar(
                texto = "Crear cuenta",
                textoCargando = "Creando...",
                cargando = form.enviando,
                icono = Icons.Default.PersonAdd,
                onClick = viewModel::enviar
            )
        }
    }
}
