
import {
  LineChart,
  Line,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
  Legend,
  ResponsiveContainer,
} from 'recharts'

const energyData = [
  { time: '08:00', generation: 420, demand: 350 },
  { time: '09:00', generation: 520, demand: 410 },
  { time: '10:00', generation: 650, demand: 480 },
  { time: '11:00', generation: 780, demand: 550 },
  { time: '12:00', generation: 850, demand: 620 },
  { time: '13:00', generation: 820, demand: 680 },
  { time: '14:00', generation: 750, demand: 700 },
]

function EnergyChart() {
  return (
    <div className="energy-chart-card">
      <div className="chart-header">
        <div>
          <h3>Energy Overview</h3>
          <p>Solar generation vs energy demand</p>
        </div>
        <span className="chart-unit">kW</span>
      </div>

      <div className="chart-container">
        <ResponsiveContainer width="100%" height="100%">
          <LineChart data={energyData}>
            <CartesianGrid stroke="#263247" strokeDasharray="3 3" />
            <XAxis
              dataKey="time"
              stroke="#94a3b8"
              tick={{ fontSize: 12 }}
            />
            <YAxis
              stroke="#94a3b8"
              tick={{ fontSize: 12 }}
            />
            <Tooltip
              contentStyle={{
                backgroundColor: '#111827',
                border: '1px solid #263247',
                borderRadius: '8px',
                color: '#ffffff',
              }}
            />
            <Legend />
            <Line
              type="monotone"
              dataKey="generation"
              name="Solar Generation"
              stroke="#eab308"
              strokeWidth={3}
              dot={{ r: 4 }}
            />
            <Line
              type="monotone"
              dataKey="demand"
              name="Energy Demand"
              stroke="#3b82f6"
              strokeWidth={3}
              dot={{ r: 4 }}
            />
          </LineChart>
        </ResponsiveContainer>
      </div>
    </div>
  )
}

export default EnergyChart
