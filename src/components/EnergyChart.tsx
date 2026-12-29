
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

import { useGrid } from '../context/GridContext'

function EnergyChart() {
  const { snapshot } = useGrid()

  const energyData = (snapshot?.regions ?? []).map((region) => ({
    region: region.regionId,
    generation: region.generationKw,
    demand: region.demandKw,
  }))

  return (
    <div className="energy-chart-card">
      <div className="chart-header">
        <div>
          <h3>Energy Overview</h3>
          <p>Solar generation vs energy demand by region</p>
        </div>
        <span className="chart-unit">kW</span>
      </div>

      <div className="chart-container">
        {energyData.length === 0 ? (
          <p>No regional energy data available.</p>
        ) : (
          <ResponsiveContainer width="100%" height="100%">
            <LineChart data={energyData}>
              <CartesianGrid stroke="#263247" strokeDasharray="3 3" />
              <XAxis
                dataKey="region"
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
        )}
      </div>
    </div>
  )
}

export default EnergyChart
