# Final Cut: Marquee Film Screening REST API

## Project Overview

Marquee is a Java REST API for managing films, genres and film screenings. Final Cut is the next stage of the project: it makes the API safe to hand to outside users such as a local cinema or a film festival.

The API uses standard HTTP methods (GET, POST, PUT, DELETE), standard status codes and JSON. It has a layered architecture: domain models, repositories, services and HTTP handlers.

## What Final Cut Adds

- **Safe queries.** Every query uses parameterised statements, so user input is always treated as data and never as SQL. Tests send `'; DROP TABLE films;--` through filters and request bodies and check that nothing is dropped.
- **Transactions.** Operations that write to several tables are all-or-nothing: deleting a film, deleting a genre, and creating a film together with its genres. Rollback tests prove that a failure part-way leaves no partial data.
- **Create a film with genres.** `POST /films` accepts an optional `genre_ids` list (see `API.md`).
- **Decision records.** The reasons behind our choices are in `docs/adr/`.
- **Retro notes.** The Marquee retro and our action items are in `docs/retro/marquee-retro.md`.

Schema migrations, structured request logging, safe 500 responses and a CI pipeline are also part of Final Cut. Their setup steps are under "Final Cut Setup Notes" below.

## Technologies

- Java 25
- Apache Maven
- SQLite and the SQLite JDBC driver
- Gson for JSON
- JUnit 5 for automated tests
- Java built-in HTTP server

## Prerequisites

- Java Development Kit (JDK) 25 or later
- Apache Maven 3.9 or later
- Git

Check your installations:

```bash
java -version
mvn -version
git --version
```

## Getting the Project

```bash
git clone https://gitea.kood.tech/effiewachara/final-cut.git
cd final-cut
```

## Quick Start (from a fresh clone)

Run these from inside the `final-cut` folder. The commands must be run there, because the app reads `migrations/` and `sql/seed.sql` relative to the project root.

**1. Run the tests**

```bash
mvn clean test
```

All tests should pass. They start a real HTTP server on a random free port and use a temporary database, so they do not touch your own data.

**2. Start the API**

```bash
mvn compile exec:java "-Dexec.mainClass=tech.kood.marquee.Main"
```

When it starts, it prints the port, the database file and the base URL:

```text
Marquee API server started on port 8080
Database: data/marquee.db
API base URL: http://localhost:8080
```

Alternatively, run the `tech.kood.marquee.Main` class from IntelliJ.

**3. Check that it works**

In a second terminal (PowerShell):

```powershell
curl.exe http://localhost:8080/films
```

You should get a JSON response with `page`, `per_page`, `total` and `films`.

**4. Try the injection attack**

```powershell
curl.exe "http://localhost:8080/films?title=%27%3B%20DROP%20TABLE%20films%3B--"
```

The API answers normally with an empty list, because the text is searched for as a title and never run as SQL. Run the first command again and the films are still there.

**5. Stop the server**

Press `Ctrl+C` in the terminal where it is running.

**Start with a fresh database**

Stop the server, delete `data/marquee.db`, and start it again. The schema and seed data are loaded on startup.

## Configuration

| Variable | Default | Description |
|---|---|---|
| `PORT` | `8080` | HTTP server port |
| `MARQUEE_DB_PATH` | `data/marquee.db` | SQLite database file location |

Example in PowerShell:

```powershell
$env:PORT = "8081"
$env:MARQUEE_DB_PATH = "data/test.db"
mvn compile exec:java "-Dexec.mainClass=tech.kood.marquee.Main"
```

## Project Structure

```text
final-cut/
├── docs/
│   ├── adr/              (architecture decision records)
│   └── retro/            (retro notes)
├── migrations/
│   └── 001..005_*.sql
├── sql/
│   └── seed.sql
├── collection/
│   └── marquee.postman_collection.json
├── src/
│   ├── main/java/tech/kood/marquee/
│   │   ├── Main.java
│   │   ├── domain/
│   │   ├── http/
│   │   ├── infrastructure/
│   │   ├── repository/
│   │   └── service/
│   └── test/java/tech/kood/marquee/
├── pom.xml
├── README.md
├── API.md
├── DESIGN.md
└── ERD.md
```

## Database

Marquee uses SQLite. The schema is built from numbered files in `migrations/` (originally from `sql/schema.sql`) and creates four tables:

- `films`: film information.
- `genres`: available genres.
- `film_genres`: links films and genres (many-to-many).
- `screenings`: scheduled screenings, each belonging to a film.

The tables use primary keys, foreign keys, unique constraints and cascading deletes. Demonstration data is in `sql/seed.sql`.

## Tests

```bash
mvn clean test
```

The suite covers:

- The original Marquee API behaviour (CRUD, filters, pagination, 400/404/405/409 errors).
- SQL injection attempts through filters and request bodies (`SqlInjectionTest`).
- Transaction rollback when the last step of a multi-table write fails (`TransactionRollbackTest`).
- Creating a film with `genre_ids` through the real API (`FilmWithGenresApiTest`).

All tests run against the real API and a real SQLite database. See `docs/adr/004-test-framework.md` for why we use JUnit 5.

## Testing the API by Hand

A Postman collection is provided at `collection/marquee.postman_collection.json`.

1. Start the API.
2. Import the collection into Postman.
3. Set the `baseUrl` collection variable to `http://localhost:8080`.
4. Send requests from the collection.

Screening requests need an existing film ID.

## Documentation

- `API.md`: endpoints, request and response examples, status codes.
- `ERD.md`: tables, columns, types and relationships.
- `DESIGN.md`: design decisions for the original Marquee project.
- `docs/adr/`: Final Cut decision records.
- `docs/retro/marquee-retro.md`: Marquee retro and Final Cut action items.

## Error Handling

| Status Code | Meaning |
|---|---|
| `200 OK` | Request completed successfully. |
| `201 Created` | A resource was created. |
| `204 No Content` | Success with no response body. |
| `400 Bad Request` | Invalid input. |
| `404 Not Found` | Resource or route does not exist. |
| `405 Method Not Allowed` | Method not supported for this endpoint. |
| `409 Conflict` | Request conflicts with existing data. |
| `500 Internal Server Error` | Unexpected server-side error. |

Errors are returned as JSON.

## Final Cut Setup Notes

### Migrations

The database schema is built from numbered SQL files in `migrations/`, applied in order:

| File | What it does |
|---|---|
| `001_create_films.sql` | Creates `films` |
| `002_create_genres.sql` | Creates `genres` |
| `003_create_film_genres.sql` | Creates `film_genres` |
| `004_create_screenings.sql` | Creates `screenings` |
| `005_add_runtime_minutes_to_films.sql` | Adds an optional `runtime_minutes` to `films` |

The migration runner (`MigrationRunner`) keeps a `schema_migrations` table that records which files have been applied. When the server starts, it applies only the new files, each inside a transaction, so running it again changes nothing. A fresh database gets all five files. An older database gets only the ones it is missing.

To change the schema, add the next numbered file, for example `006_add_something.sql`, and restart the server. Do not edit a file that has already been applied.

To check that existing data survives the evolution migration, run:

```bash
mvn test "-Dtest=SchemaMigrationTest"
```

### Logging and errors

Every request writes one JSON line to the server's standard output (the terminal where the server runs). This is an example:

```json
{"ts":"2026-12-03T10:00:00Z","method":"GET","path":"/films","status":200,"duration_ms":12}
```

Request bodies are never logged. If something unexpected goes wrong, the client receives a generic `500` response, and the details go to the server log only.

### CI

The school Gitea has no Actions feature, so the tests run on GitLab CI. The pipeline in `.gitlab-ci.yml` runs `mvn clean test` in a `maven:3.9-eclipse-temurin-25` container on every push to the GitLab project. To run it:

```bash
git remote add gitlab https://gitlab.com/true-group4110346/final-cut.git
git push gitlab main
```

Pipelines are listed at https://gitlab.com/true-group4110346/final-cut/-/pipelines

GitLab CI cannot block a merge on Gitea, so reviewers run `mvn clean test` locally before approving a pull request. The reasons are in `docs/adr/001-ci-platform.md`.
## Development

- **Domain:** application entities.
- **Repository:** database operations. Multi-table writes run inside a transaction (`Database.inTransaction`).
- **Service:** business rules and validation.
- **HTTP:** requests, responses and routing.
- **Infrastructure:** database connection and setup.

Work is done on a branch per piece and merged through a pull request. See `docs/retro/marquee-retro.md` for our working agreements.