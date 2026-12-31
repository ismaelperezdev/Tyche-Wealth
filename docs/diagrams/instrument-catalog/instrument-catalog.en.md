# Instrument catalog: search, selection, and asset creation

[English spike](../../spikes/instrument-catalog/instrument-catalog-spike.en.md) · [Diagrama en español](instrument-catalog.es.md)

```mermaid
flowchart TD
    subgraph LOAD["1 · Load the catalog in Market Data Service"]
        TD["Twelve Data: /stocks and /etfs"] --> SYNC["MDS: initial load and periodic refresh"]
        FF["Frankfurter: /v2/currencies · crypto only, no pairs"] --> SYNC
        SYNC -->|Upsert by source and source key| DB[("PostgreSQL: instrument catalog")]
    end

    subgraph PICK["2 · Search for and select an instrument"]
        FIND["Enter a name or symbol"] -->|Frontend → BFF → Portfolio → MDS| LOCAL["Search the local catalog"]
        DB -->|Read| LOCAL
        LOCAL --> MATCH{"Is there a suitable result?"}
        MATCH -->|Yes: select it| ID["Local instrument ID"]
        MATCH -->|No: click Search OpenFIGI| FIGI["MDS queries OpenFIGI without saving results"]
        FIGI --> FOUND{"Did the user select a result?"}
        FOUND -->|Yes| SAVE["MDS verifies and stores or reuses the instrument"]
        SAVE -->|Upsert OpenFIGI entry| DB
        SAVE -->|Return local ID| ID
        FOUND -->|No| STOP["No asset is created"]
    end

    subgraph CREATE["3 · Create or edit the position"]
        ID --> FORM["User enters quantity, average price, and currency"]
        FORM -->|"POST via BFF: ID and position data"| PORT["Portfolio checks ownership and resolves the ID in MDS"]
        PORT -->|Name, symbol, and type from the catalog| ASSET[("Portfolio: saved asset")]
        EDIT["PATCH via BFF: position data only"] -->|Instrument stays the same| ASSET
    end

    subgraph IMPORT["Later · Adapt the import flow"]
        PREVIEW["Preview: extracted symbol and name"] --> SUGGEST["Preselect the best local match, even if approximate"]
        SUGGEST --> REVIEW["Review the suggestion; leave unmatched rows unselected"]
        REVIEW -.->|To change or resolve a row| FIND
        REVIEW -->|Confirm the selected rows| BATCH["Future batch: instrument IDs and position data"]
        BATCH -->|Portfolio resolves IDs and validates the batch| ASSET
    end
```

Browser-initiated searches, OpenFIGI selections, and ID resolution follow **Frontend → BFF → Portfolio → MDS**. The BFF never calls MDS directly. Saving an OpenFIGI selection only updates the catalog: if the user cancels the form, the instrument stays available, but no position is created.

The first delivery **leaves the current batch unchanged**. The import block shows the agreed follow-up. The catalog does not read or change prices, price history, or valuation.
