package cl.tacticaldev.usuarios.model;

// Perfiles de la aplicacion. El registro publico solo admite TECNICO y VENDEDOR.
public enum Rol {
    ADMINISTRADOR,
    SUPERVISOR,
    TECNICO,
    VENDEDOR;

    public boolean permitidoEnRegistroPublico() {
        return this == TECNICO || this == VENDEDOR;
    }
}
