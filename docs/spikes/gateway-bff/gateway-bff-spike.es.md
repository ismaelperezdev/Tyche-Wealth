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

No se añadirá rate limit global en el BFF. Los límites por operación permanecen en los servicios; la protección global por IP y Cloudflare/WAF se resolverán para producción. Antes de exponerlo públicamente, el ingress/WAF debe limitar la tasa de peticiones a los endpoints públicos que crean sesiones de navegador, empezando por `GET /api/csrf` e incluyendo login cuando se implemente. El origen no debe ser accesible por una ruta que evite esos controles. Esto reduce el riesgo de agotamiento de sesiones, pero no garantiza protección frente a una denegación de servicio distribuida.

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
4. **BFF-04 — Sesion y seguridad del navegador:** implementar Spring Security con `HttpSession` y las politicas acordadas abajo antes del login.
5. **BFF-05 — AuthApi:** implementar los endpoints BFF correspondientes a `AuthApi`: login, refresh serializado por sesión, logout, registro, verificaciones, reenvío de verificación y recuperación/restablecimiento de contraseña. Propagar `trusted_device`, traducir los errores de User Service conservando su contrato estructurado cuando sea seguro y devolver errores BFF genéricos para fallos upstream, según las decisiones acordadas abajo. Aplicar también la política de revocación de mejor esfuerzo.
6. **BFF-06 — Integración segura transversal:** aplicar la política común de fallos/timeouts fuera de `AuthApi`, sin exponer información interna. Mantener logging seguro, sin registrar credenciales, tokens ni cuerpos downstream. La correlación entre servicios queda como mejora futura, fuera del MVP.
7. **BFF-07 — UserApi:** exponer la allowlist acordada: consultar/actualizar el perfil actual, cambiar la contraseña, eliminar la cuenta, listar trusted devices y revocar un trusted device.
8. **BFF-08 — PortfolioApi:** exponer todos los endpoints de `PortfolioApi`: listar, consultar, valorar, crear, actualizar y eliminar portfolios.
9. **BFF-09 — AssetApi y PortfolioMarketDataApi:** exponer todos los endpoints de gestión/importación de activos y consulta de precios de mercado, conservando límites de tamaño y timeouts adecuados.
10. **BFF-10 — Integración frontend por flujo:** cambiar cada flujo para llamar al BFF y probarlo de extremo a extremo; no entregar tokens Tyche al JavaScript.
11. **Producción, fuera del MVP:** configurar VPS, Cloudflare/WAF, TLS, firewall del origen y la cadena real de proxies cuando se prepare el despliegue.

## Open Questions

Las siguientes preguntas se dejan abiertas intencionadamente para resolverlas durante las historias indicadas:

- **BFF-02 — Operaciones downstream iniciales:** qué operaciones de User Service y Portfolio necesitan los flujos frontend iniciales, para limitar los contratos de los clientes a lo necesario.
- **BFF-08 / BFF-09 — Allowlist:** alcance acordado: toda `PortfolioApi` en BFF-08 y toda `AssetApi` junto con `PortfolioMarketDataApi` en BFF-09, ya que el frontend utiliza todos sus endpoints. La allowlist BFF-07 de User también está implementada.
- **BFF-06 — Correlación:** si se añade correlación entre servicios y cómo hacerlo queda como mejora futura. La implementación actual no propaga correlation IDs; el manejo seguro de fallos está cubierto por el handler común y una prueba de integración de una ruta User.

VPS, Cloudflare/WAF y confianza en proxies externos se aplazan explícitamente hasta producción; no bloquean el desarrollo local del BFF.

Como evolución futura, fuera de BFF-03, se puede evaluar una cuota de rate limit de respaldo más permisiva para peticiones que incluyan metadatos de IP reenviada sin una credencial BFF válida. En ese caso se seguiría ignorando la IP reenviada y el fallback actual a `getRemoteAddr()` podría agrupar todas las llamadas que lleguen desde el BFF. La cuota y su alcance deben decidirse con datos de tráfico; esta posibilidad no forma parte de la implementación actual ni implica cambiar ahora las cuotas existentes.

### Inactividad de sesión y polling

Para la primera versión se usará la expiración por inactividad nativa de `HttpSession`, aceptando que las peticiones de polling asociadas a la sesión también cuentan como actividad. No se implementará detección de actividad humana ni un mecanismo de renovación basado en señales enviadas por el frontend. Los tiempos acordados se detallan abajo.

Como mejora futura, se podrá evaluar excluir las operaciones de polling de la renovación del plazo de inactividad. No basta con omitirlas de un interceptor: el contenedor sigue actualizando la actividad de `HttpSession`. Esta evolución requeriría registrar la última actividad relevante en el BFF y comprobar su vencimiento en todas las rutas protegidas, incluido el polling, manteniendo la expiración del contenedor como mecanismo de limpieza. Queda fuera del alcance actual de BFF-04 y deberá concretarse a partir de los endpoints reales.

## Decisiones acordadas para BFF-04 y BFF-05

Estas decisiones definen comportamiento pendiente de implementar, no funcionalidad ya disponible.

### Sesion y seguridad del navegador

- Usar Spring Security con `HttpSession`, sesiones en memoria y una sola instancia. Frontend y BFF bajo el mismo origen; proxy de Vite en desarrollo.
- Cookie `TYCHE_SESSION`: `HttpOnly=true`, `SameSite=Lax`, sin `Domain`, `Path=/` y sin `Max-Age`. Usar `Secure=true` en produccion; desactivarlo solo para desarrollo local con HTTP. Rotar el identificador tras autenticar correctamente para evitar session fixation.
- Expiracion nativa por inactividad de 30 minutos y duracion absoluta de 8 horas desde la autenticacion correcta, comprobada en cada peticion protegida. Ambos tiempos configurables. Renovar tokens no reinicia la duracion absoluta. El polling cuenta como actividad por ahora.
- Sesion ausente o vencida: 401 JSON en rutas protegidas, sin redireccion. La proteccion CSRF puede rechazar antes con 403 una peticion mutable sin token valido.
- Guardar el token CSRF en la sesion. Entregar token y nombre de cabecera mediante `GET /api/csrf` publico con `Cache-Control: no-store`. El frontend lo conserva solo en memoria y lo envia en `X-CSRF-TOKEN` para POST, PUT, PATCH y DELETE. Proteger tambien login y logout; obtener un nuevo token tras ambos. CSRF ausente o invalido: 403 JSON sin redireccion. CSRF no protege frente a XSS; access y refresh tokens Tyche permanecen exclusivamente en el BFF.
- Contar sesiones anonimas (incluidas las creadas para CSRF) y autenticadas mediante `ManagerBase.maxActiveSessions` de Tomcat, con limite por instancia configurable por `app.session.max-sessions=${BFF_SESSION_MAX_SESSIONS:1000}`. Al alcanzarlo, rechazar nuevas sesiones con 503 JSON, sin expulsar ni bloquear las existentes. Tomcat comprueba el total de sesiones antes de insertar, sin sincronizar toda la operacion; por tanto, creaciones simultaneas pueden superar temporalmente el limite configurado. Se acepta esta pequena carrera. No incorporar por ahora un limite por usuario. Configuracion de ejecucion en properties y variables de entorno, no en el POM; Kubernetes podra suministrar el valor por entorno.

### Errores de AuthApi

- Conservar status y cuerpo estructurado de User Service para errores 4xx válidos, incluidos sus códigos y descripciones públicos. No sustituir errores funcionales del microservicio por códigos BFF.
- Ocultar los cuerpos de errores upstream 5xx y devolver el error BFF genérico. Traducir fallos de conexión a 503 y timeouts a 504; usar 502 para otros fallos de integración no clasificables.
- Si refresh ya no encuentra autenticación BFF (por ejemplo, tras logout concurrente), responder 401 con el contrato JSON `BFF-001` y `Cache-Control: no-store`; no llamar a User Service sin refresh token.

### Revocacion de mejor esfuerzo y riesgos aceptados

- En logout y expiracion, intentar revocar en User Service enviando refresh y access token segun el contrato existente. Cerrar siempre la sesion local aunque falle la revocacion. En logout explicito, expirar tambien la cookie propia del BFF; no eliminar `trusted_device`.
- La revocacion al expirar usara ejecucion asincrona con capacidad y timeout acotados, sin llamadas HTTP bloqueantes desde el listener de destruccion. Evitar duplicar revocaciones entre caminos y concretar coordinacion con refresh concurrente en BFF-05. No se garantiza entrega duradera ni reintentos persistentes.
- **Riesgo residual aceptado:** una caida abrupta del proceso BFF o un fallo de revocacion puede dejar el refresh token valido en User Service hasta su TTL o revocacion posterior. Perder la sesion local NO revoca el token remoto. Si ese token hubiera sido sustraido, podria seguir utilizandose durante esa ventana. Es una limitacion de las sesiones en memoria, no una garantia de cierre remoto.
- Cerrar la pagina, cerrar el navegador o perder conectividad no equivale a logout ni garantiza notificar al BFF. Los navegadores pueden restaurar cookies de sesion. El frontend no sera responsable de garantizar revocacion al cerrar la pagina.
- Antes de produccion, revisar el TTL real del refresh y la aceptacion del riesgo. Garantizar revocacion tras una caida requeriria otro mecanismo, por ejemplo seguimiento persistente y reconciliacion; queda fuera del alcance actual.

### Detalles pendientes y mejoras futuras

- Antes del despliegue publico: configurar y verificar el rate limit del ingress/WAF para endpoints publicos que crean sesiones y asegurar que no exista una ruta directa al BFF que evite ese control.
- BFF-04: la ruta CSRF es `/api/csrf`; el limite nativo de sesiones de Tomcat y la carrera transitoria aceptada bajo concurrencia estan implementados.
- BFF-05 (`AuthApi`): endpoints y traducción de errores downstream de auth implementados. Queda la revocación asíncrona al expirar: conservar los tokens necesarios antes de descartarlos y concretar capacidad, timeout y manejo del rechazo de ejecución.
- BFF-06: el `ErrorHandler` común traduce fallos downstream y registra solo metadatos seguros. Una prueba de integración de una ruta User comprueba la traducción fuera de `AuthApi`, incluidos timeout, indisponibilidad y fallos genéricos. No incluye implementar ni propagar un correlation ID.
- Futuro, fuera del MVP: evaluar correlación de peticiones entre BFF, User Service y Portfolio cuando las necesidades de diagnóstico lo justifiquen. Se aplaza para evitar complejidad transversal sin una necesidad actual suficiente. No se fija todavía cabecera, formato ni mecanismo de propagación; valorar correlation ID o tracing distribuido al abordar esta mejora.
- BFF-07 (`UserApi`): allowlist implementada: `GET /api/user/me`, `PATCH /api/user/me`, `PATCH /api/user/me/password`, `DELETE /api/user/me`, `GET /api/user/me/trusted-devices` y `DELETE /api/user/me/trusted-devices/{deviceId}`. Las pruebas unitarias/de integración del controlador cubren contratos de respuesta, seguridad, cookies y fallos downstream. User Service conserva la validación de reglas de negocio de cuenta.
- Futuro: evaluar exclusion de polling del plazo de inactividad a partir de los endpoints reales, sin deteccion de actividad humana desde el frontend. Revisar almacenamiento y coordinacion antes de introducir varias replicas: un limite por instancia no es un limite global de Kubernetes.

### Defecto encontrado — identidad de petición y reemplazo de autenticación (pendiente)

- **Severidad: alta.** Una petición User admitida para la cuenta A puede solaparse con un login exitoso como B en la misma `HttpSession`. `login()` rota el ID y reemplaza la autenticación; después, `BffUserService` puede leer el bearer de B y ejecutar la operación sobre esa cuenta. En `DELETE /api/user/me` esto puede eliminar la cuenta B; también afecta a las demás operaciones de la allowlist User.
- `synchronized (session)` serializa los servicios, pero no vincula la autorización previa de los filtros con las credenciales seleccionadas bajo el lock. Borrar el token CSRF no revoca una petición que ya pasó la validación. No es la carrera transitoria de capacidad de sesiones aceptada en BFF-04.
- **Corrección requerida antes del merge:** preservar la identidad y la generación de autenticación con las que se admite la petición y, bajo el lock, rechazarla antes de llamar a User Service si ya no corresponden a la autenticación actual. La propuesta es cambiar la generación en cada login exitoso (incluso para la misma cuenta) y conservarla durante un refresh normal; el mecanismo concreto sigue pendiente de diseño e implementación.
- Añadir pruebas deterministas del solapamiento: una petición admitida antes del reemplazo no debe usar el bearer sucesor ni producir efectos sobre su cuenta; comprobar también un nuevo login de la misma cuenta y el refresh sin cambio de generación.
- Un correlation ID solo facilita diagnóstico; no vincula la petición a su identidad ni corrige la carrera. La correlación entre servicios sigue fuera del alcance de esta corrección.
- **Estado:** defecto confirmado mediante inspección del código; corrección y pruebas de regresión pendientes. BFF-07 tiene sus rutas implementadas, pero no debe considerarse listo para merge mientras persista este defecto.

### Defecto encontrado — logout bloqueado por I/O de Portfolio (pendiente)

- **Severidad: alta.** `BffPortfolioService` y `BffAssetServiceImpl` mantienen `synchronized (session)` durante llamadas HTTP a Portfolio Service. `logout()` y `refresh()` necesitan el mismo lock, por lo que una respuesta lenta retrasa los controles de sesión aunque User Service esté disponible. Además de las operaciones Portfolio, `importAssets` conserva el lock durante la llamada síncrona de Portfolio que espera la extracción y el procesamiento de IA; esta variante amplía el trabajo que puede bloquear el cierre de sesión respecto a la base del merge.
- PortfolioClient configura por defecto un timeout de lectura de 100 segundos, también aplicado a la respuesta de importación síncrona. La espera del lock no tiene timeout independiente y el timeout de lectura no es un límite global para logout, especialmente con otras peticiones compitiendo por la sesión. El navegador recibe la expiración de la cookie solo cuando logout responde.
- El impacto es un retraso dentro de la misma sesión, no evidencia de que la revocación falle después de completar logout. Cerrar la sesión o reiniciar el BFF no deshace una escritura ya confirmada ni una divulgación ya producida; tampoco garantiza cancelar una operación que el downstream ya haya recibido.
- **Corrección requerida antes del merge:** aislar el cierre de sesión del I/O de Portfolio, sin mantener ese lock durante la llamada remota y preservando las reglas de autorización de las peticiones en curso. Coordinar el diseño con la comprobación de identidad/generación pendiente para User y Portfolio; sacar la llamada del bloque sincronizado sin definir su interacción con login, refresh y logout no basta. El mecanismo concreto queda pendiente de diseño e implementación.
- Añadir pruebas concurrentes deterministas con una llamada Portfolio retenida: comprobar que logout puede invalidar localmente la sesión e iniciar la revocación sin esperar a liberar esa llamada; verificar también que las peticiones solapadas no usan credenciales sucesoras y definir/probar el comportamiento de las operaciones ya enviadas al downstream.
- **Estado:** defecto confirmado mediante inspección del código; corrección y pruebas de regresión pendientes. Es independiente del reemplazo de identidad, aunque ambos requieren coordinar el ciclo de vida de la sesión.

### Defecto encontrado — preview de importación eliminado antes del commit del batch (pendiente)

- **Severidad: media.** En `AssetServiceImpl.createBatchFromImportedAssets()` para `CREATE` con `importId`, `AssetCreateHelper.createBatch()` ejecuta `saveAllAndFlush()` y luego se elimina el resultado de importación de Redis antes de que termine la transacción y se confirme el commit. El flush no confirma la transacción.
- Si el commit falla, los activos se revierten en la base de datos, pero el preview ya fue eliminado de Redis. `retrieveImportedAssets()` no puede recuperarlo, aunque ambos almacenes vuelvan a estar disponibles.
- El caller que conserva el payload seleccionado puede volver a enviarlo. Si no lo conserva, necesita volver a subir el archivo; el procesamiento de IA no garantiza reproducir el mismo preview. El orden defectuoso ya existe en la API directa de Portfolio; el nuevo flujo BFF lo expone al navegador, pero no lo introduce.
- **Corrección a cargo de Portfolio:** conservar la recuperación del preview hasta que el commit del batch haya tenido éxito. Añadir una prueba de regresión determinista que fuerce el fallo del commit después del flush y compruebe que el lookup devuelve el preview original.
- **Estado:** defecto confirmado mediante inspección del orden transaccional; corrección y prueba de regresión pendientes.

### Defecto encontrado — handle de importación compartido entre previews aceptados (pendiente)

- **Severidad: media.** `importId` se deriva del nombre y contenido del archivo, y el resultado aceptado se guarda en Redis bajo una clave formada por `userId` e `importId`. Una nueva importación del mismo archivo por el mismo usuario puede sobrescribir el preview anterior bajo esa misma clave.
- Un `DISCARD` tardío o un `CREATE` exitoso de una pestaña anterior elimina la clave actual por `userId` e `importId`, sin identificar la instancia del preview al que se refería la acción. En `CREATE`, los assets enviados pueden corresponder al preview anterior mientras el borrado elimina el preview más nuevo. No hace falta que falle el commit para perder el lookup del preview más reciente.
- El aislamiento por `userId` evita que la acción cruce cuentas, pero no distingue intentos concurrentes de una misma cuenta. El comportamiento existe en la API directa de Portfolio; el nuevo workflow BFF lo expone al navegador, pero no lo introduce.
- **Corrección a cargo de Portfolio:** dar un handle distinto a cada intento/preview aceptado y hacer que lookup y cleanup operen sobre esa instancia. La caché de extracción por contenido puede seguir separada. Añadir pruebas concurrentes deterministas para una reimportación y un `DISCARD`/`CREATE` tardío.
- **Estado:** defecto confirmado mediante inspección de la identidad y el ciclo de vida de la clave; corrección y pruebas pendientes.

### Defecto encontrado — escrituras desde formularios de una sesión anterior (pendiente)

- **Severidad: media.** Una pestaña puede conservar un formulario abierto tras iniciar sesión como otra cuenta en el mismo navegador. Las cookies son compartidas entre pestañas; si se envía entonces `PATCH /api/user/me` para cambiar el username o `POST /api/portfolio/me` para crear un portfolio, el BFF ejecuta la operación con la sesión vigente, no con la identidad bajo la que se abrió el formulario. La creación no incluye un `portfolioId` previo cuya propiedad pueda detectar el cambio.
- También puede ocurrir si una petición recibe 401 y `apiFetch` la refresca y repite después de que la sesión del navegador haya cambiado. La autorización del principal actual puede ser correcta y, aun así, no coincidir con la intención de la pestaña obsoleta. Las comprobaciones de username, cuota y nombre se ejecutarían contra la cuenta vigente.
- Esto es distinto de la carrera de petición ya admitida antes del reemplazo de autenticación documentada arriba: aquí la petición puede comenzar después del login nuevo, por lo que la comprobación de generación por sí sola no acredita qué cuenta tenía en mente el formulario.
- **Dirección para diseñar más adelante:** añadir una precondición de identidad esperada a las escrituras afectadas y validarla en el BFF contra la identidad de la sesión que autoriza esa petición; rechazar el desajuste antes de llamar a User Service o Portfolio Service. El valor enviado por el navegador solo es una precondición, nunca una credencial ni una fuente de autorización. El frontend puede además avisar a otras pestañas y cerrar formularios obsoletos como mejora de UX, pero eso no sustituye la comprobación del servidor.
- Añadir pruebas de integración que mantengan abierto un formulario de A, cambien la sesión a B y comprueben que username update y portfolio creation se rechazan; cubrir también el replay tras 401/refresh con cambio de identidad.
- **Estado:** riesgo confirmado mediante inspección del flujo actual de cookies, login, `apiFetch` y endpoints; solución y pruebas pendientes. No se encontró una precondición de identidad esperada en estos contratos.
