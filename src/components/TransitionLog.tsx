
import { useGrid } from '../context/GridContext'

function TransitionLog() {
  const { recentEvents, loading, error } = useGrid()

  return (
    <div className="transition-log-card">
      <div className="transition-log-header">
        <div>
          <h3>Recent Transitions</h3>
          <p>Latest detected microgrid device activity</p>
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
            {loading && recentEvents.length === 0 ? (
              <tr>
                <td colSpan={5}>Loading events...</td>
              </tr>
            ) : error && recentEvents.length === 0 ? (
              <tr>
                <td colSpan={5}>Unable to load events: {error}</td>
              </tr>
            ) : recentEvents.length === 0 ? (
              <tr>
                <td colSpan={5}>
                  No changes detected yet. Events will appear when device
                  states or regional values change.
                </td>
              </tr>
            ) : (
              recentEvents.map((item) => (
                <tr key={item.id}>
                  <td>{item.time}</td>
                  <td>{item.deviceId}</td>
                  <td>{item.event}</td>
                  <td>{item.details}</td>
                  <td>
                    <span
                      className={`transition-status ${item.status.toLowerCase()}`}
                    >
                      {item.status}
                    </span>
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>
    </div>
  )
}

export default TransitionLog
