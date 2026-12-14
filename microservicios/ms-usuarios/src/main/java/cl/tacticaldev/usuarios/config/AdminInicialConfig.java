package cl.tacticaldev.usuarios.config;

import cl.tacticaldev.usuarios.model.Rol;
import cl.tacticaldev.usuarios.model.Usuario;
import cl.tacticaldev.usuarios.repository.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

// Crea el administrador inicial al arrancar. La contrasena viene de la
// variable de entorno ADMIN_PASSWORD: no queda escrita en el codigo.
@Component
public class AdminInicialConfig implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminInicialConfig.class);

    private final UsuarioRepository repository;
    private final PasswordEncoder encoder;
    private final String rut;
    private final String password;

    public AdminInicialConfig(UsuarioRepository repository,
                              PasswordEncoder encoder,
                              @Value("${app.admin.rut}") String rut,
                              @Value("${app.admin.password:}") String password) {
        this.repository = repository;
        this.encoder = encoder;
        this.rut = rut.trim().toUpperCase();
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        crearSiFalta();
    }

    public boolean crearSiFalta() {
        if (repository.existsByRut(rut)) {
            return false;
        }
        if (password == null || password.length() < 8) {
            log.warn("No se creo el administrador inicial: define ADMIN_PASSWORD (minimo 8 caracteres)");
            return false;
        }
        Usuario admin = new Usuario();
        admin.setNombre("Administrador");
        admin.setApellido("Principal");
        admin.setRut(rut);
        admin.setPassword(encoder.encode(password));
        admin.setRol(Rol.ADMINISTRADOR);
        admin.setActivo(true);
        repository.save(admin);
        log.info("Administrador inicial creado con RUT {}", rut);
        return true;
    }
}
