# Final Cut – Marquee Film Screening REST API

## Project Overview

Marquee is a Java-based REST API for managing films, genres, and film screenings.

Final Cut is the next stage of the project: it makes the API safe to hand to outside users such as a local cinema or a film festival. The API allows clients to interact with resources using HTTP methods such as GET, POST, PUT, and DELETE, and uses standard HTTP status codes and JSON responses to communicate request outcomes.

The application uses a layered architecture consisting of domain models, repositories, services, and HTTP handlers.

## What Final Cut Adds

- **Safe queries:** Every query uses parameterised statements so user input is treated as data and never as SQL. Tests send SQL injection payloads through filters and request bodies and verify that nothing is dropped.
- **Transactions:** Multi-table write operations are all-or-nothing—deleting a film, deleting a genre, and creating a film together with its genres. Rollback tests verify that a failure part-way through leaves no partial data.
- **Create a film with genres:** `POST /films` accepts an optional `genre_ids` list (see `API.md`).
- **Decision records:** Architectural choices are documented in `docs/adr/`.
- **Retro notes:** The Marquee retrospective and Final Cut action items are in `docs/retro/marquee-retro.md`.

Schema migrations, request logging, safe `500` responses, and the CI pipeline are added in their own pull requests and listed under **Final Cut Setup Notes** below as they merge.

## Technologies

- Java 25
- Apache Maven
- SQLite
- SQLite JDBC
- Gson for JSON processing
- JUnit 5 for automated testing
- Java built-in HTTP server

## Prerequisites

Before running the project, ensure you have:

- Java Development Kit (JDK) 25 or later
- Apache Maven 3.9 or later
- Git

Verify your installations:

```bash
java -version
mvn -version
git --version