# Catálogo de instrumentos: búsqueda, selección y alta

[Spike en español](../../spikes/instrument-catalog/instrument-catalog-spike.es.md) · [English diagram](instrument-catalog.en.md)

```mermaid
flowchart TD
    subgraph LOAD["1 · Carga del catálogo en Market Data Service"]
        TD["Twelve Data: /stocks y /etfs"] --> SYNC["MDS: carga inicial y refresco periódico"]
        FF["Frankfurter: /v2/currencies · solo cripto, sin pares"] --> SYNC
        SYNC -->|Upsert por fuente y clave de origen| DB[("PostgreSQL: catálogo de instrumentos")]
    end

    subgraph PICK["2 · Buscar y seleccionar un instrumento"]
        FIND["Escribir nombre o símbolo"] -->|Frontend → BFF → Portfolio → MDS| LOCAL["Buscar en el catálogo local"]
        DB -->|Lectura| LOCAL
        LOCAL --> MATCH{"¿Hay un resultado útil?"}
        MATCH -->|Sí: seleccionarlo| ID["ID local del instrumento"]
        MATCH -->|No: pulsar «Buscar en OpenFIGI»| FIGI["MDS consulta OpenFIGI · sin guardar resultados"]
        FIGI --> FOUND{"¿Se selecciona un resultado?"}
        FOUND -->|Sí| SAVE["MDS verifica y guarda o reutiliza el instrumento"]
        SAVE -->|Upsert de OpenFIGI| DB
        SAVE -->|Devuelve ID local| ID
        FOUND -->|No| STOP["No se crea ningún activo"]
    end

    subgraph CREATE["3 · Crear o editar la posición"]
        ID --> FORM["Usuario indica cantidad, precio medio y moneda"]
        FORM -->|"POST por BFF: ID y datos de posición"| PORT["Portfolio valida la cartera y resuelve el ID en MDS"]
        PORT -->|Nombre, símbolo y tipo del catálogo| ASSET[("Portfolio: activo guardado")]
        EDIT["PATCH por BFF: solo datos de posición"] -->|No cambia el instrumento| ASSET
    end

    subgraph IMPORT["Después · Adaptación del import"]
        PREVIEW["Preview: símbolo y nombre extraídos"] --> SUGGEST["Preseleccionar la mejor coincidencia local, incluso aproximada"]
        SUGGEST --> REVIEW["Revisar la sugerencia; sin coincidencia, dejar la fila sin selección"]
        REVIEW -.->|Para cambiar o resolver una fila| FIND
        REVIEW -->|Confirmar las filas seleccionadas| BATCH["Batch futuro: IDs de instrumento y datos de posición"]
        BATCH -->|Portfolio resuelve los IDs y aplica sus validaciones| ASSET
    end
```

Las lecturas, la selección en OpenFIGI y la resolución del ID pasan por **Frontend → BFF → Portfolio → MDS** cuando se originan en el navegador; el BFF no llama a MDS directamente. Guardar un resultado de OpenFIGI solo modifica el catálogo: si se cancela el formulario, el instrumento queda disponible, pero no se crea una posición.

La primera entrega **no cambia el batch actual**. El bloque de importación representa el flujo acordado para después. El catálogo no consulta ni modifica precios, históricos ni valoración.
