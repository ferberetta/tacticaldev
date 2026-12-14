package cl.tacticaldev.usuarios.service;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LimiteIntentosTest {

    @Test
    void bloqueaTrasCincoFallosYSeLiberaDespuesDelPlazo() {
        Instant inicio = Instant.parse("2026-12-13T10:00:00Z");
        LimiteIntentos limite = new LimiteIntentos(Clock.fixed(inicio, ZoneOffset.UTC));
        for (int i = 0; i < LimiteIntentos.MAXIMO; i++) {
            assertFalse(limite.bloqueado("123"));
            limite.registrarFallo("123");
        }
        assertTrue(limite.bloqueado("123"));

        LimiteIntentos despues = new LimiteIntentos(
                Clock.fixed(inicio.plus(LimiteIntentos.BLOQUEO).plusSeconds(1), ZoneOffset.UTC));
        despues.registrarFallo("456");
        assertFalse(despues.bloqueado("999"));
    }

    @Test
    void limpiarQuitaElBloqueo() {
        LimiteIntentos limite = new LimiteIntentos();
        for (int i = 0; i < LimiteIntentos.MAXIMO; i++) {
            limite.registrarFallo("123");
        }
        limite.limpiar("123");
        assertFalse(limite.bloqueado("123"));
    }

    @Test
    void normalizaRutYRespuesta() {
        org.junit.jupiter.api.Assertions.assertEquals("123456785", UsuarioService.normalizarRut("12.345.678-5"));
        org.junit.jupiter.api.Assertions.assertEquals("mi perro", UsuarioService.normalizarRespuesta("  Mi   PERRO "));
    }
}
