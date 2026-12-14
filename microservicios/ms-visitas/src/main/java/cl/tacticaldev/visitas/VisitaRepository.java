package cl.tacticaldev.visitas;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VisitaRepository extends JpaRepository<Visita, Long> {

    Optional<Visita> findByClienteId(String clienteId);

    List<Visita> findByUsuarioRegistroId(String usuarioRegistroId);
}
