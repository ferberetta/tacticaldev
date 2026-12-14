package cl.tacticaldev.usuarios.security;

// Datos del usuario que vienen dentro del token JWT de la peticion.
public record UsuarioAutenticado(Long id, String rut, String nombre, String rol) {

    public boolean tieneRol(String... roles) {
        for (String r : roles) {
            if (r.equalsIgnoreCase(rol)) {
                return true;
            }
        }
        return false;
    }
}
