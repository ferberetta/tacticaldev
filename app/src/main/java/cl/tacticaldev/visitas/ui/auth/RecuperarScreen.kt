package cl.tacticaldev.visitas.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import cl.tacticaldev.visitas.ui.components.RutVisualTransformation
import cl.tacticaldev.visitas.viewmodel.RecuperarViewModel
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecuperarScreen(
    viewModel: RecuperarViewModel,
    onVolver: () -> Unit,
    onRecuperado: () -> Unit
) {
    val form by viewModel.state.collectAsState()

    LaunchedEffect(form.exito) {
        if (form.exito) {
            delay(1500)
            onRecuperado()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Recuperar contraseña") },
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
                text = "Paso 1: tu RUT",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            CampoFormulario(
                form.rut, viewModel::cambiarRut, "RUT", Icons.Default.Badge, form.errorRut,
                placeholder = "Ej. 12.345.678-5",
                tipoTeclado = KeyboardType.Ascii,
                transformacion = RutVisualTransformation(),
                habilitado = form.pregunta == null
            )

            val pregunta = form.pregunta
            if (pregunta == null) {
                BotonEnviar(
                    texto = "Buscar pregunta",
                    textoCargando = "Buscando...",
                    cargando = form.buscandoPregunta,
                    icono = Icons.Default.Search,
                    onClick = viewModel::buscarPregunta
                )
            } else {
                Text(
                    text = "Paso 2: responde y elige una nueva contraseña",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Text(pregunta, modifier = Modifier.padding(16.dp), fontWeight = FontWeight.SemiBold)
                }
                CampoFormulario(
                    form.respuesta, viewModel::cambiarRespuesta, "Respuesta", Icons.Default.QuestionAnswer,
                    form.errorRespuesta, esPassword = true
                )
                CampoFormulario(
                    form.password, viewModel::cambiarPassword, "Nueva contraseña", Icons.Default.Lock,
                    form.errorPassword, esPassword = true
                )
                CampoFormulario(
                    form.confirmar, viewModel::cambiarConfirmar, "Repetir contraseña", Icons.Default.LockReset,
                    form.errorConfirmar, esPassword = true
                )
                BotonEnviar(
                    texto = "Cambiar contraseña",
                    textoCargando = "Guardando...",
                    cargando = form.enviando,
                    icono = Icons.Default.LockReset,
                    onClick = viewModel::enviar
                )
            }

            form.mensajeError?.let { AvisoFormulario(it, exito = false) }
            if (form.exito) {
                AvisoFormulario("Contraseña actualizada. Inicia sesión.", exito = true)
            }
        }
    }
}
