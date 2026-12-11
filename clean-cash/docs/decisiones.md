# Decisiones de diseño

Formato ADR breve: contexto, decisión y consecuencias.

## 1. De DynamoDB a PostgreSQL

- **Contexto.** El original usaba una tabla de DynamoDB con prefijos en la llave e ítems índice mantenidos a mano para correos y usuarios únicos.
- **Decisión.** PostgreSQL con una tabla por entidad, `UNIQUE`, llaves foráneas y `CHECK`.
- **Consecuencias.** Reportes, filtros y duplicados se resuelven con SQL e índices, y la integridad la garantiza la base de datos. Se pierde la escalabilidad horizontal "infinita" de DynamoDB, que esta aplicación no necesita.

## 2. Flyway + `ddl-auto: validate`

- **Decisión.** El esquema vive en SQL versionado; Hibernate solo valida.
- **Consecuencias.** Esquema revisable y reproducible; la app no arranca si entidades y tablas no coinciden.

## 3. Arquitectura por capas en lugar de CQRS por handlers

- **Contexto.** El original tenía un handler por comando y consulta (`register_bill/handler.py`, `request.py`…), muchos archivos por caso de uso.
- **Decisión.** Un service por agregado (`TransactionService`, `GoalService`…) con métodos por caso de uso.
- **Consecuencias.** Menos archivos y navegación más directa. Las reglas propias de cada entidad siguen dentro de la entidad.

## 4. Contrato HTTP idéntico

- **Decisión.** Mismas rutas (con y sin barra final), JSON snake_case, enums numéricos, `error_code` y mensajes, incluido el campo `succes` con su error tipográfico y el 422 con forma de FastAPI.
- **Consecuencias.** El frontend funciona sin cambios. Algunas rutas no son REST idiomático (`POST /delete/bills/{id}` en lugar de `DELETE`); cambiarlas rompería al cliente.

## 5. JWT + sesión en base de datos

- **Decisión.** Mantener el diseño original: el JWT referencia una sesión revocable.
- **Consecuencias.** Logout y cambio de contraseña invalidan tokens al instante. Cuesta una consulta por petición. Ver [seguridad](seguridad.md).

## 6. Argon2id compatible con Python

- **Decisión.** Mismos parámetros y formato PHC que `argon2-cffi`.
- **Consecuencias.** Al migrar los datos, los usuarios no tienen que restablecer su contraseña. Probado con un hash real generado en Python.

## 7. Dinero con `BigDecimal`

- **Contexto.** El original usaba `float`.
- **Decisión.** `BigDecimal` en Java, `NUMERIC(12,2)` en la base y redondeo `HALF_UP`.
- **Consecuencias.** Totales, porcentajes y la tasa de ahorro son exactos.

## 8. Integraciones detrás de interfaces

- **Decisión.** `MailGateway` y `StatementParser` son interfaces; la URL de Claude es configurable.
- **Consecuencias.** En local los correos solo se registran en el log; en E2E se sustituyen por una bandeja en memoria y un servidor falso, y todo el resto del código corre igual que en producción.

## 9. Forzar *tool use* con Claude y normalizar su salida

- **Decisión.** `tool_choice` obligatorio con un JSON Schema, y `StatementNormalizer` valida cada fila.
- **Consecuencias.** La respuesta siempre es estructurada, y un error del modelo no puede guardar datos inválidos. Ver [estados de cuenta](estados-de-cuenta.md).

## 10. Leer el estado de cuenta fuera de una transacción

- **Decisión.** `read` no es `@Transactional`; solo `importMovements` lo es.
- **Consecuencias.** Una llamada lenta a Claude no deja ocupada una conexión del *pool*.

## 11. Fechas periódicas calculadas desde el inicio

- **Contexto.** El original sumaba un mes a la fecha anterior, así que un cargo del 31 de enero pasaba al 28 de febrero y se quedaba en 28.
- **Decisión.** Cada ocurrencia es `inicio + n periodos`.
- **Consecuencias.** 31 ene → 28 feb → 31 mar. Cubierto por `ReportServiceTest`.

## 12. PDF con OpenPDF y gráficas vectoriales

- **Contexto.** El original usaba ReportLab con gráficas.
- **Decisión.** OpenPDF (libre, LGPL/MPL), dibujando las barras directamente con primitivas vectoriales en lugar de agregar una librería de gráficas.
- **Consecuencias.** Una dependencia menos y gráficas nítidas a cualquier zoom; el diseño de las gráficas se hace a mano.

## 13. UUID v7

- **Decisión.** Ids ordenados por tiempo generados en la aplicación (`UuidV7`).
- **Consecuencias.** Índices de llave primaria compactos en tablas que crecen, y mismo formato que el original. Ver [modelo de datos](modelo-de-datos.md#ids-con-uuid-v7).

## 14. Controllers delgados con documentación en interfaces

- **Contexto.** Los controllers mezclaban rutas, anotaciones de Swagger y métodos casi idénticos para gastos e ingresos (más de 130 líneas).
- **Decisión.** Un controller por responsabilidad agrupado en un paquete por dominio, la documentación OpenAPI en interfaces `*Api` junto a cada controller, un solo método por acción con `{kind}` = `bills|incomes`, y `@CurrentUser`.
- **Consecuencias.** Ningún controller pasa de ~80 líneas y las URLs no cambian. A cambio, la descripción de un endpoint está en otro archivo (la interfaz), por eso cada controller la enlaza en su Javadoc. Ver [arquitectura](arquitectura.md#controllers-delgados).

## 15. Paquetes por dominio en `controller` y `entity`

- **Decisión.** En lugar de agrupar por tipo técnico (`entity/enums`, `entity/converter`), cada dominio tiene su paquete con todo lo suyo: la entidad, sus enums y sus converters. Lo que usan varios dominios va en `entity/common`.
- **Consecuencias.** Para trabajar en un dominio se abre una sola carpeta. La capa (controller, service, repository) sigue siendo el primer nivel, así que la arquitectura por capas no cambia.

## Errores del original corregidos en la migración

| Error | Efecto en el original | Ahora |
|---|---|---|
| `TransactionNotFound` y `PeriodNotValid` se construían con un argumento inexistente (`status_code`) | `TypeError` → 500 | 404 / 400 con su código |
| `TransactionsIsEnded` se llamaba con un argumento que no acepta | 500 al terminar un movimiento ya terminado | 400, código 4 |
| Borrar un abono **regresaba** la excepción en lugar de lanzarla | Respondía 200 aunque no se podía | 400, código 1 |
| El género no se guardaba al registrarse | Siempre quedaba en el valor por defecto | Se guarda |
| Montos en `float` | Errores de redondeo en totales | `BigDecimal` |
| Fechas mensuales con desfase | 31 ene → 28 feb → 28 mar | 31 ene → 28 feb → 31 mar |
