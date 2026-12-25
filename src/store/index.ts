import { create } from 'zustand'
import AsyncStorage from '@react-native-async-storage/async-storage'
import { Data } from '../utils/pids'
export type Mode = 'Simulator' | 'Classic' | 'BLE' | 'USB' | 'Offline'
import type { Vehicle } from '../utils/car'
const defaults = {
  high: true,
  software: true,
  overlay: false,
  doors: 5 as 3 | 5,
  vehicle: 'C1' as Vehicle,
  mode: 'Offline' as Mode,
  baud: 38400,
  accent: '#00D1FF',
  paint: '#2477CC',
  hours12: false,
  shortcuts: ['', 'settings', 'clock', 'files', 'calculator'],

  address: '',
  auto: false,
  lite: false,
  mph: false,
  eco: true,
  scale: 1,
}
type Settings = typeof defaults
export const useSettings = create(() => defaults)
export function save(p: Partial<Settings>) {
  useSettings.setState(p)
  AsyncStorage.setItem(
    'c1-drive',
    JSON.stringify(useSettings.getState()),
  ).catch(() => useLive.setState({ status: 'Unable to save settings' }))
}
export async function restore() {
  const raw = await AsyncStorage.getItem('c1-drive')
  if (raw) {
    const saved = JSON.parse(raw)
    if (saved.mode === 'Simulator') saved.mode = 'Offline'
    useSettings.setState(saved)
  }
}
type Live = {
  data: Data
  history: Data[]
  status: string
  online: boolean
  codes: string[] | null
  hot: boolean
}
export const initial: Live = {
  data: {},
  history: [],
  status: 'Offline',
  online: false,
  codes: null,
  hot: false,
}
export const useLive = create(() => initial)
let last = 0
export function publish(data: Data) {
  const now = Date.now()
  if (now - last >= 500) {
    last = now
    useLive.setState((s) => ({
      data,
      history: [...s.history.slice(-119), data],
    }))
  } else useLive.setState({ data })
}
