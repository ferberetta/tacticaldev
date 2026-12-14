package cl.tacticaldev.usuarios.security;

import cl.tacticaldev.usuarios.exception.AccesoDenegadoException;
import cl.tacticaldev.usuarios.exception.NoAutorizadoException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

// Revisa @RequiereRol antes de ejecutar cada endpoint.
@Component
public class AutorizacionInterceptor implements HandlerInterceptor {

    public static final String ATRIBUTO_USUARIO = "usuarioAutenticado";

    private final TokenService tokenService;

    public AutorizacionInterceptor(TokenService tokenService) {
        this.tokenService = tokenService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod metodo)) {
            return true;
        }
        RequiereRol requiere = metodo.getMethodAnnotation(RequiereRol.class);
        if (requiere == null) {
            return true;
        }

        String cabecera = request.getHeader("Authorization");
        if (cabecera == null || !cabecera.startsWith("Bearer ")) {
            throw new NoAutorizadoException("Falta el token de sesion");
        }
        UsuarioAutenticado usuario = tokenService.validar(cabecera.substring(7).trim());

        if (requiere.value().length > 0 && !usuario.tieneRol(requiere.value())) {
            throw new AccesoDenegadoException("Tu perfil no tiene permiso para esta accion");
        }
        request.setAttribute(ATRIBUTO_USUARIO, usuario);
        return true;
    }
}
