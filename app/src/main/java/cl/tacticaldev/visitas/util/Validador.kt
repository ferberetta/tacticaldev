package cl.tacticaldev.visitas.util

// Reglas de validación compartidas por los formularios. Cada función
// devuelve el mensaje de error del campo, o null si el valor es válido.
// Se usan desde los ViewModels: la pantalla solo muestra el resultado.
object Validador {

    const val LARGO_MINIMO_PASSWORD = 8

    fun rut(valor: String): String? = when {
        valor.isBlank() -> "Ingresa el RUT"
        !rutValido(valor) -> "RUT no válido"
        else -> null
    }

    fun requerido(valor: String, mensaje: String): String? =
        if (valor.isBlank()) mensaje else null

    fun nombre(valor: String, campo: String = "el nombre"): String? = when {
        valor.isBlank() -> "Ingresa $campo"
        valor.trim().length < 2 -> "Debe tener al menos 2 letras"
        valor.any { it.isDigit() } -> "No debe contener números"
        else -> null
    }

    fun passwordNueva(valor: String): String? = when {
        valor.isBlank() -> "Ingresa una contraseña"
        valor.length < LARGO_MINIMO_PASSWORD -> "Mínimo $LARGO_MINIMO_PASSWORD caracteres"
        valor.none { it.isDigit() } || valor.none { it.isLetter() } -> "Usa letras y números"
        else -> null
    }

    fun confirmacion(password: String, confirmar: String): String? = when {
        confirmar.isBlank() -> "Repite la contraseña"
        confirmar != password -> "Las contraseñas no coinciden"
        else -> null
    }

    fun pregunta(valor: String): String? = when {
        valor.isBlank() -> "Escribe una pregunta de seguridad"
        valor.trim().length < 5 -> "La pregunta es muy corta"
        else -> null
    }

    fun respuesta(valor: String): String? = when {
        valor.isBlank() -> "Escribe la respuesta"
        valor.trim().length < 2 -> "La respuesta es muy corta"
        else -> null
    }

    // Deja solo dígitos y K, como se guarda el RUT en el backend.
    fun limpiarRut(valor: String): String =
        valor.filter { it.isDigit() || it == 'k' || it == 'K' }.uppercase().take(9)
}
