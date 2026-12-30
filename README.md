# GridWeaver : Virtual Thread IoT Microgrid State Engine

## Project Overview

GridWeaver is a backend project focused on receiving, processing and managing telemetry data from energy-related devices.

The backend is developed using Java 21 and Spring Boot. It receives device data through TCP connections, processes telemetry events, maintains device states and manages battery operating states.

It also provides REST APIs to access device snapshots, check backend health and request battery resets.

## Project Structure

```text
GridWeaver/
├── backend/
│   ├── src/
│   ├── pom.xml
│   └── README.md
│
├── docs/
│   ├── backend-notes/
│   └── contracts/
│
└── README.md
```

## Technologies Used

| Technology | Purpose |
|---|---|
| Java 21 | Backend programming language |
| Spring Boot 4.2.0 | Backend application framework |
| Maven | Project build and dependency management |
| TCP Sockets | Communication with devices for receiving telemetry |
| Java Virtual Threads | Handling multiple client connections |
| REST APIs | Providing backend data and operations |

## Backend Components

The backend is organized into packages based on their responsibilities.

| Package | Responsibility |
|---|---|
| `api` | Handles REST API requests and responses. |
| `battery` | Manages battery states and state transitions. |
| `health` | Provides backend health-check functionality. |
| `ingestion` | Receives and processes incoming telemetry data. |
| `state` | Maintains device state information. |
| `telemetry` | Defines and validates telemetry events. |

## Getting Started

### Prerequisites

- Java 21
- Maven Wrapper (included in the backend project)

### Run the Backend

1. Open a terminal in the project directory.
2. Navigate to the backend folder:

   ```powershell
   cd backend
   ```

3. Start the application:

   ```powershell
   .\mvnw.cmd spring-boot:run
   ```

The backend REST APIs are available at `http://localhost:8080`.

The TCP telemetry listener uses port `9000` by default.

### Run Tests

From the `backend` directory, execute:

```powershell
.\mvnw.cmd test
```

## API Endpoints

| Method | Endpoint | Description |
|---|---|---|
| GET | `/api/health` | Checks backend health. |
| GET | `/api/snapshot` | Retrieves the latest device snapshot and ingestion metrics. |
| POST | `/api/batteries/{deviceId}/reset` | Requests a battery reset. |

## Documentation

- [Backend Documentation](backend/README.md) – Backend setup, configuration, features and API details.
- [Backend Development Notes](docs/backend-notes/) – Development notes and implementation records.
- [Contracts Documentation](docs/contracts/) – Telemetry examples, snapshot examples, metrics notes and open questions.

## Project Status

The repository contains the backend implementation and supporting technical documentation. Refer to the backend documentation for details about implemented functionality.