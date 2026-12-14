# Despliegue del backend de TacticalDEV en Amazon EC2

Esta guía levanta MySQL y los tres microservicios (`ms-equipos`, `ms-visitas`,
`ms-usuarios`) con Docker Compose en una sola instancia EC2.

| Servicio      | Puerto | Base de datos |
|---------------|--------|---------------|
| ms-equipos    | 8081   | `equiposdb`   |
| ms-visitas    | 8082   | `visitasdb`   |
| ms-usuarios   | 8083   | `usuariosdb`  |
| MySQL 8.4     | 3306 (solo red interna de Docker) | — |

## 0. Probar en local antes de subir

El mismo `docker-compose.yml` funciona en Windows con Docker Desktop:

```powershell
Copy-Item .env.example .env   # y editar las claves
docker compose up -d --build
```

Si ya tienes los microservicios corriendo con `mvnw spring-boot:run`, detenlos
primero: ocupan los puertos 8081–8083 y Docker no podrá publicarlos.

## 1. Crear la instancia

1. En la consola de AWS: **EC2 → Instances → Launch instance**.
2. **Nombre:** `tacticaldev-backend`.
3. **AMI:** Ubuntu Server 24.04 LTS (x86_64).
4. **Tipo de instancia (memoria):**
   - Cada microservicio corre con `-Xmx256m`, lo que significa unos 350–400 MB reales por servicio.
     MySQL usa unos 400 MB. En total son cerca de 1,6 GB, más el sistema operativo.
   - **Recomendado: `t3.medium` (4 GB).**
   - Mínimo viable: `t3.small` (2 GB) **con 2 GB de swap** (paso 4).
   - `t2.micro` / `t3.micro` (1 GB, capa gratuita) **no alcanza** para los 3 servicios y MySQL.
5. **Par de claves:** crea uno nuevo (`tacticaldev.pem`) y guárdalo. No lo subas a Git.
6. **Almacenamiento:** 20 GB gp3.
7. **Grupo de seguridad** (reglas de entrada):

   | Tipo        | Puerto      | Origen        | Motivo                                  |
   |-------------|-------------|---------------|-----------------------------------------|
   | SSH         | 22          | **Mi IP**     | Administración. Nunca `0.0.0.0/0`.      |
   | TCP custom  | 8081–8083   | `0.0.0.0/0`   | La app Android consume los servicios.   |

   **No abras el 3306.** MySQL no publica puertos en `docker-compose.yml` y solo es
   accesible desde los contenedores.

## 2. Asignar una IP elástica

La IP pública de una instancia cambia cada vez que se detiene. La app necesita una fija:

1. **EC2 → Network & Security → Elastic IPs → Allocate Elastic IP address**.
2. Selecciona la IP → **Actions → Associate Elastic IP address** → elige la instancia.
3. Anota la IP (en esta guía, `IP_ELASTICA`).

> Una IP elástica asociada a una instancia encendida no tiene costo. Si la instancia
> está detenida o la IP queda sin asociar, AWS la cobra. Libérala cuando termines.

## 3. Conectarse por SSH

En PowerShell, desde la carpeta donde está `tacticaldev.pem`:

```powershell
ssh -i .\tacticaldev.pem ubuntu@IP_ELASTICA
```

## 4. (Solo t3.small) Crear swap de 2 GB

```bash
sudo fallocate -l 2G /swapfile
sudo chmod 600 /swapfile
sudo mkswap /swapfile
sudo swapon /swapfile
echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab
free -h
```

## 5. Instalar Docker y Docker Compose

```bash
sudo apt-get update
sudo apt-get install -y ca-certificates curl git
sudo install -m 0755 -d /etc/apt/keyrings
sudo curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
sudo chmod a+r /etc/apt/keyrings/docker.asc
echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu $(. /etc/os-release && echo $VERSION_CODENAME) stable" | sudo tee /etc/apt/sources.list.d/docker.list > /dev/null
sudo apt-get update
sudo apt-get install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
sudo usermod -aG docker ubuntu
exit
```

Vuelve a entrar por SSH, para que el grupo `docker` se aplique, y verifica:

```bash
docker --version
docker compose version
```

## 6. Descargar el proyecto y configurar secretos

```bash
git clone https://github.com/ferberetta/tacticaldev.git
cd tacticaldev
cp .env.example .env
nano .env
```

Cambia **todos** los valores de `.env` por claves propias:

- `MYSQL_ROOT_PASSWORD`, `DB_USER`, `DB_PASSWORD`: credenciales de MySQL.
- `JWT_SECRET`: clave de al menos 32 caracteres para firmar las sesiones.
- `ADMIN_RUT`, `ADMIN_PASSWORD`: administrador inicial, que se crea al primer arranque. Para generar claves aleatorias:

```bash
openssl rand -base64 24
```

`.env` está en `.gitignore`: nunca se sube al repositorio.

## 7. Levantar el backend

```bash
docker compose up -d --build
docker compose ps
```

La primera compilación tarda varios minutos porque Maven descarga dependencias.
MySQL debe quedar `healthy` y los tres servicios en `running`.

Comandos útiles:

```bash
docker compose logs -f ms-visitas      # ver logs de un servicio
docker compose restart ms-equipos      # reiniciar un servicio
docker compose down                    # detener (los datos se conservan en el volumen)
git pull && docker compose up -d --build   # actualizar a una versión nueva
```

> `docker compose down -v` borra el volumen y **todos los datos** de MySQL.

## 8. Probar cada endpoint

Todos los endpoints, salvo login, registro y recuperación, exigen el token JWT
que entrega el login. Desde tu PC (PowerShell), reemplazando `IP_ELASTICA` y la
clave del administrador:

```powershell
$IP = "IP_ELASTICA"

# ms-usuarios: login del administrador inicial (ADMIN_RUT / ADMIN_PASSWORD de .env)
$login = Invoke-RestMethod -Method Post -Uri "http://${IP}:8083/api/usuarios/login" -ContentType "application/json" -Body '{"rut":"111111111","password":"TU_ADMIN_PASSWORD"}'
$h = @{ Authorization = "Bearer $($login.token)" }

# ms-usuarios: listar usuarios (solo Administrador)
Invoke-RestMethod -Uri "http://${IP}:8083/api/usuarios" -Headers $h

# ms-equipos: crear y listar
Invoke-RestMethod -Method Post -Uri "http://${IP}:8081/api/equipos" -Headers $h -ContentType "application/json" -Body '{"nombre":"Vitrina A-102","ubicacion":"Minimarket Maipu","estado":"Operativo"}'
Invoke-RestMethod -Uri "http://${IP}:8081/api/equipos" -Headers $h

# ms-visitas: crear y listar
Invoke-RestMethod -Method Post -Uri "http://${IP}:8082/api/visitas" -Headers $h -ContentType "application/json" -Body '{"equipoId":1,"fecha":"13-12-2026 10:00","observaciones":"Prueba","tecnico":"Admin","clienteId":"prueba-1"}'
Invoke-RestMethod -Uri "http://${IP}:8082/api/visitas" -Headers $h

# Sin token debe responder 401
Invoke-WebRequest -Uri "http://${IP}:8081/api/equipos" -SkipHttpErrorCheck | Select-Object StatusCode
```

> `-SkipHttpErrorCheck` requiere PowerShell 7. En Windows PowerShell 5.1 el
> 401 aparece como excepción roja: también confirma que la protección funciona.

Una respuesta JSON (aunque sea `[]`) confirma que el servicio y su base funcionan.

Para comprobar que MySQL **no** está expuesto, este comando debe fallar por timeout:

```powershell
Test-NetConnection IP_ELASTICA -Port 3306
```

## 9. Apuntar la app Android a la EC2

Sin tocar código: en `local.properties` (en la raíz del proyecto Android) agrega

```properties
backend.host=IP_ELASTICA
```

Para el APK de entrega, que debe ser reproducible desde el repositorio, cambia
`tactical.backendHost` en `gradle.properties` y genera el APK firmado:

```powershell
.\gradlew.bat assembleRelease
```

Para volver al emulador, elimina `backend.host` de `local.properties`. El valor por
defecto es `10.0.2.2`.

## 10. Costos y limpieza

- Detén la instancia cuando no la uses (**Instance state → Stop**).
- Al terminar el semestre: **Terminate** la instancia y **Release** la IP elástica.
