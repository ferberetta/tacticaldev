package cl.tacticaldev.usuarios;

import cl.tacticaldev.usuarios.repository.UsuarioRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Prueba de punta a punta (HTTP + H2) de registro, login, roles y recuperacion.
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {"app.admin.rut=111111111", "app.admin.password=AdminPrueba123"})
class UsuarioApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private UsuarioRepository repository;

    @Autowired
    private cl.tacticaldev.usuarios.config.AdminInicialConfig adminInicial;

    private final ObjectMapper json = new ObjectMapper();

    @BeforeEach
    void limpiar() {
        repository.deleteAll();
        adminInicial.crearSiFalta();
    }

    private String registro(String rut, String rol) {
        return """
                {"nombre":"Ana","apellido":"Rojas","rut":"%s","password":"clave1234","rol":"%s",
                 "preguntaSeguridad":"Nombre de tu primera mascota","respuestaSeguridad":"Firulais"}
                """.formatted(rut, rol);
    }

    private String token(String rut, String password) throws Exception {
        String cuerpo = mvc.perform(post("/api/usuarios/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rut\":\"%s\",\"password\":\"%s\"}".formatted(rut, password)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode nodo = json.readTree(cuerpo);
        return nodo.get("token").asText();
    }

    @Test
    void registroPublicoDeTecnicoYLoginEntregaToken() throws Exception {
        mvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON).content(registro("123456785", "TECNICO")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rol").value("TECNICO"));

        mvc.perform(post("/api/usuarios/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rut\":\"12.345.678-5\",\"password\":\"clave1234\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.rut").value("123456785"))
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void registroPublicoNoPermiteAdministradorNiSupervisor() throws Exception {
        mvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON).content(registro("123456785", "ADMINISTRADOR")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON).content(registro("123456785", "SUPERVISOR")))
                .andExpect(status().isForbidden());
    }

    @Test
    void rolInexistenteResponde400() throws Exception {
        mvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON).content(registro("123456785", "JEFE")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void loginIncorrectoResponde401() throws Exception {
        mvc.perform(post("/api/usuarios/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rut\":\"111111111\",\"password\":\"mala\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void listarUsuariosExigeTokenDeAdministrador() throws Exception {
        mvc.perform(get("/api/usuarios")).andExpect(status().isUnauthorized());

        mvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON).content(registro("123456785", "VENDEDOR")));
        String vendedor = token("123456785", "clave1234");
        mvc.perform(get("/api/usuarios").header("Authorization", "Bearer " + vendedor))
                .andExpect(status().isForbidden());

        String admin = token("111111111", "AdminPrueba123");
        mvc.perform(get("/api/usuarios").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void administradorCreaSupervisorPeroNoAdministrador() throws Exception {
        String admin = token("111111111", "AdminPrueba123");
        mvc.perform(post("/api/usuarios/admin").header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON).content(registro("123456785", "SUPERVISOR")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rol").value("SUPERVISOR"));
        mvc.perform(post("/api/usuarios/admin").header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON).content(registro("76543210K", "ADMINISTRADOR")))
                .andExpect(status().isForbidden());
    }

    @Test
    void tokenFalsoResponde401() throws Exception {
        mvc.perform(get("/api/usuarios/perfil").header("Authorization", "Bearer abc.def.ghi"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void editarPerfilYCambiarPasswordConLaActual() throws Exception {
        mvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON).content(registro("123456785", "TECNICO")));
        String tecnico = token("123456785", "clave1234");

        mvc.perform(put("/api/usuarios/perfil").header("Authorization", "Bearer " + tecnico)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Ana Maria\",\"apellido\":\"Rojas\",\"passwordActual\":\"mala\",\"passwordNueva\":\"nueva12345\"}"))
                .andExpect(status().isBadRequest());

        mvc.perform(put("/api/usuarios/perfil").header("Authorization", "Bearer " + tecnico)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Ana Maria\",\"apellido\":\"Rojas\",\"passwordActual\":\"clave1234\",\"passwordNueva\":\"nueva12345\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Ana Maria"));

        token("123456785", "nueva12345");
    }

    @Test
    void recuperarPasswordConPreguntaDeSeguridad() throws Exception {
        mvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON).content(registro("123456785", "TECNICO")));

        mvc.perform(post("/api/usuarios/recuperacion/pregunta").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rut\":\"123456785\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pregunta").value("Nombre de tu primera mascota"));

        mvc.perform(post("/api/usuarios/recuperacion").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rut\":\"123456785\",\"respuesta\":\"otro\",\"passwordNueva\":\"nueva12345\"}"))
                .andExpect(status().isBadRequest());

        // La respuesta no distingue mayusculas ni espacios extra.
        mvc.perform(post("/api/usuarios/recuperacion").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rut\":\"123456785\",\"respuesta\":\"  FIRULAIS \",\"passwordNueva\":\"nueva12345\"}"))
                .andExpect(status().isOk());

        token("123456785", "nueva12345");
    }

    @Test
    void laRespuestaDeSeguridadNoSeGuardaEnTextoPlano() throws Exception {
        mvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON).content(registro("123456785", "TECNICO")));

        String guardada = repository.findByRut("123456785").orElseThrow().getRespuestaSeguridad();
        org.junit.jupiter.api.Assertions.assertTrue(guardada.startsWith("$2"));
        org.junit.jupiter.api.Assertions.assertFalse(guardada.toLowerCase().contains("firulais"));
    }
}
