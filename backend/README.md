# GridWeaver Backend

The GridWeaver backend is built using Java 21 and Spring Boot. It receives device telemetry through a TCP listener called `TelemetryListener`. It uses Java virtual threads to handle client connections and processes incoming telemetry to maintain device states and battery information.

## Requirements

- Java 21
- Spring Boot 4.2.0
- Maven Wrapper (included in the project)

## Features

- **TCP Telemetry Listener:** Receives telemetry data from connected devices using TCP sockets.
- **Virtual Thread Support:** Uses Java 21 virtual threads to handle multiple client connections.
- **Telemetry Processing:** Parses and validates incoming telemetry events.
- **Device State Management:** Maintains the latest information and state of connected devices.
- **Battery State Machine:** Manages battery states such as IDLE, CHARGING, DISCHARGING and FAULT.
- **Duplicate Event Handling:** Detects duplicate telemetry events to avoid processing them more than once.
- **Battery Reset API:** Provides an API to reset a battery from the FAULT state when reset conditions are satisfied.
- **REST APIs:** Provides endpoints for backend health checks and live device snapshots.

## Configuration

The backend configuration is maintained in `src/main/resources/application.properties`. Some settings, such as the TCP listener host and port, also have default values defined in the application code and can be overridden through configuration properties.

### TCP Ingestion Settings

| Property | Default Value | Description |
|---|---|---|
| `gridweaver.ingestion.host` | `127.0.0.1` | Host address for the TCP listener. |
| `gridweaver.ingestion.port` | `9000` | Port used to receive telemetry data. |

### Battery Settings

| Property | Default Value | Description |
|---|---:|---|
| `gridweaver.battery.freshness-seconds` | `5` | Maximum age of telemetry considered fresh. |
| `gridweaver.battery.charging-start-soc` | `85` | SOC threshold to start charging. |
| `gridweaver.battery.charging-stop-soc` | `90` | SOC threshold to stop charging. |
| `gridweaver.battery.discharging-start-soc` | `25` | SOC threshold to start discharging. |
| `gridweaver.battery.discharging-stop-soc` | `20` | SOC threshold to stop discharging. |
| `gridweaver.battery.charging-surplus-enter` | `10` | Surplus threshold to enter charging mode. |
| `gridweaver.battery.charging-surplus-leave` | `5` | Surplus threshold to leave charging mode. |
| `gridweaver.battery.grid-load-enter` | `80` | Grid-load threshold to enter discharging mode. |
| `gridweaver.battery.grid-load-leave` | `70` | Grid-load threshold to leave discharging mode. |

## Running the Application

1. Open a terminal or PowerShell.
2. Navigate to the backend directory:

   ```powershell
   cd backend
   ```

3. Start the Spring Boot application:

   ```powershell
   .\mvnw.cmd spring-boot:run
   ```

4. Once the application starts successfully, the REST API is available at:

   `http://localhost:8080`

   The TCP telemetry listener uses port `9000` by default.

## Running Tests

To execute the backend test cases, open PowerShell inside the `backend` directory and run:

```powershell
.\mvnw.cmd test
```

This command runs the automated tests and reports the number of tests passed, failed, and skipped.

To build the project and run the tests, use:

```powershell
.\mvnw.cmd clean verify
```

## API Endpoints

The backend provides the following REST API endpoints:

| HTTP Method | Endpoint | Description |
|---|---|---|
| GET | `/api/health` | Checks whether the backend is running. |
| GET | `/api/snapshot` | Returns the latest device snapshot and ingestion metrics. |
| POST | `/api/batteries/{deviceId}/reset` | Requests a reset of a battery in the FAULT state. |

### Example Requests

**Health Check**

```http
GET http://localhost:8080/api/health
```

**Device Snapshot**

```http
GET http://localhost:8080/api/snapshot
```

**Battery Reset**

```http
POST http://localhost:8080/api/batteries/{deviceId}/reset
``` 

The battery reset request is accepted only when the battery satisfies the required reset conditions.