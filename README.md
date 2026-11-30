# Marquee – Film Screening REST API

## Project Overview

Marquee is a Java-based REST API for managing films, genres, and film screenings.

The API allows clients to interact with resources using HTTP methods such as GET, POST, PUT, and DELETE. It uses standard HTTP status codes and JSON responses to communicate the outcome of requests.

The application uses a layered architecture consisting of domain models, repositories, services, and HTTP handlers.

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
```

## Getting the Project

Clone the repository:

```bash
git clone <repository-url>
```

Navigate into the project directory:

```bash
cd marquee
```

## Project Structure

```text
marquee/
├── sql/
│   ├── schema.sql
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

Marquee uses SQLite for persistent data storage.

The database schema is defined in `sql/schema.sql`. It creates four tables:

- `films` – stores film information.
- `genres` – stores available film genres.
- `film_genres` – connects films and genres through a many-to-many relationship.
- `screenings` – stores scheduled film screenings.

Films and genres have a many-to-many relationship implemented through the `film_genres` junction table. Each screening belongs to a film, and foreign-key constraints maintain these relationships.

Initial demonstration data is provided in `sql/seed.sql`.

The database uses:

- Primary keys to identify records.
- Foreign keys to maintain relationships.
- Unique constraints to prevent duplicate values.
- Cascading deletes to maintain referential integrity.

The default database location is:

```text
data/marquee.db
```

The database location can be changed using the `MARQUEE_DB_PATH` environment variable.

## Build and Test

Run the automated test suite:

```bash
mvn clean test
```

This command cleans previous build output, compiles the project, and executes the tests.

To compile and package the project:

```bash
mvn clean package
```

## Running the Server

The application starts an HTTP server on port `8080` by default.

Run the `tech.kood.marquee.Main` class from your IDE with the project dependencies available on the classpath.

Alternatively, configure the following environment variables before starting the application:

| Variable | Default | Description |
|---|---|---|
| `PORT` | `8080` | HTTP server port |
| `MARQUEE_DB_PATH` | `data/marquee.db` | SQLite database file location |

For example, in PowerShell:

```powershell
$env:PORT = "8080"
$env:MARQUEE_DB_PATH = "data/marquee.db"
```

When the server starts successfully, it prints the server port, database location, and API base URL.

The default API base URL is:

```text
http://localhost:8080
```

The application initializes the database schema and loads the SQL seed data when the server starts.

## Testing the API

The API can be tested using Postman or another HTTP client.

A Postman collection is provided at:

```text
collection/marquee.postman_collection.json
```

To use it:

1. Start the Marquee API server.
2. Open Postman.
3. Import `collection/marquee.postman_collection.json`.
4. Set the `baseUrl` collection variable to `http://localhost:8080`.
5. Send requests from the collection.

The collection includes examples for:

- Creating, listing, retrieving, updating, and deleting films.
- Filtering films by title, year, and genre, and paginating across multiple pages (default page size: `20`, max: `100`).
- Assigning and removing genres from films, including duplicate assignment conflict (`409`) checks.
- Creating, listing, and deleting genres, including duplicate name conflict (`409`) checks.
- Creating, listing, retrieving, updating, and deleting screenings.
- Filtering screenings by film, venue, and date, and testing nonexistent film (`404`) handling.
- Testing invalid input (`400`), malformed JSON (`400`), missing resources (`404`), and unsupported HTTP methods (`405`).

Screening requests require an existing film ID in the database.

## Documentation

- **API Documentation:** `API.md` (endpoints, methods, request/response examples, status codes, and default page size).
- **Entity Relationship Diagram:** `ERD.md` (tables, columns, types, constraints, and relationships).
- **Design Decisions:** `DESIGN.md` (architectural, endpoint, error-handling, and data-model rationale).

## Error Handling

The API uses standard HTTP status codes, including:

| Status Code | Meaning |
|---|---|
| `200 OK` | Request completed successfully. |
| `201 Created` | A resource was created successfully. |
| `204 No Content` | Request succeeded without a response body. |
| `400 Bad Request` | Request contains invalid input. |
| `404 Not Found` | Requested resource or route does not exist. |
| `405 Method Not Allowed` | HTTP method is not supported for the endpoint. |
| `409 Conflict` | Request conflicts with existing data. |
| `500 Internal Server Error` | Unexpected server-side error. |

Error responses are returned in JSON format.

## Development

The project follows a layered architecture:

- **Domain:** Represents application entities.
- **Repository:** Handles database operations.
- **Service:** Implements business rules and validation.
- **HTTP:** Handles requests, responses, and routing.
- **Infrastructure:** Provides database connectivity and initialization.

This separation keeps database access, business logic, and HTTP communication independent and easier to maintain.
