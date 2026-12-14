package cl.tacticaldev.visitas.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cl.tacticaldev.visitas.model.Usuario
import cl.tacticaldev.visitas.ui.components.AvisoFormulario
import cl.tacticaldev.visitas.ui.components.BotonEnviar
import cl.tacticaldev.visitas.ui.components.CampoFormulario
import cl.tacticaldev.visitas.ui.components.RutVisualTransformation
import cl.tacticaldev.visitas.viewmodel.AuthViewModel

@Composable
fun LoginScreen(
    viewModel: AuthViewModel,
    onLoginExitoso: (Usuario) -> Unit,
    onRegistrarse: () -> Unit = {},
    onRecuperar: () -> Unit = {},
    avisoSesion: String? = null
) {
    val form by viewModel.state.collectAsState()

    LaunchedEffect(form.usuario) {
        form.usuario?.let {
            onLoginExitoso(it)
        }
    }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "TacticalDEV",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "Iniciar sesión",
                style = MaterialTheme.typography.titleLarge
            )

            avisoSesion?.let { AvisoFormulario(it, exito = false) }

            CampoFormulario(
                valor = form.rut,
                onCambio = viewModel::cambiarRut,
                etiqueta = "RUT",
                icono = Icons.Default.Badge,
                error = form.errorRut,
                placeholder = "Ej. 11.111.111-1",
                tipoTeclado = KeyboardType.Ascii,
                transformacion = RutVisualTransformation()
            )

            CampoFormulario(
                valor = form.password,
                onCambio = viewModel::cambiarPassword,
                etiqueta = "Contraseña",
                icono = Icons.Default.Lock,
                error = form.errorPassword,
                esPassword = true
            )

            form.mensaje?.let {
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.error
                )
            }

            BotonEnviar(
                texto = "Ingresar",
                textoCargando = "Ingresando...",
                cargando = form.cargando,
                icono = Icons.AutoMirrored.Filled.Login,
                onClick = viewModel::enviar
            )

            OutlinedButton(
                onClick = onRegistrarse,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Crear una cuenta")
            }

            TextButton(
                onClick = onRecuperar,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("¿Olvidaste tu contraseña?")
            }
        }
    }
}
