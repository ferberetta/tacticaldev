package cl.tacticaldev.usuarios.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PreguntaRequest(@NotBlank @Size(max = 12) String rut) {
}
