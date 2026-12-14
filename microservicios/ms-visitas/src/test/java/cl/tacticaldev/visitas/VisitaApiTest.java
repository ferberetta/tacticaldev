package cl.tacticaldev.visitas;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class VisitaApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private VisitaRepository repository;

    private final String tecnico = TokensDePrueba.bearer("123456785", "TECNICO");
    private final String vendedor = TokensDePrueba.bearer("98765432K", "VENDEDOR");
    private final String supervisor = TokensDePrueba.bearer("76543210K", "SUPERVISOR");

    @BeforeEach
    void limpiar() {
        repository.deleteAll();
    }

    private Long crear(String token, String clienteId) throws Exception {
        mvc.perform(post("/api/visitas").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"equipoId\":1,\"fecha\":\"13-12-2026\",\"observaciones\":\"ok\",\"tecnico\":\"T\",\"clienteId\":\"" + clienteId + "\"}"))
                .andExpect(status().isOk());
        return repository.findByClienteId(clienteId).orElseThrow().getId();
    }

    @Test
    void sinTokenResponde401() throws Exception {
        mvc.perform(get("/api/visitas")).andExpect(status().isUnauthorized());
    }

    @Test
    void cadaPerfilVeLoQueLeCorresponde() throws Exception {
        crear(tecnico, "a");
        crear(vendedor, "b");

        mvc.perform(get("/api/visitas").header("Authorization", tecnico))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].usuarioRegistroId").value("123456785"));
        mvc.perform(get("/api/visitas").header("Authorization", supervisor))
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void reenviarConElMismoClienteIdNoDuplica() throws Exception {
        crear(tecnico, "uuid-1");
        crear(tecnico, "uuid-1");

        mvc.perform(get("/api/visitas").header("Authorization", tecnico))
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void vendedorNoCompletaNiEliminaYTecnicoNoElimina() throws Exception {
        Long id = crear(vendedor, "v1");
        String cuerpo = "{\"sincronizada\":true}";

        mvc.perform(put("/api/visitas/" + id).header("Authorization", vendedor)
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo)).andExpect(status().isForbidden());
        mvc.perform(delete("/api/visitas/" + id).header("Authorization", tecnico)).andExpect(status().isForbidden());
    }

    @Test
    void tecnicoCompletaSusVisitasPeroNoLasAjenas() throws Exception {
        Long propia = crear(tecnico, "t1");
        Long ajena = crear(vendedor, "v2");
        String cuerpo = "{\"sincronizada\":true}";

        mvc.perform(put("/api/visitas/" + propia).header("Authorization", tecnico)
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sincronizada").value(true));
        mvc.perform(put("/api/visitas/" + ajena).header("Authorization", tecnico)
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo)).andExpect(status().isForbidden());
    }

    @Test
    void supervisorElimina() throws Exception {
        Long id = crear(tecnico, "t2");

        mvc.perform(delete("/api/visitas/" + id).header("Authorization", supervisor)).andExpect(status().isNoContent());
        mvc.perform(delete("/api/visitas/" + id).header("Authorization", supervisor)).andExpect(status().isNotFound());
    }
}
