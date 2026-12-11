# Decisiones de diseño

Registro breve de las decisiones importantes (formato ADR: contexto, decisión, consecuencias).

## 1. PostgreSQL con restricciones de integridad

- **Contexto.** Correos, números de empleado y jornadas no se pueden duplicar, y las peticiones pueden llegar al mismo tiempo. Validarlo solo en el código deja condiciones de carrera.
- **Decisión.** PostgreSQL con restricciones `UNIQUE`, llaves foráneas y `CHECK`.
- **Consecuencias.** La integridad la garantiza la base de datos incluso con peticiones simultáneas. A cambio, el esquema es rígido y cada cambio necesita una migración de Flyway.

## 2. Flyway y `ddl-auto: validate`

- **Contexto.** `ddl-auto: update` es cómodo pero no versiona el esquema, no se puede revisar en un PR y puede hacer cambios peligrosos.
- **Decisión.** El esquema vive en SQL versionado (`db/migration`). Hibernate solo valida.
- **Consecuencias.** El esquema es reproducible en cualquier entorno y la app no arranca si las entidades no coinciden con la base.

## 3. Arquitectura por capas (en lugar de hexagonal)

- **Contexto.** Una arquitectura hexagonal (puertos y adaptadores) aísla más el dominio, pero agrega interfaces y clases de mapeo en cada frontera.
- **Decisión.** Capas `controller → service → repository`, que es lo más común en proyectos Spring Boot.
- **Consecuencias.** Menos interfaces y menos clases de mapeo, más fácil de leer para alguien nuevo. Las reglas siguen aisladas en entidades y en `AttendancePolicy`, así que se prueban sin infraestructura.

## 4. Contrato HTTP estable

- **Decisión.** JSON en snake_case, enums como números, un solo formato de errores y el header `TIMESTAMP` para fijar la hora del evento.
- **Consecuencias.** El frontend de React no depende de detalles de Java. Algunas convenciones no son las más idiomáticas de REST (por ejemplo, `success: false` con 200 en un marcaje duplicado), pero son las que el cliente espera.

## 5. Reglas de horario en un objeto propio (`AttendancePolicy`)

- **Decisión.** Horarios, tolerancias y zona horaria en una clase inmutable configurada desde `application.yml`; las entidades la reciben como parámetro.
- **Consecuencias.** Cambiar el horario no toca código, y las reglas se prueban con valores fijos en milisegundos.

## 6. Guardar en UTC, decidir en hora local

- **Decisión.** `Instant` y `TIMESTAMPTZ` en UTC en todo el sistema. La conversión a `America/Mexico_City` solo ocurre en `AttendancePolicy`.
- **Consecuencias.** No hay ambigüedad con horario de verano ni con servidores en otra zona. El error típico (que un marcaje de las 21:00 caiga en el día siguiente por estar en UTC) queda cubierto por pruebas.

## 7. Concurrencia: dejar que la base de datos decida

- **Contexto.** Dos entradas simultáneas pueden ver "no hay jornada" y crear dos.
- **Decisión.** No usar bloqueos en Java. La llave única `(user_id, attendance_date)` y `@Version` detectan el choque; `GlobalExceptionHandler` responde 409.
- **Consecuencias.** Funciona con varias instancias de la API (un `synchronized` no lo haría). El cliente que recibe 409 puede reintentar.

## 8. Seguridad opcional con Keycloak

- **Decisión.** Modo abierto por defecto (compatibilidad) y perfil `keycloak` que convierte la API en resource server OAuth2.
- **Consecuencias.** Se demuestra autorización por roles sin complicar el desarrollo local. Ver [seguridad](seguridad.md).

## 9. DTOs como records y mapper explícito

- **Decisión.** La API nunca devuelve entidades JPA; `UserMapper` construye records inmutables.
- **Consecuencias.** Cambiar una entidad no cambia el contrato por accidente, y no hay problemas de serialización con relaciones *lazy*.

## 10. Ids con `UUID.randomUUID()`

- **Decisión.** UUID v4 generados por la aplicación.
- **Consecuencias.** Las entidades tienen id antes de guardarse. Con el volumen de esta API el costo de un UUID aleatorio en el índice es despreciable; en `clean-cash`, con tablas que crecen más, se usa UUID v7 (ordenado por tiempo).

## 11. Controllers delgados con documentación en interfaces

- **Decisión.** Separar `AttendanceController` de `UserController` (cada uno con un solo service), un paquete por dominio y `@Operation`/`@ApiResponse` en interfaces `*Api` junto a cada controller.
- **Consecuencias.** Los controllers solo tienen rutas y delegación, y Swagger documenta además los errores de cada endpoint y el header `TIMESTAMP`. Las URLs no cambian.

## 12. Paquetes por dominio en `controller` y `entity`

- **Decisión.** En lugar de agrupar por tipo técnico (`entity/enums`, `entity/converter`), cada dominio tiene su paquete con todo lo suyo: la entidad, sus enums y sus converters. Lo que usan varios dominios va en `entity/common`.
- **Consecuencias.** Para trabajar en un dominio se abre una sola carpeta. La capa (controller, service, repository) sigue siendo el primer nivel, así que la arquitectura por capas no cambia.
