# ADR: CI platform

- Status: Accepted (updated)
- Date: 2026-12-03
- Author: Tabitha Okumu (original), updated by Effie Wachara

## Context

Final Cut requires automated builds and tests on every push. Failed
tests should be visible before changes are merged.

The project is hosted in the school's Gitea instance. We checked the
repository settings there and found no Actions option, so Gitea Actions
is not available. The repository originally contained a GitHub Actions
workflow, but that cannot run on the school Gitea.

## Decision

Use GitLab CI. The pipeline is defined in .gitlab-ci.yml. It uses the
image maven:3.9-eclipse-temurin-25 (Maven with Java 25) and runs:

    mvn --batch-mode --no-transfer-progress clean test

The school Gitea repository remains the primary repository. A GitLab
project holds a copy, and we push to it as a second remote called
gitlab. Every push to GitLab starts a pipeline.

The first pipeline passed with 32 tests and no failures. This is the
run we demonstrate. The earlier GitHub Actions workflow is replaced by
this pipeline.

## Other options

- GitHub Actions: This was our first choice. It works the same way but
  needs a GitHub repository, and a GitLab account was already available.
- Gitea Actions: Would run CI inside the primary repository, but it is
  not enabled on the school server.
- Jenkins: Needs a separately maintained server and more setup.
- No automated CI: Does not meet the requirement.

## Consequences

Good:
- Tests run automatically on a push to the GitLab copy.
- It uses the existing Maven and JUnit 5 setup, with no new dependency.
- The shared runners and the Maven cache come with GitLab.

Trade-offs:
- GitLab CI cannot block a merge on Gitea. Merge protection on Gitea
  requires one approval, and the reviewer runs mvn clean test before
  approving.
- The pipeline only runs when someone pushes to the gitlab remote, so
  the copy can fall behind Gitea.
- Two hosting platforms must be kept in step.