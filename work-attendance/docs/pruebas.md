# Pruebas

## Estrategia

```mermaid
flowchart TB
    E2E["E2E (*IT) · 48<br/>App completa por HTTP + PostgreSQL real"]
    Slice["De capa · @WebMvcTest, @DataJpaTest, @SpringBootTest + MockMvc"]
    Unit["Unitarias · entidades, AttendancePolicy, services con Mockito"]
    E2E --- Slice --- Unit
```

- **Unitarias**: rápidas y sin Spring. Prueban las reglas (tolerancias, horas trabajadas, duplicados).
- **De capa**: levantan solo una parte de Spring. `@WebMvcTest` prueba el controller (validación, JSON, códigos HTTP) con el service simulado; `@DataJpaTest` prueba consultas contra H2 con las mismas migraciones Flyway.
- **E2E**: la aplicación completa en un puerto aleatorio, peticiones HTTP reales con RestAssured y PostgreSQL real con Testcontainers. Prueban lo que las demás no pueden: el esquema real, transacciones, concurrencia y el contrato JSON completo.

## Cómo ejecutarlas

```bash
./mvnw test     # unitarias y de capa (Surefire, clases *Test). Solo necesita Java 21
./mvnw verify   # además las E2E (Failsafe, clases *IT). Necesita Docker
```

Sin Docker, las E2E pueden usar una base existente **desechable** (se borran sus datos):

```bash
E2E_JDBC_URL=jdbc:postgresql://localhost:5432/work_attendance_e2e ./mvnw verify
```

La separación por sufijo la hacen los plugins de Maven: Surefire ejecuta `*Test` en la fase `test` y Failsafe ejecuta `*IT` en `integration-test`/`verify`.

## Qué cubre cada clase

| Clase | Tipo | Cubre |
|---|---|---|
| `AttendancePolicyTest` | Unitaria | Límites de puntualidad, retardo y falta; fecha de la jornada en hora de CDMX |
| `WorkAttendanceTest` | Unitaria | Abrir y cerrar jornada, salida antes de la entrada, horas trabajadas en cada caso |
| `UserTest` | Unitaria | Normalización de correo, áreas (al menos una, sin repetidas) y verificación del número de empleado |
| `UserServiceTest` | Unitaria (Mockito) | Duplicados, supervisor válido, actualización parcial, login |
| `AttendanceServiceTest` | Unitaria (Mockito) | Salida sin entrada, marcaje duplicado, vista del equipo |
| `UserControllerTest` | `@WebMvcTest` (ambos controllers) | Validación (422), formato de errores, header `TIMESTAMP` |
| `KeycloakSecurityTest` | `@WebMvcTest` | 401 sin token, 403 por rol, mapeo de roles del realm |
| `RepositoryTest` | `@DataJpaTest` | Consultas derivadas, llaves únicas, áreas |
| `WorkAttendanceFlowIntegrationTest` | `@SpringBootTest` + MockMvc | Flujo login → marcajes → consulta sobre H2 |
| `UserManagementIT` | E2E | Crear, actualizar, consultar y login, con sus errores |
| `AttendanceIT` | E2E | Ciclo de la jornada, tolerancias, errores |
| `SupervisorTeamIT` | E2E | Vista del equipo por fecha |
| `ConcurrencyIT` | E2E | 10 entradas simultáneas crean una sola jornada; 10 altas con el mismo correo crean un solo usuario |
| `UserJourneyIT` | E2E | Un día completo de un empleado de punta a punta |
| `PlatformIT` | E2E | Health, documentación OpenAPI y CORS (origen permitido y rechazado) |

## Técnicas que vale la pena notar

- **Reloj controlado.** El código nunca llama a `Instant.now()` directamente: usa el `Clock` inyectado o el header `TIMESTAMP`. Las pruebas fijan la hora y son deterministas a cualquier hora del día.
- **Base limpia por prueba.** `E2ETestBase` borra los datos antes de cada prueba, conservando los usuarios semilla de `V2`.
- **Un solo contenedor.** El contenedor de PostgreSQL se arranca una vez (campo estático) y lo comparten todas las clases E2E, así que la suite corre en segundos después del primer arranque.
- **Concurrencia real.** `ConcurrencyIT` lanza peticiones en paralelo con un `ExecutorService` y verifica que la base de datos quede consistente; acepta 200 o 409, nunca duplicados ni 500.
