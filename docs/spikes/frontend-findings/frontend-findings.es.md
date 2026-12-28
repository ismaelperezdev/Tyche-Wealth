# Frontend: hallazgos y defectos observados

English version: [frontend-findings.en.md](frontend-findings.en.md).

## Propósito y alcance

Documento acumulativo para registrar defectos, inconsistencias y riesgos de UX/arquitectura observados en el frontend, junto con posibles direcciones de solución y preguntas pendientes. Cada hallazgo puede investigarse y decidirse por separado; incluir una propuesta aquí no significa que esté aprobada ni implementada.

## Hallazgos identificados

### Selección de instrumentos al crear un asset

**Estado: propuesta pendiente de decisión.**

#### Problema observado

- El formulario `CreateAssetForm` solicita `name`, `symbol`, `assetType` y `currency` como entradas editables.
- `AssetCreateRequestDto` valida presencia, longitud y enumeraciones, pero no verifica que nombre, símbolo, tipo, moneda y mercado correspondan a un instrumento real.
- Esto permite errores de escritura y símbolos ambiguos, y el usuario puede seleccionar un instrumento que no tenga datos de mercado disponibles.

#### Dirección propuesta

Evitar que una persona tenga que escribir manualmente el nombre y el símbolo de mercado (y, si el catálogo aporta un dato fiable, su tipo). La persona debería poder escribir un nombre o símbolo como búsqueda, revisar opciones identificadas y seleccionar el instrumento correcto.

- El frontend solicita coincidencias a una API del backend/BFF y muestra opciones distinguibles —por ejemplo, nombre, símbolo y mercado/bolsa cuando estén disponibles—.
- Nombre y símbolo proceden del resultado seleccionado y quedan vinculados a una identidad estable cuando la fuente la ofrezca.
- El tipo se deriva si la fuente lo informa y existe un mapeo inequívoco a `AssetTypeEnum`. Si falta o es ambiguo, se debe acordar si preguntar o bloquear; no inferirlo silenciosamente.
- La moneda del instrumento se usa si está disponible y Tyche la soporta. No se sustituye automáticamente por la moneda base del portfolio.
- `quantity` y `averagePrice` siguen siendo datos de posición introducidos por el usuario.
- El backend mantiene la autoridad y valida la selección; el navegador no puede modificarla para presentar otro símbolo/nombre.

#### Estado actual relevante

- El BFF dispone de lecturas de precios actuales e históricos, pero no se ha encontrado un endpoint de búsqueda de instrumentos para el frontend.
- El catálogo `market_symbols` de Market Data Service registra símbolos activos que se siguen por la existencia de activos en portfolios. No equivale por sí mismo a un catálogo de búsqueda general ni aporta necesariamente nombre, mercado/bolsa, tipo o moneda.
- La dirección ya documentada es que el navegador entre por el BFF/Portfolio y que Market Data Service no se exponga directamente al frontend. Véase [Historial de precios de mercado](../market-data-price-history/market-data-price-history-spike.es.md).

#### Alternativas y trade-offs

1. **Texto libre actual:** simple y compatible con activos manuales, pero permite errores, símbolos ambiguos y activos sin datos de mercado.
2. **Autocompletado desde una API (propuesta):** mejora identidad y guía al usuario, pero añade integración, latencia, cobertura, límites y posibles restricciones de licencia.
3. **Catálogo propio completo:** mayor control, pero requiere ingestión y mantenimiento; su coste no se justifica hasta demostrar esa necesidad.

#### Preguntas pendientes

- Qué proveedor/fuente ofrece búsqueda, qué mercados cubre y qué condiciones de licencia aplican.
- Cuál es la identidad canónica: símbolo por sí solo o combinación con exchange/market y un ID estable.
- Si nombre, tipo y moneda se entregan de forma suficiente y cómo se mapean al dominio Tyche.
- Qué hacer con instrumentos no encontrados, monedas no soportadas, activos privados, efectivo, instrumentos deslistados y símbolos manuales.
- Si la creación debe aceptar un ID de instrumento seleccionado y qué servicio valida ese ID.
- Si importación de assets debe reutilizar la misma resolución o conservar un flujo distinto de revisión de candidatos.

#### Criterios para cerrar este hallazgo

- Seleccionar una fuente y confirmar cobertura, límites y uso permitido.
- Acordar contratos de búsqueda/selección con identidad inequívoca y validación backend.
- Acordar qué ocurre cuando no hay coincidencia o faltan tipo/moneda.
- Probar que una búsqueda por nombre distingue resultados de mercados distintos.
- Definir integración con creación manual e importación sin datos ficticios ni credenciales del proveedor en el navegador.

### Métricas de valoración de portfolio y assets

**Estado: hallazgo confirmado; semántica y contrato ampliado pendientes.**

#### Problema observado

- La respuesta actual de valoración del portfolio incluye `baseCurrency` y puntos con `unrealizedProfitLoss`, `acquisitionCost`, timestamps, observaciones de precio y FX. No devuelve el valor bruto de mercado total del portfolio.
- `AssetResponse` devuelve cantidad y `averagePrice`, pero no una cotización reciente ni valor de mercado o P/L por asset. El endpoint de últimas cotizaciones sí expone `marketPrice` y `capturedAt`, pero eso no constituye una valoración agregada en moneda base.
- Por tanto, la interfaz no puede mostrar de forma autoritativa el valor total actual del portfolio ni P/L por asset desde `AssetResponse`. Calcular sumas/conversiones en el navegador duplicaría reglas y podría presentar cifras inconsistentes cuando falten o estén obsoletos precios/FX.

#### Métricas a considerar

- **Valor de mercado total del portfolio:** importe actual de las posiciones en `baseCurrency`, con timestamp/actualidad y tratamiento explícito de cotizaciones o FX ausentes/obsoletos.
- **Portfolio P/L porcentual:** el spike de valoración existente ya registra la decisión de derivar `unrealizedProfitLoss / acquisitionCost` en frontend para cada punto; si el coste es cero, el porcentaje no está definido. Antes de cambiarlo, confirmar que esa decisión sigue vigente y que se mantiene la misma convención para la cifra actual/card resumen.
- **Por asset:** cotización observada y timestamp, valor de mercado y ganancia/pérdida no realizada absoluta y porcentual, si la UX lo necesita. El porcentaje por asset requiere definir el denominador y manejar coste cero.

#### Dirección propuesta

No hace falta asumir que cada métrica debe persistirse como columna. El backend dueño de Portfolio puede componer la respuesta actual usando cantidades/posiciones, cotizaciones MDS y FX, y devolver campos calculados junto con moneda y timestamps. Mantener el frontend como consumidor/formateador y no como motor de valoración. La persistencia solo se justifica si se necesita conservar snapshots históricos, no para calcular una respuesta actual.

Acordar si conviene ampliar la respuesta de valoración existente o crear un contrato de resumen/valoración actual para portfolio y assets. La respuesta debe hacer visible qué activos no pudieron valorarse y la antigüedad de cada observación; no asumir que dato ausente equivale a cero ni ocultar cotizaciones obsoletas.

#### Preguntas pendientes

- Qué significa exactamente «valor total»: mercado de posiciones activas en este instante, y cómo se tratan efectivo, activos sin precio, mercados cerrados y cotizaciones viejas.
- Si el backend debe entregar métricas agregadas y por asset en un endpoint, o si se separan por responsabilidades/cadencia de actualización.
- Qué moneda y timestamp se presentan por valor y cómo se reporta la fecha FX aplicada.
- Si se conserva el cálculo frontend de porcentaje acordado en `portfolio-market-valuation-spike`, o se incluye el porcentaje en la respuesta para centralizar la regla; definir el comportamiento de coste cero.
- Qué política de datos parciales se usa: fallo completo, total parcial claramente rotulado o valor no disponible.

#### Criterios para cerrar este hallazgo

- Aprobar definiciones y denominadores de valor/P&L (portfolio y asset), incluyendo cero y datos ausentes.
- Acordar contrato backend con importes decimales, moneda, timestamp de precio y fecha FX relevantes.
- Probar que la UI diferencia precio/coste, valor de mercado/P&L y dato fresco/obsoleto/no disponible sin derivar cifras financieras por su cuenta.

### La valoración histórica falla por un asset sin checkpoint inicial

**Estado: defecto reproducido; propuesta pendiente de implementación.**

#### Comportamiento observado

- Al añadir un segundo asset (por ejemplo, `MSFT`) a un portfolio existente, la valoración falla con `Market price missing symbol=MSFT useLatestPrice=false useEndCheckpoint=false` si no hay checkpoint capturado en o antes del primer punto donde ese asset tiene posición.
- Si después se borra el asset, `All` sigue intentando valorar el periodo histórico durante el que estuvo activo. El soft delete conserva correctamente esa trazabilidad, pero no resuelve el hueco; checkpoints capturados más tarde tampoco reparan el punto pasado. Por eso el gráfico puede seguir fallando incluso después del borrado.

#### Propuesta principal

Iniciar la contribución histórica de cada asset en su primer checkpoint real disponible. No valorar ni inventar puntos anteriores a esa observación, no hacer una llamada al proveedor por cada alta y no dejar que la falta de historia de un asset tumbe la valoración de los demás.

#### Decisiones pendientes

- Cómo agregar una serie cuando los assets empiezan a tener precios en fechas distintas y cómo identificar el tramo/total parcial.
- Cómo mostrar que un asset aún no tiene checkpoint y desde qué fecha contribuye.
- Mantener la falta de FX como un caso separado; no resolverla con valores inventados.
### Gestión de trusted devices: cooldown y posibles diferencias entre clientes

**Estado: fricción observada; causa del comportamiento con varios clientes pendiente de investigar.**

#### Comportamiento observado

- El flujo de verificación de dispositivo no reconocido limita el envío del email de verificación con un cooldown de **24 horas** (`AuthLoginHelper.LOGIN_DEVICE_EMAIL_COOLDOWN`).
- El cooldown se guarda en Redis bajo una clave asociada al `userId`, por lo que frontend y Postman pueden compartirlo; una solicitud desde un cliente puede impedir que el otro vuelva a enviar el email durante el periodo.
- Se ha observado un comportamiento que parece inconsistente al probar desde frontend y Postman. No se ha confirmado si es un bug o el efecto esperado del cooldown compartido.

#### Impacto y preguntas pendientes

- El usuario puede quedarse sin una opción clara para recuperar o volver a enviar la verificación cuando el primer email no llega o se prueba desde otro cliente.
- Investigar si el cooldown se activa con el intento, con la entrega efectiva o con el resultado del proveedor de email, y cuándo se elimina ante errores.
- Reproducir con el mismo usuario desde frontend y Postman, comprobando clave/TTL en Redis, estados de dispositivo confiable, respuestas HTTP y logs; no exponer tokens ni datos sensibles.
- Decidir si el límite debe seguir siendo por usuario o separar entornos/clientes, y qué feedback debe mostrar el frontend mientras está activo.

#### Dirección de UX pendiente

Mostrar un mensaje explícito de que el reenvío está limitado temporalmente, sin sugerir que se envió un correo cuando el cooldown lo impidió. No debilitar el control antiabuso sin acordar impacto de seguridad.

#### Información insuficiente en la lista de trusted devices

**Estado: limitación de UX ya detectada; confirmada y más evidente al integrar la vista frontend.**

La necesidad de mejorar la información disponible sobre dispositivos de confianza ya se había identificado. Al conectar la UI con el contrato real quedó más clara: `TrustedDeviceResponse` solo expone `id`, `createdAt`, `lastUsedAt` y `expiresAt`; la lista no ofrece nombre del dispositivo, navegador/plataforma, ubicación/IP ni una marca que permita reconocer el dispositivo actual. Por tanto, la interfaz solo puede enumerar metadatos temporales y un identificador, y no debería inventar identidad ni afirmar cuál es el dispositivo actual.

La acción de borrar/revocar cada fila tampoco tiene contexto suficiente para que el usuario elija con confianza qué dispositivo revocar. Esto es especialmente incómodo junto con el cooldown de verificación de 24 horas documentado arriba: perder confianza en un dispositivo o revocarlo puede complicar el acceso, y actualmente la pantalla no ayuda a distinguirlo.

**Pendiente de investigar/diseñar:** qué metadatos seguros y estables puede proporcionar el backend (por ejemplo, etiqueta de dispositivo derivada en el servidor y señal explícita de dispositivo actual), qué datos deben evitarse por privacidad, y cómo confirmar la revocación. No exponer tokens, huellas sensibles ni datos inferidos por el navegador. Acordar también el comportamiento y la recuperación tras revocar el dispositivo actual.
### Exportación de datos de portfolios

**Estado: idea para una historia futura; alcance y contrato pendientes.**

No se encontraron endpoints de exportación en Portfolio Service/BFF ni una función de exportación en el frontend inspeccionado. Se considera una capacidad útil para que el usuario conserve una copia de sus datos o los analice fuera de Tyche Wealth.

**Dirección inicial a evaluar:** exportación de un portfolio como CSV generado por backend, con datos del portfolio y sus activos —por ejemplo, nombre, símbolo, tipo, moneda, cantidad y precio medio de compra—. El BFF/Portfolio debe autorizar la descarga según la sesión y propiedad del usuario; el frontend no debe reconstruir el archivo financiero a partir de datos parciales. Si se incluyen precios o valoraciones, definir moneda, timestamp y tratamiento de datos ausentes/obsoletos. La salida CSV debe protegerse contra fórmulas inyectables en valores controlados por usuario.

**Preguntas pendientes:** exportar un portfolio o todos; formato y campos; incluir o no historial/valoraciones; límites de tamaño y paginación; nombre y tipo MIME del archivo; y controles de privacidad. CSV es una opción candidata para el MVP, no una decisión aprobada. Dejar exportaciones de todos los portfolios y formatos adicionales para evaluar tras validar la necesidad.
### Foto de perfil por usuario

**Estado: idea para una historia futura; alcance y almacenamiento pendientes.**

El frontend actual muestra la inicial del username como avatar. No se encontró un campo de imagen en el contrato actual de usuario ni un endpoint de carga/gestión de fotos. Se propone evaluar que cada usuario pueda añadir o cambiar su foto de perfil, conservando la inicial como fallback cuando no haya imagen disponible.

La implementación debería definir primero el contrato y el almacenamiento del lado backend; no guardar imágenes como base64 en el perfil ni confiar en URLs arbitrarias del navegador sin validar. Acordar tipos/formato y tamaño máximo, autorización de carga/cambio/borrado, validación y tratamiento de contenido, privacidad, entrega/caché y fallback en UI. No forma parte de la historia actual de exportación ni de la gestión básica de usuario.## Cómo añadir nuevos hallazgos

Añadir cada tema como subsección independiente de `Hallazgos identificados`, indicando el comportamiento observado, evidencia/rutas, impacto, posible dirección, estado y preguntas abiertas. Mantener las propuestas como propuestas hasta que se tome una decisión explícita.