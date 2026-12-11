# Seguridad

## Resumen

| Tema | Cómo se resuelve |
|---|---|
| Autenticación | JWT HS256 firmado por la API **y** sesión guardada en la base de datos |
| Contraseñas | Argon2id (Spring Security + BouncyCastle), compatible con los hashes del backend de Python |
| Duración de la sesión | 1 hora; un login nuevo cierra las sesiones anteriores |
| Verificación de correo | Código de 6 dígitos, 15 minutos, 3 intentos |
| Recuperación de contraseña | Enlace con token de 32 caracteres, 15 minutos, un solo uso |
| Registro | reCAPTCHA opcional |
| Secretos | Solo por variables de entorno; `.env` en `.gitignore` |

## Por qué JWT + sesión en base de datos

Un JWT "puro" no se puede revocar: es válido hasta que expira. CleanCash (como el original) guarda una **sesión** y el JWT solo la referencia:

```mermaid
sequenceDiagram
    participant C as Cliente
    participant A as AuthService
    participant DB as PostgreSQL
    C->>A: POST /api/users/login {email, password}
    A->>DB: buscar correo y usuario
    A->>A: Argon2: verificar contraseña (y rehash si los parámetros cambiaron)
    A->>DB: expirar sesiones anteriores del usuario
    A->>DB: INSERT session (token aleatorio de 32 caracteres, expira en 1 h)
    A-->>C: {"jwt": "eyJ...", "expiration_date": "..."}
```

El JWT contiene `id` (de la sesión), `token`, `user_id`, fechas y `signature` (SHA-256 del id de sesión), igual que el original. Para aceptar una petición, `SessionValidator` comprueba **todo**:

1. La firma HS256 con `JWT_SECRET` (con Nimbus JOSE). Si alguien altera el token, falla aquí.
2. Que `signature` corresponda al id de la sesión.
3. Que la sesión exista, sea de ese usuario y que su `token` coincida.
4. Que no haya expirado ni se haya cerrado.

Si cualquier paso falla: **401** `{"error_code": 401, "message": "Invalid session"}`.

Así, **logout**, cambiar la contraseña o iniciar sesión en otro lado invalidan el token al instante, aunque su firma siga siendo correcta. El costo es una consulta por petición (por llave primaria, muy barata).

## Cómo encaja en Spring Security

```mermaid
flowchart LR
    R[Petición] --> U[UrlHandlerFilter<br/>quita la barra final]
    U --> F[SessionAuthenticationFilter]
    F -->|sesión válida| SC[SecurityContext<br/>principal = userId]
    F -->|sin header o inválida| AN[anónimo]
    SC --> AZ{authorizeHttpRequests}
    AN --> AZ
    AZ -->|ruta pública o autenticado| CT[Controller]
    AZ -->|protegida y anónimo| E401[401 Invalid session]
```

- `SessionAuthenticationFilter` (un `OncePerRequestFilter`) lee `Authorization`, acepta `JWT <token>` (formato original), `Bearer <token>` o el token solo, y si es válido pone el `UUID` del usuario como *principal*.
- Los controllers lo reciben con `@CurrentUser UUID userId` (una meta-anotación de `@AuthenticationPrincipal`). Nunca se confía en un id de usuario que venga en el body o en la ruta: cada consulta filtra por el usuario autenticado, así que nadie puede leer ni borrar datos de otro (lo verifican las E2E).
- Rutas públicas: registro, login, validar sesión, solicitar y confirmar recuperación de contraseña, health y documentación. Todo lo demás requiere sesión.
- `STATELESS`, CSRF desactivado (no hay cookies) y CORS abierto como en el original.

## Contraseñas con Argon2id

- `PasswordHasher` usa `Argon2PasswordEncoder` con los mismos parámetros que `argon2-cffi` en Python (64 MB de memoria, 3 iteraciones, 4 hilos).
- Los hashes se guardan en formato PHC (`$argon2id$v=19$m=65536,t=3,p=4$...`), el estándar que también usa Python. Por eso **los usuarios existentes pueden iniciar sesión sin cambiar su contraseña** después de migrar los datos (`PasswordHasherTest` lo comprueba con un hash generado en Python).
- Si un hash se creó con parámetros más débiles, se recalcula en el siguiente login (`needsRehash`).
- Argon2 es lento y usa mucha memoria a propósito, para que un ataque de fuerza bruta sea caro.

## Verificación de correo

1. Al registrarse se envía un código de 6 dígitos (generado con `SecureRandom`), válido 15 minutos.
2. `POST /email/verify` reenvía **el mismo** código si sigue activo; si no, genera uno nuevo.
3. `POST /email/verify/validate`: un código incorrecto suma un intento; al tercero el código expira y hay que pedir otro (401, código 1).

## Recuperación de contraseña

1. `POST /password/reset {email}` crea un enlace `{FRONTEND_URL}/reset/confirm/{id}/{token}` válido 15 minutos y lo envía por correo. Los enlaces anteriores dejan de funcionar.
2. `PUT /password/reset/confirm` con el id, el token y la nueva contraseña. Un token incorrecto responde 400 sin consumir el enlace; el correcto lo consume (**un solo uso**).
3. Al cambiar la contraseña (por enlace o con `PUT /password`) se **cierran todas las sesiones** y se envía un correo de aviso.

## Secretos y configuración

| Variable | Nota |
|---|---|
| `JWT_SECRET` | Mínimo 32 bytes; la app no arranca con uno más corto. El valor por defecto solo sirve en local |
| `ANTHROPIC_API_KEY` | Sin ella, la lectura de estados de cuenta responde 503 |
| `GMAIL_USER`, `GMAIL_PASSWORD` | Contraseña de aplicación de Gmail, no la de la cuenta |
| `RECAPTCHA_SECRET` | Solo si `RECAPTCHA_ENABLED=true` |

## Mejoras posibles

- Limitar intentos de login y de recuperación por IP o por correo (*rate limiting*).
- Guardar el token de sesión como hash en lugar de texto plano.
- Rotación de `JWT_SECRET` con identificador de llave (`kid`).
