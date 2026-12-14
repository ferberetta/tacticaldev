package cl.tacticaldev.usuarios.exception;

// Base de las excepciones de negocio: cada subclase define su codigo HTTP
// (polimorfismo) y el manejador global responde con el mismo formato JSON.
public abstract class TacticalException extends RuntimeException {

    protected TacticalException(String mensaje) {
        super(mensaje);
    }

    public abstract int codigoHttp();
}
