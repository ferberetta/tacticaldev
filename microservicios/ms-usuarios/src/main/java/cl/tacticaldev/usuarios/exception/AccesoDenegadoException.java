package cl.tacticaldev.usuarios.exception;

// HTTP 403: el rol del usuario no permite la accion.
public class AccesoDenegadoException extends TacticalException {

    public AccesoDenegadoException(String mensaje) {
        super(mensaje);
    }

    @Override
    public int codigoHttp() {
        return 403;
    }
}
