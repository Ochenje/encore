# Entity Relationship Diagram

```mermaid
erDiagram
    films ||--o{ film_genres : "has"
    genres ||--o{ film_genres : "applies to"
    films ||--o{ screenings : "is shown in"

    films {
        INTEGER film_id PK "AUTOINCREMENT"
        TEXT title "NOT NULL"
        INTEGER year "NOT NULL, CHECK year > 0"
        TEXT description "nullable"
        TEXT created_at "NOT NULL"
    }

    genres {
        INTEGER genre_id PK "AUTOINCREMENT"
        TEXT name UK "NOT NULL, UNIQUE"
    }

    film_genres {
        INTEGER film_id PK, FK "ON DELETE CASCADE"
        INTEGER genre_id PK, FK "ON DELETE CASCADE"
    }

    screenings {
        INTEGER screening_id PK "AUTOINCREMENT"
        INTEGER film_id FK "NOT NULL, ON DELETE CASCADE"
        TEXT venue "NOT NULL"
        TEXT screening_time "NOT NULL"
    }
```

## Design notes

- **film_genres is a link table.** A film has many genres and a genre covers many films, so the pair (film_id, genre_id) is the primary key. This also stops the same genre being assigned to a film twice.
- **ON DELETE CASCADE** removes a film's screenings and genre links when the film is deleted, so no orphan rows remain. SQLite only enforces this when `PRAGMA foreign_keys = ON` is set.
- **Dates are TEXT.** SQLite has no date type, so timestamps are stored as ISO 8601 text (for example 2025-10-03T19:30:00Z), which sorts correctly.
- **genres.name is UNIQUE**, so a duplicate genre is rejected by the database as well as by the service.