package cl.tacticaldev.usuarios.security;

import cl.tacticaldev.usuarios.exception.NoAutorizadoException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

// Firma y valida tokens JWT (HMAC-SHA; jjwt elige HS256/384/512 segun el largo
// de la clave) con la clave compartida JWT_SECRET.
@Service
public class TokenService {

    private final SecretKey clave;

    private final long horas;

    public TokenService(@Value("${app.jwt.secret}") String secreto, @Value("${app.jwt.horas:12}") long horas) {
        if (secreto == null || secreto.length() < 32) {
            throw new IllegalStateException("JWT_SECRET debe tener al menos 32 caracteres");
        }
        this.clave = Keys.hmacShaKeyFor(secreto.getBytes(StandardCharsets.UTF_8));
        this.horas = horas;
    }

    // Emite el token que la app envia en cada peticion (cabecera Authorization).
    public String generar(Long id, String rut, String nombre, String rol) {
        Date ahora = new Date();
        return Jwts.builder()
                .subject(rut)
                .claim("id", id)
                .claim("nombre", nombre)
                .claim("rol", rol)
                .issuedAt(ahora)
                .expiration(new Date(ahora.getTime() + horas * 3_600_000L))
                .signWith(clave)
                .compact();
    }

    public UsuarioAutenticado validar(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(clave)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            Number id = claims.get("id", Number.class);
            return new UsuarioAutenticado(
                    id == null ? null : id.longValue(),
                    claims.getSubject(),
                    claims.get("nombre", String.class),
                    claims.get("rol", String.class)
            );
        } catch (JwtException | IllegalArgumentException e) {
            throw new NoAutorizadoException("Sesion invalida o vencida. Inicia sesion nuevamente");
        }
    }
}
