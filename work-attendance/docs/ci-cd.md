# CI/CD

El pipeline está en la raíz del repositorio, en [`.github/workflows/ci-cd.yml`](../../.github/workflows/ci-cd.yml), y corre en **GitHub Actions** para los dos proyectos del portafolio.

## Flujo

Primero se prueba `work-attendance`; `clean-cash` solo empieza si el primero pasó. Las imágenes Docker se construyen al final, cuando los dos proyectos están en verde.

```mermaid
flowchart LR
    T{Evento<br/>PR · push a main · tag v*} --> WU
    subgraph WA["1 · work-attendance"]
        WU["Unit tests"] --> WE["E2E tests<br/>PostgreSQL"]
    end
    subgraph CC["2 · clean-cash"]
        CU["Unit tests"] --> CE["E2E tests<br/>PostgreSQL"]
    end
    WE --> CU
    CE --> D1["Imagen work-attendance"]
    CE --> D2["Imagen clean-cash"]
```

| Paso | Qué hace | Si falla |
|---|---|---|
| **work-attendance · Unit tests** | `mvn test` en `work-attendance/` | Se detiene todo |
| **work-attendance · E2E tests** | `mvn verify -DskipUnitTests=true` contra un PostgreSQL 16 real con Testcontainers (los runners de GitHub traen Docker) | Se detiene todo |
| **clean-cash · Unit tests** | Lo mismo en `clean-cash/` | No se construyen imágenes |
| **clean-cash · E2E tests** | Lo mismo en `clean-cash/` | No se construyen imágenes |
| **Docker image** (una por proyecto, en paralelo) | En un PR solo construye la imagen; en `main` y en tags la publica | — |

Los pasos de prueba están una sola vez en [`project-tests.yml`](../../.github/workflows/project-tests.yml), un *reusable workflow* que recibe la carpeta del proyecto. `ci-cd.yml` lo llama dos veces, y `needs` hace que la segunda llamada espere a la primera.

## Imágenes publicadas (CD)

Van a **GitHub Container Registry**, una por proyecto:

| Evento | Imágenes |
|---|---|
| Push a `main` | `ghcr.io/<usuario>/<repo>/work-attendance:latest` y `.../clean-cash:latest` (más `sha-abc1234`) |
| Tag `v1.2.3` | Las dos con `1.2.3` y `1.2` |

```bash
git tag v1.0.0
git push origin v1.0.0
```

No hace falta configurar secretos: se usa el `GITHUB_TOKEN` de cada ejecución, con permiso `packages: write` solo en el job de Docker. Las imágenes nuevas se publican como **privadas**; se pueden hacer públicas en *Packages → Package settings*.

## Reportes de pruebas

- Cada job publica un reporte con [`action-junit-report`](https://github.com/mikepenz/action-junit-report), con nombre por proyecto (por ejemplo, *clean-cash · E2E tests*): aparece como *check* en el PR y como resumen de la ejecución.
- Si un job falla, los XML de Surefire/Failsafe se guardan 7 días como *artifact*.

## Detalles

- **Caché de Maven** por proyecto (`cache-dependency-path` apunta al `pom.xml` de cada uno) y **caché de Docker** separada por proyecto.
- **Cancelación**: un push nuevo a la misma rama o PR cancela la ejecución anterior.
- **Permisos mínimos**: solo lectura del repositorio; `checks: write` y `packages: write` se dan por job.
- **`-DskipUnitTests=true`**: propiedad del `pom.xml` que salta solo Surefire (`*Test`), para no repetir las unitarias en el job E2E.
- **`mvn` en lugar de `./mvnw` en el pipeline**: los runners de GitHub ya traen Maven 3.9. El wrapper descargaría la distribución de Maven desde Maven Central en cada job, y esas descargas se rechazan con frecuencia por límite de peticiones. En tu máquina sigue usándose `./mvnw`.
- **El jar se compila fuera de Docker.** El job de Docker compila con `mvn package` usando la caché de Maven y construye la imagen con `--target prebuilt`, que solo copia el jar. Así no se descargan otra vez todas las dependencias dentro de Docker en cada imagen, lo que provocaba errores 429 (*Too Many Requests*) de Maven Central. Con `docker build .` (sin `--target`) el `Dockerfile` sigue compilando todo por sí mismo, para uso local.

## Dependabot

[`.github/dependabot.yml`](../../.github/dependabot.yml) abre cada semana PRs para actualizar las dependencias de Maven y la imagen base de Docker de los dos proyectos, y las actions del pipeline. Cada PR pasa por el pipeline completo.

## Siguiente paso: desplegar

El pipeline deja las imágenes listas. Para desplegarlas automáticamente falta elegir dónde (Render, Fly.io, Railway, AWS ECS…) y agregar un job después de `docker` con los secretos de ese servicio.
