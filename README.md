# GridWeaver – Virtual Thread IoT Microgrid State Engine

GridWeaver is a real-time energy monitoring and management dashboard designed to visualize microgrid generation, energy demand, connected devices, battery status, and system activity.

The project integrates a React frontend with a Java Spring Boot backend to display microgrid data through REST APIs.

## Features

- **Microgrid Overview:** Displays solar generation, energy demand, connected devices, and battery status.
- **Energy Overview:** Visualizes solar generation versus energy demand by region.
- **Ingestion Metrics:** Displays parsed events, rejected events, malformed JSON, validation failures, oversized messages, invalid UTF-8, and stale events.
- **Recent Transition Logs:** Provides system activity and transition information.
- **Backend Connection Status:** Displays backend connectivity and last updated information.
- **Alerts:** Displays important microgrid and device alerts.
- **Live Map:** Provides a dedicated interface for microgrid device locations.
- **Responsive UI:** Supports different screen sizes.

## Technologies Used

### Frontend
- React.js
- TypeScript
- Vite
- CSS
- Recharts

### Backend
- Java
- Spring Boot
- Maven
- REST APIs
- Virtual Threads

## Backend API Integration

The frontend communicates with the backend through REST APIs.

| Endpoint | Description |
|---|---|
| `GET /api/health` | Checks backend health and availability. |
| `GET /api/snapshot` | Retrieves microgrid snapshot data, including nodes, regions, transfers, and ingestion metrics. |

Backend server runs on port `8080` during local development.

## Project Structure

```text
GridWeaver/
├── public/
├── src/
│   ├── components/
│   ├── context/
│   ├── pages/
│   ├── types/
│   ├── App.tsx
│   ├── App.css
│   └── main.tsx
├── index.html
├── package.json
└── README.md
```

The Java backend is maintained separately in the backend development repository.

## Getting Started

### Frontend Setup

**1. Clone the repository**

```bash
git clone <repository-url>
```

**2. Navigate to the project folder**

```bash
cd GridWeaver
```

**3. Install dependencies**

```bash
npm install
```

**4. Start the frontend development server**

```bash
npm run dev
```

Open the local URL displayed in the terminal.

### Backend Setup

**1. Navigate to the backend project folder.**

**2. Start the Spring Boot application.**

```powershell
.\mvnw.cmd spring-boot:run
```

**3. Verify backend availability.**

```powershell
Invoke-RestMethod http://localhost:8080/api/health
```

Expected response:

```json
{
  "status": "UP"
}
