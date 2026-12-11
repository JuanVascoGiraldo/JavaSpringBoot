# Arquitectura

## Vista general

```mermaid
flowchart TB
    Client["Frontend CleanCash"] -->|HTTP + JSON snake_case| Filters
    subgraph App["Spring Boot"]
        Filters["Filtros<br/>UrlHandlerFilter (barra final)<br/>SessionAuthenticationFilter"] --> Controllers
        Controllers["controller<br/>user · transaction · goal · report · health<br/>(*Controller + *Api por dominio)"] --> Services
        Controllers -. errores .-> Advice["exception<br/>GlobalExceptionHandler"]
        Services["service<br/>UserAccount · Auth · EmailVerification · Password<br/>Transaction · StatementImport · Goal · Report"] --> Repos
        Services --> Integrations
        Repos["repository<br/>Spring Data JPA"] --> Entities["entity<br/>User · Session · Transaction · Goal …"]
        Integrations["integration<br/>mail · anthropic · recaptcha"]
    end
    subgraph Ext["Servicios externos (HTTPS / SMTP)"]
        direction LR
        Mail["Gmail"]
        Claude["Claude Messages API"]
        Google["Google reCAPTCHA"]
    end
    Integrations --> Ext
    Repos -->|SQL| DB[("PostgreSQL 16<br/>Flyway")]
```

| Capa | Responsabilidad |
|---|---|
| `controller` | Rutas HTTP, `@Valid` sobre el DTO, obtener el usuario autenticado con `@CurrentUser UUID userId` y llamar al service |
| `service` | Casos de uso transaccionales y reglas que cruzan entidades (duplicados, estado de una meta, expansión de periodos) |
| `entity` | Estado y reglas propias: `Verification.verify` cuenta intentos, `Goal.addPayment` cierra la meta al completarse, `Transaction.canBeUpdated` |
| `repository` | Consultas derivadas del nombre; `@EntityGraph` para cargar metas con sus abonos en una sola consulta |
| `integration` | Todo lo que sale de la aplicación (correo, Claude, reCAPTCHA), detrás de interfaces o clases propias |
| `security` | JWT, validación de sesión, Argon2 y `SecurityConfig` |
| `dto` | Contrato JSON en records; nunca se exponen entidades |

## Paquetes

```
com.juanvasco.cleancash
├── controller        Un paquete por dominio; en cada uno, *Controller (rutas) + *Api (documentación)
│   ├── user          User, Session, EmailVerification y Password (+ sus *Api)
│   ├── transaction   Transaction, Statement (+ sus *Api) y TransactionKind
│   ├── goal          GoalController, GoalApi
│   ├── report        ReportController, ReportApi
│   └── health        HealthController, HealthApi
├── service           Casos de uso
│   ├── statement     StatementParser (interfaz), StatementNormalizer, DuplicateFilter, MovementKey
│   └── report        ReportService, ReportSummary, PeriodicDates, PdfReportRenderer, SpanishDates
├── repository        Spring Data JPA
├── entity            Un paquete por dominio, con sus entidades, enums y converters
│   ├── user          User, UserEmail, Session, Verification, Recovery, Genre
│   ├── transaction   Transaction y sus enums (tipo, subtipo, conceptos)
│   ├── goal          Goal, GoalPayment, GoalType
│   ├── report        ReportType
│   └── common        CodedEnum, CodedEnumConverter, FinancialPeriod
├── dto               common, user, transaction, goal, report
├── integration
│   ├── mail          MailGateway (interfaz), MailConfig (SMTP o log), TemplateRenderer, EmailNotificationService
│   ├── anthropic     AnthropicStatementParser (implementa StatementParser)
│   └── recaptcha     RecaptchaVerifier
├── security          JwtService, SessionClaims, SessionValidator, SessionAuthenticationFilter,
│                     PasswordHasher, SecurityConfig
├── exception         ApiException + 29 subclases, GlobalExceptionHandler
├── config            AppProperties, TimeProvider, ApplicationConfig, OpenApiConfig, WebConfig
└── util              UuidV7, Money
```

## Controllers delgados

Cada controller solo declara rutas y llama a un service, en unas pocas líneas por endpoint. Tres técnicas lo mantienen así:

**1. Un controller por responsabilidad, agrupados por dominio.** Cada uno usa un solo service, aunque varios compartan el prefijo `/api/users`:

| Dominio | Controller | Rutas | Service |
|---|---|---|---|
| `user` | `UserController` | `POST /api/users`, `GET /api/users` | `UserAccountService` |
| `user` | `SessionController` | `/login`, `/logout`, `/sessions/validate` | `AuthService` |
| `user` | `EmailVerificationController` | `/email/verify`, `/email/verify/validate` | `EmailVerificationService` |
| `user` | `PasswordController` | `/password/reset`, `/password/reset/confirm`, `/password` | `PasswordService` |
| `transaction` | `TransactionController` | `/api/transactions/{bills\|incomes}/...` | `TransactionService` |
| `transaction` | `StatementController` | `/api/transactions/statement`, `/import` | `StatementImportService` |
| `goal` | `GoalController` | `/api/goals/...` | `GoalService` |
| `report` | `ReportController` | `/api/reports` | `ReportService` |

**2. Por dominio, las llamadas en un archivo y la documentación en otro.** Cada dominio es un paquete (`controller/goal`, `controller/transaction`…) con dos archivos por grupo de endpoints: `GoalController` y `GoalApi`. `@Tag`, `@Operation` y `@ApiResponse` (con los códigos de error de cada endpoint) están en la interfaz; el controller la implementa y solo conserva las rutas:

```java
// controller/goal/GoalApi.java  →  solo documentación
@Operation(summary = "Add a payment to a goal in progress")
@ApiResponse(responseCode = "400", description = "Goal not in progress (code 1) or amount <= 0 (5)")
SuccessResponse addPayment(UUID userId, AddPaymentRequest request);

// controller/goal/GoalController.java  →  solo rutas y llamadas al service
@Override
@PostMapping("/payment")
public SuccessResponse addPayment(@CurrentUser UUID userId, @Valid @RequestBody AddPaymentRequest request) {
    goals.addPayment(userId, request);
    return SuccessResponse.OK;
}
```

springdoc lee las anotaciones de la interfaz, así que Swagger UI muestra lo mismo que antes, con más detalle de los errores.

**3. Menos repetición:**

- **`{kind}` para gastos e ingresos.** Las rutas `/bills/...` e `/incomes/...` eran idénticas salvo el tipo. Ahora un solo método atiende ambas con `@PathVariable TransactionKind kind`. El patrón `{kind:bills|incomes}` hace que cualquier otro valor (como `/statement`) no coincida, y `TransactionKindConverter` convierte el texto de la URL al enum. Las URLs siguen siendo las mismas para el frontend.
- **`@CurrentUser`** en lugar de `@AuthenticationPrincipal`: es una meta-anotación que además oculta el parámetro en Swagger, porque no viene de la petición.

## Recorrido de una petición: registrar un gasto

`POST /api/transactions/bills/` con `Authorization: JWT <token>`:

```mermaid
sequenceDiagram
    autonumber
    participant C as Cliente
    participant U as UrlHandlerFilter
    participant S as SessionAuthenticationFilter
    participant V as SessionValidator
    participant TC as TransactionController
    participant TS as TransactionService
    participant TR as TransactionRepository
    participant DB as PostgreSQL

    C->>U: POST /api/transactions/bills/
    U->>S: misma petición como /api/transactions/bills
    S->>V: validate("JWT eyJ...")
    V->>V: firma HS256, claims y signature
    V->>DB: SELECT sessions WHERE id = ?
    V-->>S: userId válido
    S->>TC: SecurityContext con el userId
    TC->>TC: @Valid RegisterTransactionRequest
    TC->>TS: register(userId, BILL, request)
    Note over TS: @Transactional
    TS->>TS: reglas (periodo, fechas, monto, concepto)
    TS->>TR: save(Transaction.register(...))
    TR->>DB: INSERT
    TS-->>TC: id
    TC-->>C: 200 {"success": true}
```

## Integraciones externas

Cada servicio externo está detrás de un punto de extensión, lo que permite cambiarlo por configuración y sustituirlo en pruebas:

| Integración | Abstracción | Implementaciones |
|---|---|---|
| Correo | `MailGateway` (interfaz) | SMTP si `app.mail.enabled=true`; si no, solo log. En E2E, `RecordingMailGateway` |
| Lectura de PDFs | `StatementParser` (interfaz) | `AnthropicStatementParser`. En E2E apunta a un servidor falso con `app.anthropic.base-url` |
| reCAPTCHA | `RecaptchaVerifier` | Desactivado por defecto (`app.recaptcha.enabled`) |
| Hora | `TimeProvider` (`Clock` + zona) | Reloj del sistema; en pruebas, `FixedTime` |

Los correos se arman con plantillas HTML en `resources/mail` (las mismas del original) y `TemplateRenderer` reemplaza los `{{marcadores}}`. Los textos que vienen del usuario se escapan con `HtmlUtils.htmlEscape`.

## Transacciones

- Los métodos de los services que escriben llevan `@Transactional`; los de consulta, `@Transactional(readOnly = true)`.
- `StatementImportService.read` **no** es transaccional a propósito: la llamada a Claude puede tardar minutos y no debe tener ocupada una conexión de la base de datos. Solo la importación (`importMovements`) lo es.
- `open-in-view: false`: no hay consultas ocultas después de salir del service.

## Rutas con y sin barra final

La versión FastAPI declaraba rutas como `/bills/` y `/login`, y el frontend usa ambas formas. `WebConfig` registra el `UrlHandlerFilter` de Spring con la máxima prioridad: quita la barra final **antes** de la seguridad y del ruteo, así que `/bills` y `/bills/` llegan al mismo método y las reglas de seguridad solo se escriben una vez.

## Manejo de errores

| Situación | HTTP | Cuerpo |
|---|---|---|
| Regla de negocio (`ApiException`) | La de la excepción | `{"error_code": 4, "message": "Email x already exists in the db"}` |
| Sin sesión o sesión inválida | 401 | `{"error_code": 401, "message": "Invalid session"}` |
| Body inválido (`@Valid`) | 422 | `{"detail": [{"loc": ["body", "title"], "msg": "...", "type": "Size"}]}` (formato de FastAPI) |
| JSON mal formado, UUID inválido en la ruta | 422 | `{"detail": [...]}` |
| Choque de concurrencia (llave única o `@Version`) | 409 | `{"error_code": 409, ...}` |
| Error inesperado | 500 | `{"status": "An error has occurred"}`; el detalle va al log |

Los `error_code` y mensajes son los mismos del original (incluso los que tienen errores tipográficos), porque el frontend los usa.

## Configuración

Todo se lee en el record `AppProperties` (`app.*`) con `@EnableConfigurationProperties`. Los valores sensibles vienen de variables de entorno (ver la tabla del [README](../README.md#ejecutar-en-local) y `.env.example`).
