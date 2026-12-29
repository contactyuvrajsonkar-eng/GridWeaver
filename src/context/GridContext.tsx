
import {
  createContext,
  useContext,
  useEffect,
  useState,
  useCallback,
  useRef,
  type ReactNode,
} from 'react'

import { getGridSnapshot } from '../services/gridApi'
import type { GridSnapshot } from '../types/gridTypes'

export interface GridEvent {
  id: number
  time: string
  deviceId: string
  event: string
  details: string
  status: string
}

interface GridContextType {
  snapshot: GridSnapshot | null
  loading: boolean
  error: string | null
  recentEvents: GridEvent[]
  refreshSnapshot: () => Promise<void>
}

const GridContext = createContext<GridContextType | undefined>(undefined)

interface GridProviderProps {
  children: ReactNode
}

export function GridProvider({ children }: GridProviderProps) {
  const [snapshot, setSnapshot] = useState<GridSnapshot | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [recentEvents, setRecentEvents] = useState<GridEvent[]>([])

  const previousSnapshot = useRef<GridSnapshot | null>(null)
  const eventId = useRef(0)

  const refreshSnapshot = useCallback(async () => {
    try {
      const data = await getGridSnapshot()
      const previous = previousSnapshot.current

      if (previous) {
        const detectedEvents: GridEvent[] = []
        const time = new Date().toLocaleTimeString()

        const addEvent = (
          deviceId: string,
          event: string,
          details: string,
          status: string
        ) => {
          detectedEvents.push({
            id: ++eventId.current,
            time,
            deviceId,
            event,
            details,
            status,
          })
        }

        data.nodes.forEach((device) => {
          const oldDevice = previous.nodes.find(
            (item) => item.deviceId === device.deviceId
          )

          if (!oldDevice) return

          if (
            oldDevice.batteryState !== device.batteryState &&
            device.batteryState
          ) {
            addEvent(
              device.deviceId,
              'Battery State Changed',
              `${oldDevice.batteryState ?? 'Unknown'} → ${device.batteryState}`,
              device.batteryState === 'FAULT' ? 'Warning' : 'Success'
            )
          }

          if (oldDevice.connectionStatus !== device.connectionStatus) {
            addEvent(
              device.deviceId,
              'Connection Changed',
              `${oldDevice.connectionStatus} → ${device.connectionStatus}`,
              device.connectionStatus === 'ONLINE' ? 'Success' : 'Warning'
            )
          }
        })

        data.regions.forEach((region) => {
          const oldRegion = previous.regions.find(
            (item) => item.regionId === region.regionId
          )

          if (!oldRegion) return

          if (oldRegion.generationKw !== region.generationKw) {
            addEvent(
              region.regionId,
              'Generation Updated',
              `${oldRegion.generationKw} → ${region.generationKw} kW`,
              'Success'
            )
          }

          if (oldRegion.demandKw !== region.demandKw) {
            addEvent(
              region.regionId,
              'Demand Changed',
              `${oldRegion.demandKw} → ${region.demandKw} kW`,
              'Success'
            )
          }
        })

        if (detectedEvents.length > 0) {
          setRecentEvents((current) =>
            [...detectedEvents, ...current].slice(0, 20)
          )
        }
      }

      previousSnapshot.current = data
      setSnapshot(data)
      setError(null)
    } catch (err) {
      setError(
        err instanceof Error ? err.message : 'Unable to load grid data'
      )
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    void refreshSnapshot()

    const intervalId = window.setInterval(() => {
      void refreshSnapshot()
    }, 5000)

    return () => window.clearInterval(intervalId)
  }, [refreshSnapshot])

  return (
    <GridContext.Provider
      value={{
        snapshot,
        loading,
        error,
        recentEvents,
        refreshSnapshot,
      }}
    >
      {children}
    </GridContext.Provider>
  )
}

export function useGrid() {
  const context = useContext(GridContext)

  if (!context) {
    throw new Error('useGrid must be used inside GridProvider')
  }

  return context
}
