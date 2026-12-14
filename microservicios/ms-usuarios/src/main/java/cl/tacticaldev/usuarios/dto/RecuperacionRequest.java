package cl.tacticaldev.usuarios.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RecuperacionRequest(
        @NotBlank @Size(max = 12) String rut,
        @NotBlank String respuesta,
        @NotBlank @Size(min = 8, max = 72) String passwordNueva
) {
}
