
import { useState } from 'react'
import {
  MapContainer,
  TileLayer,
  CircleMarker,
  Popup,
} from 'react-leaflet'
import 'leaflet/dist/leaflet.css'
import './GridMap.css'
import { useGrid } from '../context/GridContext'
import type { GridDevice } from '../types/gridTypes'

function getDeviceState(device: GridDevice) {
  return device.batteryState ?? device.connectionStatus
}

function getDeviceColor(state: string) {
  switch (state.toUpperCase()) {
    case 'CHARGING':
      return '#22c55e'
    case 'DISCHARGING':
      return '#f97316'
    case 'FAULT':
    case 'OFFLINE':
      return '#ef4444'
    default:
      return '#3b82f6'
  }
}

function getDeviceName(device: GridDevice) {
  return `${device.deviceType} (${device.deviceId})`
}

function hasValidCoordinates(device: GridDevice) {
  return (
    typeof device.latitude === 'number' &&
    Number.isFinite(device.latitude) &&
    typeof device.longitude === 'number' &&
    Number.isFinite(device.longitude)
  )
}

function GridMap() {
  const { snapshot, loading, error } = useGrid()

  const [selectedDevice, setSelectedDevice] =
    useState<GridDevice | null>(null)

  const devices = snapshot?.nodes ?? []
  const regions = snapshot?.regions ?? []

  // Only devices with valid coordinates are displayed on the map.
  const positionedDevices = devices
    .filter(hasValidCoordinates)
    .map((device) => ({
      device,
      latitude: device.latitude as number,
      longitude: device.longitude as number,
    }))

  // Devices without valid coordinates.
  const unpositionedDevices = devices.filter(
    (device) => !hasValidCoordinates(device)
  )

  const mapCenter: [number, number] =
    positionedDevices.length > 0
      ? [
          positionedDevices[0].latitude,
          positionedDevices[0].longitude,
        ]
      : [17.385, 78.4867]

  const selectedState = selectedDevice
    ? getDeviceState(selectedDevice)
    : ''

  return (
    <div className="grid-map-layout">
      <div className="grid-map-container">
        {loading && !snapshot ? (
          <p>Loading live device locations...</p>
        ) : error && !snapshot ? (
          <p>Unable to load map data: {error}</p>
        ) : (
          <MapContainer
            key={
              positionedDevices
                .map(
                  ({ device, latitude, longitude }) =>
                    `${device.deviceId}:${latitude}:${longitude}`
                )
                .join('|') || 'empty'
            }
            center={mapCenter}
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

            {positionedDevices.map(
              ({ device, latitude, longitude }) => {
                const state = getDeviceState(device)
                const color = getDeviceColor(state)

                return (
                  <CircleMarker
                    key={device.deviceId}
                    center={[latitude, longitude]}
                    radius={10}
                    pathOptions={{
                      color,
                      fillColor: color,
                      fillOpacity: 0.9,
                    }}
                    eventHandlers={{
                      click: () => setSelectedDevice(device),
                    }}
                  >
                    <Popup>
                      <strong>{getDeviceName(device)}</strong>
                      <br />
                      Device ID: {device.deviceId}
                      <br />
                      Type: {device.deviceType}
                      <br />
                      Region: {device.regionId}
                      <br />
                      Connection: {device.connectionStatus}

                      {device.batteryState && (
                        <>
                          <br />
                          Battery State: {device.batteryState}
                        </>
                      )}
                    </Popup>
                  </CircleMarker>
                )
              }
            )}
          </MapContainer>
        )}
      </div>

      <div className="map-side-panel">
        <div className="map-legend">
          <h3>Device Status Legend</h3>

          <div className="legend-item">
            <span className="legend-dot blue"></span>
            Active / Idle / Online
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
            Fault / Offline
          </div>

          <p>
            Devices plotted: {positionedDevices.length} / {devices.length}
          </p>

          <p>
            Devices without coordinates: {unpositionedDevices.length}
          </p>

          {unpositionedDevices.length > 0 && (
            <div>
              <h4>Devices without location</h4>

              {unpositionedDevices.map((device) => (
                <button
                  key={device.deviceId}
                  onClick={() => setSelectedDevice(device)}
                  style={{
                    display: 'block',
                    margin: '8px 0',
                    cursor: 'pointer',
                  }}
                >
                  {device.deviceId}
                </button>
              ))}
            </div>
          )}
        </div>

        <div className="map-legend">
          <h3>Grid Regions</h3>

          {regions.length > 0 ? (
            regions.map((region) => (
              <div className="legend-item" key={region.regionId}>
                <div>
                  <strong>{region.regionId}</strong>
                  <br />
                  Generation: {region.generationKw} kW
                  <br />
                  Demand: {region.demandKw} kW
                  <br />
                  Grid Load:{' '}
                  {region.gridLoadPct === null ||
                  region.gridLoadPct === undefined
                    ? 'N/A'
                    : `${region.gridLoadPct}%`}
                </div>
              </div>
            ))
          ) : (
            <p>No region data available.</p>
          )}
        </div>

        <div className="device-details">
          <h3>Device Details</h3>

          {selectedDevice ? (
            <>
              <h4>{getDeviceName(selectedDevice)}</h4>

              <p>
                <strong>ID:</strong> {selectedDevice.deviceId}
              </p>

              <p>
                <strong>Type:</strong> {selectedDevice.deviceType}
              </p>

              <p>
                <strong>Region:</strong> {selectedDevice.regionId}
              </p>

              <p>
                <strong>Connection:</strong>{' '}
                {selectedDevice.connectionStatus}
              </p>

              {selectedDevice.batteryState && (
                <p>
                  <strong>Battery State:</strong>
                  <span
                    style={{
                      color: getDeviceColor(selectedState),
                      marginLeft: '6px',
                    }}
                  >
                    {selectedDevice.batteryState}
                  </span>
                </p>
              )}

              {selectedDevice.batterySocPct !== undefined && (
                <p>
                  <strong>Battery Level:</strong>{' '}
                  {selectedDevice.batterySocPct}%
                </p>
              )}

              {selectedDevice.batteryPowerKw !== undefined && (
                <p>
                  <strong>Battery Power:</strong>{' '}
                  {selectedDevice.batteryPowerKw} kW
                </p>
              )}

              {selectedDevice.fault && (
                <p>
                  <strong>Fault:</strong> {selectedDevice.fault}
                </p>
              )}

              {hasValidCoordinates(selectedDevice) ? (
                <>
                  <p>
                    <strong>Latitude:</strong>{' '}
                    {selectedDevice.latitude}
                  </p>

                  <p>
                    <strong>Longitude:</strong>{' '}
                    {selectedDevice.longitude}
                  </p>
                </>
              ) : (
                <p>
                  <strong>Location:</strong> Location unavailable
                </p>
              )}

              <button
                className="clear-selection"
                onClick={() => setSelectedDevice(null)}
              >
                Clear Selection
              </button>
            </>
          ) : (
            <p>Select a device marker or a device without location to view its details.</p>
          )}
        </div>
      </div>
    </div>
  )
}

export default GridMap
