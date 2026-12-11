# Portafolio Java — Juan Esteban Vasco Giraldo

Backend engineer (fintech) y estudiante de Ingeniería en Sistemas Computacionales en ESCOM-IPN. Este repositorio reúne APIs backend que construí con **Java 21 + Spring Boot 3.5**, con pruebas unitarias y E2E, documentación y CI/CD.

| Proyecto | Qué es | Destacado |
|---|---|---|
| [`work-attendance`](work-attendance/README.md) | API de asistencia laboral por roles: marcajes de entrada y salida, retardos y vista del supervisor | Reglas de tolerancia con zona horaria, concurrencia (10 marcajes simultáneos crean una sola jornada), **Keycloak** opcional |
| [`clean-cash`](clean-cash/README.md) | API de finanzas personales: gastos, ingresos, metas, reportes en PDF e importación de estados de cuenta con IA | JWT + sesiones con **Spring Security**, Argon2, integración con la **API de Claude**, PDF con OpenPDF, correos |

## Tecnologías comunes

- **Java 21**, **Spring Boot 3.5** (Web, Data JPA, Validation, Security)
- **PostgreSQL 16** con migraciones **Flyway** (`ddl-auto: validate`: Hibernate solo valida el esquema)
- Arquitectura por capas: `controller → service → repository`, DTOs separados de las entidades e inyección por constructor
- Errores centralizados con `@RestControllerAdvice`, documentación **OpenAPI / Swagger UI**
- **Docker** (`docker compose`) y Dockerfile multi-etapa

## Pruebas

Cada proyecto separa las pruebas en dos niveles:

| Comando | Qué ejecuta | Requiere |
|---|---|---|
| `./mvnw test` | Pruebas unitarias y de capa (`*Test`): **JUnit 5, Mockito, AssertJ**, `@WebMvcTest`, `@DataJpaTest` con H2 y las mismas migraciones | Solo Java 21 |
| `./mvnw verify` | Además, pruebas **end-to-end** (`*IT`): la aplicación completa por HTTP real con **RestAssured** contra **PostgreSQL real** (**Testcontainers**) | Docker |

| Proyecto | Unitarias y de capa | E2E |
|---|---|---|
| work-attendance | 59 | 48 |
| clean-cash | 67 | 29 |

## CI/CD

Un solo pipeline de **GitHub Actions** ([`.github/workflows/ci-cd.yml`](.github/workflows/ci-cd.yml)) prueba los dos proyectos en orden:

1. `work-attendance`: pruebas unitarias → pruebas E2E con PostgreSQL.
2. `clean-cash`: lo mismo, solo si el primero pasó.
3. Imágenes Docker de los dos proyectos; en `main` y en tags `v*` se publican en GitHub Container Registry.

Los detalles están en `docs/ci-cd.md` de cualquiera de los proyectos.

## Ejecutar un proyecto

```bash
cd clean-cash            # o work-attendance
docker compose up -d     # base de datos
./mvnw spring-boot:run   # Windows: mvnw.cmd spring-boot:run
```

Los detalles (variables de entorno y endpoints) están en el README de cada proyecto, y la carpeta `docs/` de cada uno explica la arquitectura, las reglas de negocio, el modelo de datos, la seguridad, las pruebas y las decisiones de diseño, con diagramas. Ningún proyecto guarda secretos en el repositorio: todo se configura por variables de entorno.
