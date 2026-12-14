# TacticalDEV – App de visitas técnicas

Aplicación Android (Kotlin + Jetpack Compose) para registrar y verificar visitas técnicas a equipos de refrigeración en puntos de venta. Reemplaza el papel y las planillas por un registro digital y auditable, que funciona también sin conexión. El backend son tres microservicios Spring Boot con MySQL.

## Integrantes

- Benjamín Tapia (01 Registrar visita)
- Diego Muñoz Hormazabal (02 Equipos y activos)
- Fernanda Beretta (03 Historial de visitas)
- Eduardo Martínez (04 Evidencia fotográfica)
- Jonathan Barros (05 Ubicación en tiempo real)

## Funcionalidades

- **Inicio de sesión** contra `ms-usuarios`. La sesión (usuario y token JWT) queda guardada en el teléfono, así que la app abre sin volver a pedir clave, también sin red.
- **Registro de usuarios** desde la pantalla de inicio, solo con perfil Técnico o Vendedor.
- **Recuperación de contraseña** con pregunta de seguridad. La respuesta se guarda con hash BCrypt y 5 intentos fallidos bloquean el RUT 15 minutos.
- **Mi perfil**: editar nombre, apellido, contraseña y pregunta de seguridad. Para cambiar la contraseña o la pregunta se pide la contraseña actual.
- **Inicio con resumen**: visitas pendientes, equipos con falla y accesos según el perfil.
- **Equipos (CRUD)**: listado con búsqueda y filtros, crear, editar y eliminar.
- **Visitas**: registro con equipo, estado del equipo, procedencia, teléfono, responsable, observaciones, foto y GPS. Detalle con todos los datos, completar y eliminar según el perfil.
- **Modo sin conexión (Room)**: visitas y equipos quedan guardados en el teléfono. Una visita creada sin red queda «Sin enviar» y se envía sola al volver la conexión, sin duplicarse.
- **Foto con cámara**, **ubicación GPS** con apertura en Google Maps y **temperatura actual** del lugar (API Open-Meteo).
- **Historial** con pestañas Todas, Completadas y Pendientes. Se actualiza desde el servidor al abrirlo y al deslizar hacia abajo, así el administrador ve las visitas que registran los técnicos sin reiniciar la app.
- **Gestión de usuarios** (solo Administrador): crear supervisores, técnicos y vendedores, y activar o desactivar cuentas.
- **Validación por campo**: cada formulario muestra un ícono y un mensaje de error en el campo que falla. La validación vive en el ViewModel.

## Roles y permisos

Los permisos se aplican en la app (clase base `PerfilUsuario`) y se validan en el backend con el token JWT (`@RequiereRol`). Ocultar un botón en la app es comodidad; la protección real es el backend.

| Acción | Administrador | Supervisor | Técnico | Vendedor |
|---|:-:|:-:|:-:|:-:|
| Registrar visitas | ✅ | ✅ | ✅ | ✅ |
| Ver historial | Todo | Todo | Solo las suyas | Solo las suyas |
| Completar visitas | ✅ | ✅ | Solo las suyas | ❌ |
| Eliminar visitas | ✅ | ✅ | ❌ | ❌ |
| Gestionar equipos | ✅ | ✅ | ❌ | ❌ |
| Gestionar usuarios | ✅ | ❌ | ❌ | ❌ |
| Editar su perfil | ✅ | ✅ | ✅ | ✅ |

- **Administrador inicial:** lo crea `ms-usuarios` al arrancar con `ADMIN_RUT` (por defecto `111111111`) y la contraseña de la variable de entorno `ADMIN_PASSWORD`. No hay ninguna clave escrita en el código.
- **Registro público:** solo Técnico o Vendedor. El servidor responde 403 si se intenta otro perfil.
- **Supervisores:** los crea el Administrador desde Gestión de usuarios. Ningún endpoint crea otro Administrador.

## Endpoints

Todos los endpoints marcados con 🔒 exigen la cabecera `Authorization: Bearer <token>`, que entrega el login. Sin token responden 401; con un rol sin permiso, 403.

### ms-usuarios (puerto 8083)

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| POST | `/api/usuarios` | Público | Registro (solo `TECNICO` o `VENDEDOR`, con pregunta de seguridad). |
| POST | `/api/usuarios/login` | Público | Devuelve `{usuario, token}`. |
| POST | `/api/usuarios/recuperacion/pregunta` | Público | `{rut}` → pregunta de seguridad. |
| POST | `/api/usuarios/recuperacion` | Público | `{rut, respuesta, passwordNueva}`. |
| GET | `/api/usuarios/perfil` | 🔒 Todos | Perfil propio. |
| PUT | `/api/usuarios/perfil` | 🔒 Todos | Editar perfil propio. |
| POST | `/api/usuarios/admin` | 🔒 Administrador | Crear Supervisor, Técnico o Vendedor. |
| GET | `/api/usuarios` | 🔒 Administrador | Listar usuarios. |
| GET | `/api/usuarios/{id}` | 🔒 Administrador | Ver un usuario. |
| PUT | `/api/usuarios/{id}` | 🔒 Administrador | Actualizar un usuario. |
| PATCH | `/api/usuarios/{id}/estado?activo=` | 🔒 Administrador | Activar o desactivar. |

### ms-equipos (puerto 8081)

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| GET | `/api/equipos` | 🔒 Todos | Lista de equipos. |
| POST | `/api/equipos` | 🔒 Administrador, Supervisor | Crear equipo. |
| PUT | `/api/equipos/{id}` | 🔒 Administrador, Supervisor | Actualizar equipo. |
| DELETE | `/api/equipos/{id}` | 🔒 Administrador, Supervisor | Eliminar equipo. |

### ms-visitas (puerto 8082)

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| GET | `/api/visitas` | 🔒 Todos | Administrador y Supervisor reciben todas; el resto, solo las suyas. |
| POST | `/api/visitas` | 🔒 Todos | Registrar visita. El autor sale del token. Si `clienteId` ya existe, devuelve la existente (no duplica). |
| PUT | `/api/visitas/{id}` | 🔒 Administrador, Supervisor, Técnico | Actualizar o completar. El Técnico solo modifica las suyas. |
| DELETE | `/api/visitas/{id}` | 🔒 Administrador, Supervisor | Eliminar visita. |

### API externa (Open-Meteo)

| Método | Ruta | Descripción |
|---|---|---|
| GET | `https://api.open-meteo.com/v1/forecast?latitude={lat}&longitude={lon}&current_weather=true` | Temperatura actual según la ubicación de la visita. |

## Ejecución local

**Requisitos:** JDK 17 o superior, Android Studio, y Docker Desktop **o** Laragon (MySQL).

### Backend con Docker (recomendado)

```powershell
Copy-Item .env.example .env   # luego cambia las claves dentro de .env
docker compose up -d --build
```

Levanta MySQL (sin puerto expuesto, con volumen persistente) y los tres servicios en los puertos 8081, 8082 y 8083.

### Backend con Laragon

Cada servicio lee `DB_URL`, `DB_USER`, `DB_PASSWORD`, `PORT` y `JWT_SECRET` desde variables de entorno. Sin ellas usa `localhost:3306`, el usuario `root` sin contraseña y una clave JWT de desarrollo. Si tu MySQL tiene contraseña, abre una terminal por servicio:

```powershell
cd microservicios\ms-usuarios
$env:DB_PASSWORD = "tu-clave-de-mysql"
$env:ADMIN_PASSWORD = "una-clave-para-el-admin"
.\mvnw.cmd spring-boot:run
```

Repite en `ms-equipos` y `ms-visitas` (estos dos no necesitan `ADMIN_PASSWORD`). Las bases se crean solas.

### App

1. Abre la carpeta raíz en Android Studio y espera la sincronización de Gradle.
2. La URL del backend se configura sin tocar código (ver `app/build.gradle.kts`):
   - Por defecto: `10.0.2.2`, que es el PC visto desde el emulador.
   - Para un celular real o la EC2, agrega en `local.properties`: `backend.host=IP_DEL_SERVIDOR`.
3. Ejecuta la app con **Run**.

## Despliegue en EC2

La guía paso a paso está en [DESPLIEGUE_EC2.md](DESPLIEGUE_EC2.md): tamaño de instancia, IP elástica, grupo de seguridad, instalación de Docker, `docker compose` y prueba de cada endpoint.

## Pruebas y cobertura

```powershell
.\gradlew.bat testDebugUnitTest        # pruebas unitarias de la app (JUnit + MockK)
.\gradlew.bat coberturaUnitaria        # pruebas + reporte JaCoCo
```

El reporte queda en `app/build/reports/jacoco/coberturaUnitaria/html/index.html`.

- **Lógica de la app** (ViewModels, repositorios, sesión, errores, validaciones, permisos, interceptor y modelos): 98,9 % de líneas y 79,3 % de ramas, con 143 pruebas.
- **Exclusiones**: solo las pantallas Compose, la navegación, `MainActivity`, el código generado (BuildConfig, R, Room `*_Impl`) y las clases que únicamente construyen Room, Retrofit o envuelven `ConnectivityManager`. Estas necesitan un dispositivo y se prueban a mano.
- **Sin exclusiones** (`.\gradlew.bat coberturaUnitaria -PcoberturaCompleta`): 28,3 % de líneas, porque las pantallas no tienen pruebas instrumentadas.

En el backend, cada servicio se prueba con `.\mvnw.cmd test` (JUnit 5 + MockMvc + H2 en memoria, sin depender de MySQL): registro, login, roles, recuperación, perfil, permisos de equipos y visitas e idempotencia del `clienteId`.

## APK firmado y .jks

- **APK firmado:** `entrega/tacticaldev-release.apk`
- **Keystore:** `entrega/tacticaldev.jks` (alias `tacticaldev`). La configuración de firma está en `app/build.gradle.kts` (`signingConfigs.release`), como exige la pauta.

Para generarlo con la URL de la EC2:

```powershell
.\gradlew.bat assembleRelease -Ptactical.backendHost=IP_ELASTICA
Copy-Item app\build\outputs\apk\release\app-release.apk entrega\tacticaldev-release.apk
```

## Capturas

Tomadas en el emulador contra el backend en Docker.

| Inicio de sesión | Inicio (Administrador) | Inicio (Técnico) |
|---|---|---|
| ![Login](docs/capturas/login.png) | ![Inicio administrador](docs/capturas/inicio-administrador.png) | ![Inicio técnico](docs/capturas/inicio-tecnico.png) |

| Registro con errores por campo | Recuperar contraseña | Mi perfil |
|---|---|---|
| ![Registro](docs/capturas/registro-errores.png) | ![Recuperar](docs/capturas/recuperar-contrasena.png) | ![Perfil](docs/capturas/perfil-actualizado.png) |

| Historial (visita «Sin enviar») | Detalle de visita | Perfil: validación de contraseña |
|---|---|---|
| ![Historial](docs/capturas/historial.png) | ![Detalle](docs/capturas/detalle-visita.png) | ![Perfil error](docs/capturas/perfil-error.png) |

## Gestión del proyecto

- **Tablero Kanban:** GitHub Projects, "TacticalDEV Visitas - Tablero": https://github.com/users/ferberetta/projects/2
- **Issues:** cada tarea está registrada como issue y asignada a su responsable.
- **GitHub:** ramas separadas por integrante (formato `feature/...`) e integración a `main` mediante Pull Requests.

## Limitaciones conocidas

- La foto guarda la ruta local del archivo en el teléfono, no la imagen en un servidor: desde otro dispositivo no se ve.
- La temperatura del detalle es la actual, no la del momento en que se registró la visita.
- Completar o eliminar una visita que ya llegó al servidor requiere conexión. Las visitas aún no enviadas sí se completan o eliminan sin red.
- La comunicación es HTTP sin cifrar (`usesCleartextTraffic`). Para producción habría que poner HTTPS delante de la EC2 (por ejemplo, un balanceador con certificado).
- El contador «Visitas pendientes de sincronizar» del inicio cuenta las visitas no completadas, como antes. Las que faltan enviar al servidor se marcan «Sin enviar» en el historial.
