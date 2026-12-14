package cl.tacticaldev.usuarios.service;

import cl.tacticaldev.usuarios.dto.LoginRequest;
import cl.tacticaldev.usuarios.dto.LoginResponse;
import cl.tacticaldev.usuarios.dto.PerfilRequest;
import cl.tacticaldev.usuarios.dto.PreguntaResponse;
import cl.tacticaldev.usuarios.dto.RecuperacionRequest;
import cl.tacticaldev.usuarios.dto.UsuarioRequest;
import cl.tacticaldev.usuarios.dto.UsuarioResponse;
import cl.tacticaldev.usuarios.exception.AccesoDenegadoException;
import cl.tacticaldev.usuarios.exception.NoAutorizadoException;
import cl.tacticaldev.usuarios.exception.RecursoNoEncontradoException;
import cl.tacticaldev.usuarios.model.Rol;
import cl.tacticaldev.usuarios.model.Usuario;
import cl.tacticaldev.usuarios.repository.UsuarioRepository;
import cl.tacticaldev.usuarios.security.TokenService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
@Transactional
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final LimiteIntentos limiteIntentos;

    public UsuarioService(
            UsuarioRepository usuarioRepository,
            PasswordEncoder passwordEncoder,
            TokenService tokenService,
            LimiteIntentos limiteIntentos) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.limiteIntentos = limiteIntentos;
    }

    // Registro publico desde la pantalla de inicio: solo Tecnico o Vendedor y
    // con pregunta de seguridad obligatoria.
    public UsuarioResponse registrarPublico(UsuarioRequest request) {
        if (request.getRol() == null || !request.getRol().permitidoEnRegistroPublico()) {
            throw new AccesoDenegadoException(
                    "El registro publico solo permite perfiles Tecnico o Vendedor");
        }
        if (esVacio(request.getPreguntaSeguridad()) || esVacio(request.getRespuestaSeguridad())) {
            throw new IllegalArgumentException("La pregunta y la respuesta de seguridad son obligatorias");
        }
        return crear(request);
    }

    // Alta hecha por un administrador: puede crear Supervisor, Tecnico o Vendedor.
    // Ningun endpoint crea administradores; el unico es el inicial.
    public UsuarioResponse crearPorAdministrador(UsuarioRequest request) {
        if (request.getRol() == Rol.ADMINISTRADOR) {
            throw new AccesoDenegadoException("No esta permitido crear administradores");
        }
        return crear(request);
    }

    private UsuarioResponse crear(UsuarioRequest request) {
        String rut = normalizarRut(request.getRut());
        if (usuarioRepository.existsByRut(rut)) {
            throw new IllegalArgumentException("El RUT ya esta registrado");
        }
        Usuario usuario = new Usuario();
        usuario.setNombre(request.getNombre().trim());
        usuario.setApellido(request.getApellido().trim());
        usuario.setRut(rut);
        usuario.setPassword(passwordEncoder.encode(request.getPassword()));
        usuario.setRol(request.getRol());
        usuario.setActivo(true);
        asignarPregunta(usuario, request.getPreguntaSeguridad(), request.getRespuestaSeguridad());
        return convertirRespuesta(usuarioRepository.save(usuario));
    }

    @Transactional(readOnly = true)
    public List<UsuarioResponse> listarUsuarios() {
        return usuarioRepository.findAll()
                .stream()
                .map(this::convertirRespuesta)
                .toList();
    }

    @Transactional(readOnly = true)
    public UsuarioResponse obtenerUsuario(Long id) {
        return convertirRespuesta(buscarUsuario(id));
    }

    public UsuarioResponse actualizarUsuario(Long id, UsuarioRequest request) {
        Usuario usuario = buscarUsuario(id);
        String rut = normalizarRut(request.getRut());

        usuarioRepository.findByRut(rut)
                .filter(existente -> !existente.getId().equals(id))
                .ifPresent(existente -> {
                    throw new IllegalArgumentException("El RUT ya pertenece a otro usuario");
                });

        if (request.getRol() == Rol.ADMINISTRADOR && usuario.getRol() != Rol.ADMINISTRADOR) {
            throw new AccesoDenegadoException(
                    "No esta permitido asignar el rol administrador mediante esta operacion");
        }

        usuario.setNombre(request.getNombre().trim());
        usuario.setApellido(request.getApellido().trim());
        usuario.setRut(rut);
        if (!esVacio(request.getPassword())) {
            usuario.setPassword(passwordEncoder.encode(request.getPassword()));
        }
        if (request.getRol() != null) {
            usuario.setRol(request.getRol());
        }
        return convertirRespuesta(usuarioRepository.save(usuario));
    }

    public UsuarioResponse cambiarEstado(Long id, Boolean activo) {
        Usuario usuario = buscarUsuario(id);
        usuario.setActivo(activo);
        return convertirRespuesta(usuarioRepository.save(usuario));
    }

    @Transactional(readOnly = true)
    public LoginResponse iniciarSesion(LoginRequest request) {
        String rut = normalizarRut(request.getRut());
        Usuario usuario = usuarioRepository.findByRut(rut)
                .orElseThrow(() -> new NoAutorizadoException("Credenciales incorrectas"));

        if (!Boolean.TRUE.equals(usuario.getActivo())) {
            throw new AccesoDenegadoException("La cuenta esta desactivada");
        }
        if (!passwordEncoder.matches(request.getPassword(), usuario.getPassword())) {
            throw new NoAutorizadoException("Credenciales incorrectas");
        }
        String token = tokenService.generar(
                usuario.getId(),
                usuario.getRut(),
                (usuario.getNombre() + " " + usuario.getApellido()).trim(),
                usuario.getRol().name());
        return new LoginResponse(convertirRespuesta(usuario), token);
    }

    // ---------- Perfil propio ----------

    @Transactional(readOnly = true)
    public UsuarioResponse obtenerPerfil(Long id) {
        return obtenerUsuario(id);
    }

    public UsuarioResponse actualizarPerfil(Long id, PerfilRequest request) {
        Usuario usuario = buscarUsuario(id);
        usuario.setNombre(request.nombre().trim());
        usuario.setApellido(request.apellido().trim());

        boolean cambiaPassword = !esVacio(request.passwordNueva());
        boolean cambiaPregunta = !esVacio(request.preguntaSeguridad()) || !esVacio(request.respuestaSeguridad());

        if (cambiaPassword || cambiaPregunta) {
            if (esVacio(request.passwordActual())
                    || !passwordEncoder.matches(request.passwordActual(), usuario.getPassword())) {
                throw new IllegalArgumentException("La contrasena actual no es correcta");
            }
        }
        if (cambiaPassword) {
            usuario.setPassword(passwordEncoder.encode(request.passwordNueva()));
        }
        if (cambiaPregunta) {
            if (esVacio(request.preguntaSeguridad()) || esVacio(request.respuestaSeguridad())) {
                throw new IllegalArgumentException("Indica la pregunta y la respuesta de seguridad");
            }
            asignarPregunta(usuario, request.preguntaSeguridad(), request.respuestaSeguridad());
        }
        return convertirRespuesta(usuarioRepository.save(usuario));
    }

    // ---------- Recuperacion de contrasena ----------

    @Transactional(readOnly = true)
    public PreguntaResponse obtenerPregunta(String rutIngresado) {
        Usuario usuario = usuarioRepository.findByRut(normalizarRut(rutIngresado))
                .filter(u -> !esVacio(u.getPreguntaSeguridad()))
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "No hay una pregunta de seguridad registrada para ese RUT"));
        return new PreguntaResponse(usuario.getPreguntaSeguridad());
    }

    public void recuperarPassword(RecuperacionRequest request) {
        String rut = normalizarRut(request.rut());
        if (limiteIntentos.bloqueado(rut)) {
            throw new AccesoDenegadoException(
                    "Demasiados intentos fallidos. Espera 15 minutos e intenta de nuevo");
        }
        Usuario usuario = usuarioRepository.findByRut(rut)
                .filter(u -> !esVacio(u.getRespuestaSeguridad()))
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "No hay una pregunta de seguridad registrada para ese RUT"));

        if (!passwordEncoder.matches(normalizarRespuesta(request.respuesta()), usuario.getRespuestaSeguridad())) {
            limiteIntentos.registrarFallo(rut);
            throw new IllegalArgumentException("La respuesta de seguridad no es correcta");
        }
        limiteIntentos.limpiar(rut);
        usuario.setPassword(passwordEncoder.encode(request.passwordNueva()));
        usuarioRepository.save(usuario);
    }

    // ---------- Apoyo ----------

    private void asignarPregunta(Usuario usuario, String pregunta, String respuesta) {
        if (esVacio(pregunta) || esVacio(respuesta)) {
            return;
        }
        usuario.setPreguntaSeguridad(pregunta.trim());
        // Se normaliza (minusculas, sin espacios extra) para que "Firulais" y
        // " firulais " coincidan, y se guarda como hash BCrypt.
        usuario.setRespuestaSeguridad(passwordEncoder.encode(normalizarRespuesta(respuesta)));
    }

    static String normalizarRespuesta(String respuesta) {
        return respuesta.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    static String normalizarRut(String rut) {
        return rut.replace(".", "").replace("-", "").trim().toUpperCase(Locale.ROOT);
    }

    private static boolean esVacio(String valor) {
        return valor == null || valor.isBlank();
    }

    private Usuario buscarUsuario(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));
    }

    private UsuarioResponse convertirRespuesta(Usuario usuario) {
        return new UsuarioResponse(
                usuario.getId(),
                usuario.getNombre(),
                usuario.getApellido(),
                usuario.getRut(),
                usuario.getRol(),
                usuario.getActivo(),
                usuario.getFechaCreacion(),
                usuario.getPreguntaSeguridad()
        );
    }
}
