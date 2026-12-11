# CleanCash API — Spring Boot

Autor: **Juan Esteban Vasco Giraldo**

API de finanzas personales: gastos e ingresos (únicos o periódicos), metas de ahorro, reportes en PDF por correo e importación de estados de cuenta bancarios leídos con IA. Es la migración a **Java 21 + Spring Boot 3.5 + PostgreSQL** del backend original en FastAPI (`ADS-Backend`). Conserva **el mismo contrato HTTP** (rutas, JSON en snake_case, códigos y mensajes de error), así que el frontend de CleanCash funciona sin cambios.

Forma parte de mi [portafolio de Java](../README.md).

| | Versión original | Esta versión |
|---|---|---|
| Lenguaje / framework | Python, FastAPI, Pydantic | Java 21, Spring Boot 3.5, Bean Validation |
| Persistencia | DynamoDB (una sola tabla con prefijos `USER#`, `TRANSACTION#`…) | PostgreSQL 16 con Spring Data JPA (Hibernate) |
| Esquema | Implícito en el código | Migraciones versionadas con **Flyway** |
| Arquitectura | CQRS por handlers (application / domain / infrastructure) | Por capas: controller → service → repository |
| Autenticación | JWT HS256 + sesión en base de datos | Lo mismo, con **Spring Security** y Nimbus JOSE |
| Contraseñas | Argon2 (argon2-cffi) | Argon2id (Spring Security + BouncyCastle), compatible con los hashes existentes |
| PDF | ReportLab | OpenPDF |
| IA | SDK de Anthropic | Claude Messages API con `RestClient` |
| Pruebas | — | 67 pruebas unitarias y de capa (**JUnit 5, Mockito, AssertJ**) + 29 pruebas **E2E** (**RestAssured + Testcontainers**) |

## Documentación

La carpeta [`docs/`](docs/README.md) explica cómo está construido el proyecto y por qué:
[arquitectura](docs/arquitectura.md) · [reglas de negocio](docs/reglas-de-negocio.md) · [modelo de datos](docs/modelo-de-datos.md) · [seguridad](docs/seguridad.md) · [estados de cuenta con IA](docs/estados-de-cuenta.md) · [pruebas](docs/pruebas.md) · [CI/CD](docs/ci-cd.md) · [decisiones de diseño](docs/decisiones.md).

El código tiene Javadoc en inglés en cada paquete y clase. Para generar la referencia HTML en `target/reports/apidocs`:

```bash
./mvnw javadoc:javadoc
```

## Características

- **Movimientos**: gastos e ingresos únicos, periódicos (diario, semanal, quincenal, mensual) o estimados (periódicos con fecha de fin), con categorías, finalización y borrado lógico.
- **Metas de ahorro**: monto específico o pagos periódicos; progreso, estado (no iniciada, en curso, completada) y abonos.
- **Reportes**: los movimientos periódicos se expanden en cada ocurrencia hasta hoy; el reporte en PDF (resumen, gráfica mensual, barras por categoría y detalle) se envía por correo.
- **Estados de cuenta con IA**: el PDF del banco se envía a Claude, que devuelve los movimientos estructurados mediante *tool use*. El usuario los revisa y los importa. Un estado de cuenta se identifica por el SHA-256 del archivo, así que leerlo o importarlo dos veces no duplica movimientos.
- **Cuentas**: registro con reCAPTCHA opcional, verificación de correo con código de 6 dígitos (3 intentos), recuperación de contraseña por enlace de un solo uso y una sola sesión activa por usuario.
- Documentación OpenAPI en `http://localhost:8000/docs` (el JSON en `/openapi.json`).

## Estructura

```
src/main/java/com/juanvasco/cleancash
├── controller     Un paquete por dominio (user, transaction, goal, report, health): en cada uno,
│                  *Controller con las rutas y *Api con la documentación OpenAPI
├── service        Cuentas, sesiones, verificación de correo, contraseñas, movimientos, metas e importación
│   ├── statement  Normalización de la respuesta de Claude y detección de duplicados
│   └── report     Expansión de periodos, resumen y PdfReportRenderer (OpenPDF)
├── repository     Spring Data JPA
├── entity         Un paquete por dominio: entidades, sus enums con código numérico y sus converters
│   ├── user       User, UserEmail, Session, Verification, Recovery, Genre
│   ├── transaction Transaction, TransactionType, TransactionSubtype, BillConcept, IncomeConcept
│   ├── goal       Goal, GoalPayment, GoalType
│   ├── report     ReportType
│   └── common     CodedEnum, CodedEnumConverter, FinancialPeriod (compartidos)
├── dto            Requests (con Bean Validation) y responses en el formato JSON original
├── integration
│   ├── mail       MailGateway (SMTP o solo log), plantillas HTML y correos
│   ├── anthropic  AnthropicStatementParser (Claude Messages API)
│   └── recaptcha  Verificación de Google reCAPTCHA
├── security       JWT de sesión, filtro de autenticación, Argon2 y SecurityConfig
├── exception      Excepciones de negocio con su error_code y GlobalExceptionHandler
└── config         Propiedades, reloj, OpenAPI y rutas con o sin "/" final
src/main/resources/db/migration   V1 esquema
src/main/resources/mail           Plantillas HTML de los correos y logo
src/main/resources/prompts        Prompt del lector de estados de cuenta
```

Flujo de una petición: el filtro de seguridad valida el JWT contra la sesión guardada → el controller valida el DTO → el service aplica las reglas dentro de una transacción → el repository lee o escribe en PostgreSQL. Las entidades contienen sus propias reglas (por ejemplo, `Goal` calcula su progreso y `Verification` cuenta los intentos).

## Ejecutar en local

Requisitos: **Java 21** y **Docker**. No hace falta instalar Maven, porque el proyecto incluye el wrapper `mvnw`.

```bash
# 1) Levantar PostgreSQL (puerto 5433)
docker compose up -d

# 2) Ejecutar la API en http://127.0.0.1:8000/api
./mvnw spring-boot:run          # Windows: mvnw.cmd spring-boot:run
```

Sin configuración extra la API funciona completa, excepto que los correos solo se escriben en el log y la lectura de estados de cuenta responde 503. Para activarlos, copia `.env.example` a `.env` (no se sube al repositorio) o define las variables de entorno:

| Variable | Uso |
|---|---|
| `JWT_SECRET` | Clave HS256 de los JWT (mínimo 32 bytes). **Obligatoria fuera de desarrollo** |
| `ANTHROPIC_API_KEY`, `ANTHROPIC_MODEL` | Lectura de estados de cuenta con Claude |
| `MAIL_ENABLED`, `GMAIL_USER`, `GMAIL_PASSWORD` | Envío real de correos por SMTP |
| `FRONTEND_URL` | Base de los enlaces de los correos |
| `RECAPTCHA_ENABLED`, `RECAPTCHA_SECRET` | reCAPTCHA en el registro |
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`, `PORT` | Base de datos y puerto |

`scripts/seed_demo.py` llena una cuenta ya registrada con unos 6 meses de movimientos y metas, usando la API (`python scripts/seed_demo.py --api http://127.0.0.1:8000/api --email tu@correo.com`; requiere `requests`).

## Pruebas

```bash
./mvnw test      # pruebas unitarias y de capa (rápidas, sin Docker)
./mvnw verify    # además, las pruebas E2E contra PostgreSQL real (requiere Docker)
```

### Unitarias y de capa (`*Test`, Surefire)

| Capa | Pruebas | Qué cubren |
|---|---|---|
| Entidades | `VerificationTest`, `GoalTest`, `TransactionTest` | Intentos del código, sesiones, enlaces de un solo uso, progreso de metas, subtipos y banderas de los movimientos |
| Service | `InputRulesTest`, `TransactionServiceTest`, `GoalServiceTest`, `StatementImportServiceTest` | Reglas con sus códigos de error, con repositorios simulados con **Mockito** |
| Estados de cuenta | `StatementNormalizerTest`, `AnthropicStatementParserTest` | La respuesta de Claude no se da por buena: filas inválidas, montos, categorías desconocidas, totales, duplicados, forma de la petición |
| Reportes | `ReportServiceTest`, `PdfReportRendererTest`, `EmailNotificationServiceTest` | Expansión de periodos sin desfase de fechas, textos del periodo en español, contenido del PDF y del correo |
| Seguridad | `JwtServiceTest`, `PasswordHasherTest` | Firma y verificación del JWT, compatibilidad con hashes Argon2 generados en Python |
| Repository | `TransactionRepositoryTest` (`@DataJpaTest`) | Migraciones Flyway, borrado lógico, llaves foráneas, carga de metas con sus abonos |

### End-to-end (`*IT`, Failsafe)

La aplicación completa arranca en un puerto aleatorio y cada prueba le habla por **HTTP real** contra un **PostgreSQL 16 real** (Testcontainers + Flyway). Los correos se guardan en una bandeja en memoria y la API de Claude se reemplaza por un servidor HTTP local, así que los flujos se prueban de punta a punta sin servicios externos.

| Suite | Escenarios |
|---|---|
| `AuthIT` | Registro y correo de verificación, duplicados, validaciones, login, una sola sesión activa, logout, esquemas `JWT` y `Bearer`, verificación con 3 intentos, recuperación y cambio de contraseña, rutas públicas |
| `TransactionIT` | Subtipos y banderas, códigos de error, 422 con la ubicación del campo, modificación, finalización, aislamiento entre gastos/ingresos y entre usuarios |
| `StatementIT` | Lectura normalizada, importación y reimportación sin duplicados, archivos inválidos o demasiado grandes, errores de Claude (400 del PDF vs. 503 de la cuenta), límite de 300 movimientos |
| `GoalIT` | Metas periódicas hasta completarse, metas futuras, reglas de periodo, borrado de abonos, ciclo de vida |
| `ReportIT` | Expansión de movimientos periódicos y metas, generación del PDF y envío por correo |

Sin Docker, puedes apuntar las E2E a una base PostgreSQL desechable (se borran sus datos):

```bash
E2E_JDBC_URL=jdbc:postgresql://localhost:5433/clean_cash_e2e E2E_DB_USER=clean_cash E2E_DB_PASSWORD=clean_cash ./mvnw verify
```

En Windows (PowerShell):

```powershell
$env:E2E_JDBC_URL="jdbc:postgresql://localhost:5433/clean_cash_e2e"; .\mvnw.cmd verify
```

### CI/CD

Cada push y pull request corre en **GitHub Actions** ([`ci-cd.yml`](.github/workflows/ci-cd.yml)): pruebas unitarias → pruebas E2E contra PostgreSQL → construcción de la imagen Docker. En `main` y en tags `v*` la imagen se publica en GitHub Container Registry. Detalles en [docs/ci-cd.md](docs/ci-cd.md).

## API

Todas las rutas aceptan la barra final o no (`/bills` y `/bills/`), como la versión original. Las protegidas llevan el header `Authorization: JWT <token>` (también se acepta `Bearer`).

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/api/health` | Estado del servicio |
| POST | `/api/users` | Registro |
| POST | `/api/users/login` | Login: devuelve `jwt` y `expiration_date` |
| POST | `/api/users/logout` | Cierra la sesión |
| POST | `/api/users/sessions/validate` | Valida un JWT |
| POST | `/api/users/email/verify` | Envía (o reenvía) el código de verificación |
| POST | `/api/users/email/verify/validate` | Valida el código |
| POST | `/api/users/password/reset` | Envía el enlace de recuperación |
| PUT | `/api/users/password/reset/confirm` | Nueva contraseña con el enlace |
| PUT | `/api/users/password` | Cambia la contraseña |
| GET | `/api/users` | Perfil |
| POST / GET | `/api/transactions/bills`, `/api/transactions/incomes` | Registrar / listar |
| PUT | `/api/transactions/{bills\|incomes}/modify` | Modificar |
| PUT | `/api/transactions/{bills\|incomes}/finish/{id}` | Terminar hoy un movimiento periódico |
| POST | `/api/transactions/delete/{bills\|incomes}/{id}` | Borrar |
| POST | `/api/transactions/statement` | Leer un estado de cuenta (PDF en base64) |
| POST | `/api/transactions/import` | Importar los movimientos confirmados |
| POST / PUT / GET | `/api/goals` | Crear / editar / listar metas |
| PUT | `/api/goals/finish/{id}` | Terminar una meta |
| POST | `/api/goals/delete/{id}` | Borrar una meta |
| POST | `/api/goals/payment` | Abonar |
| POST | `/api/goals/delete/payment/{goalId}/{paymentId}` | Borrar un abono |
| GET | `/api/reports` | Movimientos para las gráficas |
| POST | `/api/reports` | Genera el PDF y lo envía por correo |

Errores: los de negocio responden `{"error_code": n, "message": "..."}` con su código HTTP; los de validación, `422 {"detail": [{"loc": [...], "msg": "...", "type": "..."}]}`.

## Decisiones de la migración

- **Errores corregidos de la versión original.** `TransactionNotFound` y `PeriodNotValid` se construían con un argumento inexistente y terminaban en 500; terminar un movimiento llamaba a `TransactionsIsEnded` con un argumento que no acepta; borrar un abono *regresaba* la excepción en lugar de lanzarla (respondía 200); y el género no se guardaba al registrarse.
- **Dinero con `BigDecimal`** y `NUMERIC(12,2)` en lugar de `float`, para no acumular errores de redondeo en totales y porcentajes.
- **Fechas periódicas sin desfase.** Cada ocurrencia se calcula desde la fecha de inicio (`start.plusMonths(n)`), así que un cargo del 31 de enero sigue el 28 de febrero y vuelve al 31 de marzo.
- **Integraciones detrás de interfaces.** `MailGateway` y `StatementParser` se pueden sustituir en las pruebas; la URL de Claude es configurable para usar un servidor falso en las E2E.
- **La lectura del estado de cuenta no ocupa una conexión a la base de datos** mientras espera a Claude (puede tardar minutos); solo la importación es transaccional.
- **Restricciones en la base de datos.** Correo y usuario únicos, llaves foráneas y bloqueo optimista (`@Version`); si dos peticiones compiten, la API responde 409.
- **Sin secretos en el repositorio.** Todo se configura por variables de entorno; `.env` está en `.gitignore`.
