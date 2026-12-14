package cl.tacticaldev.visitas;

import cl.tacticaldev.visitas.exception.AccesoDenegadoException;
import cl.tacticaldev.visitas.security.UsuarioAutenticado;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class VisitaService {

    // Perfiles que ven el historial completo; el resto ve solo sus visitas.
    static final String[] VEN_TODO = {"ADMINISTRADOR", "SUPERVISOR"};

    private final VisitaRepository repository;

    public VisitaService(VisitaRepository repository) {
        this.repository = repository;
    }

    public List<Visita> obtenerTodas(UsuarioAutenticado usuario) {
        List<Visita> visitas = usuario.tieneRol(VEN_TODO)
                ? repository.findAll()
                : repository.findByUsuarioRegistroId(usuario.rut());
        for (Visita visita : visitas) {
            normalizar(visita);
        }
        return visitas;
    }

    public Visita crear(Visita visita, UsuarioAutenticado usuario) {
        // Si la app reenvia una visita que ya llego (por ejemplo, se corto la red
        // antes de recibir la respuesta), se devuelve la existente: no se duplica.
        String clienteId = visita.getClienteId();
        if (clienteId != null && !clienteId.isBlank()) {
            Optional<Visita> existente = repository.findByClienteId(clienteId);
            if (existente.isPresent()) {
                return existente.get();
            }
        }

        visita.setId(null);
        // Quien registra la visita sale del token, no de lo que envie la app.
        visita.setUsuarioRegistroId(usuario.rut());
        if (visita.getUsuarioRegistro() == null || visita.getUsuarioRegistro().isBlank()) {
            visita.setUsuarioRegistro(usuario.nombre());
        }
        normalizar(visita);
        return repository.save(visita);
    }

    public Optional<Visita> actualizar(Long id, Visita datos, UsuarioAutenticado usuario) {
        return repository.findById(id).map(existente -> {
            if (!usuario.tieneRol(VEN_TODO) && !usuario.rut().equals(existente.getUsuarioRegistroId())) {
                throw new AccesoDenegadoException("Solo puedes modificar tus propias visitas");
            }

            if (datos.getEquipoId() != null) {
                existente.setEquipoId(datos.getEquipoId());
            }

            if (datos.getFecha() != null) {
                existente.setFecha(datos.getFecha());
            }

            if (datos.getObservaciones() != null) {
                existente.setObservaciones(datos.getObservaciones());
            }

            if (datos.getTecnico() != null) {
                existente.setTecnico(datos.getTecnico());
            }

            existente.setSincronizada(datos.isSincronizada());

            if (datos.getRutaFoto() != null) {
                existente.setRutaFoto(datos.getRutaFoto());
            }

            if (datos.getLatitud() != null) {
                existente.setLatitud(datos.getLatitud());
            }

            if (datos.getLongitud() != null) {
                existente.setLongitud(datos.getLongitud());
            }

            if (datos.getEstadoEquipo() != null) {
                existente.setEstadoEquipo(datos.getEstadoEquipo());
            }

            if (datos.getProcedencia() != null) {
                existente.setProcedencia(datos.getProcedencia());
            }

            if (datos.getTelefono() != null) {
                existente.setTelefono(datos.getTelefono());
            }

            // usuarioRegistro y usuarioRegistroId no se modifican: identifican al autor.
            normalizar(existente);
            return repository.save(existente);
        });
    }

    private void normalizar(Visita visita) {
        if (visita.getEquipoId() == null) {
            visita.setEquipoId(0L);
        }

        if (visita.getFecha() == null) {
            visita.setFecha("");
        }

        if (visita.getObservaciones() == null) {
            visita.setObservaciones("");
        }

        if (visita.getTecnico() == null) {
            visita.setTecnico("");
        }

        if (visita.getUsuarioRegistroId() == null) {
            visita.setUsuarioRegistroId("");
        }
    }

    public boolean eliminar(Long id) {
        if (!repository.existsById(id)) {
            return false;
        }

        repository.deleteById(id);
        return true;
    }
}
