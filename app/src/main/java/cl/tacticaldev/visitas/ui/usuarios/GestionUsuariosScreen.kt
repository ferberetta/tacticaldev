package cl.tacticaldev.visitas.ui.usuarios

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cl.tacticaldev.visitas.model.perfil.PerfilUsuario
import cl.tacticaldev.visitas.ui.components.AvisoFormulario
import cl.tacticaldev.visitas.ui.components.BotonEnviar
import cl.tacticaldev.visitas.ui.components.CampoFormulario
import cl.tacticaldev.visitas.ui.components.CampoSeleccion
import cl.tacticaldev.visitas.ui.components.RutVisualTransformation
import cl.tacticaldev.visitas.util.formatearRut
import cl.tacticaldev.visitas.viewmodel.GestionUsuariosViewModel

// Solo dibuja: la validación, el alta y el cambio de estado viven en
// GestionUsuariosViewModel.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GestionUsuariosScreen(
    viewModel: GestionUsuariosViewModel,
    onVolver: () -> Unit
) {
    val form by viewModel.state.collectAsState()
    val usuarios by viewModel.usuarios.collectAsState()
    val errorLista by viewModel.errorLista.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text("Gestión de usuarios")
                },
                navigationIcon = {
                    IconButton(onClick = onVolver) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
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
                text = "Registrar nuevo usuario",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "Desde aquí puedes crear cuentas de supervisores, técnicos y vendedores.",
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
                etiqueta = "Perfil del usuario",
                icono = Icons.Default.Work,
                opciones = viewModel.perfilesDisponibles,
                seleccionada = form.perfil,
                texto = { it.nombreVisible },
                onSeleccion = viewModel::cambiarPerfil,
                error = null
            )
            CampoFormulario(
                form.password, viewModel::cambiarPassword, "Contraseña", Icons.Default.Lock,
                form.errorPassword, esPassword = true
            )

            form.mensajeError?.let { AvisoFormulario(it, exito = false) }
            if (form.exito) {
                AvisoFormulario("Usuario registrado correctamente en el servidor", exito = true)
            }

            BotonEnviar(
                texto = "Registrar usuario",
                textoCargando = "Registrando...",
                cargando = form.enviando,
                icono = Icons.Default.PersonAdd,
                onClick = viewModel::enviar
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Text(
                    text = "Importante: las cuentas creadas aquí podrán utilizarse desde la pantalla de inicio de sesión. " +
                            "Al iniciar sesión por primera vez, cada usuario puede definir su pregunta de seguridad en Mi perfil.",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            HorizontalDivider()
            Text(
                text = "Usuarios registrados",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            errorLista?.let { AvisoFormulario(it, exito = false) }

            usuarios.forEach { cuenta ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cuenta.usuario.nombreCompleto, fontWeight = FontWeight.Bold)
                            Text(
                                "${formatearRut(cuenta.usuario.rut)} · ${cuenta.usuario.perfil.nombreVisible}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Switch(
                            checked = cuenta.activo,
                            enabled = cuenta.usuario.perfil != PerfilUsuario.Administrador,
                            onCheckedChange = { viewModel.cambiarEstado(cuenta) }
                        )
                    }
                }
            }
        }
    }
}
