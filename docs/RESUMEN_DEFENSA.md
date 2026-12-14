# Resumen para la defensa – TacticalDEV (DSY1105)

Dónde está cada requisito en el código y por qué se hizo así. Las rutas de la app son relativas a
`app/src/main/java/cl/tacticaldev/visitas/`.

## 1. Arquitectura general

- **MVVM.** La pantalla (Composable) solo dibuja el estado y avisa eventos. El ViewModel valida y
  decide. El Repository habla con Retrofit y Room.
  - Pantallas: `ui/**`.
  - ViewModels: `viewmodel/**`.
  - Repositorios: `repository/**`.
  - Datos locales: `data/local/**`.
- **Por qué:** la lógica se puede probar con JUnit sin emulador. Por eso la cobertura de la lógica
  supera el 80 %.
- **Paquetes:** cada archivo está en su paquete (commit `refactor: mover cada archivo...`). Antes,
  login, formulario y navegación estaban en el paquete raíz y `GestionUsuariosScreen` estaba dentro
  de `viewmodel/`.

## 2. Herencia y polimorfismo

| Dónde | Qué | Por qué |
|---|---|---|
| `model/perfil/PerfilUsuario.kt:10` | Clase sellada base. `Administrador`, `Supervisor`, `Tecnico` y `Vendedor` sobrescriben `puedeGestionarEquipos`, `puedeCompletar(visita, rut)`, etc. | Las pantallas preguntan «¿puedes...?» al perfil en vez de comparar textos como `cargo == "Administrador"`. Agregar un rol es agregar una subclase. |
| `viewmodel/FormularioViewModel.kt:27` | Base abstracta de los formularios. `enviar()` es común; cada subclase implementa `ejecutar()`. | Registro, Recuperar, Perfil y Gestión de usuarios comparten el flujo «intento → validar → enviar → error», sin repetir código. |
| `data/error/AppException.kt:10` | Clase sellada con `SinConexion`, `NoAutorizado`, `AccesoDenegado`, `Validacion`, `Servidor`, etc. `desde(error)` convierte cualquier excepción. | Manejo de errores coherente: los ViewModels usan `when (error)` y muestran el mensaje del backend. |
| Backend `exception/TacticalException.java` | Base abstracta; cada subclase define `codigoHttp()` (401, 403, 404). | Un solo `GlobalExceptionHandler` responde todo con el mismo JSON `{"error": ...}`. |

## 3. Fase 1: backend local y EC2

- **Variables de entorno:** `microservicios/*/src/main/resources/application.properties` usa
  `${DB_URL:...}`, `${DB_USER:root}`, `${DB_PASSWORD:}` y `${PORT:808x}`. Los valores por defecto
  sirven para Laragon.
- **Pruebas sin MySQL:** `src/test/resources/application.properties` usa H2 en memoria. Antes, las
  pruebas fallaban con `Access denied for user 'root'`.
- **Docker:**
  - `docker-compose.yml` define MySQL 8.4 con volumen `mysql-data`, `healthcheck` y **sin
    `ports`**, así que no queda expuesto. Los servicios esperan a `service_healthy`.
  - Las credenciales están en `.env` (en `.gitignore`), con `.env.example` como plantilla.
  - `mysql-init/01-bases.sh` crea las 3 bases y da permisos al usuario de la app, que no es root.
- **Dockerfile:**
  - Se quitó el BOM y el `EXPOSE 8080`, que era incorrecto. Ahora expone el puerto real.
  - Hace `sed` del CRLF de `mvnw`, corre sin root y limita la memoria con `JAVA_OPTS`.
  - Compila en dos etapas, con las dependencias en una capa propia.
- **URL configurable en la app:** `app/build.gradle.kts:18` (`backendHost`) y `:41` (`buildConfigField`).
  - Prioridad: `local.properties` → `gradle.properties` → `10.0.2.2`.
  - `network/ApiClient.kt` usa `BuildConfig.URL_*`.
- **`usuarioRegistro` y `usuarioRegistroId`:** son campos de `ms-visitas/.../Visita.java`.
  `VisitaService.java:45` toma el autor **desde el token**, no desde lo que envía la app, para que
  nadie registre a nombre de otro.
- **Guía:** `DESPLIEGUE_EC2.md`.
  - Memoria: 3 JVM × ~400 MB + MySQL ≈ 1,6 GB, por eso se recomienda `t3.medium` (o `t3.small` con swap).
  - IP elástica.
  - Grupo de seguridad: 22 solo desde tu IP, 8081–8083 abiertos, 3306 cerrado.
  - Comandos y prueba de cada endpoint.

## 4. Fase 2: datos y errores

- **Estado, procedencia y teléfono:**
  - Backend: `Visita.java`.
  - App: `model/Visita.kt`, enviados en `viewmodel/HistorialViewModel.kt` (`crearVisita`).
  - Se muestran en `ui/historial/DetalleVisitaScreen.kt`.
- **Room:**
  - `data/local/AppDatabase.kt`, `VisitaEntity`, `EquipoEntity` y los DAO.
  - **La pantalla lee de Room** (`VisitaRepository.observar()`), así que con o sin red se ve lo mismo.
  - Los equipos se guardan al descargarlos (`EquipoRepository.obtenerTodos`). Sin red se usan los
    guardados y ya no se inventan equipos con id 1 y 2.
- **Sincronización sin duplicados:**
  - Cada visita recibe un **UUID (`clienteId`)** al crearse (`VisitaRepository.kt:51`). Es la clave
    primaria en Room (`VisitaEntity.kt:12`), y el backend lo guarda como `unique`.
  - `VisitaService.java:37`: si llega un `clienteId` repetido, devuelve la visita existente. Así,
    reenviar es **idempotente**.
  - `Mutex` en `VisitaRepository.kt:36/76`: evita dos sincronizaciones simultáneas.
  - Disparadores:
    - Al volver la red: `util/Conectividad.kt`, que cuenta las redes activas (`:28`).
    - Al abrir o recargar el historial: `HistorialViewModel.cargar()`.
  - Errores: si el servidor responde 5xx o 401, la visita queda pendiente; si responde 4xx, se descarta.
- **«Visita guardada» con el resultado real:**
  - `EstadoGuardado` (`HistorialViewModel.kt:47`) pasa por `Guardando` → `Exito(enviada)` / `Error`.
  - La pantalla solo muestra el aviso al conocer el resultado y vuelve atrás después del éxito.
  - Sin red, el aviso dice «guardada sin conexión, se enviará».
- **Temperatura de otra visita:**
  - `TemperaturaVisita(clave, valor)` (`HistorialViewModel.kt:56`) asocia el valor a la visita que lo pidió.
  - `cargarTemperatura` (`:261`) cancela la consulta anterior y limpia el valor antes de pedir el nuevo.
  - La navegación solo pasa la temperatura si `clave` coincide.

## 5. Fase 3: roles, cuentas y formularios

- **Validación en el backend:**
  - `ms-usuarios` firma un JWT en el login (`security/TokenService.java`).
  - Los 3 servicios validan con `AutorizacionInterceptor.preHandle` (`:24`) y la anotación
    `@RequiereRol({...})` en cada endpoint.
  - `ms-visitas` filtra por autor para Técnico y Vendedor (`VEN_TODO`, `VisitaService.java:14`) e
    impide que un Técnico modifique visitas ajenas (`:55`).
  - **Por qué JWT:** los microservicios son independientes y no comparten base de usuarios. Con la
    clave compartida, cada uno valida el token sin llamar a `ms-usuarios`.
- **En la app:**
  - `network/AuthInterceptor.kt` agrega `Authorization: Bearer` y, ante un 401, cierra la sesión.
  - `data/sesion/SesionRepository.kt` guarda usuario y token, para que la app funcione sin red en terreno.
- **Administrador inicial:** `ms-usuarios/config/AdminInicialConfig.java:41`, con la contraseña desde
  `ADMIN_PASSWORD`. **Se eliminó** el administrador local con clave `admin` que había en
  `SharedPreferences` del teléfono.
- **Registro público:**
  - `UsuarioService.registrarPublico` (`:46`) rechaza con 403 todo lo que no sea Técnico o Vendedor.
  - En la app, `RegistroViewModel` solo ofrece esos perfiles.
  - Los Supervisores los crea el Administrador (`POST /api/usuarios/admin`).
- **Recuperación:**
  - `UsuarioService.recuperarPassword` (`:192`).
  - La respuesta se normaliza (minúsculas, sin espacios extra) y se guarda con **BCrypt** (`:221`).
  - **Por qué hash y no cifrado reversible:** nadie, ni siquiera el sistema, necesita leer la
    respuesta original; basta compararla, igual que una contraseña. Si se filtra la base, no se
    puede leer.
  - `LimiteIntentos` bloquea 15 minutos tras 5 fallos, para evitar fuerza bruta.
- **Edición de perfil:** `PUT /api/usuarios/perfil`. Para cambiar la contraseña o la pregunta se
  exige la contraseña actual. La app lo valida en `viewmodel/PerfilViewModel.kt`.
- **Formularios con ícono y error por campo:**
  - `ui/components/CampoFormulario.kt:28` muestra el ícono del dato, el ícono de error y el mensaje.
  - Las reglas están en `util/Validador.kt` y se evalúan en los ViewModels (los estados `*State`).

## 6. Fase 4: MVVM y limpieza

- `GestionUsuariosScreen` tenía la validación y la llamada HTTP dentro del Composable. Ahora todo
  está en `viewmodel/GestionUsuariosViewModel.kt:41`. La pantalla solo dibuja.
- El diálogo de equipos también validaba en el Composable. Ahora usa `EquipoFormState` de
  `EquipoViewModel`.
- Se borraron los `.bak` y los gitlinks rotos `microservicios/tmp-ms-*`.

## 7. Fase 5: pruebas

- **App:** 141 pruebas JUnit + MockK.
  - ViewModels: Auth, Registro, Recuperar, Perfil, Gestión, Equipos, Historial con y sin sesión, NuevaVisita.
  - Repositorios: Visita con DAO en memoria, Equipo, Auth, Clima.
  - Además: sesión, interceptor, `AppException`, validaciones y permisos por perfil.
- **Cobertura (JaCoCo, tarea `coberturaUnitaria`, `app/build.gradle.kts:144`):**
  - 98,9 % de líneas y 79,1 % de ramas en la lógica.
  - Solo se excluyen las pantallas Compose, el código generado y las clases que únicamente
    construyen Room o Retrofit.
  - Sin exclusiones da 28,3 % (`-PcoberturaCompleta`). Conviene decirlo si preguntan: las pantallas
    requieren pruebas instrumentadas.
- **Backend:** 36 pruebas (JUnit 5, MockMvc, H2): roles (401/403), registro restringido,
  recuperación, perfil, filtro por autor e idempotencia del `clienteId`.

## 8. Fase 6: entrega

- APK firmado: `entrega/tacticaldev-release.apk`. Keystore: `entrega/tacticaldev.jks`. La firma
  está configurada en `app/build.gradle.kts` (`signingConfigs.release`), como pide la pauta.
- El APK se genera con la IP de la EC2:
  `.\gradlew.bat assembleRelease -Ptactical.backendHost=IP`.

## Preguntas probables

- **¿Qué pasa si dos dispositivos o dos reintentos envían la misma visita?** Llega con el mismo
  `clienteId`; el backend devuelve la existente.
- **¿Qué impide a un Técnico borrar visitas desde Postman?** `@RequiereRol({"ADMINISTRADOR",
  "SUPERVISOR"})` en `DELETE /api/visitas/{id}` responde 403.
- **¿Dónde está la contraseña del admin?** En `ADMIN_PASSWORD` del `.env` de la EC2, nunca en Git.
- **¿Por qué no se expone MySQL?** No tiene `ports` en compose y el grupo de seguridad no abre el
  3306. Solo los contenedores lo alcanzan por la red interna `backend`.
