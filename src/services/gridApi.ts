
import type { GridSnapshot } from '../types/gridTypes'

const API_URL = '/api/snapshot'

export async function getGridSnapshot(): Promise<GridSnapshot> {
  const response = await fetch(API_URL)

  if (!response.ok) {
    throw new Error(`Failed to fetch grid snapshot: ${response.status}`)
  }

  return response.json() as Promise<GridSnapshot>
}
