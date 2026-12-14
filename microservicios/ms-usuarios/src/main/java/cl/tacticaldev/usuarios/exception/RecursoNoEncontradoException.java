package cl.tacticaldev.usuarios.exception;

// HTTP 404: el recurso pedido no existe.
public class RecursoNoEncontradoException extends TacticalException {

    public RecursoNoEncontradoException(String mensaje) {
        super(mensaje);
    }

    @Override
    public int codigoHttp() {
        return 404;
    }
}
