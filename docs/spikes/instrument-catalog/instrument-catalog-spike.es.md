# Spike: Catálogo de instrumentos y alta de activos desde Portfolio

English version: [instrument-catalog-spike.en.md](instrument-catalog-spike.en.md).

[Diagrama del flujo](../../diagrams/instrument-catalog/instrument-catalog.es.md).

**Estado:** diseño funcional acordado. La adaptación del import se define aquí y se entregará después del alta individual.

## Objetivo y alcance

Sustituir la escritura manual de nombre y símbolo en el alta habitual de activos por búsqueda y selección de un instrumento. El catálogo identifica instrumentos, no ofrece precios, históricos ni valoración. Para cripto buscamos la moneda (`BTC`), no el par (`BTC/EUR`). Este spike desarrolla el hallazgo de [selección de instrumentos](../frontend-findings/frontend-findings.es.md).

## Punto de partida

- `CreateAssetForm` pide nombre, símbolo, tipo, moneda, cantidad y precio medio. `AssetServiceImpl.create()` recibe `AssetCreateRequestDto`, comprueba propiedad, límite y conflictos por nombre y símbolo y delega la persistencia a `AssetCreateHelper`. No resuelve un instrumento de referencia.
- `TwelveDataApiClient` y `FrankfurterApiClient` ya existen en Market Data Service (MDS); el segundo usa `/v2/rates`. Añadir lecturas de catálogo no requiere un cliente HTTP nuevo para estos proveedores.
- `market_symbols` representa los símbolos activos que se siguen para precios, no un catálogo general. Portfolio, eventos y lecturas de precios trabajan hoy con símbolos; elegir una bolsa en el catálogo no cambia esa identidad en la cadena de precios.

## Catálogo en Market Data Service

| Fuente | Endpoint | Alcance inicial |
| --- | --- | --- |
| Twelve Data | [`/stocks` y `/etfs`](https://twelvedata.com/docs/asset-catalogs) | Acciones y ETFs. Mapear solo tipos reconocidos: `/stocks` también devuelve otros tipos de instrumento. |
| Frankfurter | [`/v2/currencies`](https://frankfurter.dev/) | Entradas `type=crypto`, con código y nombre. No generar pares ni tratar el propio código cripto como moneda de cotización. |
| OpenFIGI | [`POST /v3/search`](https://www.openfigi.com/api/documentation) | Búsqueda explícita si no hay resultados locales o ninguno sirve. Persistir solo una selección confirmada, verificada por el backend. |

- Tabla propia en PostgreSQL, separada de `market_symbols`. Modelo mínimo: ID local, `source`, clave de origen, símbolo, nombre y tipo; guardar bolsa/MIC y moneda de cotización cuando se conozcan. Un FIGI representa la identidad devuelta por OpenFIGI, no una prueba de cotización ni un MIC. No deducir moneda a partir de la bolsa ni del portfolio.
- Para la ingesta, identificar por fuente y clave de origen: código para Frankfurter, FIGI para OpenFIGI y símbolo más mercado para Twelve Data, salvo que se confirme un identificador de registro más fiable. Distinguir listados con el mismo ticker y no fusionar fuentes por ticker. Si no se puede identificar de forma inequívoca un registro, no sobrescribir otro. Resolver duplicados entre `/stocks` y `/etfs` por identidad del listado, no por el endpoint de descarga.
- Carga inicial repetible y refresco periódico configurable (referencia: unas dos semanas). Aplicar upsert preservando el ID local; una descarga parcial o fallida no debe sustituir ni vaciar el catálogo. Primera versión sin borrado automático. Si se añade retirada de resultados, limitarla a la fuente y el alcance de una carga completa y exitosa; no eliminar registros confirmados de otras fuentes.
- La búsqueda normal usa solo la BD y devuelve un número acotado de resultados por nombre o símbolo. OpenFIGI se ofrece como acción explícita («Buscar fuera del catálogo»), no por pulsación. MDS verifica la referencia externa antes de guardar el resultado; no acepta un ticker/nombre arbitrario del navegador como si fuera de OpenFIGI.
- Twelve Data es la fuente de desarrollo elegida. Antes de abrir la aplicación a terceros, verificar permisos de almacenamiento y visualización del catálogo, además de cobertura y cuota del plan. Verificar los términos aplicables de cada fuente, no solo el acceso al endpoint.

## Búsqueda y selección

El recorrido acordado es **frontend → BFF → Portfolio → MDS**. Ni el frontend ni el BFF llaman directamente a MDS. Portfolio expone dos lecturas autenticadas sin `portfolioId`: una búsqueda de la BD por nombre o símbolo mientras se escribe (con una breve espera y resultados acotados), y otra para el botón «Buscar en OpenFIGI» si las coincidencias locales no sirven. OpenFIGI no es un fallback automático. Portfolio reutiliza `MarketDataClient`; el BFF usa `PortfolioClient`.

Buscar no escribe. Al seleccionar un resultado de OpenFIGI, una operación aparte recorre la misma cadena: MDS verifica la referencia, guarda o reutiliza el registro por fuente y clave de origen y devuelve el ID local. A partir de ahí el flujo es idéntico al de un resultado de la BD. Si se cancela el formulario, el instrumento queda en el catálogo, pero no se crea un activo.

## Cómo cambia Portfolio

- **`POST` individual:** cambiar directamente el contrato vigente. Recibe `instrumentId`, cantidad, precio medio y **la moneda elegida por el usuario** para ese precio medio. La moneda del catálogo, si existe, es informativa. Portfolio valida la propiedad, resuelve el ID en MDS y toma de allí el nombre, símbolo y tipo, sin aceptar esos datos como texto libre. Si no se encuentra el instrumento en ninguna fuente, no se crea el activo.
- **`PATCH` individual:** quitar nombre y símbolo de la request. No acepta reemplazar el instrumento ni cambiar su tipo; solo edita datos de la posición. Corregir una selección equivocada queda fuera de esta entrega.
- Cambiar los contratos individuales del tirón en BFF, Portfolio, clientes y frontend, sin compatibilidad temporal ni alta manual alternativa. **El batch conserva el contrato actual**: hoy usa `AssetCreateRequestDto` por fila, así que hay que desacoplarlo del nuevo contrato individual si es necesario, sin cambiar su payload ni su comportamiento.
- Portfolio conserva las validaciones de propiedad, límites, duplicados y datos de posición. Resolver en MDS antes de abrir la transacción de escritura, manteniendo las garantías de persistencia del alta. Guardar los datos resueltos en la posición; decidir en el diseño técnico si registrar además la referencia del catálogo en `AssetEntity`. No vincular activos existentes por ticker ni reescribir posiciones al refrescar el catálogo.
- **Fuera de alcance:** soportar varias posiciones con el mismo símbolo, redefinir la identidad de mercado o cambiar precios, históricos, valoración, eventos o la unicidad actual en Portfolio. Distinguir registros durante la ingesta protege el catálogo, no añade ese soporte en Portfolio. La presencia de `BTC` u otro símbolo en el catálogo no promete cobertura de precios.

## Importación: decisión para una entrega posterior

Hoy `AssetServiceImpl.importAssets()` devuelve candidatos extraídos y guarda el preview en Redis; el batch `CREATE` persiste las filas enviadas y `DISCARD` descarta el preview. Esto se mantiene en la primera entrega.

1. Buscar en el catálogo por símbolo o nombre extraídos y **preseleccionar la mejor coincidencia disponible aunque sea aproximada**. Preferir un símbolo exacto a una coincidencia por nombre, mostrar la selección y distinguir las aproximadas. Si no hay ninguna coincidencia, dejar la fila sin selección.
2. El usuario puede cambiar la sugerencia con el mismo buscador del alta individual. OpenFIGI sigue siendo una acción explícita: no se consulta por cada fila automáticamente. Si selecciona un resultado externo, se guarda primero en el catálogo y se usa su ID local.
3. Preseleccionar no crea activos. Al confirmar, el batch envía las filas elegidas con sus IDs de instrumento y datos de posición; Portfolio vuelve a resolver los IDs y aplica las reglas de creación. El formato final del batch y si confirmar cierra el preview completo o permite seguir revisando filas quedan para esa entrega. Los defectos de recuperación del preview del [spike BFF](../gateway-bff/gateway-bff-spike.es.md) siguen siendo independientes.

## Entregas y comprobaciones

1. **MDS:** tabla, carga de las tres lecturas de catálogo y búsqueda local. Probar reejecución, fallos parciales, mapeo de tipos y cripto sin pares.
2. **Portfolio/BFF/frontend:** búsqueda autenticada, selección de OpenFIGI y alta individual por ID. Probar que buscar no escribe, que seleccionar dos veces no duplica, que los refrescos no borran resultados de otras fuentes, que se usa la moneda enviada y que `PATCH` no cambia el instrumento. Cubrir propiedad, ID inexistente y compatibilidad del batch actual.
3. **Importación (posterior):** preselección exacta o aproximada, fila sin coincidencias, cambio mediante el buscador y creación solo al confirmar.
