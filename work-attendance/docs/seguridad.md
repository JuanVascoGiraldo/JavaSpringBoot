# Seguridad

La API tiene dos modos, controlados por `app.security.enabled`. `SecurityConfig` registra uno u otro `SecurityFilterChain` con `@ConditionalOnProperty`.

| | Modo abierto (default) | Modo Keycloak (perfil `keycloak`) |
|---|---|---|
| Para qué | Compatibilidad exacta con la prueba técnica y su frontend | Mostrar autenticación y autorización reales |
| Autenticación | Ninguna | JWT emitido por Keycloak (OAuth2 resource server) |
| Autorización | Ninguna | Por roles del realm |

En ambos modos: sin sesión de servidor (`STATELESS`), CSRF desactivado (es una API con tokens, no usa cookies) y CORS limitado a los orígenes configurados.

## Cómo funciona el modo Keycloak

```mermaid
sequenceDiagram
    participant U as Usuario / Frontend
    participant K as Keycloak
    participant A as API
    U->>K: usuario + contraseña (realm work-attendance)
    K-->>U: access_token (JWT firmado)
    U->>A: Authorization: Bearer <token>
    A->>K: descarga las llaves públicas (JWKS), una vez y en caché
    A->>A: valida firma, emisor y expiración
    A->>A: KeycloakJwtAuthenticationConverter:<br/>realm_access.roles → ROLE_ADMIN, ...
    A-->>U: 200, 401 o 403
```

- La API **no** guarda contraseñas ni emite tokens: solo los valida. Keycloak es el *authorization server*.
- `KeycloakJwtAuthenticationConverter` lee la claim `realm_access.roles` y la convierte en autoridades de Spring (`ROLE_ADMIN`…), para poder usar `hasRole("ADMIN")`.
- `KEYCLOAK_ISSUER_URI` debe ser exactamente la URL con la que el cliente pidió el token, porque el emisor (`iss`) se valida.

## Permisos por endpoint

| Endpoint | Permiso |
|---|---|
| `GET /api/health`, `POST /api/users/login`, Swagger | Público |
| `POST /api/users`, `PUT /api/users/{id}`, `GET /api/users/by-role/{role}` | `ADMIN` |
| `GET /api/users/by-supervisor/{id}` | `SUPERVISOR` o `ADMIN` |
| `POST /api/users/{id}/check`, `GET /api/users/{id}` | Cualquier usuario autenticado |

Sin token: **401**. Con token pero sin el rol: **403**.

## Realm de demostración

`keycloak/work-attendance-realm.json` se importa al levantar `docker compose`. Incluye el cliente público `work-attendance-frontend` y tres usuarios:

| Usuario | Contraseña | Rol |
|---|---|---|
| `admin` | `admin-demo` | ADMIN |
| `s1` | `s1-demo` | SUPERVISOR |
| `u1` | `u1-demo` | USER |

Son credenciales de demostración para local; en un entorno real el realm se administra fuera del repositorio.

## Mejoras posibles

- Que un `USER` solo pueda marcar y consultar **su propio** id (comparar la claim `sub` o un atributo con el `{userId}` de la ruta).
- Que un supervisor solo vea **su** equipo.
- Ligar `users.id` con el usuario de Keycloak en lugar del login por número de empleado.
