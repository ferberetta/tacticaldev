package cl.tacticaldev.usuarios.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Edicion del propio perfil. Para cambiar contrasena o pregunta de seguridad
// se exige la contrasena actual.
public record PerfilRequest(
        @NotBlank @Size(max = 100) String nombre,
        @NotBlank @Size(max = 100) String apellido,
        String passwordActual,
        @Size(min = 8, max = 72) String passwordNueva,
        @Size(max = 150) String preguntaSeguridad,
        @Size(max = 100) String respuestaSeguridad
) {
}
