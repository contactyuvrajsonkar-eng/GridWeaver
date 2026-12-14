# GridWeaver: Backend (Harsh)

A simulated city microgrid with solar, battery and consumer nodes. A Java
simulator sends telemetry to a Java 21 ingestion service. The state engine
updates battery states, calculates regional supply/demand and publishes live
results to the browser.

## My Responsibilities

- Virtual-thread telemetry ingestion
- Telemetry validation
- Spring State Machine for battery states
- State and region REST APIs
- Kafka application code (producer/consumer)
- Balancing logic (surplus zone to deficit zone transfers)
- Backend unit and integration tests

## Tech Stack

- Java 21
- Spring Boot, Spring Web, Spring Statemachine, Spring for Kafka
- Maven
- JUnit 5

## Planned Work

- [ ] Project setup and telemetry model
- [ ] Ingestion endpoint with validation
- [ ] Battery state machine (IDLE, CHARGING, DISCHARGING, RESERVE)
- [ ] Regional supply/demand calculator
- [ ] Balancing logic
- [ ] Kafka integration
- [ ] State and region APIs
- [ ] Auditable transition log
- [ ] Tests

## Demo Scenario

1. Start normal operation
2. Trigger a storm that reduces solar generation
3. Eligible batteries discharge
4. Power transfers from a surplus zone to a deficit zone
5. Inspect map updates and the event log