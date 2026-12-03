
# ADR: Structured request logging format

- Status: Accepted
- Date: 2026-12-02
- Author: Tabitha Okumu

## Context

Final Cut requires each HTTP request to produce a structured log entry.
The log must make it possible to trace requests and understand their
outcomes without exposing sensitive request data.

Plain text messages are harder to parse consistently and analyse
automatically.

## Decision

Use one JSON log line for every HTTP request.

Each request log entry contains:

- `ts`: request timestamp in ISO-8601 format
- `method`: HTTP request method
- `path`: request path without query parameters
- `status`: HTTP response status code
- `duration_ms`: request processing time in milliseconds

Request bodies and sensitive query parameters must not be logged.

Unexpected server errors must be recorded on the server side for
diagnostics. Client responses must contain a generic error message
without stack traces, SQL statements, or internal database details.

Use the existing Gson dependency to serialize log entries as JSON.

## Other options

- Plain text logging: Simple to read, but less consistent and harder
  to parse automatically.
- Logging request and response bodies: Provides more diagnostic
  information but risks exposing sensitive data.
- Adding a logging framework: Offers additional logging features but
  introduces another dependency when Gson is already available.

## Consequences

Good:
- Log entries have a consistent machine-readable format.
- Requests can be traced by method, path, status, and duration.
- Request bodies and query parameters are excluded from access logs.
- No additional dependency is required.

Trade-offs:
- JSON logs are less convenient to read manually than simple messages.
- Additional care is needed to ensure unexpected errors are logged
  without exposing internal details to clients.
