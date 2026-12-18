
interface Transition {
  id: number
  time: string
  deviceId: string
  event: string
  details: string
  status: string
}

const transitions: Transition[] = [
  {
    id: 1,
    time: '11:20:05',
    deviceId: 'SOLAR-4291',
    event: 'Generation Updated',
    details: 'Power output: 850 kW',
    status: 'Success',
  },
  {
    id: 2,
    time: '11:18:32',
    deviceId: 'BATTERY-102',
    event: 'Battery Updated',
    details: 'Charge level: 75%',
    status: 'Success',
  },
  {
    id: 3,
    time: '11:15:10',
    deviceId: 'METER-208',
    event: 'Demand Changed',
    details: 'Current demand: 620 kW',
    status: 'Success',
  },
  {
    id: 4,
    time: '11:12:45',
    deviceId: 'GRID-001',
    event: 'Connection Check',
    details: 'Grid connection active',
    status: 'Online',
  },
]

function TransitionLog() {
  return (
    <div className="transition-log-card">
      <div className="transition-log-header">
        <div>
          <h3>Recent Transitions</h3>
          <p>Latest microgrid device activity</p>
        </div>
        <span>LIVE LOG</span>
      </div>

      <div className="transition-table-wrapper">
        <table className="transition-table">
          <thead>
            <tr>
              <th>Time</th>
              <th>Device ID</th>
              <th>Event</th>
              <th>Details</th>
              <th>Status</th>
            </tr>
          </thead>

          <tbody>
            {transitions.map((item) => (
              <tr key={item.id}>
                <td>{item.time}</td>
                <td>{item.deviceId}</td>
                <td>{item.event}</td>
                <td>{item.details}</td>
                <td>
                  <span className={`transition-status ${item.status.toLowerCase()}`}>
                    {item.status}
                  </span>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  )
}

export default TransitionLog
