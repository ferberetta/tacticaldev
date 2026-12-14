package cl.tacticaldev.equipos;

import cl.tacticaldev.equipos.security.RequiereRol;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/equipos")
// Gestion de equipos: solo Administrador y Supervisor pueden modificar.
public class EquipoController {

    private final EquipoService service;

    public EquipoController(EquipoService service) {
        this.service = service;
    }

    // Cualquier usuario con sesion puede consultar el catalogo.
    @RequiereRol
    @GetMapping
    public List<Equipo> obtenerTodos() {
        return service.obtenerTodos();
    }

    @RequiereRol({"ADMINISTRADOR", "SUPERVISOR"})
    @PostMapping
    public Equipo crear(@RequestBody Equipo equipo) {
        return service.crear(equipo);
    }

    @RequiereRol({"ADMINISTRADOR", "SUPERVISOR"})
    @PutMapping("/{id}")
    public ResponseEntity<Equipo> actualizar(
            @PathVariable Long id,
            @RequestBody Equipo equipo) {
        return service.actualizar(id, equipo)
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