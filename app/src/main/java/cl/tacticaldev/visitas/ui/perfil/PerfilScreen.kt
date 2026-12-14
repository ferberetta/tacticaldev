package cl.tacticaldev.visitas.ui.perfil

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cl.tacticaldev.visitas.model.Usuario
import cl.tacticaldev.visitas.ui.components.AvisoFormulario
import cl.tacticaldev.visitas.ui.components.BotonEnviar
import cl.tacticaldev.visitas.ui.components.CampoFormulario
import cl.tacticaldev.visitas.util.formatearRut
import cl.tacticaldev.visitas.viewmodel.PerfilViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PerfilScreen(
    usuario: Usuario,
    viewModel: PerfilViewModel,
    onVolver: () -> Unit
) {
    val form by viewModel.state.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Mi perfil") },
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
                text = "RUT ${formatearRut(usuario.rut)} · ${usuario.perfil.nombreVisible}",
                style = MaterialTheme.typography.bodyMedium
            )

            CampoFormulario(form.nombre, viewModel::cambiarNombre, "Nombre", Icons.Default.Person, form.errorNombre)
            CampoFormulario(form.apellido, viewModel::cambiarApellido, "Apellido", Icons.Default.Person, form.errorApellido)

            HorizontalDivider()
            Text("Cambiar contraseña (opcional)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            CampoFormulario(
                form.passwordNueva, viewModel::cambiarPasswordNueva, "Nueva contraseña", Icons.Default.Lock,
                form.errorPasswordNueva, esPassword = true
            )
            CampoFormulario(
                form.confirmar, viewModel::cambiarConfirmar, "Repetir nueva contraseña", Icons.Default.LockReset,
                form.errorConfirmar, esPassword = true
            )

            HorizontalDivider()
            Text("Pregunta de seguridad (opcional)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                text = form.preguntaActual?.let { "Actual: $it" } ?: "Aún no tienes una pregunta de seguridad.",
                style = MaterialTheme.typography.bodySmall
            )
            CampoFormulario(form.pregunta, viewModel::cambiarPregunta, "Nueva pregunta", Icons.Default.Quiz, form.errorPregunta)
            CampoFormulario(
                form.respuesta, viewModel::cambiarRespuesta, "Respuesta", Icons.Default.QuestionAnswer,
                form.errorRespuesta, esPassword = true
            )

            HorizontalDivider()
            CampoFormulario(
                form.passwordActual, viewModel::cambiarPasswordActual, "Contraseña actual", Icons.Default.Key,
                form.errorPasswordActual, esPassword = true
            )
            Text(
                text = "Solo se pide si cambias la contraseña o la pregunta.",
                style = MaterialTheme.typography.bodySmall
            )

            form.mensajeError?.let { AvisoFormulario(it, exito = false) }
            if (form.exito) {
                AvisoFormulario("Perfil actualizado", exito = true)
            }

            BotonEnviar(
                texto = "Guardar cambios",
                textoCargando = "Guardando...",
                cargando = form.enviando,
                icono = Icons.Default.Save,
                onClick = viewModel::enviar
            )
        }
    }
}
