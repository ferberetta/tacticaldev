package cl.tacticaldev.usuarios.controller;

import cl.tacticaldev.usuarios.dto.LoginRequest;
import cl.tacticaldev.usuarios.dto.LoginResponse;
import cl.tacticaldev.usuarios.dto.PerfilRequest;
import cl.tacticaldev.usuarios.dto.PreguntaRequest;
import cl.tacticaldev.usuarios.dto.PreguntaResponse;
import cl.tacticaldev.usuarios.dto.RecuperacionRequest;
import cl.tacticaldev.usuarios.dto.UsuarioRequest;
import cl.tacticaldev.usuarios.dto.UsuarioResponse;
import cl.tacticaldev.usuarios.security.AutorizacionInterceptor;
import cl.tacticaldev.usuarios.security.RequiereRol;
import cl.tacticaldev.usuarios.security.UsuarioAutenticado;
import cl.tacticaldev.usuarios.service.UsuarioService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/usuarios")
@CrossOrigin(origins = "*")
public class UsuarioController {

    private final UsuarioService usuarioService;

    public UsuarioController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    // Publico: registro desde la pantalla de inicio (solo Tecnico o Vendedor).
    @PostMapping
    public ResponseEntity<UsuarioResponse> registrar(@Valid @RequestBody UsuarioRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(usuarioService.registrarPublico(request));
    }

    // Publico: devuelve los datos del usuario y el token JWT.
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> iniciarSesion(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(usuarioService.iniciarSesion(request));
    }

    // Publico: paso 1 de la recuperacion, obtener la pregunta del RUT.
    @PostMapping("/recuperacion/pregunta")
    public ResponseEntity<PreguntaResponse> obtenerPregunta(@Valid @RequestBody PreguntaRequest request) {
        return ResponseEntity.ok(usuarioService.obtenerPregunta(request.rut()));
    }

    // Publico: paso 2, responder y definir la nueva contrasena.
    @PostMapping("/recuperacion")
    public ResponseEntity<Map<String, String>> recuperar(@Valid @RequestBody RecuperacionRequest request) {
        usuarioService.recuperarPassword(request);
        return ResponseEntity.ok(Map.of("mensaje", "Contrasena actualizada"));
    }

    // Perfil propio: cualquier usuario con sesion.
    @RequiereRol
    @GetMapping("/perfil")
    public ResponseEntity<UsuarioResponse> verPerfil(
            @RequestAttribute(AutorizacionInterceptor.ATRIBUTO_USUARIO) UsuarioAutenticado usuario) {
        return ResponseEntity.ok(usuarioService.obtenerPerfil(usuario.id()));
    }

    @RequiereRol
    @PutMapping("/perfil")
    public ResponseEntity<UsuarioResponse> editarPerfil(
            @RequestAttribute(AutorizacionInterceptor.ATRIBUTO_USUARIO) UsuarioAutenticado usuario,
            @Valid @RequestBody PerfilRequest request) {
        return ResponseEntity.ok(usuarioService.actualizarPerfil(usuario.id(), request));
    }

    // ---------- Gestion de usuarios: solo Administrador ----------

    @RequiereRol("ADMINISTRADOR")
    @PostMapping("/admin")
    public ResponseEntity<UsuarioResponse> crearPorAdministrador(@Valid @RequestBody UsuarioRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(usuarioService.crearPorAdministrador(request));
    }

    @RequiereRol("ADMINISTRADOR")
    @GetMapping
    public ResponseEntity<List<UsuarioResponse>> listarUsuarios() {
        return ResponseEntity.ok(usuarioService.listarUsuarios());
    }

    @RequiereRol("ADMINISTRADOR")
    @GetMapping("/{id}")
    public ResponseEntity<UsuarioResponse> obtenerUsuario(@PathVariable Long id) {
        return ResponseEntity.ok(usuarioService.obtenerUsuario(id));
    }

    @RequiereRol("ADMINISTRADOR")
    @PutMapping("/{id}")
    public ResponseEntity<UsuarioResponse> actualizarUsuario(
            @PathVariable Long id,
            @Valid @RequestBody UsuarioRequest request) {
        return ResponseEntity.ok(usuarioService.actualizarUsuario(id, request));
    }

    @RequiereRol("ADMINISTRADOR")
    @PatchMapping("/{id}/estado")
    public ResponseEntity<UsuarioResponse> cambiarEstado(
            @PathVariable Long id,
            @RequestParam Boolean activo) {
        return ResponseEntity.ok(usuarioService.cambiarEstado(id, activo));
    }
}
