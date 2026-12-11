# Reglas de negocio

## Movimientos (gastos e ingresos)

### Subtipos

| Subtipo | Cómo se crea | Ejemplo |
|---|---|---|
| `unique` | `is_unique: true` y sin `period` | Una compra en el súper |
| `periodic` | Con `period` y sin `end_date` | La renta mensual |
| `estimated` | Con `period` y con `end_date` | Un curso de 6 meses |

Si llega `period`, el movimiento es periódico aunque `is_unique` sea `true`. Un movimiento único ignora `end_date`.

Periodos: `0` diario, `1` semanal, `2` mensual, `3` quincenal.

### Validaciones y errores

| Regla | Respuesta |
|---|---|
| `title` de 3 a 50 caracteres, `description` de 3 a 200 (si viene), `amount` entre 0 y 1,000,000 | 422 |
| No único y sin periodo | 400, `error_code` 2 |
| `end_date` anterior a `start_date` (al registrar) | 400, código 3 |
| Monto ≤ 0 | 400, código 5 |
| Concepto que no existe para ese tipo, o 99 (reservado para metas) | 400, código 2 |
| `end_date` anterior a `start_date` (al modificar) | 400, código 4 |
| Movimiento de otro usuario, borrado, o gasto pedido por una ruta de ingresos | 404, código 1 |

### Modificar y terminar

| | ¿Se puede modificar? | ¿Se puede terminar? |
|---|---|---|
| Único | No | No |
| Periódico sin terminar | Sí | Sí, si empezó antes de hoy |
| Estimado antes de su fecha de fin | Sí | Sí, si empezó antes de hoy |
| Periódico ya terminado | No | No: 400, código 4 |

La respuesta de la lista trae `can_be_updated` y `can_be_finished` ya calculados, para que el frontend muestre u oculte los botones. **Terminar** pone `end_date` = hoy. **Borrar** es lógico: se llena `deleted_at` y el movimiento deja de aparecer.

### Conceptos

| Código | Gasto | Ingreso |
|---|---|---|
| 0 | Comida | Salario |
| 1 | Transporte | Bonos |
| 2 | Servicios básicos | Venta de productos |
| 3 | Internet y telefonía | Servicios profesionales |
| 4 | Entretenimiento | Intereses |
| 5 | Educación | Premios |
| 6 | Salud | Apoyo familiar |
| 7 | Ropa y calzado | Otros |
| 8 | Deudas y préstamos | — |
| 9 | Mascotas | — |
| 10 | Impuestos y comisiones | — |
| 11 | Otros | — |
| 99 | Abono a meta (solo en reportes) | Meta alcanzada (solo en reportes) |

## Metas de ahorro

| Tipo | Cómo se crea | Monto objetivo |
|---|---|---|
| Monto específico (`type` 2) | Solo `amount` | `amount` |
| Periódica (`type` 1) | `amount` por pago + `period` + `amount_period` (número de pagos) | `amount × amount_period` |

Reglas:

- `period` y `amount_period` van juntos, y una meta no puede ser diaria → 400, código 2.
- Estado (`status`): `0` no iniciada (empieza después de hoy), `1` en curso, `2` completada.
- Solo se abona a metas **en curso** → si no, 400, código 1. Lo mismo para borrar un abono.
- Cuando lo abonado alcanza el objetivo, la meta se marca como completada y se cierra con la fecha de hoy.
- La respuesta incluye progreso calculado: `amount_paid`, `amount_remaining`, `percentage_completed` (2 decimales), `number_of_payments_completed`.
- Los abonos borrados no cuentan (borrado lógico).

## Reportes

`GET /api/reports` devuelve todos los gastos e ingresos como movimientos **fechados**, listos para graficar:

| Origen | Cómo aparece |
|---|---|
| Movimiento único | Una vez, en su fecha |
| Movimiento periódico o estimado | Una vez por cada ocurrencia desde su inicio hasta hoy (o su fecha de fin), con título `Gasto periodico: "Renta"` |
| Abono a una meta que ya empezó | Gasto con concepto 99: `Abono a la meta "Laptop"` |
| Meta completada con algo abonado | Ingreso con concepto 99: `Meta "Laptop" alcanzada` |

Las fechas periódicas se calculan desde la fecha de inicio (`inicio + n meses`), así que no se desfasan: un cargo del 31 de enero cae el 28 de febrero y vuelve al 31 de marzo.

`POST /api/reports` con `type_report` (`0` ambos, `1` gastos, `2` ingresos) y fechas opcionales (inclusivas) genera el PDF y lo envía al correo principal:

- **Página 1**: indicadores (ingresos, gastos, balance y tasa de ahorro), gráfica de barras por mes (últimos 12) y lo más destacado.
- **Páginas siguientes**: por cada sección, barras por categoría y la tabla de movimientos con su total.
- Asunto: `Tu reporte de gastos e ingresos · 1 ene 2026 – 31 ene 2026`. Adjunto: `CleanCash_reporte_<fecha>.pdf`.
- La tasa de ahorro es `(ingresos − gastos) / ingresos`, con un decimal.

## Usuarios

- `name` y `last_name`: solo letras (con acentos y ñ) y espacios → si no, 400, código 0.
- `username`: letras y números, 3 a 32 caracteres, único → 400, código 0 o 5.
- Contraseña: mínimo 8 caracteres con minúscula, mayúscula y número → 400, código 1. Confirmación distinta → código 2.
- El correo es único y se guarda en minúsculas → 400, código 4.

Los flujos de sesión, verificación y contraseña están en [seguridad](seguridad.md).
