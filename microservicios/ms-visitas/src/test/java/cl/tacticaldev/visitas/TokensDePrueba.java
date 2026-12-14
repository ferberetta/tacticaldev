package cl.tacticaldev.visitas;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import java.nio.charset.StandardCharsets;
import java.util.Date;

// Genera tokens firmados con la misma clave de src/test/resources, como lo
// haria ms-usuarios al iniciar sesion.
final class TokensDePrueba {

    private static final String SECRETO = "clave-de-pruebas-tacticaldev-con-mas-de-32-caracteres";

    private TokensDePrueba() {
    }

    static String bearer(String rut, String rol) {
        String token = Jwts.builder()
                .subject(rut)
                .claim("id", 1)
                .claim("nombre", "Usuario " + rut)
                .claim("rol", rol)
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor(SECRETO.getBytes(StandardCharsets.UTF_8)))
                .compact();
        return "Bearer " + token;
    }
}
