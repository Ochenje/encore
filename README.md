# Encore: Marquee Cinema Web Interface & REST API

## Project Overview

**Encore** is the continuation of **Final Cut** and **Marquee**. It adds a server-rendered HTML web interface on top of the existing Java REST API so cinema visitors can browse films, inspect film details and genres, and search upcoming screenings in a browser while keeping the JSON API intact on the same routes.

## What Encore Adds

- **Server-Rendered Web Interface:** Built with FreeMarker (`src/main/resources/templates/`) and styled with CSS (`/static/style.css`), served by the same `com.sun.net.httpserver.HttpServer` application.
- **Content Negotiation (`Accept` Header):** Routes (`/films`, `/films/{id}`, `/screenings`) inspect the `Accept` header to serve either HTML or JSON from the same URL.
- **Browser Search & Filtering:** Visitors can filter films by title, genre, or year and filter screenings by film, venue, or date.
- **CI Linting & Test Coverage:** `.gitlab-ci.yml` runs Maven Checkstyle (`checkstyle:check`) and JaCoCo (`jacoco:report`) on every push.

## Quick Start

### 1. Run Linter, Tests, and Coverage Report
```bash
mvn clean checkstyle:check test jacoco:report
```
The JaCoCo HTML report is written to `target/site/jacoco/index.html`.

### 2. Start the Encore Server
```bash
mvn compile exec:java "-Dexec.mainClass=tech.kood.marquee.Main"
```

### 3. Open the Web Interface & Default Content Type
- **Web Interface:** Open `http://localhost:8080` (redirects to `/films`) or `http://localhost:8080/screenings`.
- **Default Content Type:** `application/json` (returned whenever the `Accept` header is omitted or `*/*`).

Compare HTML and JSON on the same route:
```bash
curl -H "Accept: application/json" http://localhost:8080/films
curl -H "Accept: text/html" http://localhost:8080/films
```

## Configuration

| Variable | Default | Description |
|---|---|---|
| `PORT` | `8080` | HTTP server port |
| `MARQUEE_DB_PATH` | `data/marquee.db` | SQLite database file location |

## Architecture & Trade-offs

- **Content Negotiation:** Handled in `ContentNegotiation.resolveFormat(exchange)`. Supporting a third format (e.g., `text/csv`) only requires adding a format enum constant, matching the MIME type in `Accept`, and adding a rendering branch in the handlers without modifying services or repositories.
- **Server-Side Rendering vs. SPA:** FreeMarker keeps the UI zero-JavaScript and reuses existing service methods directly, trading off full page reloads when applying filters or pagination.
