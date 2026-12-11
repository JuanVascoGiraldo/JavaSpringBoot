# Reglas de negocio

Todas las reglas de horario viven en `AttendancePolicy` y en la entidad `WorkAttendance`, así que se prueban sin base de datos (`AttendancePolicyTest`, `WorkAttendanceTest`).

## Horario y tolerancias

Valores de la prueba técnica, configurables en `application.yml`:

| Concepto | Valor |
|---|---|
| Entrada oficial | 09:00 |
| Salida oficial | 17:00 |
| Tolerancia de retardo | 15 minutos |
| Falta | más de 60 minutos después de la entrada |
| Zona horaria | `America/Mexico_City` |

## Estados de la jornada

| Código | Estado | Cuándo |
|---|---|---|
| 1 | `COMPLETE` | Entró a tiempo y ya registró su salida |
| 2 | `OPEN` | Entró a tiempo (hasta las 09:15) y no ha salido |
| 3 | `LATE` | Entró entre 09:15 y 10:00. Sigue en `LATE` aunque registre salida |
| 4 | `ABSENT` | Entró después de las 10:00, o no tiene jornada ese día |

```mermaid
stateDiagram-v2
    [*] --> OPEN: entrada ≤ 09:15
    [*] --> LATE: 09:15 < entrada ≤ 10:00
    [*] --> ABSENT: entrada > 10:00
    OPEN --> COMPLETE: salida
    LATE --> LATE: salida (conserva el retardo)
    ABSENT --> ABSENT: salida
```

Los límites son inclusivos: entrar exactamente a las 09:15:00 es puntual y a las 10:00:00 es retardo.

## Marcajes

`POST /api/users/{id}/check` con `type` 1 (entrada) o 2 (salida):

| Situación | Resultado |
|---|---|
| Primera entrada del día | Crea la jornada con su estado → `success: true` |
| Salida sin entrada ese día | 400 `check_out_without_check_in` |
| Salida con hora anterior a la entrada | 400 `check_out_before_check_in` |
| Entrada repetida con la jornada abierta | No cambia nada → `success: true` |
| Salida con la jornada abierta | Cierra la jornada |
| Cualquier marcaje con la jornada ya cerrada | No cambia nada → `success: false` (marcaje duplicado) |
| Usuario inexistente | 404 `user_not_found` |

## Horas trabajadas

`WorkAttendance.workedTime(now, policy)` y se devuelve como `HH:MM:SS`:

| Caso | Cálculo |
|---|---|
| Falta (`ABSENT`) o sin jornada | `00:00:00` |
| Con entrada y salida | salida − entrada |
| Solo entrada y la jornada es hoy | ahora − entrada (va creciendo) |
| Solo entrada y la jornada ya pasó | 17:00 de ese día − entrada (se asume la salida oficial) |

## Zona horaria

- En la base de datos todo se guarda en **UTC** (`TIMESTAMP WITH TIME ZONE` y `hibernate.jdbc.time_zone: UTC`).
- Solo se convierte a la hora de CDMX para decidir **a qué día pertenece** un marcaje y **si fue puntual**.
- Ejemplo: `2026-04-11T03:30:00Z` es el 10 de abril a las 21:30 en CDMX, así que pertenece a la jornada del **10 de abril**.

## El header `TIMESTAMP`

Igual que en la versión original, el cliente puede enviar la hora del evento en el header `TIMESTAMP`. Así el frontend (o una prueba) puede simular cualquier hora.

- Se acepta con zona (`2026-04-10T15:05:00Z`, `...+00:00`) o sin ella (se asume UTC).
- Si no se envía, se usa la hora del servidor (`Clock`).
- Si el formato es inválido: 400 `invalid_timestamp`.

La lectura la hace `RequestTimestampResolver`, un `HandlerMethodArgumentResolver`: el controller solo declara `@RequestTimestamp Instant timestamp` y recibe el valor ya validado.

## Usuarios

- Correo y número de empleado son únicos. El correo se guarda en minúsculas y sin espacios.
- Cada usuario pertenece al menos a un área; las áreas repetidas se eliminan.
- El supervisor asignado debe existir y tener rol `SUPERVISOR` (2) o `ADMIN` (3). Si no: 400 `supervisor_not_found`.
- La actualización es **parcial**: solo cambian los campos que vienen en el body.
- El login de la prueba técnica es correo + número de empleado. No es autenticación real; para eso está el modo Keycloak ([seguridad](seguridad.md)).

## Vista del supervisor

`GET /api/users/by-supervisor/{id}?date=2026-04-10` devuelve a cada miembro del equipo con su estado y horas de ese día. Se resuelve con **dos consultas** (el equipo y las jornadas de todos con `user_id IN (...)`), no una por empleado. Quien no tiene jornada ese día aparece como falta.
