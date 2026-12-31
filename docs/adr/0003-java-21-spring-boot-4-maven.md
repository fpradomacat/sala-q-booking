# ADR-0003: Java 21, Spring Boot 4 and Maven

- Status: Accepted
- Date: 2026-12-31

## Context

The initial plan assumed Spring Boot 3.x. When generating the project, Spring
Initializr only offers the 4.x line (3.x is no longer listed), so staying on
3.x would mean starting on an unsupported version.

## Decision

- **Java 21** (current LTS available on the development machine).
- **Spring Boot 4.2.x**, with **Spring Modulith 2.2** for module verification.
- **Maven** with the Maven Wrapper, so no global Maven install is required and
  builds are reproducible.
- Base package `cat.salaq.booking`; one top-level package per module.

## Consequences

- Starting on the supported line avoids an immediate migration.
- Some third-party tutorials still target Boot 3; starter names differ in
  Boot 4 (for example `spring-boot-starter-webmvc`). Check the official
  documentation rather than older examples.

## Alternatives considered

- **Spring Boot 3.5**: familiar and widely documented, but no longer offered by
  the generator.
- **Gradle**: fine technically; Maven is more common in enterprise Java
  postings, which matches the portfolio goal.
