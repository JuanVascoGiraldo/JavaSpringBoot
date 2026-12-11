# Modelo de datos

## Diagrama

```mermaid
erDiagram
    users ||--o{ user_emails : "tiene"
    users ||--o{ sessions : "inicia"
    users ||--o{ verifications : "recibe"
    users ||--o{ recoveries : "solicita"
    users ||--o{ transactions : "registra"
    users ||--o{ goals : "define"
    goals ||--o{ goal_payments : "recibe"

    users {
        UUID id PK
        VARCHAR username UK
        VARCHAR password "hash Argon2id"
        DATE birth_date
        INTEGER genre
        BIGINT version
    }
    user_emails {
        UUID id PK
        UUID user_id FK
        VARCHAR value UK "en minúsculas"
        BOOLEAN is_verified
        BOOLEAN is_primary
    }
    sessions {
        UUID id PK
        UUID user_id FK
        VARCHAR token "32 caracteres"
        TIMESTAMPTZ expiration_date "1 hora"
    }
    verifications {
        UUID id PK
        UUID user_id FK
        VARCHAR value_id "correo"
        VARCHAR code "6 dígitos"
        INTEGER attempts "máximo 3"
        TIMESTAMPTZ expiration_date "15 min"
    }
    recoveries {
        UUID id PK
        UUID user_id FK
        VARCHAR token
        TIMESTAMPTZ expiration_date "15 min"
    }
    transactions {
        UUID id PK
        UUID user_id FK
        INTEGER type "0 gasto, 1 ingreso"
        VARCHAR subtype "unique, periodic, estimated"
        NUMERIC amount "12,2"
        INTEGER financial_period
        DATE start_date
        DATE end_date
        INTEGER bill_concept
        INTEGER income_concept
        VARCHAR group_id "SHA-256 del estado de cuenta"
        TIMESTAMPTZ deleted_at
        BIGINT version
    }
    goals {
        UUID id PK
        UUID user_id FK
        NUMERIC amount
        INTEGER amount_period
        INTEGER financial_period
        DATE start_date
        DATE end_date
        TIMESTAMPTZ deleted_at
        BIGINT version
    }
    goal_payments {
        UUID id PK
        UUID goal_id FK
        NUMERIC amount
        DATE payment_date
        TIMESTAMPTZ deleted_at
    }
```

Todas las tablas tienen además `created_at` y `updated_at`.

## De DynamoDB a PostgreSQL

La versión original usaba **una sola tabla de DynamoDB**: todo lo de un usuario vivía bajo `PK = USER#<id>` con prefijos en la llave de ordenamiento (`EMAIL#`, `SESSION#`, `TRANSACTION#`, `GOAL#`, `PAYMENT#`…), más ítems "índice" para buscar por correo, usuario o token de recuperación.

| En DynamoDB | En PostgreSQL |
|---|---|
| Prefijo de la llave de ordenamiento | Una tabla por tipo de ítem |
| Ítem índice `EMAIL#correo` | `UNIQUE (value)` en `user_emails` |
| Ítem índice `USERNAME#usuario` | `UNIQUE (username)` |
| Abonos dentro de la meta | Tabla `goal_payments` con llave foránea |
| Validar en código que el concepto corresponda al tipo | `CHECK` de la base de datos |
| — | `ON DELETE CASCADE`: borrar un usuario borra todo lo suyo |

## Decisiones del esquema

**Correos en su propia tabla.** Igual que en el original, un usuario puede tener varios correos, uno principal (`is_primary`) y cada uno con su estado de verificación.

**Conceptos en dos columnas.** `bill_concept` y `income_concept` en lugar de una sola, con un `CHECK` que exige la que corresponde al `type`. Así cada columna tiene un solo significado.

**Dinero con `NUMERIC(12,2)` y `BigDecimal`.** Nunca `float`/`double`: `0.1 + 0.2` debe dar `0.30` exacto en totales y porcentajes. Los redondeos usan `HALF_UP`. Hay `CHECK` de montos positivos.

**Borrado lógico.** Movimientos, metas y abonos se "borran" llenando `deleted_at`. Las consultas del repository filtran `DeletedAtIsNull`. Se conserva el historial y un borrado accidental se puede revertir en la base de datos.

**Bloqueo optimista.** `users`, `transactions` y `goals` tienen `version` (`@Version`). Si dos peticiones modifican la misma fila a la vez, la segunda recibe 409 en lugar de sobrescribir la primera.

**Índices pensados para las consultas reales:**

| Índice | Consulta que acelera |
|---|---|
| `(user_id, type)` en `transactions` | Listar los gastos o los ingresos de un usuario |
| `(user_id, group_id)` en `transactions` | Buscar lo ya importado de un estado de cuenta |
| `user_id` en las demás tablas | Sesiones, verificaciones, metas de un usuario |
| `goal_id` en `goal_payments` | Cargar los abonos de una meta |

## Ids con UUID v7

Los ids se generan en la aplicación con `UuidV7.generate(Instant)`:

- **Ordenados por tiempo.** Los primeros 48 bits son el milisegundo de creación, así que cada id nuevo va al final del índice B-tree de la llave primaria (como un autoincremental), en lugar de caer en una página al azar como un UUID v4. Esto reduce la fragmentación en tablas que crecen mucho, como `transactions`.
- **Iguales al original**, que también generaba UUID v7.
- **Disponibles antes de guardar**, útiles para logs y pruebas sin base de datos.
- Java no trae generador de v7 (`UUID` solo genera v3 y v4), por eso existe la clase.

## Enums con código

Igual que en `work-attendance`: el JSON y la base de datos usan el número (`"type": 0`), Java usa el nombre (`TransactionType.BILL`). `@JsonValue`/`@JsonCreator` hacen la conversión en JSON y un `AttributeConverter` con `autoApply` en JPA. Cada enum y su converter viven en el paquete de su dominio (`entity/transaction`, `entity/user`…); lo compartido (`CodedEnum`, `FinancialPeriod`) está en `entity/common`. `TransactionSubtype` es la excepción: se guarda como texto (`'unique'`) porque así lo usa el contrato.

## Migraciones

`V1__create_schema.sql` crea todo el esquema. Hibernate está en `ddl-auto: validate`. Una migración aplicada no se edita: los cambios van en `V2__...sql`.
