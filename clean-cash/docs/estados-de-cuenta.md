# Importación de estados de cuenta con IA

El usuario sube el PDF de su banco, la API usa **Claude** para extraer los movimientos, el usuario los revisa y elige cuáles importar.

## Flujo completo

```mermaid
sequenceDiagram
    autonumber
    participant F as Frontend
    participant S as StatementImportService
    participant P as AnthropicStatementParser
    participant C as Claude Messages API
    participant DB as PostgreSQL

    F->>S: POST /transactions/statement {file: base64}
    S->>S: decodificar, validar (%PDF, ≤ 3 MB)
    S->>S: group_id = SHA-256(pdf)
    S->>DB: movimientos ya importados con ese group_id
    S->>P: parse(pdf)
    P->>C: PDF como "document" + tool "registrar_movimientos" (obligatoria)
    C-->>P: tool_use con JSON de movimientos y resumen
    P->>P: StatementNormalizer: limpiar y validar
    P-->>S: movimientos + resumen
    S->>S: marcar already_imported con DuplicateFilter
    S-->>F: {group_id, movements, summary, already_imported}
    Note over F: el usuario revisa, edita y desmarca
    F->>S: POST /transactions/import {group_id, movements}
    S->>DB: saltar duplicados, INSERT de los nuevos (unique, con group_id)
    S-->>F: {imported, skipped}
```

## Cómo se le pide a Claude

- El PDF va como bloque `document` (base64) en la Messages API. Claude lee el PDF directamente, incluidas tablas; no hace falta extraer el texto antes.
- Se define una herramienta `registrar_movimientos` con un **JSON Schema** (movimientos con fecha, título, descripción, monto, tipo, concepto y si es transferencia propia; y un resumen con banco, periodo y totales impresos por el banco).
- `tool_choice` obliga a usar esa herramienta. Así la respuesta siempre es JSON estructurado, en lugar de texto que habría que interpretar.
- El *system prompt* (`resources/prompts/statement-parser-system.txt`) explica las reglas y lleva el catálogo de conceptos, que se inserta desde el código para que siempre coincida con los enums.
- El modelo y la URL base son configurables (`ANTHROPIC_MODEL`, `app.anthropic.base-url`); el timeout es de 240 s.
- El PDF no se guarda en ningún lado: solo vive durante la petición.

## No confiar en la respuesta del modelo

`StatementNormalizer` trata la salida de Claude como **entrada no confiable**:

| Problema posible | Qué se hace |
|---|---|
| Fecha inválida o monto no numérico | Se descarta la fila |
| Monto negativo | Se usa el valor absoluto (el tipo ya dice si es gasto o ingreso) |
| Monto 0 o mayor a 1,000,000 | Se descarta |
| Concepto desconocido o 99 | Se usa "Otros" |
| Título o descripción vacíos, con espacios de más o muy largos | Se normalizan y se recortan a 50/200 caracteres |
| Resumen incompleto | Los campos que falten quedan en `null` |

Luego se calculan los totales detectados y se comparan con los que imprime el banco (`totals_match`, tolerancia de $1). Si no coinciden, el frontend puede avisar que quizá faltó algún movimiento.

## Duplicados

El problema: el usuario sube el mismo estado de cuenta dos veces, o importa una parte y luego el resto.

- **Identidad del archivo**: `group_id` = SHA-256 del PDF. El mismo archivo siempre da el mismo grupo.
- **Identidad de un movimiento** (`MovementKey`): fecha + monto (2 decimales) + tipo + descripción original del banco normalizada (minúsculas, espacios colapsados). No usa el título ni el concepto, porque el usuario los puede editar antes de importar.
- **Conteo, no conjunto** (`DuplicateFilter`): si el estado de cuenta tiene dos cafés iguales el mismo día y solo se importó uno, el segundo sigue siendo nuevo.
- Al **leer**, cada movimiento trae `already_imported`. Al **importar**, los repetidos se saltan y se cuentan en `skipped`.

## Errores

| Situación | Respuesta |
|---|---|
| No es base64 o no empieza con `%PDF` | 400, código 20 |
| Más de 3 MB | 413, código 21 |
| Claude rechaza el documento (protegido con contraseña, dañado) | 400, código 20 |
| Sin API key, sin saldo, modelo inválido, Claude caído o timeout | 503, código 22 |
| Más de 300 movimientos al importar | 400, código 23 |
| Concepto inválido para el tipo, o `group_id` que no es SHA-256 | 422 |

Para distinguir un 400 de Claude causado por el PDF de uno causado por la cuenta (saldo, modelo), se revisa el mensaje de error; lo primero es culpa del archivo (400 al usuario), lo segundo es un problema de configuración (503).

## Por qué la lectura no es transaccional

La llamada a Claude puede tardar minutos. Si el método fuera `@Transactional`, tendría una conexión del *pool* ocupada todo ese tiempo, y unas pocas lecturas simultáneas dejarían a la API sin conexiones. Por eso `read` solo hace una consulta corta antes de llamar a Claude, y la escritura ocurre en `importMovements`, que sí es transaccional.
