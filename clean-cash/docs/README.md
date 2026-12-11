# Documentación de CleanCash API

El [README del proyecto](../README.md) explica qué es, cómo ejecutarlo y la lista de endpoints. Estos documentos explican **cómo está construido y por qué**:

| Documento | Para qué leerlo |
|---|---|
| [Arquitectura](arquitectura.md) | Capas, paquetes, recorrido de una petición, integraciones externas, transacciones y errores |
| [Reglas de negocio](reglas-de-negocio.md) | Movimientos únicos/periódicos/estimados, metas, reportes y sus códigos de error |
| [Modelo de datos](modelo-de-datos.md) | Tablas, relaciones, de DynamoDB a PostgreSQL, borrado lógico, dinero y UUID v7 |
| [Seguridad](seguridad.md) | Sesiones con JWT, Argon2, verificación de correo, recuperación de contraseña |
| [Importación de estados de cuenta](estados-de-cuenta.md) | Cómo se usa Claude para leer un PDF bancario y cómo se evitan duplicados |
| [Pruebas](pruebas.md) | Estrategia, dobles de prueba (correo y Claude), qué cubre cada clase |
| [CI/CD](ci-cd.md) | Pipeline de GitHub Actions: pruebas, construcción y publicación de la imagen Docker, Dependabot |
| [Decisiones de diseño](decisiones.md) | Registro de decisiones (ADR) y errores del original que se corrigieron |

Glosario rápido:

- **Movimiento** (`Transaction`): un gasto (`type` 0) o un ingreso (`type` 1).
- **Concepto**: la categoría del movimiento (comida, transporte, salario…), con código numérico.
- **Meta** (`Goal`): un objetivo de ahorro al que se le hacen **abonos** (`GoalPayment`).
- **Grupo** (`group_id`): el SHA-256 de un estado de cuenta; identifica los movimientos importados de ese archivo.
