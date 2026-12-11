# Arquitectura

## Vista general

La API sigue una **arquitectura por capas**. Cada capa solo conoce a la de abajo:

```mermaid
flowchart TB
    Client["Frontend React / Postman"] -->|HTTP + JSON snake_case| Controller
    subgraph App["Spring Boot"]
        Security["SecurityFilterChain<br/>(abierto o Keycloak)"] --> Controller
        Controller["controller<br/>user · attendance · health<br/>(*Controller + *Api por dominio)"] --> Service
        Service["service<br/>UserService · AttendanceService · AttendancePolicy"] --> Repository
        Service --> Mapper["mapper<br/>UserMapper"]
        Repository["repository<br/>Spring Data JPA"] --> Entity["entity<br/>User · WorkAttendance"]
        Advice["exception<br/>GlobalExceptionHandler"]
    end
    Repository -->|SQL| DB[("PostgreSQL 16<br/>esquema de Flyway")]
    Controller -. errores .-> Advice
```

| Capa | Responsabilidad | Lo que **no** hace |
|---|---|---|
| `controller` | Recibir HTTP, validar el DTO (`@Valid`), leer el header `TIMESTAMP`, devolver el DTO de respuesta | Reglas de negocio, acceso a datos |
| `service` | Casos de uso dentro de una transacción: validar duplicados, abrir/cerrar jornadas, consultar equipos | Conocer HTTP (no recibe `HttpServletRequest`) |
| `entity` | Estado y reglas propias del objeto: `WorkAttendance.registerCheck`, `workedTime`, `User.normalizeEmail` | Consultas a la base de datos |
| `repository` | Consultas con Spring Data (métodos derivados del nombre) | Lógica |
| `mapper` | Convertir entidades a DTOs: la API nunca expone entidades JPA | — |
| `dto` | Contrato JSON (records inmutables) | — |
| `config` | Beans y propiedades (`Clock`, `AttendancePolicy`, CORS, resolución del `TIMESTAMP`) | — |

## Paquetes

```
com.juanvasco.workattendance
├── controller   Un paquete por dominio; en cada uno, *Controller (rutas) + *Api (documentación)
│   ├── user       UserController, UserApi
│   ├── attendance AttendanceController, AttendanceApi
│   └── health     HealthController, HealthApi
├── service      UserService, AttendanceService, AttendancePolicy
├── repository   UserRepository, WorkAttendanceRepository
├── entity       Un paquete por dominio, con sus entidades, enums y converters
│   ├── user       User, Role, Area (+ converters)
│   ├── attendance WorkAttendance, AttendanceStatus, CheckType (+ converter)
│   └── common     CodedEnum, CodedEnumConverter
├── dto          request/ y response/ (records)
├── mapper       UserMapper
├── exception    ApiException + subclases, GlobalExceptionHandler
├── security     SecurityConfig, KeycloakJwtAuthenticationConverter
└── config       ApplicationConfig, AttendanceProperties, CorsProperties, WebConfig,
                 RequestTimestamp + RequestTimestampResolver
```

## Controllers delgados

Cada controller solo declara rutas y llama a un service:

| Controller | Rutas | Service |
|---|---|---|
| `UserController` | crear, actualizar, login, consultar por id y por rol | `UserService` |
| `AttendanceController` | `/{userId}/check`, `/by-supervisor/{id}` | `AttendanceService` |

Los dos comparten el prefijo `/api/users` para mantener las URLs del original.

Cada dominio es un paquete (`controller/user`, `controller/attendance`, `controller/health`) con **dos archivos: las llamadas en el controller y la documentación OpenAPI en una interfaz** (`UserApi`, `AttendanceApi`, `HealthApi`): ahí están `@Tag`, `@Operation`, `@ApiResponse` con los errores de cada endpoint y la descripción del header `TIMESTAMP`. El controller implementa la interfaz y solo conserva las rutas y la validación:

```java
// controller/attendance/AttendanceApi.java  →  solo documentación
@Operation(summary = "Register a check-in (1) or check-out (2)")
@ApiResponse(responseCode = "400", description = "Check-out without check-in, ...")
CheckResponse check(UUID userId, CheckRequest request, @Parameter(hidden = true) Instant timestamp);

// controller/attendance/AttendanceController.java  →  solo rutas y llamadas al service
@Override
@PostMapping("/{userId}/check")
public CheckResponse check(@PathVariable UUID userId, @Valid @RequestBody CheckRequest request,
                           @RequestTimestamp Instant timestamp) {
    return attendanceService.registerCheck(userId, request, timestamp);
}
```

springdoc combina las anotaciones de la interfaz con las rutas del controller, así que Swagger UI muestra todo junto.

## Recorrido de una petición: registrar una entrada

`POST /api/users/{id}/check` con `{"type": 1}` y el header `TIMESTAMP: 2026-04-10T15:05:00Z`:

```mermaid
sequenceDiagram
    autonumber
    participant C as Cliente
    participant F as SecurityFilterChain
    participant R as RequestTimestampResolver
    participant UC as AttendanceController
    participant AS as AttendanceService
    participant P as AttendancePolicy
    participant WR as WorkAttendanceRepository
    participant DB as PostgreSQL

    C->>F: POST /api/users/{id}/check
    F->>UC: petición autorizada
    UC->>R: resolver @RequestTimestamp
    R-->>UC: Instant (o "ahora" si no hay header)
    UC->>AS: registerCheck(id, request, timestamp)
    Note over AS: @Transactional
    AS->>P: workDate(timestamp)
    P-->>AS: 2026-04-10 (hora de CDMX)
    AS->>WR: findByUserIdAndAttendanceDate
    WR->>DB: SELECT ...
    alt no hay jornada
        AS->>P: statusForCheckIn(timestamp)
        AS->>WR: save(WorkAttendance.checkIn(...))
    else jornada abierta
        AS->>AS: attendance.registerCheck(type, timestamp)
    end
    AS-->>UC: CheckResponse
    UC-->>C: 200 {"success": true, ...}
```

Si algo falla en el camino, el service lanza una excepción de negocio (por ejemplo `CheckOutWithoutCheckInException`), la transacción se revierte y `GlobalExceptionHandler` la convierte en la respuesta JSON.

## Inyección de dependencias

Todas las dependencias se reciben **por constructor** (sin `@Autowired` en campos):

```java
public AttendanceService(UserRepository userRepository,
                         WorkAttendanceRepository attendanceRepository,
                         AttendancePolicy policy) { ... }
```

- Los campos son `final`: el objeto nace completo y no cambia.
- En pruebas unitarias se construye con `new AttendanceService(mockRepo, mockRepo, AttendancePolicy.defaults())`, sin levantar Spring.
- Spring crea los beans anotados (`@Service`, `@RestController`, `@Component`) y los declarados con `@Bean` en `ApplicationConfig`:
  - `Clock`: el reloj del sistema. Se inyecta para que las pruebas usen un reloj fijo.
  - `AttendancePolicy`: se construye con los valores de `attendance.*` en `application.yml`.

## Transacciones

- Los métodos públicos de los services llevan `@Transactional`; las consultas, `@Transactional(readOnly = true)`.
- Las entidades cargadas dentro de una transacción están **administradas** por JPA: si se modifican, Hibernate genera el `UPDATE` al hacer commit (por eso `UserService.update` no llama a `save`).
- `spring.jpa.open-in-view: false`: la sesión de JPA no sigue abierta mientras se escribe la respuesta. Así no hay consultas ocultas en el controller y los DTOs se arman dentro del service.

## Manejo de errores

Las reglas de negocio lanzan subclases de `ApiException`, cada una con su `name`, mensaje y código HTTP. `GlobalExceptionHandler` (`@RestControllerAdvice`) produce siempre el mismo formato que la versión FastAPI:

```json
{ "name": "check_out_without_check_in", "message": "Cannot check out because check in was not registered." }
```

| Situación | HTTP | `name` |
|---|---|---|
| Regla de negocio (`ApiException`) | La de la excepción (400, 401, 404) | La de la excepción |
| Body inválido (`@Valid`) | 422 | `validation_error`, con lista `errors` por campo |
| JSON mal formado o parámetro con tipo incorrecto | 422 | `validation_error` |
| Dos peticiones chocan (llave única o `@Version`) | 409 | `conflict` |
| Error de Spring (404, 405, 415…) | El mismo | `http_error` |
| Cualquier otro error | 500 | `{"status": "An error has occurred"}`; el detalle solo va al log |

## Configuración

| Propiedad | Default | Uso |
|---|---|---|
| `attendance.timezone` | `America/Mexico_City` | Zona en la que se decide la fecha de la jornada y la puntualidad |
| `attendance.check-in-hour` / `check-out-hour` | `09:00` / `17:00` | Horario oficial |
| `attendance.late-tolerance` / `absent-after` | `15m` / `60m` | Tolerancias |
| `app.security.enabled` | `false` | Activa Keycloak (perfil `keycloak`) |
| `app.cors.allowed-origins` | puertos locales de Vite/React | Orígenes permitidos |
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`, `PORT` | locales | Variables de entorno |

Las propiedades se leen con records tipados (`AttendanceProperties`, `CorsProperties`) y `@EnableConfigurationProperties`, en lugar de `@Value` sueltos.
