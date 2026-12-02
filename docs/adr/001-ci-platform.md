@'
# ADR: CI platform

- Status: Accepted
- Date: 2026-12-02
- Author: Tabitha Okumu

## Context

Final Cut requires automated builds and tests on every push and pull
request. Failed tests should prevent changes from being merged.

The project is hosted in the school's Gitea instance. The repository
already contains a GitHub Actions workflow, but Gitea and GitHub Actions
are separate platforms. A successful GitHub Actions run does not
automatically protect merges in Gitea.

## Decision

Use GitHub Actions to run the Maven test suite on every push and on
pull requests targeting the main branch.

The workflow uses Ubuntu, Eclipse Temurin Java 25, and runs:

    mvn --batch-mode --no-transfer-progress test

The school Gitea repository remains the primary project repository.
A GitHub repository or mirror is required for GitHub Actions to execute
this workflow.

GitHub Actions results will provide CI verification. We will not claim
that they automatically block merges in Gitea. Merge protection must
be configured separately if the hosting platform supports it.

## Other options

- Gitea Actions: Would integrate CI directly with the primary repository,
  but its availability and configuration in the school environment have
  not been established.
- Jenkins: Would require a separately maintained CI server and additional
  configuration.
- No automated CI: Would not satisfy the requirement for automated
  testing on pushes and pull requests.

## Consequences

Good:
- Tests can run automatically on pushes and pull requests.
- The workflow uses the existing Maven and JUnit 5 setup.
- No additional project dependency is required.

Trade-offs:
- GitHub Actions does not automatically protect merges in Gitea.
- The workflow must be maintained alongside the Gitea repository.
- A GitHub repository or mirror is needed to execute the workflow.
'@ | Set-Content -Encoding utf8 docs\adr\001-ci-platform.md