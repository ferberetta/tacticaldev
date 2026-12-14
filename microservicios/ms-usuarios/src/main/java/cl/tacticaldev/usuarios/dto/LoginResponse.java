package cl.tacticaldev.usuarios.dto;

// Respuesta del login: datos del usuario y el token para las demas peticiones.
public record LoginResponse(UsuarioResponse usuario, String token) {
}
