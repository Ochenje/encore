CREATE TABLE IF NOT EXISTS films (
    film_id     INTEGER PRIMARY KEY AUTOINCREMENT,
    title       TEXT    NOT NULL,
    year        INTEGER NOT NULL CHECK (year > 0),
    description TEXT,
    created_at  TEXT    NOT NULL
);
