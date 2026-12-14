package cl.tacticaldev.visitas.viewmodel

import androidx.lifecycle.ViewModel
import cl.tacticaldev.visitas.model.Equipo
import cl.tacticaldev.visitas.util.rutValido
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update




data class NuevaVisitaState(
    val equipoId: Int? = null,
    val equipo: String = "",
    val estado: String = "",
    val procedencia: String = "",
    val telefono: String = "",
    val cargo: String = "",
    val rut: String = "",
    val observaciones: String = "",
    val intentoGuardar: Boolean = false
) {
    val errorEquipo: String?
        get() = if (intentoGuardar && equipoId == null) "Selecciona un equipo" else null


    val errorEstado: String?
        get() = if (intentoGuardar && estado.isBlank()) "Selecciona el estado" else null


    val errorProcedencia: String?
        get() = if (intentoGuardar && procedencia.trim().length < 3)
            "Escribe la procedencia del lugar" else null


    val errorTelefono: String?
        get() = when {
            !intentoGuardar -> null
            telefono.isBlank() -> "Ingresa el teléfono de contacto"
            telefono.length != 9 -> "Debe tener 9 dígitos"
            else -> null
        }


    val errorCargo: String?
        get() = if (intentoGuardar && cargo.isBlank()) "Selecciona el cargo" else null


    val errorRut: String?
        get() = when {
            !intentoGuardar -> null
            rut.isBlank() -> "Ingresa tu RUT"
            !rutValido(rut) -> "RUT no válido"
            else -> null
        }


    val errorObservaciones: String?
        get() = if (intentoGuardar && observaciones.trim().length < 5)
            "Escribe al menos 5 caracteres" else null


    val esValido: Boolean
        get() = equipoId != null &&
                estado.isNotBlank() &&
                procedencia.trim().length >= 3 &&
                telefono.length == 9 &&
                cargo.isNotBlank() &&
                rutValido(rut) &&
                observaciones.trim().length >= 5
}


class NuevaVisitaViewModel : ViewModel() {


    private val _state = MutableStateFlow(NuevaVisitaState())
    val state: StateFlow<NuevaVisitaState> = _state.asStateFlow()


    fun cambiarEquipo(equipo: Equipo) =
        _state.update { it.copy(equipoId = equipo.id, equipo = equipo.nombre) }
    fun cambiarEstado(valor: String) = _state.update { it.copy(estado = valor) }
    fun cambiarProcedencia(valor: String) = _state.update { it.copy(procedencia = valor) }
    fun cambiarCargo(valor: String) = _state.update { it.copy(cargo = valor) }
    fun cambiarObservaciones(valor: String) = _state.update { it.copy(observaciones = valor) }


    fun cambiarTelefono(valor: String) {
        val limpio = valor.filter { it.isDigit() }.take(9)
        _state.update { it.copy(telefono = limpio) }
    }


    fun cambiarRut(valor: String) {
        val limpio = valor.filter { it.isDigit() || it == 'k' || it == 'K' }
            .uppercase()
            .take(9)
        _state.update { it.copy(rut = limpio) }
    }




    fun guardar(): Boolean {
        _state.update { it.copy(intentoGuardar = true) }
        return _state.value.esValido
    }
}