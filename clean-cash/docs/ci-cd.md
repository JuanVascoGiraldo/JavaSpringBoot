# CI/CD

El pipeline está en [`.github/workflows/ci-cd.yml`](../.github/workflows/ci-cd.yml) y corre en **GitHub Actions**.

## Flujo

```mermaid
flowchart LR
    T{Evento} -->|pull request| U
    T -->|push a main| U
    T -->|tag v*| U
    U["Unit tests<br/>mvnw test"] --> E["E2E tests<br/>mvnw verify<br/>PostgreSQL con Testcontainers"]
    E --> D{"¿Pull request?"}
    D -->|sí| B["Construir imagen<br/>(sin publicar)"]
    D -->|no| P["Construir y publicar en<br/>ghcr.io"]
```

| Job | Qué hace | Cuándo falla |
|---|---|---|
| **Unit tests** | `./mvnw test`: las 67 pruebas unitarias y de capa | Una regla de negocio se rompió |
| **E2E tests** | `./mvnw verify -DskipUnitTests=true`: las 29 pruebas E2E contra un PostgreSQL 16 real (los runners de GitHub tienen Docker, así que Testcontainers funciona sin configurar nada) | Falla el contrato HTTP, el SQL, la seguridad o la concurrencia |
| **Docker image** | Construye la imagen con el `Dockerfile`. En un PR solo la construye para comprobar que el `Dockerfile` funciona; en `main` y en tags la publica | El `Dockerfile` o el empaquetado se rompieron |

Cada job depende del anterior: si fallan las unitarias no se gastan minutos en las E2E, y nunca se publica una imagen sin pruebas en verde.

## Imágenes publicadas (CD)

Las imágenes van a **GitHub Container Registry** con el nombre del repositorio (`ghcr.io/<usuario>/<repo>`):

| Evento | Tags de la imagen |
|---|---|
| Push a `main` | `latest` y `sha-abc1234` |
| Tag `v1.2.3` | `1.2.3`, `1.2` y `sha-abc1234` |

Para publicar una versión:

```bash
git tag v1.0.0
git push origin v1.0.0
```

Para usar la imagen:

```bash
docker pull ghcr.io/<usuario>/<repo>:latest
```

No hace falta configurar secretos: el job usa el `GITHUB_TOKEN` que GitHub crea en cada ejecución, con permiso `packages: write` solo en ese job. La primera imagen se publica como **privada**; se puede hacer pública en *Packages → Package settings → Change visibility*.

## Reportes de pruebas

- Cada job publica un reporte con [`action-junit-report`](https://github.com/mikepenz/action-junit-report): aparece como *check* en el PR y como resumen en la ejecución, con las pruebas fallidas y su mensaje.
- Si un job falla, los XML de Surefire/Failsafe se guardan 7 días como *artifact* para descargarlos.

## Detalles

- **Caché de Maven** (`setup-java` con `cache: maven`): las dependencias no se descargan en cada ejecución.
- **Caché de Docker** (`type=gha`): las capas que no cambian (dependencias) no se reconstruyen.
- **Cancelación**: un push nuevo a la misma rama o PR cancela la ejecución anterior (`concurrency`).
- **Permisos mínimos**: el workflow solo puede leer el repositorio; los permisos extra (`checks: write`, `packages: write`) se dan por job.
- **`-DskipUnitTests=true`**: propiedad del `pom.xml` que salta solo Surefire (`*Test`), para que el job E2E no repita las unitarias. `-DskipTests` saltaría también las E2E.
- **`sh ./mvnw`**: funciona aunque el archivo pierda el permiso de ejecución al hacer commit desde Windows.
- **El `Dockerfile` compila con `-DskipTests`**: las pruebas ya corrieron en los jobs anteriores; repetirlas dentro de la imagen solo alargaría el build.

## Dependabot

[`.github/dependabot.yml`](../.github/dependabot.yml) abre cada semana PRs para actualizar dependencias de Maven (agrupando Spring Boot y las librerías de pruebas), las actions del workflow y la imagen base de Docker. Cada PR pasa por el mismo pipeline, así que una actualización que rompa algo se ve antes de mezclarla.

## Siguiente paso: desplegar

El pipeline deja una imagen lista. Para desplegarla automáticamente falta elegir dónde (Render, Fly.io, Railway, AWS ECS…) y agregar un job después de `docker` que la despliegue con los secretos de ese servicio (base de datos, `JWT_SECRET`, etc.).
