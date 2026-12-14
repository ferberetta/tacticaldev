package cl.tacticaldev.visitas;

import cl.tacticaldev.visitas.exception.AccesoDenegadoException;
import cl.tacticaldev.visitas.security.UsuarioAutenticado;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VisitaServiceTest {

    private final UsuarioAutenticado tecnico = new UsuarioAutenticado(2L, "123456785", "Juan Perez", "TECNICO");
    private final UsuarioAutenticado supervisor = new UsuarioAutenticado(3L, "76543210K", "Sara Diaz", "SUPERVISOR");

    private VisitaRepository repository;
    private VisitaService service;

    @BeforeEach
    void setUp() {
        repository = mock(VisitaRepository.class);
        service = new VisitaService(repository);
        when(repository.save(any(Visita.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void crearGuardaLosCamposNuevos() {
        Visita visita = new Visita();
        visita.setEquipoId(1L);
        visita.setEstadoEquipo("Con falla");
        visita.setProcedencia("Almacen Don Pepe");
        visita.setTelefono("912345678");
        visita.setUsuarioRegistroId("otro-rut-falso");

        Visita guardada = service.crear(visita, tecnico);

        assertEquals("Con falla", guardada.getEstadoEquipo());
        assertEquals("Almacen Don Pepe", guardada.getProcedencia());
        assertEquals("912345678", guardada.getTelefono());
        assertEquals("Juan Perez", guardada.getUsuarioRegistro());
        assertEquals("123456785", guardada.getUsuarioRegistroId());
    }

    @Test
    void crearConClienteIdRepetidoDevuelveLaExistenteSinDuplicar() {
        Visita existente = new Visita();
        existente.setId(7L);
        existente.setClienteId("uuid-1");
        when(repository.findByClienteId("uuid-1")).thenReturn(Optional.of(existente));

        Visita reenviada = new Visita();
        reenviada.setClienteId("uuid-1");

        assertSame(existente, service.crear(reenviada, tecnico));
        verify(repository, never()).save(any());
    }

    @Test
    void crearNormalizaCamposNulos() {
        Visita guardada = service.crear(new Visita(), tecnico);

        assertEquals(0L, guardada.getEquipoId());
        assertEquals("", guardada.getFecha());
        assertEquals("", guardada.getTecnico());
    }

    @Test
    void actualizarSoloCambiaLoQueLlega() {
        Visita existente = new Visita();
        existente.setId(3L);
        existente.setProcedencia("Local A");
        existente.setTelefono("911111111");
        existente.setUsuarioRegistroId("123456785");
        when(repository.findById(3L)).thenReturn(Optional.of(existente));

        Visita datos = new Visita();
        datos.setSincronizada(true);
        datos.setTelefono("922222222");

        Visita resultado = service.actualizar(3L, datos, tecnico).orElseThrow();

        assertTrue(resultado.isSincronizada());
        assertEquals("Local A", resultado.getProcedencia());
        assertEquals("922222222", resultado.getTelefono());
    }

    @Test
    void actualizarInexistenteDevuelveVacio() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertTrue(service.actualizar(99L, new Visita(), supervisor).isEmpty());
    }

    @Test
    void eliminarInexistenteDevuelveFalse() {
        when(repository.existsById(5L)).thenReturn(false);

        assertEquals(false, service.eliminar(5L));
        verify(repository, never()).deleteById(any());
    }

    @Test
    void elAutorSaleDelTokenAunqueLaAppEnvieOtro() {
        Visita guardada = service.crear(new Visita(), tecnico);

        assertEquals("123456785", guardada.getUsuarioRegistroId());
        assertEquals("Juan Perez", guardada.getUsuarioRegistro());
    }

    @Test
    void tecnicoVeSoloSusVisitasYSupervisorTodas() {
        service.obtenerTodas(tecnico);
        verify(repository).findByUsuarioRegistroId("123456785");

        service.obtenerTodas(supervisor);
        verify(repository).findAll();
    }

    @Test
    void tecnicoNoPuedeModificarVisitasAjenas() {
        Visita ajena = new Visita();
        ajena.setUsuarioRegistroId("999999999");
        when(repository.findById(4L)).thenReturn(Optional.of(ajena));

        assertThrows(AccesoDenegadoException.class, () -> service.actualizar(4L, new Visita(), tecnico));
        assertTrue(service.actualizar(4L, new Visita(), supervisor).isPresent());
    }
}
