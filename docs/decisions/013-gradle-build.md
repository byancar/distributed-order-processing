# ADR 013 — Gradle multi-project build

**Accepted**

## Context and decision

Use Gradle for the six Java modules. Pin the Gradle 8.14.8 Wrapper and declare the application
version once in `gradle.properties`. The Spring Boot 3.5.8 plugin builds four executable
application JARs. The messaging and security modules use Gradle's Java library plugin.
Spring Boot's dependency management supplies the common dependency versions.

Run Gradle with JDK 21 and use a Java 25 toolchain for compilation, tests and applications.
This combination follows the Spring Boot 3.5 Gradle plugin compatibility requirements
and the project's Java 25 requirement. Docker provides both JDKs, following
[ADR 010](010-docker-first-development.md).

## Consequences

The Wrapper is the entry point for direct builds and CI. Docker Compose and the Makefile
invoke the Gradle-based build and test images. The release checker validates the shared
Gradle version, and the verified runtime image exports the four executable JARs.
