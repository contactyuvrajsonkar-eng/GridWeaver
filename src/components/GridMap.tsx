
import { useState } from 'react'
import {
  MapContainer,
  TileLayer,
  CircleMarker,
  Circle,
  Popup,
} from 'react-leaflet'
import 'leaflet/dist/leaflet.css'
import './GridMap.css'
import zones from '../data/zones.json'
import deviceData from '../data/devices.json'

interface GridDevice {
  id: string
  name: string
  type: string
  state: string
  latitude: number
  longitude: number
  power: number
  batteryLevel?: number
}

interface GridZone {
  id: string
  name: string
  region: string
  latitude: number
  longitude: number
  radius: number
  generation: number
  consumption: number
  color: string
}

const devices: GridDevice[] = deviceData

const gridZones = zones as GridZone[]

function getDeviceColor(state: string) {
  switch (state) {
    case 'Charging':
      return '#22c55e'
    case 'Discharging':
      return '#f97316'
    case 'Fault':
      return '#ef4444'
    default:
      return '#3b82f6'
  }
}

function GridMap() {
  const [selectedDevice, setSelectedDevice] =
    useState<GridDevice | null>(null)

  return (
    <div className="grid-map-layout">
      <div className="grid-map-container">
        <MapContainer
          center={[17.3850, 78.4867]}
          zoom={12}
          scrollWheelZoom={true}
          preferCanvas={true}
          style={{
            height: '550px',
            width: '100%',
            borderRadius: '12px',
          }}
        >
          <TileLayer
            attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
            url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
          />

          {gridZones.map((zone) => (
            <Circle
              key={zone.id}
              center={[zone.latitude, zone.longitude]}
              radius={zone.radius}
              pathOptions={{
                color: zone.color,
                fillColor: zone.color,
                fillOpacity: 0.15,
                weight: 2,
              }}
            >
              <Popup>
                <strong>{zone.name}</strong>
                <br />
                Region: {zone.region}
                <br />
                Generation: {zone.generation} kW
                <br />
                Consumption: {zone.consumption} kW
              </Popup>
            </Circle>
          ))}

          {devices.map((device) => (
            <CircleMarker
              key={device.id}
              center={[device.latitude, device.longitude]}
              radius={10}
              pathOptions={{
                color: getDeviceColor(device.state),
                fillColor: getDeviceColor(device.state),
                fillOpacity: 0.9,
              }}
              eventHandlers={{
                click: () => setSelectedDevice(device),
              }}
            >
              <Popup>
                <strong>{device.name}</strong>
                <br />
                Device ID: {device.id}
                <br />
                Type: {device.type}
                <br />
                State: {device.state}
                <br />
                Power: {device.power} kW
              </Popup>
            </CircleMarker>
          ))}
        </MapContainer>
      </div>

      <div className="map-side-panel">
        <div className="map-legend">
          <h3>Device Status Legend</h3>
          <div className="legend-item">
            <span className="legend-dot blue"></span>
            Active / Idle
          </div>
          <div className="legend-item">
            <span className="legend-dot green"></span>
            Charging
          </div>
          <div className="legend-item">
            <span className="legend-dot orange"></span>
            Discharging
          </div>
          <div className="legend-item">
            <span className="legend-dot red"></span>
            Fault
          </div>
        </div>

        <div className="map-legend">
          <h3>Grid Zones</h3>
          {gridZones.map((zone) => (
            <div className="legend-item" key={zone.id}>
              <span
                className="legend-dot"
                style={{ background: zone.color }}
              ></span>
              {zone.name}
            </div>
          ))}
        </div>

        <div className="device-details">
          <h3>Device Details</h3>

          {selectedDevice ? (
            <>
              <h4>{selectedDevice.name}</h4>
              <p><strong>ID:</strong> {selectedDevice.id}</p>
              <p><strong>Type:</strong> {selectedDevice.type}</p>
              <p>
                <strong>Status:</strong>
                <span style={{
                  color: getDeviceColor(selectedDevice.state),
                  marginLeft: '6px',
                }}>
                  {selectedDevice.state}
                </span>
              </p>
              <p><strong>Power:</strong> {selectedDevice.power} kW</p>

              {selectedDevice.batteryLevel !== undefined && (
                <p>
                  <strong>Battery:</strong> {selectedDevice.batteryLevel}%
                </p>
              )}

              <p><strong>Latitude:</strong> {selectedDevice.latitude}</p>
              <p><strong>Longitude:</strong> {selectedDevice.longitude}</p>

              <button
                className="clear-selection"
                onClick={() => setSelectedDevice(null)}
              >
                Clear Selection
              </button>
            </>
          ) : (
            <p>Select a device marker to view its details.</p>
          )}
        </div>
      </div>
    </div>
  )
}

export default GridMap
