# Spike: Gateway/BFF Spring Boot para el frontend

## Investigation

Se investigó incorporar un único servicio de borde que combine las responsabilidades de BFF y API Gateway con rutas explícitas. La dirección acordada es un servicio Spring Boot MVC, una sola instancia y sesiones en memoria. VPS, Cloudflare y la configuración de producción quedan aplazados hasta que el frontend esté más avanzado.

El navegador se comunicará con el BFF y no recibirá access ni refresh tokens Tyche. El BFF autenticará la sesión del navegador y delegará en los servicios existentes. User Service seguirá validando credenciales y operaciones de cuenta; Portfolio seguirá validando los tokens Tyche y la autorización sobre sus recursos.

### Estado actual

El repositorio no tiene un Gateway/BFF. El `pom.xml` raíz incluye librerías, un cliente y User Service, Portfolio Service y Market Data Service. El nuevo servicio se añadiría como un módulo separado, por ejemplo `services/gateway-bff`.

El frontend usa rutas directas a User Service en `frontend/src/features/auth/api/authApi.ts`, y `frontend/vite.config.ts` proxifica llamadas directamente a los servicios. El envío del formulario de login en `frontend/src/pages/login/LoginPage.tsx` todavía simula un error de credenciales; no existe una llamada real de login desde el frontend ni llamadas actuales a Portfolio. Las rutas de Portfolio que se incluyan deberán corresponder a las funcionalidades previstas para el frontend, no ser una copia automática de toda su API.

### Flujos existentes que se reutilizarán

- `AuthApi` (`services/user-service/src/main/java/com/tychewealth/controller/AuthApi.java`) define POST para registro, login, refresh, logout, verificación de registro y dispositivo, solicitud de recuperación, reset y reenvío de verificación.
- `UserApi` (`services/user-service/src/main/java/com/tychewealth/controller/UserApi.java`) define consultar y actualizar perfil, cambiar contraseña y eliminar la cuenta.
- `AuthLoginHelper.login()` valida el dispositivo de confianza, emite tokens y revoca los refresh tokens activos anteriores del usuario. Por tanto, el sistema actual no proporciona sesiones renovables independientes por dispositivo.
- `AuthServiceImpl.refresh()` rota el refresh token; el BFF debe serializar una renovación por sesión para evitar que varias peticiones roten simultáneamente el mismo token.
- `AuthServiceImpl.logout()` revoca el refresh token mediante `AuthRefreshTokenHelper.validateRefreshToken()`. También revoca el access token del encabezado `Authorization`, si se envía, y el access token vinculado al refresh token en Redis, si existe el vínculo. `TokenStateStore.unlinkRefreshToken()` elimina ese vínculo después del commit. El BFF debe enviar ambos tokens al cerrar sesión.
- Las verificaciones devuelven la cookie `trusted_device` mediante `Set-Cookie`. `TrustedDeviceManager` la crea con `HttpOnly`, `SameSite=Lax`, path `/` y larga duración. El BFF debe reenviar esa cookie en login y devolver al navegador la cookie producida por User Service.
- `PortfolioApi` (`services/portfolio-service/src/main/java/com/tychewealth/controller/PortfolioApi.java`) define operaciones para listar, consultar, crear, actualizar, eliminar y obtener la valoración de portfolios.
- `AssetApi` (`services/portfolio-service/src/main/java/com/tychewealth/controller/AssetApi.java`) define operaciones de activos, importación de archivos y consulta del resultado de importación.
- `PortfolioMarketDataApi` (`services/portfolio-service/src/main/java/com/tychewealth/controller/PortfolioMarketDataApi.java`) define lecturas de precios actuales e históricos.
- User Service y Portfolio usan autenticación stateless con JWT. Portfolio valida el principal de usuario y la autorización sobre recursos; el BFF no sustituirá esas decisiones.

## Problems and Constraints

- El BFF introduce autenticación por cookie de sesión, distinta de la autenticación stateless de los micros. Debe validar la sesión en cada ruta protegida y aplicar CSRF a las operaciones mutables.
- Las sesiones se guardarán en memoria. Se acepta que un reinicio del BFF cierre las sesiones; la primera versión tendrá una instancia y no requiere coordinación distribuida.
- `AuthLoginHelper.login()` revoca los refresh tokens activos anteriores del usuario. El BFF no puede proporcionar sesiones renovables independientes por dispositivo sin un cambio separado en User Service.
- El rate limit de User Service usa por defecto `HttpServletRequest.getRemoteAddr()`. Con el BFF delante, User Service verá la IP del BFF. El resolver solo confiará en la IP reenviada cuando la petición incluya el secreto interno configurado para el BFF; si falta o no coincide, ignorará la IP reenviada y usará `getRemoteAddr()`.
- La IP no se aceptará desde una cabecera arbitraria del navegador. El BFF la obtendrá de la conexión entrante y establecerá/sobrescribirá una cabecera interna al llamar a User Service. No se requieren cambios en el frontend.
- En desarrollo local, el BFF y User Service compartirán un secreto interno configurado fuera del código. La resolución de IP detrás de Cloudflare/VPS y la cadena de proxies confiables se configurarán posteriormente, al preparar producción.
- `Portfolio` usa el `userId` autenticado para el rate limit de sus rutas protegidas. La IP reenviada afecta especialmente a los límites por IP de User Service.
- `libraries/redis-support` ofrece `RateLimitStore` y `RedisRateLimitStore`, pero no almacenamiento de sesiones. Redis para sesiones requeriría Spring Session Redis u otra solución y queda como evolución, no como requisito del MVP.
- Portfolio limita los archivos importados a 3 MiB (`app.asset.import.validation.max-file-size-bytes`). El BFF debe conservar el límite y configurar timeouts adecuados por operación, especialmente para importaciones.
- No se añadirá un rate limit global en el BFF. Los límites actuales por operación permanecen en los servicios; WAF y límite global por IP se evaluarán al preparar producción.
- El logout existente ya revoca el refresh token y, en el flujo normal, el access token asociado. `Authorization` es opcional; el BFF enviará siempre el access token y el refresh token. No se identificó un fix adicional obligatorio para el logout.
- Logout no revoca ni elimina la cookie `trusted_device`; esta identifica un dispositivo reconocido y es independiente de la sesión autenticada. El BFF solo expira su propia cookie de sesión.

## Possible Options

### Option: Spring Boot MVC como servicio combinado Gateway/BFF

#### Approach

Crear un único servicio Spring MVC con endpoints BFF allowlisted, sesión de navegador y clientes HTTP explícitos a User Service y Portfolio.

#### Expected Changes

- Añadir un módulo al reactor Maven.
- Añadir endpoints BFF, sesión y seguridad CSRF.
- Añadir clientes HTTP con destinos configurables y timeouts.
- Adaptar el frontend y el proxy de Vite.
- Pasar la IP del cliente a User Service mediante una cabecera interna confiable.

#### Advantages

- Sigue el modelo Spring MVC de los servicios existentes.
- Mantiene las rutas del frontend explícitas y auditables.
- Añade sesión de navegador sin duplicar la lógica de negocio ni la autorización de los micros.

#### Disadvantages

- Añade un proceso Spring Boot y responsabilidades explícitas de sesión/token.

### Option: Spring Cloud Gateway con BFF reactivo

#### Approach

Usar Spring Cloud Gateway para rutas y filtros y desarrollar las operaciones BFF sobre el stack reactivo.

#### Expected Changes

- Dependencias y configuración de Gateway.
- Endpoints BFF y clientes reactivos.
- Pruebas y seguridad adaptadas al modelo reactivo.

#### Advantages

- Aporta routing y filtros genéricos listos para configurar.

#### Disadvantages

- Introduce un modelo reactivo distinto del MVC del resto de los servicios.
- No hay necesidad actual de routing dinámico que justifique el coste; tampoco elimina la gestión de sesión BFF.

### Option: Gateway genérico y BFF como despliegues separados

#### Approach

Desplegar un Gateway genérico delante de un servicio BFF independiente.

#### Expected Changes

- Dos servicios, routing entre ellos y un salto adicional por petición.

#### Advantages

- Separa el proxy genérico de la lógica específica del frontend.

#### Disadvantages

- Añade complejidad operativa sin una necesidad identificada actualmente.

### Option: Sesiones en Redis

#### Approach

Guardar sesiones en Redis para sobrevivir reinicios y compartir estado entre instancias.

#### Expected Changes

- Añadir Spring Session Redis u otra implementación de sesión, con configuración de TTL y serialización.

#### Advantages

- Las sesiones sobreviven a reinicios y pueden compartirse entre instancias futuras.

#### Disadvantages

- Añade configuración y dependencia cuando se acepta volver a iniciar sesión tras reiniciar. La librería `redis-support` actual no implementa sesiones.

### Option: Rate limit global en el BFF

#### Approach

Aplicar un límite global por IP en el BFF, además de los límites por operación actuales.

#### Expected Changes

- Contadores, configuración y métricas adicionales en el BFF.
- Coordinación de la política con los límites de los servicios.

#### Advantages

- Puede rechazar tráfico general antes de invocar los servicios.

#### Disadvantages

- Duplica políticas existentes y puede afectar a usuarios que comparten IP. Se ha decidido aplazar esta protección al WAF o infraestructura de borde en producción.

## Chosen Solution

### Decision

Crear un único **Gateway/BFF Spring Boot MVC**, con una instancia y sesiones en memoria. Expondrá una allowlist estática de las operaciones previstas para el frontend; no habrá proxy genérico ni routing dinámico.

El BFF autenticará la sesión del navegador y conservará los tokens Tyche fuera del JavaScript. User Service seguirá validando credenciales y operaciones de cuenta; Portfolio seguirá validando identidad y autorización de recursos. El BFF pasará a User Service la IP obtenida de la conexión entrante mediante una cabecera interna establecida por el servidor, y el servicio solo confiará en ella cuando la solicitud proceda del BFF.

Se elige MVC porque la necesidad actual es una fachada de frontend con sesión y llamadas explícitas, no routing dinámico. Se elige memoria porque se acepta que un reinicio cierre la sesión y no se requieren varias instancias. Redis queda como evolución si mantener sesiones durante reinicios se vuelve necesario.

No se añadirá rate limit global en el BFF. Los límites por operación permanecen en los servicios; la protección global por IP y Cloudflare/WAF se resolverán para producción.

### Detailed Design

#### Existing Classes to Modify

**`AuthRateLimitConfig`**
Path: `services/user-service/src/main/java/com/tychewealth/config/AuthRateLimitConfig.java`

Registra el interceptor de rate limit y conecta el resolver de IP confiable como resolver de la clave del cliente.

**`TrustedClientIpResolver`**
Path: `services/user-service/src/main/java/com/tychewealth/security/support/TrustedClientIpResolver.java`

Acepta la IP reenviada solo si la petición presenta el secreto compartido configurado; si no, usa `getRemoteAddr()`.

**`authApi.ts` y `LoginPage.tsx`**
Paths: `frontend/src/features/auth/api/authApi.ts`, `frontend/src/pages/login/LoginPage.tsx`

Se cambiarán para usar el BFF. El login frontend, actualmente simulado, pasará a llamar al nuevo endpoint BFF. Los tokens Tyche no se devolverán al navegador.

**`vite.config.ts`**
Path: `frontend/vite.config.ts`

El proxy de desarrollo dejará de apuntar directamente a User Service y Portfolio y dirigirá las llamadas al BFF.

Los contratos `AuthApi`, `UserApi`, `PortfolioApi`, `AssetApi` y `PortfolioMarketDataApi` se reutilizan como APIs downstream; no se prevé modificarlos para añadir el BFF.

#### New Classes to Create

**Controladores BFF por área**
Suggested path: `services/gateway-bff/src/main/java/com/tychewealth/controller/`

Expondrán solo rutas frontend previstas para autenticación, cuenta y Portfolio. No se creará un controlador proxy catch-all.

**Servicio de sesión BFF**
Suggested path: `services/gateway-bff/src/main/java/com/tychewealth/service/`

Coordinará login, validación de sesión, refresh, expiración y logout. Mantendrá en memoria la identidad y los tokens Tyche necesarios. Para una sola instancia no se introduce una capa de almacenamiento intercambiable ni coordinación distribuida.

**Resolución y propagación de IP cliente**

El BFF obtendrá la IP de la conexión entrante y establecerá o sobrescribirá la cabecera interna al llamar a User Service. En desarrollo local, User Service confiará en esa IP solo si también se presenta el secreto interno configurado para el BFF. Si la credencial falta o no coincide, ignorará la IP reenviada y usará `getRemoteAddr()`. La cadena real de proxies externos se configurará en producción.

#### Component Interaction and Flow

1. El frontend llama al BFF; no recibe tokens Tyche.
2. En login, el BFF llama a `AuthApi.login`; User Service valida credenciales y dispositivo.
3. El BFF guarda los tokens en la sesión en memoria y devuelve una cookie opaca y la información pública del usuario.
4. Cada ruta protegida valida la sesión. Las operaciones mutables requieren CSRF.
5. El BFF llama a User Service o Portfolio con el bearer. Si hace falta renovar el access token, serializa el refresh por sesión y actualiza la sesión antes de liberar peticiones concurrentes.
6. Los servicios mantienen la validación del token y Portfolio conserva las comprobaciones de propiedad.
7. Para las rutas de User Service limitadas por IP, el BFF establece la IP cliente en una cabecera interna; User Service solo la usa si la petición presenta el secreto interno válido del BFF.
8. El BFF reenvía `trusted_device` durante login y devuelve el `Set-Cookie` de las verificaciones al navegador.
9. En logout, el BFF envía tanto el refresh como el access token, invalida la sesión local y expira únicamente la cookie de sesión del BFF, aunque User Service no responda. No elimina ni expira `trusted_device`, que identifica un dispositivo reconocido.

#### Implementation Outline

Las decisiones de implementación que aún están abiertas se resolverán en la historia indicada, antes de escribir el código correspondiente. El spike no decide por adelantado las alternativas marcadas como pendientes.

1. **BFF-01 — Esqueleto del BFF:** añadir el módulo al reactor Maven y dejar preparado el servicio Spring Boot MVC, sin implementar todavía operaciones downstream.
2. **BFF-02 — Módulos cliente HTTP:** crear módulos independientes bajo `clients/` para User Service y Portfolio e incluirlos en el reactor. Definir los contratos necesarios e implementar clientes concretos con `RestClient` para las operaciones downstream aprobadas, bearer cuando corresponda y configuración de destinos y timeouts por operación. El BFF dependerá de estos módulos; no se crearán interfaces con una única implementación sin una necesidad estructural.
3. **BFF-03 — IP cliente y rate limit de User Service:** obtener la IP en el BFF y reenviarla en una cabecera interna; configurar el resolver existente y demostrar con pruebas que no se confía en cabeceras enviadas por el navegador. En desarrollo local, reconocer al BFF mediante un secreto interno configurado fuera del código.
4. **BFF-04 — Sesión y seguridad del navegador:** elegir entre Spring Security con `HttpSession` y cualquier alternativa concreta; fijar la cookie, protección contra session fixation, estrategia CSRF, expiración absoluta/inactiva y límites de sesiones en memoria. Hacerlo antes de implementar el login.
5. **BFF-05 — Ciclo de vida de autenticación:** implementar login, refresh serializado por sesión, logout y propagación de `trusted_device`. Confirmar cómo se trata un refresh token backend cuando expira o se pierde una sesión en memoria.
6. **BFF-06 — Integración segura con servicios:** definir la traducción de errores downstream y la política para fallos/timeouts sin filtrar información interna; añadir un correlation ID y propagarlo a User Service y Portfolio sin registrar credenciales ni tokens.
7. **BFF-07 — Flujos de cuenta de User Service:** registrar, verificar, reenviar verificación, recuperar/resetear contraseña y operaciones de perfil/cuenta previstas.
8. **BFF-08 — Portfolio: lecturas:** concretar y exponer las lecturas previstas, como portfolios, valoración y datos de mercado; definir la allowlist de estas rutas y las operaciones downstream que requieren.
9. **BFF-09 — Portfolio: escrituras e importación:** concretar y exponer creación/cambios de portfolios y activos, importación de archivos y consulta de sus resultados, conservando límites de tamaño y timeouts adecuados; definir la allowlist de estas rutas.
10. **BFF-10 — Integración frontend por flujo:** cambiar cada flujo para llamar al BFF y probarlo de extremo a extremo; no entregar tokens Tyche al JavaScript.
11. **Producción, fuera del MVP:** configurar VPS, Cloudflare/WAF, TLS, firewall del origen y la cadena real de proxies cuando se prepare el despliegue.

## Open Questions

Las siguientes preguntas se dejan abiertas intencionadamente para resolverlas durante las historias indicadas:

- **BFF-02 — Operaciones downstream iniciales:** qué operaciones de User Service y Portfolio necesitan los flujos frontend iniciales, para limitar los contratos de los clientes a lo necesario.
- **BFF-06 / BFF-07 / BFF-08 / BFF-09 — Allowlist:** qué rutas y operaciones exactas necesita cada flujo/pantalla. Se concretarán al refinar cada historia, evitando copiar APIs que la interfaz no vaya a utilizar.
- **BFF-04 — Tecnología de sesión:** si se usa Spring Security y `HttpSession` o alguna alternativa. La memoria y la instancia única sí están decididas; la tecnología concreta de sesión no.
- **BFF-04 — Cookies y session fixation:** atributos exactos de la cookie de sesión y comportamiento de rotación del ID en login.
- **BFF-04 — CSRF:** mecanismo y contrato frontend→BFF para enviar el token CSRF.
- **BFF-04 — Duración y memoria:** TTL absoluto/inactivo y si basta con un límite de sesiones por usuario o se requiere un límite global explícito.
- **BFF-05 — Fin de sesión y refresh backend:** qué hacer con un refresh token que sigue activo cuando la sesión expira o se pierde por reinicio. El comportamiento actual posible es que siga activo hasta su TTL (24 horas por defecto) o hasta un nuevo login.
- **BFF-06 — Error contract y correlación:** estados/formatos públicos para fallos downstream y formato del correlation ID. No deben exponerse cuerpos internos ni stack traces.

VPS, Cloudflare/WAF y confianza en proxies externos se aplazan explícitamente hasta producción; no bloquean el desarrollo local del BFF.

Como evolución futura, fuera de BFF-03, se puede evaluar una cuota de rate limit de respaldo más permisiva para peticiones que incluyan metadatos de IP reenviada sin una credencial BFF válida. En ese caso se seguiría ignorando la IP reenviada y el fallback actual a `getRemoteAddr()` podría agrupar todas las llamadas que lleguen desde el BFF. La cuota y su alcance deben decidirse con datos de tráfico; esta posibilidad no forma parte de la implementación actual ni implica cambiar ahora las cuotas existentes.
