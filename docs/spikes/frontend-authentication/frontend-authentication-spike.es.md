# Spike: Autenticación del frontend mediante Gateway/BFF

English version: [frontend-authentication-spike.en.md](frontend-authentication-spike.en.md).

## Estado y alcance

La dirección del borde de frontend está acordada: un único servicio Gateway/BFF con sesión server-side. Los detalles del contrato y de implementación siguen pendientes.

Este spike reúne el trabajo necesario para integrar el frontend con seguridad y registra por separado dos ideas futuras —«remember me» e inicio de sesión con Google— sin convertirlas en requisitos ni decisiones aprobadas.

## Objetivo

Permitir que el navegador use un único punto de entrada sin entregar access tokens ni refresh tokens al JavaScript. `user-service`, `portfolio-service` y `market-data-service` siguen siendo dueños de su autenticación, autorización y lógica de dominio.

## Investigación: estado actual

- No hay Gateway/BFF en el repositorio. El frontend local usa Vite en `localhost:3002` y actualmente puede apuntar directamente a User Service y Portfolio Service. El CORS añadido para desarrollo no es el contrato final.
- Login de `user-service` devuelve los tokens Tyche en el cuerpo JSON. Portfolio valida el JWT del usuario y la propiedad de recursos; las llamadas Portfolio→MDS usan autenticación técnica separada. El navegador no debe llamar a MDS.
- `GET /auth/verify-registration` y `GET /auth/verify-login-device` consumen tokens y cambian estado o crean un dispositivo confiable; ambos pueden devolver la cookie `trusted_device`. Un escáner de enlaces de correo puede abrirlos sin una acción del usuario.
- `TrustedDeviceManager` persiste el hash del token en `trusted_devices` y limita a 3 los dispositivos confiables por usuario. El login usa la cookie `trusted_device` para reconocer el dispositivo; la cookie es `HttpOnly`, `SameSite=Lax` y tiene un `maxAge` de `Integer.MAX_VALUE` segundos. El logout de User Service revoca refresh token y access token(es) asociados, pero no elimina el dispositivo confiable ni caduca esa cookie. No existe una operación/controller para listar o revocar dispositivos confiables.
- `GET /auth/forgot-password` recibe un cuerpo con el email, crea un token y solicita el correo. GET con body no es fiable para `fetch` y no representa correctamente una operación con efectos secundarios.
- No existe una operación que consuma el token de recuperación y establezca una contraseña nueva. El cambio autenticado de contraseña requiere la contraseña actual y no cubre recuperación.
- `AuthLoginHelper.login` revoca los refresh tokens activos del usuario antes de emitir otro: un nuevo login invalida sesiones renovables anteriores.
- Los enlaces de verificación y recuperación se configuran en `user-service`. El registro programa el envío de correo después del commit; la respuesta de registro no garantiza la entrega del proveedor.

Los hallazgos de seguridad de contexto están en [`docs/cibersecurity-informs/2026-11-23`](../../cibersecurity-informs/2026-11-23/); ese informe no sustituye la verificación del entorno de despliegue.

## Decisión acordada: un Gateway/BFF

Crear un único servicio de borde que combine routing de Gateway y responsabilidades BFF. No desplegar inicialmente un Gateway genérico y otro microservicio BFF en serie.

- El navegador se comunica solo con el borde; los servicios internos no son endpoints del navegador.
- El BFF obtiene los tokens Tyche de `user-service` y los conserva server-side asociados a una sesión opaca.
- El navegador recibe únicamente una cookie de sesión aleatoria, no portadora de credenciales, configurada `HttpOnly`, `Secure`, `SameSite` y con el alcance mínimo apropiado.
- El BFF resuelve la sesión, llama a los servicios con el bearer correspondiente, gestiona refresh y logout. No emite tokens propios ni sustituye la autenticación/autorización de cada micro.
- Portfolio conserva su credencial técnica hacia MDS; no se reutiliza la sesión de usuario como identidad servicio-a-servicio.
- El borde puede ofrecer routing allowlist, TLS/headers, límites técnicos, timeouts, correlación y métricas. Los límites de negocio permanecen en los micros; no se duplica su rate limiting de dominio.

El almacenamiento de sesión, TTL, tecnología (servlet/MVC o reactiva), política de fallo y contrato navegador→BFF aún deben concretarse. Spring Cloud Gateway tradicional es reactivo, mientras que los servicios existentes usan Spring MVC. Si se usa Redis para sesiones, no asumir que la configuración local actual —sin autenticación configurada— es adecuada para un entorno compartido.

## Contratos y flujos necesarios

### Sesión

1. El login llega al BFF, que llama a `user-service`, guarda los tokens Tyche y devuelve solo el perfil necesario para la UI junto con la cookie opaca.
2. Las solicitudes posteriores usan la cookie. El BFF busca la sesión y añade el bearer Tyche al llamar a Portfolio o a operaciones protegidas de User Service.
3. Al renovar, el BFF actualiza la sesión de forma segura ante solicitudes concurrentes.
4. Logout revoca los tokens en `user-service`, elimina la sesión y caduca la cookie.

Las operaciones mutables autenticadas con cookie requieren defensa CSRF. CORS, si se necesita, debe permitir solo el origen del frontend y credenciales explícitas; nunca wildcard con cookies. Solo se deben confiar `Forwarded`/`X-Forwarded-*` procedentes del Gateway.

### Verificación de email y dispositivo

Los enlaces de email deben abrir páginas del frontend. La carga de una página no debe consumir el token: la página explica la acción y, tras confirmación explícita, envía un POST al BFF, que delega en User Service. El BFF debe conservar la cookie `trusted_device` con atributos y dominio correctos; no reenviar ciegamente atributos incompatibles del backend.

### Recuperación de contraseña

Contrato recomendado:

- `POST /auth/forgot-password`: recibe email, solicita el correo y responde de forma que no revele si la cuenta existe. Mantener el rate limit existente.
- `POST /auth/reset-password`: recibe token y contraseña nueva; valida propósito/expiración, actualiza la contraseña y consume el token una sola vez, incluso ante concurrencia.

El email enlaza a una página del frontend que recoge la nueva contraseña y envía el token al completar el formulario. Debe definirse cómo invalidar refresh tokens y sesiones BFF existentes tras el reset; no asumir que cambiar la contraseña revoca automáticamente todos los access tokens ya emitidos.

## Ideas futuras (no seleccionadas)

### «Remember me» / sesión persistente

No es requisito del primer frontend. El access token humano tiene un TTL predeterminado de 900 segundos; el refresh token tiene TTL configurable, con 86400 segundos por defecto en `application.properties`. La sesión BFF tendrá su propio TTL. Además, el login actual revoca los refresh tokens activos del usuario, por lo que varios dispositivos no mantienen sesiones renovables independientes.

Si el producto lo pide, decidir qué significa recordar (cerrar pestaña o navegador, duración, inactividad), si se permiten sesiones por dispositivo, cómo se revocan y qué exige un cambio/reset de contraseña. No aumentar el TTL global como sustituto de una política de sesión. Una posible dirección es refresh token y sesión BFF por dispositivo, con expiración explícita y revocación individual; no está aprobada.

### Inicio de sesión con Google

No es requisito del primer frontend. La autenticación humana actual es propia; el Authorization Server existente solo cubre OAuth2 Client Credentials de servicios internos.

Si se retoma, Google debe demostrar identidad mediante OAuth/OIDC y `user-service` debe seguir emitiendo tokens Tyche. No enviar tokens Google a Portfolio/MDS ni recibir la contraseña Google. Identificar la vinculación con Google por el `sub` estable del proveedor, no solo por email.

Quedan por decidir: cuentas nuevas y username, email verificado, vinculación con cuenta Tyche existente (automática bajo condiciones explícitas o confirmada con contraseña/sesión existente), desvinculación, cuentas eliminadas, dispositivo confiable y recuperación. No asociar silenciosamente por email sin acordar el riesgo.

## Alternativas de borde consideradas

- **Gateway y BFF como despliegues separados:** responsabilidades separadas, pero añade salto, configuración y operación; no se justifica inicialmente.
- **Proxy de infraestructura delante del BFF:** válido si la plataforma ya lo ofrece; no obliga a crear otro microservicio Gateway.
- **Frontend llamando directamente a micros con bearer tokens:** conserva contratos actuales, pero expone tokens al navegador y mantiene acceso/CORS directos; no cumple la dirección acordada.

## Preguntas pendientes antes de implementar

- Contrato de login y perfil visible al navegador.
- Cookie: nombre, host/path, expiración absoluta e inactividad.
- Store de sesión, disponibilidad, TTL, renovación atómica y concurrencia.
- CSRF y configuración final del origen frontend.
- Si el MVP acepta una sesión renovable por usuario o necesita varias.
- Política de acceso directo a puertos de micros para desarrollo frente a despliegues compartidos.
- Política de errores/timeouts; no aplicar retries genéricos a operaciones no idempotentes.
- Decidir el flujo de gestión y revocación de dispositivos confiables: cómo identificarlos/listarlos y revocar un dispositivo para liberar uno de los 3 espacios. La revocación invalida en backend el registro/hash, por lo que cualquier cookie que permanezca en un dispositivo remoto queda inservible; la respuesta solo puede caducar la cookie del navegador actual cuando corresponda. El dispositivo confiable es persistente e independiente del logout normal; no se debe asumir que el logout lo revoca.

## Historias derivadas

1. Cerrar contrato navegador→Gateway/BFF, cookie y CSRF.
2. Crear el borde único con rutas allowlist, TLS y conexión privada a micros.
3. Implementar sesión server-side, login, refresh, logout y manejo de concurrencia.
4. Cambiar verificación de registro/dispositivo a confirmación explícita POST y adaptar `trusted_device`.
5. Cambiar solicitud de recuperación a POST e implementar el endpoint de completar reset.
6. Apuntar URLs de correo a páginas frontend y definir mensajes que no prometan entrega confirmada.
7. Configurar Vite para hablar con el borde y retirar llamadas directas del navegador a micros.
8. Añadir pruebas de sesión/cookies, CSRF, refresh/logout, verificación, recuperación y aislamiento de rutas.
9. Implementar la gestión y revocación de dispositivos confiables para recuperar slots: revocar en backend el registro/hash del token, de modo que cualquier cookie restante en un dispositivo remoto quede inservible; caducar mediante la respuesta únicamente la cookie del navegador actual cuando corresponda.

“Remember me” y Google solo se convierten en historias cuando haya una decisión de producto que justifique retomarlos.
