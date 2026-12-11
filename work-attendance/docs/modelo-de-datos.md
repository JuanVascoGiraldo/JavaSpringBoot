# Modelo de datos

## Diagrama

```mermaid
erDiagram
    users ||--o{ users : "supervisa"
    users ||--o{ user_areas : "pertenece a"
    users ||--o{ work_attendances : "registra"

    users {
        UUID id PK
        VARCHAR employee_number UK
        VARCHAR first_name
        VARCHAR last_name
        VARCHAR email UK
        BOOLEAN is_active
        INTEGER role "1 USER, 2 SUPERVISOR, 3 ADMIN"
        UUID supervisor_id FK
        TIMESTAMPTZ created_at
        TIMESTAMPTZ updated_at
        BIGINT version "bloqueo optimista"
    }
    user_areas {
        UUID user_id PK, FK
        INTEGER area_order PK
        INTEGER area "1..5"
    }
    work_attendances {
        UUID id PK
        UUID user_id FK
        DATE attendance_date
        TIMESTAMPTZ check_in_time
        TIMESTAMPTZ check_out_time
        INTEGER status "1..4"
        TIMESTAMPTZ created_at
        TIMESTAMPTZ updated_at
        BIGINT version
    }
```

## De MongoDB a PostgreSQL

La versión original guardaba usuarios en una colección y mantenía a mano una colección de "índices" (`EMAIL#...`, `EMPLOYEE_NUMBER#...`, `SUPERVISOR#...`) para buscar y evitar duplicados. En PostgreSQL eso lo resuelve la base de datos:

| En MongoDB | En PostgreSQL |
|---|---|
| Documento índice `EMAIL#correo` | `UNIQUE (email)` |
| Documento índice `EMPLOYEE_NUMBER#num` | `UNIQUE (employee_number)` |
| Documento índice `SUPERVISOR#id` | Llave foránea `supervisor_id` + índice `idx_users_supervisor` |
| Lista de áreas dentro del usuario | Tabla `user_areas` (`@ElementCollection` en JPA) |
| Validar a mano que no haya dos jornadas el mismo día | `UNIQUE (user_id, attendance_date)` |
| — | `CHECK` de rangos de enums y de que la salida no sea anterior a la entrada |

Las validaciones de la aplicación siguen existiendo (dan mensajes claros), pero la base de datos es la última barrera: si dos peticiones llegan al mismo tiempo, una gana y la otra recibe 409.

## Enums con código numérico

El JSON y la base de datos usan números (`role: 3`, `status: 2`), igual que la versión original. En Java son enums con nombre:

```java
public enum Role implements CodedEnum {
    USER(1), SUPERVISOR(2), ADMIN(3);
    @JsonValue public int code() { ... }          // JSON → 3
    @JsonCreator public static Role fromCode(int) // 3 → ADMIN
}
```

- `@JsonValue` / `@JsonCreator`: Jackson serializa el código, no el nombre.
- `RoleConverter` (`AttributeConverter` con `autoApply = true`): JPA guarda el código en la columna `INTEGER`. Cada converter vive junto a su enum, en el paquete de su dominio (`entity/user`, `entity/attendance`), y extiende `CodedEnumConverter` de `entity/common`.
- No se usa `@Enumerated(ORDINAL)` porque depende del orden de declaración; reordenar el enum corrompería los datos.

| Enum | Códigos |
|---|---|
| `Role` | 1 USER, 2 SUPERVISOR, 3 ADMIN |
| `Area` | 1 Operaciones, 2 Logística, 3 Recursos Humanos, 4 Finanzas, 5 TI |
| `AttendanceStatus` | 1 COMPLETE, 2 OPEN, 3 LATE, 4 ABSENT |
| `CheckType` | 1 IN, 2 OUT |

## Migraciones con Flyway

| Archivo | Contenido |
|---|---|
| `V1__create_schema.sql` | Tablas, llaves, índices y `CHECK` |
| `V2__seed_demo_users.sql` | Usuarios de demostración (los mismos ids del README original) |

- Flyway aplica las migraciones al arrancar y guarda cuáles corrió en `flyway_schema_history`.
- Hibernate está en `ddl-auto: validate`: **no** crea ni altera tablas, solo verifica que las entidades coincidan con el esquema. Si no coinciden, la aplicación no arranca.
- Una migración ya aplicada **no se edita**. Los cambios van en una nueva (`V3__...sql`). Si cambias una en local, Flyway detecta que su checksum cambió: borra el volumen (`docker compose down -v`) o usa `flyway:repair`.

## Bloqueo optimista

`users` y `work_attendances` tienen columna `version` (`@Version`). Cada `UPDATE` incluye `WHERE version = ?`; si otra transacción ya la cambió, no se actualiza ninguna fila, Hibernate lanza `OptimisticLockingFailureException` y la API responde 409 en lugar de sobrescribir en silencio.
