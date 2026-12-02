

ADR 001: Custom SQLite Schema Migration Runner

• Status: Accepted
• Date: 2026-11-28
• Owner: Person B

Context

In Marquee, the database schema was initialized by executing sql/schema.sql (CREATE TABLE IF NOT EXISTS) on every application startup. While sufficient for a fresh database, CREATE TABLE IF NOT EXISTS cannot alter existing tables (such as adding columns or constraints) without dropping data, and provides no history of which schema changes have been applied to an environment.

Decision

We implemented a lightweight, custom MigrationRunner in tech.kood.marquee.infrastructure that executes numbered .sql files from migrations/ in lexicographical order and records applied filenames in a schema_migrations(version, applied_at) table inside SQLite.

Alternatives Considered

1. Flyway / Liquibase: Industry-standard migration tools with checksum validation and rollback plugins, but they introduce heavy external dependency trees and configuration overhead for a zero-framework Java standard-library server.
2. Ad-hoc CREATE TABLE IF NOT EXISTS script: Rejected because it cannot evolve existing schemas safely across developer laptops and production environments.

Consequences

• Positive: Zero new third-party dependencies; each migration runs inside an explicit transaction (commit on success, rollback on failure); idempotent startup across fresh and existing databases; easy to inspect and test in isolation.
• Negative: Does not compute file checksums or support automatic downward migrations—applied migration files must be treated as immutable, and reversals require a new forward migration file.
