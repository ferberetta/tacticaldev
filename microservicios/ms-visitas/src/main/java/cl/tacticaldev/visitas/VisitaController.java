package cl.tacticaldev.visitas;

import cl.tacticaldev.visitas.security.AutorizacionInterceptor;
import cl.tacticaldev.visitas.security.RequiereRol;
import cl.tacticaldev.visitas.security.UsuarioAutenticado;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// Permisos:
//   GET    -> todos; Administrador y Supervisor ven todo, el resto solo lo suyo.
//   POST   -> todos los perfiles registran visitas.
//   PUT    -> Administrador, Supervisor y Tecnico (este ultimo solo las suyas).
//   DELETE -> Administrador y Supervisor.
@RestController
@RequestMapping("/api/visitas")
public class VisitaController {

    private final VisitaService service;

    public VisitaController(VisitaService service) {
        this.service = service;
    }

    @RequiereRol
    @GetMapping
    public List<Visita> obtenerTodas(
            @RequestAttribute(AutorizacionInterceptor.ATRIBUTO_USUARIO) UsuarioAutenticado usuario) {
        return service.obtenerTodas(usuario);
    }

    @RequiereRol
    @PostMapping
    public Visita crear(
            @RequestAttribute(AutorizacionInterceptor.ATRIBUTO_USUARIO) UsuarioAutenticado usuario,
            @RequestBody Visita visita) {
        return service.crear(visita, usuario);
    }

    @RequiereRol({"ADMINISTRADOR", "SUPERVISOR", "TECNICO"})
    @PutMapping("/{id}")
    public ResponseEntity<Visita> actualizar(
            @RequestAttribute(AutorizacionInterceptor.ATRIBUTO_USUARIO) UsuarioAutenticado usuario,
            @PathVariable Long id,
            @RequestBody Visita visita) {
        return service.actualizar(id, visita, usuario)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @RequiereRol({"ADMINISTRADOR", "SUPERVISOR"})
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        return service.eliminar(id)
                ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }
}
