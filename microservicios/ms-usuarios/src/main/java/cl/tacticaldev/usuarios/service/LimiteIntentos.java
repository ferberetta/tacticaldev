package cl.tacticaldev.usuarios.service;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// Bloquea temporalmente un RUT tras varios intentos fallidos de recuperacion,
// para que la respuesta de seguridad no se pueda adivinar por fuerza bruta.
@Component
public class LimiteIntentos {

    static final int MAXIMO = 5;
    static final Duration BLOQUEO = Duration.ofMinutes(15);

    private record Registro(int fallos, Instant desde) {
    }

    private final Map<String, Registro> registros = new ConcurrentHashMap<>();
    private final Clock reloj;

    public LimiteIntentos() {
        this(Clock.systemUTC());
    }

    LimiteIntentos(Clock reloj) {
        this.reloj = reloj;
    }

    public boolean bloqueado(String clave) {
        Registro r = registros.get(clave);
        if (r == null) {
            return false;
        }
        if (Instant.now(reloj).isAfter(r.desde().plus(BLOQUEO))) {
            registros.remove(clave);
            return false;
        }
        return r.fallos() >= MAXIMO;
    }

    public void registrarFallo(String clave) {
        registros.merge(clave, new Registro(1, Instant.now(reloj)),
                (anterior, nuevo) -> new Registro(anterior.fallos() + 1, anterior.desde()));
    }

    public void limpiar(String clave) {
        registros.remove(clave);
    }
}
