package cl.tacticaldev.visitas.security;

import cl.tacticaldev.visitas.exception.NoAutorizadoException;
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

    public TokenService(@Value("${app.jwt.secret}") String secreto) {
        if (secreto == null || secreto.length() < 32) {
            throw new IllegalStateException("JWT_SECRET debe tener al menos 32 caracteres");
        }
        this.clave = Keys.hmacShaKeyFor(secreto.getBytes(StandardCharsets.UTF_8));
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
