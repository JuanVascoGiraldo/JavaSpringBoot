# Decisiones de diseño

Formato ADR breve: contexto, decisión y consecuencias.

## 1. PostgreSQL relacional

- **Contexto.** Los reportes, los filtros y la detección de duplicados cruzan movimientos, metas y abonos de un usuario, y correos y usuarios no se pueden repetir.
- **Decisión.** PostgreSQL con una tabla por entidad, `UNIQUE`, llaves foráneas y `CHECK`.
- **Consecuencias.** Reportes, filtros y duplicados se resuelven con SQL e índices, y la integridad la garantiza la base de datos. A cambio, cada cambio de esquema necesita una migración de Flyway.

## 2. Flyway + `ddl-auto: validate`

- **Decisión.** El esquema vive en SQL versionado; Hibernate solo valida.
- **Consecuencias.** Esquema revisable y reproducible; la app no arranca si entidades y tablas no coinciden.

## 3. Arquitectura por capas en lugar de CQRS

- **Contexto.** CQRS con un handler por comando y consulta separa muy bien cada caso de uso, pero genera muchos archivos por caso.
- **Decisión.** Un service por agregado (`TransactionService`, `GoalService`…) con métodos por caso de uso.
- **Consecuencias.** Menos archivos y navegación más directa. Las reglas propias de cada entidad siguen dentro de la entidad.

## 4. Contrato HTTP estable

- **Decisión.** Rutas con y sin barra final, JSON snake_case, enums numéricos, `error_code` y mensajes fijos, y errores de validación 422 con `{"detail": [{"loc", "msg", "type"}]}`.
- **Consecuencias.** El frontend no depende de detalles de Java. Algunas rutas no son REST idiomático (`POST /delete/bills/{id}` en lugar de `DELETE`) y la respuesta de cambio de contraseña usa el campo `succes`, porque es lo que el cliente espera.

## 5. JWT + sesión en base de datos

- **Decisión.** El JWT referencia una sesión revocable guardada en la base de datos.
- **Consecuencias.** Logout y cambio de contraseña invalidan tokens al instante. Cuesta una consulta por petición. Ver [seguridad](seguridad.md).

## 6. Argon2id con formato estándar

- **Decisión.** Argon2id con 64 MB, 3 iteraciones y 4 hilos, guardado en formato PHC (`$argon2id$v=19$...`).
- **Consecuencias.** Hashes lentos de calcular a propósito (fuerza bruta cara) y portables: cualquier librería de Argon2 con esos parámetros los verifica. `PasswordHasherTest` lo comprueba con un hash creado por otra librería.

## 7. Dinero con `BigDecimal`

- **Decisión.** `BigDecimal` en Java, `NUMERIC(12,2)` en la base y redondeo `HALF_UP`; nunca `float` ni `double`.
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

- **Contexto.** Si cada ocurrencia se calcula sumando un mes a la anterior, un cargo del 31 de enero pasa al 28 de febrero y se queda en 28 para siempre.
- **Decisión.** Cada ocurrencia es `inicio + n periodos`.
- **Consecuencias.** 31 ene → 28 feb → 31 mar. Cubierto por `ReportServiceTest`.

## 12. PDF con OpenPDF y gráficas vectoriales

- **Decisión.** OpenPDF (libre, LGPL/MPL), dibujando las barras directamente con primitivas vectoriales en lugar de agregar una librería de gráficas.
- **Consecuencias.** Una dependencia menos y gráficas nítidas a cualquier zoom; el diseño de las gráficas se hace a mano.

## 13. UUID v7

- **Decisión.** Ids ordenados por tiempo generados en la aplicación (`UuidV7`).
- **Consecuencias.** Índices de llave primaria compactos en tablas que crecen, e ids que se ordenan por fecha de creación. Ver [modelo de datos](modelo-de-datos.md#ids-con-uuid-v7).

## 14. Controllers delgados con documentación en interfaces

- **Contexto.** Un controller que mezcla rutas, anotaciones de Swagger y métodos casi idénticos para gastos e ingresos crece rápido y es difícil de leer.
- **Decisión.** Un controller por responsabilidad agrupado en un paquete por dominio, la documentación OpenAPI en interfaces `*Api` junto a cada controller, un solo método por acción con `{kind}` = `bills|incomes`, y `@CurrentUser`.
- **Consecuencias.** Ningún controller pasa de ~80 líneas y las URLs no cambian. A cambio, la descripción de un endpoint está en otro archivo (la interfaz), por eso cada controller la enlaza en su Javadoc. Ver [arquitectura](arquitectura.md#controllers-delgados).

## 15. Paquetes por dominio en `controller` y `entity`

- **Decisión.** En lugar de agrupar por tipo técnico (`entity/enums`, `entity/converter`), cada dominio tiene su paquete con todo lo suyo: la entidad, sus enums y sus converters. Lo que usan varios dominios va en `entity/common`.
- **Consecuencias.** Para trabajar en un dominio se abre una sola carpeta. La capa (controller, service, repository) sigue siendo el primer nivel, así que la arquitectura por capas no cambia.
