\# ADR: Test framework



\- Status: Accepted

\- Date: 2026-11-30

\- Author: Effie Wachara



\## Context



Final Cut adds behaviour that has to be proven by tests: SQL injection

handling, transactions, migrations, logging and error handling. The

brief says tests must run against the actual API: start the server,

send requests, check responses.



Marquee already had 16 tests written with JUnit 5, and they run from

IntelliJ.



\## Decision



We keep JUnit 5 (JUnit Jupiter 5.10.2, already listed in pom.xml).



Our tests start the real HTTP server on a random free port, create a

temporary SQLite database for the test class (JUnit's @TempDir), and

send requests with Java's built-in HttpClient. We do not use a mocking

library.



\## Other options



\- JUnit 4: older, and our existing tests would need rewriting.

\- TestNG: capable, but adds a second framework to learn for no gain.

\- A mocking library such as Mockito: useful for isolated unit tests,

&#x20; but the brief asks for tests against the real API and database.



\## Consequences



Good:

\- No new dependency and no migration work. The 16 Marquee tests keep

&#x20; working unchanged.

\- Tests prove real behaviour end to end, including the database.

\- Everyone on the team already knows how to run them.



Trade-offs:

\- Slower than mocked tests, because each test class starts a server

&#x20; and builds a database.

\- To force a failure in the rollback tests, we add a SQLite trigger

&#x20; that aborts a delete. This depends on SQLite behaviour instead of a

&#x20; mock, but it exercises the real transaction code.

\- Tests in one class share a server and database, so each test must

&#x20; use its own data and must not depend on test order.

