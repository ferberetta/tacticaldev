package cl.tacticaldev.visitas.exception;

// HTTP 401: el usuario no envio un token valido.
public class NoAutorizadoException extends TacticalException {

    public NoAutorizadoException(String mensaje) {
        super(mensaje);
    }

    @Override
    public int codigoHttp() {
        return 401;
    }
}
