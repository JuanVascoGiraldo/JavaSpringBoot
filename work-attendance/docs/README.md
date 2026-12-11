# Documentación de WorkAttendance API

El [README del proyecto](../README.md) explica qué es y cómo ejecutarlo. Estos documentos explican **cómo está construido y por qué**:

| Documento | Para qué leerlo |
|---|---|
| [Arquitectura](arquitectura.md) | Capas, paquetes, recorrido de una petición, inyección de dependencias, transacciones y manejo de errores |
| [Reglas de negocio](reglas-de-negocio.md) | Jornadas, tolerancias, estados, horas trabajadas, zona horaria y el header `TIMESTAMP` |
| [Modelo de datos](modelo-de-datos.md) | Tablas, relaciones, migraciones Flyway, enums con código numérico y cómo se evita duplicar jornadas |
| [Seguridad](seguridad.md) | Modo abierto vs. Keycloak, roles y permisos por endpoint |
| [Pruebas](pruebas.md) | Estrategia de pruebas, qué cubre cada clase y cómo ejecutarlas |
| [CI/CD](ci-cd.md) | Pipeline de GitHub Actions: pruebas, construcción y publicación de la imagen Docker, Dependabot |
| [Decisiones de diseño](decisiones.md) | Registro de decisiones (ADR): qué se eligió, qué alternativas había y por qué |

Glosario rápido:

- **Jornada** (`WorkAttendance`): el registro de asistencia de un empleado en un día. Tiene una entrada y, opcionalmente, una salida.
- **Marcaje** (*check*): una entrada (`1`) o una salida (`2`).
- **Supervisor**: usuario con rol 2 o 3 que tiene empleados asignados.
