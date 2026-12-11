# WorkAttendance API — Spring Boot

Autor: **Juan Esteban Vasco Giraldo**

API de gestión de asistencia laboral por roles. Es la migración a **Java 21 + Spring Boot 3.5 + PostgreSQL** del backend original en FastAPI + MongoDB de la prueba técnica *WorkAttendance*. Conserva **exactamente el mismo contrato HTTP**, así que el frontend de React de esa prueba funciona sin cambios.

Forma parte de mi [portafolio de Java](../README.md).

| | Versión original | Esta versión |
|---|---|---|
| Lenguaje / framework | Python 3.10, FastAPI, Pydantic | Java 21, Spring Boot 3.5, Bean Validation |
| Persistencia | MongoDB (Motor) con índices manuales PK/SK | PostgreSQL 16 con Spring Data JPA (Hibernate) |
| Esquema | Implícito en los DAO | Migraciones versionadas con **Flyway** |
| Arquitectura | application / domain / infrastructure | Por capas: controller → service → repository |
| Inyección de dependencias | Contenedor propio por *type hints* | Contenedor de Spring (inyección por constructor) |
| Errores | `ErrorMiddleWare` | `@RestControllerAdvice` con el mismo formato JSON |
| Seguridad | Login por correo + número de empleado | Lo mismo, más un perfil opcional con **Keycloak** (OAuth2/JWT) |
| Pruebas | — | 59 pruebas unitarias y de capa (**JUnit 5, Mockito, MockMvc**) + 48 pruebas **E2E** (**RestAssured + Testcontainers**) |

## Documentación

La carpeta [`docs/`](docs/README.md) explica cómo está construido el proyecto y por qué:
[arquitectura](docs/arquitectura.md) · [reglas de negocio](docs/reglas-de-negocio.md) · [modelo de datos](docs/modelo-de-datos.md) · [seguridad](docs/seguridad.md) · [pruebas](docs/pruebas.md) · [CI/CD](docs/ci-cd.md) · [decisiones de diseño](docs/decisiones.md).

El código tiene Javadoc en inglés en cada paquete y clase. Para generar la referencia HTML en `target/reports/apidocs`:

```bash
./mvnw javadoc:javadoc
```

## Características

- Arquitectura por capas, la estructura estándar de Spring Boot: el controller recibe HTTP, el service aplica las reglas de negocio y el repository accede a la base de datos. Los DTOs separan el contrato de la API de las entidades JPA.
- Reglas de tolerancia: a tiempo hasta las 9:15, retardo hasta las 10:00 y falta después. Se calculan en la zona `America/Mexico_City`, pero todo se guarda en UTC.
- Varias áreas por empleado y visibilidad por supervisor.
- Marcajes duplicados: una jornada cerrada no se modifica, y la base de datos impide dos jornadas para el mismo empleado y día.
- Consistencia transaccional: cada caso de uso corre en una transacción (`@Transactional`), con bloqueo optimista (`@Version`) y restricciones `UNIQUE` y `FOREIGN KEY` en PostgreSQL.
- Documentación OpenAPI en `http://localhost:8000/swagger-ui.html`.

## Estructura

```
src/main/java/com/juanvasco/workattendance
├── controller     Un paquete por dominio (user, attendance, health): en cada uno,
│                  *Controller con las rutas y *Api con la documentación OpenAPI
├── service        UserService, AttendanceService, AttendancePolicy (lógica de negocio y transacciones)
├── repository     UserRepository, WorkAttendanceRepository     (Spring Data JPA)
├── entity         Un paquete por dominio: entidades, sus enums con código numérico y sus converters
│   ├── user       User, Role, Area
│   ├── attendance WorkAttendance, AttendanceStatus, CheckType
│   └── common     CodedEnum, CodedEnumConverter (compartidos)
├── dto
│   ├── request    CreateUserRequest, UpdateUserRequest, LoginRequest, CheckRequest (con Bean Validation)
│   └── response   Respuestas en el mismo formato JSON que la versión original
├── mapper         UserMapper (entidad → DTO)
├── exception      Excepciones de negocio y GlobalExceptionHandler (@RestControllerAdvice)
├── config         Reloj, horario laboral, CORS y header TIMESTAMP
└── security       SecurityConfig y roles de Keycloak
src/main/resources/db/migration   V1 esquema, V2 usuarios de demostración
```

Flujo de una petición: `UserController` valida el DTO → `AttendanceService` aplica las reglas dentro de una transacción (`@Transactional`) → `WorkAttendanceRepository` lee o escribe en PostgreSQL → `UserMapper` arma la respuesta. La entidad `WorkAttendance` contiene las reglas de su propia jornada (cerrar con la salida, calcular horas), así que el service no repite esa lógica.

## Ejecutar en local

Requisitos: **Java 21** y **Docker**. No hace falta instalar Maven, porque el proyecto incluye el wrapper `mvnw`.

```bash
# 1) Levantar PostgreSQL (y Keycloak)
docker compose up -d

# 2) Ejecutar la API en http://127.0.0.1:8000/api
./mvnw spring-boot:run          # Windows: mvnw.cmd spring-boot:run
```

Al arrancar, Flyway crea las tablas y carga los usuarios de demostración, los mismos del README original: `juan@gmail.com / EMP345` (admin), `s1@gmail.com / S001` (supervisor) y `u1@gmail.com / U001` (usuario), entre otros.

Para usarla con el frontend original, ejecuta `npm run dev` en la carpeta `Frontend` de la prueba técnica. El frontend ya apunta a `http://127.0.0.1:8000/api`.

Variables de entorno opcionales: `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` y `PORT`.

## Pruebas

```bash
./mvnw test      # pruebas unitarias y de capa (rápidas, sin Docker)
./mvnw verify    # además, las pruebas E2E contra PostgreSQL real (requiere Docker)
```

### Unitarias y de capa (`*Test`, Surefire)

| Capa | Pruebas | Qué cubren |
|---|---|---|
| Entidades | `WorkAttendanceTest`, `UserTest` | Cierre de jornada, cálculo de horas, normalización de correo y áreas |
| Service | `AttendancePolicyTest`, `UserServiceTest`, `AttendanceServiceTest` | Tolerancia (pruebas parametrizadas), alta y edición, marcajes, vista del supervisor, con repositorios simulados con **Mockito** |
| Controller | `UserControllerTest` (`@WebMvcTest`) | Contrato JSON en snake_case, enums numéricos, formato de errores, header `TIMESTAMP` |
| Seguridad | `KeycloakSecurityTest` | 401 sin token, 403 por rol y mapeo de roles del realm de Keycloak |
| Repository | `RepositoryTest` (`@DataJpaTest`) | Migraciones Flyway, conversión de enums, restricciones únicas, consulta del equipo en una sola query |
| Integración | `WorkAttendanceFlowIntegrationTest` (`@SpringBootTest`) | Flujo completo con H2 + MockMvc |

Estas pruebas usan H2 en modo PostgreSQL y ejecutan las **mismas migraciones** de Flyway que producción, así que no necesitan Docker.

### End-to-end (`*IT`, Failsafe)

La aplicación completa arranca en un puerto aleatorio y cada prueba le habla por **HTTP real**, igual que el frontend, contra un **PostgreSQL 16 real** que levanta Testcontainers y migra Flyway. Entre pruebas se borra todo excepto los usuarios semilla, así que cada escenario empieza desde el mismo estado.

| Suite | Escenarios |
|---|---|
| `PlatformIT` | Health check, documento OpenAPI, CORS permitido para `localhost:5173` y rechazado para otros orígenes, 404 en rutas inexistentes |
| `UserManagementIT` | Alta y lectura, correo normalizado y duplicados sin importar mayúsculas, número de empleado duplicado, errores de validación, enums inválidos, JSON mal formado, supervisor inválido, actualización parcial, login (200 / 401 / 404) |
| `AttendanceIT` | Ciclo de la jornada (entrada, salida, marcajes duplicados, nueva jornada al día siguiente), límites de tolerancia 9:15:00 / 9:15:01 / 10:00:00 / 10:00:01, falta con 0 horas, fecha local vs. UTC, errores de marcaje, header `TIMESTAMP` inválido o ausente |
| `SupervisorTeamIT` | Solo ve a su equipo, estado y horas de cada miembro, jornadas abiertas de días pasados (hasta las 17:00), día sin marcajes, equipo vacío, fecha obligatoria |
| `ConcurrencyIT` | 10 entradas simultáneas del mismo empleado crean una sola jornada; 10 altas simultáneas con el mismo correo crean un solo usuario (nunca responden 500) |
| `UserJourneyIT` | Recorrido completo: el admin crea un supervisor y un empleado, el empleado entra y sale, el supervisor revisa el día y el admin desactiva al empleado |

Sin Docker, puedes apuntar las E2E a una base PostgreSQL desechable (se borran sus datos):

```bash
E2E_JDBC_URL=jdbc:postgresql://localhost:5432/work_attendance_e2e E2E_DB_USER=postgres E2E_DB_PASSWORD=postgres ./mvnw verify
```

En Windows (PowerShell):

```powershell
$env:E2E_JDBC_URL="jdbc:postgresql://localhost:5432/work_attendance_e2e"; .\mvnw.cmd verify
```

### CI/CD

Cada push y pull request corre en **GitHub Actions** ([`ci-cd.yml`](.github/workflows/ci-cd.yml)): pruebas unitarias → pruebas E2E contra PostgreSQL → construcción de la imagen Docker. En `main` y en tags `v*` la imagen se publica en GitHub Container Registry. Detalles en [docs/ci-cd.md](docs/ci-cd.md).

## Seguridad con Keycloak (opcional)

Por defecto la API está abierta, igual que en la prueba técnica. Con el perfil `keycloak` se convierte en un *resource server* OAuth2 que valida los JWT emitidos por Keycloak:

| Endpoint | Rol requerido |
|---|---|
| `POST /api/users`, `PUT /api/users/{id}`, `GET /api/users/by-role/{role}` | `ADMIN` |
| `GET /api/users/by-supervisor/{id}` | `SUPERVISOR` o `ADMIN` |
| `GET /api/users/{id}`, `POST /api/users/{id}/check` | Cualquier usuario autenticado |
| `GET /api/health`, `POST /api/users/login`, Swagger | Público |

```bash
docker compose up -d                       # importa el realm keycloak/work-attendance-realm.json
./mvnw spring-boot:run -Dspring-boot.run.profiles=keycloak

# Obtener un token (usuarios de demostración: admin / admin-demo, s1 / s1-demo, u1 / u1-demo)
curl -s -X POST http://localhost:8080/realms/work-attendance/protocol/openid-connect/token \
  -d grant_type=password -d client_id=work-attendance-frontend -d username=admin -d password=admin-demo

curl http://127.0.0.1:8000/api/users/by-role/2 -H "Authorization: Bearer <access_token>"
```

Los roles del realm (`realm_access.roles`) se convierten en *authorities* de Spring (`ROLE_ADMIN`, etc.) en `KeycloakJwtAuthenticationConverter`. Las contraseñas del realm son solo para demostración local.

## API

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/api/health` | Estado del servicio |
| POST | `/api/users/` | Crear empleado |
| PUT | `/api/users/{id}` | Actualización parcial |
| POST | `/api/users/login` | Login con correo y número de empleado |
| POST | `/api/users/{id}/check` | Marcaje: `{"type": 1}` entrada, `{"type": 2}` salida |
| GET | `/api/users/{id}` | Detalle con estado y horas del día |
| GET | `/api/users/by-role/{role}` | 1=USER, 2=SUPERVISOR, 3=ADMIN |
| GET | `/api/users/by-supervisor/{id}?date=YYYY-MM-DD` | Asistencia del equipo |

El header opcional `TIMESTAMP` (ISO-8601) fija la hora de la petición, igual que en la versión original. La colección de Postman está en `postman/`.

## Decisiones de la migración

- **De índices manuales a restricciones de la base de datos.** En MongoDB la unicidad de correo y número de empleado dependía de documentos índice (`EMAIL#`, `EMPLOYEE_NUMBER#`, `SUPERVISOR#`) que el código tenía que mantener sincronizados. En PostgreSQL esto lo garantizan `UNIQUE`, `FOREIGN KEY` y un índice por `supervisor_id`. Si dos peticiones compiten, la base de datos lo detecta y la API responde 409.
- **Sin N+1 en la vista del supervisor.** La versión original consultaba la asistencia empleado por empleado. Ahora se obtienen todas las jornadas del equipo en una sola consulta (`findByUserIdInAndAttendanceDate`).
- **Zona horaria.** Con `java.time.ZoneId` se evita un detalle de `pytz`: pasar `tzinfo=pytz.timezone(...)` a `datetime.combine` usa el desfase histórico LMT (−06:37) en lugar de −06:00. Además, la fecha de la jornada se calcula siempre en hora local, también en la consulta por id.
- **Validación del supervisor.** Al asignar un supervisor se verifica que exista y que no tenga rol `USER`.
- **DTOs separados de las entidades.** La API nunca expone las entidades JPA: los requests llevan la validación y los responses conservan el JSON de la versión original.
- **Reloj inyectable (`Clock`).** Permite probar las reglas de horario de forma determinista.
