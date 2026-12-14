package cl.tacticaldev.equipos;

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
class EquipoApiTest {

    private static final String EQUIPO = "{\"nombre\":\"Vitrina\",\"ubicacion\":\"Local\",\"estado\":\"Operativo\"}";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private EquipoRepository repository;

    @BeforeEach
    void limpiar() {
        repository.deleteAll();
    }

    @Test
    void sinTokenResponde401() throws Exception {
        mvc.perform(get("/api/equipos")).andExpect(status().isUnauthorized());
    }

    @Test
    void tecnicoConsultaPeroNoModifica() throws Exception {
        String tecnico = TokensDePrueba.bearer("123456785", "TECNICO");
        mvc.perform(get("/api/equipos").header("Authorization", tecnico)).andExpect(status().isOk());
        mvc.perform(post("/api/equipos").header("Authorization", tecnico)
                        .contentType(MediaType.APPLICATION_JSON).content(EQUIPO))
                .andExpect(status().isForbidden());
    }

    @Test
    void supervisorCreaEditaYElimina() throws Exception {
        String supervisor = TokensDePrueba.bearer("76543210K", "SUPERVISOR");
        mvc.perform(post("/api/equipos").header("Authorization", supervisor)
                        .contentType(MediaType.APPLICATION_JSON).content(EQUIPO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Vitrina"));
        Long id = repository.findAll().get(0).getId();

        mvc.perform(put("/api/equipos/" + id).header("Authorization", supervisor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Vitrina\",\"ubicacion\":\"Local\",\"estado\":\"Con falla\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("Con falla"));

        mvc.perform(delete("/api/equipos/" + id).header("Authorization", supervisor))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/equipos/" + id).header("Authorization", supervisor))
                .andExpect(status().isNotFound());
    }

    @Test
    void administradorTambienGestiona() throws Exception {
        mvc.perform(post("/api/equipos").header("Authorization", TokensDePrueba.bearer("111111111", "ADMINISTRADOR"))
                        .contentType(MediaType.APPLICATION_JSON).content(EQUIPO))
                .andExpect(status().isOk());
    }

    @Test
    void actualizarInexistenteResponde404() throws Exception {
        mvc.perform(put("/api/equipos/999").header("Authorization", TokensDePrueba.bearer("111111111", "ADMINISTRADOR"))
                        .contentType(MediaType.APPLICATION_JSON).content(EQUIPO))
                .andExpect(status().isNotFound());
    }
}
