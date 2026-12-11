# Pruebas

## Estrategia

```mermaid
flowchart TB
    E2E["E2E (*IT) · 29<br/>App completa por HTTP + PostgreSQL real<br/>correo en memoria + Claude falso"]
    Slice["De capa · @DataJpaTest sobre H2 con las migraciones Flyway"]
    Unit["Unitarias · entidades, reglas, normalizador, PDF, JWT, Argon2, services con Mockito"]
    E2E --- Slice --- Unit
```

| Nivel | Cantidad | Qué aporta |
|---|---|---|
| Unitarias y de capa (`*Test`) | 67 | Reglas de negocio aisladas, en segundos, sin Docker |
| End-to-end (`*IT`) | 29 | El sistema real: HTTP, seguridad, transacciones, SQL de PostgreSQL y el contrato JSON |

## Cómo ejecutarlas

```bash
./mvnw test     # unitarias y de capa (Surefire). Solo Java 21
./mvnw verify   # además las E2E (Failsafe). Necesita Docker para Testcontainers
```

Sin Docker, apunta las E2E a una base PostgreSQL **desechable** (se borran sus datos):

```bash
E2E_JDBC_URL=jdbc:postgresql://localhost:5433/clean_cash_e2e E2E_DB_USER=clean_cash E2E_DB_PASSWORD=clean_cash ./mvnw verify
```

## Dobles de prueba en las E2E

Las E2E no deben depender de Gmail ni de la API de Claude (costo, red, resultados variables). En lugar de simular las clases internas, se reemplaza **solo el borde** del sistema:

| Servicio real | Sustituto | Cómo se conecta |
|---|---|---|
| SMTP | `RecordingMailGateway`: guarda los correos en memoria | Bean `@Primary` en la configuración de prueba |
| Claude Messages API | `AnthropicStub`: servidor HTTP local (`com.sun.net.httpserver`, incluido en el JDK) | `app.anthropic.base-url` apunta a él |

Así **todo** el código de producción se ejecuta, incluido el `RestClient` que habla con Claude, la construcción de la petición y el manejo de errores HTTP. Cada prueba decide qué responde el servidor falso (movimientos, un 400 por PDF protegido, un 400 por saldo, un 529).

Con la bandeja de correo, las pruebas leen el enlace de recuperación del HTML y lo usan, igual que haría un usuario.

## Qué cubre cada clase

### Unitarias y de capa

| Clase | Cubre |
|---|---|
| `InputRulesTest` | Nombres con acentos, usuario, fuerza y confirmación de contraseña, con sus códigos de error |
| `JwtServiceTest` | Ida y vuelta del JWT, firma con otra llave, token alterado, `signature` falsa, secreto corto, esquemas del header |
| `PasswordHasherTest` | Argon2id con sal, y que **un hash generado en Python** se acepte |
| `VerificationTest` | 3 intentos, código vencido, sesión activa/cerrada, enlace de un solo uso |
| `GoalTest` | Objetivo de metas periódicas, progreso, cierre automático, abonos borrados, metas futuras |
| `TransactionTest` | Subtipos, banderas `can_be_updated`/`can_be_finished`, actualización parcial |
| `TransactionServiceTest` | Periodo gana sobre `is_unique`, reglas con códigos, terminar movimientos, aislamiento gasto/ingreso |
| `GoalServiceTest` | Reglas de periodo, abonos solo en curso, borrar abono en meta completada (bug del original) |
| `StatementImportServiceTest` | Decodificación base64/data URL, límites, SHA-256, duplicados al importar, límite de 300 |
| `StatementNormalizerTest` | Filas inválidas, montos, categorías desconocidas, recortes, totales con tolerancia, duplicados contados |
| `AnthropicStatementParserTest` | Sin API key → 503, forma de la petición (tool forzada, documento, catálogo), errores de PDF vs. de cuenta |
| `ReportServiceTest` | Expansión de periodos, sin desfase de fechas, filtro inclusivo, textos del periodo en español, tasa de ahorro |
| `PdfReportRendererTest` | El PDF se abre, tiene las secciones, totales y paginación; reporte vacío; helpers de formato |
| `EmailNotificationServiceTest` | Enlace de recuperación, asunto y contenido del reporte, escape de HTML |
| `TransactionRepositoryTest` | `@DataJpaTest`: migraciones Flyway, borrado lógico, llaves foráneas, metas con abonos |

### End-to-end

| Suite | Escenarios |
|---|---|
| `AuthIT` | Registro y correo, duplicados, validaciones, errores de login, rutas protegidas, una sola sesión, logout, verificación con intentos, recuperación y cambio de contraseña, rutas públicas y OpenAPI |
| `TransactionIT` | Subtipos y banderas, códigos de error, 422 con ubicación del campo, modificar, terminar, aislamiento entre tipos y usuarios |
| `StatementIT` | Lectura normalizada, importar y reimportar sin duplicados, archivos inválidos, errores de Claude, validación de la importación |
| `GoalIT` | Meta periódica hasta completarse, meta futura, reglas de periodo, borrar abonos, ciclo de vida |
| `ReportIT` | Expansión de periódicos y metas en el reporte, PDF adjunto por correo con asunto y tasa de ahorro |

## Técnicas que vale la pena notar

- **Tiempo controlado.** El código usa `TimeProvider` (un `Clock` + zona) en lugar de `Instant.now()`. Las unitarias usan `FixedTime.june15()`; las E2E calculan fechas relativas a hoy en hora de CDMX.
- **H2 en modo PostgreSQL** para `@DataJpaTest`, con las mismas migraciones. `NON_KEYWORDS=VALUE` permite la columna `value`, que es palabra reservada en H2 pero no en PostgreSQL. `@AutoConfigureTestDatabase(replace = NONE)` evita que Spring cambie esa base por una genérica.
- **Base limpia por prueba.** `E2ETestBase` hace `TRUNCATE ... CASCADE` antes de cada prueba.
- **Un solo contenedor** compartido por todas las clases E2E (campo estático).
- **Usuarios únicos por prueba** (`unique()`), para que las pruebas no dependan unas de otras.
- **Un PDF de muestra** queda en `target/report-sample.pdf` después de `PdfReportRendererTest`, para revisarlo a ojo.
